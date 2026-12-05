const http = require("http");
const crypto = require("crypto");
const { WebSocketServer, WebSocket } = require("ws");

const PORT = Number(process.env.PORT) || 8765;
const WORD_CHOICE_SECONDS = 30;
const MIN_TURN_SECONDS = 120;
const MAX_TURN_SECONDS = 180;

const WORD_BANK = [
  "Sun", "House", "Rocket", "Pizza", "Cat", "Tree", "Umbrella", "Crown",
  "Sailboat", "Guitar", "Snowman", "Robot", "Cupcake", "Cactus", "Butterfly",
  "Lighthouse", "Volcano", "Skateboard", "Telescope", "Octopus", "Submarine",
  "Astronaut", "Hamburger", "Pineapple", "Castle", "Bicycle", "Camera",
  "Rainbow", "Dinosaur", "Campfire", "Balloon", "Anchor", "Treasure",
  "Backpack", "Donut", "Compass", "Penguin", "Dragon", "Treehouse",
  "Sunglasses", "Waterfall", "Snowflake", "Popcorn", "Trophy", "Sandcastle",
  "Spaceship", "Mermaid", "Flamingo", "Microphone", "Headphones", "Pancakes",
  "Lightning", "Jellyfish", "Windmill", "Chameleon", "Tornado", "Mushroom",
  "Teapot", "Surfboard", "Wizard"
];

const rooms = new Map();
const clients = new Map(); // clientId -> { id, ws, roomCode }

function clampTurnDuration(sec) {
  const n = Number(sec);
  if (!Number.isFinite(n)) return MIN_TURN_SECONDS;
  return Math.max(MIN_TURN_SECONDS, Math.min(MAX_TURN_SECONDS, Math.round(n)));
}

function clampRounds(rounds) {
  const n = Number(rounds);
  if (!Number.isFinite(n)) return 3;
  return Math.max(1, Math.min(10, Math.round(n)));
}

function sanitizeAvatar(av) {
  const src = av && typeof av === "object" ? av : {};
  return {
    bg: Number.isFinite(Number(src.bg)) ? Number(src.bg) : 0,
    skin: Number.isFinite(Number(src.skin)) ? Number(src.skin) : 1,
    hair: Number.isFinite(Number(src.hair)) ? Number(src.hair) : 2,
    eyes: Number.isFinite(Number(src.eyes)) ? Number(src.eyes) : 0,
    mouth: Number.isFinite(Number(src.mouth)) ? Number(src.mouth) : 1,
    acc: Number.isFinite(Number(src.acc)) ? Number(src.acc) : 0
  };
}

function generateRoomCode() {
  const chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
  for (let attempt = 0; attempt < 25; attempt++) {
    let suffix = "";
    for (let i = 0; i < 4; i++) {
      suffix += chars[Math.floor(Math.random() * chars.length)];
    }
    const code = `SCR-${suffix}`;
    if (!rooms.has(code)) return code;
  }
  return `SCR-${Math.floor(1000 + Math.random() * 9000)}`;
}

function pickWordChoices(usedWords) {
  let pool = WORD_BANK.filter((w) => !usedWords.has(w));
  if (pool.length < 3) pool = [...WORD_BANK];
  const shuffled = [...pool].sort(() => Math.random() - 0.5);
  return shuffled.slice(0, 3);
}

function buildMaskedWord(word, revealedIndices) {
  return [...word]
    .map((ch, idx) => {
      if (ch === " ") return "  ";
      return revealedIndices.has(idx) ? ch.toUpperCase() : "_";
    })
    .join(" ");
}

function levenshtein(a, b) {
  const s1 = a.toLowerCase().trim();
  const s2 = b.toLowerCase().trim();
  const dp = Array.from({ length: s1.length + 1 }, () => Array(s2.length + 1).fill(0));
  for (let i = 0; i <= s1.length; i++) dp[i][0] = i;
  for (let j = 0; j <= s2.length; j++) dp[0][j] = j;
  for (let i = 1; i <= s1.length; i++) {
    for (let j = 1; j <= s2.length; j++) {
      const cost = s1[i - 1] === s2[j - 1] ? 0 : 1;
      dp[i][j] = Math.min(dp[i - 1][j] + 1, dp[i][j - 1] + 1, dp[i - 1][j - 1] + cost);
    }
  }
  return dp[s1.length][s2.length];
}

