package com.sfary.namaa.testing

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import com.sfary.namaa.core.Formatters
import com.sfary.namaa.ui.LocalFormatters
import com.sfary.namaa.ui.LocalSettings
import com.sfary.namaa.ui.appContainer
import com.sfary.namaa.ui.navigation.NamaaRoot
import com.sfary.namaa.ui.theme.NamaaTheme

/** The app's navigation root with saved settings provided, as MainActivity does. */
@Composable
fun TestRoot(nav: NavHostController = rememberNavController()) {
    val settings by appContainer().settingsRepository.settings.collectAsStateWithLifecycle(initialValue = null)
    val s = settings ?: return
    val formatters = Formatters(LocalConfiguration.current.locales[0], s)
    NamaaTheme(s.theme) {
        CompositionLocalProvider(LocalSettings provides s, LocalFormatters provides formatters) { NamaaRoot(nav) }
    }
}
