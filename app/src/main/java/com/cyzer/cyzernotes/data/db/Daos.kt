package com.cyzer.cyzernotes.data.db

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface GroupDao {
    @Query("SELECT * FROM `groups` ORDER BY name ASC")
    fun getAllGroups(): Flow<List<GroupEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGroup(group: GroupEntity): Long

    @Update
    suspend fun updateGroup(group: GroupEntity)

    @Delete
    suspend fun deleteGroup(group: GroupEntity)
}

@Dao
interface NoteDao {
    @Transaction
    @Query("SELECT * FROM notes WHERE isDeleted = 0")
    fun getAllActiveNotes(): Flow<List<NoteWithItems>>

    @Transaction
    @Query("SELECT * FROM notes WHERE isDeleted = 0")
    suspend fun getAllActiveNotesOnce(): List<NoteWithItems>

    @Transaction
    @Query("SELECT * FROM notes WHERE groupId = :groupId AND isDeleted = 0")
    fun getActiveNotesByGroup(groupId: Long): Flow<List<NoteWithItems>>

    @Transaction
    @Query("SELECT * FROM notes WHERE groupId IS NULL AND isDeleted = 0")
    fun getUncategorisedActiveNotes(): Flow<List<NoteWithItems>>

    @Transaction
    @Query("SELECT * FROM notes WHERE isDeleted = 1 ORDER BY deletedAt DESC")
    fun getTrashedNotes(): Flow<List<NoteWithItems>>

    @Query("SELECT * FROM notes WHERE id = :id")
    suspend fun getNoteById(id: String): NoteEntity?

    @Transaction
    @Query("SELECT * FROM notes WHERE id = :id")
    suspend fun getNoteWithItemsById(id: String): NoteWithItems?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNote(note: NoteEntity)

    @Query("DELETE FROM checklist_items WHERE noteId = :noteId")
    suspend fun clearChecklistItems(noteId: String)

    @Query("DELETE FROM task_items WHERE noteId = :noteId")
    suspend fun clearTaskItems(noteId: String)

    @Insert
    suspend fun insertChecklistItems(items: List<ChecklistEntity>)

    @Insert
    suspend fun insertTaskItems(items: List<TaskEntity>)

    @Transaction
    suspend fun saveNoteWithItems(
        note: NoteEntity,
        checklistItems: List<ChecklistEntity>,
        taskItems: List<TaskEntity>
    ) {
        insertNote(note)
        clearChecklistItems(note.id)
        clearTaskItems(note.id)
        if (checklistItems.isNotEmpty()) insertChecklistItems(checklistItems)
        if (taskItems.isNotEmpty()) insertTaskItems(taskItems)
    }

    @Delete
    suspend fun hardDeleteNote(note: NoteEntity)

    @Query("DELETE FROM notes WHERE isDeleted = 1")
    suspend fun emptyTrash()

    @Query("UPDATE notes SET pinned = :pinned WHERE id = :id")
    suspend fun updatePinStatus(id: String, pinned: Boolean)

    @Query("UPDATE notes SET pinned = :pinned WHERE id IN (:ids)")
    suspend fun updatePinStatusBatch(ids: List<String>, pinned: Boolean)

    @Query("UPDATE notes SET groupId = :groupId WHERE id = :id")
    suspend fun updateGroupId(id: String, groupId: Long?)

    @Query("UPDATE notes SET groupId = :groupId WHERE id IN (:ids)")
    suspend fun updateGroupIdBatch(ids: List<String>, groupId: Long?)

    @Query("UPDATE notes SET groupId = NULL WHERE groupId = :groupId")
    suspend fun clearGroupForNotes(groupId: Long)

    @Query("UPDATE notes SET orderIndex = :orderIndex WHERE id = :id")
    suspend fun updateOrderIndex(id: String, orderIndex: Long)

    @Query("UPDATE notes SET isDeleted = 1, deletedAt = :now WHERE id = :id")
    suspend fun softDelete(id: String, now: Long)

    @Query("UPDATE notes SET isDeleted = 1, deletedAt = :now WHERE id IN (:ids)")
    suspend fun softDeleteBatch(ids: List<String>, now: Long)

    @Query("UPDATE notes SET isDeleted = 0, deletedAt = NULL WHERE id = :id")
    suspend fun restore(id: String)

    @Query("UPDATE notes SET isDeleted = 0, deletedAt = NULL WHERE id IN (:ids)")
    suspend fun restoreBatch(ids: List<String>)
}
