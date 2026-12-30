package com.sfary.namaa.ui.components

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.text.format.Formatter
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.sfary.namaa.R
import com.sfary.namaa.data.db.entity.AttachmentEntity
import com.sfary.namaa.data.db.entity.OwnerType
import com.sfary.namaa.data.repo.AttachmentRepository
import com.sfary.namaa.data.repo.LinkRepository
import com.sfary.namaa.data.repo.LinkTargets
import com.sfary.namaa.data.repo.LinkedItem
import com.sfary.namaa.ui.appContainer
import com.sfary.namaa.ui.containerViewModel
import com.sfary.namaa.ui.theme.Spacing
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AttachmentsViewModel(private val repo: AttachmentRepository, val type: OwnerType, val ownerId: Long) : ViewModel() {
    val items: StateFlow<List<AttachmentEntity>> =
        repo.observe(type, ownerId).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun add(uri: Uri, onError: () -> Unit) = viewModelScope.launch {
        runCatching { repo.addFromUri(type, ownerId, uri) }.onFailure { onError() }
    }

    fun delete(id: Long) = viewModelScope.launch { repo.delete(id) }
}

/** Opens an attachment in another app through a temporary, read-only content URI. */
suspend fun openAttachment(context: Context, repo: AttachmentRepository, id: Long) {
    val result = runCatching { repo.shareableUri(id) }
    val (uri, mime) = result.getOrNull() ?: run {
        Toast.makeText(context, R.string.notes_attachment_error, Toast.LENGTH_LONG).show(); return
    }
    val intent = Intent(Intent.ACTION_VIEW).setDataAndType(uri, mime).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    try {
        context.startActivity(Intent.createChooser(intent, null).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
    } catch (e: ActivityNotFoundException) {
        Toast.makeText(context, R.string.notes_no_viewer, Toast.LENGTH_LONG).show()
    }
}

/**
 * Attachment list with add/open/delete for any record. When [ownerId] is 0 the record does not
 * exist yet; [ensureOwner] is called to create it before the first file is attached.
 */
@Composable
fun AttachmentsSection(type: OwnerType, ownerId: Long, ensureOwner: (suspend () -> Long)? = null, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val repo = appContainer().attachmentRepository
    val scope = rememberCoroutineScope()
    var pendingOwner by remember { mutableStateOf(ownerId) }
    if (ownerId != 0L) pendingOwner = ownerId
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val id = if (pendingOwner == 0L) ensureOwner?.invoke() ?: return@launch else pendingOwner
            pendingOwner = id
            runCatching { repo.addFromUri(type, id, uri) }
                .onFailure { Toast.makeText(context, R.string.notes_attachment_error, Toast.LENGTH_LONG).show() }
        }
    }
    SectionCard(
        modifier = modifier,
        title = stringResource(R.string.notes_attachments),
        action = {
            TextButton(onClick = { launcher.launch(arrayOf("*/*")) }, modifier = Modifier.testTag("add_attachment")) {
                Icon(Icons.Filled.AttachFile, null); Spacer(Modifier.width(Spacing.xs)); Text(stringResource(R.string.notes_add_attachment))
            }
        },
    ) {
        if (pendingOwner == 0L) {
            Text(stringResource(R.string.notes_no_attachments), color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            val vm = containerViewModel(key = "att-$type-$pendingOwner") { AttachmentsViewModel(it.attachmentRepository, type, pendingOwner) }
            val items by vm.items.collectAsStateWithLifecycle()
            if (items.isEmpty()) Text(stringResource(R.string.notes_no_attachments), color = MaterialTheme.colorScheme.onSurfaceVariant)
            items.forEach { a ->
                AttachmentRow(a, repo, onOpen = { scope.launch { openAttachment(context, repo, a.id) } }, onDelete = { vm.delete(a.id) })
            }
        }
    }
}

