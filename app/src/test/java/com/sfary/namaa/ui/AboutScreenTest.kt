package com.sfary.namaa.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sfary.namaa.BuildConfig
import com.sfary.namaa.ui.about.AboutScreen
import com.sfary.namaa.ui.theme.NamaaTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** AT-022 / AT-023: About shows the fixed identity and the real build version. */
@RunWith(AndroidJUnit4::class)
class AboutScreenTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private fun show() = rule.setContent { NamaaTheme { AboutScreen(onBack = {}) } }

    @Test fun showsIdentityInEnglish() {
        show()
        rule.onNodeWithText("Tadbeer Life | تدبير حياتي").assertIsDisplayed()
        rule.onNodeWithText("Personal Life Center").assertIsDisplayed()
        rule.onNodeWithText("Organize Your Life. Manage Your Future.").assertIsDisplayed()
        rule.onNodeWithText("Mohammed Ali Hamad").performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("2026").performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("© 2026 Mohammed Ali Hamad. All rights reserved.").performScrollTo().assertIsDisplayed()
        // Published under a personal developer account: no company is named anywhere on the screen.
        rule.onAllNodesWithText("Sfary", substring = true).assertCountEquals(0)
        rule.onAllNodesWithTag("about_company").assertCountEquals(0)
    }

    @Test fun versionComesFromBuildConfig() {
        show()
        // Debug builds append "-debug" to the version name; the base version is 1.0.0.
        assertEquals(true, BuildConfig.VERSION_NAME.startsWith("1.0.0"))
        assertEquals(1, BuildConfig.VERSION_CODE)
        rule.onNodeWithText(BuildConfig.VERSION_NAME).performScrollTo().assertIsDisplayed()
        rule.onNodeWithTag("about_build").performScrollTo().assertIsDisplayed()
        rule.onNodeWithText(BuildConfig.VERSION_CODE.toString()).performScrollTo().assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "ar")
    fun showsIdentityInArabic() {
        show()
        rule.onNodeWithText("مركز الحياة الشخصية").assertIsDisplayed()
        rule.onNodeWithText("نظّم حياتك. أدِر مستقبلك.").assertIsDisplayed()
        rule.onNodeWithText("Mohammed Ali Hamad").performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("© 2026 Mohammed Ali Hamad. جميع الحقوق محفوظة.").performScrollTo().assertIsDisplayed()
    }
}
