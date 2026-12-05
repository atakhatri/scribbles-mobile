package com.example.data

object WordBank {

    val allWords: List<String> = listOf(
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

    fun pickChoices(exclude: Set<String>): List<String> {
        val pool = allWords.filterNot { it in exclude }.ifEmpty { allWords }
        return pool.shuffled().take(3)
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
