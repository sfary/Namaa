package com.sfary.namaa.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sfary.namaa.ui.navigation.NamaaRoot
import com.sfary.namaa.ui.theme.NamaaTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** AT-014 / AT-015 on the JVM: Arabic resources render right-to-left, English left-to-right. */
@RunWith(AndroidJUnit4::class)
class LayoutDirectionTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private fun render(): LayoutDirection {
        var direction: LayoutDirection? = null
        rule.setContent {
            direction = LocalLayoutDirection.current
            NamaaTheme { NamaaRoot() }
        }
        rule.waitForIdle()
        return direction!!
    }

    @Test
    @Config(qualifiers = "ar")
    fun arabicIsRightToLeft() {
        assertEquals(LayoutDirection.Rtl, render())
        rule.onNodeWithText("الرئيسية").assertIsDisplayed()
        rule.onNodeWithText("المالية").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en")
    fun englishIsLeftToRight() {
        assertEquals(LayoutDirection.Ltr, render())
        rule.onNodeWithText("Home").assertIsDisplayed()
        rule.onNodeWithText("Finance").assertIsDisplayed()
    }
}
