package com.cyzer.cyzernotes.data.db

/**
 * Provides the encryption key for the database.
 * 
 * Since the PIN-based rekeying has been removed, this provider now primarily
 * returns the stable base key.
 */
object DbKeyProvider {
    @Volatile
    private var baseKeyLoader: (() -> ByteArray)? = null

    fun initBaseKeyLoader(loader: () -> ByteArray) {
        baseKeyLoader = loader
    }

    /**
     * Returns the active database encryption key.
     * With the simplified security model, this is always the base key.
     */
    fun getActiveKey(): ByteArray {
        val loader = baseKeyLoader ?: error("DbKeyProvider base key loader not initialized")
        return loader().copyOf()
    }

    // Deprecated/Unused paths kept for API stability during migration
    fun setDerivedKey(key: ByteArray) {}
    fun clear() {}
    fun hasDerivedKey(): Boolean = false
}
