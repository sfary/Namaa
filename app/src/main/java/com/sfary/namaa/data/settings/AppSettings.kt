package com.sfary.namaa.data.settings

import java.time.DayOfWeek

enum class ThemeMode { SYSTEM, LIGHT, DARK }
enum class DateFormatPref(val pattern: String?) { SYSTEM(null), DMY("dd/MM/yyyy"), MDY("MM/dd/yyyy"), YMD("yyyy-MM-dd") }
enum class DigitsPref { DEFAULT, WESTERN, ARABIC_INDIC }

/** Dashboard cards in their default order. */
enum class DashboardCard { FINANCE, GOALS, TASKS, APPOINTMENTS, BILLS, PROJECTS, DOCUMENTS, HABITS, ADHKAR, MEDICATIONS, SUBSCRIPTIONS, FAMILY, HOUSEHOLD }

data class AppSettings(
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val primaryCurrency: String = "USD",
    val dateFormat: DateFormatPref = DateFormatPref.SYSTEM,
    val digits: DigitsPref = DigitsPref.DEFAULT,
    val weekStart: DayOfWeek = DayOfWeek.SATURDAY,
    val defaultReminderMinutes: Int = 9 * 60,
    val notifyTasks: Boolean = true,
    val notifyCalendar: Boolean = true,
    val notifyFinance: Boolean = true,
    val notifyDocuments: Boolean = true,
    val notifyHabits: Boolean = true,
    val documentReminderDays: Int = 30,
    /** Morning and evening adhkar reminders (minutes of the day) and goal reminders. */
    val notifyAdhkar: Boolean = true,
    val adhkarMorningMinutes: Int = 6 * 60,
    val adhkarEveningMinutes: Int = 17 * 60,
    /** Light vibration on every tasbeeh counter tap. */
    val dhikrHaptics: Boolean = true,
    /** Medication dose reminders and low-stock alerts. */
    val notifyMedications: Boolean = true,
    /** Birthday and occasion reminders. */
    val notifyFamily: Boolean = true,
    /** Household chore reminders. */
    val notifyHome: Boolean = true,
    val pinHash: String? = null,
    val biometricEnabled: Boolean = false,
    val autoLockSeconds: Int = 60,
    val secureScreen: Boolean = false,
    val dashboardCards: List<DashboardCard> = DashboardCard.entries.toList(),
    val hiddenDashboardCards: Set<DashboardCard> = emptySet(),
    val lastBackupAt: Long? = null,
    val currencyInitialized: Boolean = false,
    /** Keys of one-off alerts already shown (e.g. a budget crossing its threshold this month). */
    val sentAlerts: Set<String> = emptySet(),
) {
    val pinEnabled: Boolean get() = pinHash != null
}
