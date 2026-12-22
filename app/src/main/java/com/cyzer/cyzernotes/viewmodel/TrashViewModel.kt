package com.cyzer.cyzernotes.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.cyzer.cyzernotes.data.db.CyzerNotesDatabase
import com.cyzer.cyzernotes.data.model.CyzerNote
import com.cyzer.cyzernotes.reminder.ReminderScheduler
import com.cyzer.cyzernotes.util.toCyzerNote
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class TrashViewModel(application: Application) : AndroidViewModel(application) {
    private fun getNoteDao() = CyzerNotesDatabase.getInstance(getApplication()).noteDao()

    val trashedNotes: StateFlow<List<CyzerNote>> = getNoteDao().getTrashedNotes()
        .map { list -> list.map { it.toCyzerNote() } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun restoreNote(noteId: String) {
        viewModelScope.launch {
            getNoteDao().restore(noteId)
            ReminderScheduler.rescheduleAll(getApplication())
        }
    }

    fun deleteForever(noteId: String) {
        viewModelScope.launch {
            ReminderScheduler.cancelForNote(getApplication(), noteId)
            val dao = getNoteDao()
            val note = dao.getNoteById(noteId) ?: return@launch
            dao.hardDeleteNote(note)
        }
    }

    fun emptyTrash() {
        viewModelScope.launch {
            val ids = trashedNotes.value.map { it.id }
            ids.forEach { ReminderScheduler.cancelForNote(getApplication(), it) }
            getNoteDao().emptyTrash()
        }
    }
}
