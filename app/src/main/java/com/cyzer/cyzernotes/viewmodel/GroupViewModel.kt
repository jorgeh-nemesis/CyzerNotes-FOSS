package com.cyzer.cyzernotes.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.withTransaction
import com.cyzer.cyzernotes.data.db.CyzerNotesDatabase
import com.cyzer.cyzernotes.data.db.GroupEntity
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class GroupViewModel(application: Application) : AndroidViewModel(application) {
    private val db = CyzerNotesDatabase.getInstance(application)
    private val groupDao = db.groupDao()
    private val noteDao = db.noteDao()

    val groups: StateFlow<List<GroupEntity>> = groupDao.getAllGroups()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun addGroup(name: String) = viewModelScope.launch { groupDao.insertGroup(GroupEntity(name = name)) }
    fun updateGroup(group: GroupEntity) = viewModelScope.launch { groupDao.updateGroup(group) }
    fun deleteGroup(group: GroupEntity) = viewModelScope.launch {
        db.withTransaction {
            noteDao.clearGroupForNotes(group.id)
            groupDao.deleteGroup(group)
        }
    }
}
