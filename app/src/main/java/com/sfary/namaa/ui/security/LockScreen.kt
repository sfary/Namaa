package com.sfary.namaa.ui.security

import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sfary.namaa.R
import com.sfary.namaa.ui.LocalFormatters
import com.sfary.namaa.ui.appContainer
import com.sfary.namaa.ui.theme.Spacing
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

fun biometricAvailable(context: android.content.Context) =
    BiometricManager.from(context).canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG) == BiometricManager.BIOMETRIC_SUCCESS

/** Shows the system biometric prompt; [onSuccess] runs only after a successful match. */
fun showBiometricPrompt(activity: FragmentActivity, title: String, subtitle: String, cancel: String, onSuccess: () -> Unit) {
    val prompt = BiometricPrompt(activity, ContextCompat.getMainExecutor(activity), object : BiometricPrompt.AuthenticationCallback() {
        override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = onSuccess()
    })
    prompt.authenticate(
        BiometricPrompt.PromptInfo.Builder().setTitle(title).setSubtitle(subtitle).setNegativeButtonText(cancel)
            .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG).build(),
    )
}

/** Full-screen lock shown over the app until the PIN (or biometrics) is confirmed. */
@Composable
fun LockScreen(biometricEnabled: Boolean, message: String? = null, onUnlocked: () -> Unit = {}) {
    val lock = appContainer().appLock
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pin by remember { mutableStateOf("") }
    var wrong by remember { mutableStateOf(false) }
    var waitSeconds by remember { mutableIntStateOf(0) }
    val biometric = biometricEnabled && biometricAvailable(context)
    val activity = androidx.activity.compose.LocalActivity.current as? FragmentActivity
    val title = stringResource(R.string.lock_biometric_title); val subtitle = stringResource(R.string.lock_biometric_subtitle); val cancel = stringResource(R.string.action_cancel)
    fun promptBiometric() { activity?.let { showBiometricPrompt(it, title, subtitle, cancel) { lock.unlockWithBiometric(); onUnlocked() } } }
    LaunchedEffect(Unit) { if (biometric) promptBiometric() }
    LaunchedEffect(waitSeconds) { if (waitSeconds > 0) { delay(1000); waitSeconds = (lock.remainingLockoutMs() / 1000).toInt() } }

    fun submit() = scope.launch {
        if (lock.tryPin(pin)) { onUnlocked() } else {
            wrong = true; pin = ""
            waitSeconds = ((lock.remainingLockoutMs() + 999) / 1000).toInt()
        }
    }

    Surface(Modifier.fillMaxSize().testTag("lock_screen"), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().padding(Spacing.xl), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Image(painterResource(R.drawable.ic_namaa_logo), contentDescription = null, modifier = Modifier.size(72.dp))
            Spacer(Modifier.height(Spacing.lg))
            Text(message ?: stringResource(R.string.lock_title), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
            Spacer(Modifier.height(Spacing.md))
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md), modifier = Modifier.testTag("pin_dots")) {
                repeat(maxOf(4, pin.length)) { i ->
                    Box(Modifier.size(14.dp).background(if (i < pin.length) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant, CircleShape))
                }
            }
            Spacer(Modifier.height(Spacing.sm))
            when {
                waitSeconds > 0 -> Text(stringResource(R.string.lock_wait, waitSeconds), color = MaterialTheme.colorScheme.error)
                wrong -> Text(stringResource(R.string.lock_wrong), color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("pin_wrong"))
                else -> Spacer(Modifier.height(20.dp))
            }
            Spacer(Modifier.height(Spacing.lg))
            PinPad(
                enabled = waitSeconds == 0,
                onDigit = { d -> if (pin.length < 8) { pin += d; wrong = false; if (pin.length >= 4) scope.launch { if (lock.tryPinSilently(pin)) onUnlocked() } } },
                onDelete = { pin = pin.dropLast(1) },
                onOk = { if (pin.length >= 4) submit() },
            )
            if (biometric) TextButton(onClick = { promptBiometric() }) { Icon(Icons.Filled.Fingerprint, null); Text(" " + stringResource(R.string.lock_biometric)) }
            Spacer(Modifier.height(Spacing.md))
            Text(stringResource(R.string.lock_forgot), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun PinPad(enabled: Boolean, onDigit: (Char) -> Unit, onDelete: () -> Unit, onOk: () -> Unit) {
    val f = LocalFormatters.current
    val rows = listOf("123", "456", "789")
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm), horizontalAlignment = Alignment.CenterHorizontally) {
        rows.forEach { r ->
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                r.forEach { d -> PinKey(f.number((d - '0').toLong()), enabled, Modifier.testTag("pin_$d")) { onDigit(d) } }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onDelete, modifier = Modifier.size(64.dp)) { Icon(Icons.AutoMirrored.Filled.Backspace, stringResource(R.string.lock_delete_digit)) }
            PinKey(f.number(0), enabled, Modifier.testTag("pin_0")) { onDigit('0') }
            FilledTonalButton(onClick = onOk, enabled = enabled, modifier = Modifier.size(64.dp).testTag("pin_ok"), shape = CircleShape) { Text(stringResource(R.string.action_ok)) }
        }
    }
}

@Composable
private fun PinKey(label: String, enabled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    FilledTonalButton(onClick = onClick, enabled = enabled, modifier = modifier.size(64.dp), shape = CircleShape) { Text(label, style = MaterialTheme.typography.titleLarge) }
}

/**
 * Wraps sensitive content: when a PIN is set and the user has not authenticated in the last
 * minute, the PIN (or biometric) prompt is shown first.
 */
@Composable
fun SensitiveGate(protected: Boolean, content: @Composable () -> Unit) {
    val c = appContainer()
    val settings by c.settingsRepository.settings.collectAsStateWithLifecycle(initialValue = null)
    var cleared by remember { mutableStateOf(false) }
    var checked by remember { mutableStateOf(false) }
    LaunchedEffect(protected) { cleared = !protected || !c.appLock.needsRecheck(); checked = true }
    if (!checked) return
    if (cleared) content() else LockScreen(settings?.biometricEnabled == true, stringResource(R.string.lock_sensitive)) { cleared = true }
}
