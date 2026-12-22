package com.cyzer.cyzernotes.util

import com.cyzer.cyzernotes.data.model.TaskItem
import com.cyzer.cyzernotes.data.model.TaskReminder
import com.cyzer.cyzernotes.data.model.ReminderPreset
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException

object ReminderTimes {
    private val dateFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")
    private val displayFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")

    fun parseDueDate(dueDate: String): LocalDate? =
        try { LocalDate.parse(dueDate, dateFormatter) } catch (e: DateTimeParseException) { null }

    /** Epoch millis for "N days before due date at hour:minute", or null when the date is invalid. */
    fun triggerAt(dueDate: String, daysBefore: Int, hour: Int, minute: Int): Long? {
        val date = parseDueDate(dueDate) ?: return null
        return date.minusDays(daysBefore.toLong())
            .atTime(hour, minute)
            .atZone(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()
    }

    fun format(epochMillis: Long): String =
        LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(epochMillis), ZoneId.systemDefault())
            .format(displayFormatter)

    fun formatDate(epochMillis: Long): String =
        LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(epochMillis), ZoneId.systemDefault())
            .format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))

    fun formatTime(epochMillis: Long): String =
        LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(epochMillis), ZoneId.systemDefault())
            .format(DateTimeFormatter.ofPattern("HH:mm"))

    fun recompute(task: TaskItem): TaskItem {
        if (task.dueDate.isBlank()) return task
        return task.copy(
            reminders = task.reminders.map { reminder ->
                if (reminder.preset == ReminderPreset.CUSTOM) reminder
                else {
                    val days = reminder.daysBefore ?: 0
                    val epoch = triggerAt(task.dueDate, days, reminder.hour, reminder.minute)
                    if (epoch == null) reminder else reminder.copy(triggerAt = epoch)
                }
            }
        )
    }

    fun isFuture(reminder: TaskReminder, now: Long = System.currentTimeMillis()): Boolean =
        reminder.triggerAt > now
}
