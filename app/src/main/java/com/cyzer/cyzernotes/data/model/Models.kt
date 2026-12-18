package com.cyzer.cyzernotes.data.model

import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

enum class NoteType { PLAIN, CHECKLIST, TASK }
enum class Priority { LOW, MEDIUM, HIGH }
enum class SortMode { UPDATED_DESC, CREATED_DESC, TITLE_ASC, MANUAL }

data class CheckItem(val text: String, val checked: Boolean = false)

data class TaskItem(
    val text: String,
    val description: String = "",
    val checked: Boolean = false,
    val dueDate: String = "",
    val priority: Priority = Priority.MEDIUM
)

data class CyzerNote(
    val id: String,
    val title: String,
    val timestamp: String, // Keeping for backward compatibility/migration logic
    val type: NoteType,
    val groupId: Long? = null,
    val plainText: String? = null,
    val checkItems: List<CheckItem>? = null,
    val taskItems: List<TaskItem>? = null,
    val createdAt: Long = 0,
    val updatedAt: Long = 0,
    val pinned: Boolean = false,
    val isDeleted: Boolean = false,
    val deletedAt: Long? = null,
    val orderIndex: Long = 0
)

fun nowTimestamp(): String =
    LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))

fun nowMillis(): Long = System.currentTimeMillis()

fun formatTimestamp(millis: Long): String {
    val ldt = LocalDateTime.ofInstant(Instant.ofEpochMilli(millis), ZoneId.systemDefault())
    return ldt.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))
}
