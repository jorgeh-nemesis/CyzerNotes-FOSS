package com.cyzer.cyzernotes.ui.dashboard

/**
 * Pure helpers behind manual note reordering. Kept outside the ViewModel and
 * Compose UI so the list rules can be unit tested without Android dependencies.
 */
object ReorderState {

    /**
     * Swaps two notes in the visible order, matching the reorderable grid's
     * swap drag semantics. Unknown ids or a no-op swap leave the list unchanged.
     */
    fun swap(ids: List<String>, fromId: String, toId: String): List<String> {
        val fromIndex = ids.indexOf(fromId)
        val toIndex = ids.indexOf(toId)
        if (fromIndex < 0 || toIndex < 0 || fromIndex == toIndex) return ids
        return ids.toMutableList().apply {
            this[fromIndex] = ids[toIndex]
            this[toIndex] = ids[fromIndex]
        }
    }

    /**
     * Applies a new order for the currently visible notes on top of the global
     * manual order. Visible notes are written into the slots they already occupy
     * in [globalIds], so notes hidden by a folder, type or search filter keep
     * their relative position. Returns null when the two id sets do not match.
     */
    fun applyVisibleOrder(globalIds: List<String>, visibleInNewOrder: List<String>): List<String>? {
        if (visibleInNewOrder.size != visibleInNewOrder.toSet().size) return null
        val visibleSet = visibleInNewOrder.toSet()
        val visibleSlots = globalIds.indices.filter { globalIds[it] in visibleSet }
        if (visibleSlots.size != visibleInNewOrder.size) return null

        val result = globalIds.toMutableList()
        visibleSlots.forEachIndexed { slotPosition, globalIndex ->
            result[globalIndex] = visibleInNewOrder[slotPosition]
        }
        return result
    }
}
