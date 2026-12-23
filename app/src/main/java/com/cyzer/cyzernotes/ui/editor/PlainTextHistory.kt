package com.cyzer.cyzernotes.ui.editor

/** An immutable text and selection pair used by the plain-note undo history. */
data class TextSnapshot(
    val text: String,
    val selectionStart: Int,
    val selectionEnd: Int = selectionStart,
) {
    fun coerced(): TextSnapshot {
        val start = selectionStart.coerceIn(0, text.length)
        val end = selectionEnd.coerceIn(0, text.length)
        return if (start <= end) TextSnapshot(text, start, end) else TextSnapshot(text, end, start)
    }
}

/** How an edit is grouped in [PlainTextHistory]. */
enum class PlainEditKind {
    /** A single typed/deleted character; consecutive ones within the window coalesce. */
    TYPING,

    /** A toolbar action, paste, delete-selection or IME commit; always one change. */
    DISCRETE,
}

/** How a direct text-field update should be recorded in [PlainTextHistory]. */
enum class PlainInputKind {
    /** A single typed or deleted character that may coalesce with nearby ones. */
    TYPING,

    /** A newline (possibly auto-continuing a list): typing, but ends the burst. */
    LINE_BREAK,

    /** Paste, selection replacement, multi-character edit: always one change. */
    DISCRETE,
}

/**
 * Classifies a direct (non-composing) text-field update before it is recorded.
 * [oldSelectionStart] and [oldSelectionEnd] describe the selection before the
 * update; [autoContinuedList] is true when the app inserted a list prefix after
 * a newline. Kept pure so it can be unit-tested without Android.
 */
fun classifyPlainInput(
    oldText: String,
    oldSelectionStart: Int,
    oldSelectionEnd: Int,
    newText: String,
    autoContinuedList: Boolean = false,
): PlainInputKind {
    if (autoContinuedList) return PlainInputKind.LINE_BREAK
    if (oldSelectionStart != oldSelectionEnd) return PlainInputKind.DISCRETE
    val cursor = oldSelectionStart.coerceIn(0, oldText.length)
    when (newText.length - oldText.length) {
        1 -> {
            val insertedAtCursor = newText.substring(0, cursor) == oldText.substring(0, cursor) &&
                newText.substring(cursor + 1) == oldText.substring(cursor)
            if (insertedAtCursor) {
                return if (newText[cursor] == '\n') PlainInputKind.LINE_BREAK else PlainInputKind.TYPING
            }
        }
        -1 -> {
            val backward = cursor > 0 &&
                oldText.substring(0, cursor - 1) + oldText.substring(cursor) == newText
            val forward = cursor < oldText.length &&
                oldText.substring(0, cursor) + oldText.substring(cursor + 1) == newText
            if (backward || forward) return PlainInputKind.TYPING
        }
    }
    return PlainInputKind.DISCRETE
}

/**
 * Single-step undo/redo history for the plain-note body.
 *
 * It keeps one pair of states: the state before the last change and the state
 * after it. [undo] restores the former and remembers the latter for [redo],
 * and vice versa, so the user can toggle between the two. Any new committed
 * change discards the stale side of the pair and records the new change.
 */
class PlainTextHistory(private val burstWindowMs: Long = 1000L) {
    private var undoSnapshot: TextSnapshot? = null
    private var redoSnapshot: TextSnapshot? = null
    private var typingBurst = false
    private var lastTypingAtMs: Long? = null

    val canUndo: Boolean get() = undoSnapshot != null
    val canRedo: Boolean get() = redoSnapshot != null

    /**
     * Records a committed change from [before] to [after].
     *
     * Selection-only updates (same text) are ignored and leave both the undo
     * and redo sides untouched. Consecutive [PlainEditKind.TYPING] edits whose
     * [nowMs] timestamps stay within [burstWindowMs] coalesce into one undo
     * step; pass [endsBurst] for a line break or another boundary that should
     * make the next edit a separate step.
     */
    fun record(
        before: TextSnapshot,
        after: TextSnapshot,
        kind: PlainEditKind,
        nowMs: Long = 0L,
        endsBurst: Boolean = false,
    ) {
        if (before.text == after.text) return
        val b = before.coerced()
        val a = after.coerced()

        if (kind == PlainEditKind.DISCRETE) {
            undoSnapshot = b
            redoSnapshot = null
            typingBurst = false
            lastTypingAtMs = null
            return
        }

        val last = lastTypingAtMs
        val continues = typingBurst && last != null && nowMs >= last && nowMs - last <= burstWindowMs
        if (!continues) undoSnapshot = b
        redoSnapshot = null
        typingBurst = !endsBurst
        lastTypingAtMs = if (endsBurst) null else nowMs
    }

    /** Returns the state to restore for undo, or null when there is nothing to undo. */
    fun undo(current: TextSnapshot): TextSnapshot? {
        val target = undoSnapshot ?: return null
        redoSnapshot = current.coerced()
        undoSnapshot = null
        typingBurst = false
        lastTypingAtMs = null
        return target
    }

    /** Returns the state to restore for redo, or null when there is nothing to redo. */
    fun redo(current: TextSnapshot): TextSnapshot? {
        val target = redoSnapshot ?: return null
        undoSnapshot = current.coerced()
        redoSnapshot = null
        typingBurst = false
        lastTypingAtMs = null
        return target
    }

    fun breakTypingBurst() {
        typingBurst = false
        lastTypingAtMs = null
    }

    fun clear() {
        undoSnapshot = null
        redoSnapshot = null
        breakTypingBurst()
    }
}
