package com.sfary.namaa.ui.vault

import android.app.Activity
import android.view.WindowManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavController
import com.sfary.namaa.R
import com.sfary.namaa.data.db.entity.DocumentCategory
import com.sfary.namaa.data.db.entity.DocumentEntity
import com.sfary.namaa.data.db.entity.OwnerType
import com.sfary.namaa.data.repo.ValidationException
import com.sfary.namaa.data.repo.VaultRepository
import com.sfary.namaa.ui.LocalFormatters
import com.sfary.namaa.ui.appContainer
import com.sfary.namaa.ui.components.AttachmentsSection
import com.sfary.namaa.ui.components.ChipRow
import com.sfary.namaa.ui.components.ConfirmDialog
import com.sfary.namaa.ui.components.DateField
import com.sfary.namaa.ui.components.DropdownField
import com.sfary.namaa.ui.components.EmptyState
import com.sfary.namaa.ui.components.FormTextField
import com.sfary.namaa.ui.components.LabeledValue
import com.sfary.namaa.ui.components.LinksSection
import com.sfary.namaa.ui.components.NamaaTopBar
import com.sfary.namaa.ui.components.SearchField
import com.sfary.namaa.ui.components.SectionCard
import com.sfary.namaa.ui.components.SwitchRow
import com.sfary.namaa.ui.components.negativeColor
import com.sfary.namaa.ui.containerViewModel
import com.sfary.namaa.ui.finance.RelationField
import com.sfary.namaa.ui.navigation.Routes
import com.sfary.namaa.ui.theme.LocalExtendedColors
import com.sfary.namaa.ui.theme.Spacing
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.temporal.ChronoUnit

@Composable
fun expiryLabel(expiry: LocalDate?, today: LocalDate): String? {
    expiry ?: return null
    val days = ChronoUnit.DAYS.between(today, expiry).toInt()
    return when {
        days < 0 -> stringResource(R.string.doc_expired)
        days == 0 -> stringResource(R.string.doc_expires_today)
        else -> stringResource(R.string.doc_expires_in, days)
    }
}

/** Blocks screenshots and recent-apps previews while a sensitive record is on screen. */
@Composable
fun SecureWhile(active: Boolean) {
    val activity = androidx.activity.compose.LocalActivity.current ?: return
    val alreadySecure = remember { activity.window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE != 0 }
    DisposableEffect(active) {
        if (active) activity.window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose { if (active && !alreadySecure) activity.window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE) }
    }
}

@Composable
fun DocumentsScreen(nav: NavController) {
    val c = appContainer()
    var category by rememberSaveable { mutableStateOf<DocumentCategory?>(null) }
    var expiring by rememberSaveable { mutableStateOf(false) }
    var search by rememberSaveable { mutableStateOf("") }
    val today = c.time.today()
    val docs by remember(category, expiring, search) { c.vaultRepository.observeDocuments(category, expiringBefore = if (expiring) today.plusDays(60) else null, search = search) }
        .collectAsStateWithLifecycle(null)
    Scaffold(
        topBar = { NamaaTopBar(stringResource(R.string.module_documents), onBack = { nav.popBackStack() }) },
        floatingActionButton = { FloatingActionButton(onClick = { nav.navigate(Routes.documentEditor(0)) }, modifier = Modifier.testTag("new_document")) { Icon(Icons.Filled.Add, stringResource(R.string.doc_new)) } },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            SearchField(search, { search = it }, stringResource(R.string.action_search))
            ChipRow(listOf(false, true), expiring, { stringResource(if (it) R.string.doc_filter_expiring else R.string.notes_filter_all) }) { expiring = it }
            ChipRow(listOf<DocumentCategory?>(null) + DocumentCategory.entries, category, { it?.let { cat -> documentCategoryLabel(cat) } ?: stringResource(R.string.notes_filter_all) }) { category = it }
            val list = docs ?: return@Column
            if (list.isEmpty()) EmptyState(Icons.Filled.Folder, stringResource(R.string.doc_empty), stringResource(R.string.doc_empty_body))
            list.forEach { d ->
                SectionCard(onClick = { nav.navigate(Routes.documentDetail(d.document.id)) }, modifier = Modifier.testTag("doc_${d.document.id}")) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (d.document.isSensitive) { Icon(Icons.Filled.Lock, stringResource(R.string.doc_sensitive), Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary); Spacer(Modifier.width(Spacing.xs)) }
                        Text(d.document.title, Modifier.weight(1f), fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (d.attachmentCount > 0) { Icon(Icons.Filled.AttachFile, null, Modifier.size(14.dp)); Text(LocalFormatters.current.number(d.attachmentCount.toLong()), style = MaterialTheme.typography.labelSmall) }
                    }
                    val exp = expiryLabel(d.document.expiryDate, today)
                    Text(listOfNotNull(documentCategoryLabel(d.document.category, d.document.customCategory), d.document.expiryDate?.let { LocalFormatters.current.date(it) }, exp).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = when {
                            d.document.expiryDate == null -> MaterialTheme.colorScheme.onSurfaceVariant
                            d.document.expiryDate.isBefore(today) -> negativeColor()
                            d.document.expiryDate.isBefore(today.plusDays(31)) -> LocalExtendedColors.current.warning
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        })
                }
            }
        }
    }
}

