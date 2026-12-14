package com.cyzer.cyzernotes.ui.lock

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.cyzer.cyzernotes.data.security.KeyDerivation
import com.cyzer.cyzernotes.data.security.LockManager

class LockViewModel(application: Application) : AndroidViewModel(application) {
    private val lockManager = LockManager(application)

    val isLockEnabled: Boolean get() = lockManager.lockEnabled
    val isBiometricEnabled: Boolean get() = lockManager.biometricEnabled

    fun verifyPin(pin: CharArray): Boolean {
        val result = lockManager.verifyPin(pin)
        // PIN is only an access gate now. No deriveAndSetDbKey needed.
        KeyDerivation.zeroOut(pin)
        return result
    }
}
