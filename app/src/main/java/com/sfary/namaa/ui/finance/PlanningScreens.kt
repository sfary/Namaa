package com.sfary.namaa.ui.finance

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.sfary.namaa.data.db.entity.BudgetEntity
import com.sfary.namaa.data.db.entity.BudgetPeriod
import com.sfary.namaa.data.db.entity.CategoryEntity
import com.sfary.namaa.data.db.entity.CategoryKind
import com.sfary.namaa.data.db.entity.CostType
import com.sfary.namaa.data.db.entity.Frequency
import com.sfary.namaa.data.db.entity.ScheduledTransactionEntity
import com.sfary.namaa.data.db.entity.TxType
import com.sfary.namaa.data.repo.FinanceRepository
import com.sfary.namaa.data.repo.ValidationException
import com.sfary.namaa.domain.money.CurrencyRules
import com.sfary.namaa.domain.money.MoneyParser
import com.sfary.namaa.ui.LocalFormatters
import com.sfary.namaa.ui.LocalSettings
import com.sfary.namaa.ui.appContainer
import com.sfary.namaa.ui.components.ChipRow
import com.sfary.namaa.ui.components.ConfirmDialog
import com.sfary.namaa.ui.components.DateField
import com.sfary.namaa.ui.components.DropdownField
import com.sfary.namaa.ui.components.EmptyState
import com.sfary.namaa.ui.components.FormTextField
import com.sfary.namaa.ui.components.MoneyField
import com.sfary.namaa.ui.components.NamaaTopBar
import com.sfary.namaa.ui.components.SectionCard
import com.sfary.namaa.ui.components.SegmentedChoice
import com.sfary.namaa.ui.components.SettingsRow
import com.sfary.namaa.ui.components.SwitchRow
import com.sfary.namaa.ui.components.ThinDivider
import com.sfary.namaa.ui.components.parsedMinor
import com.sfary.namaa.ui.containerViewModel
import com.sfary.namaa.ui.navigation.Routes
import com.sfary.namaa.ui.settings.currencyLabel
import com.sfary.namaa.ui.theme.Spacing
import kotlinx.coroutines.launch

// ---------------- Categories ----------------

@Composable
fun CategoriesScreen(nav: NavController) {
    val repo = appContainer().financeRepository
    var kind by rememberSaveable { mutableStateOf(CategoryKind.EXPENSE) }
    val categories by repo.observeCategories(kind, includeArchived = true).collectAsStateWithLifecycle(emptyList())
    var editing by remember { mutableStateOf<CategoryEntity?>(null) }
    var deleting by remember { mutableStateOf<CategoryEntity?>(null) }
    val scope = rememberCoroutineScope()
    Scaffold(
        topBar = { NamaaTopBar(stringResource(R.string.fin_categories), onBack = { nav.popBackStack() }) },
        floatingActionButton = { FloatingActionButton(onClick = { editing = CategoryEntity(kind = kind, costType = if (kind == CategoryKind.EXPENSE) CostType.VARIABLE else null) }) { Icon(Icons.Filled.Add, stringResource(R.string.fin_new_category)) } },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            SegmentedChoice(listOf(CategoryKind.EXPENSE, CategoryKind.INCOME), kind, { stringResource(if (it == CategoryKind.INCOME) R.string.fin_income else R.string.fin_expenses) }, { kind = it })
            SectionCard {
                categories.forEachIndexed { i, c ->
                    if (i > 0) ThinDivider()
                    SettingsRow(
                        categoryName(c),
                        listOfNotNull(c.costType?.let { costTypeLabel(it) }, if (c.isArchived) stringResource(R.string.fin_archived) else null).joinToString(" · ").ifEmpty { null },
                        onClick = { editing = c },
                        trailing = { IconButton(onClick = { deleting = c }) { Icon(Icons.Filled.Delete, stringResource(R.string.action_delete)) } },
                    )
                }
            }
        }
    }
    editing?.let { c ->
        var name by remember(c) { mutableStateOf(c.name ?: "") }
        var cost by remember(c) { mutableStateOf(c.costType) }
        var archived by remember(c) { mutableStateOf(c.isArchived) }
        val placeholder = if (c.systemKey != null) categoryName(c.systemKey, null) else ""
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text(stringResource(if (c.id == 0L) R.string.fin_new_category else R.string.action_edit)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    androidx.compose.material3.OutlinedTextField(name, { name = it }, label = { Text(stringResource(R.string.fin_category_name)) },
                        placeholder = { Text(placeholder) }, singleLine = true)
                    if (c.kind == CategoryKind.EXPENSE) ChipRow(CostType.entries, cost, { costTypeLabel(it) }) { cost = it }
                    if (c.id != 0L) SwitchRow(stringResource(R.string.fin_archived), archived, { archived = it })
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch { runCatching { repo.saveCategory(c.copy(name = name.ifBlank { null }, costType = cost, isArchived = archived)) } }
                    editing = null
                }) { Text(stringResource(R.string.action_save)) }
            },
            dismissButton = { TextButton(onClick = { editing = null }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
    deleting?.let { c ->
        ConfirmDialog(categoryName(c), stringResource(R.string.fin_delete_category_confirm), stringResource(R.string.action_delete), true,
            { scope.launch { repo.deleteCategory(c.id) } }, { deleting = null })
    }
}

// ---------------- Budgets ----------------

@Composable
fun BudgetsScreen(nav: NavController) {
    val c = appContainer()
    val budgets by c.financeRepository.observeBudgets(c.time.today()).collectAsStateWithLifecycle(null)
    Scaffold(
        topBar = { NamaaTopBar(stringResource(R.string.fin_budgets), onBack = { nav.popBackStack() }) },
        floatingActionButton = { FloatingActionButton(onClick = { nav.navigate(Routes.budgetEditor(0)) }, modifier = Modifier.testTag("new_budget")) { Icon(Icons.Filled.Add, stringResource(R.string.fin_new_budget)) } },
    ) { padding ->
        val list = budgets ?: return@Scaffold
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            if (list.isEmpty()) EmptyState(Icons.Filled.PieChart, stringResource(R.string.fin_no_budgets))
            list.groupBy { it.budget.period }.forEach { (period, items) ->
                SectionCard(title = budgetPeriodLabel(period)) {
                    items.forEach { b ->
                        Column(Modifier.fillMaxWidth().clickable { nav.navigate(Routes.budgetEditor(b.budget.id)) }.padding(vertical = Spacing.sm).testTag("budget_${b.budget.id}")) {
                            BudgetRow(b)
                        }
                    }
                }
            }
        }
    }
}


