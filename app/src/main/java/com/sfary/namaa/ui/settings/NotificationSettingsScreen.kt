package com.sfary.namaa.ui.settings

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.sfary.namaa.R
import com.sfary.namaa.reminders.Channel
import com.sfary.namaa.reminders.Notifications
import com.sfary.namaa.ui.appContainer
import com.sfary.namaa.ui.components.FormTextField
import com.sfary.namaa.ui.components.NamaaTopBar
import com.sfary.namaa.ui.components.SectionCard
import com.sfary.namaa.ui.components.SwitchRow
import com.sfary.namaa.ui.components.TimeField
import com.sfary.namaa.ui.components.negativeColor
import com.sfary.namaa.ui.components.positiveColor
import com.sfary.namaa.ui.theme.Spacing
import kotlinx.coroutines.launch
import java.time.LocalTime

@Composable
fun NotificationSettingsScreen(nav: NavController) {
    val c = appContainer()
    val context = LocalContext.current
    val resources = androidx.compose.ui.platform.LocalResources.current
    val settings by c.settingsRepository.settings.collectAsStateWithLifecycle(null)
    val scope = rememberCoroutineScope()
    var canPost by remember { mutableStateOf(Notifications.canPost(context)) }
    var exact by remember { mutableStateOf(c.alarmScheduler.canScheduleExact()) }
    var scheduled by remember { mutableIntStateOf(-1) }
    var testResult by remember { mutableStateOf<Boolean?>(null) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        canPost = Notifications.canPost(context); exact = c.alarmScheduler.canScheduleExact()
        scope.launch { scheduled = runCatching { c.reminderSync.syncNow() }.getOrDefault(-1) }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { canPost = Notifications.canPost(context) }
    val s = settings ?: return
    fun update(block: (com.sfary.namaa.data.settings.AppSettings) -> com.sfary.namaa.data.settings.AppSettings) = scope.launch { c.settingsRepository.update(block); c.reminderSync.request() }

    Scaffold(topBar = { NamaaTopBar(stringResource(R.string.settings_notifications), onBack = { nav.popBackStack() }) }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            SectionCard(title = stringResource(R.string.notif_permission)) {
                Text(stringResource(if (canPost) R.string.notif_allowed else R.string.notif_blocked), color = if (canPost) positiveColor() else negativeColor(), modifier = Modifier.testTag("notif_state"))
                if (!canPost) TextButton(onClick = {
                    if (Build.VERSION.SDK_INT >= 33) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    else context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
                }) { Text(stringResource(R.string.notif_allow)) }
            }
            SectionCard(title = stringResource(R.string.notif_exact)) {
                Text(stringResource(if (exact) R.string.notif_exact_on else R.string.notif_exact_off), color = if (exact) positiveColor() else MaterialTheme.colorScheme.onSurfaceVariant)
                if (!exact && Build.VERSION.SDK_INT >= 31) TextButton(onClick = {
                    context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + context.packageName)))
                }) { Text(stringResource(R.string.notif_open_settings)) }
            }
            SectionCard(title = stringResource(R.string.notif_battery)) {
                Text(stringResource(R.string.notif_battery_body), style = MaterialTheme.typography.bodyMedium)
                TextButton(onClick = { runCatching { context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) } }) { Text(stringResource(R.string.notif_open_settings)) }
            }
            SectionCard(title = stringResource(R.string.notif_types)) {
                SwitchRow(stringResource(R.string.notif_tasks), s.notifyTasks, { v -> update { it.copy(notifyTasks = v) } })
                SwitchRow(stringResource(R.string.notif_calendar), s.notifyCalendar, { v -> update { it.copy(notifyCalendar = v) } })
                SwitchRow(stringResource(R.string.notif_finance), s.notifyFinance, { v -> update { it.copy(notifyFinance = v) } })
                SwitchRow(stringResource(R.string.notif_documents), s.notifyDocuments, { v -> update { it.copy(notifyDocuments = v) } })
                SwitchRow(stringResource(R.string.notif_habits), s.notifyHabits, { v -> update { it.copy(notifyHabits = v) } })
                SwitchRow(stringResource(R.string.notif_adhkar), s.notifyAdhkar, { v -> update { it.copy(notifyAdhkar = v) } })
                SwitchRow(stringResource(R.string.notif_medications), s.notifyMedications, { v -> update { it.copy(notifyMedications = v) } })
                SwitchRow(stringResource(R.string.notif_family), s.notifyFamily, { v -> update { it.copy(notifyFamily = v) } })
                SwitchRow(stringResource(R.string.notif_home), s.notifyHome, { v -> update { it.copy(notifyHome = v) } })
            }
            SectionCard {
                TimeField(stringResource(R.string.notif_default_time), LocalTime.of(s.defaultReminderMinutes / 60, s.defaultReminderMinutes % 60),
                    { t -> t?.let { v -> update { it.copy(defaultReminderMinutes = v.hour * 60 + v.minute) } } })
                var days by remember(s.documentReminderDays) { mutableStateOf(s.documentReminderDays.toString()) }
                FormTextField(days, { t -> days = t; t.trim().toIntOrNull()?.takeIf { it in 0..365 }?.let { v -> update { it.copy(documentReminderDays = v) } } },
                    stringResource(R.string.notif_document_days), keyboardType = KeyboardType.Number)
            }
            SectionCard {
                if (scheduled >= 0) Text(stringResource(R.string.notif_scheduled, scheduled), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("notif_scheduled"))
                Text(stringResource(R.string.notif_honesty), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                TextButton(onClick = {
                    testResult = Notifications.post(context, Channel.GENERAL, 999_001, resources.getString(R.string.notif_test_title), resources.getString(R.string.notif_test_body), "namaa://settings/notifications")
                }, modifier = Modifier.testTag("notif_test")) { Text(stringResource(R.string.notif_test)) }
                if (testResult == false) Text(stringResource(R.string.notif_test_failed), color = negativeColor())
            }
        }
    }
}

