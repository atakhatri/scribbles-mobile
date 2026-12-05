package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.model.AvatarConfig
import com.example.ui.theme.LocalScribblesColors
import com.example.ui.theme.PopCoral
import com.example.ui.theme.PopTeal
import com.example.ui.theme.SplashOrange
import com.example.ui.theme.SunnyYellow
import com.example.ui.theme.scribblesTextFieldColors

private val AvatarBgColors = listOf(
    Color(0xFF14B8A6), // Teal
    Color(0xFFF59E0B), // Orange
    Color(0xFFFF595E), // Coral
    Color(0xFF8B5CF6), // Violet
    Color(0xFF3B82F6), // Sky
    Color(0xFF22C55E), // Emerald
    Color(0xFFEC4899), // Pink
    Color(0xFF05203D), // Ink Navy
)

private val AvatarSkinColors = listOf(
    Color(0xFFFDE2C4),
    Color(0xFFF6C69B),
    Color(0xFFE5A472),
    Color(0xFFC67E4B),
    Color(0xFF8D5524),
    Color(0xFF5A3317),
)

private val AvatarHairColors = listOf(
    Color(0xFF18181B),
    Color(0xFF78350F),
    Color(0xFFD97706),
    Color(0xFFEF4444),
    Color(0xFF2563EB),
    Color(0xFF7C3AED),
    Color(0xFFEC4899),
    Color(0xFFE2E8F0),
)

