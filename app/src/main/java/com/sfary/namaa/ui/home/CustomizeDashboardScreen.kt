package com.sfary.namaa.ui.home

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.sfary.namaa.R
import com.sfary.namaa.data.settings.DashboardCard
import com.sfary.namaa.ui.appContainer
import com.sfary.namaa.ui.components.NamaaTopBar
import com.sfary.namaa.ui.components.SectionCard
import com.sfary.namaa.ui.components.ThinDivider
import com.sfary.namaa.ui.theme.Spacing
import kotlinx.coroutines.launch

@Composable
fun dashboardCardLabel(c: DashboardCard) = stringResource(
    when (c) {
        DashboardCard.FINANCE -> R.string.card_finance; DashboardCard.GOALS -> R.string.card_goals; DashboardCard.TASKS -> R.string.card_tasks
        DashboardCard.APPOINTMENTS -> R.string.card_appointments; DashboardCard.BILLS -> R.string.card_bills; DashboardCard.PROJECTS -> R.string.card_projects
        DashboardCard.DOCUMENTS -> R.string.card_documents; DashboardCard.HABITS -> R.string.card_habits
        DashboardCard.ADHKAR -> R.string.module_adhkar; DashboardCard.MEDICATIONS -> R.string.module_medications
        DashboardCard.SUBSCRIPTIONS -> R.string.module_subscriptions; DashboardCard.FAMILY -> R.string.module_family; DashboardCard.HOUSEHOLD -> R.string.module_household
    },
)

@Composable
fun CustomizeDashboardScreen(nav: NavController) {
    val repo = appContainer().settingsRepository
    val settings by repo.settings.collectAsStateWithLifecycle(null)
    val scope = rememberCoroutineScope()
    val s = settings ?: return
    Scaffold(topBar = { NamaaTopBar(stringResource(R.string.home_customize), onBack = { nav.popBackStack() }) }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(Spacing.lg)) {
            Text(stringResource(R.string.home_customize_hint), color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = Spacing.md))
            SectionCard {
                s.dashboardCards.forEachIndexed { i, card ->
                    if (i > 0) ThinDivider()
                    androidx.compose.foundation.layout.Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(dashboardCardLabel(card), Modifier.weight(1f))
                        IconButton(enabled = i > 0, onClick = { scope.launch { repo.update { it.copy(dashboardCards = it.dashboardCards.toMutableList().apply { add(i - 1, removeAt(i)) }) } } }) {
                            Icon(Icons.Filled.KeyboardArrowUp, stringResource(R.string.home_move_up))
                        }
                        IconButton(enabled = i < s.dashboardCards.lastIndex, onClick = { scope.launch { repo.update { it.copy(dashboardCards = it.dashboardCards.toMutableList().apply { add(i + 1, removeAt(i)) }) } } }) {
                            Icon(Icons.Filled.KeyboardArrowDown, stringResource(R.string.home_move_down))
                        }
                        Switch(checked = card !in s.hiddenDashboardCards, modifier = Modifier.testTag("toggle_$card"),
                            onCheckedChange = { on -> scope.launch { repo.update { it.copy(hiddenDashboardCards = if (on) it.hiddenDashboardCards - card else it.hiddenDashboardCards + card) } } })
                    }
                }
            }
        }
    }
}