function send(ws, payload) {
  if (ws && ws.readyState === WebSocket.OPEN) {
    ws.send(JSON.stringify(payload));
  }
}

function buildRoomListPayload() {
  const list = [];
  for (const room of rooms.values()) {
    const host = room.players.find((p) => p.isAdmin) || room.players[0];
    list.push({
      code: room.code,
      name: room.name,
      hostName: host ? host.nickname : "Host",
      playerCount: room.players.length,
      maxPlayers: 8,
      status: room.turnState.phase === "LOBBY" ? "In Lobby" : "In Game",
      wsUrl: ""
    });
  }
  return { type: "room_list", rooms: list };
}

function broadcastRoomList() {
  const payload = buildRoomListPayload();
  for (const client of clients.values()) {
    if (!client.roomCode) {
      send(client.ws, payload);
    }
  }
}

function turnPayloadForPlayer(turnState, playerId) {
  return {
    phase: turnState.phase,
    currentRound: turnState.currentRound,
    totalRounds: turnState.totalRounds,
    turnIndexInRound: turnState.turnIndexInRound,
    totalTurnsInRound: turnState.totalTurnsInRound,
    drawerId: turnState.drawerId,
    drawerName: turnState.drawerName,
    maskedWord: turnState.maskedWord,
    secretWord:
      turnState.drawerId === playerId || turnState.phase === "TURN_END"
        ? turnState.secretWord
        : "",
    wordChoices: turnState.drawerId === playerId ? turnState.wordChoices : [],
    secondsRemaining: turnState.secondsRemaining,
    totalSeconds: turnState.totalSeconds,
    revealedWordOnEnd: turnState.revealedWordOnEnd,
    lastRoundWinnerText: turnState.lastRoundWinnerText
  };
}

function broadcastToRoom(room, payload, excludeClientId = null) {
  for (const client of clients.values()) {
    if (client.roomCode === room.code && client.id !== excludeClientId) {
      send(client.ws, payload);
    }
  }
}

function broadcastRoomSnapshot(room) {
  for (const client of clients.values()) {
    if (client.roomCode === room.code) {
      send(client.ws, {
        type: "room_snapshot",
        roomCode: room.code,
        roomName: room.name,
        config: room.config,
        players: room.players,
        turnState: turnPayloadForPlayer(room.turnState, client.id)
      });
    }
  }
}

function sendJoinedRoom(client, room) {
  send(client.ws, {
    type: "joined_room",
    roomCode: room.code,
    roomName: room.name,
    yourPlayerId: client.id,
    config: room.config,
    players: room.players,
    turnState: turnPayloadForPlayer(room.turnState, client.id),
    strokes: room.strokes,
    chatHistory: room.chatHistory.slice(-80)
  });
}

function clearTimers(room) {
  if (room.turnInterval) {
    clearInterval(room.turnInterval);
    room.turnInterval = null;
  }
  if (room.turnTimeout) {
    clearTimeout(room.turnTimeout);
    room.turnTimeout = null;
  }
}

function pushSystemChat(room, text) {
  const msg = {
    id: crypto.randomUUID(),
    senderId: "system",
    senderName: "Scribbles",
    text,
    kind: "SYSTEM",
    ts: Date.now()
  };
  room.chatHistory.push(msg);
  if (room.chatHistory.length > 150) room.chatHistory.shift();
  broadcastToRoom(room, { type: "chat_message", message: msg });
}

