package com.sfary.namaa.ui.notes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sfary.namaa.core.TimeProvider
import com.sfary.namaa.data.db.dao.FolderWithCount
import com.sfary.namaa.data.db.dao.NoteListItem
import com.sfary.namaa.data.db.dao.TagWithCount
import com.sfary.namaa.data.repo.NoteFilter
import com.sfary.namaa.data.repo.NoteQuery
import com.sfary.namaa.data.repo.NotesRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class NotesViewModel(private val repo: NotesRepository, private val time: TimeProvider) : ViewModel() {
    val query = MutableStateFlow(NoteQuery())

    val notes: StateFlow<List<NoteListItem>?> = query
        .debounce { if (it.search.isEmpty()) 0 else 200 }
        .flatMapLatest { repo.observeList(it) }
        .map<List<NoteListItem>, List<NoteListItem>?> { it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val folders: StateFlow<List<FolderWithCount>> = repo.observeFolders().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val tags: StateFlow<List<TagWithCount>> = repo.observeTags().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun setFilter(f: NoteFilter) = query.update { it.copy(filter = f) }
    fun setSearch(s: String) = query.update { it.copy(search = s) }
    fun setFolder(id: Long?) = query.update { it.copy(folderId = id) }
    fun setTag(id: Long?) = query.update { it.copy(tagId = id) }

    fun openTodayJournal(onOpen: (Long) -> Unit) = viewModelScope.launch { onOpen(repo.journalFor(time.today())) }
    fun restore(id: Long) = viewModelScope.launch { repo.restore(id) }
    fun deleteForever(id: Long) = viewModelScope.launch { repo.deletePermanently(id) }
    fun emptyTrash() = viewModelScope.launch { repo.emptyTrash() }
}