class BudgetEditorViewModel(private val repo: FinanceRepository, val id: Long, defaultCurrency: String) : ViewModel() {
    var name by mutableStateOf("")
    var period by mutableStateOf(BudgetPeriod.MONTHLY)
    var categoryId by mutableStateOf<Long?>(null)
    var amount by mutableStateOf("")
    var currency by mutableStateOf(defaultCurrency)
    var alert by mutableStateOf("80")
    var active by mutableStateOf(true)
    var error by mutableStateOf<Int?>(null); private set
    private var original: BudgetEntity? = null

    init {
        if (id != 0L) viewModelScope.launch {
            repo.budget(id)?.let { b ->
                original = b; name = b.name; period = b.period; categoryId = b.categoryId; currency = b.currency
                amount = MoneyParser.toEditable(b.amountMinor, b.currency); alert = b.alertPercent.toString(); active = b.isActive
            }
        }
    }

    suspend fun save(): Boolean {
        error = null
        val minor = parsedMinor(amount, currency) ?: run { error = R.string.fin_error_amount; return false }
        val pct = alert.trim().toIntOrNull() ?: run { error = R.string.fin_error_alert; return false }
        return try {
            val base = original ?: BudgetEntity(name = "", period = period, amountMinor = minor, currency = currency, createdAt = 0, updatedAt = 0)
            repo.saveBudget(base.copy(name = name, period = period, categoryId = categoryId, amountMinor = minor, currency = currency, alertPercent = pct, isActive = active))
            true
        } catch (e: ValidationException) { error = e.messageRes; false }
    }

    fun delete(done: () -> Unit) = viewModelScope.launch { repo.deleteBudget(id); done() }
}

