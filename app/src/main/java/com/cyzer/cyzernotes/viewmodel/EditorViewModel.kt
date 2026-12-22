package com.cyzer.cyzernotes.viewmodel

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.cyzer.cyzernotes.data.db.ChecklistEntity
import com.cyzer.cyzernotes.data.db.CyzerNotesDatabase
import com.cyzer.cyzernotes.data.db.NoteEntity
import com.cyzer.cyzernotes.data.db.TaskEntity
import com.cyzer.cyzernotes.data.db.TaskReminderEntity
import com.cyzer.cyzernotes.data.model.*
import com.cyzer.cyzernotes.reminder.ReminderScheduler
import com.cyzer.cyzernotes.util.ReminderTimes
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import java.util.UUID

enum class SaveState { IDLE, SAVING, SAVED, FAILED }

class EditorViewModel(application: Application) : AndroidViewModel(application) {
    private fun getNoteDao() = CyzerNotesDatabase.getInstance(getApplication()).noteDao()

    private val _noteId = MutableStateFlow<String?>(null)
    val noteId: StateFlow<String?> = _noteId

    val title = MutableStateFlow("")
    val noteType = MutableStateFlow(NoteType.PLAIN)
    val groupId = MutableStateFlow<Long?>(null)
    val pinned = MutableStateFlow(false)

    val plainText = MutableStateFlow("")
    val checkItems = MutableStateFlow(listOf(CheckItem("")))
    val taskItems = MutableStateFlow(listOf(TaskItem("")))

    // Undo support
    var lastDeletedCheckItem: Pair<Int, CheckItem>? = null
    var lastDeletedTaskItem: Pair<Int, TaskItem>? = null

    // Fields preserved from the loaded entity that aren't user-editable in this screen.
    private var createdAt: Long = 0
    private var existingIsDeleted: Boolean = false
    private var existingDeletedAt: Long? = null
    private var existingOrderIndex: Long = 0

    // Guards auto-save from firing before a note has finished loading (or a new note is ready).
    private val isReady = MutableStateFlow(false)

    private val _saveState = MutableStateFlow(SaveState.IDLE)
    val saveState: StateFlow<SaveState> = _saveState

    private var reminderSyncPending = false

    private data class EditorSnapshot(
        val title: String,
        val plainText: String,
        val checkItems: List<CheckItem>,
        val taskItems: List<TaskItem>,
        val noteType: NoteType,
        val groupId: Long?,
        val pinned: Boolean
    )

    private data class PartialSnapshot(
        val title: String,
        val plainText: String,
        val checkItems: List<CheckItem>,
        val taskItems: List<TaskItem>,
        val noteType: NoteType
    )

    init {
        viewModelScope.launch { observeAndAutoSave() }
    }

    @OptIn(FlowPreview::class)
    private suspend fun observeAndAutoSave() {
        val partial = combine(title, plainText, checkItems, taskItems, noteType) { t, p, c, tk, ty ->
            PartialSnapshot(t, p, c, tk, ty)
        }
        val snapshotFlow = combine(partial, groupId, pinned) { p, g, pin ->
            EditorSnapshot(p.title, p.plainText, p.checkItems, p.taskItems, p.noteType, g, pin)
        }
        snapshotFlow
            .debounce(500L)
            .distinctUntilChanged()
            .collect { snapshot ->
                if (isReady.value) persist(snapshot)
            }
    }

    /** Marks the screen as ready to auto-save; call once initial state (new or loaded) is settled. */
    fun startNew(folderId: Long?) {
        if (folderId != null) groupId.value = folderId
        _saveState.value = SaveState.IDLE
        isReady.value = true
    }

