package com.sfary.namaa.home

import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sfary.namaa.data.db.entity.FamilyMemberEntity
import com.sfary.namaa.data.db.entity.MedicationEntity
import com.sfary.namaa.data.db.entity.SubscriptionEntity
import com.sfary.namaa.domain.subscriptions.Cycle
import com.sfary.namaa.testing.TestNamaaApp
import com.sfary.namaa.testing.TestRoot
import com.sfary.namaa.testing.waitForTag
import com.sfary.namaa.testing.waitForText
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The dashboard cards of the new modules show what is in the database. */
@RunWith(AndroidJUnit4::class)
@Config(application = TestNamaaApp::class, qualifiers = "en")
class LifeCardsTest {
    @get:Rule val rule = createAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val c get() = ApplicationProvider.getApplicationContext<TestNamaaApp>().testContainer

    @Test fun newModuleCardsShowLiveData() {
        val today = c.time.today()
        runBlocking {
            c.settingsRepository.update { it.copy(primaryCurrency = "USD", currencyInitialized = true) }
            c.medicationRepository.save(MedicationEntity(name = "Vitamin D", timesOfDay = "1439", startDate = today, stockUnits = 1, createdAt = 0, updatedAt = 0))
            c.subscriptionRepository.save(SubscriptionEntity(name = "Cloud storage", amountMinor = 299, currency = "USD", cycle = Cycle.MONTHLY,
                anchorDate = today.plusDays(2), nextRenewal = today.plusDays(2), createdAt = 0, updatedAt = 0))
            c.familyRepository.saveMember(FamilyMemberEntity(name = "Layla", birthDate = today.plusDays(3).minusYears(6), createdAt = 0, updatedAt = 0))
        }
        rule.setContent { TestRoot() }
        listOf("card_adhkar", "card_medications", "card_subscriptions", "card_family", "card_household").forEach { rule.waitForTag(it) }
        rule.waitForText("Vitamin D")                 // pending dose at 23:59
        rule.waitForText("Vitamin D is running low")  // 1 unit left
        rule.waitForText("Cloud storage")
        rule.waitForText("Renews in 2 days")
        rule.waitForText("Layla's birthday")
        rule.waitForText("turns 6")
    }
}
