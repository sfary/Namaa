package com.sfary.namaa.ui.adhkar

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.sfary.namaa.R
import com.sfary.namaa.adhkar.AdhkarContent
import com.sfary.namaa.adhkar.AdhkarSessionKind
import com.sfary.namaa.data.db.dao.DhikrRow
import com.sfary.namaa.data.db.entity.DhikrGoalEntity
import com.sfary.namaa.data.db.entity.DhikrPeriod
import com.sfary.namaa.data.repo.GoalView
import com.sfary.namaa.data.repo.SessionItemView
import com.sfary.namaa.data.repo.ValidationException
import com.sfary.namaa.data.repo.text
import com.sfary.namaa.domain.adhkar.CounterState
import com.sfary.namaa.ui.LocalFormatters
import com.sfary.namaa.ui.appContainer
import com.sfary.namaa.ui.components.ConfirmDialog
import com.sfary.namaa.ui.components.DropdownField
import com.sfary.namaa.ui.components.EmptyState
import com.sfary.namaa.ui.components.NamaaTopBar
import com.sfary.namaa.ui.components.ProgressRow
import com.sfary.namaa.ui.components.SectionCard
import com.sfary.namaa.ui.components.SegmentedChoice
import com.sfary.namaa.ui.components.StatTile
import com.sfary.namaa.ui.components.SwitchRow
import com.sfary.namaa.ui.components.TimeField
import com.sfary.namaa.ui.components.positiveColor
import com.sfary.namaa.ui.navigation.Routes
import com.sfary.namaa.ui.theme.Spacing
import kotlinx.coroutines.launch
import java.time.LocalTime

/** Religious texts are always Arabic: right-to-left and roomy, whatever the interface language. */
@Composable
private fun dhikrStyle(size: Int = 20): TextStyle =
    MaterialTheme.typography.bodyLarge.copy(fontSize = size.sp, lineHeight = 1.7.em, textDirection = TextDirection.Rtl, textAlign = TextAlign.Start)

@Composable
fun periodLabel(p: DhikrPeriod): String = stringResource(
    when (p) { DhikrPeriod.DAILY -> R.string.dhikr_goal_period_daily; DhikrPeriod.MONTHLY -> R.string.dhikr_goal_period_monthly; DhikrPeriod.YEARLY -> R.string.dhikr_goal_period_yearly },
)

@Composable
private fun sessionTitle(kind: AdhkarSessionKind) = stringResource(if (kind == AdhkarSessionKind.MORNING) R.string.adhkar_morning else R.string.adhkar_evening)

// ------------------------------------------------------------------ Home