    fun loadNote(id: String) {
        viewModelScope.launch {
            val noteWithItems = getNoteDao().getNoteWithItemsById(id) ?: return@launch
            val entity = noteWithItems.note
            _noteId.value = id
            title.value = entity.title
            noteType.value = NoteType.valueOf(entity.type)
            groupId.value = entity.groupId
            pinned.value = entity.pinned
            createdAt = entity.createdAt
            existingIsDeleted = entity.isDeleted
            existingDeletedAt = entity.deletedAt
            existingOrderIndex = entity.orderIndex

            val remindersByTask = noteWithItems.reminders.groupBy { it.taskId }
            when (noteType.value) {
                NoteType.PLAIN -> plainText.value = entity.plainText ?: ""
                NoteType.CHECKLIST -> checkItems.value = noteWithItems.checklistItems
                    .sortedBy { it.orderIndex }
                    .map { CheckItem(it.text, it.checked) }
                    .ifEmpty { listOf(CheckItem("")) }
                NoteType.TASK -> taskItems.value = noteWithItems.taskItems
                    .sortedBy { it.orderIndex }
                    .map { task ->
                        TaskItem(
                            text = task.text,
                            description = task.description,
                            checked = task.checked,
                            dueDate = task.dueDate,
                            priority = task.priorityOrDefault(),
                            id = task.id,
                            reminders = remindersByTask[task.id].orEmpty()
                                .map { reminder ->
                                    TaskReminder(
                                        id = reminder.id,
                                        triggerAt = reminder.triggerAt,
                                        preset = try { ReminderPreset.valueOf(reminder.preset) } catch (e: Exception) { ReminderPreset.CUSTOM },
                                        daysBefore = reminder.daysBefore,
                                        hour = reminder.hour,
                                        minute = reminder.minute,
                                    )
                                }
                                .sortedBy { it.triggerAt }
                        )
                    }
                    .ifEmpty { listOf(TaskItem("")) }
            }
            _saveState.value = SaveState.IDLE
            isReady.value = true
        }
    }

    private fun TaskEntity.priorityOrDefault(): Priority =
        try { Priority.valueOf(priority) } catch (e: Exception) { Priority.MEDIUM }

    private fun isBlank(snapshot: EditorSnapshot): Boolean {
        return snapshot.title.isBlank() &&
            snapshot.plainText.isBlank() &&
            snapshot.checkItems.all { it.text.isBlank() } &&
            snapshot.taskItems.all { it.text.isBlank() }
    }

    private suspend fun persist(snapshot: EditorSnapshot) {
        val isNew = _noteId.value == null
        // Don't litter the database with drafts that were opened and abandoned untouched.
        if (isNew && isBlank(snapshot)) return

        _saveState.value = SaveState.SAVING
        try {
            val id = _noteId.value ?: UUID.randomUUID().toString()
            val now = System.currentTimeMillis()
            val resolvedCreatedAt = if (isNew) now else createdAt
            if (isNew) createdAt = resolvedCreatedAt

            if (isNew && existingOrderIndex == 0L) existingOrderIndex = System.currentTimeMillis()
            val entity = NoteEntity(
                id = id,
                title = snapshot.title.ifBlank { "Untitled" },
                timestamp = formatTimestamp(now),
                type = snapshot.noteType.name,
                groupId = snapshot.groupId,
                plainText = if (snapshot.noteType == NoteType.PLAIN) snapshot.plainText else null,
                createdAt = resolvedCreatedAt,
                updatedAt = now,
                pinned = snapshot.pinned,
                isDeleted = existingIsDeleted,
                deletedAt = existingDeletedAt,
                orderIndex = existingOrderIndex
            )

            val checklistEntities = if (snapshot.noteType == NoteType.CHECKLIST) {
                snapshot.checkItems.mapIndexed { index, item ->
                    ChecklistEntity(noteId = id, text = item.text, checked = item.checked, orderIndex = index.toLong())
                }
            } else emptyList()

            val taskEntities = if (snapshot.noteType == NoteType.TASK) {
                snapshot.taskItems.mapIndexed { index, item ->
                    TaskEntity(
                        id = item.id,
                        noteId = id,
                        text = item.text,
                        description = item.description,
                        checked = item.checked,
                        dueDate = item.dueDate,
                        priority = item.priority.name,
                        orderIndex = index.toLong()
                    )
                }
            } else emptyList()

            val reminderEntities = if (snapshot.noteType == NoteType.TASK) {
                snapshot.taskItems.flatMap { task ->
                    task.reminders.map { reminder ->
                        TaskReminderEntity(
                            id = reminder.id,
                            taskId = task.id,
                            noteId = id,
                            triggerAt = reminder.triggerAt,
                            preset = reminder.preset.name,
                            daysBefore = reminder.daysBefore,
                            hour = reminder.hour,
                            minute = reminder.minute,
                            createdAt = now
                        )
                    }
                }
            } else emptyList()

            getNoteDao().saveNoteWithItems(entity, checklistEntities, taskEntities, reminderEntities)
            if (isNew) _noteId.value = id
            _saveState.value = SaveState.SAVED
            if (reminderSyncPending) {
                reminderSyncPending = false
                ReminderScheduler.syncNote(getApplication(), id, title.value, taskItems.value)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _saveState.value = SaveState.FAILED
        }
    }

    private fun currentSnapshot() = EditorSnapshot(
        title = title.value,
        plainText = plainText.value,
        checkItems = checkItems.value,
        taskItems = taskItems.value,
        noteType = noteType.value,
        groupId = groupId.value,
        pinned = pinned.value
    )

    /** Immediately persists pending edits, bypassing the debounce. Call before navigating away. */
    fun flushSave(onComplete: () -> Unit = {}) {
        viewModelScope.launch {
            if (isReady.value) persist(currentSnapshot())
            onComplete()
        }
    }

    fun togglePinned() {
        pinned.value = !pinned.value
    }

    fun delete(onComplete: () -> Unit) {
        viewModelScope.launch {
            val id = _noteId.value ?: return@launch
            ReminderScheduler.cancelForNote(getApplication(), id)
            getNoteDao().softDelete(id, System.currentTimeMillis())
            onComplete()
        }
    }

    fun shareNote(context: Context, chooserTitle: String) {
        val type = noteType.value
        val sb = StringBuilder()
        sb.append(title.value).append("\n\n")

        when (type) {
            NoteType.PLAIN -> sb.append(plainText.value)
            NoteType.CHECKLIST -> {
                checkItems.value.forEach {
                    sb.append(if (it.checked) "- [x] " else "- [ ] ").append(it.text).append("\n")
                }
            }
            NoteType.TASK -> {
                taskItems.value.forEach {
                    sb.append(if (it.checked) "- [x] " else "- [ ] ").append(it.text).append("\n")
                    if (it.description.isNotBlank()) sb.append("  ").append(it.description).append("\n")
                    if (it.dueDate.isNotBlank()) sb.append("  Due: ").append(it.dueDate).append("\n")
                    sb.append("  Priority: ").append(it.priority.name).append("\n")
                }
            }
        }

        val intent = Intent(Intent.ACTION_SEND).apply {
            this.type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title.value)
            putExtra(Intent.EXTRA_TEXT, sb.toString())
        }
        context.startActivity(Intent.createChooser(intent, chooserTitle))
    }