@Composable
fun DocumentDetailScreen(nav: NavController, id: Long) {
    val c = appContainer()
    val doc by c.vaultRepository.observeDocument(id).collectAsStateWithLifecycle(null)
    val options = c.relationOptions()
    val projects by options.projects.collectAsStateWithLifecycle(emptyList())
    val assets by options.assets.collectAsStateWithLifecycle(emptyList())
    val f = LocalFormatters.current
    val d = doc
    SecureWhile(d?.isSensitive == true)
    Scaffold(topBar = {
        NamaaTopBar(d?.title ?: "", onBack = { nav.popBackStack() }) {
            IconButton(onClick = { nav.navigate(Routes.documentEditor(id)) }) { Icon(Icons.Filled.Edit, stringResource(R.string.action_edit)) }
        }
    }) { padding ->
        if (d == null) return@Scaffold
        com.sfary.namaa.ui.security.SensitiveGate(d.isSensitive) {
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            SectionCard {
                LabeledValue(stringResource(R.string.doc_category), documentCategoryLabel(d.category, d.customCategory))
                d.issueDate?.let { LabeledValue(stringResource(R.string.doc_issue), f.date(it)) }
                d.expiryDate?.let { LabeledValue(stringResource(R.string.doc_expiry), f.date(it) + " · " + expiryLabel(it, c.time.today()), Modifier.testTag("doc_expiry")) }
                d.projectId?.let { pid -> projects.firstOrNull { it.id == pid }?.let { LabeledValue(stringResource(R.string.doc_project), it.title) } }
                d.assetId?.let { aid -> assets.firstOrNull { it.id == aid }?.let { LabeledValue(stringResource(R.string.doc_asset), it.title) } }
                if (d.isSensitive) Text(stringResource(R.string.doc_sensitive), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
                if (d.description.isNotBlank()) Text(d.description, Modifier.padding(top = Spacing.sm))
            }
            AttachmentsSection(OwnerType.DOCUMENT, id)
            LinksSection(OwnerType.DOCUMENT, id, onOpen = { nav.navigate(Routes.open(it.type, it.id)) })
        }
        }
    }
}

class DocumentEditorViewModel(private val repo: VaultRepository, val id: Long, presetProject: Long?, presetAsset: Long?) : ViewModel() {
    var title by mutableStateOf("")
    var category by mutableStateOf(DocumentCategory.PERSONAL_ID)
    var custom by mutableStateOf("")
    var issue by mutableStateOf<LocalDate?>(null)
    var expiry by mutableStateOf<LocalDate?>(null)
    var description by mutableStateOf("")
    var projectId by mutableStateOf(presetProject)
    var assetId by mutableStateOf(presetAsset)
    var remindDays by mutableStateOf("")
    var sensitive by mutableStateOf(false)
    var savedId by mutableStateOf(id); private set
    var error by mutableStateOf<Int?>(null); private set
    private var original: DocumentEntity? = null

    init {
        if (id != 0L) viewModelScope.launch {
            repo.document(id)?.let { d ->
                original = d; title = d.title; category = d.category; custom = d.customCategory ?: ""; issue = d.issueDate; expiry = d.expiryDate
                description = d.description; projectId = d.projectId; assetId = d.assetId; remindDays = d.remindDaysBefore?.toString() ?: ""; sensitive = d.isSensitive
            }
        }
    }

