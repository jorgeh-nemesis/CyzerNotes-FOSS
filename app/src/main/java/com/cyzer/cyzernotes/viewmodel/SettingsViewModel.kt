package com.cyzer.cyzernotes.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.cyzer.cyzernotes.data.security.KeyDerivation
import com.cyzer.cyzernotes.data.security.LockManager
import com.cyzer.cyzernotes.util.AppRestart
import com.cyzer.cyzernotes.util.BackupHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SettingsViewModel(application: Application) : AndroidViewModel(application) {
    val lockManager = LockManager(application)
    val lockEnabled = MutableStateFlow(lockManager.lockEnabled)
    val pinSet = MutableStateFlow(lockManager.lockEnabled)
    val biometricEnabled = MutableStateFlow(lockManager.biometricEnabled)

    fun setBiometricEnabled(enabled: Boolean) {
        // Biometrics are a convenience gate over an existing PIN lock only.
        if (enabled && !lockManager.lockEnabled) return
        lockManager.biometricEnabled = enabled
        biometricEnabled.value = enabled
    }

    fun setLock(enable: Boolean, pin: CharArray, onDone: () -> Unit) {
        viewModelScope.launch {
            if (enable) {
                lockManager.setPin(pin)
                withContext(Dispatchers.Main) {
                    lockEnabled.value = true
                    pinSet.value = true
                    onDone()
                }
            }
            KeyDerivation.zeroOut(pin)
        }
    }

    fun disableLock(pin: CharArray, onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            val ok = lockManager.disablePin(pin)
            withContext(Dispatchers.Main) {
                if (ok) {
                    lockEnabled.value = false
                    pinSet.value = false
                    biometricEnabled.value = false
                }
                onDone(ok)
            }
            KeyDerivation.zeroOut(pin)
        }
    }

    fun exportBackup(uri: Uri, passphrase: CharArray, onDone: (Boolean) -> Unit) = viewModelScope.launch {
        val ok = BackupHelper.exportDatabase(getApplication(), uri, passphrase)
        withContext(Dispatchers.Main) { onDone(ok) }
        if (ok) {
            kotlinx.coroutines.delay(1500)
            AppRestart.triggerAppRestart(getApplication())
        }
    }
    
    fun importBackup(uri: Uri, passphrase: CharArray, onSuccess: () -> Unit, onError: (String) -> Unit) = viewModelScope.launch {
        val result = BackupHelper.importDatabase(getApplication(), uri, passphrase)
        when (result) {
            is BackupHelper.ImportResult.Success -> {
                onSuccess()
                kotlinx.coroutines.delay(1500)
                AppRestart.triggerAppRestart(getApplication())
            }
            is BackupHelper.ImportResult.WrongPassphraseOrCorrupt -> onError("wrong")
            is BackupHelper.ImportResult.Error -> onError(result.message)
        }
    }
}
