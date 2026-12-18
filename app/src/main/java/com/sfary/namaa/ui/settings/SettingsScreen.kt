package com.sfary.namaa.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Numbers
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.IosShare
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.sfary.namaa.R
import com.sfary.namaa.data.settings.DateFormatPref
import com.sfary.namaa.data.settings.DigitsPref
import com.sfary.namaa.data.settings.ThemeMode
import com.sfary.namaa.domain.money.CurrencyRules
import com.sfary.namaa.ui.LocalFormatters
import com.sfary.namaa.ui.components.NamaaTopBar
import com.sfary.namaa.ui.components.SectionCard
import com.sfary.namaa.ui.components.SectionHeader
import com.sfary.namaa.ui.components.SelectionDialog
import com.sfary.namaa.ui.components.SettingsRow
import com.sfary.namaa.ui.components.ThinDivider
import com.sfary.namaa.ui.containerViewModel
import com.sfary.namaa.ui.navigation.Routes
import com.sfary.namaa.ui.theme.Spacing
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.Currency

private enum class SettingDialog { LANGUAGE, THEME, CURRENCY, DATE, DIGITS, WEEK }

@Composable
fun SettingsScreen(nav: NavController) {
    val vm = containerViewModel { SettingsViewModel(it.settingsRepository) }
    val settings by vm.settings.collectAsStateWithLifecycle()
    val s = settings ?: return
    val f = LocalFormatters.current
    var dialog by rememberSaveable { mutableStateOf<SettingDialog?>(null) }
    val language = remember { SettingsViewModel.currentLanguage() }

    Scaffold(topBar = { NamaaTopBar(stringResource(R.string.module_settings), onBack = { nav.popBackStack() }) }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(bottom = Spacing.xl)) {
            SectionHeader(stringResource(R.string.settings_general))
            SectionCard(Modifier.padding(horizontal = Spacing.lg)) {
                SettingsRow(stringResource(R.string.settings_language), languageLabel(language), Icons.Filled.Language, onClick = { dialog = SettingDialog.LANGUAGE })
                ThinDivider()
                SettingsRow(stringResource(R.string.settings_theme), themeLabel(s.theme), Icons.Filled.DarkMode, onClick = { dialog = SettingDialog.THEME })
                ThinDivider()
                SettingsRow(stringResource(R.string.settings_currency), currencyLabel(s.primaryCurrency), Icons.Filled.Payments, onClick = { dialog = SettingDialog.CURRENCY })
                ThinDivider()
                SettingsRow(stringResource(R.string.settings_date_format), dateLabel(s.dateFormat, f.date(LocalDate.of(2026, 12, 31))), Icons.Filled.DateRange, onClick = { dialog = SettingDialog.DATE })
                ThinDivider()
                SettingsRow(stringResource(R.string.settings_digits), digitsLabel(s.digits), Icons.Filled.Numbers, onClick = { dialog = SettingDialog.DIGITS })
                ThinDivider()
                SettingsRow(stringResource(R.string.settings_week_start), dayLabel(s.weekStart), Icons.Filled.CalendarToday, onClick = { dialog = SettingDialog.WEEK })
            }

            SectionHeader(stringResource(R.string.settings_notifications))
            SectionCard(Modifier.padding(horizontal = Spacing.lg)) {
                SettingsRow(stringResource(R.string.settings_notifications), icon = Icons.Filled.Notifications, onClick = { nav.navigate(Routes.NOTIFICATION_SETTINGS) })
            }

            SectionHeader(stringResource(R.string.settings_data_section))
            SectionCard(Modifier.padding(horizontal = Spacing.lg)) {
                SettingsRow(stringResource(R.string.settings_security), icon = Icons.Filled.Lock, onClick = { nav.navigate(Routes.SECURITY) })
                ThinDivider()
                SettingsRow(stringResource(R.string.settings_backup), icon = Icons.Filled.Backup, onClick = { nav.navigate(Routes.BACKUP) })
                ThinDivider()
                SettingsRow(stringResource(R.string.settings_restore), icon = Icons.Filled.Restore, onClick = { nav.navigate(Routes.RESTORE) })
                ThinDivider()
                SettingsRow(stringResource(R.string.settings_export), icon = Icons.Filled.IosShare, onClick = { nav.navigate(Routes.EXPORT) })
                ThinDivider()
                SettingsRow(stringResource(R.string.settings_storage), icon = Icons.Filled.Storage, onClick = { nav.navigate(Routes.STORAGE) })
                ThinDivider()
                SettingsRow(stringResource(R.string.data_statement_title), icon = Icons.Filled.PrivacyTip, onClick = { nav.navigate(Routes.DATA_STATEMENT) })
                ThinDivider()
                SettingsRow(stringResource(R.string.privacy_policy_title), icon = Icons.Filled.Policy, onClick = { nav.navigate(Routes.PRIVACY_POLICY) })
            }

            SectionHeader(stringResource(R.string.settings_about_section))
            SectionCard(Modifier.padding(horizontal = Spacing.lg)) {
                SettingsRow(stringResource(R.string.module_about), icon = Icons.Filled.Info, onClick = { nav.navigate(Routes.ABOUT) })
            }
        }
    }

    when (dialog) {
        SettingDialog.LANGUAGE -> SelectionDialog(
            stringResource(R.string.settings_language), AppLanguage.entries, language, { languageLabel(it) },
            onSelect = { SettingsViewModel.setLanguage(it) }, onDismiss = { dialog = null },
        )
        SettingDialog.THEME -> SelectionDialog(
            stringResource(R.string.settings_theme), ThemeMode.entries, s.theme, { themeLabel(it) },
            onSelect = { t -> vm.update { it.copy(theme = t) } }, onDismiss = { dialog = null },
        )
        SettingDialog.CURRENCY -> SelectionDialog(
            stringResource(R.string.settings_currency), CurrencyRules.allCodes(), s.primaryCurrency, { currencyLabel(it) },
            onSelect = { c -> vm.update { it.copy(primaryCurrency = c) } }, onDismiss = { dialog = null },
            searchable = true, searchText = { "$it ${runCatching { Currency.getInstance(it).displayName }.getOrDefault("")}" },
        )
        SettingDialog.DATE -> SelectionDialog(
            stringResource(R.string.settings_date_format), DateFormatPref.entries, s.dateFormat,
            { dateLabel(it, it.pattern ?: "") }, onSelect = { d -> vm.update { it.copy(dateFormat = d) } }, onDismiss = { dialog = null },
        )
        SettingDialog.DIGITS -> SelectionDialog(
            stringResource(R.string.settings_digits), DigitsPref.entries, s.digits, { digitsLabel(it) },
            onSelect = { d -> vm.update { it.copy(digits = d) } }, onDismiss = { dialog = null },
        )
        SettingDialog.WEEK -> SelectionDialog(
            stringResource(R.string.settings_week_start), listOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY, DayOfWeek.MONDAY), s.weekStart,
            { dayLabel(it) }, onSelect = { d -> vm.update { it.copy(weekStart = d) } }, onDismiss = { dialog = null },
        )
        null -> Unit
    }
}

