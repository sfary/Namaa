package com.sfary.namaa.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.DayOfWeek

class SettingsRepository(private val store: DataStore<Preferences>) {

    val settings: Flow<AppSettings> = store.data.map(::read)

    suspend fun current(): AppSettings = settings.first()

    suspend fun update(block: (AppSettings) -> AppSettings) {
        store.edit { prefs -> write(prefs, block(read(prefs))) }
    }

    private fun read(p: Preferences): AppSettings {
        val d = AppSettings()
        val order = p[K.dashboardOrder]?.split(',')?.mapNotNull { enumOrNull<DashboardCard>(it) }.orEmpty()
        val fullOrder = order + DashboardCard.entries.filter { it !in order }
        return AppSettings(
            theme = enumOrNull<ThemeMode>(p[K.theme]) ?: d.theme,
            primaryCurrency = p[K.currency] ?: d.primaryCurrency,
            dateFormat = enumOrNull<DateFormatPref>(p[K.dateFormat]) ?: d.dateFormat,
            digits = enumOrNull<DigitsPref>(p[K.digits]) ?: d.digits,
            weekStart = enumOrNull<DayOfWeek>(p[K.weekStart]) ?: d.weekStart,
            defaultReminderMinutes = p[K.reminderMinutes] ?: d.defaultReminderMinutes,
            notifyTasks = p[K.notifyTasks] ?: d.notifyTasks,
            notifyCalendar = p[K.notifyCalendar] ?: d.notifyCalendar,
            notifyFinance = p[K.notifyFinance] ?: d.notifyFinance,
            notifyDocuments = p[K.notifyDocuments] ?: d.notifyDocuments,
            notifyHabits = p[K.notifyHabits] ?: d.notifyHabits,
            documentReminderDays = p[K.documentDays] ?: d.documentReminderDays,
            notifyAdhkar = p[K.notifyAdhkar] ?: d.notifyAdhkar,
            adhkarMorningMinutes = p[K.adhkarMorning] ?: d.adhkarMorningMinutes,
            adhkarEveningMinutes = p[K.adhkarEvening] ?: d.adhkarEveningMinutes,
            dhikrHaptics = p[K.dhikrHaptics] ?: d.dhikrHaptics,
            notifyMedications = p[K.notifyMedications] ?: d.notifyMedications,
            notifyFamily = p[K.notifyFamily] ?: d.notifyFamily,
            notifyHome = p[K.notifyHome] ?: d.notifyHome,
            pinHash = p[K.pinHash],
            biometricEnabled = p[K.biometric] ?: d.biometricEnabled,
            autoLockSeconds = p[K.autoLock] ?: d.autoLockSeconds,
            secureScreen = p[K.secureScreen] ?: d.secureScreen,
            dashboardCards = fullOrder,
            hiddenDashboardCards = p[K.dashboardHidden]?.split(',')?.mapNotNull { enumOrNull<DashboardCard>(it) }?.toSet().orEmpty(),
            lastBackupAt = p[K.lastBackup],
            currencyInitialized = p[K.currencyInit] ?: false,
            sentAlerts = p[K.sentAlerts].orEmpty(),
        )
    }

    private fun write(p: MutablePreferences, s: AppSettings) {
        p[K.theme] = s.theme.name
        p[K.currency] = s.primaryCurrency
        p[K.dateFormat] = s.dateFormat.name
        p[K.digits] = s.digits.name
        p[K.weekStart] = s.weekStart.name
        p[K.reminderMinutes] = s.defaultReminderMinutes
        p[K.notifyTasks] = s.notifyTasks
        p[K.notifyCalendar] = s.notifyCalendar
        p[K.notifyFinance] = s.notifyFinance
        p[K.notifyDocuments] = s.notifyDocuments
        p[K.notifyHabits] = s.notifyHabits
        p[K.documentDays] = s.documentReminderDays
        p[K.notifyAdhkar] = s.notifyAdhkar
        p[K.adhkarMorning] = s.adhkarMorningMinutes
        p[K.adhkarEvening] = s.adhkarEveningMinutes
        p[K.dhikrHaptics] = s.dhikrHaptics
        p[K.notifyMedications] = s.notifyMedications
        p[K.notifyFamily] = s.notifyFamily
        p[K.notifyHome] = s.notifyHome
        if (s.pinHash != null) p[K.pinHash] = s.pinHash else p.remove(K.pinHash)
        p[K.biometric] = s.biometricEnabled
        p[K.autoLock] = s.autoLockSeconds
        p[K.secureScreen] = s.secureScreen
        p[K.dashboardOrder] = s.dashboardCards.joinToString(",") { it.name }
        p[K.dashboardHidden] = s.hiddenDashboardCards.joinToString(",") { it.name }
        if (s.lastBackupAt != null) p[K.lastBackup] = s.lastBackupAt else p.remove(K.lastBackup)
        p[K.currencyInit] = s.currencyInitialized
        p[K.sentAlerts] = s.sentAlerts
    }

    private object K {
        val theme = stringPreferencesKey("theme")
        val currency = stringPreferencesKey("primary_currency")
        val dateFormat = stringPreferencesKey("date_format")
        val digits = stringPreferencesKey("digits")
        val weekStart = stringPreferencesKey("week_start")
        val reminderMinutes = intPreferencesKey("default_reminder_minutes")
        val notifyTasks = booleanPreferencesKey("notify_tasks")
        val notifyCalendar = booleanPreferencesKey("notify_calendar")
        val notifyFinance = booleanPreferencesKey("notify_finance")
        val notifyDocuments = booleanPreferencesKey("notify_documents")
        val notifyHabits = booleanPreferencesKey("notify_habits")
        val documentDays = intPreferencesKey("document_reminder_days")
        val notifyAdhkar = booleanPreferencesKey("notify_adhkar")
        val adhkarMorning = intPreferencesKey("adhkar_morning_minutes")
        val adhkarEvening = intPreferencesKey("adhkar_evening_minutes")
        val dhikrHaptics = booleanPreferencesKey("dhikr_haptics")
        val notifyMedications = booleanPreferencesKey("notify_medications")
        val notifyFamily = booleanPreferencesKey("notify_family")
        val notifyHome = booleanPreferencesKey("notify_home")
        val pinHash = stringPreferencesKey("pin_hash")
        val biometric = booleanPreferencesKey("biometric")
        val autoLock = intPreferencesKey("auto_lock_seconds")
        val secureScreen = booleanPreferencesKey("secure_screen")
        val dashboardOrder = stringPreferencesKey("dashboard_order")
        val dashboardHidden = stringPreferencesKey("dashboard_hidden")
        val lastBackup = longPreferencesKey("last_backup_at")
        val currencyInit = booleanPreferencesKey("currency_initialized")
        val sentAlerts = stringSetPreferencesKey("sent_alerts")
    }
}

inline fun <reified T : Enum<T>> enumOrNull(name: String?): T? =
    name?.let { n -> enumValues<T>().firstOrNull { it.name == n } }
