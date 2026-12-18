package com.sfary.namaa.ui.security

import android.content.Intent
import android.net.Uri
import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.sfary.namaa.ui.components.PasswordField
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.sfary.namaa.R
import com.sfary.namaa.backup.BackupManager
import com.sfary.namaa.backup.BackupResult
import com.sfary.namaa.backup.ExportKind
import com.sfary.namaa.backup.RestorePreview
import com.sfary.namaa.domain.backup.BackupContainer
import com.sfary.namaa.domain.backup.BackupException
import com.sfary.namaa.domain.backup.PasswordStrength
import com.sfary.namaa.ui.LocalFormatters
import com.sfary.namaa.ui.appContainer
import com.sfary.namaa.ui.components.ConfirmDialog
import com.sfary.namaa.ui.components.LabeledValue
import com.sfary.namaa.ui.components.NamaaTopBar
import com.sfary.namaa.ui.components.SectionCard
import com.sfary.namaa.ui.components.negativeColor
import com.sfary.namaa.ui.components.positiveColor
import com.sfary.namaa.ui.finance.categoryName
import com.sfary.namaa.ui.theme.Spacing
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId

@Composable
private fun formatInstant(ms: Long): String {
    val f = LocalFormatters.current
    return f.dateTime(Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalDateTime())
}

@Composable
fun BackupScreen(nav: NavController) {
    val c = appContainer()
    val context = LocalContext.current
    val settings by c.settingsRepository.settings.collectAsStateWithLifecycle(null)
    val scope = rememberCoroutineScope()
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var working by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var result by remember { mutableStateOf<BackupResult?>(null) }
    var failed by remember { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(BackupManager.MIME)) { uri ->
        if (uri != null) scope.launch {
            working = true; failed = false; result = null
            result = runCatching { c.backupManager.createBackup(password.toCharArray(), uri) { progress = it } }
                .onFailure { runCatching { android.provider.DocumentsContract.deleteDocument(context.contentResolver, uri) }; failed = true }.getOrNull()
            working = false
            if (result != null) { password = ""; confirm = "" }
        }
    }
    Scaffold(topBar = { NamaaTopBar(stringResource(R.string.bk_title), onBack = { nav.popBackStack() }) }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            Text(stringResource(R.string.bk_intro))
            Text(settings?.lastBackupAt?.let { stringResource(R.string.bk_last, formatInstant(it)) } ?: stringResource(R.string.bk_never),
                color = if (settings?.lastBackupAt == null) negativeColor() else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.testTag("last_backup"))
            PasswordField(password, { password = it }, stringResource(R.string.bk_password), Modifier.testTag("backup_password"))
            val score = PasswordStrength.score(password)
            Text(stringResource(R.string.bk_strength, stringResource(listOf(R.string.bk_strength_0, R.string.bk_strength_1, R.string.bk_strength_2, R.string.bk_strength_3, R.string.bk_strength_4)[score])),
                style = MaterialTheme.typography.bodySmall)
            PasswordField(confirm, { confirm = it }, stringResource(R.string.bk_password_confirm), Modifier.testTag("backup_confirm"),
                error = if (confirm.isNotEmpty() && confirm != password) stringResource(R.string.bk_mismatch) else null)
            Text(stringResource(R.string.bk_password_warning), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            Button(onClick = { launcher.launch(BackupManager.suggestedName(c.time.now())) }, enabled = !working && password.length >= BackupContainer.MIN_PASSWORD && password == confirm,
                modifier = Modifier.fillMaxWidth().testTag("create_backup")) { Text(stringResource(R.string.bk_create)) }
            if (working) { Text(stringResource(R.string.bk_working)); LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth()) }
            result?.let { r ->
                SectionCard {
                    Text(stringResource(R.string.bk_done), color = positiveColor(), style = MaterialTheme.typography.titleMedium, modifier = Modifier.testTag("backup_done"))
                    Text(stringResource(R.string.bk_done_detail, Formatter.formatShortFileSize(context, r.sizeBytes), r.counts.values.sum().toInt(), r.attachments))
                }
            }
            if (failed) Text(stringResource(R.string.bk_failed), color = negativeColor())
        }
    }
}