function startMatch(room) {
  clearTimers(room);
  room.usedWords.clear();
  room.strokes = [];
  room.players = room.players.map((p) => ({
    ...p,
    score: 0,
    isDrawing: false,
    hasGuessed: false
  }));
  room.turnDrawerOrder = room.players.map((p) => p.id);
  broadcastToRoom(room, { type: "clear_canvas" });
  broadcastRoomList();
  startNextTurn(room, 1, 0);
}

function startNextTurn(room, round, turnIdx) {
  clearTimers(room);
  room.strokes = [];
  room.revealedIndices.clear();
  broadcastToRoom(room, { type: "clear_canvas" });

  const activeIds = new Set(room.players.map((p) => p.id));
  room.turnDrawerOrder = room.turnDrawerOrder.filter((id) => activeIds.has(id));
  for (const p of room.players) {
    if (!room.turnDrawerOrder.includes(p.id)) {
      room.turnDrawerOrder.push(p.id);
    }
  }

  if (room.turnDrawerOrder.length < 2 || round > room.config.totalRounds) {
    finishGame(room);
    return;
  }
  if (turnIdx >= room.turnDrawerOrder.length) {
    if (round + 1 > room.config.totalRounds) {
      finishGame(room);
    } else {
      startNextTurn(room, round + 1, 0);
    }
    return;
  }

  const drawerId = room.turnDrawerOrder[turnIdx];
  const drawer = room.players.find((p) => p.id === drawerId);
  if (!drawer) {
    startNextTurn(room, round, turnIdx + 1);
    return;
  }

  room.players = room.players.map((p) => ({
    ...p,
    isDrawing: p.id === drawerId,
    hasGuessed: false
  }));

  const choices = pickWordChoices(room.usedWords);
  room.turnState = {
    phase: "CHOOSING_WORD",
    currentRound: round,
    totalRounds: room.config.totalRounds,
    turnIndexInRound: turnIdx,
    totalTurnsInRound: room.turnDrawerOrder.length,
    drawerId: drawer.id,
    drawerName: drawer.nickname,
    maskedWord: "",
    secretWord: "",
    wordChoices: choices,
    secondsRemaining: WORD_CHOICE_SECONDS,
    totalSeconds: room.config.turnDurationSec,
    revealedWordOnEnd: "",
    lastRoundWinnerText: ""
  };

  pushSystemChat(
    room,
    `Round ${round}/${room.config.totalRounds}: ${drawer.nickname} is picking a word...`
  );
  broadcastRoomSnapshot(room);

  room.turnInterval = setInterval(() => {
    if (room.turnState.phase !== "CHOOSING_WORD") {
      clearTimers(room);
      return;
    }
    room.turnState.secondsRemaining -= 1;
    broadcastToRoom(room, {
      type: "timer_tick",
      secondsRemaining: Math.max(0, room.turnState.secondsRemaining),
      maskedWord: room.turnState.maskedWord
    });
    if (room.turnState.secondsRemaining <= 0) {
      beginDrawingPhase(room, choices[0]);
    }
  }, 1000);
}

function beginDrawingPhase(room, chosenWord) {
  clearTimers(room);
  room.usedWords.add(chosenWord);
  room.revealedIndices.clear();
  const duration = clampTurnDuration(room.config.turnDurationSec);

  room.turnState = {
    ...room.turnState,
    phase: "DRAWING",
    secretWord: chosenWord,
    maskedWord: buildMaskedWord(chosenWord, room.revealedIndices),
    wordChoices: [],
    secondsRemaining: duration,
    totalSeconds: duration
  };

  pushSystemChat(room, `${room.turnState.drawerName} is drawing! Start guessing!`);
  broadcastRoomSnapshot(room);

  const hint1At = Math.floor(duration * 0.55);
  const hint2At = Math.floor(duration * 0.25);

  room.turnInterval = setInterval(() => {
    if (room.turnState.phase !== "DRAWING") {
      clearTimers(room);
      return;
    }
    room.turnState.secondsRemaining -= 1;
    const rem = room.turnState.secondsRemaining;
    if (rem === hint1At || rem === hint2At) {
      revealOneHintLetter(room, chosenWord);
    }
    broadcastToRoom(room, {
      type: "timer_tick",
      secondsRemaining: Math.max(0, rem),
      maskedWord: room.turnState.maskedWord
    });
    if (rem <= 0) {
      endCurrentTurn(room, "Time's up!");
    }
  }, 1000);
}

