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

    /** Route that opens a linked record of any type. */
    fun open(type: OwnerType, id: Long): String = when (type) {
        OwnerType.NOTE -> noteEditor(id)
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
    GOALS(R.string.module_goals, Icons.Filled.Flag, 4, null),
    PROJECTS(R.string.module_projects, Icons.Filled.Work, 6, null),
    DOCUMENTS(R.string.module_documents, Icons.Filled.Folder, 6, null),
    ASSETS(R.string.module_assets, Icons.Filled.Inventory2, 6, null),
    REPORTS(R.string.module_reports, Icons.Filled.Assessment, 7, null),
}