@Composable
fun AvatarGraphic(
    avatar: AvatarConfig,
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
    borderColor: Color = LocalScribblesColors.current.inkBorder,
    borderWidth: Dp = 2.dp,
) {
    val bgColor = AvatarBgColors[avatar.bgIndex.mod(AvatarBgColors.size)]
    val skinColor = AvatarSkinColors[avatar.skinIndex.mod(AvatarSkinColors.size)]
    val hairColor = AvatarHairColors[avatar.hairIndex.mod(AvatarHairColors.size)]
    val shirtColor = AvatarBgColors[(avatar.bgIndex + 3).mod(AvatarBgColors.size)]

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(bgColor)
            .border(borderWidth, borderColor, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val w = this.size.width
            val h = this.size.height
            val cx = w * 0.5f
            val ink = Color(0xFF131722)
            val outlinePx = (w * 0.032f).coerceAtLeast(1.4f)

            // Decorative ring shine
            drawCircle(
                color = Color.White.copy(alpha = 0.16f),
                radius = w * 0.36f,
                center = Offset(cx, h * 0.42f),
            )

            // Shoulders / shirt
            drawOval(
                color = shirtColor,
                topLeft = Offset(w * 0.18f, h * 0.70f),
                size = Size(w * 0.64f, h * 0.45f),
            )
            drawOval(
                color = ink,
                topLeft = Offset(w * 0.18f, h * 0.70f),
                size = Size(w * 0.64f, h * 0.45f),
                style = Stroke(width = outlinePx),
            )

            // Back hair for longer styles
            when (avatar.hairIndex.mod(AvatarConfig.HAIR_COUNT)) {
                1, 5 -> {
                    drawRoundRect(
                        color = hairColor,
                        topLeft = Offset(w * 0.22f, h * 0.22f),
                        size = Size(w * 0.56f, h * 0.52f),
                        cornerRadius = CornerRadius(w * 0.24f, w * 0.24f),
                    )
                }
            }

            // Head
            val headR = w * 0.245f
            val headY = h * 0.47f
            drawCircle(color = skinColor, radius = headR, center = Offset(cx, headY))
            drawCircle(
                color = ink,
                radius = headR,
                center = Offset(cx, headY),
                style = Stroke(width = outlinePx),
            )

            // Hair top
            when (avatar.hairIndex.mod(AvatarConfig.HAIR_COUNT)) {
                0 -> {
                    // Spiky tuft
                    val spike = Path().apply {
                        moveTo(cx - headR * 0.8f, headY - headR * 0.35f)
                        lineTo(cx - headR * 0.5f, headY - headR * 1.25f)
                        lineTo(cx - headR * 0.1f, headY - headR * 0.85f)
                        lineTo(cx + headR * 0.2f, headY - headR * 1.35f)
                        lineTo(cx + headR * 0.5f, headY - headR * 0.85f)
                        lineTo(cx + headR * 0.85f, headY - headR * 1.15f)
                        lineTo(cx + headR * 0.85f, headY - headR * 0.3f)
                        close()
                    }
                    drawPath(spike, color = hairColor)
                    drawPath(spike, color = ink, style = Stroke(width = outlinePx, join = StrokeJoin.Round))
                }
                1, 2, 5 -> {
                    // Swoop bangs
                    drawArc(
                        color = hairColor,
                        startAngle = 180f,
                        sweepAngle = 180f,
                        useCenter = true,
                        topLeft = Offset(cx - headR * 1.04f, headY - headR * 1.10f),
                        size = Size(headR * 2.08f, headR * 1.25f),
                    )
                    drawArc(
                        color = ink,
                        startAngle = 180f,
                        sweepAngle = 180f,
                        useCenter = false,
                        topLeft = Offset(cx - headR * 1.04f, headY - headR * 1.10f),
                        size = Size(headR * 2.08f, headR * 1.25f),
                        style = Stroke(width = outlinePx),
                    )
                }
                3, 6 -> {
                    // Curly puffs
                    listOf(-0.6f, 0f, 0.6f).forEach { dx ->
                        drawCircle(
                            color = hairColor,
                            radius = headR * 0.45f,
                            center = Offset(cx + headR * dx, headY - headR * 0.85f),
                        )
                    }
                }
                4 -> {
                    // Side mohawk
                    drawRoundRect(
                        color = hairColor,
                        topLeft = Offset(cx - headR * 0.25f, headY - headR * 1.38f),
                        size = Size(headR * 0.5f, headR * 0.6f),
                        cornerRadius = CornerRadius(w * 0.08f, w * 0.08f),
                    )
                }
                else -> Unit // Bald/clean shine
            }

            // Eyes
            val eyeY = headY - headR * 0.06f
            val eyeDx = headR * 0.38f
            val eyeR = headR * 0.13f
            when (avatar.eyesIndex.mod(AvatarConfig.EYES_COUNT)) {
                0 -> { // Classic dots with shine
                    listOf(-eyeDx, eyeDx).forEach { dx ->
                        drawCircle(ink, radius = eyeR, center = Offset(cx + dx, eyeY))
                        drawCircle(Color.White, radius = eyeR * 0.38f, center = Offset(cx + dx - eyeR * 0.3f, eyeY - eyeR * 0.3f))
                    }
                }
                1 -> { // Happy arcs
                    listOf(-eyeDx, eyeDx).forEach { dx ->
                        drawArc(
                            color = ink,
                            startAngle = 190f,
                            sweepAngle = 160f,
                            useCenter = false,
                            topLeft = Offset(cx + dx - eyeR * 1.2f, eyeY - eyeR * 0.8f),
                            size = Size(eyeR * 2.4f, eyeR * 1.8f),
                            style = Stroke(width = outlinePx, cap = StrokeCap.Round),
                        )
                    }
                }
                2 -> { // Big anime eyes
                    listOf(-eyeDx, eyeDx).forEach { dx ->
                        drawCircle(Color.White, radius = eyeR * 1.45f, center = Offset(cx + dx, eyeY))
                        drawCircle(ink, radius = eyeR * 0.9f, center = Offset(cx + dx, eyeY))
                        drawCircle(Color.White, radius = eyeR * 0.35f, center = Offset(cx + dx + eyeR * 0.25f, eyeY - eyeR * 0.25f))
                    }
                }
                3 -> { // Wink
                    drawCircle(ink, radius = eyeR, center = Offset(cx - eyeDx, eyeY))
                    drawLine(
                        color = ink,
                        start = Offset(cx + eyeDx - eyeR * 1.2f, eyeY),
                        end = Offset(cx + eyeDx + eyeR * 1.2f, eyeY),
                        strokeWidth = outlinePx,
                        cap = StrokeCap.Round,
                    )
                }
                4 -> { // Star-struck eyes
                    listOf(-eyeDx, eyeDx).forEach { dx ->
                        drawCircle(SunnyYellow, radius = eyeR * 1.35f, center = Offset(cx + dx, eyeY))
                        drawCircle(ink, radius = eyeR * 0.6f, center = Offset(cx + dx, eyeY))
                    }
                }
                else -> { // Chill brows
                    listOf(-eyeDx, eyeDx).forEach { dx ->
                        drawCircle(ink, radius = eyeR * 0.95f, center = Offset(cx + dx, eyeY + eyeR * 0.2f))
                        drawLine(
                            color = ink,
                            start = Offset(cx + dx - eyeR * 1.3f, eyeY - eyeR * 0.7f),
                            end = Offset(cx + dx + eyeR * 1.3f, eyeY - eyeR * 0.7f),
                            strokeWidth = outlinePx,
                            cap = StrokeCap.Round,
                        )
                    }
                }
            }

            // Mouth
            val mouthY = headY + headR * 0.34f
            when (avatar.mouthIndex.mod(AvatarConfig.MOUTH_COUNT)) {
                0 -> { // Big grin
                    drawArc(
                        color = Color.White,
                        startAngle = 0f,
                        sweepAngle = 180f,
                        useCenter = true,
                        topLeft = Offset(cx - headR * 0.36f, mouthY - headR * 0.14f),
                        size = Size(headR * 0.72f, headR * 0.42f),
                    )
                    drawArc(
                        color = ink,
                        startAngle = 0f,
                        sweepAngle = 180f,
                        useCenter = true,
                        topLeft = Offset(cx - headR * 0.36f, mouthY - headR * 0.14f),
                        size = Size(headR * 0.72f, headR * 0.42f),
                        style = Stroke(width = outlinePx * 0.85f),
                    )
                }
                1 -> { // Cute smile
                    drawArc(
                        color = ink,
                        startAngle = 15f,
                        sweepAngle = 150f,
                        useCenter = false,
                        topLeft = Offset(cx - headR * 0.28f, mouthY - headR * 0.18f),
                        size = Size(headR * 0.56f, headR * 0.32f),
                        style = Stroke(width = outlinePx, cap = StrokeCap.Round),
                    )
                }
                2 -> { // Surprised O
                    drawCircle(
                        color = PopCoral,
                        radius = headR * 0.16f,
                        center = Offset(cx, mouthY + headR * 0.05f),
                    )
                    drawCircle(
                        color = ink,
                        radius = headR * 0.16f,
                        center = Offset(cx, mouthY + headR * 0.05f),
                        style = Stroke(width = outlinePx * 0.85f),
                    )
                }
                3 -> { // Smirk
                    drawLine(
                        color = ink,
                        start = Offset(cx - headR * 0.22f, mouthY + headR * 0.04f),
                        end = Offset(cx + headR * 0.24f, mouthY - headR * 0.06f),
                        strokeWidth = outlinePx,
                        cap = StrokeCap.Round,
                    )
                }
                4 -> { // Tongue out
                    drawArc(
                        color = PopCoral,
                        startAngle = 0f,
                        sweepAngle = 180f,
                        useCenter = true,
                        topLeft = Offset(cx - headR * 0.22f, mouthY - headR * 0.04f),
                        size = Size(headR * 0.44f, headR * 0.36f),
                    )
                    drawLine(
                        color = ink,
                        start = Offset(cx - headR * 0.28f, mouthY),
                        end = Offset(cx + headR * 0.28f, mouthY),
                        strokeWidth = outlinePx,
                        cap = StrokeCap.Round,
                    )
                }
                else -> { // Cat :3 mouth
                    drawArc(
                        color = ink,
                        startAngle = 0f,
                        sweepAngle = 180f,
                        useCenter = false,
                        topLeft = Offset(cx - headR * 0.26f, mouthY - headR * 0.05f),
                        size = Size(headR * 0.26f, headR * 0.18f),
                        style = Stroke(width = outlinePx * 0.9f, cap = StrokeCap.Round),
                    )
                    drawArc(
                        color = ink,
                        startAngle = 0f,
                        sweepAngle = 180f,
                        useCenter = false,
                        topLeft = Offset(cx, mouthY - headR * 0.05f),
                        size = Size(headR * 0.26f, headR * 0.18f),
                        style = Stroke(width = outlinePx * 0.9f, cap = StrokeCap.Round),
                    )
                }
            }

            // Accessories
            when (avatar.accessoryIndex.mod(AvatarConfig.ACCESSORY_COUNT)) {
                1 -> { // Cool glasses
                    listOf(-eyeDx, eyeDx).forEach { dx ->
                        drawRoundRect(
                            color = ink.copy(alpha = 0.22f),
                            topLeft = Offset(cx + dx - headR * 0.22f, eyeY - headR * 0.17f),
                            size = Size(headR * 0.44f, headR * 0.34f),
                            cornerRadius = CornerRadius(4f, 4f),
                        )
                        drawRoundRect(
                            color = ink,
                            topLeft = Offset(cx + dx - headR * 0.22f, eyeY - headR * 0.17f),
                            size = Size(headR * 0.44f, headR * 0.34f),
                            cornerRadius = CornerRadius(4f, 4f),
                            style = Stroke(width = outlinePx * 0.9f),
                        )
                    }
                    drawLine(
                        color = ink,
                        start = Offset(cx - eyeDx + headR * 0.22f, eyeY),
                        end = Offset(cx + eyeDx - headR * 0.22f, eyeY),
                        strokeWidth = outlinePx * 0.9f,
                    )
                }
                2 -> { // Mini gold crown
                    val crown = Path().apply {
                        moveTo(cx - headR * 0.46f, headY - headR * 0.95f)
                        lineTo(cx - headR * 0.40f, headY - headR * 1.42f)
                        lineTo(cx - headR * 0.15f, headY - headR * 1.15f)
                        lineTo(cx, headY - headR * 1.50f)
                        lineTo(cx + headR * 0.15f, headY - headR * 1.15f)
                        lineTo(cx + headR * 0.40f, headY - headR * 1.42f)
                        lineTo(cx + headR * 0.46f, headY - headR * 0.95f)
                        close()
                    }
                    drawPath(crown, color = SunnyYellow)
                    drawPath(crown, color = ink, style = Stroke(width = outlinePx * 0.85f, join = StrokeJoin.Round))
                }
                3 -> { // Rosy cheeks
                    drawCircle(PopCoral.copy(alpha = 0.45f), radius = headR * 0.16f, center = Offset(cx - headR * 0.56f, headY + headR * 0.18f))
                    drawCircle(PopCoral.copy(alpha = 0.45f), radius = headR * 0.16f, center = Offset(cx + headR * 0.56f, headY + headR * 0.18f))
                }
                4 -> { // Headphones
                    drawArc(
                        color = PopTeal,
                        startAngle = 180f,
                        sweepAngle = 180f,
                        useCenter = false,
                        topLeft = Offset(cx - headR * 1.12f, headY - headR * 1.12f),
                        size = Size(headR * 2.24f, headR * 2.1f),
                        style = Stroke(width = outlinePx * 1.5f),
                    )
                    drawRoundRect(
                        color = PopCoral,
                        topLeft = Offset(cx - headR * 1.24f, headY - headR * 0.25f),
                        size = Size(headR * 0.26f, headR * 0.56f),
                        cornerRadius = CornerRadius(6f, 6f),
                    )
                    drawRoundRect(
                        color = PopCoral,
                        topLeft = Offset(cx + headR * 0.98f, headY - headR * 0.25f),
                        size = Size(headR * 0.26f, headR * 0.56f),
                        cornerRadius = CornerRadius(6f, 6f),
                    )
                }
                5 -> { // Artist beret
                    drawOval(
                        color = PopCoral,
                        topLeft = Offset(cx - headR * 0.72f, headY - headR * 1.34f),
                        size = Size(headR * 1.44f, headR * 0.55f),
                    )
                    drawOval(
                        color = ink,
                        topLeft = Offset(cx - headR * 0.72f, headY - headR * 1.34f),
                        size = Size(headR * 1.44f, headR * 0.55f),
                        style = Stroke(width = outlinePx * 0.85f),
                    )
                }
            }
        }
    }
}

