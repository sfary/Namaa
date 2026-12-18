package com.sfary.namaa.vault

import android.view.WindowManager
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sfary.namaa.data.db.entity.DocumentCategory
import com.sfary.namaa.data.db.entity.DocumentEntity
import com.sfary.namaa.testing.TestNamaaApp
import com.sfary.namaa.testing.waitForTag
import com.sfary.namaa.ui.navigation.NamaaRoot
import com.sfary.namaa.ui.navigation.Routes
import com.sfary.namaa.ui.theme.NamaaTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** AT-019 (screen part): a sensitive document blocks screenshots while it is open, and only then. */
@RunWith(AndroidJUnit4::class)
@Config(application = TestNamaaApp::class, qualifiers = "en")
class SensitiveDocumentUiTest {
    @get:Rule val rule = createAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val c get() = ApplicationProvider.getApplicationContext<TestNamaaApp>().testContainer
    private lateinit var nav: NavHostController
    private fun secure() = rule.activity.window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE != 0

    @Test fun sensitiveDocumentSetsFlagSecure() {
        val id = runBlocking { c.vaultRepository.saveDocument(DocumentEntity(title = "ID card", category = DocumentCategory.PERSONAL_ID, isSensitive = true, expiryDate = java.time.LocalDate.now().plusDays(3), createdAt = 0, updatedAt = 0)) }
        val plain = runBlocking { c.vaultRepository.saveDocument(DocumentEntity(title = "Receipt", category = DocumentCategory.RECEIPT, createdAt = 0, updatedAt = 0)) }
        rule.setContent { NamaaTheme { nav = rememberNavController(); NamaaRoot(nav) } }
        rule.runOnIdle { nav.navigate(Routes.documentDetail(plain)) }
        rule.waitForTag("add_attachment")
        assertEquals(false, secure())
        rule.runOnIdle { nav.navigate(Routes.documentDetail(id)) }
        rule.waitForTag("doc_expiry")
        assertEquals(true, secure())
        rule.runOnIdle { nav.popBackStack() }
        rule.waitForTag("add_attachment")
        assertEquals(false, secure())
    }
}
