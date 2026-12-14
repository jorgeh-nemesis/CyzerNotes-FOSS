package com.cyzer.cyzernotes.util

import android.content.Context
import android.content.Intent
import com.cyzer.cyzernotes.data.db.CyzerNotesDatabase

object AppRestart {
    /** Relaunches the app via a cleared-task intent. No process kill. */
    fun triggerAppRestart(context: Context) {
        CyzerNotesDatabase.closeInstance()   // drop the (already-rekeyed) DB instance
        val intent = context.packageManager.getLaunchIntentForPackage(context.packageName)
        if (intent != null) {
            intent.addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP
            )
            context.startActivity(intent)
        }
        // NO Process.killProcess / System.exit — the cleared-task intent handles the restart.
    }
}
