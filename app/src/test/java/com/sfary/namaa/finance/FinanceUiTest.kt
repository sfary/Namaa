package com.sfary.namaa.finance

import android.os.Looper
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sfary.namaa.data.db.entity.AccountEntity
import com.sfary.namaa.data.db.entity.AccountType
import com.sfary.namaa.testing.TestNamaaApp
import com.sfary.namaa.testing.waitForTag
import com.sfary.namaa.testing.waitForText
import com.sfary.namaa.ui.navigation.NamaaRoot
import com.sfary.namaa.ui.navigation.Routes
import com.sfary.namaa.ui.theme.NamaaTheme
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration

/** AT-005 / AT-006 through the UI: record an expense and see the account balance update. */
@RunWith(AndroidJUnit4::class)
@Config(application = TestNamaaApp::class, qualifiers = "en")
class FinanceUiTest {
    @get:Rule val rule = createAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val container get() = ApplicationProvider.getApplicationContext<TestNamaaApp>().testContainer
    private lateinit var nav: NavHostController

    private fun start(route: String) {
        rule.setContent { NamaaTheme { nav = rememberNavController(); NamaaRoot(nav) } }
        rule.runOnIdle { nav.navigate(route) }
        rule.waitForIdle()
    }

    private fun idle() { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(500)); rule.waitForIdle() }

    @Test fun emptyStateOffersFirstAccount() {
        start(Routes.FINANCE)
        rule.waitForTag("add_first_account")
        rule.onNodeWithTag("add_first_account").assertIsDisplayed()
    }

    @Test fun recordExpenseUpdatesBalance() {
        val id = runBlocking { container.financeRepository.saveAccount(AccountEntity(name = "Wallet", type = AccountType.CASH, currency = "USD", openingBalanceMinor = 50_000, createdAt = 0, updatedAt = 0)) }
        start(Routes.transactionEditor(0, com.sfary.namaa.data.db.entity.TxType.EXPENSE, id))
        rule.waitForTag("tx_amount")
        rule.onNodeWithTag("tx_amount").performTextInput("12.75")
        rule.onNodeWithTag("save_tx").performClick()
        idle()
        rule.waitUntil(5000) { runBlocking { container.financeRepository.accounts().single().balance } == 48_725L }
        rule.runOnIdle { nav.navigate(Routes.accountDetail(id)) }
        idle()
        rule.waitForText("487.25 USD")
        rule.onNodeWithTag("account_balance").assertIsDisplayed()
        rule.onNodeWithText("487.25 USD").assertIsDisplayed()
    }

    @Test fun invalidAmountShowsErrorAndSavesNothing() {
        val id = runBlocking { container.financeRepository.saveAccount(AccountEntity(name = "Wallet", type = AccountType.CASH, currency = "KWD", createdAt = 0, updatedAt = 0)) }
        start(Routes.transactionEditor(0, com.sfary.namaa.data.db.entity.TxType.EXPENSE, id))
        rule.waitForTag("tx_amount")
        rule.onNodeWithTag("tx_amount").performTextReplacement("1.2345") // KWD allows 3 decimals
        rule.onNodeWithTag("save_tx").performClick()
        idle()
        rule.waitForTag("tx_error")
        rule.onNodeWithTag("tx_error").performScrollTo().assertIsDisplayed()
        assertEquals(0, runBlocking { container.financeRepository.observeTransactions().first() }.size)
    }
}
