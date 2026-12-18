package com.cyzer.cyzernotes.util

import android.content.Context
import android.net.Uri
import android.util.Log
import com.cyzer.cyzernotes.data.db.CyzerNotesDatabase
import com.cyzer.cyzernotes.data.security.KeyDerivation
import com.cyzer.cyzernotes.data.security.LockManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import net.zetetic.database.sqlcipher.SQLiteDatabase
import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

object BackupHelper {
    private const val TAG = "BackupHelper"
    private const val MAGIC = "CNB1" // CyzerNotes Backup v1

    sealed class ImportResult {
        object Success : ImportResult()
        object WrongPassphraseOrCorrupt : ImportResult()
        data class Error(val message: String) : ImportResult()
    }

    private fun rawKeySpec(key: ByteArray): ByteArray =
        "x'${key.toHex()}'".toByteArray(Charsets.US_ASCII)

    /**
     * The live DB runs in SQLCipher 3 compatibility (the Room factory sets cipher_compatibility=3 in
     * its postKey hook). Any DB we ATTACH or openDatabase() here must ALSO be v3, or page-1 HMAC fails.
     *
     * cipher_compatibility must be in effect BEFORE the DB's first page is read. For ATTACH, the page
     * is read during the ATTACH itself, so a PRAGMA *after* ATTACH is too late. The reliable mechanism
     * is the CONNECTION-LEVEL default `cipher_default_compatibility = 3`, set before any attach/open,
     * so every subsequently attached/opened db inherits v3 from the start.
     */
    /**
     * Exports a portable backup encrypted with a passphrase.
     */
    suspend fun exportDatabase(context: Context, uri: Uri, passphrase: CharArray): Boolean = withContext(Dispatchers.IO) {
        var backupKey: ByteArray? = null
        var tempExport: File? = null
        var closedRoom = false
        try {
            Log.e(TAG, "export: START")
            // Open a dedicated connection to the LIVE db in v3 mode so ATTACH inherits v3.
            val dbFile = context.getDatabasePath("cyzernotes.db")
            if (!dbFile.exists()) { Log.e(TAG, "export: FAIL live db missing"); return@withContext false }

            CyzerNotesDatabase.getInstance(context) // ensure created
            val salt = KeyDerivation.generateSalt()
            val key = KeyDerivation.deriveKey(passphrase, salt)
            backupKey = key

            val temp = File(context.cacheDir, "temp_export.db")
            tempExport = temp
            if (temp.exists()) temp.delete()
            temp.createNewFile() // Ensure file exists before ATTACH

            // Close Room's handle so we can open our own v3-default connection exclusively.
            CyzerNotesDatabase.closeInstance()
            closedRoom = true
            val liveKey = LockManager(context).getOrCreateBaseKey()
            val live = openV3(dbFile.path, liveKey, SQLiteDatabase.OPEN_READWRITE)
            try {
                // New attached backup db inherits v3 from cipher_default_compatibility (set in openV3).
                live.rawExecSQL("ATTACH DATABASE '${temp.path}' AS backup KEY \"x'${key.toHex()}'\";")
                live.rawExecSQL("SELECT sqlcipher_export('backup');")
                live.rawExecSQL("DETACH DATABASE backup;")
            } finally {
                live.close()
            }
            Log.e(TAG, "export: sqlcipher_export done, tempSize=${temp.length()}")
            if (!temp.exists() || temp.length() == 0L) {
                Log.e(TAG, "export: FAIL temp export empty"); return@withContext false
            }

            val iv = KeyDerivation.generateSalt(12)
            val cipherGcm = Cipher.getInstance("AES/GCM/NoPadding")
            cipherGcm.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, iv))
            val encryptedDb = cipherGcm.doFinal(temp.readBytes())
            temp.delete()

