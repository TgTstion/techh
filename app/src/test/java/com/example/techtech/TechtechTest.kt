package com.example.techtech

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TechtechTest {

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

    @Test
    fun checkWord_shortSentence() {
        val problems = SentenceChecker.checkWord("deploy it", "deploy")
        assertEquals(1, problems.size)
    }

    @Test
    fun builtInDeck_found() {
        assertNotNull(BuiltInDecks.find("Dublin pub slang"))
        assertNull(BuiltInDecks.find("shop"))
    }

    @Test
    fun location_irelandGetsSlang() {
        val place = LocationHelper.Place("Cork", "Ireland", "IE")
        assertEquals("Dublin pub slang", LocationHelper.topicFor(place))
    }
}