@Composable
fun AdhkarHomeScreen(nav: NavController) {
    val c = appContainer()
    val f = LocalFormatters.current
    val repo = c.adhkarRepository
    val morning by remember { repo.observeSession(AdhkarSessionKind.MORNING) }.collectAsStateWithLifecycle(null)
    val evening by remember { repo.observeSession(AdhkarSessionKind.EVENING) }.collectAsStateWithLifecycle(null)
    val counter by remember { repo.observeCounter() }.collectAsStateWithLifecycle(null)
    val goals by remember { repo.observeGoals() }.collectAsStateWithLifecycle(emptyList())
    val totals by remember { repo.observeTotals() }.collectAsStateWithLifecycle(null)
    val settings by c.settingsRepository.settings.collectAsStateWithLifecycle(null)
    val scope = rememberCoroutineScope()

    Scaffold(topBar = { NamaaTopBar(stringResource(R.string.module_adhkar), onBack = { nav.popBackStack() }) }) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(Spacing.lg).testTag("adhkar_home"),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            listOf(morning, evening).forEach { s ->
                if (s != null) SectionCard(title = sessionTitle(s.kind), onClick = { nav.navigate(Routes.adhkarSession(s.kind)) },
                    action = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null) }) {
                    ProgressRow(s.percent, label = if (s.complete) stringResource(R.string.adhkar_done_today) else stringResource(R.string.adhkar_percent_done, s.percent),
                        color = if (s.complete) positiveColor() else MaterialTheme.colorScheme.primary)
                }
            }
            counter?.let { cv ->
                SectionCard(title = stringResource(R.string.adhkar_counter), onClick = { nav.navigate(Routes.ADHKAR_COUNTER) },
                    action = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null) }, modifier = Modifier.testTag("adhkar_counter_card")) {
                    Text(cv.text, style = dhikrStyle(18), maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.fillMaxWidth())
                    Text(stringResource(R.string.counter_progress, f.number(cv.state.count.toLong()), f.number(cv.state.target.toLong())),
                        style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                }
            }
            SectionCard(title = stringResource(R.string.adhkar_goals), onClick = { nav.navigate(Routes.ADHKAR_GOALS) }, action = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null) }) {
                if (goals.isEmpty()) Text(stringResource(R.string.dhikr_goals_empty), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                goals.take(3).forEach { g -> GoalSummary(g) }
            }
            totals?.let { t ->
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    StatTile(stringResource(R.string.adhkar_today), f.number(t.today), Modifier.weight(1f))
                    StatTile(stringResource(R.string.adhkar_month), f.number(t.month), Modifier.weight(1f))
                    StatTile(stringResource(R.string.adhkar_year), f.number(t.year), Modifier.weight(1f))
                }
            }
            settings?.let { s ->
                SectionCard(title = stringResource(R.string.adhkar_settings)) {
                    fun update(block: (com.sfary.namaa.data.settings.AppSettings) -> com.sfary.namaa.data.settings.AppSettings) =
                        scope.launch { c.settingsRepository.update(block); c.reminderSync.request() }
                    SwitchRow(stringResource(R.string.adhkar_remind), s.notifyAdhkar, { v -> update { it.copy(notifyAdhkar = v) } })
                    if (s.notifyAdhkar) {
                        TimeField(stringResource(R.string.adhkar_morning_time), LocalTime.of(s.adhkarMorningMinutes / 60, s.adhkarMorningMinutes % 60),
                            { t -> t?.let { v -> update { it.copy(adhkarMorningMinutes = v.hour * 60 + v.minute) } } })
                        TimeField(stringResource(R.string.adhkar_evening_time), LocalTime.of(s.adhkarEveningMinutes / 60, s.adhkarEveningMinutes % 60),
                            { t -> t?.let { v -> update { it.copy(adhkarEveningMinutes = v.hour * 60 + v.minute) } } }, Modifier.padding(top = Spacing.sm))
                    }
                    SwitchRow(stringResource(R.string.adhkar_haptics), s.dhikrHaptics, { v -> update { it.copy(dhikrHaptics = v) } })
                }
            }
            Text(stringResource(R.string.adhkar_source, AdhkarContent.SOURCE), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun GoalSummary(g: GoalView, modifier: Modifier = Modifier) {
    val f = LocalFormatters.current
    Column(modifier.padding(vertical = Spacing.xs)) {
        Text(g.text, style = dhikrStyle(16), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.fillMaxWidth())
        ProgressRow(
            g.percent,
            label = periodLabel(g.row.goal.period) + " · " + stringResource(R.string.counter_progress, f.number(g.row.done), f.number(g.row.goal.target.toLong())),
            color = if (g.reached) positiveColor() else MaterialTheme.colorScheme.primary,
        )
    }
}

// ------------------------------------------------------------------ Morning / evening

@Composable
fun AdhkarSessionScreen(nav: NavController, kind: AdhkarSessionKind) {
    val c = appContainer()
    val repo = c.adhkarRepository
    val session by remember(kind) { repo.observeSession(kind) }.collectAsStateWithLifecycle(null)
    val haptic = LocalHapticFeedback.current
    val settings by c.settingsRepository.settings.collectAsStateWithLifecycle(null)
    val scope = rememberCoroutineScope()
    var confirmReset by rememberSaveable { mutableStateOf(false) }

    Scaffold(topBar = {
        NamaaTopBar(sessionTitle(kind), onBack = { nav.popBackStack() }, actions = {
            IconButton(onClick = { confirmReset = true }) { Icon(Icons.Filled.RestartAlt, stringResource(R.string.counter_restart)) }
        })
    }) { padding ->
        val s = session ?: return@Scaffold
        LazyColumn(
            Modifier.fillMaxSize().padding(padding).testTag("adhkar_session"),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            item {
                ProgressRow(s.percent, label = stringResource(R.string.adhkar_percent_done, s.percent), color = if (s.complete) positiveColor() else MaterialTheme.colorScheme.primary)
                if (s.complete) {
                    Text(stringResource(if (kind == AdhkarSessionKind.MORNING) R.string.adhkar_morning_complete else R.string.adhkar_evening_complete),
                        style = MaterialTheme.typography.titleMedium, color = positiveColor(), modifier = Modifier.padding(top = Spacing.sm).testTag("adhkar_session_complete"))
                } else {
                    Text(stringResource(R.string.adhkar_tap_to_count), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = Spacing.xs))
                }
            }
            items(s.items, key = { it.item.key }) { item ->
                SessionItemCard(item) {
                    if (!item.done) {
                        if (settings?.dhikrHaptics != false) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        scope.launch { repo.tapItem(kind, item.item.key) }
                    }
                }
            }
            item { Text(stringResource(R.string.adhkar_source, AdhkarContent.SOURCE), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
    if (confirmReset) ConfirmDialog(
        stringResource(R.string.counter_restart), stringResource(R.string.adhkar_reset_confirm), stringResource(R.string.counter_restart),
        onConfirm = { scope.launch { repo.resetSession(kind) } }, onDismiss = { confirmReset = false },
    )
}

@Composable
private fun SessionItemCard(v: SessionItemView, onTap: () -> Unit) {
    val f = LocalFormatters.current
    val container = if (v.done) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface
    Card(onClick = onTap, colors = CardDefaults.cardColors(containerColor = container), modifier = Modifier.fillMaxWidth().testTag("adhkar_item_${v.item.key}")) {
        Column(Modifier.padding(Spacing.lg)) {
            Text(v.item.text, style = dhikrStyle(), modifier = Modifier.fillMaxWidth(),
                color = if (v.done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface)
            v.item.note?.let { Text(it, style = dhikrStyle(14), color = MaterialTheme.colorScheme.primary, modifier = Modifier.fillMaxWidth()) }
            Row(Modifier.fillMaxWidth().padding(top = Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.counter_progress, f.number(v.count.toLong()), f.number(v.item.repeat.toLong())),
                    style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f).testTag("adhkar_count_${v.item.key}"))
                if (v.done) Icon(Icons.Filled.Check, stringResource(R.string.action_done), tint = positiveColor())
            }
        }
    }
}

// ------------------------------------------------------------------ Tasbeeh counter

@Composable
fun DhikrCounterScreen(nav: NavController) {
    val c = appContainer()
    val f = LocalFormatters.current
    val repo = c.adhkarRepository
    val counter by remember { repo.observeCounter() }.collectAsStateWithLifecycle(null)
    val settings by c.settingsRepository.settings.collectAsStateWithLifecycle(null)
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    var showDone by rememberSaveable { mutableStateOf(false) }
    var picker by rememberSaveable { mutableStateOf(false) }
    var customTarget by rememberSaveable { mutableStateOf(false) }
    var confirmRestart by rememberSaveable { mutableStateOf(false) }

    val view = LocalView.current
    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false; repo.flush() }
    }

    Scaffold(topBar = {
        NamaaTopBar(stringResource(R.string.adhkar_counter), onBack = { nav.popBackStack() }, actions = {
            IconButton(onClick = { scope.launch { repo.undo() } }, modifier = Modifier.testTag("counter_undo")) { Icon(Icons.AutoMirrored.Filled.Undo, stringResource(R.string.counter_undo)) }
            IconButton(onClick = { confirmRestart = true }) { Icon(Icons.Filled.RestartAlt, stringResource(R.string.counter_restart)) }
        })
    }) { padding ->
        val cv = counter ?: return@Scaffold
        Column(Modifier.fillMaxSize().padding(padding).padding(horizontal = Spacing.lg)) {
            SectionCard(onClick = { picker = true }) {
                Text(cv.text, style = dhikrStyle(21), maxLines = 6, overflow = TextOverflow.Ellipsis, modifier = Modifier.fillMaxWidth().testTag("counter_dhikr"))
                Row(Modifier.fillMaxWidth().padding(top = Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.counter_today, f.number(cv.todayCount.toLong())), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                    Text(stringResource(R.string.counter_change), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = Spacing.md), horizontalArrangement = Arrangement.spacedBy(Spacing.xs, Alignment.CenterHorizontally)) {
                CounterState.PRESETS.forEach { n ->
                    FilterChip(selected = cv.state.target == n, onClick = { scope.launch { repo.setTarget(n) } }, label = { Text(f.number(n.toLong())) },
                        modifier = Modifier.testTag("counter_target_$n"))
                }
                FilterChip(selected = cv.state.target !in CounterState.PRESETS, onClick = { customTarget = true },
                    label = { Text(if (cv.state.target in CounterState.PRESETS) stringResource(R.string.counter_custom_target) else f.number(cv.state.target.toLong())) })
            }
            // The large area below counts a tap anywhere inside it.
            Box(
                Modifier.weight(1f).fillMaxWidth().padding(vertical = Spacing.md)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = androidx.compose.material3.ripple()) {
                        if (settings?.dhikrHaptics != false) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        scope.launch {
                            if (repo.tap()) {
                                if (settings?.dhikrHaptics != false) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                showDone = true
                            }
                        }
                    }
                    .testTag("counter_tap_area"),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    ProgressRing(cv.state.percent / 100f, Modifier.size(220.dp)) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(f.number(cv.state.count.toLong()), style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.Bold, modifier = Modifier.testTag("counter_count"))
                            Text(stringResource(R.string.counter_of_target, f.number(cv.state.target.toLong())), style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Text(stringResource(R.string.counter_tap_anywhere), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = Spacing.lg))
                }
            }
        }
        if (showDone) CompletionDialog(
            dhikr = cv.text, times = f.number(cv.state.count.toLong()),
            onRestart = { showDone = false; scope.launch { repo.restart() } },
            onContinue = { showDone = false; scope.launch { repo.continuePastTarget() } },
        )
    }
    if (picker) DhikrPickerDialog(onDismiss = { picker = false }, onPick = { id -> picker = false; scope.launch { repo.selectDhikr(id) } })
    if (customTarget) NumberDialog(stringResource(R.string.counter_target), counter?.state?.target ?: 100, CounterState.TARGET_RANGE, onDismiss = { customTarget = false }) { n ->
        customTarget = false; scope.launch { repo.setTarget(n) }
    }
    if (confirmRestart) ConfirmDialog(
        stringResource(R.string.counter_restart), stringResource(R.string.counter_reset_confirm), stringResource(R.string.counter_restart),
        onConfirm = { scope.launch { repo.restart() } }, onDismiss = { confirmRestart = false },
    )
}

