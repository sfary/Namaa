package com.sfary.namaa.ui.home

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.navigation.NavController
import com.sfary.namaa.R
import com.sfary.namaa.ui.LocalFormatters
import com.sfary.namaa.ui.appContainer
import com.sfary.namaa.ui.components.EmptyState
import com.sfary.namaa.ui.components.NamaaTopBar
import com.sfary.namaa.ui.theme.Spacing

@Composable
fun HomeScreen(nav: NavController) {
    val f = LocalFormatters.current
    val today = appContainer().time.today()
    Scaffold(topBar = { NamaaTopBar(stringResource(R.string.app_name)) }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(Spacing.lg)) {
            Text(f.longDate(today), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            Text(stringResource(R.string.app_tagline), color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(Spacing.lg))
            EmptyState(Icons.Filled.Dashboard, stringResource(R.string.module_pending_title), stringResource(R.string.module_pending_body, 7))
        }
    }
}
