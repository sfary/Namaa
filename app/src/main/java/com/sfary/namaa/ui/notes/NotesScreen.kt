package com.sfary.namaa.ui.notes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Notes
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.EditCalendar
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.sfary.namaa.R
import com.sfary.namaa.data.db.dao.NoteListItem
import com.sfary.namaa.data.db.entity.NoteKind
import com.sfary.namaa.data.repo.NoteFilter
import com.sfary.namaa.domain.text.Markdown
import com.sfary.namaa.ui.LocalFormatters
import com.sfary.namaa.ui.components.ChipRow
import com.sfary.namaa.ui.components.ConfirmDialog
import com.sfary.namaa.ui.components.EmptyState
import com.sfary.namaa.ui.components.NamaaTopBar
import com.sfary.namaa.ui.components.SearchField
import com.sfary.namaa.ui.containerViewModel
import com.sfary.namaa.ui.navigation.Routes
import com.sfary.namaa.ui.theme.Spacing
import java.time.Instant
import java.time.ZoneId

@Composable
fun NotesScreen(nav: NavController) {
    val vm = containerViewModel { NotesViewModel(it.notesRepository, it.time) }
    val notes by vm.notes.collectAsStateWithLifecycle()
    val q by vm.query.collectAsStateWithLifecycle()
    val folders by vm.folders.collectAsStateWithLifecycle()
    val tags by vm.tags.collectAsStateWithLifecycle()
    var searching by rememberSaveable { mutableStateOf(false) }
    var trashItem by rememberSaveable { mutableStateOf<Long?>(null) }
    var confirmEmpty by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        topBar = {
            NamaaTopBar(stringResource(R.string.module_notes), onBack = { nav.popBackStack() }) {
                IconButton(onClick = { searching = !searching; if (!searching) vm.setSearch("") }, modifier = Modifier.testTag("notes_search_toggle")) {
                    Icon(if (searching) Icons.Filled.SearchOff else Icons.Filled.Search, stringResource(R.string.action_search))
                }
                IconButton(onClick = { vm.openTodayJournal { nav.navigate(Routes.noteEditor(it)) } }) {
                    Icon(Icons.Filled.EditCalendar, stringResource(R.string.notes_today_journal))
                }
                IconButton(onClick = { nav.navigate(Routes.NOTES_ORGANIZE) }) {
                    Icon(Icons.Filled.FolderOpen, stringResource(R.string.notes_organize))
                }
            }
        },
        floatingActionButton = {
            if (q.filter != NoteFilter.TRASH) ExtendedFloatingActionButton(
                onClick = { nav.navigate(Routes.noteEditor(0)) },
                icon = { Icon(Icons.Filled.Add, null) },
                text = { Text(stringResource(R.string.notes_new)) },
                modifier = Modifier.testTag("new_note"),
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            if (searching) SearchField(q.search, vm::setSearch, stringResource(R.string.notes_search_hint), Modifier.padding(horizontal = Spacing.lg).testTag("notes_search"))
            ChipRow(NoteFilter.entries, q.filter, { filterLabel(it) }, Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.sm)) { vm.setFilter(it) }
            if (folders.isNotEmpty() || tags.isNotEmpty()) {
                Row(Modifier.padding(horizontal = Spacing.lg), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    if (folders.isNotEmpty()) FilterPicker(
                        label = folders.firstOrNull { it.id == q.folderId }?.name ?: stringResource(R.string.notes_all_folders),
                        options = listOf<Pair<Long?, String>>(null to stringResource(R.string.notes_all_folders)) + folders.map { it.id to it.name },
                        onPick = vm::setFolder,
                    )
                    if (tags.isNotEmpty()) FilterPicker(
                        label = tags.firstOrNull { it.id == q.tagId }?.let { "#" + it.name } ?: stringResource(R.string.notes_all_tags),
                        options = listOf<Pair<Long?, String>>(null to stringResource(R.string.notes_all_tags)) + tags.map { it.id to "#" + it.name },
                        onPick = vm::setTag,
                    )
                }
            }
            val list = notes
            if (q.filter == NoteFilter.TRASH && !list.isNullOrEmpty()) {
                Row(Modifier.fillMaxWidth().padding(horizontal = Spacing.lg), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.notes_trash_hint), style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    TextButton(onClick = { confirmEmpty = true }) {
                        Icon(Icons.Filled.DeleteSweep, null); Spacer(Modifier.width(Spacing.xs)); Text(stringResource(R.string.notes_empty_trash))
                    }
                }
            }
            when {
                list == null -> Unit
                list.isEmpty() -> EmptyState(
                    Icons.AutoMirrored.Filled.Notes,
                    title = when {
                        q.filter == NoteFilter.TRASH -> stringResource(R.string.notes_trash_empty)
                        q.search.isNotBlank() || q.folderId != null || q.tagId != null || q.filter != NoteFilter.ALL -> stringResource(R.string.notes_empty_filtered)
                        else -> stringResource(R.string.notes_empty_title)
                    },
                    body = if (q.filter == NoteFilter.ALL && q.search.isBlank()) stringResource(R.string.notes_empty_body) else null,
                )
                else -> LazyColumn(
                    contentPadding = PaddingValues(start = Spacing.lg, end = Spacing.lg, top = Spacing.sm, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(Spacing.sm),
                    modifier = Modifier.testTag("notes_list"),
                ) {
                    items(list, key = { it.id }) { n ->
                        NoteCard(n, onClick = { if (q.filter == NoteFilter.TRASH) trashItem = n.id else nav.navigate(Routes.noteEditor(n.id)) })
                    }
                }
            }
        }
    }

    trashItem?.let { id ->
        AlertDialog(
            onDismissRequest = { trashItem = null },
            title = { Text(stringResource(R.string.notes_filter_trash)) },
            text = { Text(stringResource(R.string.notes_trash_hint)) },
            confirmButton = { TextButton(onClick = { vm.restore(id); trashItem = null }) { Text(stringResource(R.string.notes_restore)) } },
            dismissButton = {
                TextButton(onClick = { vm.deleteForever(id); trashItem = null }) {
                    Text(stringResource(R.string.notes_delete_forever), color = MaterialTheme.colorScheme.error)
                }
            },
        )
    }
    if (confirmEmpty) ConfirmDialog(
        stringResource(R.string.notes_empty_trash), stringResource(R.string.notes_empty_trash_confirm, notes?.size ?: 0),
        stringResource(R.string.action_delete), destructive = true, onConfirm = vm::emptyTrash, onDismiss = { confirmEmpty = false },
    )
}

