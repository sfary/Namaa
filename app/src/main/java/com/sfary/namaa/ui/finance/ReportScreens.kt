package com.sfary.namaa.ui.finance

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.sfary.namaa.R
import com.sfary.namaa.data.db.dao.CurrencyAmount
import com.sfary.namaa.data.db.entity.DebtDirection
import com.sfary.namaa.data.db.entity.TxType
import com.sfary.namaa.domain.finance.Finance
import com.sfary.namaa.domain.finance.IncomeExpense
import com.sfary.namaa.domain.time.PeriodType
import com.sfary.namaa.domain.time.Periods
import com.sfary.namaa.ui.LocalFormatters
import com.sfary.namaa.ui.LocalSettings
import com.sfary.namaa.ui.appContainer
import com.sfary.namaa.ui.components.ChipRow
import com.sfary.namaa.ui.components.HorizontalBars
import com.sfary.namaa.ui.components.LabeledValue
import com.sfary.namaa.ui.components.LegendDot
import com.sfary.namaa.ui.components.NamaaTopBar
import com.sfary.namaa.ui.components.PairedBarChart
import com.sfary.namaa.ui.components.SectionCard
import com.sfary.namaa.ui.components.ThinDivider
import com.sfary.namaa.ui.components.negativeColor
import com.sfary.namaa.ui.components.positiveColor
import com.sfary.namaa.ui.theme.Spacing
import java.time.LocalDate
import java.time.YearMonth

