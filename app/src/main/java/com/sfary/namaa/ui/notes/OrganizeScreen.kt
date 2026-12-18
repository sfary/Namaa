package com.sfary.namaa.ui.notes

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme

import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavController
import com.sfary.namaa.R
import com.sfary.namaa.ui.LocalFormatters
import com.sfary.namaa.ui.components.ConfirmDialog
import com.sfary.namaa.ui.components.NamaaTopBar
import com.sfary.namaa.ui.components.SectionCard
import com.sfary.namaa.ui.components.SettingsRow
import com.sfary.namaa.ui.components.ThinDivider
import com.sfary.namaa.ui.containerViewModel
import com.sfary.namaa.ui.theme.Spacing
import kotlinx.coroutines.launch

private sealed interface OrgDialog {
    data object NewFolder : OrgDialog
    data class RenameFolder(val id: Long, val name: String) : OrgDialog
    data class DeleteFolder(val id: Long) : OrgDialog
    data class RenameTag(val id: Long, val name: String) : OrgDialog
    data class DeleteTag(val id: Long) : OrgDialog
}

@Composable
fun OrganizeScreen(nav: NavController) {
    val vm = containerViewModel { NotesViewModel(it.notesRepository, it.time) }
    val repo = com.sfary.namaa.ui.appContainer().notesRepository
    val folders by vm.folders.collectAsStateWithLifecycle()
    val tags by vm.tags.collectAsStateWithLifecycle()
    val f = LocalFormatters.current
    var dialog by remember { mutableStateOf<OrgDialog?>(null) }
    fun run(block: suspend () -> Unit) = vm.viewModelScope.launch { runCatching { block() } }

    Scaffold(topBar = {
        NamaaTopBar(stringResource(R.string.notes_organize), onBack = { nav.popBackStack() }) {
            IconButton(onClick = { dialog = OrgDialog.NewFolder }) { Icon(Icons.Filled.CreateNewFolder, stringResource(R.string.notes_new_folder)) }
        }
    }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(Spacing.lg)) {
            SectionCard(title = stringResource(R.string.notes_folders)) {
                if (folders.isEmpty()) Text(stringResource(R.string.none), color = MaterialTheme.colorScheme.onSurfaceVariant)
                folders.forEachIndexed { i, folder ->
                    if (i > 0) ThinDivider()
                    SettingsRow(folder.name, stringResource(R.string.notes_count, folder.noteCount), Icons.Filled.Folder,
                        onClick = { dialog = OrgDialog.RenameFolder(folder.id, folder.name) },
                        trailing = { IconButton(onClick = { dialog = OrgDialog.DeleteFolder(folder.id) }) { Icon(Icons.Filled.Delete, stringResource(R.string.action_delete)) } })
                }
            }
            SectionCard(Modifier.padding(top = Spacing.lg), title = stringResource(R.string.notes_tags)) {
                if (tags.isEmpty()) Text(stringResource(R.string.none), color = MaterialTheme.colorScheme.onSurfaceVariant)
                tags.forEachIndexed { i, tag ->
                    if (i > 0) ThinDivider()
                    SettingsRow("#" + tag.name, stringResource(R.string.notes_count, tag.noteCount), Icons.Filled.Tag,
                        onClick = { dialog = OrgDialog.RenameTag(tag.id, tag.name) },
                        trailing = { IconButton(onClick = { dialog = OrgDialog.DeleteTag(tag.id) }) { Icon(Icons.Filled.Delete, stringResource(R.string.action_delete)) } })
                }
            }
        }
    }

    when (val d = dialog) {
        OrgDialog.NewFolder -> TextInputDialog(stringResource(R.string.notes_new_folder), "", emptyList(), onDone = { run { repo.createFolder(it) } }, onDismiss = { dialog = null })
        is OrgDialog.RenameFolder -> TextInputDialog(stringResource(R.string.notes_rename), d.name, emptyList(), onDone = { run { repo.renameFolder(d.id, it) } }, onDismiss = { dialog = null })
        is OrgDialog.DeleteFolder -> ConfirmDialog(stringResource(R.string.confirm_delete_title), stringResource(R.string.notes_delete_folder_confirm), stringResource(R.string.action_delete), true, { run { repo.deleteFolder(d.id) } }, { dialog = null })
        is OrgDialog.RenameTag -> TextInputDialog(stringResource(R.string.notes_rename), d.name, emptyList(), onDone = { run { repo.renameTag(d.id, it) } }, onDismiss = { dialog = null })
        is OrgDialog.DeleteTag -> ConfirmDialog(stringResource(R.string.confirm_delete_title), stringResource(R.string.notes_delete_tag_confirm), stringResource(R.string.action_delete), true, { run { repo.deleteTag(d.id) } }, { dialog = null })
        null -> Unit
    }
}
