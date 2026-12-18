package com.sfary.namaa.ui.components

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import com.sfary.namaa.R
import com.sfary.namaa.domain.money.MoneyParser
import com.sfary.namaa.domain.money.ParseResult
import com.sfary.namaa.ui.LocalFormatters
import com.sfary.namaa.ui.theme.Spacing
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset

/** A read-only field that opens a picker when tapped. */
@Composable
fun PickerField(
    label: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    error: String? = null,
    icon: androidx.compose.ui.graphics.vector.ImageVector = Icons.Filled.ArrowDropDown,
    onClear: (() -> Unit)? = null,
) {
    val interaction = remember { MutableInteractionSource() }
    LaunchedEffect(interaction) {
        interaction.interactions.collect { if (it is PressInteraction.Release) onClick() }
    }
    OutlinedTextField(
        value = value,
        onValueChange = {},
        readOnly = true,
        label = { Text(label) },
        trailingIcon = {
            if (onClear != null && value.isNotEmpty()) IconButton(onClick = onClear) { Icon(Icons.Filled.Clear, stringResource(R.string.action_clear)) }
            else Icon(icon, null)
        },
        isError = error != null,
        supportingText = error?.let { { Text(it) } },
        interactionSource = interaction,
        modifier = modifier.fillMaxWidth(),
        singleLine = true,
    )
}

/** Choose one item from a list via a dialog. */
@Composable
fun <T> DropdownField(
    label: String,
    options: List<T>,
    selected: T?,
    optionLabel: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    error: String? = null,
    placeholder: String = "",
    searchable: Boolean = false,
    searchText: (T) -> String = { it.toString() },
) {
    var open by rememberSaveable { mutableStateOf(false) }
    PickerField(label, selected?.let { optionLabel(it) } ?: placeholder, { open = true }, modifier, error)
    if (open) SelectionDialog(label, options, selected, optionLabel, onSelect, { open = false }, searchable, searchText)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateField(
    label: String,
    date: LocalDate?,
    onChange: (LocalDate?) -> Unit,
    modifier: Modifier = Modifier,
    clearable: Boolean = false,
    error: String? = null,
) {
    val f = LocalFormatters.current
    var open by rememberSaveable { mutableStateOf(false) }
    PickerField(label, date?.let { f.date(it) } ?: "", { open = true }, modifier, error, Icons.Filled.Event, if (clearable) ({ onChange(null) }) else null)
    if (open) {
        val state = rememberDatePickerState(initialSelectedDateMillis = (date ?: LocalDate.now()).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli())
        DatePickerDialog(
            onDismissRequest = { open = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { onChange(LocalDate.ofEpochDay(Math.floorDiv(it, 86_400_000L))) }
                    open = false
                }) { Text(stringResource(R.string.action_ok)) }
            },
            dismissButton = { TextButton(onClick = { open = false }) { Text(stringResource(R.string.action_cancel)) } },
        ) { DatePicker(state) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimeField(label: String, time: LocalTime?, onChange: (LocalTime?) -> Unit, modifier: Modifier = Modifier, clearable: Boolean = false) {
    val f = LocalFormatters.current
    var open by rememberSaveable { mutableStateOf(false) }
    PickerField(label, time?.let { f.time(it) } ?: "", { open = true }, modifier, null, Icons.Filled.Schedule, if (clearable) ({ onChange(null) }) else null)
    if (open) {
        val initial = time ?: LocalTime.of(9, 0)
        val state = rememberTimePickerState(initial.hour, initial.minute)
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { open = false },
            confirmButton = { TextButton(onClick = { onChange(LocalTime.of(state.hour, state.minute)); open = false }) { Text(stringResource(R.string.action_ok)) } },
            dismissButton = { TextButton(onClick = { open = false }) { Text(stringResource(R.string.action_cancel)) } },
            text = { TimePicker(state) },
        )
    }
}

/**
 * Text field for money in [currency]. Reports the parsed minor amount (or null) through
 * [onValue]; rejects more decimals than the currency allows.
 */
@Composable
fun MoneyField(
    label: String,
    text: String,
    onTextChange: (String) -> Unit,
    currency: String,
    modifier: Modifier = Modifier,
    error: String? = null,
    allowNegative: Boolean = false,
    testTag: String = "money_field",
) {
    val parse = MoneyParser.parse(text, currency, allowNegative)
    val localError = when (parse) {
        is ParseResult.Invalid -> stringResource(R.string.fin_error_amount)
        is ParseResult.TooManyDecimals -> stringResource(R.string.fin_error_decimals, parse.allowed)
        is ParseResult.TooLarge -> stringResource(R.string.fin_error_amount)
        else -> null
    }
    OutlinedTextField(
        value = text,
        onValueChange = onTextChange,
        label = { Text(label) },
        suffix = { Text(currency) },
        isError = (error ?: localError) != null,
        supportingText = (error ?: localError)?.let { { Text(it) } },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        singleLine = true,
        modifier = modifier.fillMaxWidth().testTag(testTag),
    )
}

fun parsedMinor(text: String, currency: String, allowNegative: Boolean = false): Long? =
    (MoneyParser.parse(text, currency, allowNegative) as? ParseResult.Ok)?.minor

@Composable
fun <T> SegmentedChoice(options: List<T>, selected: T, label: @Composable (T) -> String, onSelect: (T) -> Unit, modifier: Modifier = Modifier) {
    SingleChoiceSegmentedButtonRow(modifier.fillMaxWidth()) {
        options.forEachIndexed { i, o ->
            SegmentedButton(
                selected = o == selected,
                onClick = { onSelect(o) },
                shape = SegmentedButtonDefaults.itemShape(i, options.size),
                modifier = Modifier.testTag("seg_$o"),
            ) { Text(label(o), maxLines = 1) }
        }
    }
}

@Composable
fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier, description: String? = null) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        androidx.compose.foundation.layout.Column(Modifier.weight(1f).padding(end = Spacing.md)) {
            Text(label)
            if (description != null) Text(description, style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
