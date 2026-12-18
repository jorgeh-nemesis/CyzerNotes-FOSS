package com.cyzer.cyzernotes.data.db

/**
 * Provides the database encryption key.
 *
 * The key is the app's stable random base key, unwrapped from the Android Keystore.
 */
object DbKeyProvider {
    @Volatile
    private var baseKeyLoader: (() -> ByteArray)? = null

    fun initBaseKeyLoader(loader: () -> ByteArray) {
        baseKeyLoader = loader
    }

    /** Returns a defensive copy of the active database encryption key. */
    fun getActiveKey(): ByteArray {
        val loader = baseKeyLoader ?: error("DbKeyProvider base key loader not initialized")
        return loader().copyOf()
    }
}
