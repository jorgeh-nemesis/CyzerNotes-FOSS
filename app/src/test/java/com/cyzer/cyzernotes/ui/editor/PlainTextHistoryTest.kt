package com.cyzer.cyzernotes.ui.editor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlainTextHistoryTest {
    private fun snap(text: String, start: Int = text.length, end: Int = start) =
        TextSnapshot(text, start, end)

    @Test fun undoThenRedoThenUndoTogglesBetweenBothStates() {
        val history = PlainTextHistory()
        val before = snap("big text", 0, 8)
        val after = snap("", 0, 0)
        history.record(before, after, PlainEditKind.DISCRETE, nowMs = 10)

        assertTrue(history.canUndo)
        assertFalse(history.canRedo)

        val undone = history.undo(after)
        assertEquals(before, undone)
        assertFalse(history.canUndo)
        assertTrue(history.canRedo)

        val redone = history.redo(before)
        assertEquals(after, redone)
        assertTrue(history.canUndo)
        assertFalse(history.canRedo)

        val undoneAgain = history.undo(after)
        assertEquals(before, undoneAgain)
    }

    @Test fun onlyTheLastChangeIsRetained() {
        val history = PlainTextHistory()
        val s0 = snap("one")
        val s1 = snap("one two")
        val s2 = snap("one two three")
        history.record(s0, s1, PlainEditKind.DISCRETE, 0)
        history.record(s1, s2, PlainEditKind.DISCRETE, 10)

        assertEquals(s1, history.undo(s2))
    }

    @Test fun newEditAfterUndoDiscardsRedoAndRecordsItsOwnUndo() {
        val history = PlainTextHistory()
        val s0 = snap("alpha")
        val s1 = snap("")
        history.record(s0, s1, PlainEditKind.DISCRETE, 0)
        history.undo(s1)

        val s2 = snap("beta")
        history.record(s1, s2, PlainEditKind.DISCRETE, 20)

        assertTrue(history.canUndo)
        assertFalse(history.canRedo)
        assertEquals(s1, history.undo(s2))
        assertEquals(s2, history.redo(s1))
    }

    @Test fun emptyHistoryIgnoresUndoAndRedo() {
        val history = PlainTextHistory()
        val current = snap("abc")
        assertFalse(history.canUndo)
        assertFalse(history.canRedo)
        assertNull(history.undo(current))
        assertNull(history.redo(current))
    }

    @Test fun noOpTextChangesLeaveHistoryUntouched() {
        val history = PlainTextHistory()
        val s0 = snap("alpha")
        val s1 = snap("beta")
        history.record(s0, s1, PlainEditKind.DISCRETE, 0)
        history.undo(s1)

        // Selection-only/cursor move while in the undone state must keep redo available.
        history.record(snap("alpha", 5), snap("alpha", 1), PlainEditKind.DISCRETE, 100)
        history.record(snap("alpha", 1), snap("alpha", 3), PlainEditKind.TYPING, 5)
        assertFalse(history.canUndo)
        assertTrue(history.canRedo)
        assertEquals(s1, history.redo(s0))
    }

    @Test fun consecutiveTypingWithinWindowCoalescesIntoOneUndoStep() {
        val history = PlainTextHistory(burstWindowMs = 1000L)
        val s0 = snap("")
        val s1 = snap("a", 1)
        val s2 = snap("ab", 2)
        val s3 = snap("abc", 3)
        history.record(s0, s1, PlainEditKind.TYPING, 100)
        history.record(s1, s2, PlainEditKind.TYPING, 500)
        history.record(s2, s3, PlainEditKind.TYPING, 1000)

        assertEquals(s0, history.undo(s3))
        assertEquals(s3, history.redo(s0))
    }

    @Test fun typingAfterIdlePauseStartsANewUndoStep() {
        val history = PlainTextHistory(burstWindowMs = 1000L)
        val s0 = snap("")
        val s1 = snap("a", 1)
        val s2 = snap("ab", 2)
        history.record(s0, s1, PlainEditKind.TYPING, 0)
        history.record(s1, s2, PlainEditKind.TYPING, 1500)

        assertEquals(s1, history.undo(s2))
    }

    @Test fun lineBreakEndsTheTypingBurst() {
        val history = PlainTextHistory(burstWindowMs = 1000L)
        val s0 = snap("hello", 5)
        val s1 = snap("hello\n", 6)
        val s2 = snap("hello\nworld", 11)
        val s3 = snap("hello\nworld!", 12)
        history.record(s0, s1, PlainEditKind.TYPING, 100, endsBurst = true)
        history.record(s1, s2, PlainEditKind.TYPING, 200)
        history.record(s2, s3, PlainEditKind.TYPING, 300)

        // Even inside the time window, typing after the line break is a separate
        // change from the break itself.
        assertEquals(s1, history.undo(s3))
        assertEquals(s3, history.redo(s1))
    }

    @Test fun discreteEditEndsTypingBurstAndAlwaysRecordsOneChange() {
        val history = PlainTextHistory(burstWindowMs = 1000L)
        val s0 = snap("")
        val s1 = snap("abc", 3)
        val s2 = snap("**abc**", 7)
        val s3 = snap("**abc**d", 8)
        history.record(s0, s1, PlainEditKind.TYPING, 100)
        history.record(s1, s2, PlainEditKind.DISCRETE, 200)
        history.record(s2, s3, PlainEditKind.TYPING, 300)

        // The keystroke right after a toolbar action is its own change.
        assertEquals(s2, history.undo(s3))
        // Only one step is retained: the earlier states are gone.
        assertFalse(history.canUndo)
        assertEquals(s3, history.redo(s2))
        assertTrue(history.canUndo)
        assertFalse(history.canRedo)
    }

    @Test fun newTypingAfterUndoDiscardsRedo() {
        val history = PlainTextHistory()
        val s0 = snap("")
        val s1 = snap("a", 1)
        history.record(s0, s1, PlainEditKind.TYPING, 100)
        history.undo(s1)

        val s2 = snap("b", 1)
        history.record(s1, s2, PlainEditKind.TYPING, 200)
        assertTrue(history.canUndo)
        assertFalse(history.canRedo)
        assertEquals(s1, history.undo(s2))
    }

    @Test fun clearResetsBothDirectionsAndBurstState() {
        val history = PlainTextHistory()
        val s0 = snap("a")
        val s1 = snap("b")
        history.record(s0, s1, PlainEditKind.DISCRETE, 0)
        history.clear()
        assertFalse(history.canUndo)
        assertFalse(history.canRedo)
        assertNull(history.undo(s1))
    }

    @Test fun classifySingleCharacterInsertionAsTyping() {
        assertEquals(PlainInputKind.TYPING, classifyPlainInput("abc", 3, 3, "abcd"))
        assertEquals(PlainInputKind.TYPING, classifyPlainInput("abc", 1, 1, "aXbc"))
        assertEquals(PlainInputKind.TYPING, classifyPlainInput("", 0, 0, "a"))
    }

    @Test fun classifySingleCharacterDeletionAsTyping() {
        // Backspace before the cursor and forward delete after it.
        assertEquals(PlainInputKind.TYPING, classifyPlainInput("abcd", 4, 4, "abc"))
        assertEquals(PlainInputKind.TYPING, classifyPlainInput("abcd", 0, 0, "bcd"))
        assertEquals(PlainInputKind.TYPING, classifyPlainInput("a", 1, 1, ""))
    }

    @Test fun classifyNewlineInsertionAndAutoContinueAsLineBreak() {
        assertEquals(PlainInputKind.LINE_BREAK, classifyPlainInput("abc", 3, 3, "abc\n"))
        assertEquals(
            PlainInputKind.LINE_BREAK,
            classifyPlainInput("abc", 3, 3, "abc\n- ", autoContinuedList = true)
        )
        assertEquals(
            PlainInputKind.LINE_BREAK,
            classifyPlainInput("abc", 3, 3, "abc\n", autoContinuedList = true)
        )
    }

    @Test fun classifyPasteAndSelectionReplacementAsDiscrete() {
        assertEquals(PlainInputKind.DISCRETE, classifyPlainInput("", 0, 0, "pasted text"))
        assertEquals(PlainInputKind.DISCRETE, classifyPlainInput("abc", 0, 3, "x"))
        assertEquals(PlainInputKind.DISCRETE, classifyPlainInput("abc", 0, 3, ""))
        assertEquals(PlainInputKind.DISCRETE, classifyPlainInput("a\nb", 3, 3, "a\nb\nc"))
    }

    @Test fun classifyMultiCharacterDeletionAsDiscrete() {
        assertEquals(PlainInputKind.DISCRETE, classifyPlainInput("hello world", 11, 11, "hello"))
        assertEquals(PlainInputKind.DISCRETE, classifyPlainInput("hello", 0, 0, ""))
    }

    @Test fun snapshotsClampOutOfRangeSelection() {
        val history = PlainTextHistory()
        val before = TextSnapshot("abc", 99, -5)
        val after = TextSnapshot("", 4, -2)
        history.record(before, after, PlainEditKind.DISCRETE)
        assertEquals(TextSnapshot("abc", 0, 3), history.undo(after))
        assertEquals(TextSnapshot("", 0, 0), history.redo(TextSnapshot("abc", 0, 3)))
    }
}
