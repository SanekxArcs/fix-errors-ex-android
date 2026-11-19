package com.sanekxarcs.fixerrors

import com.sanekxarcs.fixerrors.core.Learning
import com.sanekxarcs.fixerrors.core.Mistakes
import com.sanekxarcs.fixerrors.core.TextOps
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CoreTest {
    @Test
    fun translitSwapsLatinTypedInUkrainianLayout() {
        assertEquals("привіт", TextOps.translitKeyboard("ghbdsn"))
        assertEquals("hello", TextOps.translitKeyboard("руддщ"))
        assertEquals("123 !?", TextOps.translitKeyboard("123 !?"))
    }

    @Test
    fun edgeWhitespaceOfTheSelectionIsKept() {
        assertEquals(" fixed ", TextOps.matchEdgeWhitespace(" word ", "fixed"))
        assertEquals("fixed\n", TextOps.matchEdgeWhitespace("word\n", "  fixed  "))
    }

    @Test
    fun surroundingQuotesAreStripped() {
        assertEquals("text", TextOps.stripSurroundingQuotes("\"text\""))
        assertEquals("it's", TextOps.stripSurroundingQuotes("it's"))
    }

    @Test
    fun tokensJoinBackToTheText() {
        val text = "Привіт, world!  It's a well-known  fact…\n"
        assertEquals(text, Learning.tokenize(text).joinToString(""))
    }

    @Test
    fun grammarFixIsSummarised() {
        assertEquals("Done! 1 fix: teh → the", Learning.fixSummaryMessage("teh cat", "the cat"))
        assertEquals("Done! Nothing needed fixing.", Learning.fixSummaryMessage("the cat", "the cat"))
    }

    @Test
    fun rewriteIsNotTreatedAsCorrections() {
        val result = Learning.extractCorrections("see you tomorrow at noon", "Dear Sir, I look forward to our meeting.")
        assertNotNull(result)
        assertTrue(result!!.similarity < Learning.MIN_SIMILARITY)
        assertEquals("Done!", Learning.fixSummaryMessage("see you tomorrow at noon", "Dear Sir, I look forward to our meeting."))
    }

    @Test
    fun mistakesDictionaryCountsRepeatedCorrections() {
        val mistakes = Mistakes()
        Learning.addEdit(mistakes, "teh cat sat", "the cat sat", "2026-01-01T00:00:00Z")
        Learning.addEdit(mistakes, "teh dog ran", "the dog ran", "2026-01-02T00:00:00Z")
        assertEquals(2, mistakes.analyzed)
        val top = Learning.topMistakes(mistakes)
        assertEquals(1, top.size)
        assertEquals("spelling", top[0].kind)
        assertEquals(2, top[0].count)
        assertEquals("2026-01-02T00:00:00Z", top[0].last)
    }
}
