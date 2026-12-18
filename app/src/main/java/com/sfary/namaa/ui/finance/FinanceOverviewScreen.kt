package com.sfary.namaa.ui.finance

import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavController
import com.sfary.namaa.R
import com.sfary.namaa.core.TimeProvider
import com.sfary.namaa.data.db.dao.AccountWithBalance
import com.sfary.namaa.data.db.dao.BudgetWithActual
import com.sfary.namaa.data.db.dao.CurrencyAmount
import com.sfary.namaa.data.db.dao.CurrencyTotals
import com.sfary.namaa.data.db.dao.ScheduledRow
import com.sfary.namaa.data.db.entity.DebtDirection
import com.sfary.namaa.data.db.entity.TxType
import com.sfary.namaa.data.repo.FinanceRepository
import com.sfary.namaa.domain.finance.BudgetLevel
import com.sfary.namaa.domain.finance.BudgetStatus
import com.sfary.namaa.domain.finance.IncomeExpense
import com.sfary.namaa.domain.time.Periods
import com.sfary.namaa.ui.LocalFormatters
import com.sfary.namaa.ui.LocalSettings
import com.sfary.namaa.ui.components.EmptyState
import com.sfary.namaa.ui.components.NamaaTopBar
import com.sfary.namaa.ui.components.ProgressRow
import com.sfary.namaa.ui.components.SectionCard
import com.sfary.namaa.ui.components.SettingsRow
import com.sfary.namaa.ui.components.StatTile
import com.sfary.namaa.ui.components.ThinDivider
import com.sfary.namaa.ui.components.negativeColor
import com.sfary.namaa.ui.components.positiveColor
import com.sfary.namaa.ui.containerViewModel
import com.sfary.namaa.ui.navigation.Routes
import com.sfary.namaa.ui.theme.LocalExtendedColors
import com.sfary.namaa.ui.theme.Spacing
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.temporal.ChronoUnit

@OptIn(ExperimentalCoroutinesApi::class)
class FinanceOverviewViewModel(private val repo: FinanceRepository, private val time: TimeProvider) : ViewModel() {
    val month = MutableStateFlow(time.today().withDayOfMonth(1))
    private fun <T> s(f: kotlinx.coroutines.flow.Flow<T>, init: T): StateFlow<T> = f.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), init)

    val accounts: StateFlow<List<AccountWithBalance>?> = s(repo.observeAccounts(), null)
    val totals: StateFlow<List<CurrencyTotals>> = s(month.flatMapLatest { repo.observeTotals(Periods.month(it)) }, emptyList())
    val budgets: StateFlow<List<BudgetWithActual>> = s(month.flatMapLatest { repo.observeBudgets(it, activeOnly = true) }, emptyList())
    val upcoming: StateFlow<List<ScheduledRow>> = s(repo.observeScheduled(activeOnly = true, until = time.today().plusDays(14)), emptyList())
    val owedToMe: StateFlow<List<CurrencyAmount>> = s(repo.observeOutstanding(DebtDirection.OWED_TO_ME), emptyList())
    val iOwe: StateFlow<List<CurrencyAmount>> = s(repo.observeOutstanding(DebtDirection.I_OWE), emptyList())
    fun today(): LocalDate = time.today()

    fun shiftMonth(by: Long) { month.value = month.value.plusMonths(by) }
    fun markDone(id: Long) = viewModelScope.launch { runCatching { repo.markScheduledDone(id, time.today()) } }
}