@Composable
fun AvatarBuilderDialog(
    initialNickname: String,
    initialAvatar: AvatarConfig,
    onDismiss: () -> Unit,
    onSave: (nickname: String, avatar: AvatarConfig) -> Unit,
) {
    var nickname by remember(initialNickname) { mutableStateOf(initialNickname) }
    var avatar by remember(initialAvatar) { mutableStateOf(initialAvatar) }
    var selectedCategory by remember { mutableIntStateOf(0) }

    val categories = listOf("Color", "Skin", "Hair", "Eyes", "Mouth", "Style")

    Dialog(onDismissRequest = onDismiss) {
        GameCard(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(18.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Avatar Studio",
                    style = MaterialTheme.typography.headlineMedium,
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        Icons.Filled.Close,
                        contentDescription = "Close",
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                AvatarGraphic(avatar = avatar, size = 84.dp, borderWidth = 3.dp)
                Column(modifier = Modifier.weight(1f)) {
                    OutlinedTextField(
                        value = nickname,
                        onValueChange = { if (it.length <= 18) nickname = it },
                        label = { Text("Nickname") },
                        singleLine = true,
                        colors = scribblesTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dialog_nickname_input"),
                    )
                    Spacer(Modifier.height(8.dp))
                    Surface(
                        onClick = { avatar = AvatarConfig.random() },
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        border = BorderStroke(1.5.dp, LocalScribblesColors.current.inkBorder),
                        modifier = Modifier.testTag("dialog_randomize_avatar"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                Icons.Filled.Casino,
                                contentDescription = stringResource(R.string.cd_randomize_avatar),
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "Randomize",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                categories.forEachIndexed { idx, label ->
                    val selected = selectedCategory == idx
                    Surface(
                        onClick = { selectedCategory = idx },
                        shape = RoundedCornerShape(50),
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(
                            1.5.dp,
                            if (selected) LocalScribblesColors.current.inkBorder else Color.Transparent,
                        ),
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            val optionCount = when (selectedCategory) {
                0 -> AvatarConfig.BG_COUNT
                1 -> AvatarConfig.SKIN_COUNT
                2 -> AvatarConfig.HAIR_COUNT
                3 -> AvatarConfig.EYES_COUNT
                4 -> AvatarConfig.MOUTH_COUNT
                else -> AvatarConfig.ACCESSORY_COUNT
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                for (i in 0 until optionCount) {
                    val previewAvatar = when (selectedCategory) {
                        0 -> avatar.copy(bgIndex = i)
                        1 -> avatar.copy(skinIndex = i)
                        2 -> avatar.copy(hairIndex = i)
                        3 -> avatar.copy(eyesIndex = i)
                        4 -> avatar.copy(mouthIndex = i)
                        else -> avatar.copy(accessoryIndex = i)
                    }
                    val isPicked = when (selectedCategory) {
                        0 -> avatar.bgIndex == i
                        1 -> avatar.skinIndex == i
                        2 -> avatar.hairIndex == i
                        3 -> avatar.eyesIndex == i
                        4 -> avatar.mouthIndex == i
                        else -> avatar.accessoryIndex == i
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (isPicked) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceVariant
                            )
                            .border(
                                width = if (isPicked) 2.dp else 1.dp,
                                color = if (isPicked) SplashOrange else Color.Transparent,
                                shape = RoundedCornerShape(14.dp),
                            )
                            .clickable { avatar = previewAvatar }
                            .padding(6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        AvatarGraphic(avatar = previewAvatar, size = 48.dp, borderWidth = 1.5.dp)
                    }
                }
            }

            Spacer(Modifier.height(18.dp))

            ArcadeButton(
                onClick = { onSave(nickname, avatar) },
                containerColor = PopTeal,
                contentColor = Color.White,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("save_profile_button"),
            ) {
                Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Save Look",
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}