    fun addCheckItem() { checkItems.value = checkItems.value + CheckItem("") }
    fun updateCheckItem(index: Int, item: CheckItem) {
        checkItems.value = checkItems.value.toMutableList().also { it[index] = item }
    }
    fun removeCheckItem(index: Int) {
        val removed = checkItems.value[index]
        lastDeletedCheckItem = index to removed
        checkItems.value = checkItems.value.toMutableList().also { if (it.size > 1) it.removeAt(index) }
    }
    fun undoDeleteCheckItem() {
        lastDeletedCheckItem?.let { (index, item) ->
            checkItems.value = checkItems.value.toMutableList().also { it.add(index, item) }
            lastDeletedCheckItem = null
        }
    }

    fun addTaskItem() {
        taskItems.value = taskItems.value + TaskItem("")
    }

    fun updateTaskItem(index: Int, item: TaskItem) {
        val old = taskItems.value.getOrNull(index) ?: return
        val next = if (old.dueDate != item.dueDate) ReminderTimes.recompute(item) else item
        taskItems.value = taskItems.value.toMutableList().also { it[index] = next }
        if (old.checked != next.checked || old.dueDate != next.dueDate || old.reminders != next.reminders) {
            requestReminderSync()
        }
    }

    fun addReminder(taskIndex: Int, reminder: TaskReminder) {
        val task = taskItems.value.getOrNull(taskIndex) ?: return
        updateTaskItem(taskIndex, task.copy(reminders = (task.reminders + reminder).sortedBy { it.triggerAt }))
    }

    fun removeReminder(taskIndex: Int, reminderId: String) {
        val task = taskItems.value.getOrNull(taskIndex) ?: return
        updateTaskItem(taskIndex, task.copy(reminders = task.reminders.filterNot { it.id == reminderId }))
    }

    fun removeTaskItem(index: Int) {
        val removed = taskItems.value[index]
        lastDeletedTaskItem = index to removed
        taskItems.value = taskItems.value.toMutableList().also { if (it.size > 1) it.removeAt(index) }
        requestReminderSync()
    }

    fun undoDeleteTaskItem() {
        lastDeletedTaskItem?.let { (index, item) ->
            taskItems.value = taskItems.value.toMutableList().also { it.add(index, item) }
            lastDeletedTaskItem = null
            requestReminderSync()
        }
    }

    private fun requestReminderSync() {
        val id = _noteId.value
        if (id == null) {
            reminderSyncPending = true
            return
        }
        ReminderScheduler.syncNote(getApplication(), id, title.value, taskItems.value)
    }
}
