package com.sfary.namaa

import android.view.View
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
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

    private fun setLocale(tag: String) {
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag))
        }
        rule.waitForIdle()
        Thread.sleep(1500) // activity recreation
        rule.waitForIdle()
    }

    private fun direction(): Int {
        var dir = -1
        rule.activityRule.scenario.onActivity { dir = it.window.decorView.layoutDirection }
        return dir
    }

    @Test fun switchingLanguageMirrorsLayout() {
        setLocale("ar")
        assertEquals(View.LAYOUT_DIRECTION_RTL, direction())
        rule.onNodeWithText("الرئيسية").assertIsDisplayed()

        setLocale("en")
        assertEquals(View.LAYOUT_DIRECTION_LTR, direction())
        rule.onNodeWithText("Home").assertIsDisplayed()
    }

    @After fun reset() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.getEmptyLocaleList())
        }
    }
}
