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
import com.sfary.namaa.ui.home.HomeScreen
import com.sfary.namaa.ui.more.MoreScreen
import com.sfary.namaa.ui.notes.NoteEditorScreen
import com.sfary.namaa.ui.notes.NotesScreen
import com.sfary.namaa.ui.notes.OrganizeScreen
import androidx.navigation.NavBackStackEntry
import com.sfary.namaa.ui.more.PendingModuleScreen
import com.sfary.namaa.ui.settings.DataStatementScreen
import com.sfary.namaa.ui.settings.SettingsScreen

@Composable
fun NamaaRoot(navController: NavHostController = rememberNavController()) {
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route
    val showBottomBar = TopDestination.entries.any { it.route == currentRoute }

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
            composable(Routes.FINANCE) { PendingModuleScreen(com.sfary.namaa.R.string.nav_finance, 3, null) }
            composable(Routes.PLANNER) { PendingModuleScreen(com.sfary.namaa.R.string.nav_planner, 4, null) }
            composable(Routes.CALENDAR) { PendingModuleScreen(com.sfary.namaa.R.string.nav_calendar, 5, null) }
            composable(Routes.MORE) { MoreScreen(navController) }
            composable(Routes.SETTINGS) { SettingsScreen(navController) }
            composable(Routes.ABOUT) { AboutScreen(onBack = { navController.popBackStack() }) }
            composable(Routes.DATA_STATEMENT) { DataStatementScreen(onBack = { navController.popBackStack() }) }
            composable(Routes.NOTES) { NotesScreen(navController) }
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