@Composable
fun languageLabel(l: AppLanguage) = stringResource(
    when (l) {
        AppLanguage.SYSTEM -> R.string.settings_language_system
        AppLanguage.ARABIC -> R.string.settings_language_ar
        AppLanguage.ENGLISH -> R.string.settings_language_en
    },
)

@Composable
fun themeLabel(t: ThemeMode) = stringResource(
    when (t) {
        ThemeMode.SYSTEM -> R.string.settings_theme_system
        ThemeMode.LIGHT -> R.string.settings_theme_light
        ThemeMode.DARK -> R.string.settings_theme_dark
    },
)

@Composable
fun digitsLabel(d: DigitsPref) = stringResource(
    when (d) {
        DigitsPref.DEFAULT -> R.string.settings_digits_default
        DigitsPref.WESTERN -> R.string.settings_digits_western
        DigitsPref.ARABIC_INDIC -> R.string.settings_digits_arabic
    },
)

@Composable
fun dateLabel(d: DateFormatPref, example: String) =
    if (d == DateFormatPref.SYSTEM) stringResource(R.string.settings_date_format_system) + if (example.isNotEmpty()) " · $example" else ""
    else d.pattern!!.lowercase()

@Composable
fun dayLabel(d: DayOfWeek) = stringResource(
    when (d) {
        DayOfWeek.SATURDAY -> R.string.day_saturday
        DayOfWeek.SUNDAY -> R.string.day_sunday
        else -> R.string.day_monday
    },
)

fun currencyLabel(code: String): String =
    runCatching { "$code · ${Currency.getInstance(code).displayName}" }.getOrDefault(code)

@Composable
fun DataStatementScreen(onBack: () -> Unit) {
    Scaffold(topBar = { NamaaTopBar(stringResource(R.string.data_statement_title), onBack = onBack) }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(Spacing.lg)) {
            SectionCard {
                Text(stringResource(R.string.data_statement_body), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.testTag("data_statement"))
            }
        }
    }
}
