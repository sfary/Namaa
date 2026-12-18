package com.sfary.namaa

import android.content.pm.PackageManager
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** AT-001 install & launch, AT-002/AT-024 no network capability. */
@RunWith(AndroidJUnit4::class)
class LaunchAndPrivacyTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    @Test fun appLaunchesToMainNavigation() {
        rule.waitForIdle()
        rule.onNodeWithTag("nav_HOME").assertIsDisplayed()
        rule.onNodeWithTag("nav_MORE").assertIsDisplayed()
    }

    @Test fun installedPackageHasNoInternetPermission() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val info = ctx.packageManager.getPackageInfo(ctx.packageName, PackageManager.GET_PERMISSIONS)
        val granted = info.requestedPermissions?.toList().orEmpty()
        assertFalse("android.permission.INTERNET" in granted)
        assertFalse(ctx.checkSelfPermission(android.Manifest.permission.INTERNET) == PackageManager.PERMISSION_GRANTED)
    }
}
