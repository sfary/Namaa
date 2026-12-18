package com.sfary.namaa.ui.more

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Construction
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavController
import com.sfary.namaa.R
import com.sfary.namaa.ui.components.EmptyState
import com.sfary.namaa.ui.components.NamaaTopBar
import com.sfary.namaa.ui.components.SectionCard
import com.sfary.namaa.ui.components.SettingsRow
import com.sfary.namaa.ui.components.ThinDivider
import com.sfary.namaa.ui.navigation.Module
import com.sfary.namaa.ui.navigation.Routes
import com.sfary.namaa.ui.theme.Spacing

@Composable
fun MoreScreen(nav: NavController) {
    Scaffold(topBar = { NamaaTopBar(stringResource(R.string.nav_more)) }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(Spacing.lg)) {
            SectionCard {
                Module.entries.forEachIndexed { i, m ->
                    if (i > 0) ThinDivider()
                    SettingsRow(
                        title = stringResource(m.title),
                        icon = m.icon,
                        onClick = { nav.navigate(m.route ?: Routes.pending(m)) },
                        trailing = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                    )
                }
            }
            SectionCard(Modifier.padding(top = Spacing.lg)) {
                SettingsRow(stringResource(R.string.module_settings), icon = Icons.Filled.Settings, onClick = { nav.navigate(Routes.SETTINGS) })
                ThinDivider()
                SettingsRow(
                    stringResource(R.string.module_about), icon = Icons.Filled.Info, onClick = { nav.navigate(Routes.ABOUT) },
                )
            }
        }
    }
}

/** Honest placeholder for modules that are scheduled for a later development phase. */
@Composable
fun PendingModuleScreen(@StringRes title: Int, phase: Int, onBack: (() -> Unit)?) {
    Scaffold(topBar = { NamaaTopBar(stringResource(title), onBack = onBack) }) { padding ->
        EmptyState(
            icon = Icons.Filled.Construction,
            title = stringResource(R.string.module_pending_title),
            body = stringResource(R.string.module_pending_body, phase),
            modifier = Modifier.padding(padding).testTag("pending_module"),
        )
    }
}
