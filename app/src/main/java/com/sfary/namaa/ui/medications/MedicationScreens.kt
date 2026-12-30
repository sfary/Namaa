package com.sfary.namaa.ui.medications

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavController
import com.sfary.namaa.R
import com.sfary.namaa.core.TimeProvider
import com.sfary.namaa.data.db.entity.DoseStatus
import com.sfary.namaa.data.db.entity.MedicationEntity
import com.sfary.namaa.data.repo.DoseView
import com.sfary.namaa.data.repo.MedicationRepository
import com.sfary.namaa.data.repo.ValidationException
import com.sfary.namaa.data.repo.stock
import com.sfary.namaa.domain.medications.DoseSchedule
import com.sfary.namaa.ui.LocalFormatters
import com.sfary.namaa.ui.appContainer
import com.sfary.namaa.ui.components.ConfirmDialog
import com.sfary.namaa.ui.components.DateField
import com.sfary.namaa.ui.components.EmptyState
import com.sfary.namaa.ui.components.FormTextField
import com.sfary.namaa.ui.components.NamaaTopBar
import com.sfary.namaa.ui.components.SectionCard
import com.sfary.namaa.ui.components.SwitchRow
import com.sfary.namaa.ui.components.ThinDivider
import com.sfary.namaa.ui.components.TimeField
import com.sfary.namaa.ui.components.negativeColor
import com.sfary.namaa.ui.components.positiveColor
import com.sfary.namaa.ui.containerViewModel
import com.sfary.namaa.ui.navigation.Routes
import com.sfary.namaa.ui.theme.Spacing
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.TextStyle

@Composable
private fun stockText(m: MedicationEntity): String? {
    val s = m.stock() ?: return null
    val f = LocalFormatters.current
    val units = f.number(s.units.toLong()) + if (m.unitLabel.isNotBlank()) " " + m.unitLabel else ""
    return s.daysLeft?.let { stringResource(R.string.med_stock_days, units, it) } ?: units
}

