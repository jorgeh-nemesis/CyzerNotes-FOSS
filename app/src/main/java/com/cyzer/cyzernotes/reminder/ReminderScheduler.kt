package com.cyzer.cyzernotes.reminder

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.cyzer.cyzernotes.data.db.CyzerNotesDatabase
import com.cyzer.cyzernotes.data.db.TaskReminderEntity
import com.cyzer.cyzernotes.data.model.TaskItem
import com.cyzer.cyzernotes.data.model.TaskReminder
import com.cyzer.cyzernotes.util.LanguageManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Local-only reminder plumbing. The app has no INTERNET permission; alarms and
 * notifications are scheduled entirely on the device.
 */
object ReminderScheduler {
    const val CHANNEL_ID = "task_reminders"
    const val EXTRA_REMINDER_ID = "reminder_id"
    const val EXTRA_NOTE_ID = "note_id"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val pt = LanguageManager.get(context).language == "pt"
        val channel = NotificationChannel(
            CHANNEL_ID,
            if (pt) "Lembretes de tarefas" else "Task reminders",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = if (pt)
                "Avisos locais de tarefas do Cyzer Notes."
            else "Local task reminders from Cyzer Notes."
        }
        manager.createNotificationChannel(channel)
    }

    /** Cancels the note's current alarms and schedules the current reminder list. */
    fun syncNote(context: Context, noteId: String, noteTitle: String, tasks: List<TaskItem>) {
        scope.launch {
            runCatching {
                ensureChannel(context)
                val dao = CyzerNotesDatabase.getInstance(context).noteDao()
                dao.getRemindersForNote(noteId).forEach { cancel(context, it.id) }
                val now = System.currentTimeMillis()
                tasks.filter { !it.checked }.forEach { task ->
                    task.reminders.filter { it.triggerAt > now }.forEach { reminder ->
                        schedule(context, noteId, noteTitle, task, reminder)
                    }
                }
            }
        }
    }

    fun cancelForNote(context: Context, noteId: String) {
        scope.launch {
            runCatching {
                val dao = CyzerNotesDatabase.getInstance(context).noteDao()
                dao.getRemindersForNote(noteId).forEach { cancel(context, it.id) }
            }
        }
    }

    /** Called on boot, package update, time zone change and app start. */
    fun rescheduleAll(context: Context) {
        scope.launch {
            runCatching {
                ensureChannel(context)
                val dao = CyzerNotesDatabase.getInstance(context).noteDao()
                val now = System.currentTimeMillis()
                dao.getPendingReminders(now).forEach { pending ->
                    runCatching {
                        val reminder = TaskReminder(
                            id = pending.reminder.id,
                            triggerAt = pending.reminder.triggerAt,
                            preset = com.cyzer.cyzernotes.data.model.ReminderPreset.valueOf(pending.reminder.preset),
                            daysBefore = pending.reminder.daysBefore,
                            hour = pending.reminder.hour,
                            minute = pending.reminder.minute
                        )
                        schedule(
                            context,
                            pending.reminder.noteId,
                            pending.noteTitle,
                            TaskItem(
                                text = pending.taskText,
                                checked = pending.taskChecked,
                                id = pending.reminder.taskId
                            ),
                            reminder
                        )
                    }
                }
            }
        }
    }

    private fun schedule(context: Context, noteId: String, noteTitle: String, task: TaskItem, reminder: TaskReminder) {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        if (reminder.triggerAt <= System.currentTimeMillis()) return
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            putExtra(EXTRA_REMINDER_ID, reminder.id)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            reminder.id.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        try {
            val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()
            if (canExact) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, reminder.triggerAt, pendingIntent)
            } else {
                // Permission not granted yet: keep the reminder, but deliver it inexactly.
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, reminder.triggerAt, pendingIntent)
            }
        } catch (e: SecurityException) {
            runCatching {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, reminder.triggerAt, pendingIntent)
            }
        }
    }

    private fun cancel(context: Context, reminderId: String) {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            putExtra(EXTRA_REMINDER_ID, reminderId)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            reminderId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(pendingIntent)
        pendingIntent.cancel()
    }

    fun canScheduleExact(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        return context.getSystemService(AlarmManager::class.java)?.canScheduleExactAlarms() == true
    }
}
