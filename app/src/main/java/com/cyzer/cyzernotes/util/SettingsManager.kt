package com.cyzer.cyzernotes.util

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.cyzer.cyzernotes.data.model.SortMode

class SettingsManager(private val context: Context) {
    private val prefs: SharedPreferences by lazy {
        try {
            val masterKey = MasterKey.Builder(context)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()

            EncryptedSharedPreferences.create(
                context,
                "cyzernotes_app_settings",
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        } catch (e: Exception) {
            context.getSharedPreferences("cyzernotes_app_settings_fallback", Context.MODE_PRIVATE)
        }
    }

    var sortMode: SortMode
        get() = try { 
            SortMode.valueOf(prefs.getString("sort_mode", SortMode.UPDATED_DESC.name) ?: SortMode.UPDATED_DESC.name) 
        } catch (e: Exception) { 
            SortMode.UPDATED_DESC 
        }
        set(value) = prefs.edit().putString("sort_mode", value.name).apply()

    companion object {
        @Volatile private var instance: SettingsManager? = null
        fun get(context: Context): SettingsManager =
            instance ?: synchronized(this) {
                instance ?: SettingsManager(context.applicationContext).also { instance = it }
            }
    }
}
