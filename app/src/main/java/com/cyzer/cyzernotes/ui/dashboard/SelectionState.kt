package com.cyzer.cyzernotes.ui.dashboard

/**
 * Pure helpers behind the dashboard multi-selection state. Kept separate from the
 * ViewModel so the selection rules can be unit tested without Android dependencies.
 */
object SelectionState {

    fun toggle(selected: Set<String>, id: String): Set<String> =
        if (id in selected) selected - id else selected + id

    fun prune(selected: Set<String>, validIds: Set<String>): Set<String> =
        selected intersect validIds

    /** True when the selection is non-empty and every selected note is already pinned. */
    fun allPinned(selected: Set<String>, pinnedIds: Set<String>): Boolean =
        selected.isNotEmpty() && selected.all { it in pinnedIds }
}
