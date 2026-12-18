package com.sfary.namaa.planner

import android.os.Looper
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sfary.namaa.testing.TestNamaaApp
import com.sfary.namaa.ui.navigation.NamaaRoot
import com.sfary.namaa.ui.navigation.Routes
import com.sfary.namaa.ui.theme.NamaaTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration

@RunWith(AndroidJUnit4::class)
@Config(application = TestNamaaApp::class, qualifiers = "en")
class PlannerUiTest {
    @get:Rule val rule = createAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val container get() = ApplicationProvider.getApplicationContext<TestNamaaApp>().testContainer
    private lateinit var nav: NavHostController
    private fun idle() { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(500)); rule.waitForIdle() }

    @Test fun quickAddAndCompleteTask() {
        rule.setContent { NamaaTheme { nav = rememberNavController(); NamaaRoot(nav) } }
        rule.runOnIdle { nav.navigate(Routes.PLANNER) }
        idle()
        rule.onNodeWithTag("quick_add").performTextInput("Call the bank")
        rule.onNodeWithTag("quick_add").performImeAction()
        idle()
        rule.waitUntil(5000) { runBlocking { container.planningRepository.observeTasksFor().first() }.isNotEmpty() }
        val t = runBlocking { container.planningRepository.observeTasksFor().first() }.single()
        // Room notifies the list on a background thread; let the main looper deliver the update.
        rule.waitUntil(5000) { idle(); rule.onAllNodesWithText("Call the bank").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText("Call the bank").assertIsDisplayed()
        rule.onNodeWithTag("task_check_${t.task.id}").performClick()
        idle()
        rule.waitUntil(5000) { runBlocking { container.planningRepository.task(t.task.id)!!.isDone } }
    }
}