function revealOneHintLetter(room, word) {
  const candidates = [];
  for (let i = 0; i < word.length; i++) {
    if (word[i] !== " " && !room.revealedIndices.has(i)) {
      candidates.push(i);
    }
  }
  const maxReveals = Math.max(1, Math.floor(word.length / 2));
  if (candidates.length > 0 && room.revealedIndices.size < maxReveals) {
    const pick = candidates[Math.floor(Math.random() * candidates.length)];
    room.revealedIndices.add(pick);
    room.turnState.maskedWord = buildMaskedWord(word, room.revealedIndices);
  }
}

function endCurrentTurn(room, reason) {
  clearTimers(room);
  const secret = room.turnState.secretWord;
  const guessCount = room.players.filter((p) => !p.isDrawing && p.hasGuessed).length;
  const summary = guessCount > 0 ? `${reason} (${guessCount} guessed)` : reason;

  room.turnState = {
    ...room.turnState,
    phase: "TURN_END",
    revealedWordOnEnd: secret,
    lastRoundWinnerText: summary,
    secondsRemaining: 4
  };

  pushSystemChat(room, `Turn over! The word was "${secret}".`);
  broadcastRoomSnapshot(room);

  const curRound = room.turnState.currentRound;
  const nextTurn = room.turnState.turnIndexInRound + 1;
  room.turnTimeout = setTimeout(() => {
    startNextTurn(room, curRound, nextTurn);
  }, 3600);
}

function finishGame(room) {
  clearTimers(room);
  room.players = room.players.map((p) => ({
    ...p,
    isDrawing: false,
    hasGuessed: false
  }));
  room.turnState = {
    ...room.turnState,
    phase: "GAME_OVER",
    secondsRemaining: 0
  };
  const winner = [...room.players].sort((a, b) => b.score - a.score)[0];
  pushSystemChat(
    room,
    `Game Over! ${winner ? winner.nickname : "Champion"} wins with ${winner ? winner.score : 0} pts!`
  );
  broadcastRoomSnapshot(room);
  broadcastRoomList();
}

function handleChatOrGuess(room, playerId, text) {
  const idx = room.players.findIndex((p) => p.id === playerId);
  if (idx < 0) return;
  const player = room.players[idx];
  const turn = room.turnState;

  if (turn.phase === "DRAWING") {
    const target = turn.secretWord.trim();
    if (player.isDrawing) {
      const safeText = target && text.toLowerCase().includes(target.toLowerCase()) ? "***" : text;
      const msg = {
        id: crypto.randomUUID(),
        senderId: player.id,
        senderName: player.nickname,
        senderAvatar: player.avatar,
        text: safeText,
        kind: "CHAT",
        ts: Date.now()
      };
      room.chatHistory.push(msg);
      broadcastToRoom(room, { type: "chat_message", message: msg });
      return;
    }

    if (!player.hasGuessed && text.toLowerCase() === target.toLowerCase()) {
      const bonus = 100 + turn.secondsRemaining * 2;
      room.players[idx] = { ...player, score: player.score + bonus, hasGuessed: true };

      const drawerIdx = room.players.findIndex((p) => p.id === turn.drawerId);
      if (drawerIdx >= 0) {
        room.players[drawerIdx] = {
          ...room.players[drawerIdx],
          score: room.players[drawerIdx].score + 45
        };
      }

      const winMsg = {
        id: crypto.randomUUID(),
        senderId: player.id,
        senderName: player.nickname,
        senderAvatar: player.avatar,
        text: `${player.nickname} guessed the word! (+${bonus} pts)`,
        kind: "CORRECT_GUESS",
        ts: Date.now()
      };
      room.chatHistory.push(winMsg);
      broadcastToRoom(room, { type: "chat_message", message: winMsg });
      broadcastRoomSnapshot(room);

      const everyoneGuessed = room.players.filter((p) => !p.isDrawing).every((p) => p.hasGuessed);
      if (everyoneGuessed) {
        endCurrentTurn(room, "Everyone guessed it!");
      }
      return;
    }

    if (!player.hasGuessed && target.length >= 3 && levenshtein(text, target) <= 2) {
      const closeMsg = {
        id: crypto.randomUUID(),
        senderId: player.id,
        senderName: player.nickname,
        senderAvatar: player.avatar,
        text: `'${text}' is super close!`,
        kind: "CLOSE_GUESS",
        ts: Date.now()
      };
      room.chatHistory.push(closeMsg);
      broadcastToRoom(room, { type: "chat_message", message: closeMsg });
      return;
    }
  }

  const normalMsg = {
    id: crypto.randomUUID(),
    senderId: player.id,
    senderName: player.nickname,
    senderAvatar: player.avatar,
    text,
    kind: "CHAT",
    ts: Date.now()
  };
  room.chatHistory.push(normalMsg);
  if (room.chatHistory.length > 150) room.chatHistory.shift();
  broadcastToRoom(room, { type: "chat_message", message: normalMsg });
}