@Composable
fun BudgetEditorScreen(nav: NavController, id: Long) {
    val primary = LocalSettings.current.primaryCurrency
    val vm = containerViewModel(key = "budget-$id") { BudgetEditorViewModel(it.financeRepository, id, primary) }
    val categories by appContainer().financeRepository.observeCategories(CategoryKind.EXPENSE).collectAsStateWithLifecycle(emptyList())
    val scope = rememberCoroutineScope()
    var confirm by rememberSaveable { mutableStateOf(false) }
    Scaffold(topBar = {
        NamaaTopBar(stringResource(if (id == 0L) R.string.fin_new_budget else R.string.fin_edit_budget), onBack = { nav.popBackStack() }) {
            if (id != 0L) IconButton(onClick = { confirm = true }) { Icon(Icons.Filled.Delete, stringResource(R.string.action_delete)) }
            TextButton(onClick = { scope.launch { if (vm.save()) nav.popBackStack() } }, modifier = Modifier.testTag("save_budget")) { Text(stringResource(R.string.action_save)) }
        }
    }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).imePadding().verticalScroll(rememberScrollState()).padding(Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            FormTextField(vm.name, { vm.name = it }, stringResource(R.string.fin_budget_name))
            SegmentedChoice(BudgetPeriod.entries, vm.period, { budgetPeriodLabel(it) }, { vm.period = it })
            val none = CategoryEntity(id = 0, kind = CategoryKind.EXPENSE)
            DropdownField(stringResource(R.string.fin_category), listOf(none) + categories, categories.firstOrNull { it.id == vm.categoryId } ?: none,
                { if (it.id == 0L) stringResource(R.string.fin_budget_all_expenses) else categoryName(it) }, { vm.categoryId = it.id.takeIf { id -> id != 0L } })
            DropdownField(stringResource(R.string.fin_currency), CurrencyRules.allCodes(), vm.currency, { currencyLabel(it) }, { vm.currency = it }, searchable = true, searchText = { currencyLabel(it) })
            MoneyField(stringResource(R.string.fin_planned), vm.amount, { vm.amount = it }, vm.currency, testTag = "budget_amount")
            FormTextField(vm.alert, { vm.alert = it }, stringResource(R.string.fin_budget_alert), keyboardType = KeyboardType.Number)
            vm.error?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error) }
        }
    }
    if (confirm) ConfirmDialog(stringResource(R.string.confirm_delete_title), stringResource(R.string.confirm_delete_body), stringResource(R.string.action_delete), true,
        { vm.delete { nav.popBackStack() } }, { confirm = false })
}

// ---------------- Recurring income & bills ----------------

