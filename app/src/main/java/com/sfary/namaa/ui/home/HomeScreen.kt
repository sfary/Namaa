package com.sfary.namaa.ui.home

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Notes
import androidx.compose.material.icons.filled.AddTask
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.sfary.namaa.R
import com.sfary.namaa.data.db.entity.TxType
import com.sfary.namaa.data.repo.percent
import com.sfary.namaa.data.settings.DashboardCard
import com.sfary.namaa.domain.finance.IncomeExpense
import com.sfary.namaa.ui.LocalFormatters
import com.sfary.namaa.ui.LocalSettings
import com.sfary.namaa.ui.appContainer
import com.sfary.namaa.ui.calendar.AgendaRow
import com.sfary.namaa.ui.components.LabeledValue
import com.sfary.namaa.ui.components.ProgressRow
import com.sfary.namaa.ui.components.SectionCard
import com.sfary.namaa.ui.components.StatTile
import com.sfary.namaa.ui.components.negativeColor
import com.sfary.namaa.ui.components.positiveColor
import com.sfary.namaa.ui.containerViewModel
import com.sfary.namaa.ui.finance.UpcomingRow
import com.sfary.namaa.ui.navigation.Routes
import com.sfary.namaa.ui.planner.TaskRowItem
import com.sfary.namaa.ui.theme.Spacing
import com.sfary.namaa.ui.vault.expiryLabel
import java.time.LocalTime