function leaveRoom(client) {
  const code = client.roomCode;
  if (!code) return;
  client.roomCode = null;
  const room = rooms.get(code);
  if (!room) return;

  const leftPlayer = room.players.find((p) => p.id === client.id);
  room.players = room.players.filter((p) => p.id !== client.id);

  if (room.players.length === 0) {
    clearTimers(room);
    rooms.delete(code);
    broadcastRoomList();
    return;
  }

  if (leftPlayer && leftPlayer.isAdmin && room.players.length > 0) {
    room.players[0] = { ...room.players[0], isAdmin: true };
  }
  if (leftPlayer) {
    pushSystemChat(room, `${leftPlayer.nickname} left the room.`);
  }

  if (room.turnState.phase !== "LOBBY" && room.turnState.phase !== "GAME_OVER") {
    if (room.players.length < 2) {
      finishGame(room);
    } else if (room.turnState.drawerId === client.id) {
      endCurrentTurn(room, `${leftPlayer ? leftPlayer.nickname : "Drawer"} disconnected`);
    } else {
      broadcastRoomSnapshot(room);
    }
  } else {
    broadcastRoomSnapshot(room);
  }
  broadcastRoomList();
}

const server = http.createServer((req, res) => {
  if (req.url === "/health" || req.url === "/") {
    res.writeHead(200, { "Content-Type": "application/json" });
    res.end(
      JSON.stringify({
        ok: true,
        service: "scribbles-ws-server",
        activeRooms: rooms.size,
        connectedClients: clients.size
      })
    );
    return;
  }
  res.writeHead(404);
  res.end("Not found");
});

const wss = new WebSocketServer({ server });

