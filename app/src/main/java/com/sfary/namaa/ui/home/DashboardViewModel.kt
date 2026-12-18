package com.sfary.namaa.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sfary.namaa.AppContainer
import com.sfary.namaa.data.db.dao.AccountWithBalance
import com.sfary.namaa.data.db.dao.CurrencyTotals
import com.sfary.namaa.data.db.dao.DocumentRow
import com.sfary.namaa.data.db.dao.GoalRow
import com.sfary.namaa.data.db.dao.HabitPeriodCount
import com.sfary.namaa.data.db.dao.ProjectRow
import com.sfary.namaa.data.db.dao.ScheduledRow
import com.sfary.namaa.data.db.dao.TaskRow
import com.sfary.namaa.data.db.entity.GoalStatus
import com.sfary.namaa.data.db.entity.HabitEntity
import com.sfary.namaa.data.db.entity.ProjectStatus
import com.sfary.namaa.data.db.entity.TxType
import com.sfary.namaa.data.repo.AgendaItem
import com.sfary.namaa.data.repo.AgendaType
import com.sfary.namaa.data.repo.TaskView
import com.sfary.namaa.domain.time.DateRange
import com.sfary.namaa.domain.time.Periods
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

/** Everything the dashboard shows; every figure comes from a database query. */
data class DashboardState(
    val today: LocalDate,
    val accounts: List<AccountWithBalance>,
    val monthTotals: List<CurrencyTotals>,
    val goals: List<GoalRow>,
    val tasksToday: List<TaskRow>,
    val appointments: List<AgendaItem>,
    val bills: List<ScheduledRow>,
    val debtsDue: List<AgendaItem>,
    val projects: List<ProjectRow>,
    val documents: List<DocumentRow>,
    val habits: List<HabitEntity>,
    val habitToday: List<HabitPeriodCount>,
) {
    /** Balance per currency (all non-archived accounts). */
    val balances: Map<String, Long> get() = accounts.groupBy { it.account.currency }.mapValues { (_, l) -> l.sumOf { it.balance } }.toSortedMap()
}

/** Builds the dashboard state from live database flows (kept separate from the ViewModel for testing). */
fun dashboardFlow(c: AppContainer, today: LocalDate = c.time.today()): kotlinx.coroutines.flow.Flow<DashboardState> {
    val month = Periods.month(today)
    return run {
        val finance = combine(c.financeRepository.observeAccounts(), c.financeRepository.observeTotals(month)) { a, t -> a to t }
        val planning = combine(
            c.planningRepository.observeGoals().map { g -> g.filter { it.goal.status == GoalStatus.ACTIVE || it.goal.status == GoalStatus.NOT_STARTED } },
            c.planningRepository.observeTasks(TaskView.TODAY, today),
            c.planningRepository.observeHabits(),
            c.database.reportsDao().habitCheckIns(today, today),
        ) { g, t, h, hc -> listOf(g, t, h, hc) }
        val calendar = combine(
            c.calendarRepository.observeAgenda(DateRange(today, today.plusDays(7))),
            c.financeRepository.observeScheduled(activeOnly = true, until = today.plusDays(14)),
            c.calendarRepository.observeAgenda(DateRange(today.minusDays(60), today.plusDays(14))).map { a -> a.filter { it.type == AgendaType.DEBT } },
        ) { agenda, sch, debts -> Triple(agenda.filter { it.type == AgendaType.EVENT || it.type == AgendaType.APPOINTMENT }, sch.filter { it.item.type == TxType.EXPENSE }, debts) }
        val vault = combine(
            c.vaultRepository.observeProjects().map { p -> p.filter { it.project.status == ProjectStatus.ACTIVE || it.project.status == ProjectStatus.PLANNING } },
            c.vaultRepository.observeDocuments(expiringBefore = today.plusDays(30)),
        ) { p, d -> p to d }
        @Suppress("UNCHECKED_CAST")
        combine(finance, planning, calendar, vault) { f, p, cal, v ->
            DashboardState(today, f.first, f.second, p[0] as List<GoalRow>, p[1] as List<TaskRow>, cal.first, cal.second, cal.third,
                v.first, v.second, p[2] as List<HabitEntity>, p[3] as List<HabitPeriodCount>)
        }
    }
}

class DashboardViewModel(private val c: AppContainer) : ViewModel() {
    private val today = c.time.today()
    val state: StateFlow<DashboardState?> = dashboardFlow(c, today).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    fun toggleTask(id: Long) = viewModelScope.launch { c.planningRepository.toggleTask(id) }
    fun checkIn(habitId: Long) = viewModelScope.launch { c.planningRepository.checkIn(habitId, today) }
    fun markPaid(id: Long) = viewModelScope.launch { runCatching { c.financeRepository.markScheduledDone(id, today) } }
}
