package com.cyzer.cyzernotes.data.db

import android.content.Context
import android.util.Log
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import net.zetetic.database.sqlcipher.SQLiteDatabaseHook
import net.zetetic.database.sqlcipher.SQLiteConnection

@Database(
    entities = [
        GroupEntity::class,
        NoteEntity::class,
        ChecklistEntity::class,
        TaskEntity::class
    ],
    version = 4,
    exportSchema = false
)
abstract class CyzerNotesDatabase : RoomDatabase() {
    abstract fun groupDao(): GroupDao
    abstract fun noteDao(): NoteDao

    companion object {
        @Volatile private var INSTANCE: CyzerNotesDatabase? = null

        private fun keyToRawSpec(key: ByteArray): ByteArray {
            val hex = key.joinToString("") { "%02x".format(it) }
            // SQLCipher raw-key syntax: x'hex-string'
            // This forces SQLCipher to treat the bytes as a raw encryption key instead of a passphrase.
            return "x'$hex'".toByteArray(Charsets.US_ASCII)
        }

        fun getInstance(context: Context): CyzerNotesDatabase {
            return INSTANCE ?: synchronized(this) {
                if (INSTANCE != null) return@synchronized INSTANCE!!
                
                val activeKey = DbKeyProvider.getActiveKey()
                Log.d("CyzerNotesDB", "Attempting to open database. hasDerivedKey=${DbKeyProvider.hasDerivedKey()}")

                val factory = SupportOpenHelperFactory(keyToRawSpec(activeKey), object : SQLiteDatabaseHook {
                    override fun preKey(connection: SQLiteConnection?) {}
                    override fun postKey(connection: SQLiteConnection?) {
                        // CRITICAL: The app uses SQLCipher 3 compatibility mode for its database format.
                        // This must be set before any page access. Matching settings are also used in BackupHelper.
                        connection?.execute("PRAGMA cipher_compatibility = 3;", null, null)
                    }
                }, true)

                val db = Room.databaseBuilder(
                    context.applicationContext,
                    CyzerNotesDatabase::class.java,
                    "cyzernotes.db"
                )
                    .openHelperFactory(factory)
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    // Note: Destructive migration fallback is disabled to prevent accidental data loss.
                    .addCallback(object : Callback() {
                        override fun onOpen(db: SupportSQLiteDatabase) {
                            super.onOpen(db)
                            db.execSQL("PRAGMA foreign_keys=ON;")
                        }
                    })
                    .build()
                INSTANCE = db
                db
            }
        }

        fun closeInstance() {
            INSTANCE?.close()
            INSTANCE = null
        }
    }
}
