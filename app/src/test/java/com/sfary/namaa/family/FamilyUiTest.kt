package com.sfary.namaa.family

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
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration

@RunWith(AndroidJUnit4::class)
@Config(application = TestNamaaApp::class, qualifiers = "ar")
class FamilyUiTest {
    @get:Rule val rule = createAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val container get() = ApplicationProvider.getApplicationContext<TestNamaaApp>().testContainer
    private lateinit var nav: NavHostController
    private fun idle() { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(200)); rule.waitForIdle() }

    @Test fun addAFamilyMember() {
        rule.setContent { NamaaTheme { nav = rememberNavController(); NamaaRoot(nav) } }
        rule.runOnIdle { nav.navigate(Routes.FAMILY) }
        rule.waitForTag("member_add")
        rule.onNodeWithTag("member_add").performClick()
        rule.waitForTag("member_name")
        rule.onNodeWithTag("member_name").performTextInput("سارة")
        rule.onNodeWithTag("member_save").performClick()
        rule.waitUntil(10_000) { idle(); runBlocking { container.familyRepository.observeMembers().first() }.isNotEmpty() }
        rule.waitForText("سارة")
    }
}