@Composable
private fun FilterPicker(label: String, options: List<Pair<Long?, String>>, onPick: (Long?) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    androidx.compose.material3.AssistChip(onClick = { open = true }, label = { Text(label, maxLines = 1) })
    if (open) com.sfary.namaa.ui.components.SelectionDialog(
        title = label, options = options, selected = null, label = { it.second },
        onSelect = { onPick(it.first) }, onDismiss = { open = false },
    )
}

@Composable
fun filterLabel(f: NoteFilter) = stringResource(
    when (f) {
        NoteFilter.ALL -> R.string.notes_filter_all
        NoteFilter.JOURNAL -> R.string.notes_filter_journal
        NoteFilter.PINNED -> R.string.notes_filter_pinned
        NoteFilter.ARCHIVE -> R.string.notes_filter_archive
        NoteFilter.TRASH -> R.string.notes_filter_trash
    },
)

@Composable
fun noteTitle(title: String, kind: NoteKind, journalDate: java.time.LocalDate?): String {
    val f = LocalFormatters.current
    return when {
        title.isNotBlank() -> title
        kind == NoteKind.JOURNAL && journalDate != null -> stringResource(R.string.notes_journal_title, f.date(journalDate))
        else -> stringResource(R.string.notes_untitled)
    }
}

@Composable
private fun NoteCard(n: NoteListItem, onClick: () -> Unit) {
    val f = LocalFormatters.current
    Card(onClick = onClick, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth().testTag("note_${n.id}")) {
        Column(Modifier.padding(Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (n.kind == NoteKind.JOURNAL) {
                    Icon(Icons.Filled.EditCalendar, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary); Spacer(Modifier.width(Spacing.xs))
                }
                Text(noteTitle(n.title, n.kind, n.journalDate), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                if (n.isPinned) Icon(Icons.Filled.PushPin, stringResource(R.string.notes_filter_pinned), Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
            }
            val preview = Markdown.toPlain(n.preview)
            if (preview.isNotBlank()) Text(preview, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 3, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(f.date(Instant.ofEpochMilli(n.updatedAt).atZone(ZoneId.systemDefault()).toLocalDate()), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (!n.tags.isNullOrBlank()) {
                    Spacer(Modifier.width(Spacing.sm))
                    Text(n.tags.split(", ").joinToString(" ") { "#$it" }, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                }
                Spacer(Modifier.weight(1f))
                if (n.attachmentCount > 0) {
                    Icon(Icons.Filled.AttachFile, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(f.number(n.attachmentCount.toLong()), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