@Composable
private fun AttachmentRow(a: AttachmentEntity, repo: AttachmentRepository, onOpen: () -> Unit, onDelete: () -> Unit) {
    val context = LocalContext.current
    var confirm by remember { mutableStateOf(false) }
    val thumb by produceState<Bitmap?>(null, a.id) { value = repo.thumbnail(a, 160) }
    Row(Modifier.fillMaxWidth().clickable(onClick = onOpen).padding(vertical = Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        val t = thumb
        if (t != null) {
            Image(t.asImageBitmap(), null, Modifier.size(44.dp).clip(RoundedCornerShape(8.dp)), contentScale = ContentScale.Crop)
        } else {
            Icon(
                when {
                    a.mimeType == "application/pdf" -> Icons.Filled.PictureAsPdf
                    a.mimeType.startsWith("image/") -> Icons.Filled.Image
                    else -> Icons.AutoMirrored.Filled.InsertDriveFile
                },
                null, Modifier.size(44.dp).padding(Spacing.sm), tint = MaterialTheme.colorScheme.primary,
            )
        }
        Spacer(Modifier.width(Spacing.md))
        Column(Modifier.weight(1f)) {
            Text(a.displayName, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(Formatter.formatShortFileSize(context, a.sizeBytes), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        IconButton(onClick = { confirm = true }) { Icon(Icons.Filled.Delete, stringResource(R.string.action_delete)) }
    }
    if (confirm) ConfirmDialog(
        stringResource(R.string.confirm_delete_title), a.displayName, stringResource(R.string.action_delete), destructive = true,
        onConfirm = onDelete, onDismiss = { confirm = false },
    )
}

class LinksViewModel(private val repo: LinkRepository, val type: OwnerType, val ownerId: Long) : ViewModel() {
    val items: StateFlow<List<LinkedItem>> = repo.observeLinked(type, ownerId).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    fun link(item: LinkedItem) = viewModelScope.launch { repo.link(type, ownerId, item.type, item.id) }
    fun unlink(item: LinkedItem) = viewModelScope.launch { repo.unlink(type, ownerId, item.type, item.id) }
}

@Composable
fun linkTypeLabel(t: OwnerType): String = stringResource(
    when (t) {
        OwnerType.NOTE -> R.string.link_type_note
        OwnerType.GOAL -> R.string.link_type_goal
        OwnerType.TASK -> R.string.link_type_task
        OwnerType.PROJECT -> R.string.link_type_project
        OwnerType.DOCUMENT -> R.string.link_type_document
        OwnerType.ASSET -> R.string.link_type_asset
        OwnerType.TRANSACTION -> R.string.link_type_transaction
        OwnerType.EVENT -> R.string.link_type_event
        OwnerType.DEBT -> R.string.link_type_debt
        OwnerType.HABIT -> R.string.link_type_habit
        OwnerType.MAINTENANCE -> R.string.link_type_asset
        OwnerType.ACCOUNT -> R.string.link_type_account
        OwnerType.MEMBER -> R.string.link_type_member
    },
)

/** Links between this record and any other record (both directions). */
@Composable
fun LinksSection(
    type: OwnerType,
    ownerId: Long,
    onOpen: (LinkedItem) -> Unit,
    ensureOwner: (suspend () -> Long)? = null,
    modifier: Modifier = Modifier,
) {
    var picking by remember { mutableStateOf(false) }
    var owner by remember { mutableStateOf(ownerId) }
    if (ownerId != 0L) owner = ownerId
    val scope = rememberCoroutineScope()
    SectionCard(
        modifier = modifier,
        title = stringResource(R.string.notes_links),
        action = {
            TextButton(onClick = {
                scope.launch {
                    if (owner == 0L) owner = ensureOwner?.invoke() ?: return@launch
                    picking = true
                }
            }) { Text(stringResource(R.string.notes_add_link)) }
        },
    ) {
        if (owner == 0L) {
            Text(stringResource(R.string.notes_no_links), color = MaterialTheme.colorScheme.onSurfaceVariant)
            return@SectionCard
        }
        val vm = containerViewModel(key = "links-$type-$owner") { LinksViewModel(it.linkRepository, type, owner) }
        val items by vm.items.collectAsStateWithLifecycle()
        if (items.isEmpty()) Text(stringResource(R.string.notes_no_links), color = MaterialTheme.colorScheme.onSurfaceVariant)
        items.forEach { item ->
            Row(Modifier.fillMaxWidth().clickable { onOpen(item) }.padding(vertical = Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(linkTypeLabel(item.type), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    Text(item.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                IconButton(onClick = { vm.unlink(item) }) { Icon(Icons.Filled.LinkOff, stringResource(R.string.notes_unlink)) }
            }
        }
        if (picking) LinkPickerDialog(exclude = type to owner, onPick = { vm.link(it) }, onDismiss = { picking = false })
    }
}

@Composable
fun LinkPickerDialog(exclude: Pair<OwnerType, Long>, onPick: (LinkedItem) -> Unit, onDismiss: () -> Unit) {
    val repo = appContainer().linkRepository
    var query by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(LinkTargets.supported.first()) }
    val results by produceState(emptyList<LinkedItem>(), query, type) {
        value = repo.search(type, query).filterNot { it.type == exclude.first && it.id == exclude.second }
    }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.notes_add_link)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                if (LinkTargets.supported.size > 1) {
                    ChipRow(LinkTargets.supported, type, { linkTypeLabel(it) }) { type = it }
                }
                SearchField(query, { query = it }, stringResource(R.string.notes_link_search))
                androidx.compose.foundation.lazy.LazyColumn(Modifier.fillMaxWidth().padding(top = Spacing.xs).size(width = 400.dp, height = 300.dp)) {
                    items(results.size) { i ->
                        val r = results[i]
                        Text(r.title, Modifier.fillMaxWidth().clickable { onPick(r); onDismiss() }.padding(vertical = Spacing.md), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) } },
    )
}
