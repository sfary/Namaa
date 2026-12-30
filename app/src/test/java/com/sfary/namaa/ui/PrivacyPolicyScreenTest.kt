package com.sfary.namaa.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import android.content.Context
import com.sfary.namaa.R
import com.sfary.namaa.ui.about.AboutScreen
import com.sfary.namaa.ui.about.PrivacyPolicy
import com.sfary.namaa.ui.about.PrivacyPolicyScreen
import com.sfary.namaa.ui.theme.NamaaTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The privacy policy is available offline in the app, in both languages, and reachable from About. */
@RunWith(AndroidJUnit4::class)
class PrivacyPolicyScreenTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private val context: Context get() = ApplicationProvider.getApplicationContext()

    @Test fun showsEverySectionInEnglish() {
        rule.setContent { NamaaTheme { PrivacyPolicyScreen(onBack = {}) } }
        rule.onNodeWithText("Last updated: 30 December 2026").assertIsDisplayed()
        PrivacyPolicy.sections.forEach { (title, _) -> rule.onNodeWithText(context.getString(title)).performScrollTo().assertIsDisplayed() }
        rule.onNodeWithText("Contact").performScrollTo().assertIsDisplayed()
        rule.onNodeWithTag("privacy_url").performScrollTo().assertIsDisplayed().assertTextEquals("https://sfary.github.io/Namaa/privacy-policy/")
    }

    @Test fun policyNamesTheDeveloperAndStatesNoDataCollection() {
        val all = PrivacyPolicy.sections.joinToString("\n") { (t, b) -> context.getString(t) + "\n" + context.getString(b) }
        assertTrue(all.contains("Mohammed Ali Hamad"))
        assertTrue(all.contains("independent developer"))
        assertTrue(!all.contains("Sfary Technology"))
        assertTrue(all.contains("Tadbeer Life"))
        assertTrue(all.contains("does not collect, transmit, sell or share"))
        assertTrue(all.contains("https://github.com/sfary/Namaa/issues"))
    }

    @Test
    @Config(qualifiers = "ar")
    fun showsArabicPolicy() {
        rule.setContent { NamaaTheme { PrivacyPolicyScreen(onBack = {}) } }
        rule.onNodeWithText("آخر تحديث: 30 ديسمبر 2026").assertIsDisplayed()
        rule.onNodeWithText("الخلاصة").performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("التواصل").performScrollTo().assertIsDisplayed()
        assertEquals("سياسة الخصوصية", context.getString(R.string.privacy_policy_title))
    }

    @Test fun aboutLinksToThePolicy() {
        var opened = 0
        rule.setContent { NamaaTheme { AboutScreen(onBack = {}, onOpenPrivacyPolicy = { opened++ }) } }
        rule.onNodeWithTag("about_privacy").performScrollTo().performClick()
        rule.waitForIdle()
        assertEquals(1, opened)
    }
}
