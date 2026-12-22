package com.cyzer.cyzernotes.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Rebuilds alarms after boot, app update and time/timezone changes. */
class ReminderRescheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        ReminderScheduler.rescheduleAll(context)
    }
}
