package com.cyzer.cyzernotes.data.db

import android.util.Log
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import org.json.JSONArray

val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        // Safe column addition
        fun addColumnSafe(table: String, column: String, type: String) {
            try {
                db.execSQL("ALTER TABLE `$table` ADD COLUMN `$column` $type")
            } catch (e: Exception) {
                if (!e.message.orEmpty().contains("duplicate column", ignoreCase = true)) {
                    throw e
                }
                Log.w("CyzerNotesMigration", "Column $table.$column already exists", e)
            }
        }

        addColumnSafe("notes", "createdAt", "INTEGER NOT NULL DEFAULT 0")
        addColumnSafe("notes", "updatedAt", "INTEGER NOT NULL DEFAULT 0")
        addColumnSafe("notes", "pinned", "INTEGER NOT NULL DEFAULT 0")
        addColumnSafe("notes", "isDeleted", "INTEGER NOT NULL DEFAULT 0")
        addColumnSafe("notes", "deletedAt", "INTEGER")
        addColumnSafe("notes", "orderIndex", "INTEGER NOT NULL DEFAULT 0")

        // Backfill
        db.execSQL("""
            UPDATE `notes` SET 
            `createdAt` = CAST(strftime('%s', 'now') AS INTEGER) * 1000,
            `updatedAt` = CAST(strftime('%s', 'now') AS INTEGER) * 1000,
            `orderIndex` = rowid
            WHERE `createdAt` = 0
        """)

        // Clean removal of tags (if partially created in dev)
        db.execSQL("DROP TABLE IF EXISTS `tags`")
        db.execSQL("DROP TABLE IF EXISTS `note_tag_cross_ref`")

        // Remove FTS
        db.execSQL("DROP TABLE IF EXISTS `notes_fts`")
    }
}

val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        // Clean removal of tags table if they existed in version 2
        db.execSQL("DROP TABLE IF EXISTS `tags`")
        db.execSQL("DROP TABLE IF EXISTS `note_tag_cross_ref`")
    }
}

val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        // Normalized child tables replacing the serializedItems JSON blob.
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `checklist_items` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `noteId` TEXT NOT NULL,
                `text` TEXT NOT NULL,
                `checked` INTEGER NOT NULL,
                `orderIndex` INTEGER NOT NULL,
                FOREIGN KEY(`noteId`) REFERENCES `notes`(`id`) ON DELETE CASCADE
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_checklist_items_noteId` ON `checklist_items` (`noteId`)")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `task_items` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `noteId` TEXT NOT NULL,
                `text` TEXT NOT NULL,
                `description` TEXT NOT NULL,
                `checked` INTEGER NOT NULL,
                `dueDate` TEXT NOT NULL,
                `priority` TEXT NOT NULL,
                `orderIndex` INTEGER NOT NULL,
                FOREIGN KEY(`noteId`) REFERENCES `notes`(`id`) ON DELETE CASCADE
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_task_items_noteId` ON `task_items` (`noteId`)")

        // Backfill from the legacy JSON blob into the normalized tables.
        val cursor = db.query("SELECT `id`, `type`, `serializedItems` FROM `notes`")
        cursor.use {
            val idIdx = it.getColumnIndexOrThrow("id")
            val typeIdx = it.getColumnIndexOrThrow("type")
            val itemsIdx = it.getColumnIndexOrThrow("serializedItems")
            while (it.moveToNext()) {
                val noteId = it.getString(idIdx)
                val type = it.getString(typeIdx)
                val json = if (it.isNull(itemsIdx)) null else it.getString(itemsIdx)
                if (json.isNullOrBlank()) continue

                val arr = try { JSONArray(json) } catch (e: Exception) { null } ?: continue

                when (type) {
                    "CHECKLIST" -> {
                        for (i in 0 until arr.length()) {
                            val obj = arr.getJSONObject(i)
                            db.execSQL(
                                "INSERT INTO `checklist_items` (`noteId`, `text`, `checked`, `orderIndex`) VALUES (?, ?, ?, ?)",
                                arrayOf<Any?>(
                                    noteId,
                                    obj.optString("text", ""),
                                    if (obj.optBoolean("checked", false)) 1 else 0,
                                    i.toLong()
                                )
                            )
                        }
                    }
                    "TASK" -> {
                        for (i in 0 until arr.length()) {
                            val obj = arr.getJSONObject(i)
                            db.execSQL(
                                "INSERT INTO `task_items` (`noteId`, `text`, `description`, `checked`, `dueDate`, `priority`, `orderIndex`) VALUES (?, ?, ?, ?, ?, ?, ?)",
                                arrayOf<Any?>(
                                    noteId,
                                    obj.optString("text", ""),
                                    obj.optString("description", ""),
                                    if (obj.optBoolean("checked", false)) 1 else 0,
                                    obj.optString("dueDate", ""),
                                    obj.optString("priority", "MEDIUM"),
                                    i.toLong()
                                )
                            )
                        }
                    }
                }
            }
        }

        // Recreate `notes` without the now-redundant serializedItems column.
        db.execSQL(
            """
            CREATE TABLE `notes_new` (
                `id` TEXT NOT NULL PRIMARY KEY,
                `title` TEXT NOT NULL,
                `timestamp` TEXT NOT NULL,
                `type` TEXT NOT NULL,
                `groupId` INTEGER,
                `plainText` TEXT,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                `pinned` INTEGER NOT NULL,
                `isDeleted` INTEGER NOT NULL,
                `deletedAt` INTEGER,
                `orderIndex` INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            INSERT INTO `notes_new` (`id`, `title`, `timestamp`, `type`, `groupId`, `plainText`, `createdAt`, `updatedAt`, `pinned`, `isDeleted`, `deletedAt`, `orderIndex`)
            SELECT `id`, `title`, `timestamp`, `type`, `groupId`, `plainText`, `createdAt`, `updatedAt`, `pinned`, `isDeleted`, `deletedAt`, `orderIndex` FROM `notes`
            """.trimIndent()
        )
        db.execSQL("DROP TABLE `notes`")
        db.execSQL("ALTER TABLE `notes_new` RENAME TO `notes`")
    }
}