            val pfd = context.contentResolver.openFileDescriptor(uri, "wt")
                ?: context.contentResolver.openFileDescriptor(uri, "w")
                ?: run { Log.e(TAG, "export: FAIL pfd null"); return@withContext false }
            pfd.use {
                FileOutputStream(it.fileDescriptor).use { out ->
                    out.write(MAGIC.toByteArray()); out.write(1)
                    out.write(salt); out.write(iv); out.write(encryptedDb); out.flush()
                    try { it.fileDescriptor.sync() } catch (_: Exception) {}
                }
            }
            Log.e(TAG, "export: SUCCESS wrote ~${4 + 1 + salt.size + iv.size + encryptedDb.size} bytes")
            true
        } catch (e: Exception) {
            Log.e(TAG, "export: EXCEPTION", e); false
        } finally {
            tempExport?.delete()
            backupKey?.let { KeyDerivation.zeroOut(it) }
            KeyDerivation.zeroOut(passphrase)
            if (closedRoom) {
                runCatching { CyzerNotesDatabase.getInstance(context) }
                    .onFailure { Log.w(TAG, "export: could not reopen Room", it) }
            }
        }
    }

    /** Opens a SQLCipher db with v3 default compatibility set BEFORE the first page read. */
    private fun openV3(path: String, key: ByteArray, flags: Int): SQLiteDatabase {
        // Use the hook to set cipher_compatibility right after keying, before page 1 is read.
        val hook = object : net.zetetic.database.sqlcipher.SQLiteDatabaseHook {
            override fun preKey(connection: net.zetetic.database.sqlcipher.SQLiteConnection?) {}
            override fun postKey(connection: net.zetetic.database.sqlcipher.SQLiteConnection?) {
                connection?.execute("PRAGMA cipher_compatibility = 3;", null, null)
                connection?.execute("PRAGMA cipher_default_compatibility = 3;", null, null)
            }
        }
        return SQLiteDatabase.openDatabase(path, rawKeySpec(key), null, flags, hook)
    }

    /**
     * Imports a passphrase-encrypted backup, replacing the current database with a BASE-keyed v3 db.
     */
    suspend fun importDatabase(context: Context, uri: Uri, passphrase: CharArray): ImportResult = withContext(Dispatchers.IO) {
        var backupKey: ByteArray? = null
        var baseKey: ByteArray? = null
        var encTemp: File? = null
        var outTemp: File? = null
        var importTemp: File? = null
        var closedRoom = false
        try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                val magic = ByteArray(4)
                if (!input.readFully(magic) || String(magic) != MAGIC)
                    return@withContext ImportResult.Error("Not a valid Cyzer Notes backup")
                val version = input.read()
                if (version != 1) return@withContext ImportResult.Error("Unsupported backup version")
                val salt = ByteArray(16)
                if (!input.readFully(salt)) return@withContext ImportResult.WrongPassphraseOrCorrupt
                val iv = ByteArray(12)
                if (!input.readFully(iv)) return@withContext ImportResult.WrongPassphraseOrCorrupt

                val encryptedData = input.readBytes()
                val key = KeyDerivation.deriveKey(passphrase, salt)
                backupKey = key

                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, iv))
                val decryptedData = try { cipher.doFinal(encryptedData) }
                catch (e: Exception) { return@withContext ImportResult.WrongPassphraseOrCorrupt }

                val enc = File(context.cacheDir, "import_enc.db")   // passphrase-keyed v3
                encTemp = enc
                if (enc.exists()) enc.delete()
                enc.writeBytes(decryptedData)
                val bk = LockManager(context).getOrCreateBaseKey()
                baseKey = bk
                val out = File(context.cacheDir, "import_out.db")   // base-keyed v3
                outTemp = out
                if (out.exists()) out.delete()
                out.createNewFile() // Ensure file exists before ATTACH

                CyzerNotesDatabase.closeInstance()
                closedRoom = true
                // Open the decrypted backup (v3) and export into a base-keyed db (also v3 via default).
                val src = openV3(enc.path, key, SQLiteDatabase.OPEN_READWRITE)
                try {
                    src.rawExecSQL("ATTACH DATABASE '${out.path}' AS dst KEY \"x'${bk.toHex()}'\";")
                    src.rawExecSQL("SELECT sqlcipher_export('dst');")
                    src.rawExecSQL("DETACH DATABASE dst;")
                } finally {
                    src.close()
                }
                Log.e(TAG, "import: base-keyed export done, outSize=${out.length()}")
                if (!out.exists() || out.length() == 0L) {
                    return@withContext ImportResult.Error("Import produced empty database")
                }

                // Stage the replacement next to the live database, fsync it, then swap atomically.
                val dbFile = context.getDatabasePath("cyzernotes.db")
                dbFile.parentFile?.mkdirs()
                val staged = File(dbFile.parentFile, "${dbFile.name}.importing")
                importTemp = staged
                if (staged.exists()) staged.delete()
                out.inputStream().use { stream ->
                    FileOutputStream(staged).use { output ->
                        stream.copyTo(output)
                        output.flush()
                        output.fd.sync()
                    }
                }

                File(dbFile.path + "-wal").delete()
                File(dbFile.path + "-shm").delete()
                File(dbFile.path + "-journal").delete()
                try {
                    Files.move(
                        staged.toPath(),
                        dbFile.toPath(),
                        StandardCopyOption.ATOMIC_MOVE,
                        StandardCopyOption.REPLACE_EXISTING
                    )
                } catch (_: java.nio.file.AtomicMoveNotSupportedException) {
                    Files.move(staged.toPath(), dbFile.toPath(), StandardCopyOption.REPLACE_EXISTING)
                }
                importTemp = null // Moved into place; must not be deleted by cleanup.
                return@withContext ImportResult.Success
            }
            ImportResult.Error("Failed to open stream")
        } catch (e: Exception) {
            Log.e(TAG, "import: EXCEPTION", e)
            ImportResult.Error(e.message ?: "Unknown error")
        } finally {
            encTemp?.delete()
            outTemp?.delete()
            importTemp?.delete()
            backupKey?.let { KeyDerivation.zeroOut(it) }
            baseKey?.let { KeyDerivation.zeroOut(it) }
            KeyDerivation.zeroOut(passphrase)
            if (closedRoom) {
                runCatching { CyzerNotesDatabase.getInstance(context) }
                    .onFailure { Log.w(TAG, "import: could not reopen Room", it) }
            }
        }
    }

    fun triggerAppRestart(context: Context) = AppRestart.triggerAppRestart(context)

    private fun java.io.InputStream.readFully(buffer: ByteArray): Boolean {
        var offset = 0
        while (offset < buffer.size) {
            val read = read(buffer, offset, buffer.size - offset)
            if (read <= 0) return false
            offset += read
        }
        return true
    }

    private fun ByteArray.toHex(): String = joinToString(separator = "") { "%02x".format(it) }
}
