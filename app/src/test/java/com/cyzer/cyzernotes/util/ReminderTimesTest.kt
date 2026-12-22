package com.cyzer.cyzernotes.util

import com.cyzer.cyzernotes.data.model.ReminderPreset
import com.cyzer.cyzernotes.data.model.TaskItem
import com.cyzer.cyzernotes.data.model.TaskReminder
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ReminderTimesTest {
    @Test fun triggerAtComputesDaysBeforeAtLocalTime() {
        val epoch = ReminderTimes.triggerAt("2026-12-25", 1, 9, 0)
        assertNotNull(epoch)
        val expected = LocalDate.of(2026, 12, 24).atTime(9, 0)
            .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        assertEquals(expected, epoch)
    }

    @Test fun invalidDueDateReturnsNull() {
        assertNull(ReminderTimes.triggerAt("", 0, 9, 0))
        assertNull(ReminderTimes.triggerAt("25/12/2026", 0, 9, 0))
    }

    @Test fun recomputeMovesRelativeRemindersButKeepsCustom() {
        val custom = TaskReminder(triggerAt = 123L, preset = ReminderPreset.CUSTOM, daysBefore = null, hour = 9, minute = 0)
        val relative = TaskReminder(triggerAt = 1L, preset = ReminderPreset.DAYS_BEFORE, daysBefore = 3, hour = 8, minute = 30)
        val task = TaskItem(text = "Pagar", dueDate = "2026-12-25", reminders = listOf(custom, relative))
        val updated = ReminderTimes.recompute(task)
        assertEquals(123L, updated.reminders.first { it.id == custom.id }.triggerAt)
        val expected = ReminderTimes.triggerAt("2026-12-25", 3, 8, 30)
        assertEquals(expected, updated.reminders.first { it.id == relative.id }.triggerAt)
    }
}