val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        // Task ids become stable UUIDs so a reminder can outlive an auto-save.
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `task_items_new` (
                `id` TEXT NOT NULL PRIMARY KEY,
                `noteId` TEXT NOT NULL,
                `text` TEXT NOT NULL,
                `description` TEXT NOT NULL,
                `checked` INTEGER NOT NULL,
                `dueDate` TEXT NOT NULL,
                `priority` TEXT NOT NULL,
                `orderIndex` INTEGER NOT NULL,
                FOREIGN KEY(`noteId`) REFERENCES `notes`(`id`) ON DELETE CASCADE
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            INSERT OR REPLACE INTO `task_items_new`
                (`id`, `noteId`, `text`, `description`, `checked`, `dueDate`, `priority`, `orderIndex`)
            SELECT lower(hex(randomblob(16))), `noteId`, `text`, `description`, `checked`, `dueDate`, `priority`, `orderIndex`
            FROM `task_items`
            """.trimIndent()
        )
        db.execSQL("DROP TABLE `task_items`")
        db.execSQL("ALTER TABLE `task_items_new` RENAME TO `task_items`")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_task_items_noteId` ON `task_items` (`noteId`)")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `task_reminders` (
                `id` TEXT NOT NULL PRIMARY KEY,
                `taskId` TEXT NOT NULL,
                `noteId` TEXT NOT NULL,
                `triggerAt` INTEGER NOT NULL,
                `preset` TEXT NOT NULL,
                `daysBefore` INTEGER,
                `hour` INTEGER NOT NULL,
                `minute` INTEGER NOT NULL,
                `createdAt` INTEGER NOT NULL,
                FOREIGN KEY(`noteId`) REFERENCES `notes`(`id`) ON DELETE CASCADE,
                FOREIGN KEY(`taskId`) REFERENCES `task_items`(`id`) ON DELETE CASCADE
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_task_reminders_noteId` ON `task_reminders` (`noteId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_task_reminders_taskId` ON `task_reminders` (`taskId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_task_reminders_triggerAt` ON `task_reminders` (`triggerAt`)")
    }
}
