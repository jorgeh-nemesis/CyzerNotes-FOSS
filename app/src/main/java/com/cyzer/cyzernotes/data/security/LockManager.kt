package com.cyzer.cyzernotes.data.security

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.security.KeyStore
import java.util.Base64

/**
 * Manages application-level locking (PIN) and the database base key.
 * 
 * SECURITY MODEL:
 * - The database is ALWAYS encrypted with a random base key that is wrapped (encrypted) 
 *   using the Android Keystore.
 * - This base key is stable and never rekeyed.
 * - Setting a PIN stores a salted PBKDF2 verifier and enables the lock flag.
 * - The PIN acts as an access gate to the app's UI. The database itself is not 
 *   cryptographically bound to the PIN.
 */
class LockManager(private val context: Context) {
    private val prefs: SharedPreferences by lazy {
        try {
            val masterKey = MasterKey.Builder(context)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()

            EncryptedSharedPreferences.create(
                context,
                "cyzernotes_lock_prefs",
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        } catch (e: Exception) {
            android.util.Log.w("LockManager", "EncryptedSharedPreferences unavailable; using local fallback", e)
            context.getSharedPreferences("cyzernotes_lock_prefs_fallback", Context.MODE_PRIVATE)
        }
    }

    init {
        // One-time cleanup of biometric artifacts
        try {
            val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            if (ks.containsAlias("biometric_pin_key")) {
                ks.deleteEntry("biometric_pin_key")
            }
        } catch (e: Exception) {
            // Ignore cleanup failures
        }
    }

    var lockEnabled: Boolean
        get() = try { prefs.getBoolean("lock_enabled", false) } catch (e: Exception) { false }
        set(v) = prefs.edit().putBoolean("lock_enabled", v).apply()

    /**
     * Fingerprint unlock preference. This is only a convenience gate over the PIN
     * screen: it never wraps or derives the database key.
     */
    var biometricEnabled: Boolean
        get() = try { prefs.getBoolean("biometric_enabled", false) } catch (e: Exception) { false }
        set(v) = prefs.edit().putBoolean("biometric_enabled", v).apply()

    private var verifierSalt: ByteArray?
        get() = prefs.getString("verifier_salt", null)?.let { 
            try { Base64.getDecoder().decode(it) } catch (e: Exception) { null }
        }
        set(v) = prefs.edit().putString("verifier_salt", v?.let { Base64.getEncoder().encodeToString(it) }).apply()

    private var pinVerifier: String?
        get() = prefs.getString("pin_verifier", null)
        set(v) = prefs.edit().putString("pin_verifier", v).apply()

    fun getOrCreateBaseKey(): ByteArray {
        val ivB64 = prefs.getString("db_pass_iv", null)
        val ctB64 = prefs.getString("db_pass_ct", null)
        if (ivB64 != null && ctB64 != null) {
            return KeystoreManager.unwrap(Base64.getDecoder().decode(ivB64), Base64.getDecoder().decode(ctB64))
        }
        val passphrase = KeyDerivation.generateSalt(32) // 32 random bytes
        val (iv, ct) = KeystoreManager.wrap(passphrase)
        prefs.edit()
            .putString("db_pass_iv", Base64.getEncoder().encodeToString(iv))
            .putString("db_pass_ct", Base64.getEncoder().encodeToString(ct))
            .apply()
        return passphrase
    }

    suspend fun setPin(pin: CharArray) = withContext(Dispatchers.IO) {
        val vSalt = verifierSalt ?: KeyDerivation.generateSalt().also { verifierSalt = it }
        val verifier = KeyDerivation.deriveKey(pin, vSalt)
        pinVerifier = Base64.getEncoder().encodeToString(verifier)
        lockEnabled = true
        KeyDerivation.zeroOut(verifier)
        KeyDerivation.zeroOut(pin)
    }

    fun verifyPin(pin: CharArray): Boolean {
        val vSalt = verifierSalt ?: return false
        val stored = pinVerifier ?: return false
        val derived = KeyDerivation.deriveKey(pin, vSalt)
        val ok = Base64.getEncoder().encodeToString(derived) == stored
        KeyDerivation.zeroOut(derived)
        return ok
    }

    suspend fun disablePin(pin: CharArray): Boolean = withContext(Dispatchers.IO) {
        if (!verifyPin(pin)) return@withContext false
        prefs.edit()
            .remove("verifier_salt")
            .remove("pin_verifier")
            .remove("lock_enabled")
            .remove("biometric_enabled")
            .remove("pin_salt") // Cleanup old pin_salt if present
            .apply()
        true
    }
}
