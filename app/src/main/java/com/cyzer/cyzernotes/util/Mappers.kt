package com.cyzer.cyzernotes.util

import com.cyzer.cyzernotes.data.db.NoteWithItems
import com.cyzer.cyzernotes.data.model.*

fun NoteWithItems.toCyzerNote(): CyzerNote {
    val remindersByTask = reminders.groupBy { it.taskId }
    return CyzerNote(
        id = note.id,
        title = note.title,
        timestamp = note.timestamp,
        type = NoteType.valueOf(note.type),
        groupId = note.groupId,
        plainText = note.plainText,
        checkItems = if (note.type == "CHECKLIST") {
            checklistItems.sortedBy { it.orderIndex }.map { CheckItem(it.text, it.checked) }
        } else null,
        taskItems = if (note.type == "TASK") {
            taskItems.sortedBy { it.orderIndex }.map { task ->
                TaskItem(
                    text = task.text,
                    description = task.description,
                    checked = task.checked,
                    dueDate = task.dueDate,
                    priority = try { Priority.valueOf(task.priority) } catch (e: Exception) { Priority.MEDIUM },
                    id = task.id,
                    reminders = remindersByTask[task.id].orEmpty().map { reminder ->
                        TaskReminder(
                            id = reminder.id,
                            triggerAt = reminder.triggerAt,
                            preset = try { ReminderPreset.valueOf(reminder.preset) } catch (e: Exception) { ReminderPreset.CUSTOM },
                            daysBefore = reminder.daysBefore,
                            hour = reminder.hour,
                            minute = reminder.minute,
                        )
                    }.sortedBy { it.triggerAt }
                )
            }
        } else null,
        createdAt = note.createdAt,
        updatedAt = note.updatedAt,
        pinned = note.pinned,
        isDeleted = note.isDeleted,
        deletedAt = note.deletedAt,
        orderIndex = note.orderIndex
    )
}