    suspend fun save(): Long? {
        error = null
        val base = original ?: DocumentEntity(title = "", category = category, createdAt = 0, updatedAt = 0)
        return try {
            repo.saveDocument(base.copy(title = title, category = category, customCategory = custom, issueDate = issue, expiryDate = expiry, description = description,
                projectId = projectId, assetId = assetId, remindDaysBefore = remindDays.trim().toIntOrNull(), isSensitive = sensitive)).also { savedId = it; original = repo.document(it) }
        } catch (e: ValidationException) { error = e.messageRes; null }
    }

    fun delete(done: () -> Unit) = viewModelScope.launch { repo.deleteDocument(savedId); done() }
}

@Composable
fun DocumentEditorScreen(nav: NavController, id: Long, presetProject: Long?, presetAsset: Long?) {
    val vm = containerViewModel(key = "doc-$id-$presetProject-$presetAsset") { DocumentEditorViewModel(it.vaultRepository, id, presetProject, presetAsset) }
    val options = appContainer().relationOptions()
    val projects by options.projects.collectAsStateWithLifecycle(emptyList())
    val assets by options.assets.collectAsStateWithLifecycle(emptyList())
    val scope = rememberCoroutineScope()
    var confirm by rememberSaveable { mutableStateOf(false) }
    SecureWhile(vm.sensitive)
    Scaffold(topBar = {
        NamaaTopBar(stringResource(if (id == 0L) R.string.doc_new else R.string.doc_edit), onBack = { nav.popBackStack() }) {
            if (vm.savedId != 0L) IconButton(onClick = { confirm = true }) { Icon(Icons.Filled.Delete, stringResource(R.string.action_delete)) }
            TextButton(onClick = { scope.launch { vm.save()?.let { newId -> nav.popBackStack(); if (id == 0L) nav.navigate(Routes.documentDetail(newId)) } } }, modifier = Modifier.testTag("save_document")) { Text(stringResource(R.string.action_save)) }
        }
    }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).imePadding().verticalScroll(rememberScrollState()).padding(Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            FormTextField(vm.title, { vm.title = it }, stringResource(R.string.doc_title), Modifier.testTag("document_title"))
            DropdownField(stringResource(R.string.doc_category), DocumentCategory.entries, vm.category, { documentCategoryLabel(it) }, { vm.category = it })
            if (vm.category == DocumentCategory.OTHER) FormTextField(vm.custom, { vm.custom = it }, stringResource(R.string.doc_custom_category))
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                DateField(stringResource(R.string.doc_issue), vm.issue, { vm.issue = it }, Modifier.weight(1f), clearable = true)
                DateField(stringResource(R.string.doc_expiry), vm.expiry, { vm.expiry = it }, Modifier.weight(1f), clearable = true)
            }
            FormTextField(vm.remindDays, { vm.remindDays = it }, stringResource(R.string.doc_remind_days), keyboardType = KeyboardType.Number)
            FormTextField(vm.description, { vm.description = it }, stringResource(R.string.doc_description), singleLine = false, minLines = 2)
            if (projects.isNotEmpty() || vm.projectId != null) RelationField(stringResource(R.string.doc_project), projects, vm.projectId) { vm.projectId = it }
            if (assets.isNotEmpty() || vm.assetId != null) RelationField(stringResource(R.string.doc_asset), assets, vm.assetId) { vm.assetId = it }
            SwitchRow(stringResource(R.string.doc_sensitive), vm.sensitive, { vm.sensitive = it }, description = stringResource(R.string.doc_sensitive_hint))
            vm.error?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error) }
            AttachmentsSection(OwnerType.DOCUMENT, vm.savedId, ensureOwner = { vm.save() ?: 0L })
        }
    }
    if (confirm) ConfirmDialog(stringResource(R.string.confirm_delete_title), stringResource(R.string.doc_delete_confirm), stringResource(R.string.action_delete), true,
        { vm.delete { nav.popBackStack(Routes.DOCUMENTS, inclusive = false) } }, { confirm = false })
}