wss.on("connection", (ws) => {
  const clientId = crypto.randomUUID();
  const client = { id: clientId, ws, roomCode: null };
  clients.set(clientId, client);

  send(ws, buildRoomListPayload());

  ws.on("message", (raw) => {
    let data;
    try {
      data = JSON.parse(raw.toString());
    } catch {
      return;
    }

    switch (data.type) {
      case "list_rooms": {
        send(ws, buildRoomListPayload());
        break;
      }
      case "create_room": {
        leaveRoom(client);
        const nickname = String(data.nickname || "Player").trim().slice(0, 18) || "Player";
        const avatar = sanitizeAvatar(data.avatar);
        const roomName = String(data.roomName || `${nickname}'s Room`).trim().slice(0, 28) || `${nickname}'s Room`;
        const cfgIn = data.config || {};
        const config = {
          totalRounds: clampRounds(cfgIn.totalRounds),
          turnDurationSec: clampTurnDuration(cfgIn.turnDurationSec)
        };
        const code = generateRoomCode();
        const room = {
          code,
          name: roomName,
          config,
          players: [
            {
              id: clientId,
              nickname,
              avatar,
              score: 0,
              isAdmin: true,
              isDrawing: false,
              hasGuessed: false,
              isReady: true
            }
          ],
          strokes: [],
          chatHistory: [
            {
              id: crypto.randomUUID(),
              senderId: "system",
              senderName: "Scribbles",
              text: `${nickname} created room ${code}! Share the code to invite friends.`,
              kind: "SYSTEM",
              ts: Date.now()
            }
          ],
          usedWords: new Set(),
          revealedIndices: new Set(),
          turnDrawerOrder: [],
          turnState: {
            phase: "LOBBY",
            currentRound: 1,
            totalRounds: config.totalRounds,
            turnIndexInRound: 0,
            totalTurnsInRound: 1,
            drawerId: "",
            drawerName: "",
            maskedWord: "",
            secretWord: "",
            wordChoices: [],
            secondsRemaining: config.turnDurationSec,
            totalSeconds: config.turnDurationSec,
            revealedWordOnEnd: "",
            lastRoundWinnerText: ""
          },
          turnInterval: null,
          turnTimeout: null
        };
        rooms.set(code, room);
        client.roomCode = code;
        sendJoinedRoom(client, room);
        broadcastRoomList();
        break;
      }
      case "join_room": {
        const code = String(data.roomCode || "").trim().toUpperCase();
        const room = rooms.get(code);
        if (!room) {
          send(ws, { type: "error", message: `Room ${code} was not found.` });
          return;
        }
        if (room.players.length >= 8 && !room.players.some((p) => p.id === clientId)) {
          send(ws, { type: "error", message: `Room ${code} is full.` });
          return;
        }
        leaveRoom(client);
        const nickname = String(data.nickname || "Player").trim().slice(0, 18) || "Player";
        const avatar = sanitizeAvatar(data.avatar);
        const existingIdx = room.players.findIndex((p) => p.id === clientId);
        if (existingIdx >= 0) {
          room.players[existingIdx] = { ...room.players[existingIdx], nickname, avatar };
        } else {
          room.players.push({
            id: clientId,
            nickname,
            avatar,
            score: 0,
            isAdmin: room.players.length === 0,
            isDrawing: false,
            hasGuessed: false,
            isReady: true
          });
        }
        client.roomCode = code;
        const joinMsg = {
          id: crypto.randomUUID(),
          senderId: "system",
          senderName: "Scribbles",
          text: `${nickname} joined the room!`,
          kind: "SYSTEM",
          ts: Date.now()
        };
        room.chatHistory.push(joinMsg);
        sendJoinedRoom(client, room);
        broadcastToRoom(room, { type: "chat_message", message: joinMsg }, clientId);
        broadcastRoomSnapshot(room);
        broadcastRoomList();
        break;
      }
      case "update_profile": {
        const room = rooms.get(client.roomCode);
        if (!room) return;
        const nickname = String(data.nickname || "Player").trim().slice(0, 18) || "Player";
        const avatar = sanitizeAvatar(data.avatar);
        const idx = room.players.findIndex((p) => p.id === clientId);
        if (idx >= 0) {
          room.players[idx] = { ...room.players[idx], nickname, avatar };
          broadcastRoomSnapshot(room);
        }
        break;
      }
      case "update_config": {
        const room = rooms.get(client.roomCode);
        if (!room) return;
        const sender = room.players.find((p) => p.id === clientId);
        if (sender && sender.isAdmin && room.turnState.phase === "LOBBY") {
          const cfgIn = data.config || {};
          room.config = {
            totalRounds: clampRounds(cfgIn.totalRounds),
            turnDurationSec: clampTurnDuration(cfgIn.turnDurationSec)
          };
          room.turnState.totalRounds = room.config.totalRounds;
          room.turnState.totalSeconds = room.config.turnDurationSec;
          room.turnState.secondsRemaining = room.config.turnDurationSec;
          broadcastRoomSnapshot(room);
          broadcastRoomList();
        }
        break;
      }
      case "chat": {
        const room = rooms.get(client.roomCode);
        if (!room) return;
        const text = String(data.text || "").trim();
        if (!text) return;
        handleChatOrGuess(room, clientId, text);
        break;
      }
      case "start_game": {
        const room = rooms.get(client.roomCode);
        if (!room) return;
        const sender = room.players.find((p) => p.id === clientId);
        if (!sender || !sender.isAdmin) return;
        if (room.players.length < 2) {
          send(ws, { type: "error", message: "At least 2 players are needed to start!" });
          return;
        }
        startMatch(room);
        break;
      }
      case "play_again": {
        const room = rooms.get(client.roomCode);
        if (!room) return;
        clearTimers(room);
        room.strokes = [];
        room.players = room.players.map((p) => ({
          ...p,
          score: 0,
          isDrawing: false,
          hasGuessed: false
        }));
        room.turnState = {
          phase: "LOBBY",
          currentRound: 1,
          totalRounds: room.config.totalRounds,
          turnIndexInRound: 0,
          totalTurnsInRound: room.players.length,
          drawerId: "",
          drawerName: "",
          maskedWord: "",
          secretWord: "",
          wordChoices: [],
          secondsRemaining: room.config.turnDurationSec,
          totalSeconds: room.config.turnDurationSec,
          revealedWordOnEnd: "",
          lastRoundWinnerText: ""
        };
        broadcastToRoom(room, { type: "clear_canvas" });
        broadcastRoomSnapshot(room);
        broadcastRoomList();
        break;
      }
      case "choose_word": {
        const room = rooms.get(client.roomCode);
        if (!room) return;
        const word = String(data.word || "").trim();
        if (room.turnState.phase === "CHOOSING_WORD" && room.turnState.drawerId === clientId && word) {
          beginDrawingPhase(room, word);
        }
        break;
      }
      case "stroke_start": {
        const room = rooms.get(client.roomCode);
        if (!room || !data.stroke) return;
        if (room.turnState.drawerId === clientId && room.turnState.phase === "DRAWING") {
          room.strokes.push(data.stroke);
          broadcastToRoom(room, { type: "stroke_start", stroke: data.stroke }, clientId);
        }
        break;
      }
      case "stroke_move": {
        const room = rooms.get(client.roomCode);
        if (!room || !Array.isArray(data.points)) return;
        if (room.turnState.drawerId === clientId && room.turnState.phase === "DRAWING") {
          const s = room.strokes.find((st) => st.id === data.strokeId);
          if (s) s.points.push(...data.points);
          broadcastToRoom(
            room,
            { type: "stroke_move", strokeId: data.strokeId, points: data.points },
            clientId
          );
        }
        break;
      }
      case "stroke_end": {
        const room = rooms.get(client.roomCode);
        if (!room) return;
        if (room.turnState.drawerId === clientId && room.turnState.phase === "DRAWING") {
          broadcastToRoom(room, { type: "stroke_end", strokeId: data.strokeId }, clientId);
        }
        break;
      }
      case "undo_stroke": {
        const room = rooms.get(client.roomCode);
        if (!room) return;
        if (room.turnState.drawerId === clientId && room.strokes.length > 0) {
          const removed = room.strokes.pop();
          broadcastToRoom(room, { type: "undo_stroke", strokeId: removed.id });
        }
        break;
      }
      case "clear_canvas": {
        const room = rooms.get(client.roomCode);
        if (!room) return;
        if (room.turnState.drawerId === clientId) {
          room.strokes = [];
          broadcastToRoom(room, { type: "clear_canvas" });
        }
        break;
      }
      case "leave_room": {
        leaveRoom(client);
        break;
      }
    }
  });

  ws.on("close", () => {
    leaveRoom(client);
    clients.delete(clientId);
  });
});

server.listen(PORT, "0.0.0.0", () => {
  console.log(`Scribbles WebSocket server listening on 0.0.0.0:${PORT}`);
});