@Composable
fun NetWorthScreen(nav: NavController) {
    val repo = appContainer().financeRepository
    val accounts by repo.observeAccounts().collectAsStateWithLifecycle(emptyList())
    val assets by repo.observeAssetValues().collectAsStateWithLifecycle(emptyList())
    val owedToMe by repo.observeOutstanding(DebtDirection.OWED_TO_ME).collectAsStateWithLifecycle(emptyList())
    val iOwe by repo.observeOutstanding(DebtDirection.I_OWE).collectAsStateWithLifecycle(emptyList())
    val f = LocalFormatters.current
    val balances = accounts.filter { it.account.includeInNetWorth }.map { Finance.NetWorthInput(it.account.currency, it.balance) }
    fun List<CurrencyAmount>.inputs() = map { Finance.NetWorthInput(it.currency, it.amount) }
    val net = Finance.netWorth(balances, assets.inputs(), owedToMe.inputs(), iOwe.inputs())
    fun sum(list: List<Finance.NetWorthInput>, c: String) = list.filter { it.currency == c }.sumOf { it.amount }

    Scaffold(topBar = { NamaaTopBar(stringResource(R.string.fin_net_worth), onBack = { nav.popBackStack() }) }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            Text(stringResource(R.string.fin_net_worth_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (net.isEmpty()) Text(stringResource(R.string.fin_no_data), color = MaterialTheme.colorScheme.onSurfaceVariant)
            net.forEach { (cur, value) ->
                SectionCard(title = cur, modifier = Modifier.testTag("networth_$cur")) {
                    Text(f.money(value, cur), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = if (value < 0) negativeColor() else MaterialTheme.colorScheme.onSurface)
                    Spacer(Modifier.height(Spacing.sm))
                    LabeledValue(stringResource(R.string.fin_accounts), f.money(sum(balances, cur), cur))
                    LabeledValue(stringResource(R.string.fin_assets_value), f.money(sum(assets.inputs(), cur), cur))
                    LabeledValue(stringResource(R.string.fin_receivables), f.money(sum(owedToMe.inputs(), cur), cur), valueColor = positiveColor())
                    LabeledValue(stringResource(R.string.fin_liabilities), f.money(-sum(iOwe.inputs(), cur), cur, signed = true), valueColor = negativeColor())
                }
            }
        }
    }
}

@Composable
fun FinanceReportsScreen(nav: NavController) {
    val c = appContainer()
    val repo = c.financeRepository
    val settings = LocalSettings.current
    val f = LocalFormatters.current
    var type by rememberSaveable { mutableStateOf(PeriodType.MONTHLY) }
    var anchor by rememberSaveable { mutableStateOf(c.time.today().toEpochDay()) }
    val range = Periods.of(type, LocalDate.ofEpochDay(anchor), settings.weekStart)
    val currencies by repo.observeCurrencies().collectAsStateWithLifecycle(emptyList())
    var currency by rememberSaveable { mutableStateOf(settings.primaryCurrency) }
    val shownCurrency = if (currency in currencies || currencies.isEmpty()) currency else currencies.first()

    val totals by remember(range) { repo.observeTotals(range) }.collectAsStateWithLifecycle(emptyList())
    val byCategory by remember(range, shownCurrency) { repo.observeByCategory(TxType.EXPENSE, shownCurrency, range) }.collectAsStateWithLifecycle(emptyList())
    val incomeByCategory by remember(range, shownCurrency) { repo.observeByCategory(TxType.INCOME, shownCurrency, range) }.collectAsStateWithLifecycle(emptyList())
    val trendRange = Periods.lastMonths(range.end, 12).let { com.sfary.namaa.domain.time.DateRange(it.first().start, it.last().end) }
    val monthly by remember(trendRange) { repo.observeMonthly(trendRange) }.collectAsStateWithLifecycle(emptyList())
    val accounts by repo.observeAccounts().collectAsStateWithLifecycle(emptyList())
    val budgets by remember(range.end) { repo.observeBudgets(range.end, activeOnly = true) }.collectAsStateWithLifecycle(emptyList())
    val debts by repo.observeDebts(includeClosed = false).collectAsStateWithLifecycle(emptyList())

    Scaffold(topBar = { NamaaTopBar(stringResource(R.string.fin_reports), onBack = { nav.popBackStack() }) }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            ChipRow(PeriodType.entries, type, { periodTypeLabel(it) }) { type = it }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { anchor = Periods.shift(type, LocalDate.ofEpochDay(anchor), settings.weekStart, -1).start.toEpochDay() }) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, stringResource(R.string.fin_previous))
                }
                Text(periodLabel(type, range), Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.titleSmall)
                IconButton(onClick = { anchor = Periods.shift(type, LocalDate.ofEpochDay(anchor), settings.weekStart, 1).start.toEpochDay() }) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, stringResource(R.string.fin_next))
                }
            }
            if (currencies.size > 1) ChipRow(currencies, shownCurrency, { it }) { currency = it }

            val t = totals.firstOrNull { it.currency == shownCurrency }
            MonthSummaryCard(shownCurrency, IncomeExpense(t?.income ?: 0, t?.expense ?: 0))
            totals.filter { it.currency != shownCurrency }.let { others ->
                if (others.isNotEmpty()) SectionCard(title = stringResource(R.string.fin_multi_currency)) {
                    others.forEach { o -> LabeledValue(o.currency, "+" + f.amount(o.income, o.currency) + "  /  −" + f.amount(o.expense, o.currency)) }
                }
            }

            SectionCard(title = stringResource(R.string.fin_by_category)) {
                if (byCategory.isEmpty()) Text(stringResource(R.string.fin_no_data), color = MaterialTheme.colorScheme.onSurfaceVariant)
                val total = byCategory.sumOf { it.total }
                HorizontalBars(byCategory.map { Triple(categoryName(it.categoryKey, it.categoryName), it.total,
                    f.money(it.total, shownCurrency) + " · " + f.percent(com.sfary.namaa.domain.money.MoneyMath.percent(it.total, total) ?: 0)) }, negativeColor())
            }
            if (incomeByCategory.isNotEmpty()) SectionCard(title = stringResource(R.string.fin_income_by_category)) {
                HorizontalBars(incomeByCategory.map { Triple(categoryName(it.categoryKey, it.categoryName), it.total, f.money(it.total, shownCurrency)) }, positiveColor())
            }

            SectionCard(title = stringResource(R.string.fin_trend)) {
                val months = (11 downTo 0).map { YearMonth.from(range.end).minusMonths(it.toLong()) }
                val data = monthly.filter { it.currency == shownCurrency }.associateBy { it.month }
                PairedBarChart(
                    labels = months.map { f.pattern("MMM", it.atDay(1)) },
                    first = months.map { data[it.toString()]?.income ?: 0 },
                    second = months.map { data[it.toString()]?.expense ?: 0 },
                    firstColor = positiveColor(), secondColor = negativeColor(),
                    description = stringResource(R.string.fin_income_vs_expense),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.lg), modifier = Modifier.padding(top = Spacing.sm)) {
                    LegendDot(positiveColor(), stringResource(R.string.fin_income)); LegendDot(negativeColor(), stringResource(R.string.fin_expenses))
                }
            }

            SectionCard(title = stringResource(R.string.fin_accounts)) {
                accounts.forEach { a -> LabeledValue(a.account.name, f.money(a.balance, a.account.currency)) }
            }
            if (budgets.isNotEmpty()) SectionCard(title = stringResource(R.string.fin_budget_performance)) {
                budgets.forEachIndexed { i, b -> if (i > 0) ThinDivider(); BudgetRow(b) }
            }
            if (debts.isNotEmpty()) SectionCard(title = stringResource(R.string.fin_debt_summary)) {
                debts.groupBy { it.debt.direction to it.debt.currency }.forEach { (key, list) ->
                    LabeledValue(debtDirectionLabel(key.first) + " · " + key.second, f.money(list.sumOf { it.outstanding }, key.second),
                        valueColor = if (key.first == DebtDirection.OWED_TO_ME) positiveColor() else negativeColor())
                }
            }
        }
    }
}

@Composable
fun periodTypeLabel(t: PeriodType) = stringResource(
    when (t) { PeriodType.DAILY -> R.string.report_daily; PeriodType.WEEKLY -> R.string.report_weekly; PeriodType.MONTHLY -> R.string.report_monthly; PeriodType.ANNUAL -> R.string.report_annual },
)

@Composable
fun periodLabel(t: PeriodType, r: com.sfary.namaa.domain.time.DateRange): String {
    val f = LocalFormatters.current
    return when (t) {
        PeriodType.DAILY -> f.longDate(r.start)
        PeriodType.WEEKLY -> f.date(r.start) + " – " + f.date(r.end)
        PeriodType.MONTHLY -> f.month(r.start)
        PeriodType.ANNUAL -> f.pattern("yyyy", r.start)
    }
}