@Composable
fun HomeScreen(nav: NavController) {
    val vm = containerViewModel { DashboardViewModel(it) }
    val state by vm.state.collectAsStateWithLifecycle()
    val settings = LocalSettings.current
    val f = LocalFormatters.current
    Scaffold(topBar = {
        com.sfary.namaa.ui.components.NamaaTopBar(stringResource(R.string.app_name)) {
            IconButton(onClick = { nav.navigate(Routes.HOME_CUSTOMIZE) }) { Icon(Icons.Filled.Tune, stringResource(R.string.home_customize)) }
            IconButton(onClick = { nav.navigate(Routes.SETTINGS) }) { Icon(Icons.Filled.Settings, stringResource(R.string.module_settings)) }
        }
    }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            val today = appContainer().time.today()
            val hour = LocalTime.now().hour
            Text(stringResource(when { hour < 12 -> R.string.home_greeting_morning; hour < 18 -> R.string.home_greeting_afternoon; else -> R.string.home_greeting_evening }),
                style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(f.longDate(today), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, modifier = Modifier.testTag("home_date"))
            QuickActions(nav)
            val s = state ?: return@Column
            settings.dashboardCards.filter { it !in settings.hiddenDashboardCards }.forEach { card ->
                when (card) {
                    DashboardCard.FINANCE -> FinanceCard(s, settings.primaryCurrency, nav)
                    DashboardCard.GOALS -> SectionCard(title = stringResource(R.string.card_goals), onClick = { nav.navigate(Routes.GOALS) }, modifier = Modifier.testTag("card_goals")) {
                        if (s.goals.isEmpty()) Text(stringResource(R.string.home_no_goals), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        s.goals.take(3).forEach { g ->
                            Text(g.goal.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            ProgressRow(g.percent(), label = f.percent(g.percent())); Spacer(Modifier.height(Spacing.sm))
                        }
                        if (s.goals.size > 3) Text(stringResource(R.string.home_more_count, s.goals.size - 3), style = MaterialTheme.typography.labelMedium)
                    }
                    DashboardCard.TASKS -> SectionCard(title = stringResource(R.string.card_tasks), onClick = { nav.navigate(Routes.PLANNER) }, modifier = Modifier.testTag("card_tasks")) {
                        val overdue = s.tasksToday.count { it.task.dueDate?.isBefore(s.today) == true }
                        if (overdue > 0) Text(stringResource(R.string.home_overdue_count, overdue), color = negativeColor(), style = MaterialTheme.typography.labelLarge)
                        if (s.tasksToday.isEmpty()) Text(stringResource(R.string.home_no_tasks), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        s.tasksToday.take(5).forEach { t -> TaskRowItem(t, s.today, onToggle = { vm.toggleTask(t.task.id) }, onOpen = { nav.navigate(Routes.taskEditor(t.task.id)) }) }
                        if (s.tasksToday.size > 5) Text(stringResource(R.string.home_more_count, s.tasksToday.size - 5), style = MaterialTheme.typography.labelMedium)
                    }
                    DashboardCard.APPOINTMENTS -> SectionCard(title = stringResource(R.string.card_appointments), onClick = { nav.navigate(Routes.CALENDAR) }, modifier = Modifier.testTag("card_appointments")) {
                        if (s.appointments.isEmpty()) Text(stringResource(R.string.home_no_appointments), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        s.appointments.take(4).forEach { a -> Text(f.shortDay(a.date), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary); AgendaRow(a) { nav.navigate(Routes.eventEditor(a.refId, null)) } }
                    }
                    DashboardCard.BILLS -> SectionCard(title = stringResource(R.string.card_bills), onClick = { nav.navigate(Routes.RECURRING) }, modifier = Modifier.testTag("card_bills")) {
                        if (s.bills.isEmpty() && s.debtsDue.isEmpty()) Text(stringResource(R.string.home_no_bills), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        s.bills.take(4).forEach { b -> UpcomingRow(b, s.today) { vm.markPaid(b.item.id) } }
                        s.debtsDue.take(3).forEach { d -> AgendaRow(d) { nav.navigate(Routes.debtDetail(d.refId)) } }
                    }
                    DashboardCard.PROJECTS -> SectionCard(title = stringResource(R.string.card_projects), onClick = { nav.navigate(Routes.PROJECTS) }, modifier = Modifier.testTag("card_projects")) {
                        if (s.projects.isEmpty()) Text(stringResource(R.string.home_no_projects), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        s.projects.take(3).forEach { p -> Text(p.project.name, maxLines = 1); ProgressRow(p.percent(), label = f.percent(p.percent())); Spacer(Modifier.height(Spacing.sm)) }
                    }
                    DashboardCard.DOCUMENTS -> SectionCard(title = stringResource(R.string.card_documents), onClick = { nav.navigate(Routes.DOCUMENTS) }, modifier = Modifier.testTag("card_documents")) {
                        if (s.documents.isEmpty()) Text(stringResource(R.string.home_no_documents), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        s.documents.take(4).forEach { d ->
                            LabeledValue(d.document.title, expiryLabel(d.document.expiryDate, s.today) ?: "", valueColor = if (d.document.expiryDate?.isBefore(s.today) == true) negativeColor() else MaterialTheme.colorScheme.onSurface)
                        }
                    }
                    DashboardCard.HABITS -> SectionCard(title = stringResource(R.string.card_habits), onClick = { nav.navigate(Routes.PLANNER) }, modifier = Modifier.testTag("card_habits")) {
                        if (s.habits.isEmpty()) Text(stringResource(R.string.home_no_habits), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        s.habits.take(5).forEach { h ->
                            val n = s.habitToday.firstOrNull { it.habitId == h.id }?.checkIns ?: 0
                            Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                                Text(h.title, Modifier.weight(1f), maxLines = 1)
                                TextButton(onClick = { vm.checkIn(h.id) }) { Text("✓ " + f.number(n.toLong())) }
                            }
                        }
                    }
                    DashboardCard.ADHKAR -> AdhkarCard(nav)
                    DashboardCard.MEDICATIONS -> MedicationsCard(nav)
                    DashboardCard.SUBSCRIPTIONS -> SubscriptionsCard(nav)
                    DashboardCard.FAMILY -> FamilyCard(nav)
                    DashboardCard.HOUSEHOLD -> HouseholdCard(nav)
                }
            }
            Spacer(Modifier.height(Spacing.xl))
        }
    }
}

@Composable
private fun QuickActions(nav: NavController) {
    Row(Modifier.horizontalScroll(rememberScrollState()).testTag("quick_actions"), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        AssistChip(onClick = { nav.navigate(Routes.transactionEditor(0, TxType.EXPENSE)) }, label = { Text(stringResource(R.string.qa_expense)) }, leadingIcon = { Icon(Icons.Filled.ArrowUpward, null) })
        AssistChip(onClick = { nav.navigate(Routes.transactionEditor(0, TxType.INCOME)) }, label = { Text(stringResource(R.string.qa_income)) }, leadingIcon = { Icon(Icons.Filled.ArrowDownward, null) })
        AssistChip(onClick = { nav.navigate(Routes.transactionEditor(0, TxType.TRANSFER)) }, label = { Text(stringResource(R.string.qa_transfer)) }, leadingIcon = { Icon(Icons.AutoMirrored.Filled.CompareArrows, null) })
        AssistChip(onClick = { nav.navigate(Routes.taskEditor(0, due = java.time.LocalDate.now())) }, label = { Text(stringResource(R.string.qa_task)) }, leadingIcon = { Icon(Icons.Filled.AddTask, null) })
        AssistChip(onClick = { nav.navigate(Routes.noteEditor(0)) }, label = { Text(stringResource(R.string.qa_note)) }, leadingIcon = { Icon(Icons.AutoMirrored.Filled.Notes, null) })
        AssistChip(onClick = { nav.navigate(Routes.eventEditor(0, null)) }, label = { Text(stringResource(R.string.qa_event)) }, leadingIcon = { Icon(Icons.Filled.Event, null) })
    }
}

@Composable
private fun FinanceCard(s: DashboardState, primary: String, nav: NavController) {
    val f = LocalFormatters.current
    SectionCard(title = stringResource(R.string.card_finance), onClick = { nav.navigate(Routes.FINANCE) }, modifier = Modifier.testTag("card_finance")) {
        if (s.accounts.isEmpty()) { Text(stringResource(R.string.home_no_accounts), color = MaterialTheme.colorScheme.onSurfaceVariant); return@SectionCard }
        val currencies = (listOf(primary).filter { it in s.balances } + s.balances.keys + s.monthTotals.map { it.currency }).distinct()
        currencies.forEach { cur ->
            val t = s.monthTotals.firstOrNull { it.currency == cur }.let { IncomeExpense(it?.income ?: 0, it?.expense ?: 0) }
            Text(cur, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                StatTile(stringResource(R.string.home_balance), f.money(s.balances[cur] ?: 0, cur), Modifier.weight(1f).testTag("dash_balance_$cur"))
                StatTile(stringResource(R.string.home_month_savings), f.money(t.net, cur, signed = true), Modifier.weight(1f).testTag("dash_savings_$cur"), if (t.net < 0) negativeColor() else positiveColor())
            }
            Spacer(Modifier.height(Spacing.xs))
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                StatTile(stringResource(R.string.home_month_income), f.money(t.income, cur), Modifier.weight(1f).testTag("dash_income_$cur"), positiveColor())
                StatTile(stringResource(R.string.home_month_expense), f.money(t.expense, cur), Modifier.weight(1f).testTag("dash_expense_$cur"), negativeColor())
            }
            Spacer(Modifier.height(Spacing.sm))
        }
    }
}

