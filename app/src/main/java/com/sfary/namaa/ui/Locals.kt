package com.sfary.namaa.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sfary.namaa.AppContainer
import com.sfary.namaa.NamaaApp
import com.sfary.namaa.core.Formatters
import com.sfary.namaa.data.settings.AppSettings
import java.util.Locale

val LocalFormatters = staticCompositionLocalOf { Formatters(Locale.ENGLISH, AppSettings()) }
val LocalSettings = staticCompositionLocalOf { AppSettings() }

@Composable
fun appContainer(): AppContainer = (LocalContext.current.applicationContext as NamaaApp).container

/** Creates (or reuses) a ViewModel built from the app container. */
@Composable
inline fun <reified VM : ViewModel> containerViewModel(key: String? = null, crossinline create: (AppContainer) -> VM): VM {
    val container = appContainer()
    return viewModel(key = key) { create(container) }
}
