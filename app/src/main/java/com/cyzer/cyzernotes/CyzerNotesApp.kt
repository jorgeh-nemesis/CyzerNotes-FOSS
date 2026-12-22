package com.cyzer.cyzernotes

import android.app.Activity
import android.app.Application
import android.content.pm.ApplicationInfo
import android.os.Bundle
import android.view.WindowManager
import com.cyzer.cyzernotes.data.db.DbKeyProvider
import com.cyzer.cyzernotes.data.security.LockManager
import com.cyzer.cyzernotes.reminder.ReminderScheduler

class CyzerNotesApp : Application() {
    override fun onCreate() {
        super.onCreate()

        // Initialize SQLCipher native libs BEFORE any DB access.
        System.loadLibrary("sqlcipher")   // libsqlcipher.so for this artifact

        // Initialize the base key loader early.
        // This ensures the DB can be opened even before the UI is fully ready.
        val lockManager = LockManager(this)
        DbKeyProvider.initBaseKeyLoader { lockManager.getOrCreateBaseKey() }

        // Local reminders: channel first, then rebuild alarms that survived a reboot
        // or were lost while the app was not running.
        ReminderScheduler.ensureChannel(this)
        ReminderScheduler.rescheduleAll(this)

        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {
                val isDebuggable =
                    applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0
                if (!isDebuggable) {
                    activity.window.setFlags(
                        WindowManager.LayoutParams.FLAG_SECURE,
                        WindowManager.LayoutParams.FLAG_SECURE
                    )
                }
            }
            override fun onActivityStarted(activity: Activity) {}
            override fun onActivityResumed(activity: Activity) {}
            override fun onActivityPaused(activity: Activity) {}
            override fun onActivityStopped(activity: Activity) {}
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}
            override fun onActivityDestroyed(activity: Activity) {}
        })
    }
}
