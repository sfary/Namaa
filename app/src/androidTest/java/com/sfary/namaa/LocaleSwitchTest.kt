package com.sfary.namaa

import android.view.View
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.hasText
import androidx.core.os.LocaleListCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** AT-014 switch Arabic/English at runtime, AT-015 RTL/LTR layout direction. */
@RunWith(AndroidJUnit4::class)
class LocaleSwitchTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    private fun setLocale(tag: String, expectedHomeLabel: String) {
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag))
        }
        // The activity is recreated and checks the encrypted database before showing content.
        rule.waitUntil(20_000) { rule.onAllNodes(hasText(expectedHomeLabel)).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun direction(): Int {
        var dir = -1
        rule.activityRule.scenario.onActivity { dir = it.window.decorView.layoutDirection }
        return dir
    }

    @Test fun switchingLanguageMirrorsLayout() {
        setLocale("ar", "الرئيسية")
        assertEquals(View.LAYOUT_DIRECTION_RTL, direction())
        rule.onNodeWithText("الرئيسية").assertIsDisplayed()

        setLocale("en", "Home")
        assertEquals(View.LAYOUT_DIRECTION_LTR, direction())
        rule.onNodeWithText("Home").assertIsDisplayed()
    }

    @After fun reset() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.getEmptyLocaleList())
        }
    }
}
