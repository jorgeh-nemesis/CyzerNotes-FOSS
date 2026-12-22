package com.cyzer.cyzernotes.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class PlainTextToolsTest {
    @Test fun wrapSelectionAddsMarkersAroundText() {
        val edit = PlainTextTools.wrap("hello world", 6, 11, "**")
        assertEquals("hello **world**", edit.text)
        assertEquals(8, edit.selectionStart)
        assertEquals(13, edit.selectionEnd)
    }

    @Test fun wrapEmptySelectionPlacesCursorBetweenMarkers() {
        val edit = PlainTextTools.wrap("abc", 3, 3, "*")
        assertEquals("abc**", edit.text)
        assertEquals(4, edit.selectionStart)
    }

    @Test fun bulletPrefixesEachSelectedLine() {
        val edit = PlainTextTools.bullet("um\ndois", 0, 8)
        assertEquals("- um\n- dois", edit.text)
    }

    @Test fun numberedListIncrements() {
        val edit = PlainTextTools.numbered("um\ndois\ntres", 0, 14)
        assertEquals("1. um\n2. dois\n3. tres", edit.text)
    }

    @Test fun findMatchesRespectsCase() {
        assertEquals(3, PlainTextTools.findMatches("Casa casa CASA", "casa", false).size)
        assertEquals(1, PlainTextTools.findMatches("Casa casa CASA", "casa", true).size)
    }

    @Test fun replaceAllEscapesReplacementAndRegex() {
        assertEquals("a-a-a", PlainTextTools.replaceAll("a.a.a", ".", "-", true))
        assertEquals("x $ y", PlainTextTools.replaceAll("x a y", "a", "$", true))
    }

    @Test fun caseTransformsSelection() {
        val upper = PlainTextTools.changeCase("hello world", 0, 5, PlainTextTools.CaseMode.UPPER)
        assertEquals("HELLO world", upper.text)
        val sentence = PlainTextTools.changeCase("hello WORLD", 0, 0, PlainTextTools.CaseMode.SENTENCE)
        assertEquals("Hello world", sentence.text)
    }

    @Test fun lineToolsSortDedupeAndDropBlankLines() {
        assertEquals("a\nb\nc", PlainTextTools.sortLines("c\na\nb", 0, 0).text)
        assertEquals("a\nb", PlainTextTools.removeDuplicateLines("a\nb\na\nb", 0, 0).text)
        assertEquals("a\nb", PlainTextTools.removeBlankLines("a\n\n\nb\n", 0, 0).text)
    }

    @Test fun autoContinueContinuesBulletAndNumberedLists() {
        val bullet = PlainTextTools.autoContinueList("- item", "- item\n")
        assertNotNull(bullet)
        assertEquals("- item\n- ", bullet!!.text)

        val numbered = PlainTextTools.autoContinueList("3. item", "3. item\n")
        assertNotNull(numbered)
        assertEquals("3. item\n4. ", numbered!!.text)

        val checklist = PlainTextTools.autoContinueList("- [ ] item", "- [ ] item\n")
        assertNotNull(checklist)
        assertEquals("- [ ] item\n- [ ] ", checklist!!.text)
    }

    @Test fun autoContinueDoesNotRewritePasteOrExitEmptyItem() {
        assertNull(PlainTextTools.autoContinueList("a", "a\nb\nc"))
        val exit = PlainTextTools.autoContinueList("- item\n- ", "- item\n- \n")
        assertNotNull(exit)
        assertEquals("- item\n", exit!!.text)
    }

    @Test fun wordCountAndReadingTime() {
        assertEquals(3, PlainTextTools.wordCount("uma frase curta"))
        assertEquals(0, PlainTextTools.readingMinutes(""))
        assertEquals(1, PlainTextTools.readingMinutes("uma frase curta"))
    }
}
