package com.sfary.namaa.ui.notes

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.FormatItalic
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Title
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.sfary.namaa.R
import com.sfary.namaa.data.db.entity.NoteKind
import com.sfary.namaa.data.db.entity.OwnerType
import com.sfary.namaa.ui.LocalFormatters
import com.sfary.namaa.ui.components.AttachmentsSection
import com.sfary.namaa.ui.components.ConfirmDialog
import com.sfary.namaa.ui.components.LinksSection
import com.sfary.namaa.ui.components.MarkdownText
import com.sfary.namaa.ui.components.NamaaTopBar
import com.sfary.namaa.ui.components.SelectionDialog
import com.sfary.namaa.ui.containerViewModel
import com.sfary.namaa.ui.navigation.Routes
import com.sfary.namaa.ui.theme.Spacing
import java.time.Instant
import java.time.ZoneId

@Composable
fun NoteEditorScreen(nav: NavController, noteId: Long) {
    val vm = containerViewModel(key = "note-$noteId") { NoteEditorViewModel(it.notesRepository, it.appScope, noteId) }
    val note by vm.note.collectAsStateWithLifecycle()
    val tags by vm.tags.collectAsStateWithLifecycle()
    val folders by vm.folders.collectAsStateWithLifecycle()
    val categories by vm.categories.collectAsStateWithLifecycle()
    val f = LocalFormatters.current
    var menu by rememberSaveable { mutableStateOf(false) }
    var dialog by rememberSaveable { mutableStateOf<String?>(null) }

    // Flush pending edits whenever the screen stops (app switch, screen off, navigation).
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_STOP) vm.flush() }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs); vm.flush() }
    }

    val trashed = note?.deletedAt != null
    Scaffold(
        topBar = {
            NamaaTopBar(
                title = if (note?.kind == NoteKind.JOURNAL) stringResource(R.string.notes_filter_journal) else "",
                onBack = { vm.flush(); nav.popBackStack() },
            ) {
                IconButton(onClick = { vm.preview = !vm.preview }, modifier = Modifier.testTag("toggle_preview")) {
                    Icon(if (vm.preview) Icons.Filled.Edit else Icons.Filled.Visibility, stringResource(if (vm.preview) R.string.notes_edit else R.string.notes_preview))
                }
                val pinned = note?.isPinned == true
                IconButton(onClick = { vm.setPinned(!pinned) }) {
                    Icon(if (pinned) Icons.Filled.PushPin else Icons.Outlined.PushPin, stringResource(if (pinned) R.string.notes_unpin else R.string.notes_pin))
                }
                IconButton(onClick = { menu = true }, modifier = Modifier.testTag("note_menu")) { Icon(Icons.Filled.MoreVert, stringResource(R.string.action_more_options)) }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    val archived = note?.isArchived == true
                    DropdownMenuItem(text = { Text(stringResource(if (archived) R.string.notes_unarchive else R.string.notes_archive)) },
                        leadingIcon = { Icon(Icons.Filled.Archive, null) }, onClick = { menu = false; vm.setArchived(!archived) })
                    if (trashed) {
                        DropdownMenuItem(text = { Text(stringResource(R.string.notes_restore)) }, onClick = { menu = false; vm.restore() })
                        DropdownMenuItem(text = { Text(stringResource(R.string.notes_delete_forever)) }, onClick = { menu = false; dialog = "delete" })
                    } else {
                        DropdownMenuItem(text = { Text(stringResource(R.string.notes_move_to_trash)) }, modifier = Modifier.testTag("menu_trash"),
                            onClick = { menu = false; vm.moveToTrash { nav.popBackStack() } })
                    }
                }
            }
        },
    ) { padding ->
        if (!vm.loaded) return@Scaffold
        Column(Modifier.fillMaxSize().padding(padding).imePadding().verticalScroll(rememberScrollState()).padding(horizontal = Spacing.lg)) {
            BasicTextField(
                state = vm.titleState,
                textStyle = MaterialTheme.typography.headlineSmall.copy(color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                lineLimits = TextFieldLineLimits.SingleLine,
                modifier = Modifier.fillMaxWidth().padding(vertical = Spacing.sm).testTag("note_title"),
                decorator = { inner ->
                    if (vm.titleState.text.isEmpty()) Text(
                        if (note?.kind == NoteKind.JOURNAL && note?.journalDate != null) stringResource(R.string.notes_journal_title, f.date(note!!.journalDate!!))
                        else stringResource(R.string.notes_title_hint),
                        style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    inner()
                },
            )

            // Organisation chips
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                AssistChip(onClick = { dialog = "folder" }, label = { Text(folders.firstOrNull { it.id == note?.folderId }?.name ?: stringResource(R.string.notes_no_folder)) })
                AssistChip(onClick = { dialog = "category" }, label = { Text(note?.category ?: stringResource(R.string.notes_category)) })
                tags.forEach { t -> InputChip(selected = false, onClick = { vm.removeTag(t.id) }, label = { Text("#" + t.name) }) }
                AssistChip(onClick = { dialog = "tag" }, label = { Text("+ " + stringResource(R.string.notes_add_tag)) }, modifier = Modifier.testTag("add_tag"))
            }

            if (!vm.preview) {
                Row(Modifier.horizontalScroll(rememberScrollState())) {
                    FormatButton(Icons.Filled.Title, R.string.notes_format_heading) { vm.format(FormatAction.HEADING) }
                    FormatButton(Icons.Filled.FormatBold, R.string.notes_format_bold) { vm.format(FormatAction.BOLD) }
                    FormatButton(Icons.Filled.FormatItalic, R.string.notes_format_italic) { vm.format(FormatAction.ITALIC) }
                    FormatButton(Icons.AutoMirrored.Filled.FormatListBulleted, R.string.notes_format_bullet) { vm.format(FormatAction.BULLET) }
                    FormatButton(Icons.Filled.CheckBox, R.string.notes_format_check) { vm.format(FormatAction.CHECK) }
                    FormatButton(Icons.Filled.FormatQuote, R.string.notes_format_quote) { vm.format(FormatAction.QUOTE) }
                }
                BasicTextField(
                    state = vm.bodyState,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 240.dp).padding(vertical = Spacing.sm).testTag("note_body"),
                    decorator = { inner ->
                        if (vm.bodyState.text.isEmpty()) Text(stringResource(R.string.notes_body_hint), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        inner()
                    },
                )
            } else {
                MarkdownText(vm.bodyText, Modifier.fillMaxWidth().heightIn(min = 240.dp).padding(vertical = Spacing.md), onToggleCheck = vm::toggleCheck)
            }

            AttachmentsSection(OwnerType.NOTE, note?.id ?: 0L, ensureOwner = { vm.ensureCreated() }, modifier = Modifier.padding(top = Spacing.md))
            LinksSection(
                OwnerType.NOTE, note?.id ?: 0L, onOpen = { nav.navigate(Routes.open(it.type, it.id)) },
                ensureOwner = { vm.ensureCreated() }, modifier = Modifier.padding(top = Spacing.md),
            )

            val n = note
            Column(Modifier.padding(vertical = Spacing.lg)) {
                if (n != null) {
                    val zone = ZoneId.systemDefault()
                    val created = Instant.ofEpochMilli(n.createdAt).atZone(zone).toLocalDateTime()
                    val edited = Instant.ofEpochMilli(n.updatedAt).atZone(zone).toLocalDateTime()
                    Text(stringResource(R.string.notes_created, f.dateTime(created)), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(stringResource(R.string.notes_edited, f.dateTime(edited)), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(
                    stringResource(if (vm.saving) R.string.notes_saving else R.string.notes_saved),
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.testTag("save_state"),
                )
            }
        }
    }

    when (dialog) {
        "folder" -> SelectionDialog(
            stringResource(R.string.notes_folder),
            listOf<Pair<Long?, String>>(null to stringResource(R.string.notes_no_folder)) + folders.map { it.id to it.name },
            selected = null, label = { it.second }, onSelect = { vm.setFolder(it.first) }, onDismiss = { dialog = null },
        )
        "category" -> TextInputDialog(
            stringResource(R.string.notes_category), note?.category.orEmpty(), suggestions = categories,
            onDone = { vm.setCategory(it) }, onDismiss = { dialog = null },
        )
        "tag" -> TextInputDialog(stringResource(R.string.notes_add_tag), "", suggestions = emptyList(), onDone = { vm.addTag(it) }, onDismiss = { dialog = null })
        "delete" -> ConfirmDialog(
            stringResource(R.string.notes_delete_forever), stringResource(R.string.notes_delete_forever_confirm), stringResource(R.string.action_delete),
            destructive = true, onConfirm = { vm.deleteForever { nav.popBackStack() } }, onDismiss = { dialog = null },
        )
    }
}

@Composable
private fun FormatButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: Int, onClick: () -> Unit) {
    IconButton(onClick = onClick) { Icon(icon, stringResource(label)) }
}

@Composable
fun TextInputDialog(title: String, initial: String, suggestions: List<String>, onDone: (String) -> Unit, onDismiss: () -> Unit) {
    var text by rememberSaveable { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                OutlinedTextField(text, { text = it }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("text_input"))
                if (suggestions.isNotEmpty()) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    suggestions.forEach { s -> AssistChip(onClick = { text = s }, label = { Text(s) }) }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onDone(text); onDismiss() }, modifier = Modifier.testTag("text_input_ok")) { Text(stringResource(R.string.action_ok)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}