@Composable
private fun ProgressRing(fraction: Float, modifier: Modifier, content: @Composable () -> Unit) {
    val track = MaterialTheme.colorScheme.primaryContainer
    val bar = MaterialTheme.colorScheme.primary
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val w = 14.dp.toPx()
            val d = size.minDimension - w
            val topLeft = Offset((size.width - d) / 2, (size.height - d) / 2)
            drawArc(track, 0f, 360f, false, topLeft, Size(d, d), style = Stroke(w))
            drawArc(bar, -90f, 360f * fraction.coerceIn(0f, 1f), false, topLeft, Size(d, d), style = Stroke(w, cap = StrokeCap.Round))
        }
        content()
    }
}

/** Full-screen "you completed the wird" message with Restart and Continue. */
@Composable
private fun CompletionDialog(dhikr: String, times: String, onRestart: () -> Unit, onContinue: () -> Unit) {
    Dialog(onDismissRequest = onContinue, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier.fillMaxSize().background(Color(0xFF0B1F3A)).padding(Spacing.xl).testTag("counter_done"),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
        ) {
            Box(Modifier.size(88.dp).background(Color(0xFF1E6BFF), CircleShape), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Check, null, tint = Color.White, modifier = Modifier.size(48.dp))
            }
            Text(stringResource(R.string.counter_done_title), color = Color.White, style = MaterialTheme.typography.headlineSmall.copy(lineHeight = 1.5.em),
                fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.padding(top = Spacing.xl))
            Text(stringResource(R.string.counter_done_detail, dhikr, times), color = Color(0xFFC9D6EA), textAlign = TextAlign.Center, maxLines = 3,
                overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = Spacing.sm))
            Button(onClick = onRestart, modifier = Modifier.fillMaxWidth().padding(top = Spacing.xxl).heightIn(min = 52.dp).testTag("counter_restart")) {
                Text(stringResource(R.string.counter_restart))
            }
            OutlinedButton(onClick = onContinue, modifier = Modifier.fillMaxWidth().padding(top = Spacing.sm).heightIn(min = 52.dp).testTag("counter_continue")) {
                Text(stringResource(R.string.counter_continue), color = Color(0xFFDCE6FF))
            }
        }
    }
}