@Composable
fun RecurringScreen(nav: NavController) {
    val c = appContainer()
    val items by c.financeRepository.observeScheduled().collectAsStateWithLifecycle(null)
    val scope = rememberCoroutineScope()
    val f = LocalFormatters.current
    Scaffold(
        topBar = { NamaaTopBar(stringResource(R.string.fin_recurring), onBack = { nav.popBackStack() }) },
        floatingActionButton = { FloatingActionButton(onClick = { nav.navigate(Routes.recurringEditor(0)) }, modifier = Modifier.testTag("new_recurring")) { Icon(Icons.Filled.Add, stringResource(R.string.fin_new_recurring)) } },
    ) { padding ->
        val list = items ?: return@Scaffold
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            if (list.isEmpty()) EmptyState(Icons.Filled.Repeat, stringResource(R.string.fin_no_recurring))
            list.forEach { r ->
                SectionCard(onClick = { nav.navigate(Routes.recurringEditor(r.item.id)) }) {
                    if (r.item.isActive) UpcomingRow(r, c.time.today(), onDone = { scope.launch { runCatching { c.financeRepository.markScheduledDone(r.item.id, c.time.today()) } } })
                    else Row { Text(r.item.title, Modifier.weight(1f)); Text(stringResource(R.string.fin_inactive), color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    Text(
                        listOf(frequencyLabel(r.item.frequency) + if (r.item.interval > 1) " ×${f.number(r.item.interval.toLong())}" else "", r.accountName,
                            categoryName(r.categoryKey, r.categoryName)).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (r.item.isActive) TextButton(onClick = { scope.launch { c.financeRepository.skipScheduled(r.item.id) } }) { Text(stringResource(R.string.fin_skip)) }
                }
            }
        }
    }
}

class RecurringEditorViewModel(private val repo: FinanceRepository, time: TimeProvider, val id: Long) : ViewModel() {
    var title by mutableStateOf("")
    var type by mutableStateOf(TxType.EXPENSE)
    var amount by mutableStateOf("")
    var accountId by mutableStateOf<Long?>(null)
    var categoryId by mutableStateOf<Long?>(null)
    var frequency by mutableStateOf(Frequency.MONTHLY)
    var interval by mutableStateOf("1")
    var nextDue by mutableStateOf(time.today())
    var endDate by mutableStateOf<java.time.LocalDate?>(null)
    var remindDays by mutableStateOf("1")
    var isBill by mutableStateOf(true)
    var active by mutableStateOf(true)
    var error by mutableStateOf<Int?>(null); private set
    private var original: ScheduledTransactionEntity? = null
    val accounts = repo.observeAccounts()

    init {
        viewModelScope.launch {
            if (id != 0L) repo.scheduled(id)?.let { s ->
                original = s; title = s.title; type = s.type; amount = MoneyParser.toEditable(s.amountMinor, s.currency); accountId = s.accountId
                categoryId = s.categoryId; frequency = s.frequency; interval = s.interval.toString(); nextDue = s.nextDueDate; endDate = s.endDate
                remindDays = s.remindDaysBefore?.toString() ?: ""; isBill = s.isBill; active = s.isActive
            } else accountId = repo.accounts().firstOrNull { !it.account.isArchived }?.account?.id
        }
    }

    suspend fun save(currency: String): Boolean {
        error = null
        val minor = parsedMinor(amount, currency) ?: run { error = R.string.fin_error_amount; return false }
        val acc = accountId ?: run { error = R.string.fin_error_account; return false }
        val every = interval.trim().toIntOrNull() ?: run { error = R.string.fin_error_interval; return false }
        return try {
            val base = original ?: ScheduledTransactionEntity(title = "", type = type, amountMinor = minor, currency = currency, accountId = acc,
                frequency = frequency, nextDueDate = nextDue, createdAt = 0, updatedAt = 0)
            repo.saveScheduled(base.copy(title = title, type = type, amountMinor = minor, accountId = acc, categoryId = categoryId, frequency = frequency,
                interval = every, nextDueDate = nextDue, endDate = endDate, remindDaysBefore = remindDays.trim().toIntOrNull(), isBill = isBill && type == TxType.EXPENSE, isActive = active))
            true
        } catch (e: ValidationException) { error = e.messageRes; false }
    }

    fun delete(done: () -> Unit) = viewModelScope.launch { repo.deleteScheduled(id); done() }
}

@Composable
fun RecurringEditorScreen(nav: NavController, id: Long) {
    val vm = containerViewModel(key = "rec-$id") { RecurringEditorViewModel(it.financeRepository, it.time, id) }
    val accounts by vm.accounts.collectAsStateWithLifecycle(emptyList())
    val categories by appContainer().financeRepository.observeCategories().collectAsStateWithLifecycle(emptyList())
    val scope = rememberCoroutineScope()
    var confirm by rememberSaveable { mutableStateOf(false) }
    val currency = accounts.firstOrNull { it.account.id == vm.accountId }?.account?.currency ?: LocalSettings.current.primaryCurrency
    Scaffold(topBar = {
        NamaaTopBar(stringResource(if (id == 0L) R.string.fin_new_recurring else R.string.fin_edit_recurring), onBack = { nav.popBackStack() }) {
            if (id != 0L) IconButton(onClick = { confirm = true }) { Icon(Icons.Filled.Delete, stringResource(R.string.action_delete)) }
            TextButton(onClick = { scope.launch { if (vm.save(currency)) nav.popBackStack() } }, modifier = Modifier.testTag("save_recurring")) { Text(stringResource(R.string.action_save)) }
        }
    }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).imePadding().verticalScroll(rememberScrollState()).padding(Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            SegmentedChoice(listOf(TxType.EXPENSE, TxType.INCOME), vm.type, { txTypeLabel(it) }, { vm.type = it; vm.categoryId = null })
            FormTextField(vm.title, { vm.title = it }, stringResource(R.string.fin_recurring_title), Modifier.testTag("recurring_title"))
            MoneyField(stringResource(R.string.fin_amount), vm.amount, { vm.amount = it }, currency, testTag = "recurring_amount")
            DropdownField(stringResource(R.string.fin_account), accounts, accounts.firstOrNull { it.account.id == vm.accountId }, { "${it.account.name} (${it.account.currency})" }, { vm.accountId = it.account.id })
            val kind = if (vm.type == TxType.INCOME) CategoryKind.INCOME else CategoryKind.EXPENSE
            val options = categories.filter { it.kind == kind }
            DropdownField(stringResource(R.string.fin_category), options, options.firstOrNull { it.id == vm.categoryId }, { categoryName(it) }, { vm.categoryId = it.id }, placeholder = stringResource(R.string.fin_uncategorized))
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                DropdownField(stringResource(R.string.fin_frequency), Frequency.entries, vm.frequency, { frequencyLabel(it) }, { vm.frequency = it }, Modifier.weight(1f))
                FormTextField(vm.interval, { vm.interval = it }, stringResource(R.string.fin_interval), Modifier.weight(1f), keyboardType = KeyboardType.Number)
            }
            DateField(stringResource(R.string.fin_next_due), vm.nextDue, { vm.nextDue = it ?: vm.nextDue })
            DateField(stringResource(R.string.fin_end_date), vm.endDate, { vm.endDate = it }, clearable = true)
            FormTextField(vm.remindDays, { vm.remindDays = it }, stringResource(R.string.fin_remind_days), keyboardType = KeyboardType.Number)
            if (vm.type == TxType.EXPENSE) SwitchRow(stringResource(R.string.fin_is_bill), vm.isBill, { vm.isBill = it })
            vm.error?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error) }
        }
    }
    if (confirm) ConfirmDialog(stringResource(R.string.confirm_delete_title), stringResource(R.string.confirm_delete_body), stringResource(R.string.action_delete), true,
        { vm.delete { nav.popBackStack() } }, { confirm = false })
}
