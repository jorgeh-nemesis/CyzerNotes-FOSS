package com.cyzer.cyzernotes.util

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

class LanguageManager(private val context: Context) {
    private val prefs: SharedPreferences by lazy {
        try {
            val masterKey = MasterKey.Builder(context)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()

            EncryptedSharedPreferences.create(
                context,
                "cyzernotes_lang_prefs",
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        } catch (e: Exception) {
            e.printStackTrace()
            context.getSharedPreferences("cyzernotes_lang_prefs_fallback", Context.MODE_PRIVATE)
        }
    }

    var language: String
        get() = try { prefs.getString("language", "en") ?: "en" } catch (e: Exception) { "en" }
        set(value) = prefs.edit().putString("language", value).apply()

    fun toggle() {
        language = if (language == "en") "pt" else "en"
    }

    companion object {
        @Volatile private var instance: LanguageManager? = null
        fun get(context: Context): LanguageManager =
            instance ?: synchronized(this) {
                instance ?: LanguageManager(context.applicationContext).also { instance = it }
            }
    }
}