@Composable
private fun DhikrPickerDialog(onDismiss: () -> Unit, onPick: (Long) -> Unit) {
    val c = appContainer()
    val f = LocalFormatters.current
    val repo = c.adhkarRepository
    val dhikrs by remember { repo.observeDhikrs() }.collectAsStateWithLifecycle(emptyList())
    val scope = rememberCoroutineScope()
    var newText by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var deleting by remember { mutableStateOf<DhikrRow?>(null) }
    val resources = androidx.compose.ui.platform.LocalResources.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.counter_choose_dhikr)) },
        text = {
            Column {
                LazyColumn(Modifier.heightIn(max = 380.dp)) {
                    items(dhikrs, key = { it.dhikr.id }) { d ->
                        Row(Modifier.fillMaxWidth().clickable { onPick(d.dhikr.id) }.padding(vertical = Spacing.sm).testTag("dhikr_option_${d.dhikr.id}"), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(d.text(), style = dhikrStyle(17), maxLines = 3, overflow = TextOverflow.Ellipsis, modifier = Modifier.fillMaxWidth())
                                if (d.todayCount > 0) Text(stringResource(R.string.counter_today, f.number(d.todayCount.toLong())), style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (d.dhikr.builtInKey == null) IconButton(onClick = { deleting = d }) { Icon(Icons.Filled.Delete, stringResource(R.string.action_delete)) }
                        }
                    }
                }
                OutlinedTextField(newText, { newText = it; error = null }, label = { Text(stringResource(R.string.dhikr_add_custom)) }, isError = error != null,
                    supportingText = error?.let { { Text(it) } }, modifier = Modifier.fillMaxWidth().padding(top = Spacing.sm).testTag("dhikr_new_text"))
                TextButton(onClick = {
                    scope.launch {
                        try { val id = repo.addCustomDhikr(newText); newText = ""; onPick(id) } catch (e: ValidationException) { error = resources.getString(e.messageRes) }
                    }
                }, modifier = Modifier.testTag("dhikr_add")) { Icon(Icons.Filled.Add, null); Spacer(Modifier.width(Spacing.xs)); Text(stringResource(R.string.action_add)) }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) } },
    )
    deleting?.let { d ->
        ConfirmDialog(stringResource(R.string.action_delete), stringResource(R.string.dhikr_delete_confirm), stringResource(R.string.action_delete), destructive = true,
            onConfirm = { scope.launch { repo.deleteCustomDhikr(d.dhikr.id) } }, onDismiss = { deleting = null })
    }
}

