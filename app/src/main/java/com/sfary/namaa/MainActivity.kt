package com.sfary.namaa

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sfary.namaa.core.Formatters
import com.sfary.namaa.data.settings.AppSettings
import com.sfary.namaa.ui.LocalFormatters
import com.sfary.namaa.ui.LocalSettings
import com.sfary.namaa.ui.navigation.NamaaRoot
import com.sfary.namaa.ui.theme.NamaaTheme
import java.util.Currency
import java.util.Locale

class MainActivity : AppCompatActivity() {

    /** Deep link from a notification (namaa://…), consumed once by the navigation root. */
    private var deepLink by androidx.compose.runtime.mutableStateOf<String?>(null)

    private val container get() = (application as NamaaApp).container

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        deepLink = intent?.dataString
        setContent {
            val settings by container.settingsRepository.settings.collectAsStateWithLifecycle(initialValue = null)
            val s = settings ?: return@setContent
            LaunchedEffect(Unit) { initializeDefaults(s) }
            LaunchedEffect(s.secureScreen) {
                if (s.secureScreen) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
            val locale = LocalConfiguration.current.locales[0]
            val formatters = remember(locale, s.digits, s.dateFormat) { Formatters(locale, s) }
            val locked by container.appLock.locked.collectAsStateWithLifecycle()
            var databaseOk by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<Boolean?>(null) }
            LaunchedEffect(Unit) {
                container.appLock.evaluateOnStart()
                databaseOk = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    runCatching { container.database.openHelper.readableDatabase.query("SELECT 1").use { it.moveToFirst() } }.isSuccess
                }
            }
            NamaaTheme(mode = s.theme) {
                CompositionLocalProvider(LocalFormatters provides formatters, LocalSettings provides s) {
                    when (databaseOk) {
                        null -> androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize())
                        false -> com.sfary.namaa.ui.security.DatabaseErrorScreen()
                        true -> androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize()) {
                            NamaaRoot(deepLink = deepLink, onDeepLinkHandled = { deepLink = null })
                            if (locked && s.pinEnabled) com.sfary.namaa.ui.security.LockScreen(s.biometricEnabled)
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        intent.dataString?.let { deepLink = it }
    }

    /** On first launch, pick the primary currency from the device region (user can change it). */
    private suspend fun initializeDefaults(s: AppSettings) {
        if (s.currencyInitialized) return
        val code = runCatching { Currency.getInstance(Locale.getDefault()).currencyCode }.getOrNull() ?: "USD"
        container.settingsRepository.update { it.copy(primaryCurrency = code, currencyInitialized = true) }
    }
}
