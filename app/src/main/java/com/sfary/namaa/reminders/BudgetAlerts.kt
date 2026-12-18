package com.sfary.namaa.reminders

import android.content.Context
import com.sfary.namaa.R
import com.sfary.namaa.data.repo.FinanceRepository
import com.sfary.namaa.data.settings.SettingsRepository
import com.sfary.namaa.domain.finance.BudgetLevel
import com.sfary.namaa.domain.finance.BudgetStatus
import com.sfary.namaa.domain.time.Periods
import com.sfary.namaa.ui.finance.CATEGORY_NAMES
import java.time.LocalDate

/**
 * After money changes, notifies once per budget, period and level when spending crosses the
 * alert threshold or the limit. Already-sent alerts are remembered so they are not repeated.
 */
class BudgetAlerts(
    private val context: Context,
    private val finance: FinanceRepository,
    private val settings: SettingsRepository,
) {
    suspend fun check(today: LocalDate) {
        val s = settings.current()
        if (!s.notifyFinance) return
        val sent = s.sentAlerts
        val newKeys = mutableSetOf<String>()
        finance.activeBudgets(today).forEach { b ->
            val status = BudgetStatus(b.budget.amountMinor, b.actual, b.budget.alertPercent)
            if (status.level == BudgetLevel.OK) return@forEach
            val periodStart = if (b.budget.period.name == "MONTHLY") Periods.month(today).start else Periods.year(today).start
            val key = "budget:${b.budget.id}:$periodStart:${status.level}"
            if (key in sent) return@forEach
            val name = b.budget.name.ifBlank {
                b.categoryName ?: b.categoryKey?.let { CATEGORY_NAMES[it] }?.let(context::getString) ?: context.getString(R.string.fin_budget_all_expenses)
            }
            val text = if (status.level == BudgetLevel.EXCEEDED) context.getString(R.string.fin_budget_exceeded_body, name, status.percentUsed)
            else context.getString(R.string.fin_budget_alert_body, name, status.percentUsed)
            Notifications.post(context, Channel.FINANCE, 0x10000 + b.budget.id.toInt(), context.getString(R.string.fin_budget_alert_title), text, "namaa://finance/budgets")
            newKeys += key
        }
        if (newKeys.isNotEmpty()) settings.update { it.copy(sentAlerts = (it.sentAlerts + newKeys).toList().takeLast(500).toSet()) }
    }
}
