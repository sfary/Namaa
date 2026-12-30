package com.sfary.namaa.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Notes
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.FamilyRestroom
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.WbTwilight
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
    const val ADHKAR = "adhkar"
    const val ADHKAR_SESSION = "adhkar/session/{session}"
    const val ADHKAR_COUNTER = "adhkar/counter"
    const val ADHKAR_GOALS = "adhkar/goals"
    const val SUBSCRIPTIONS = "subscriptions"
    const val MEDICATIONS = "medications"
    const val FAMILY = "family"
    const val HOUSEHOLD = "household"
    const val CHORE_EDITOR = "household/chore/{id}"
    fun choreEditor(id: Long) = "household/chore/$id"
    const val MEMBER_EDITOR = "family/member/{id}"
    const val OCCASION_EDITOR = "family/occasion/{id}"
    fun memberEditor(id: Long) = "family/member/$id"
    fun occasionEditor(id: Long) = "family/occasion/$id"
    const val MEDICATION_EDITOR = "medication/edit/{id}"
    fun medicationEditor(id: Long) = "medication/edit/$id"
    const val SUBSCRIPTION_DETAIL = "subscription/{id}"
    const val SUBSCRIPTION_EDITOR = "subscription/edit/{id}"
    fun subscriptionDetail(id: Long) = "subscription/$id"
    fun subscriptionEditor(id: Long) = "subscription/edit/$id"
    fun adhkarSession(kind: com.sfary.namaa.adhkar.AdhkarSessionKind) = "adhkar/session/${kind.name}"
    const val PRIVACY_POLICY = "settings/privacy"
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

    const val EVENT_EDITOR = "event/{id}?date={date}"
    fun eventEditor(id: Long, date: java.time.LocalDate?) = "event/$id?date=${date?.toEpochDay() ?: ""}"
    const val REMINDER_EDITOR = "reminder/{id}"
    fun reminderEditor(id: Long) = "reminder/$id"
    const val NOTIFICATION_SETTINGS = "settings/notifications"
    const val DOCUMENTS = "documents"
    const val DOCUMENT_DETAIL = "document/{id}"
    const val DOCUMENT_EDITOR = "document/edit/{id}?project={project}&asset={asset}"
    fun documentDetail(id: Long) = "document/$id"
    fun documentEditor(id: Long, projectId: Long? = null, assetId: Long? = null) = "document/edit/$id?project=${projectId ?: 0}&asset=${assetId ?: 0}"
    const val HOME_CUSTOMIZE = "home/customize"
    const val SECURITY = "settings/security"
    const val BACKUP = "settings/backup"
    const val RESTORE = "settings/restore"
    const val EXPORT = "settings/export"
    const val STORAGE = "settings/storage"
    const val REPORTS = "reports"
    const val REVIEWS = "reviews"
    const val REVIEW_EDITOR = "review/{type}/{start}"
    fun reviewEditor(type: com.sfary.namaa.data.db.entity.ReviewPeriod, start: java.time.LocalDate) = "review/${type.name}/${start.toEpochDay()}"
    const val PROJECTS = "projects"
    const val PROJECT_DETAIL = "project/{id}"
    const val PROJECT_EDITOR = "project/edit/{id}"
    fun projectDetail(id: Long) = "project/$id"
    fun projectEditor(id: Long) = "project/edit/$id"
    const val ASSETS = "assets"
    const val ASSET_DETAIL = "asset/{id}"
    const val ASSET_EDITOR = "asset/edit/{id}"
    fun assetDetail(id: Long) = "asset/$id"
    fun assetEditor(id: Long) = "asset/edit/$id"

    /** Maps a notification deep link (namaa://…) to a route; unknown links open Home. */
    fun fromDeepLink(uri: String?): String? {
        val path = uri?.removePrefix("namaa://")?.trim('/') ?: return null
        val known = listOf(
            Regex("task/\\d+") to { p: String -> "$p?goal=0&project=0&due=" },
            Regex("event/\\d+") to { p: String -> "$p?date=" },
            Regex("habit/\\d+") to { p: String -> p },
            Regex("finance/debt/\\d+") to { p: String -> p },
            Regex("document/\\d+") to { p: String -> p },
            Regex("asset/\\d+") to { p: String -> p },
            Regex("project/\\d+") to { p: String -> p },
            Regex("finance/(recurring|budgets)") to { p: String -> p },
            Regex("(calendar|settings/notifications|home|planner|finance)") to { p: String -> p },
            Regex("adhkar(/(counter|goals|session/(MORNING|EVENING)))?") to { p: String -> p },
            Regex("subscription/\\d+") to { p: String -> p },
            Regex("medications") to { p: String -> p },
            Regex("household") to { p: String -> p },
            Regex("subscriptions") to { p: String -> p },
            Regex("family(/(member|occasion)/\\d+)?") to { p: String -> p },
        )
        return known.firstOrNull { it.first.matches(path) }?.second?.invoke(path) ?: HOME
    }

    /** Route that opens a linked record of any type. */
    fun open(type: OwnerType, id: Long): String = when (type) {
        OwnerType.NOTE -> noteEditor(id)
        OwnerType.TRANSACTION -> transactionEditor(id, TxType.EXPENSE)
        OwnerType.DEBT -> debtDetail(id)
        OwnerType.ACCOUNT -> accountDetail(id)
        OwnerType.GOAL -> goalDetail(id)
        OwnerType.TASK -> taskEditor(id)
        OwnerType.HABIT -> habitDetail(id)
        OwnerType.EVENT -> eventEditor(id, null)
        OwnerType.PROJECT -> projectDetail(id)
        OwnerType.DOCUMENT -> documentDetail(id)
        OwnerType.ASSET, OwnerType.MAINTENANCE -> assetDetail(id)
        OwnerType.MEMBER -> memberEditor(id)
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
    ADHKAR(R.string.module_adhkar, Icons.Filled.WbTwilight, 12, Routes.ADHKAR),
    SUBSCRIPTIONS(R.string.module_subscriptions, Icons.Filled.Autorenew, 13, Routes.SUBSCRIPTIONS),
    MEDICATIONS(R.string.module_medications, Icons.Filled.Medication, 14, Routes.MEDICATIONS),
    FAMILY(R.string.module_family, Icons.Filled.FamilyRestroom, 15, Routes.FAMILY),
    HOUSEHOLD(R.string.module_household, Icons.Filled.ShoppingCart, 16, Routes.HOUSEHOLD),
    PROJECTS(R.string.module_projects, Icons.Filled.Work, 6, Routes.PROJECTS),
    DOCUMENTS(R.string.module_documents, Icons.Filled.Folder, 6, Routes.DOCUMENTS),
    ASSETS(R.string.module_assets, Icons.Filled.Inventory2, 6, Routes.ASSETS),
    REPORTS(R.string.module_reports, Icons.Filled.Assessment, 7, Routes.REPORTS),
}
