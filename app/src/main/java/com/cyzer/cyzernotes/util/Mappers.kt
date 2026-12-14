package com.cyzer.cyzernotes.util

import com.cyzer.cyzernotes.data.db.NoteWithItems
import com.cyzer.cyzernotes.data.model.*

fun NoteWithItems.toCyzerNote(): CyzerNote {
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
            taskItems.sortedBy { it.orderIndex }.map {
                TaskItem(
                    text = it.text,
                    description = it.description,
                    checked = it.checked,
                    dueDate = it.dueDate,
                    priority = try { Priority.valueOf(it.priority) } catch (e: Exception) { Priority.MEDIUM }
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