@Composable
fun MedicationsScreen(nav: NavController) {
    val c = appContainer()
    val f = LocalFormatters.current
    val repo = c.medicationRepository
    val today by remember { repo.observeDay() }.collectAsStateWithLifecycle(null)
    val all by remember { repo.observeAll() }.collectAsStateWithLifecycle(emptyList())
    val scope = rememberCoroutineScope()
    var refilling by remember { mutableStateOf<MedicationEntity?>(null) }

    Scaffold(
        topBar = { NamaaTopBar(stringResource(R.string.module_medications), onBack = { nav.popBackStack() }) },
        floatingActionButton = {
            FloatingActionButton(onClick = { nav.navigate(Routes.medicationEditor(0)) }, modifier = Modifier.testTag("med_add")) { Icon(Icons.Filled.Add, stringResource(R.string.med_new)) }
        },
    ) { padding ->
        val doses = today ?: return@Scaffold
        if (all.isEmpty()) {
            Column(Modifier.padding(padding)) {
                EmptyState(Icons.Filled.Medication, stringResource(R.string.module_medications), stringResource(R.string.med_empty))
                Disclaimer(Modifier.padding(Spacing.lg))
            }
            return@Scaffold
        }
        LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            item {
                SectionCard(title = stringResource(R.string.med_today)) {
                    if (doses.isEmpty()) Text(stringResource(R.string.med_today_none), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    doses.forEachIndexed { i, d ->
                        if (i > 0) ThinDivider()
                        DoseRow(d,
                            onTaken = { scope.launch { repo.markTaken(d.medication.id, d.at) } },
                            onSkip = { scope.launch { repo.markSkipped(d.medication.id, d.at) } },
                            onUndo = { scope.launch { repo.undo(d.medication.id, d.at) } })
                    }
                }
            }
            items(all, key = { it.id }) { m ->
                SectionCard(onClick = { nav.navigate(Routes.medicationEditor(m.id)) }, modifier = Modifier.testTag("med_${m.id}")) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(m.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                                color = if (m.isActive) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
                            val times = DoseSchedule.timesFromText(m.timesOfDay).joinToString("، ") { f.time(it) }
                            Text(listOf(m.dose, times, m.forWhom.takeIf { it.isNotBlank() }?.let { stringResource(R.string.med_for, it) }).filterNotNull().filter { it.isNotBlank() }.joinToString(" · "),
                                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            stockText(m)?.let { t ->
                                val low = m.stock()?.low == true
                                Text((if (low) stringResource(R.string.med_stock_low) + " · " else "") + t, style = MaterialTheme.typography.labelLarge,
                                    color = if (low) negativeColor() else MaterialTheme.colorScheme.primary, modifier = Modifier.testTag("med_stock_${m.id}"))
                            }
                            if (!m.isActive) Text(stringResource(R.string.med_inactive), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (m.stockUnits != null) TextButton(onClick = { refilling = m }, modifier = Modifier.testTag("med_refill_${m.id}")) { Text(stringResource(R.string.med_refill)) }
                    }
                }
            }
            item { Disclaimer() }
        }
    }
    refilling?.let { m ->
        RefillDialog(m, onDismiss = { refilling = null }) { units -> refilling = null; scope.launch { repo.refill(m.id, units) } }
    }
}

@Composable
private fun Disclaimer(modifier: Modifier = Modifier) {
    Text(stringResource(R.string.med_disclaimer), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = modifier)
}

@Composable
private fun DoseRow(d: DoseView, onTaken: () -> Unit, onSkip: () -> Unit, onUndo: () -> Unit) {
    val f = LocalFormatters.current
    Row(Modifier.fillMaxWidth().padding(vertical = Spacing.xs).testTag("dose_${d.medication.id}_${d.at.toLocalTime()}"), verticalAlignment = Alignment.CenterVertically) {
        Text(f.time(d.at.toLocalTime()), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(end = Spacing.md))
        Column(Modifier.weight(1f)) {
            Text(d.medication.name, style = MaterialTheme.typography.bodyLarge, textDecoration = if (d.status == DoseStatus.SKIPPED) TextDecoration.LineThrough else null)
            if (d.medication.dose.isNotBlank()) Text(d.medication.dose, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        when (d.status) {
            null -> {
                TextButton(onClick = onSkip) { Text(stringResource(R.string.med_skip)) }
                AssistChip(onClick = onTaken, label = { Text(stringResource(R.string.med_taken_action)) }, modifier = Modifier.testTag("dose_take"))
            }
            DoseStatus.TAKEN -> TextButton(onClick = onUndo) { Text(stringResource(R.string.med_taken), color = positiveColor()) }
            DoseStatus.SKIPPED -> TextButton(onClick = onUndo) { Text(stringResource(R.string.med_skipped), color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}

@Composable
private fun RefillDialog(m: MedicationEntity, onDismiss: () -> Unit, onConfirm: (Int) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    val n = text.toIntOrNull()?.takeIf { it in 1..100_000 }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.med_refill_title, m.name)) },
        text = {
            OutlinedTextField(text, { text = it.filter(Char::isDigit).take(6) }, label = { Text(stringResource(R.string.med_refill_units)) }, singleLine = true,
                suffix = if (m.unitLabel.isNotBlank()) ({ Text(m.unitLabel) }) else null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth().testTag("refill_units"))
        },
        confirmButton = { TextButton(onClick = { n?.let(onConfirm) }, enabled = n != null, modifier = Modifier.testTag("refill_confirm")) { Text(stringResource(R.string.action_add)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

class MedicationEditorViewModel(private val repo: MedicationRepository, time: TimeProvider, val id: Long) : ViewModel() {
    var name by mutableStateOf("")
    var dose by mutableStateOf("")
    var unitsPerDose by mutableStateOf("1")
    val times = mutableStateListOf(LocalTime.of(8, 0))
    var everyDay by mutableStateOf(true)
    val days = mutableStateListOf<DayOfWeek>()
    var start by mutableStateOf(time.today())
    var end by mutableStateOf<LocalDate?>(null)
    var forWhom by mutableStateOf("")
    var trackStock by mutableStateOf(false)
    var stock by mutableStateOf("")
    var unitLabel by mutableStateOf("")
    var lowDays by mutableStateOf("5")
    var notes by mutableStateOf("")
    var active by mutableStateOf(true)
    var error by mutableStateOf<Int?>(null); private set
    private var original: MedicationEntity? = null

    init {
        if (id != 0L) viewModelScope.launch {
            repo.get(id)?.let { m ->
                original = m; name = m.name; dose = m.dose; unitsPerDose = m.unitsPerDose.toString()
                times.clear(); times.addAll(DoseSchedule.timesFromText(m.timesOfDay))
                val d = DoseSchedule.daysFromMask(m.daysMask); everyDay = d.isEmpty(); days.clear(); days.addAll(d)
                start = m.startDate; end = m.endDate; forWhom = m.forWhom; trackStock = m.stockUnits != null; stock = m.stockUnits?.toString() ?: ""
                unitLabel = m.unitLabel; lowDays = m.lowStockDays.toString(); notes = m.notes; active = m.isActive
            }
        }
    }

    suspend fun save(): Boolean {
        error = null
        if (!everyDay && days.isEmpty()) { error = R.string.med_error_days; return false }
        val units = unitsPerDose.toIntOrNull() ?: run { error = R.string.med_error_units; return false }
        val stockUnits = if (trackStock) stock.toIntOrNull() ?: run { error = R.string.med_error_units; return false } else null
        val low = lowDays.ifBlank { "0" }.toIntOrNull() ?: run { error = R.string.med_error_units; return false }
        val base = original ?: MedicationEntity(name = "", timesOfDay = "", startDate = start, createdAt = 0, updatedAt = 0)
        return try {
            repo.save(base.copy(name = name, dose = dose, unitsPerDose = units, timesOfDay = DoseSchedule.timesToText(times), daysMask = if (everyDay) 0 else DoseSchedule.daysToMask(days.toSet()),
                startDate = start, endDate = end, forWhom = forWhom, stockUnits = stockUnits, unitLabel = unitLabel, lowStockDays = low, notes = notes, isActive = active))
            true
        } catch (e: ValidationException) { error = e.messageRes; false }
    }

    suspend fun delete() { if (id != 0L) repo.delete(id) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MedicationEditorScreen(nav: NavController, id: Long) {
    val vm = containerViewModel(key = "med-$id") { MedicationEditorViewModel(it.medicationRepository, it.time, id) }
    val f = LocalFormatters.current
    val scope = rememberCoroutineScope()
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var addingTime by remember { mutableStateOf<LocalTime?>(null) }
    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    Scaffold(topBar = {
        NamaaTopBar(stringResource(if (id == 0L) R.string.med_new else R.string.med_edit), onBack = { nav.popBackStack() }) {
            if (id != 0L) IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Filled.Delete, stringResource(R.string.action_delete)) }
            TextButton(onClick = { scope.launch { if (vm.save()) nav.popBackStack() } }, modifier = Modifier.testTag("med_save")) { Text(stringResource(R.string.action_save)) }
        }
    }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).imePadding().verticalScroll(rememberScrollState()).padding(Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            FormTextField(vm.name, { vm.name = it }, stringResource(R.string.med_name), Modifier.testTag("med_name"))
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                FormTextField(vm.dose, { vm.dose = it }, stringResource(R.string.med_dose), Modifier.weight(2f))
                FormTextField(vm.unitsPerDose, { vm.unitsPerDose = it.filter(Char::isDigit).take(4) }, stringResource(R.string.med_units_per_dose), Modifier.weight(1f), keyboardType = KeyboardType.Number)
            }
            Text(stringResource(R.string.med_times), style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                vm.times.sorted().forEach { t ->
                    InputChip(selected = false, onClick = { if (vm.times.size > 1) vm.times.remove(t) }, label = { Text(f.time(t)) },
                        trailingIcon = if (vm.times.size > 1) ({ Icon(Icons.Filled.Close, stringResource(R.string.action_delete)) }) else null)
                }
                AssistChip(onClick = { addingTime = LocalTime.of(20, 0) }, label = { Text(stringResource(R.string.med_add_time)) }, leadingIcon = { Icon(Icons.Filled.Add, null) },
                    modifier = Modifier.testTag("med_add_time"))
            }
            addingTime?.let { t ->
                TimeField(stringResource(R.string.med_new_time), t, { v -> if (v != null && v !in vm.times) vm.times.add(v); addingTime = null })
            }
            SwitchRow(stringResource(R.string.med_every_day), vm.everyDay, { vm.everyDay = it })
            if (!vm.everyDay) FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                DayOfWeek.entries.forEach { d ->
                    FilterChip(selected = d in vm.days, onClick = { if (d in vm.days) vm.days.remove(d) else vm.days.add(d) }, label = { Text(d.getDisplayName(TextStyle.SHORT, locale)) })
                }
            }
            DateField(stringResource(R.string.med_start), vm.start, { vm.start = it ?: vm.start })
            DateField(stringResource(R.string.med_end), vm.end, { vm.end = it }, clearable = true)
            FormTextField(vm.forWhom, { vm.forWhom = it }, stringResource(R.string.med_for_whom))
            SwitchRow(stringResource(R.string.med_track_stock), vm.trackStock, { vm.trackStock = it }, description = stringResource(R.string.med_track_stock_hint))
            if (vm.trackStock) {
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    FormTextField(vm.stock, { vm.stock = it.filter(Char::isDigit).take(6) }, stringResource(R.string.med_stock_now), Modifier.weight(1f).testTag("med_stock_input"), keyboardType = KeyboardType.Number)
                    FormTextField(vm.unitLabel, { vm.unitLabel = it }, stringResource(R.string.med_unit_label), Modifier.weight(1f))
                }
                FormTextField(vm.lowDays, { vm.lowDays = it.filter(Char::isDigit).take(3) }, stringResource(R.string.med_low_days), keyboardType = KeyboardType.Number)
            }
            FormTextField(vm.notes, { vm.notes = it }, stringResource(R.string.med_notes), singleLine = false, minLines = 2)
            SwitchRow(stringResource(R.string.med_active), vm.active, { vm.active = it })
            vm.error?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error) }
            Disclaimer()
        }
    }
    if (confirmDelete) ConfirmDialog(stringResource(R.string.confirm_delete_title), stringResource(R.string.med_delete_body), stringResource(R.string.action_delete), true,
        { scope.launch { vm.delete(); nav.popBackStack() } }, { confirmDelete = false })
}