@Composable
private fun NumberDialog(title: String, initial: Int, range: IntRange, onDismiss: () -> Unit, onConfirm: (Int) -> Unit) {
    var text by rememberSaveable { mutableStateOf(initial.toString()) }
    val value = text.trim().toIntOrNull()?.takeIf { it in range }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(text, { text = it.filter(Char::isDigit).take(9) }, singleLine = true, isError = value == null,
                supportingText = if (value == null) ({ Text(stringResource(R.string.adhkar_error_target)) }) else null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth().testTag("number_input"))
        },
        confirmButton = { TextButton(onClick = { value?.let(onConfirm) }, enabled = value != null) { Text(stringResource(R.string.action_ok)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

// ------------------------------------------------------------------ Goals

@Composable
fun DhikrGoalsScreen(nav: NavController) {
    val c = appContainer()
    val f = LocalFormatters.current
    val repo = c.adhkarRepository
    val goals by remember { repo.observeGoals() }.collectAsStateWithLifecycle(null)
    var editing by remember { mutableStateOf<DhikrGoalEntity?>(null) }

    Scaffold(
        topBar = { NamaaTopBar(stringResource(R.string.adhkar_goals), onBack = { nav.popBackStack() }) },
        floatingActionButton = {
            FloatingActionButton(onClick = { editing = DhikrGoalEntity(dhikrId = 0, period = DhikrPeriod.DAILY, target = 100, createdAt = 0) }, modifier = Modifier.testTag("goal_add")) {
                Icon(Icons.Filled.Add, stringResource(R.string.dhikr_goal_add))
            }
        },
    ) { padding ->
        val list = goals ?: return@Scaffold
        if (list.isEmpty()) {
            EmptyState(Icons.Filled.SelfImprovement, stringResource(R.string.adhkar_goals), stringResource(R.string.dhikr_goals_empty), Modifier.padding(padding))
            return@Scaffold
        }
        LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = androidx.compose.foundation.layout.PaddingValues(Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            items(list, key = { it.row.goal.id }) { g ->
                SectionCard(onClick = { editing = g.row.goal }, modifier = Modifier.testTag("goal_${g.row.goal.id}")) {
                    GoalSummary(g)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (g.reached) Text(stringResource(R.string.dhikr_goal_reached), color = positiveColor(), style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                        else Spacer(Modifier.weight(1f))
                        g.streak?.takeIf { it > 0 }?.let { Text(stringResource(R.string.dhikr_goal_streak, it), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                    g.row.goal.reminderMinutes?.let { Text(stringResource(R.string.dhikr_goal_reminder) + ": " + f.time(it), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
            }
        }
    }
    editing?.let { g -> GoalDialog(g, onDismiss = { editing = null }) }
}

@Composable
private fun GoalDialog(initial: DhikrGoalEntity, onDismiss: () -> Unit) {
    val c = appContainer()
    val repo = c.adhkarRepository
    val dhikrs by remember { repo.observeDhikrs() }.collectAsStateWithLifecycle(emptyList())
    val scope = rememberCoroutineScope()
    val resources = androidx.compose.ui.platform.LocalResources.current
    var dhikrId by rememberSaveable { mutableStateOf(initial.dhikrId) }
    var period by rememberSaveable { mutableStateOf(initial.period) }
    var target by rememberSaveable { mutableStateOf(initial.target.toString()) }
    var reminder by rememberSaveable { mutableStateOf(initial.reminderMinutes) }
    var error by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    if (dhikrId == 0L) dhikrs.firstOrNull()?.let { dhikrId = it.dhikr.id }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (initial.id == 0L) R.string.dhikr_goal_add else R.string.dhikr_goal_edit)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm), modifier = Modifier.verticalScroll(rememberScrollState())) {
                DropdownField(stringResource(R.string.dhikr_goal_dhikr), dhikrs, dhikrs.firstOrNull { it.dhikr.id == dhikrId }, { it.text() }, { dhikrId = it.dhikr.id })
                SegmentedChoice(DhikrPeriod.entries, period, { periodLabel(it) }, { period = it })
                OutlinedTextField(target, { target = it.filter(Char::isDigit).take(8); error = null }, label = { Text(stringResource(R.string.dhikr_goal_target)) }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth().testTag("goal_target"))
                if (period == DhikrPeriod.DAILY) TimeField(stringResource(R.string.dhikr_goal_reminder), reminder?.let { LocalTime.of(it / 60, it % 60) },
                    { t -> reminder = t?.let { it.hour * 60 + it.minute } }, clearable = true)
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                if (initial.id != 0L) TextButton(onClick = { confirmDelete = true }) { Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val n = target.toIntOrNull()
                if (n == null) { error = resources.getString(R.string.adhkar_error_target); return@TextButton }
                scope.launch {
                    try {
                        repo.saveGoal(initial.copy(dhikrId = dhikrId, period = period, target = n, reminderMinutes = if (period == DhikrPeriod.DAILY) reminder else null))
                        onDismiss()
                    } catch (e: ValidationException) { error = resources.getString(e.messageRes) }
                }
            }, modifier = Modifier.testTag("goal_save")) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
    if (confirmDelete) ConfirmDialog(stringResource(R.string.action_delete), stringResource(R.string.dhikr_goal_delete_confirm), stringResource(R.string.action_delete), destructive = true,
        onConfirm = { scope.launch { repo.deleteGoal(initial.id); onDismiss() } }, onDismiss = { confirmDelete = false })
}
