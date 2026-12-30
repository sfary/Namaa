package com.sfary.namaa.ui.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.sfary.namaa.data.settings.enumOrNull
import com.sfary.namaa.ui.about.AboutScreen
import com.sfary.namaa.ui.about.PrivacyPolicyScreen
import com.sfary.namaa.ui.home.HomeScreen
import com.sfary.namaa.ui.finance.*
import com.sfary.namaa.ui.planner.*
import com.sfary.namaa.ui.goals.*
import com.sfary.namaa.ui.calendar.*
import com.sfary.namaa.ui.vault.*
import com.sfary.namaa.ui.settings.NotificationSettingsScreen
import com.sfary.namaa.data.db.entity.TxType
import androidx.navigation.NavType
import androidx.navigation.navArgument
import com.sfary.namaa.ui.more.MoreScreen
import com.sfary.namaa.ui.notes.NoteEditorScreen
import com.sfary.namaa.ui.notes.NotesScreen
import com.sfary.namaa.ui.notes.OrganizeScreen
import androidx.navigation.NavBackStackEntry
import com.sfary.namaa.ui.more.PendingModuleScreen
import com.sfary.namaa.ui.settings.DataStatementScreen
import com.sfary.namaa.ui.settings.SettingsScreen

@Composable
fun NamaaRoot(navController: NavHostController = rememberNavController(), deepLink: String? = null, onDeepLinkHandled: () -> Unit = {}) {
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route
    val showBottomBar = TopDestination.entries.any { it.route == currentRoute }
    androidx.compose.runtime.LaunchedEffect(deepLink) {
        Routes.fromDeepLink(deepLink)?.let { route -> if (route != Routes.HOME) navController.navigate(route) }
        if (deepLink != null) onDeepLinkHandled()
    }

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    TopDestination.entries.forEach { dest ->
                        NavigationBarItem(
                            selected = currentRoute == dest.route,
                            onClick = { navController.navigateTopLevel(dest.route) },
                            icon = { Icon(dest.icon, contentDescription = null) },
                            label = { Text(stringResource(dest.label)) },
                            modifier = Modifier.testTag("nav_${dest.name}"),
                        )
                    }
                }
            }
        },
    ) { padding ->
        NavHost(navController, startDestination = Routes.HOME, modifier = Modifier.padding(bottom = padding.calculateBottomPadding())) {
            composable(Routes.HOME) { HomeScreen(navController) }
            composable(Routes.FINANCE) { FinanceOverviewScreen(navController) }
            composable(Routes.TRANSACTIONS) { TransactionsScreen(navController) }
            composable(
                Routes.TRANSACTION_EDITOR,
                arguments = listOf("type", "account", "goal", "project", "asset").map { n ->
                    navArgument(n) { type = NavType.StringType; defaultValue = if (n == "type") "EXPENSE" else "0" }
                },
            ) { e ->
                fun opt(n: String) = e.arguments?.getString(n)?.toLongOrNull()?.takeIf { it != 0L }
                TransactionEditorScreen(
                    navController, e.longArg("id"), enumOrNull<TxType>(e.arguments?.getString("type")) ?: TxType.EXPENSE,
                    opt("account"), opt("goal"), opt("project"), opt("asset"),
                )
            }
            composable(Routes.ACCOUNTS) { AccountsScreen(navController) }
            composable(Routes.ACCOUNT_DETAIL) { e -> AccountDetailScreen(navController, e.longArg("id")) }
            composable(Routes.ACCOUNT_EDITOR) { e -> AccountEditorScreen(navController, e.longArg("id")) }
            composable(Routes.CATEGORIES) { CategoriesScreen(navController) }
            composable(Routes.BUDGETS) { BudgetsScreen(navController) }
            composable(Routes.BUDGET_EDITOR) { e -> BudgetEditorScreen(navController, e.longArg("id")) }
            composable(Routes.RECURRING) { RecurringScreen(navController) }
            composable(Routes.RECURRING_EDITOR) { e -> RecurringEditorScreen(navController, e.longArg("id")) }
            composable(Routes.DEBTS) { DebtsScreen(navController) }
            composable(Routes.DEBT_DETAIL) { e -> DebtDetailScreen(navController, e.longArg("id")) }
            composable(Routes.DEBT_EDITOR) { e -> DebtEditorScreen(navController, e.longArg("id")) }
            composable(Routes.NET_WORTH) { NetWorthScreen(navController) }
            composable(Routes.FINANCE_REPORTS) { FinanceReportsScreen(navController) }
            composable(Routes.PLANNER) { PlannerScreen(navController) }
            composable(
                Routes.TASK_EDITOR,
                arguments = listOf("goal", "project", "due").map { n -> navArgument(n) { type = NavType.StringType; defaultValue = if (n == "due") "" else "0" } },
            ) { e ->
                fun opt(n: String) = e.arguments?.getString(n)?.toLongOrNull()?.takeIf { it != 0L }
                TaskEditorScreen(navController, e.longArg("id"), opt("goal"), opt("project"), e.arguments?.getString("due")?.toLongOrNull()?.let(java.time.LocalDate::ofEpochDay))
            }
            composable(Routes.HABIT_DETAIL) { e -> HabitDetailScreen(navController, e.longArg("id")) }
            composable(Routes.HABIT_EDITOR) { e -> HabitEditorScreen(navController, e.longArg("id")) }
            composable(Routes.GOALS) { GoalsScreen(navController) }
            composable(Routes.GOAL_DETAIL) { e -> GoalDetailScreen(navController, e.longArg("id")) }
            composable(Routes.GOAL_EDITOR) { e -> GoalEditorScreen(navController, e.longArg("id")) }
            composable(Routes.CALENDAR) { CalendarScreen(navController) }
            composable(Routes.EVENT_EDITOR, arguments = listOf(navArgument("date") { type = NavType.StringType; defaultValue = "" })) { e ->
                EventEditorScreen(navController, e.longArg("id"), e.arguments?.getString("date")?.toLongOrNull()?.let(java.time.LocalDate::ofEpochDay))
            }
            composable(Routes.REMINDER_EDITOR) { e -> ReminderEditorScreen(navController, e.longArg("id")) }
            composable(Routes.NOTIFICATION_SETTINGS) { NotificationSettingsScreen(navController) }
            composable(Routes.SECURITY) { com.sfary.namaa.ui.security.SecuritySettingsScreen(navController) }
            composable(Routes.BACKUP) { com.sfary.namaa.ui.security.BackupScreen(navController) }
            composable(Routes.RESTORE) { com.sfary.namaa.ui.security.RestoreScreen(navController) }
            composable(Routes.EXPORT) { com.sfary.namaa.ui.security.ExportScreen(navController) }
            composable(Routes.STORAGE) { com.sfary.namaa.ui.security.StorageScreen(navController) }
            composable(Routes.HOME_CUSTOMIZE) { com.sfary.namaa.ui.home.CustomizeDashboardScreen(navController) }
            composable(Routes.REPORTS) { com.sfary.namaa.ui.reports.ReportsScreen(navController) }
            composable(Routes.REVIEWS) { com.sfary.namaa.ui.reports.ReviewsScreen(navController) }
            composable(Routes.REVIEW_EDITOR) { e ->
                com.sfary.namaa.ui.reports.ReviewEditorScreen(navController,
                    enumOrNull<com.sfary.namaa.data.db.entity.ReviewPeriod>(e.arguments?.getString("type")) ?: com.sfary.namaa.data.db.entity.ReviewPeriod.WEEKLY,
                    java.time.LocalDate.ofEpochDay(e.longArg("start")))
            }
            composable(Routes.PROJECTS) { ProjectsScreen(navController) }
            composable(Routes.PROJECT_DETAIL) { e -> ProjectDetailScreen(navController, e.longArg("id")) }
            composable(Routes.PROJECT_EDITOR) { e -> ProjectEditorScreen(navController, e.longArg("id")) }
            composable(Routes.DOCUMENTS) { DocumentsScreen(navController) }
            composable(Routes.DOCUMENT_DETAIL) { e -> DocumentDetailScreen(navController, e.longArg("id")) }
            composable(Routes.DOCUMENT_EDITOR, arguments = listOf("project", "asset").map { n -> navArgument(n) { type = NavType.StringType; defaultValue = "0" } }) { e ->
                fun opt(n: String) = e.arguments?.getString(n)?.toLongOrNull()?.takeIf { it != 0L }
                DocumentEditorScreen(navController, e.longArg("id"), opt("project"), opt("asset"))
            }
            composable(Routes.ASSETS) { AssetsScreen(navController) }
            composable(Routes.ASSET_DETAIL) { e -> AssetDetailScreen(navController, e.longArg("id")) }
            composable(Routes.ASSET_EDITOR) { e -> AssetEditorScreen(navController, e.longArg("id")) }
            composable(Routes.MORE) { MoreScreen(navController) }
            composable(Routes.SETTINGS) { SettingsScreen(navController) }
            composable(Routes.ABOUT) { AboutScreen(onBack = { navController.popBackStack() }, onOpenPrivacyPolicy = { navController.navigate(Routes.PRIVACY_POLICY) }) }
            composable(Routes.PRIVACY_POLICY) { PrivacyPolicyScreen(onBack = { navController.popBackStack() }) }
            composable(Routes.DATA_STATEMENT) { DataStatementScreen(onBack = { navController.popBackStack() }) }
            composable(Routes.NOTES) { NotesScreen(navController) }
            composable(Routes.ADHKAR) { com.sfary.namaa.ui.adhkar.AdhkarHomeScreen(navController) }
            composable(Routes.HOUSEHOLD) { com.sfary.namaa.ui.household.HouseholdScreen(navController) }
            composable(Routes.CHORE_EDITOR) { e -> com.sfary.namaa.ui.household.ChoreEditorScreen(navController, e.longArg("id")) }
            composable(Routes.FAMILY) { com.sfary.namaa.ui.family.FamilyScreen(navController) }
            composable(Routes.MEMBER_EDITOR) { e -> com.sfary.namaa.ui.family.MemberEditorScreen(navController, e.longArg("id")) }
            composable(Routes.OCCASION_EDITOR) { e -> com.sfary.namaa.ui.family.OccasionEditorScreen(navController, e.longArg("id")) }
            composable(Routes.MEDICATIONS) { com.sfary.namaa.ui.medications.MedicationsScreen(navController) }
            composable(Routes.MEDICATION_EDITOR) { e -> com.sfary.namaa.ui.medications.MedicationEditorScreen(navController, e.longArg("id")) }
            composable(Routes.SUBSCRIPTIONS) { com.sfary.namaa.ui.subscriptions.SubscriptionsScreen(navController) }
            composable(Routes.SUBSCRIPTION_DETAIL) { e -> com.sfary.namaa.ui.subscriptions.SubscriptionDetailScreen(navController, e.longArg("id")) }
            composable(Routes.SUBSCRIPTION_EDITOR) { e -> com.sfary.namaa.ui.subscriptions.SubscriptionEditorScreen(navController, e.longArg("id")) }
            composable(Routes.ADHKAR_COUNTER) { com.sfary.namaa.ui.adhkar.DhikrCounterScreen(navController) }
            composable(Routes.ADHKAR_GOALS) { com.sfary.namaa.ui.adhkar.DhikrGoalsScreen(navController) }
            composable(Routes.ADHKAR_SESSION) { e ->
                val kind = enumOrNull<com.sfary.namaa.adhkar.AdhkarSessionKind>(e.arguments?.getString("session")) ?: com.sfary.namaa.adhkar.AdhkarSessionKind.MORNING
                com.sfary.namaa.ui.adhkar.AdhkarSessionScreen(navController, kind)
            }
            composable(Routes.NOTES_ORGANIZE) { OrganizeScreen(navController) }
            composable(Routes.NOTE_EDITOR) { entry -> NoteEditorScreen(navController, entry.longArg("id")) }
            composable(Routes.PENDING) { entry ->
                val module = enumOrNull<Module>(entry.arguments?.getString("module")) ?: Module.NOTES
                PendingModuleScreen(module.title, module.phase, onBack = { navController.popBackStack() })
            }
        }
    }
}

fun NavHostController.navigateTopLevel(route: String) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

fun NavBackStackEntry.longArg(name: String): Long = arguments?.getString(name)?.toLongOrNull() ?: 0L