@Composable
fun RestoreScreen(nav: NavController) {
    val c = appContainer()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var uri by remember { mutableStateOf<Uri?>(null) }
    var password by remember { mutableStateOf("") }
    var working by remember { mutableStateOf(false) }
    var preview by remember { mutableStateOf<RestorePreview?>(null) }
    var error by remember { mutableStateOf<Int?>(null) }
    var confirm by remember { mutableStateOf(false) }
    var done by remember { mutableStateOf(false) }
    val activity = androidx.activity.compose.LocalActivity.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri = it; preview = null; error = null }
    Scaffold(topBar = { NamaaTopBar(stringResource(R.string.rs_title), onBack = { preview?.let { c.backupManager.discard(it) }; nav.popBackStack() }) }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            Text(stringResource(R.string.rs_intro))
            OutlinedButton(onClick = { picker.launch(arrayOf("*/*")) }, modifier = Modifier.fillMaxWidth()) { Text(uri?.lastPathSegment ?: stringResource(R.string.rs_pick)) }
            PasswordField(password, { password = it }, stringResource(R.string.rs_password), Modifier.testTag("restore_password"))
            Button(onClick = {
                val u = uri ?: return@Button
                scope.launch {
                    working = true; error = null
                    preview = try { c.backupManager.prepareRestore(u, password.toCharArray()) } catch (e: Exception) {
                        error = when (e) {
                            is BackupException.WrongPassword -> R.string.rs_wrong_password
                            is BackupException.NotABackup -> R.string.rs_not_backup
                            is BackupException.UnsupportedVersion -> R.string.rs_newer
                            else -> R.string.rs_corrupt
                        }; null
                    }
                    working = false
                }
            }, enabled = uri != null && password.isNotEmpty() && !working, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.rs_check)) }
            if (working) { Text(stringResource(R.string.rs_checking)); LinearProgressIndicator(Modifier.fillMaxWidth()) }
            error?.let { Text(stringResource(it), color = negativeColor(), modifier = Modifier.testTag("restore_error")) }
            preview?.let { p ->
                SectionCard {
                    Text(stringResource(R.string.rs_summary, formatInstant(p.createdAt), p.appVersion), style = MaterialTheme.typography.titleSmall)
                    Text(stringResource(R.string.rs_counts, (p.counts["notes"] ?: 0).toInt(), (p.counts["transactions"] ?: 0).toInt(), (p.counts["tasks"] ?: 0).toInt(),
                        (p.counts["documents"] ?: 0).toInt(), p.attachments))
                    Text(stringResource(R.string.rs_warning), color = MaterialTheme.colorScheme.error)
                    Button(onClick = { confirm = true }, enabled = !working && !done) { Text(stringResource(R.string.rs_confirm)) }
                }
            }
            if (done) Text(stringResource(R.string.rs_done), color = positiveColor())
        }
    }
    if (confirm) ConfirmDialog(stringResource(R.string.rs_confirm), stringResource(R.string.rs_warning), stringResource(R.string.rs_confirm), true, onConfirm = {
        val p = preview ?: return@ConfirmDialog
        scope.launch {
            working = true
            try {
                c.backupManager.applyRestore(p)
                done = true
                // Restart the UI so every screen reads the restored database.
                context.packageManager.getLaunchIntentForPackage(context.packageName)?.let { context.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)) }
                activity?.finish()
            } catch (e: Exception) { error = R.string.rs_failed; preview = null }
            working = false
        }
    }, onDismiss = { confirm = false })
}

