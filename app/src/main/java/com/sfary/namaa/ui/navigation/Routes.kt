package com.sfary.namaa.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Notes
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Work
import androidx.compose.ui.graphics.vector.ImageVector
import com.sfary.namaa.R
import com.sfary.namaa.data.db.entity.OwnerType
import com.sfary.namaa.data.db.entity.TxType

object Routes {
    const val HOME = "home"
    const val FINANCE = "finance"
    const val PLANNER = "planner"
    const val CALENDAR = "calendar"
    const val MORE = "more"
    const val SETTINGS = "settings"
    const val ABOUT = "about"
    const val DATA_STATEMENT = "settings/data"
    const val PENDING = "pending/{module}"
    fun pending(module: Module) = "pending/${module.name}"

    const val NOTES = "notes"
    const val NOTE_EDITOR = "notes/edit/{id}"
    const val NOTES_ORGANIZE = "notes/organize"
    fun noteEditor(id: Long) = "notes/edit/$id"

    const val TRANSACTIONS = "finance/transactions"
    const val TRANSACTION_EDITOR = "finance/tx/{id}?type={type}&account={account}&goal={goal}&project={project}&asset={asset}"
    fun transactionEditor(id: Long, type: TxType, accountId: Long? = null, goalId: Long? = null, projectId: Long? = null, assetId: Long? = null) =
        "finance/tx/$id?type=${type.name}&account=${accountId ?: 0}&goal=${goalId ?: 0}&project=${projectId ?: 0}&asset=${assetId ?: 0}"
    const val ACCOUNTS = "finance/accounts"
    const val ACCOUNT_DETAIL = "finance/account/{id}"
    const val ACCOUNT_EDITOR = "finance/account/edit/{id}"
    fun accountDetail(id: Long) = "finance/account/$id"
    fun accountEditor(id: Long) = "finance/account/edit/$id"
    const val CATEGORIES = "finance/categories"
    const val BUDGETS = "finance/budgets"
    const val BUDGET_EDITOR = "finance/budget/{id}"
    fun budgetEditor(id: Long) = "finance/budget/$id"
    const val RECURRING = "finance/recurring"
    const val RECURRING_EDITOR = "finance/recurring/{id}"
    fun recurringEditor(id: Long) = "finance/recurring/$id"
    const val DEBTS = "finance/debts"
    const val DEBT_DETAIL = "finance/debt/{id}"
    const val DEBT_EDITOR = "finance/debt/edit/{id}"
    fun debtDetail(id: Long) = "finance/debt/$id"
    fun debtEditor(id: Long) = "finance/debt/edit/$id"
    const val NET_WORTH = "finance/networth"
    const val FINANCE_REPORTS = "finance/reports"

    const val GOALS = "goals"
    const val GOAL_DETAIL = "goal/{id}"
    const val GOAL_EDITOR = "goal/edit/{id}"
    fun goalDetail(id: Long) = "goal/$id"
    fun goalEditor(id: Long) = "goal/edit/$id"
    const val TASK_EDITOR = "task/{id}?goal={goal}&project={project}&due={due}"
    fun taskEditor(id: Long, goalId: Long? = null, projectId: Long? = null, due: java.time.LocalDate? = null) =
        "task/$id?goal=${goalId ?: 0}&project=${projectId ?: 0}&due=${due?.toEpochDay() ?: ""}"
    const val HABIT_DETAIL = "habit/{id}"
    const val HABIT_EDITOR = "habit/edit/{id}"
    fun habitDetail(id: Long) = "habit/$id"
    fun habitEditor(id: Long) = "habit/edit/$id"

    /** Route that opens a linked record of any type. */
    fun open(type: OwnerType, id: Long): String = when (type) {
        OwnerType.NOTE -> noteEditor(id)
        OwnerType.TRANSACTION -> transactionEditor(id, TxType.EXPENSE)
        OwnerType.DEBT -> debtDetail(id)
        OwnerType.ACCOUNT -> accountDetail(id)
        OwnerType.GOAL -> goalDetail(id)
        OwnerType.TASK -> taskEditor(id)
        OwnerType.HABIT -> habitDetail(id)
        else -> HOME
    }
}

enum class TopDestination(val route: String, @param:StringRes val label: Int, val icon: ImageVector) {
    HOME(Routes.HOME, R.string.nav_home, Icons.Filled.Home),
    FINANCE(Routes.FINANCE, R.string.nav_finance, Icons.Filled.AccountBalanceWallet),
    PLANNER(Routes.PLANNER, R.string.nav_planner, Icons.Filled.Checklist),
    CALENDAR(Routes.CALENDAR, R.string.nav_calendar, Icons.Filled.CalendarMonth),
    MORE(Routes.MORE, R.string.nav_more, Icons.Filled.MoreHoriz),
}

/**
 * Modules reachable from More. [route] is null until the module is implemented; [phase] tells the
 * user honestly when it will arrive.
 */
enum class Module(@param:StringRes val title: Int, val icon: ImageVector, val phase: Int, val route: String?) {
    NOTES(R.string.module_notes, Icons.AutoMirrored.Filled.Notes, 2, Routes.NOTES),
    GOALS(R.string.module_goals, Icons.Filled.Flag, 4, Routes.GOALS),
    PROJECTS(R.string.module_projects, Icons.Filled.Work, 6, null),
    DOCUMENTS(R.string.module_documents, Icons.Filled.Folder, 6, null),
    ASSETS(R.string.module_assets, Icons.Filled.Inventory2, 6, null),
    REPORTS(R.string.module_reports, Icons.Filled.Assessment, 7, null),
}
