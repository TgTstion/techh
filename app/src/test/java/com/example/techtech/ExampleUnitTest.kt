package com.example.techtech

import org.junit.Test

import org.junit.Assert.*

/**
 * Example local unit test, which will execute on the development machine (host).
 *
 * See [testing documentation](http://d.android.com/tools/testing).
 */
class ExampleUnitTest {
    @Test
    fun addition_isCorrect() {
        assertEquals(4, 2 + 2)
    }

    @Test
    fun checker_goodSentence() {
        val problems = SentenceChecker.check("We deployed the new version on Friday.", "deploy")
        assertTrue(problems.isEmpty())
    }

    @Test
    fun checker_noWord() {
        val problems = SentenceChecker.check("We released the new version on Friday.", "deploy")
        assertEquals(1, problems.size)
    }

    private val testTopics = listOf(
        Topic("Gaming", listOf("game", "gaming"), listOf(
            WordCard("GG", "", "good game", "slang", "", "", "", ""),
            WordCard("nerf", "", "make weaker", "slang", "", "", "", ""),
            WordCard("buff", "", "make stronger", "slang", "", "", "", "")
        )),
        Topic("Social media slang", listOf("social", "media", "slang"), emptyList()),
        Topic("Dublin pub slang", listOf("dublin", "pub", "slang"), emptyList())
    )

    @Test
    fun findTopic_byKeyword() {
        assertEquals("Gaming", WordBank.findTopic(testTopics, "gaming chat")?.name)
        assertEquals("Social media slang", WordBank.findTopic(testTopics, "social media slang")?.name)
        assertNull(WordBank.findTopic(testTopics, "cooking"))
    }

    @Test
    fun pickWords_skipsSaved() {
        val picked = WordBank.pickWords(testTopics[0], 5, setOf("gg"))
        assertEquals(2, picked.size)
        assertFalse(picked.any { it.word == "GG" })
    }
}
