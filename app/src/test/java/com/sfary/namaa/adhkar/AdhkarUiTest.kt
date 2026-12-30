package com.sfary.namaa.adhkar

import android.os.Looper
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sfary.namaa.testing.TestNamaaApp
import com.sfary.namaa.testing.waitForTag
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

/** The counter screen: tap to count, the completion screen, Continue and Start over. */
@RunWith(AndroidJUnit4::class)
@Config(application = TestNamaaApp::class, qualifiers = "ar")
class AdhkarUiTest {
    @get:Rule val rule = createAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val container get() = ApplicationProvider.getApplicationContext<TestNamaaApp>().testContainer
    private lateinit var nav: NavHostController
    private fun idle() { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(200)); rule.waitForIdle() }
    private fun count() = runBlocking { container.adhkarRepository.observeCounter().first().state.count }

    private fun open(route: String) {
        rule.setContent { NamaaTheme { nav = rememberNavController(); NamaaRoot(nav) } }
        rule.runOnIdle { nav.navigate(route) }
    }

    private fun tap(times: Int) {
        val start = count()
        repeat(times) { rule.onNodeWithTag("counter_tap_area").performClick(); idle() }
        rule.waitUntil(10_000) { idle(); count() == start + times }
    }

    @Test fun reachingTheTargetShowsCompletionAndContinueKeepsCounting() {
        open(Routes.ADHKAR_COUNTER)
        rule.waitForTag("counter_target_10")
        rule.onNodeWithTag("counter_target_10").performClick()
        rule.waitUntil(10_000) { idle(); runBlocking { container.adhkarRepository.observeCounter().first().state.target } == 10 }
        tap(10)
        rule.waitForTag("counter_done")
        rule.onNodeWithTag("counter_continue").performClick()
        rule.waitUntil(10_000) { idle(); runBlocking { container.adhkarRepository.observeCounter().first().state.continued } }
        tap(1)
        assertEquals(11, count())
        assertEquals(11, runBlocking { container.adhkarRepository.observeCounter().first().todayCount })
    }

    @Test fun startOverFromTheCompletionScreenResetsTheRound() {
        open(Routes.ADHKAR_COUNTER)
        rule.waitForTag("counter_target_10")
        rule.onNodeWithTag("counter_target_10").performClick()
        rule.waitUntil(10_000) { idle(); runBlocking { container.adhkarRepository.observeCounter().first().state.target } == 10 }
        tap(10)
        rule.waitForTag("counter_done")
        rule.onNodeWithTag("counter_restart").performClick()
        rule.waitUntil(10_000) { idle(); count() == 0 }
        rule.waitForTag("counter_count")
    }

    @Test fun tappingAMorningCardCountsIt() {
        open(Routes.adhkarSession(AdhkarSessionKind.MORNING))
        rule.waitForTag("adhkar_item_kursi")
        rule.onNodeWithTag("adhkar_item_kursi").performClick()
        rule.waitUntil(10_000) { idle(); runBlocking { container.adhkarRepository.session(AdhkarSessionKind.MORNING) }.items.first { it.item.key == "kursi" }.count == 1 }
    }
}
