package com.sfary.namaa

import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** AT-002 / AT-024: Namaa cannot reach the network and does not use cloud backup. */
@RunWith(AndroidJUnit4::class)
class PrivacyManifestTest {
    private val context = ApplicationProvider.getApplicationContext<android.app.Application>()

    @Test fun mergedManifestDoesNotRequestInternet() {
        val info = context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
        val perms = info.requestedPermissions?.toList().orEmpty()
        assertFalse("INTERNET must not be requested: $perms", "android.permission.INTERNET" in perms)
        assertFalse("ACCESS_NETWORK_STATE must not be requested", "android.permission.ACCESS_NETWORK_STATE" in perms)
    }

    @Test fun cloudBackupDisabled() {
        val app = context.packageManager.getApplicationInfo(context.packageName, 0)
        assertFalse(app.flags and android.content.pm.ApplicationInfo.FLAG_ALLOW_BACKUP != 0)
    }

    @Test fun sourceManifestHasNoNetworkPermission() {
        val manifest = File("src/main/AndroidManifest.xml").readText()
        assertFalse(manifest.contains("android.permission.INTERNET\""))
        assertNotNull(Regex("allowBackup=\"false\"").find(manifest))
    }

    @Test fun noAnalyticsOrCloudLibrariesOnClasspath() {
        listOf(
            "com.google.firebase.FirebaseApp", "com.google.android.gms.common.GoogleApiAvailability",
            "com.google.firebase.analytics.FirebaseAnalytics", "okhttp3.OkHttpClient", "retrofit2.Retrofit",
            "com.google.ai.client.generativeai.GenerativeModel",
        ).forEach { name ->
            val present = runCatching { Class.forName(name) }.isSuccess
            assertFalse("Unexpected network/cloud library on classpath: $name", present)
        }
    }
}
