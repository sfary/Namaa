package com.sfary.namaa.ui.goals

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavController
import com.sfary.namaa.R
import com.sfary.namaa.core.TimeProvider
import com.sfary.namaa.data.db.dao.AccountWithBalance
import com.sfary.namaa.data.db.entity.GoalCategory
import com.sfary.namaa.data.db.entity.GoalEntity
import com.sfary.namaa.data.db.entity.GoalProgressMode
import com.sfary.namaa.data.db.entity.GoalStatus
import com.sfary.namaa.data.db.entity.Priority
import com.sfary.namaa.data.repo.PlanningRepository
import com.sfary.namaa.data.repo.ValidationException
import com.sfary.namaa.domain.money.CurrencyRules
import com.sfary.namaa.domain.money.MoneyParser
import com.sfary.namaa.ui.LocalSettings
import com.sfary.namaa.ui.appContainer
import com.sfary.namaa.ui.components.ChipRow
import com.sfary.namaa.ui.components.ConfirmDialog
import com.sfary.namaa.ui.components.DateField
import com.sfary.namaa.ui.components.DropdownField
import com.sfary.namaa.ui.components.FormTextField
import com.sfary.namaa.ui.components.MoneyField
import com.sfary.namaa.ui.components.NamaaTopBar
import com.sfary.namaa.ui.components.parsedMinor
import com.sfary.namaa.ui.containerViewModel
import com.sfary.namaa.ui.navigation.Routes
import com.sfary.namaa.ui.planner.goalCategoryLabel
import com.sfary.namaa.ui.planner.goalStatusLabel
import com.sfary.namaa.ui.planner.priorityLabel
import com.sfary.namaa.ui.planner.progressModeLabel
import com.sfary.namaa.ui.settings.currencyLabel
import com.sfary.namaa.ui.theme.Spacing
import kotlinx.coroutines.launch

class GoalEditorViewModel(private val repo: PlanningRepository, time: TimeProvider, val id: Long, defaultCurrency: String) : ViewModel() {
    var title by mutableStateOf("")
    var description by mutableStateOf("")
    var category by mutableStateOf(GoalCategory.PERSONAL)
    var customCategory by mutableStateOf("")
    var priority by mutableStateOf(Priority.MEDIUM)
    var status by mutableStateOf(GoalStatus.ACTIVE)
    var start by mutableStateOf(time.today())
    var target by mutableStateOf<java.time.LocalDate?>(null)
    var mode by mutableStateOf(GoalProgressMode.MILESTONES)
    var manual by mutableStateOf(0f)
    var targetValue by mutableStateOf("")
    var currentValue by mutableStateOf("0")
    var unit by mutableStateOf("")
    var currency by mutableStateOf(defaultCurrency)
    var linkedAccountId by mutableStateOf<Long?>(null)
    var error by mutableStateOf<Int?>(null); private set
    private var original: GoalEntity? = null

    init {
        if (id != 0L) viewModelScope.launch {
            repo.goal(id)?.let { g ->
                original = g; title = g.title; description = g.description; category = g.category; customCategory = g.customCategory ?: ""
                priority = g.priority; status = g.status; start = g.startDate; target = g.targetDate; mode = g.progressMode; manual = g.manualProgress.toFloat()
                unit = g.unit ?: ""; currency = g.currency ?: currency; linkedAccountId = g.linkedAccountId
                val money = g.progressMode == GoalProgressMode.FINANCIAL
                targetValue = g.targetValue?.let { if (money) MoneyParser.toEditable(it, currency) else it.toString() } ?: ""
                currentValue = if (money) MoneyParser.toEditable(g.currentValue, currency) else g.currentValue.toString()
            }
        }
    }

    suspend fun save(accounts: List<AccountWithBalance>): Long? {
        error = null
        val money = mode == GoalProgressMode.FINANCIAL
        val cur = accounts.firstOrNull { it.account.id == linkedAccountId }?.account?.currency ?: currency
        fun num(s: String) = if (money) parsedMinor(s.ifBlank { "0" }, cur) else MoneyParser.normalizeDigits(s.ifBlank { "0" }).trim().toLongOrNull()
        val needsTarget = mode == GoalProgressMode.TARGET_VALUE || money
        val tv = if (needsTarget) num(targetValue) ?: run { error = R.string.goal_error_target; return null } else null
        val cv = if (needsTarget) num(currentValue) ?: run { error = R.string.fin_error_amount; return null } else 0L
        val base = original ?: GoalEntity(title = "", category = category, startDate = start, createdAt = 0, updatedAt = 0)
        return try {
            repo.saveGoal(base.copy(title = title, description = description, category = category, customCategory = customCategory.ifBlank { null },
                priority = priority, status = status, startDate = start, targetDate = target, progressMode = mode, manualProgress = manual.toInt(),
                targetValue = tv, currentValue = cv, unit = unit.ifBlank { null }, currency = if (money) cur else null,
                linkedAccountId = if (money) linkedAccountId else null))
        } catch (e: ValidationException) { error = e.messageRes; null }
    }

    fun delete(done: () -> Unit) = viewModelScope.launch { repo.deleteGoal(id); done() }
}

