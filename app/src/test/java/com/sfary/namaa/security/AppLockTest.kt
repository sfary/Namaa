package com.sfary.namaa.security

import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sfary.namaa.MainActivity
import com.sfary.namaa.backup.ExportKind
import com.sfary.namaa.data.db.entity.AccountEntity
import com.sfary.namaa.data.db.entity.AccountType
import com.sfary.namaa.data.db.entity.TxType
import com.sfary.namaa.data.repo.TransactionInput
import com.sfary.namaa.domain.security.PinHasher
import com.sfary.namaa.testing.TestNamaaApp
import com.sfary.namaa.testing.waitForTag
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.File
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.zip.ZipFile

/** AT-019: PIN lock, lockout, auto-lock; exports. */
@RunWith(AndroidJUnit4::class)
@Config(application = TestNamaaApp::class, qualifiers = "en")
class AppLockTest {
    private val app = ApplicationProvider.getApplicationContext<TestNamaaApp>()
    private val c = app.testContainer

    @Test fun pinLockoutAndAutoLock() = runBlocking {
        val start = Instant.parse("2026-12-18T10:00:00Z")
        c.time.clock = Clock.fixed(start, ZoneOffset.UTC)
        val lock = c.appLock
        lock.setPin("2468")
        val stored = c.settingsRepository.current().pinHash!!
        assertFalse(stored.contains("2468"))
        assertTrue(PinHasher.verify("2468", stored))
        assertTrue(c.settingsRepository.current().secureScreen) // screenshots blocked once a PIN exists
        assertFalse(lock.locked.value)

        lock.lockNow()
        repeat(5) { assertFalse(lock.tryPin("0000")) }
        assertTrue(lock.remainingLockoutMs() > 0)
        assertFalse("correct PIN ignored during lockout", lock.tryPin("2468"))
        assertTrue(lock.locked.value)
        c.time.clock = Clock.fixed(start.plusSeconds(31), ZoneOffset.UTC)
        assertTrue(lock.tryPin("2468"))
        assertFalse(lock.locked.value)

        c.settingsRepository.update { it.copy(autoLockSeconds = 60) }
        lock.onBackground()
        c.time.clock = Clock.fixed(start.plusSeconds(31 + 30), ZoneOffset.UTC)
        lock.onForeground()
        assertFalse("30 s < 60 s auto-lock", lock.locked.value)
        lock.onBackground()
        c.time.clock = Clock.fixed(start.plusSeconds(31 + 30 + 61), ZoneOffset.UTC)
        lock.onForeground()
        assertTrue(lock.locked.value)

        lock.removePin()
        assertFalse(lock.locked.value)
        assertEquals(null, c.settingsRepository.current().pinHash)
    }

    @Test fun exportsAreReadable() = runBlocking {
        val acc = c.financeRepository.saveAccount(AccountEntity(name = "محفظة", type = AccountType.CASH, currency = "SAR", createdAt = 0, updatedAt = 0))
        c.financeRepository.saveTransaction(TransactionInput(type = TxType.EXPENSE, amountMinor = 1_250, accountId = acc, date = LocalDate.of(2026, 12, 1), description = "قهوة, صباحية"))
        c.notesRepository.create("Idea", "# Heading\ntext")
        val csv = File(app.filesDir, "t.csv").apply { createNewFile() }
        assertEquals(1, c.exporter.export(ExportKind.TRANSACTIONS, android.net.Uri.fromFile(csv)) { _, _ -> "" })
        val text = csv.readText(Charsets.UTF_8)
        assertTrue(text.startsWith("\uFEFFdate,type,amount,currency"))
        assertTrue(text.contains("2026-12-01,EXPENSE,12.50,SAR,محفظة"))
        assertTrue(text.contains("\"قهوة, صباحية\""))
        val zip = File(app.filesDir, "n.zip").apply { createNewFile() }
        assertEquals(1, c.exporter.export(ExportKind.NOTES, android.net.Uri.fromFile(zip)) { _, _ -> "" })
        ZipFile(zip).use { z -> assertEquals(listOf("Idea.md"), z.entries().toList().map { it.name }) }
    }
}

/** The lock screen covers the app at launch when a PIN is set and disappears after the right PIN. */
@RunWith(AndroidJUnit4::class)
@Config(application = TestNamaaApp::class, qualifiers = "en")
class LockScreenUiTest {
    init {
        val c = ApplicationProvider.getApplicationContext<TestNamaaApp>().testContainer
        runBlocking { c.settingsRepository.update { it.copy(pinHash = PinHasher.hash("1357", iterations = 1_000), currencyInitialized = true) } }
    }

    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    @Test fun rightPinUnlocks() {
        rule.waitForTag("lock_screen", 10_000)
        listOf('1', '3', '5', '7').forEach { rule.onNodeWithTag("pin_$it").performClick() }
        rule.waitUntil(10_000) {
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(Duration.ofMillis(50))
            rule.onAllNodes(androidx.compose.ui.test.hasTestTag("lock_screen")).fetchSemanticsNodes().isEmpty()
        }
        rule.waitForTag("nav_HOME")
    }
}
