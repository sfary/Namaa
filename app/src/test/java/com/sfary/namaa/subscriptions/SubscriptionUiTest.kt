package com.sfary.namaa.subscriptions

import android.os.Looper
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sfary.namaa.testing.TestNamaaApp
import com.sfary.namaa.testing.waitForTag
import com.sfary.namaa.testing.waitForText
import com.sfary.namaa.ui.navigation.NamaaRoot
import com.sfary.namaa.ui.navigation.Routes
import com.sfary.namaa.ui.theme.NamaaTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration

@RunWith(AndroidJUnit4::class)
@Config(application = TestNamaaApp::class, qualifiers = "en")
class SubscriptionUiTest {
    @get:Rule val rule = createAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val container get() = ApplicationProvider.getApplicationContext<TestNamaaApp>().testContainer
    private lateinit var nav: NavHostController
    private fun idle() { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(200)); rule.waitForIdle() }

    @Test fun addASubscriptionAndSeeItsYearlyCost() {
        rule.setContent { NamaaTheme { nav = rememberNavController(); NamaaRoot(nav) } }
        rule.runOnIdle { nav.navigate(Routes.SUBSCRIPTIONS) }
        rule.waitForTag("sub_add")
        rule.onNodeWithTag("sub_add").performClick()
        rule.waitForTag("sub_name")
        rule.onNodeWithTag("sub_name").performTextInput("Streaming")
        rule.onNodeWithTag("sub_amount").performTextInput("9.99")
        rule.onNodeWithTag("sub_save").performClick()
        rule.waitUntil(10_000) { idle(); runBlocking { container.subscriptionRepository.observeAll().first() }.isNotEmpty() }
        val saved = runBlocking { container.subscriptionRepository.observeAll().first() }.single().subscription
        assertEquals("Streaming", saved.name)
        assertEquals(999L, saved.amountMinor)
        rule.waitForTag("sub_totals")
        rule.waitForText("119.88") // 12 × 9.99 per year
    }
}
