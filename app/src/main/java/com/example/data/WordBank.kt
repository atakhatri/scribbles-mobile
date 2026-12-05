package com.example.data

import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.util.Locale
import java.util.concurrent.TimeUnit

object WordBank {

    // Easy, concrete, fun-to-draw words (objects, food, animals, pop-culture & trending icons)
    private val fallbackWords: List<String> = listOf(
        "Cat", "Dog", "Sun", "Moon", "Star", "Cloud", "Tree", "Flower",
        "House", "Castle", "Rocket", "Pizza", "Burger", "Taco", "Donut", "Cupcake",
        "Popcorn", "Ice Cream", "Boba Tea", "Sushi", "Avocado", "Banana", "Apple", "Cookie",
        "Coffee", "Hot Dog", "Pancakes", "Cake", "Robot", "Alien", "Ghost", "Ninja",
        "Pirate", "Wizard", "Mermaid", "Dragon", "Unicorn", "Penguin", "Flamingo", "Octopus",
        "Duck", "Frog", "Owl", "Shark", "Whale", "Butterfly", "Dinosaur", "Cactus",
        "Mushroom", "Rainbow", "Volcano", "Tornado", "Campfire", "Snowman", "Crown", "Trophy",
        "Guitar", "Drum", "Balloon", "Umbrella", "Sailboat", "Bicycle", "Train", "Plane",
        "Submarine", "Spaceship", "Car", "Bus", "Camera", "Laptop", "Gamepad", "Headphones",
        "Sunglasses", "Backpack", "Sneakers", "Hoodie", "Key", "Clock", "Book", "Lamp",
        "Chair", "Teapot", "Anchor", "Emoji", "Selfie", "Drone", "Skateboard", "Sandcastle"
    )

    private val blockedTerms = setOf(
        "wikipedia", "youtube", "porn", "sex", "xxx", "nsfw", "death", "murder",
        "kill", "suicide", "reddit", "google", "search", "system", "theory",
        "policy", "history", "society", "process", "concept", "problem", "issue",
        "market", "percent", "number", "amount", "people", "person", "family",
        "friend", "player", "thing", "stuff", "place", "event", "state", "group"
    )

    private val abstractSuffixes = listOf(
        "tion", "sion", "ment", "ness", "ity", "ism", "ology", "graphy",
        "ance", "ence", "ship", "ward", "ical", "able", "ible", "uous", "ize"
    )

    private val stopWords = setOf(
        "the", "and", "for", "with", "from", "that", "this", "what", "when",
        "where", "which", "who", "how", "why", "into", "about", "after", "before",
        "your", "their", "there", "have", "has", "been", "were", "they", "just",
        "like", "more", "most", "very", "some", "make", "made", "today", "good"
    )

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(4, TimeUnit.SECONDS)
        .build()

    @Volatile
    private var dynamicWords: List<String> = fallbackWords

    @Volatile
    private var lastFetchTimeMs: Long = 0L

    private fun standardizeDrawableWord(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val cleaned = raw
            .replace(Regex("[_/]+"), " ")
            .replace(Regex("[^a-zA-Z ]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        if (cleaned.length !in 3..12) return null
        val parts = cleaned.split(" ")
        if (parts.size > 2) return null

        val lower = cleaned.lowercase(Locale.US)
        if (blockedTerms.any { lower.contains(it) }) return null
        if (parts.size == 1 && lower in stopWords) return null
        if (parts.any { it.length < 2 }) return null
        if (parts.any { p -> abstractSuffixes.any { suf -> p.length > suf.length + 2 && p.lowercase(Locale.US).endsWith(suf) } }) {
            return null
        }

        return parts.joinToString(" ") { part ->
            part.lowercase(Locale.US).replaceFirstChar { it.titlecase(Locale.US) }
        }
    }

    private fun fetchBody(url: String): String? = runCatching {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "ScribblesAndroid/1.2")
            .build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) null else resp.body?.string()
        }
    }.getOrNull()

    fun refreshOnlineTrendsBlocking() {
        val collected = linkedSetOf<String>()
        collected.addAll(fallbackWords)

        // Source 1: Concrete visual & pop-culture nouns via Datamuse topics
        val visualTopics = listOf(
            "animals", "food", "toys", "vehicles", "sports",
            "kitchen", "clothing", "music", "camping", "beach"
        ).shuffled().take(4)
        for (topic in visualTopics) {
            val body = fetchBody("https://api.datamuse.com/words?topics=$topic&md=p&max=35") ?: continue
            parseDatamuseNouns(body, collected)
        }

        // Source 2: Visual & social-context associations (cartoon, emoji, snack, costume)
        val visualConcepts = listOf("cartoon", "emoji", "snack", "costume").shuffled().take(2)
        for (concept in visualConcepts) {
            val body = fetchBody("https://api.datamuse.com/words?ml=$concept&md=p&max=30") ?: continue
            parseDatamuseNouns(body, collected)
        }

        dynamicWords = collected.toList()
        lastFetchTimeMs = System.currentTimeMillis()
    }

    private fun parseDatamuseNouns(body: String, target: MutableSet<String>) {
        runCatching {
            val arr = JSONArray(body)
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val tags = obj.optJSONArray("tags") ?: continue
                var hasNoun = false
                var isPropOrAdj = false
                for (j in 0 until tags.length()) {
                    when (tags.optString(j)) {
                        "n" -> hasNoun = true
                        "adj", "adv", "prop" -> isPropOrAdj = true
                    }
                }
                if (hasNoun && !isPropOrAdj) {
                    standardizeDrawableWord(obj.optString("word"))?.let { target.add(it) }
                }
            }
        }
    }

    fun pickChoices(exclude: Set<String>, count: Int = 3): List<String> {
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