@Composable
fun ExportScreen(nav: NavController) {
    val c = appContainer()
    val scope = rememberCoroutineScope()
    var kind by remember { mutableStateOf<ExportKind?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    val resources = androidx.compose.ui.platform.LocalResources.current
    val resolver = CategoryNames.resolver()
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("*/*")) { uri ->
        val k = kind
        if (uri != null && k != null) scope.launch {
            message = runCatching { c.exporter.export(k, uri, resolver) }.fold({ resources.getString(R.string.ex_done, it) }, { resources.getString(R.string.ex_failed) })
        }
    }
    Scaffold(topBar = { NamaaTopBar(stringResource(R.string.ex_title), onBack = { nav.popBackStack() }) }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            Text(stringResource(R.string.ex_intro), color = MaterialTheme.colorScheme.error)
            ExportKind.entries.forEach { k ->
                OutlinedButton(onClick = { kind = k; launcher.launch(k.fileName) }, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(when (k) { ExportKind.TRANSACTIONS -> R.string.ex_transactions; ExportKind.TASKS -> R.string.ex_tasks; ExportKind.NOTES -> R.string.ex_notes }))
                }
            }
            message?.let { Text(it) }
        }
    }
}

/** Resolves category display names outside composition (for exports). */
object CategoryNames {
    @Composable
    fun resolver(): (String?, String?) -> String {
        val resources = androidx.compose.ui.platform.LocalResources.current
        return { key, name -> name?.takeIf { it.isNotBlank() } ?: key?.let { com.sfary.namaa.ui.finance.CATEGORY_NAMES[it] }?.let { resources.getString(it) } ?: "" }
    }
}

@Composable
fun StorageScreen(nav: NavController) {
    val c = appContainer()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var refresh by remember { mutableStateOf(0) }
    var erase by remember { mutableStateOf(false) }
    val info by produceState<Triple<Long, Long, Long>?>(null, refresh) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            val db = c.databaseFile().let { it.length() + java.io.File(it.path + "-wal").length() }
            Triple(db, c.attachmentRepository.bytesOnDisk(), context.cacheDir.walkTopDown().filter { it.isFile }.sumOf { it.length() })
        }
    }
    val counts by produceState<Map<String, Long>>(emptyMap(), refresh) { value = c.database.metaDao().counts() }
    val f = LocalFormatters.current
    Scaffold(topBar = { NamaaTopBar(stringResource(R.string.st_title), onBack = { nav.popBackStack() }) }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            info?.let { (db, att, cache) ->
                SectionCard {
                    LabeledValue(stringResource(R.string.st_database), Formatter.formatShortFileSize(context, db))
                    LabeledValue(stringResource(R.string.st_attachments), Formatter.formatShortFileSize(context, att))
                    LabeledValue(stringResource(R.string.st_cache), Formatter.formatShortFileSize(context, cache))
                    OutlinedButton(onClick = { c.attachmentRepository.clearOpenCache(); java.io.File(context.cacheDir, "backup-work").deleteRecursively(); refresh++ }) { Text(stringResource(R.string.st_clear_cache)) }
                }
            }
            SectionCard(title = stringResource(R.string.st_records)) {
                counts.filterValues { it > 0 }.forEach { (t, n) -> LabeledValue(t, f.number(n)) }
            }
            SectionCard(title = stringResource(R.string.data_statement_title)) { Text(stringResource(R.string.data_statement_body), style = MaterialTheme.typography.bodySmall) }
            OutlinedButton(onClick = { erase = true }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.st_erase), color = MaterialTheme.colorScheme.error) }
        }
    }
    if (erase) ConfirmDialog(stringResource(R.string.st_erase), stringResource(R.string.st_erase_confirm), stringResource(R.string.st_erase), true,
        onConfirm = { scope.launch { DataEraser.eraseAll(context, c) } }, onDismiss = { erase = false })
}

/** Deletes every piece of Namaa data on the device and restarts the app empty. */
object DataEraser {
    suspend fun eraseAll(context: android.content.Context, c: com.sfary.namaa.AppContainer) {
        runCatching { c.alarmScheduler.cancelAll() }
        c.closeDatabase()
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            val db = c.databaseFile()
            listOf("", "-wal", "-shm", "-journal").forEach { java.io.File(db.path + it).delete() }
            java.io.File(context.filesDir, "attachments").deleteRecursively()
            c.databaseKeyProvider.destroy()
            context.cacheDir.deleteRecursively()
        }
        c.settingsRepository.update { com.sfary.namaa.data.settings.AppSettings() }
        (context.getSystemService(android.app.ActivityManager::class.java)).clearApplicationUserData()
    }
}
