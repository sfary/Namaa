package com.sfary.namaa

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.sfary.namaa.data.settings.DashboardCard
import com.sfary.namaa.data.settings.DigitsPref
import com.sfary.namaa.data.settings.SettingsRepository
import com.sfary.namaa.data.settings.ThemeMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.time.DayOfWeek

class SettingsRepositoryTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test fun settingsPersistAcrossInstances() = runTest {
        val file = tmp.newFile("settings.preferences_pb").also { it.delete() }
        val scope1 = CoroutineScope(Dispatchers.IO + SupervisorJob())
        val repo1 = SettingsRepository(PreferenceDataStoreFactory.create(scope = scope1) { file })
        assertEquals(ThemeMode.SYSTEM, repo1.current().theme)
        assertNull(repo1.current().pinHash)
        repo1.update {
            it.copy(
                theme = ThemeMode.DARK, primaryCurrency = "KWD", digits = DigitsPref.ARABIC_INDIC,
                weekStart = DayOfWeek.MONDAY, pinHash = "x", hiddenDashboardCards = setOf(DashboardCard.HABITS),
                dashboardCards = listOf(DashboardCard.TASKS, DashboardCard.FINANCE),
            )
        }
        scope1.cancel()

        val scope2 = CoroutineScope(Dispatchers.IO + SupervisorJob())
        val s = SettingsRepository(PreferenceDataStoreFactory.create(scope = scope2) { file }).current()
        assertEquals(ThemeMode.DARK, s.theme)
        assertEquals("KWD", s.primaryCurrency)
        assertEquals(DigitsPref.ARABIC_INDIC, s.digits)
        assertEquals(DayOfWeek.MONDAY, s.weekStart)
        assertEquals("x", s.pinHash)
        assertEquals(setOf(DashboardCard.HABITS), s.hiddenDashboardCards)
        // Saved order first, then any cards not in the saved list (forward compatible).
        assertEquals(listOf(DashboardCard.TASKS, DashboardCard.FINANCE), s.dashboardCards.take(2))
        assertEquals(DashboardCard.entries.size, s.dashboardCards.size)
        scope2.cancel()
    }
}
