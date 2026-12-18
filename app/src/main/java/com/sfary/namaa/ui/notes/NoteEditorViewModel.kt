package com.sfary.namaa.ui.notes

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.TextRange
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.insert
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sfary.namaa.data.db.dao.FolderWithCount
import com.sfary.namaa.data.db.entity.NoteEntity
import com.sfary.namaa.data.db.entity.TagEntity
import com.sfary.namaa.data.repo.NotesRepository
import com.sfary.namaa.domain.text.Markdown
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Editor with automatic saving: every change is written ~400 ms after typing pauses, and any
 * pending change is flushed when the screen stops or closes (on an app-wide scope, so it
 * completes even after the ViewModel is cleared). A new note is only created once it has content.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class NoteEditorViewModel(
    private val repo: NotesRepository,
    private val appScope: CoroutineScope,
    initialId: Long,
) : ViewModel() {
    val noteId = MutableStateFlow(initialId)
    val titleState = TextFieldState()
    val bodyState = TextFieldState()
    val title: String get() = titleState.text.toString()
    val bodyText: String get() = bodyState.text.toString()
    var loaded by mutableStateOf(initialId == 0L)
        private set
    var saving by mutableStateOf(false)
        private set
    var preview by mutableStateOf(false)

    private var dirty = false
    private var saveJob: Job? = null
    private val saveMutex = Mutex()

    val note: StateFlow<NoteEntity?> = noteId.flatMapLatest { if (it == 0L) flowOf(null) else repo.observe(it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val tags: StateFlow<List<TagEntity>> = noteId.flatMapLatest { if (it == 0L) flowOf(emptyList()) else repo.observeTagsOf(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val folders: StateFlow<List<FolderWithCount>> = repo.observeFolders().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val categories: StateFlow<List<String>> = repo.observeCategories().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch {
            if (initialId != 0L) {
                repo.get(initialId)?.let { n ->
                    titleState.setTextAndPlaceCursorAtEnd(n.title)
                    bodyState.setTextAndPlaceCursorAtEnd(n.body)
                    preview = n.body.isNotBlank()
                }
                loaded = true
            }
            // Every edit (typing, formatting, checklist toggles) schedules an autosave.
            snapshotFlow { titleState.text.toString() to bodyState.text.toString() }
                .distinctUntilChanged().drop(1).collect { changed() }
        }
    }

    fun toggleCheck(line: Int) {
        val updated = Markdown.toggleCheck(bodyText, line)
        bodyState.edit { replace(0, length, updated) }
    }

    /** Applies a formatting action at the cursor (wraps the selection or prefixes the line). */
    fun format(action: FormatAction) {
        val t = bodyText
        val sel = bodyState.selection
        bodyState.edit {
            when (action) {
                FormatAction.BOLD, FormatAction.ITALIC -> {
                    val mark = if (action == FormatAction.BOLD) "**" else "*"
                    val start = sel.min; val end = sel.max
                    insert(end, mark)
                    insert(start, mark)
                    selection = TextRange(if (start == end) start + mark.length else end + 2 * mark.length)
                }
                FormatAction.HEADING, FormatAction.BULLET, FormatAction.CHECK, FormatAction.QUOTE -> {
                    val prefix = when (action) {
                        FormatAction.HEADING -> "## "; FormatAction.BULLET -> "- "; FormatAction.CHECK -> "- [ ] "; else -> "> "
                    }
                    val lineStart = if (sel.min == 0) 0 else t.lastIndexOf('\n', sel.min - 1) + 1
                    insert(lineStart, prefix)
                    selection = TextRange(sel.min + prefix.length)
                }
            }
        }
    }

    private fun changed() {
        dirty = true
        saveJob?.cancel()
        saveJob = viewModelScope.launch {
            delay(400)
            save()
        }
    }

    /** Creates the note if needed and returns its id (used before attaching files or links). */
    suspend fun ensureCreated(): Long = saveMutex.withLock {
        if (noteId.value == 0L) {
            noteId.value = repo.create(title.trim(), bodyText)
            dirty = false
        }
        noteId.value
    }

    suspend fun save() {
        if (!dirty) return
        saving = true
        try {
            withContext(NonCancellable) {
                saveMutex.withLock {
                    val id = noteId.value
                    if (id == 0L) {
                        if (title.isNotBlank() || bodyText.isNotBlank()) noteId.value = repo.create(title.trim(), bodyText)
                    } else {
                        repo.saveContent(id, title.trim(), bodyText)
                    }
                    dirty = false
                }
            }
        } finally {
            saving = false
        }
    }

    /** Called on ON_STOP and when leaving; runs on the app scope so it is never cancelled midway. */
    fun flush() {
        if (!dirty) return
        saveJob?.cancel()
        appScope.launch { save() }
    }

    override fun onCleared() {
        flush()
        super.onCleared()
    }

    fun setPinned(p: Boolean) = launchWithNote { repo.setPinned(it, p) }
    fun setArchived(a: Boolean) = launchWithNote { repo.setArchived(it, a) }
    fun moveToTrash(done: () -> Unit) = launchWithNote { repo.moveToTrash(it); done() }
    fun restore() = launchWithNote { repo.restore(it) }
    fun deleteForever(done: () -> Unit) = launchWithNote { repo.deletePermanently(it); dirty = false; done() }
    fun setFolder(folderId: Long?) = launchWithNote { repo.setFolder(it, folderId) }
    fun setCategory(c: String?) = launchWithNote { repo.setCategory(it, c) }
    fun addTag(name: String) = launchWithNote { repo.addTag(it, name) }
    fun removeTag(tagId: Long) = launchWithNote { repo.removeTag(it, tagId) }

    private fun launchWithNote(block: suspend (Long) -> Unit) = viewModelScope.launch {
        save()
        block(ensureCreated())
    }
}

enum class FormatAction { HEADING, BOLD, ITALIC, BULLET, CHECK, QUOTE }
