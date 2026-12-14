package com.cyzer.cyzernotes.ui.dashboard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SelectionStateTest {

    @Test
    fun `toggle adds then removes an id`() {
        val added = SelectionState.toggle(emptySet(), "a")
        assertEquals(setOf("a"), added)
        assertEquals(emptySet<String>(), SelectionState.toggle(added, "a"))
    }

    @Test
    fun `prune keeps only ids that still exist`() {
        val selected = setOf("a", "b", "c")
        assertEquals(setOf("a", "c"), SelectionState.prune(selected, setOf("a", "c", "d")))
        assertEquals(emptySet<String>(), SelectionState.prune(selected, emptySet()))
    }

    @Test
    fun `allPinned requires a non-empty fully pinned selection`() {
        assertFalse(SelectionState.allPinned(emptySet(), setOf("a")))
        assertTrue(SelectionState.allPinned(setOf("a", "b"), setOf("a", "b", "c")))
        assertFalse(SelectionState.allPinned(setOf("a", "b"), setOf("a")))
    }
}
