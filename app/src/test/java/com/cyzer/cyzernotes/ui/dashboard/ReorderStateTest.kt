package com.cyzer.cyzernotes.ui.dashboard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReorderStateTest {

    @Test
    fun `swap exchanges two visible notes`() {
        assertEquals(listOf("b", "a", "c"), ReorderState.swap(listOf("a", "b", "c"), "a", "b"))
        assertEquals(listOf("c", "b", "a"), ReorderState.swap(listOf("a", "b", "c"), "a", "c"))
    }

    @Test
    fun `swap ignores unknown ids and no-ops`() {
        val ids = listOf("a", "b")
        assertEquals(ids, ReorderState.swap(ids, "a", "missing"))
        assertEquals(ids, ReorderState.swap(ids, "a", "a"))
    }

    @Test
    fun `visible reorder keeps hidden notes in their slots`() {
        val global = listOf("a", "hidden1", "b", "hidden2", "c")
        val reordered = listOf("c", "a", "b")
        assertEquals(
            listOf("c", "hidden1", "a", "hidden2", "b"),
            ReorderState.applyVisibleOrder(global, reordered)
        )
    }

    @Test
    fun `visible reorder rejects mismatched sets`() {
        assertNull(ReorderState.applyVisibleOrder(listOf("a", "b"), listOf("a", "c")))
        assertNull(ReorderState.applyVisibleOrder(listOf("a", "b"), listOf("a", "a")))
    }
}
