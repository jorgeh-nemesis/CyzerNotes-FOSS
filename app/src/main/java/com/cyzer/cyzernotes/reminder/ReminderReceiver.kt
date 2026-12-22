package com.cyzer.cyzernotes.reminder

import android.Manifest
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.cyzer.cyzernotes.MainActivity
import com.cyzer.cyzernotes.R
import com.cyzer.cyzernotes.data.db.CyzerNotesDatabase
import com.cyzer.cyzernotes.util.LanguageManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val reminderId = intent.getStringExtra(ReminderScheduler.EXTRA_REMINDER_ID) ?: return
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val dao = CyzerNotesDatabase.getInstance(context).noteDao()
                val reminder = dao.getReminderContext(reminderId) ?: return@launch
                show(context, reminderId, reminder.reminder.noteId, reminder.taskText, reminder.noteTitle)
            } finally {
                pending.finish()
            }
        }
    }

    private fun show(context: Context, reminderId: String, noteId: String, taskText: String, noteTitle: String) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return

        ReminderScheduler.ensureChannel(context)
        val pt = LanguageManager.get(context).language == "pt"
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("note_id", noteId)
        }
        val contentIntent = PendingIntent.getActivity(
            context,
            reminderId.hashCode(),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val publicNotification = NotificationCompat.Builder(context, ReminderScheduler.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Cyzer Notes")
            .setContentText(if (pt) "Você tem um lembrete." else "You have a reminder.")
            .build()

        val notification = NotificationCompat.Builder(context, ReminderScheduler.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(if (pt) "Lembrete" else "Reminder")
            .setContentText(taskText)
            .setStyle(
                NotificationCompat.BigTextStyle().bigText(
                    if (noteTitle.isBlank()) taskText else "$taskText\n$noteTitle"
                )
            )
            .setContentIntent(contentIntent)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(publicNotification)
            .build()

        try {
            context.getSystemService(NotificationManager::class.java)
                ?.notify(reminderId.hashCode(), notification)
        } catch (_: SecurityException) {
            // Notification permission revoked between check and notify.
        }
    }

}
