package com.cyzer.cyzernotes.viewmodel

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.withTransaction
import com.cyzer.cyzernotes.data.db.CyzerNotesDatabase
import com.cyzer.cyzernotes.data.db.GroupEntity
import com.cyzer.cyzernotes.data.model.*
import com.cyzer.cyzernotes.ui.dashboard.SelectionState
import com.cyzer.cyzernotes.util.SettingsManager
import com.cyzer.cyzernotes.util.toCyzerNote
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class DashboardViewModel(application: Application) : AndroidViewModel(application) {
    init {
        Log.d("DashboardVM", "DashboardViewModel created!")
    }
    private fun getNoteDao() = CyzerNotesDatabase.getInstance(getApplication()).noteDao()
    private fun getGroupDao() = CyzerNotesDatabase.getInstance(getApplication()).groupDao()
    private val settings = SettingsManager.get(application)

    private val _searchQuery = MutableStateFlow("")
    private val _groupId = MutableStateFlow<Long?>(null)
    private val _typeFilter = MutableStateFlow<NoteType?>(null)
    private val _sortMode = MutableStateFlow(settings.sortMode)

    val selectedGroupId: StateFlow<Long?> = _groupId.asStateFlow()
    val typeFilter: StateFlow<NoteType?> = _typeFilter.asStateFlow()
    val sortMode: StateFlow<SortMode> = _sortMode.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
    val notes: StateFlow<List<CyzerNote>> = combine(
        _searchQuery.debounce(300),
        _groupId,
        _typeFilter,
        _sortMode
    ) { query, groupId, typeFilt, sort ->
        StateParams(query, groupId, typeFilt, sort)
    }.flatMapLatest { params ->
        val baseFlow = when (params.groupId) {
            null -> getNoteDao().getAllActiveNotes()
            -1L -> getNoteDao().getUncategorisedActiveNotes()
            else -> getNoteDao().getActiveNotesByGroup(params.groupId)
        }
        baseFlow.map { entities ->
            entities.map { it.toCyzerNote() }
                .filter { note ->
                    if (params.type != null && note.type != params.type) return@filter false

                    if (params.query.isBlank()) true
                    else {
                        note.title.contains(params.query, ignoreCase = true) ||
                                (note.plainText?.contains(params.query, ignoreCase = true) ?: false) ||
                                note.checkItems?.any { it.text.contains(params.query, ignoreCase = true) } ?: false ||
                                note.taskItems?.any { 
                                    it.text.contains(params.query, ignoreCase = true) || 
                                    it.description.contains(params.query, ignoreCase = true) 
                                } ?: false
                    }
                }
                .sortedWith(getComparator(params.sort))
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private fun getComparator(mode: SortMode): Comparator<CyzerNote> {
        return compareByDescending<CyzerNote> { it.pinned }
            .then { a, b ->
                when (mode) {
                    SortMode.UPDATED_DESC -> b.updatedAt.compareTo(a.updatedAt)
                    SortMode.CREATED_DESC -> b.createdAt.compareTo(a.createdAt)
                    SortMode.TITLE_ASC -> a.title.lowercase().compareTo(b.title.lowercase())
                }
            }
    }

    val groups: StateFlow<List<GroupEntity>> = getGroupDao().getAllGroups()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun setSearchQuery(q: String) { _searchQuery.value = q }
    fun setGroupFilter(id: Long?) { _groupId.value = id }
    fun setTypeFilter(type: NoteType?) { _typeFilter.value = type }
    
    fun setSortMode(mode: SortMode) {
        settings.sortMode = mode
        _sortMode.value = mode
    }

    // ── Multi-selection ───────────────────────────────────
    private val _selectedIds = MutableStateFlow<Set<String>>(emptySet())
    val selectedIds: StateFlow<Set<String>> = _selectedIds.asStateFlow()

    fun toggleSelection(id: String) {
        _selectedIds.update { SelectionState.toggle(it, id) }
    }

    fun clearSelection() {
        _selectedIds.value = emptySet()
    }

    fun pruneSelection(validIds: Set<String>) {
        _selectedIds.update { SelectionState.prune(it, validIds) }
    }

    fun setPinnedForSelection(pinned: Boolean) {
        val ids = _selectedIds.value.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch { getNoteDao().updatePinStatusBatch(ids, pinned) }
    }

    fun moveSelectionToFolder(groupId: Long?) {
        val ids = _selectedIds.value.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            getNoteDao().updateGroupIdBatch(ids, groupId)
            _selectedIds.value = emptySet()
        }
    }

    fun deleteSelection(onUndo: (List<String>) -> Unit) {
        val ids = _selectedIds.value.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            getNoteDao().softDeleteBatch(ids, System.currentTimeMillis())
            _selectedIds.value = emptySet()
            onUndo(ids)
        }
    }

    fun restoreNotes(ids: List<String>) {
        if (ids.isEmpty()) return
        viewModelScope.launch { getNoteDao().restoreBatch(ids) }
    }

    fun togglePin(id: String) {
        viewModelScope.launch {
            val dao = getNoteDao()
            val note = dao.getNoteById(id) ?: return@launch
            dao.updatePinStatus(id, !note.pinned)
        }
    }

    fun moveNoteToFolder(id: String, groupId: Long?) {
        viewModelScope.launch { getNoteDao().updateGroupId(id, groupId) }
    }

    fun deleteNote(id: String, onUndo: (String) -> Unit) {
        viewModelScope.launch {
            getNoteDao().softDelete(id, System.currentTimeMillis())
            onUndo(id)
        }
    }

    fun restoreNote(id: String) {
        viewModelScope.launch { getNoteDao().restore(id) }
    }

    fun addGroup(name: String) = viewModelScope.launch { getGroupDao().insertGroup(GroupEntity(name = name)) }
    fun updateGroup(group: GroupEntity) = viewModelScope.launch { getGroupDao().updateGroup(group) }
    fun deleteGroup(group: GroupEntity) = viewModelScope.launch {
        CyzerNotesDatabase.getInstance(getApplication()).withTransaction {
            getNoteDao().clearGroupForNotes(group.id)
            getGroupDao().deleteGroup(group)
        }
    }

    private data class StateParams(
        val query: String,
        val groupId: Long?,
        val type: NoteType?,
        val sort: SortMode
    )
}
