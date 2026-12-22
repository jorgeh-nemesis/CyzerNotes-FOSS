package com.cyzer.cyzernotes.data.model

import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.UUID

enum class NoteType { PLAIN, CHECKLIST, TASK }
enum class Priority { LOW, MEDIUM, HIGH }
enum class SortMode { UPDATED_DESC, CREATED_DESC, TITLE_ASC, MANUAL }

/** How a reminder was created; relative presets can be recalculated when the due date changes. */
enum class ReminderPreset { ON_DUE, DAYS_BEFORE, CUSTOM }

data class CheckItem(val text: String, val checked: Boolean = false)

data class TaskReminder(
    val id: String = UUID.randomUUID().toString(),
    /** Absolute epoch millis at which the alarm should fire. */
    val triggerAt: Long,
    val preset: ReminderPreset = ReminderPreset.CUSTOM,
    /** 0 for on-due, N for N days before; null for custom. */
    val daysBefore: Int? = null,
    /** Local time-of-day used to recompute relative reminders. */
    val hour: Int = 9,
    val minute: Int = 0,
)

data class TaskItem(
    val text: String,
    val description: String = "",
    val checked: Boolean = false,
    val dueDate: String = "",
    val priority: Priority = Priority.MEDIUM,
    /** Stable identifier used by reminders; preserved across auto-saves. */
    val id: String = UUID.randomUUID().toString(),
    val reminders: List<TaskReminder> = emptyList(),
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