@Composable
fun FinanceOverviewScreen(nav: NavController) {
    val vm = containerViewModel { FinanceOverviewViewModel(it.financeRepository, it.time) }
    val accounts by vm.accounts.collectAsStateWithLifecycle()
    val totals by vm.totals.collectAsStateWithLifecycle()
    val budgets by vm.budgets.collectAsStateWithLifecycle()
    val upcoming by vm.upcoming.collectAsStateWithLifecycle()
    val owedToMe by vm.owedToMe.collectAsStateWithLifecycle()
    val iOwe by vm.iOwe.collectAsStateWithLifecycle()
    val month by vm.month.collectAsStateWithLifecycle()
    val f = LocalFormatters.current
    val primary = LocalSettings.current.primaryCurrency

    Scaffold(
        topBar = { NamaaTopBar(stringResource(R.string.nav_finance)) },
        floatingActionButton = {
            if (!accounts.isNullOrEmpty()) ExtendedFloatingActionButton(
                onClick = { nav.navigate(Routes.transactionEditor(0, TxType.EXPENSE)) },
                icon = { Icon(Icons.Filled.Add, null) }, text = { Text(stringResource(R.string.fin_new_transaction)) },
                modifier = Modifier.testTag("add_transaction"),
            )
        },
    ) { padding ->
        val accs = accounts ?: return@Scaffold
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.lg)) {
            if (accs.isEmpty()) {
                EmptyState(Icons.Filled.AccountBalance, stringResource(R.string.fin_no_accounts), stringResource(R.string.fin_no_accounts_body)) {
                    TextButton(onClick = { nav.navigate(Routes.accountEditor(0)) }, modifier = Modifier.testTag("add_first_account")) { Text(stringResource(R.string.fin_new_account)) }
                }
            } else {
                // Month selector
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { vm.shiftMonth(-1) }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, stringResource(R.string.fin_previous)) }
                    Text(f.month(month), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    IconButton(onClick = { vm.shiftMonth(1) }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, stringResource(R.string.fin_next)) }
                }
                val currencies = (listOf(primary) + totals.map { it.currency } + accs.map { it.account.currency }).distinct()
                    .filter { c -> c == primary || totals.any { it.currency == c } }
                currencies.forEach { c ->
                    val t = totals.firstOrNull { it.currency == c }
                    MonthSummaryCard(c, IncomeExpense(t?.income ?: 0, t?.expense ?: 0))
                }

                SectionCard(title = stringResource(R.string.fin_accounts), action = {
                    TextButton(onClick = { nav.navigate(Routes.ACCOUNTS) }) { Text(stringResource(R.string.fin_manage)) }
                }) {
                    accs.forEach { a ->
                        Row(Modifier.fillMaxWidth().clickable { nav.navigate(Routes.accountDetail(a.account.id)) }.padding(vertical = Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(a.account.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(accountTypeLabel(a.account.type), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(f.money(a.balance, a.account.currency), fontWeight = FontWeight.Medium, color = if (a.balance < 0) negativeColor() else MaterialTheme.colorScheme.onSurface)
                        }
                    }
                    ThinDivider()
                    accs.groupBy { it.account.currency }.toSortedMap().forEach { (cur, list) ->
                        Row(Modifier.fillMaxWidth().padding(top = Spacing.sm)) {
                            Text(stringResource(R.string.fin_total_balance), style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                            Text(f.money(list.sumOf { it.balance }, cur), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                if (budgets.isNotEmpty()) SectionCard(title = stringResource(R.string.fin_budgets), action = {
                    TextButton(onClick = { nav.navigate(Routes.BUDGETS) }) { Text(stringResource(R.string.fin_see_all)) }
                }) {
                    budgets.take(5).forEach { BudgetRow(it); Spacer(Modifier.height(Spacing.md)) }
                }

                SectionCard(title = stringResource(R.string.fin_upcoming), action = {
                    TextButton(onClick = { nav.navigate(Routes.RECURRING) }) { Text(stringResource(R.string.fin_see_all)) }
                }) {
                    if (upcoming.isEmpty()) Text(stringResource(R.string.fin_no_upcoming), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    upcoming.forEach { UpcomingRow(it, vm.today(), onDone = { vm.markDone(it.item.id) }) }
                }

                if (owedToMe.isNotEmpty() || iOwe.isNotEmpty()) SectionCard(title = stringResource(R.string.fin_debts), onClick = { nav.navigate(Routes.DEBTS) }) {
                    owedToMe.forEach { com.sfary.namaa.ui.components.LabeledValue(stringResource(R.string.fin_owed_to_me), f.money(it.amount, it.currency), valueColor = positiveColor()) }
                    iOwe.forEach { com.sfary.namaa.ui.components.LabeledValue(stringResource(R.string.fin_i_owe), f.money(it.amount, it.currency), valueColor = negativeColor()) }
                }
            }

            SectionCard(title = stringResource(R.string.fin_more)) {
                SettingsRow(stringResource(R.string.fin_transactions), icon = Icons.AutoMirrored.Filled.ReceiptLong, onClick = { nav.navigate(Routes.TRANSACTIONS) })
                SettingsRow(stringResource(R.string.fin_accounts), icon = Icons.Filled.AccountBalance, onClick = { nav.navigate(Routes.ACCOUNTS) })
                SettingsRow(stringResource(R.string.fin_categories), icon = Icons.Filled.Category, onClick = { nav.navigate(Routes.CATEGORIES) })
                SettingsRow(stringResource(R.string.fin_budgets), icon = Icons.Filled.PieChart, onClick = { nav.navigate(Routes.BUDGETS) })
                SettingsRow(stringResource(R.string.fin_recurring), icon = Icons.Filled.Repeat, onClick = { nav.navigate(Routes.RECURRING) })
                SettingsRow(stringResource(R.string.fin_debts), icon = Icons.Filled.Handshake, onClick = { nav.navigate(Routes.DEBTS) })
                SettingsRow(stringResource(R.string.fin_net_worth), icon = Icons.Filled.Savings, onClick = { nav.navigate(Routes.NET_WORTH) })
                SettingsRow(stringResource(R.string.fin_reports), icon = Icons.Filled.Assessment, onClick = { nav.navigate(Routes.FINANCE_REPORTS) })
            }
            Spacer(Modifier.height(72.dp))
        }
    }
}


@Composable
fun MonthSummaryCard(currency: String, t: IncomeExpense, modifier: Modifier = Modifier) {
    val f = LocalFormatters.current
    SectionCard(modifier.testTag("summary_$currency"), title = currency) {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            StatTile(stringResource(R.string.fin_income), f.money(t.income, currency), Modifier.weight(1f), positiveColor())
            StatTile(stringResource(R.string.fin_expenses), f.money(t.expense, currency), Modifier.weight(1f), negativeColor())
        }
        Spacer(Modifier.height(Spacing.sm))
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            StatTile(stringResource(R.string.fin_savings), f.money(t.net, currency, signed = true), Modifier.weight(1f), if (t.net < 0) negativeColor() else positiveColor())
            val rate = t.savingsRate
            StatTile(
                stringResource(R.string.fin_savings_rate),
                rate?.let { f.percent(it.movePointRight(2).setScale(0, java.math.RoundingMode.HALF_EVEN).toInt()) } ?: stringResource(R.string.fin_not_available),
                Modifier.weight(1f),
            )
        }
    }
}

@Composable
fun BudgetRow(b: BudgetWithActual) {
    val f = LocalFormatters.current
    val status = BudgetStatus(b.budget.amountMinor, b.actual, b.budget.alertPercent)
    val ext = LocalExtendedColors.current
    val color = when (status.level) { BudgetLevel.OK -> MaterialTheme.colorScheme.primary; BudgetLevel.WARNING -> ext.warning; BudgetLevel.EXCEEDED -> ext.negative }
    Column {
        Row {
            Text(b.budget.name.ifBlank { if (b.budget.categoryId == null) stringResource(R.string.fin_budget_all_expenses) else categoryName(b.categoryKey, b.categoryName) },
                modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${f.money(b.actual, b.budget.currency)} / ${f.amount(b.budget.amountMinor, b.budget.currency)}", style = MaterialTheme.typography.bodySmall)
        }
        Spacer(Modifier.height(Spacing.xs))
        ProgressRow(status.percentUsed, color = color)
        Text(
            if (status.remaining < 0) stringResource(R.string.fin_over_budget, f.money(-status.remaining, b.budget.currency))
            else stringResource(R.string.fin_remaining) + ": " + f.money(status.remaining, b.budget.currency) + " · " + f.percent(status.percentUsed),
            style = MaterialTheme.typography.labelSmall, color = if (status.level == BudgetLevel.OK) MaterialTheme.colorScheme.onSurfaceVariant else color,
        )
    }
}

@Composable
fun dueLabel(due: LocalDate, today: LocalDate): String {
    val days = ChronoUnit.DAYS.between(today, due).toInt()
    return when {
        days < 0 -> stringResource(R.string.fin_overdue)
        days == 0 -> stringResource(R.string.fin_due_today)
        else -> stringResource(R.string.fin_due_in, days)
    }
}

@Composable
fun UpcomingRow(r: ScheduledRow, today: LocalDate, onDone: () -> Unit) {
    val f = LocalFormatters.current
    val income = r.item.type == TxType.INCOME
    Row(Modifier.fillMaxWidth().padding(vertical = Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(r.item.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(f.date(r.item.nextDueDate) + " · " + dueLabel(r.item.nextDueDate, today), style = MaterialTheme.typography.bodySmall,
                color = if (r.item.nextDueDate.isBefore(today)) negativeColor() else MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(f.money(r.item.amountMinor, r.item.currency), color = if (income) positiveColor() else MaterialTheme.colorScheme.onSurface)
            TextButton(onClick = onDone) { Text(stringResource(if (income) R.string.fin_mark_received else R.string.fin_mark_paid)) }
        }
    }
}
