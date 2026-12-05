package com.example.data

import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

object WordBank {

    private val fallbackWords: List<String> = listOf(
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
    )

    private val blockedTerms = setOf(
        "wikipedia", "main page", "special", "youtube", "porn", "sex", "xxx",
        "nsfw", "death", "deaths", "murder", "kill", "suicide", "list", "index",
        "category", "portal", "undefined", "null", "reddit", "google", "search"
    )

    private val stopWords = setOf(
        "the", "and", "for", "with", "from", "that", "this", "what", "when",
        "where", "which", "who", "how", "why", "into", "about", "after", "before",
        "your", "their", "there", "have", "has", "been", "were", "they", "just",
        "like", "more", "most", "very", "some", "make", "made", "today", "people"
    )

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(4, TimeUnit.SECONDS)
        .build()

    @Volatile
    private var dynamicWords: List<String> = fallbackWords

    @Volatile
    private var lastFetchTimeMs: Long = 0L

    private fun standardizeWord(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val cleaned = raw
            .replace(Regex("[_/]+"), " ")
            .replace(Regex("[^a-zA-Z0-9 ]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        if (cleaned.length !in 3..18) return null
        val parts = cleaned.split(" ")
        if (parts.size > 2) return null
        if (Regex("\\d{3,}").containsMatchIn(cleaned)) return null

        val lower = cleaned.lowercase(Locale.US)
        if (blockedTerms.any { lower.contains(it) }) return null
        if (parts.size == 1 && lower in stopWords) return null
        if (parts.any { it.length < 2 }) return null

        return parts.joinToString(" ") { part ->
            part.lowercase(Locale.US).replaceFirstChar { it.titlecase(Locale.US) }
        }
    }

    private fun fetchBody(url: String): String? = runCatching {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "ScribblesAndroid/1.0")
            .build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) null else resp.body?.string()
        }
    }.getOrNull()

    fun refreshOnlineTrendsBlocking() {
        val collected = linkedSetOf<String>()
        collected.addAll(fallbackWords)

        // 1. Datamuse visual & pop-culture topics
        val topics = listOf("gaming", "meme", "food", "animals", "space", "music", "movies", "sports", "fashion", "technology")
            .shuffled()
            .take(3)
        for (topic in topics) {
            val body = fetchBody("https://api.datamuse.com/words?topics=$topic&md=p&max=30") ?: continue
            runCatching {
                val arr = JSONArray(body)
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val tags = obj.optJSONArray("tags")
                    val isNoun = tags == null || (0 until tags.length()).any { tags.optString(it) == "n" }
                    if (isNoun) {
                        standardizeWord(obj.optString("word"))?.let { collected.add(it) }
                    }
                }
            }
        }

        // 2. Wikimedia Top Trending Pageviews (yesterday UTC)
        val yesterday = Date(System.currentTimeMillis() - 24L * 60L * 60L * 1000L)
        val fmt = SimpleDateFormat("yyyy/MM/dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val wikiBody = fetchBody(
            "https://wikimedia.org/api/rest_v1/metrics/pageviews/top/en.wikipedia/all-access/${fmt.format(yesterday)}"
        )
        if (wikiBody != null) {
            runCatching {
                val articles = JSONObject(wikiBody)
                    .optJSONArray("items")
                    ?.optJSONObject(0)
                    ?.optJSONArray("articles")
                if (articles != null) {
                    val limit = minOf(articles.length(), 100)
                    for (i in 0 until limit) {
                        val art = articles.optJSONObject(i)?.optString("article")
                        standardizeWord(art)?.let { collected.add(it) }
                    }
                }
            }
        }

        // 3. Reddit Hot Pop-Culture Contexts
        listOf("memes", "gaming", "technology").forEach { sub ->
            val redditBody = fetchBody("https://www.reddit.com/r/$sub/hot.json?limit=20") ?: return@forEach
            runCatching {
                val children = JSONObject(redditBody)
                    .optJSONObject("data")
                    ?.optJSONArray("children") ?: return@runCatching
                for (i in 0 until children.length()) {
                    val title = children.optJSONObject(i)?.optJSONObject("data")?.optString("title").orEmpty()
                    title.split(Regex("\\s+")).forEach { token ->
                        if (Regex("^[A-Z][a-z]{3,14}$").matches(token)) {
                            standardizeWord(token)?.let { collected.add(it) }
                        }
                    }
                }
            }
        }

        // 4. Random Word API
        val randBody = fetchBody("https://random-word-api.herokuapp.com/word?number=30")
        if (randBody != null) {
            runCatching {
                val arr = JSONArray(randBody)
                for (i in 0 until arr.length()) {
                    standardizeWord(arr.optString(i))?.let { collected.add(it) }
                }
            }
        }

        dynamicWords = collected.toList()
        lastFetchTimeMs = System.currentTimeMillis()
    }

    fun pickChoices(exclude: Set<String>, count: Int = 4): List<String> {
        if (System.currentTimeMillis() - lastFetchTimeMs > 25 * 60 * 1000L) {
            Thread { refreshOnlineTrendsBlocking() }.start()
        }
        val currentPool = dynamicWords
        val pool = currentPool.filterNot { it in exclude }.ifEmpty { currentPool }
        return pool.shuffled().take(count)
    }

    fun buildMaskedWord(word: String, revealedIndices: Set<Int>): String {
        return word.mapIndexed { idx, ch ->
            when {
                ch == ' ' -> "  "
                idx in revealedIndices -> ch.uppercaseChar().toString()
                else -> "_"
            }
        }.joinToString(" ")
    }

    fun levenshtein(a: String, b: String): Int {
        val s1 = a.lowercase().trim()
        val s2 = b.lowercase().trim()
        val dp = Array(s1.length + 1) { IntArray(s2.length + 1) }
        for (i in 0..s1.length) dp[i][0] = i
        for (j in 0..s2.length) dp[0][j] = j
        for (i in 1..s1.length) {
            for (j in 1..s2.length) {
                val cost = if (s1[i - 1] == s2[j - 1]) 0 else 1
                dp[i][j] = minOf(
                    dp[i - 1][j] + 1,
                    dp[i][j - 1] + 1,
                    dp[i - 1][j - 1] + cost
                )
            }
        }
        return dp[s1.length][s2.length]
    }
}
