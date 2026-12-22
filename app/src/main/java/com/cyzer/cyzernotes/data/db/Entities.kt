package com.cyzer.cyzernotes.data.db

import androidx.room.*

@Entity(tableName = "groups")
data class GroupEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String
)

@Entity(tableName = "notes")
data class NoteEntity(
    @PrimaryKey val id: String,
    val title: String,
    val timestamp: String, // Keeping for now to backfill, will stop reading later
    val type: String,             // NoteType.name
    val groupId: Long?,
    val plainText: String?,
    val createdAt: Long = 0,
    val updatedAt: Long = 0,
    val pinned: Boolean = false,
    val isDeleted: Boolean = false,
    val deletedAt: Long? = null,
    val orderIndex: Long = 0
)

@Entity(
    tableName = "checklist_items",
    foreignKeys = [ForeignKey(
        entity = NoteEntity::class,
        parentColumns = ["id"],
        childColumns = ["noteId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index("noteId")]
)
data class ChecklistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val noteId: String,
    val text: String,
    val checked: Boolean = false,
    val orderIndex: Long = 0
)

@Entity(
    tableName = "task_items",
    foreignKeys = [ForeignKey(
        entity = NoteEntity::class,
        parentColumns = ["id"],
        childColumns = ["noteId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index("noteId")]
)
data class TaskEntity(
    /** Stable UUID, preserved across saves so reminders survive edits. */
    @PrimaryKey val id: String,
    val noteId: String,
    val text: String,
    val description: String = "",
    val checked: Boolean = false,
    val dueDate: String = "",
    val priority: String = "MEDIUM",  // Priority.name
    val orderIndex: Long = 0
)

@Entity(
    tableName = "task_reminders",
    foreignKeys = [
        ForeignKey(
            entity = NoteEntity::class,
            parentColumns = ["id"],
            childColumns = ["noteId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = TaskEntity::class,
            parentColumns = ["id"],
            childColumns = ["taskId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("noteId"), Index("taskId"), Index("triggerAt")]
)
data class TaskReminderEntity(
    @PrimaryKey val id: String,
    val taskId: String,
    val noteId: String,
    val triggerAt: Long,
    val preset: String,          // ReminderPreset.name
    val daysBefore: Int? = null,
    val hour: Int = 9,
    val minute: Int = 0,
    val createdAt: Long = 0
)

data class NoteWithItems(
    @Embedded val note: NoteEntity,
    @Relation(parentColumn = "id", entityColumn = "noteId")
    val checklistItems: List<ChecklistEntity>,
    @Relation(parentColumn = "id", entityColumn = "noteId")
    val taskItems: List<TaskEntity>,
    @Relation(parentColumn = "id", entityColumn = "noteId")
    val reminders: List<TaskReminderEntity> = emptyList()
)

/** Flat projection used by the alarm scheduler. */
data class ReminderWithTask(
    @Embedded val reminder: TaskReminderEntity,
    val taskText: String,
    val taskChecked: Boolean,
    val noteTitle: String
)

data class NoteWithChecklist(
    @Embedded val note: NoteEntity,
    @Relation(parentColumn = "id", entityColumn = "noteId")
    val items: List<ChecklistEntity>
)

data class NoteWithTasks(
    @Embedded val note: NoteEntity,
    @Relation(parentColumn = "id", entityColumn = "noteId")
    val tasks: List<TaskEntity>
)
