package com.sfary.namaa.ui.security

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.sfary.namaa.R
import com.sfary.namaa.domain.security.PinHasher
import com.sfary.namaa.ui.appContainer
import com.sfary.namaa.ui.components.DropdownField
import com.sfary.namaa.ui.components.NamaaTopBar
import com.sfary.namaa.ui.components.SectionCard
import com.sfary.namaa.ui.components.SettingsRow
import com.sfary.namaa.ui.components.SwitchRow
import com.sfary.namaa.ui.theme.Spacing
import kotlinx.coroutines.launch

private val AUTO_LOCK_OPTIONS = listOf(0, 30, 60, 300, 900)

@Composable
fun autoLockLabel(seconds: Int) = when {
    seconds == 0 -> stringResource(R.string.sec_immediately)
    seconds < 60 -> stringResource(R.string.sec_after_seconds, seconds)
    else -> stringResource(R.string.sec_after_minutes, seconds / 60)
}

@Composable
fun SecuritySettingsScreen(nav: NavController) {
    val c = appContainer()
    val context = LocalContext.current
    val settings by c.settingsRepository.settings.collectAsStateWithLifecycle(null)
    val scope = rememberCoroutineScope()
    var dialog by remember { mutableStateOf<String?>(null) }
    val s = settings ?: return
    Scaffold(topBar = { NamaaTopBar(stringResource(R.string.settings_security), onBack = { nav.popBackStack() }) }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            SectionCard {
                SettingsRow(stringResource(R.string.sec_pin), stringResource(if (s.pinEnabled) R.string.sec_pin_on else R.string.sec_pin_off))
                if (!s.pinEnabled) TextButton(onClick = { dialog = "set" }, modifier = Modifier.testTag("set_pin")) { Text(stringResource(R.string.sec_set_pin)) }
                else {
                    TextButton(onClick = { dialog = "change" }) { Text(stringResource(R.string.sec_change_pin)) }
                    TextButton(onClick = { dialog = "remove" }, modifier = Modifier.testTag("remove_pin")) { Text(stringResource(R.string.sec_remove_pin)) }
                }
            }
            if (s.pinEnabled) SectionCard {
                val available = biometricAvailable(context)
                SwitchRow(stringResource(R.string.sec_biometric), s.biometricEnabled && available, { v -> scope.launch { c.settingsRepository.update { it.copy(biometricEnabled = v) } } },
                    description = if (!available) stringResource(R.string.sec_biometric_unavailable) else null)
                DropdownField(stringResource(R.string.sec_auto_lock), AUTO_LOCK_OPTIONS, s.autoLockSeconds, { autoLockLabel(it) }, { v -> scope.launch { c.settingsRepository.update { it.copy(autoLockSeconds = v) } } })
            }
            SectionCard {
                SwitchRow(stringResource(R.string.sec_secure_screen), s.secureScreen, { v -> scope.launch { c.settingsRepository.update { it.copy(secureScreen = v) } } },
                    Modifier.testTag("secure_screen"), description = stringResource(R.string.sec_secure_screen_hint))
            }
            Text(stringResource(R.string.sec_storage_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    when (dialog) {
        "set", "change" -> PinDialog(requireCurrent = dialog == "change", onDone = { dialog = null })
        "remove" -> PinDialog(requireCurrent = true, removing = true, onDone = { dialog = null })
    }
}

@Composable
private fun PinDialog(requireCurrent: Boolean, removing: Boolean = false, onDone: () -> Unit) {
    val c = appContainer()
    val scope = rememberCoroutineScope()
    var current by remember { mutableStateOf("") }
    var first by remember { mutableStateOf("") }
    var second by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<Int?>(null) }
    @Composable fun field(v: String, set: (String) -> Unit, label: Int, tag: String) =
        com.sfary.namaa.ui.components.PasswordField(v, set, stringResource(label), Modifier.testTag(tag), numeric = true)
    AlertDialog(
        onDismissRequest = onDone,
        title = { Text(stringResource(if (removing) R.string.sec_remove_pin else if (requireCurrent) R.string.sec_change_pin else R.string.sec_set_pin)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                if (requireCurrent) field(current, { current = it }, R.string.sec_current_pin, "pin_current")
                if (!removing) { field(first, { first = it }, R.string.sec_new_pin, "pin_new"); field(second, { second = it }, R.string.sec_confirm_pin, "pin_confirm") }
                error?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                scope.launch {
                    val hash = c.settingsRepository.current().pinHash
                    if (requireCurrent && (hash == null || !PinHasher.verify(current, hash))) { error = R.string.lock_wrong; return@launch }
                    if (removing) { c.appLock.removePin(); onDone(); return@launch }
                    if (!PinHasher.isValidPin(first)) { error = R.string.sec_pin_invalid; return@launch }
                    if (first != second) { error = R.string.sec_pin_mismatch; return@launch }
                    c.appLock.setPin(first); onDone()
                }
            }, modifier = Modifier.testTag("pin_save")) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = { TextButton(onClick = onDone) { Text(stringResource(R.string.action_cancel)) } },
    )
}