@Composable
fun GoalEditorScreen(nav: NavController, id: Long) {
    val primary = LocalSettings.current.primaryCurrency
    val vm = containerViewModel(key = "goal-$id") { GoalEditorViewModel(it.planningRepository, it.time, id, primary) }
    val accounts by appContainer().financeRepository.observeAccounts().collectAsStateWithLifecycle(emptyList())
    val scope = rememberCoroutineScope()
    var confirm by rememberSaveable { mutableStateOf(false) }
    Scaffold(topBar = {
        NamaaTopBar(stringResource(if (id == 0L) R.string.goal_new else R.string.goal_edit), onBack = { nav.popBackStack() }) {
            if (id != 0L) IconButton(onClick = { confirm = true }) { Icon(Icons.Filled.Delete, stringResource(R.string.action_delete)) }
            TextButton(onClick = { scope.launch { vm.save(accounts)?.let { newId -> nav.popBackStack(); if (id == 0L) nav.navigate(Routes.goalDetail(newId)) } } },
                modifier = Modifier.testTag("save_goal")) { Text(stringResource(R.string.action_save)) }
        }
    }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).imePadding().verticalScroll(rememberScrollState()).padding(Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            FormTextField(vm.title, { vm.title = it }, stringResource(R.string.goal_title), Modifier.testTag("goal_title"))
            FormTextField(vm.description, { vm.description = it }, stringResource(R.string.goal_description), singleLine = false, minLines = 2)
            DropdownField(stringResource(R.string.goal_category), GoalCategory.entries, vm.category, { goalCategoryLabel(it) }, {
                vm.category = it
                if (it == GoalCategory.FINANCIAL && vm.mode == GoalProgressMode.MILESTONES && vm.targetValue.isBlank()) vm.mode = GoalProgressMode.FINANCIAL
            })
            if (vm.category == GoalCategory.CUSTOM) FormTextField(vm.customCategory, { vm.customCategory = it }, stringResource(R.string.goal_custom_category))
            Text(stringResource(R.string.priority), style = MaterialTheme.typography.labelLarge)
            ChipRow(Priority.entries, vm.priority, { priorityLabel(it) }) { vm.priority = it }
            DropdownField(stringResource(R.string.status), GoalStatus.entries, vm.status, { goalStatusLabel(it) }, { vm.status = it })
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                DateField(stringResource(R.string.goal_start_date), vm.start, { vm.start = it ?: vm.start }, Modifier.weight(1f))
                DateField(stringResource(R.string.goal_target_date), vm.target, { vm.target = it }, Modifier.weight(1f), clearable = true)
            }
            DropdownField(stringResource(R.string.goal_progress_mode), GoalProgressMode.entries, vm.mode, { progressModeLabel(it) }, { vm.mode = it })
            when (vm.mode) {
                GoalProgressMode.MANUAL -> {
                    FormTextField(vm.manual.toInt().toString(), { t -> vm.manual = (MoneyParser.normalizeDigits(t).trim().toIntOrNull() ?: 0).coerceIn(0, 100).toFloat() },
                        stringResource(R.string.goal_progress), keyboardType = KeyboardType.Number, suffix = "%")
                }
                GoalProgressMode.TARGET_VALUE -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        FormTextField(vm.currentValue, { vm.currentValue = it }, stringResource(R.string.goal_current_value), Modifier.weight(1f), keyboardType = KeyboardType.Number)
                        FormTextField(vm.targetValue, { vm.targetValue = it }, stringResource(R.string.goal_target_value), Modifier.weight(1f).testTag("goal_target"), keyboardType = KeyboardType.Number)
                    }
                    FormTextField(vm.unit, { vm.unit = it }, stringResource(R.string.goal_unit))
                }
                GoalProgressMode.FINANCIAL -> {
                    val none: AccountWithBalance? = null
                    DropdownField(stringResource(R.string.goal_linked_account), listOf(none) + accounts, accounts.firstOrNull { it.account.id == vm.linkedAccountId },
                        { it?.let { a -> "${a.account.name} (${a.account.currency})" } ?: stringResource(R.string.none) },
                        { vm.linkedAccountId = it?.account?.id; it?.let { a -> vm.currency = a.account.currency } }, placeholder = stringResource(R.string.none))
                    Text(stringResource(R.string.goal_linked_account_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (vm.linkedAccountId == null) DropdownField(stringResource(R.string.fin_currency), CurrencyRules.allCodes(), vm.currency, { currencyLabel(it) }, { vm.currency = it },
                        searchable = true, searchText = { currencyLabel(it) })
                    MoneyField(stringResource(R.string.goal_target_amount), vm.targetValue, { vm.targetValue = it }, vm.currency, testTag = "goal_target_amount")
                    if (vm.linkedAccountId == null) MoneyField(stringResource(R.string.goal_saved_amount), vm.currentValue, { vm.currentValue = it }, vm.currency, testTag = "goal_saved")
                }
                else -> Unit
            }
            vm.error?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("goal_error")) }
        }
    }
    if (confirm) ConfirmDialog(stringResource(R.string.confirm_delete_title), stringResource(R.string.goal_delete_confirm), stringResource(R.string.action_delete), true,
        { vm.delete { nav.popBackStack(Routes.GOALS, inclusive = false) } }, { confirm = false })
}
