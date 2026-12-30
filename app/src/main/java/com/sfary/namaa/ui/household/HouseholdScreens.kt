package com.sfary.namaa.ui.household

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.sfary.namaa.R
import com.sfary.namaa.data.db.dao.AccountWithBalance
import com.sfary.namaa.data.db.entity.CategoryEntity
import com.sfary.namaa.data.db.entity.CategoryKind
import com.sfary.namaa.data.db.entity.ChoreEntity
import com.sfary.namaa.data.db.entity.ShoppingItemEntity
import com.sfary.namaa.data.repo.ChoreView
import com.sfary.namaa.data.repo.ValidationException
import com.sfary.namaa.domain.home.ChoreFreq
import com.sfary.namaa.domain.home.Chores
import com.sfary.namaa.domain.home.Shopping
import com.sfary.namaa.ui.LocalFormatters
import com.sfary.namaa.ui.LocalSettings
import com.sfary.namaa.ui.appContainer
import com.sfary.namaa.ui.components.ConfirmDialog
import com.sfary.namaa.ui.components.DateField
import com.sfary.namaa.ui.components.DropdownField
import com.sfary.namaa.ui.components.EmptyState
import com.sfary.namaa.ui.components.FormTextField
import com.sfary.namaa.ui.components.MoneyField
import com.sfary.namaa.ui.components.NamaaTopBar
import com.sfary.namaa.ui.components.SectionCard
import com.sfary.namaa.ui.components.SwitchRow
import com.sfary.namaa.ui.components.TimeField
import com.sfary.namaa.ui.components.negativeColor
import com.sfary.namaa.ui.components.parsedMinor
import com.sfary.namaa.ui.finance.categoryName
import com.sfary.namaa.ui.navigation.Routes
import com.sfary.namaa.ui.theme.Spacing
import kotlinx.coroutines.launch
import java.time.LocalTime
import java.time.temporal.ChronoUnit

@Composable
fun choreFreqLabel(f: ChoreFreq): String = stringResource(
    when (f) { ChoreFreq.DAILY -> R.string.chore_daily; ChoreFreq.WEEKLY -> R.string.chore_weekly; ChoreFreq.MONTHLY -> R.string.chore_monthly },
)

@Composable
fun HouseholdScreen(nav: NavController) {
    var tab by rememberSaveable { mutableStateOf(0) }
    Scaffold(
        topBar = { NamaaTopBar(stringResource(R.string.module_household), onBack = { nav.popBackStack() }) },
        floatingActionButton = {
            if (tab == 1) FloatingActionButton(onClick = { nav.navigate(Routes.choreEditor(0)) }, modifier = Modifier.testTag("chore_add")) { Icon(Icons.Filled.Add, stringResource(R.string.chore_new)) }
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            PrimaryTabRow(selectedTabIndex = tab) {
                Tab(tab == 0, { tab = 0 }, text = { Text(stringResource(R.string.home_shopping)) }, modifier = Modifier.testTag("tab_shopping"))
                Tab(tab == 1, { tab = 1 }, text = { Text(stringResource(R.string.home_chores)) }, modifier = Modifier.testTag("tab_chores"))
            }
            if (tab == 0) ShoppingTab() else ChoresTab(nav)
        }
    }
}

// ------------------------------------------------------------------ Shopping

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ShoppingTab() {
    val c = appContainer()
    val f = LocalFormatters.current
    val repo = c.householdRepository
    val lists by remember { repo.observeLists() }.collectAsStateWithLifecycle(null)
    val favorites by remember { repo.observeFavoriteNames() }.collectAsStateWithLifecycle(emptyList())
    val scope = rememberCoroutineScope()
    val defaultName = stringResource(R.string.home_default_list)
    var selected by rememberSaveable { mutableStateOf<Long?>(null) }
    var newList by remember { mutableStateOf(false) }
    var purchase by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val all = lists ?: return
    // A first list is created for the user so they can start adding items straight away.
    LaunchedEffect(all.isEmpty()) { if (all.isEmpty()) selected = repo.createList(defaultName) }
    val current = all.firstOrNull { it.list.id == selected } ?: all.firstOrNull()
    val listId = current?.list?.id ?: return
    val items by remember(listId) { repo.observeItems(listId) }.collectAsStateWithLifecycle(emptyList())
    val currency = LocalSettings.current.primaryCurrency
    var name by rememberSaveable { mutableStateOf("") }
    var qty by rememberSaveable { mutableStateOf("") }
    var price by rememberSaveable { mutableStateOf("") }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                all.forEach { l ->
                    FilterChip(selected = l.list.id == listId, onClick = { selected = l.list.id },
                        label = { Text(l.list.name + if (l.remaining > 0) " (${f.number(l.remaining.toLong())})" else "") })
                }
                AssistChip(onClick = { newList = true }, label = { Text(stringResource(R.string.home_new_list)) }, leadingIcon = { Icon(Icons.Filled.Add, null) })
            }
        }
        item {
            SectionCard {
                OutlinedTextField(name, { name = it }, label = { Text(stringResource(R.string.home_item)) }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("item_name"))
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(qty, { qty = it }, label = { Text(stringResource(R.string.home_quantity)) }, singleLine = true, modifier = Modifier.weight(1f))
                    MoneyField(stringResource(R.string.home_price), price, { price = it }, currency, Modifier.weight(1f), testTag = "item_price")
                }
                Button(onClick = {
                    scope.launch {
                        runCatching { repo.addItem(listId, name, qty, parsedMinor(price, currency), currency) }.onSuccess { name = ""; qty = ""; price = "" }
                    }
                }, enabled = name.isNotBlank(), modifier = Modifier.fillMaxWidth().testTag("item_add")) { Text(stringResource(R.string.action_add)) }
                if (favorites.isNotEmpty()) {
                    Text(stringResource(R.string.home_favorites), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = Spacing.sm))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                        favorites.forEach { fav -> AssistChip(onClick = { scope.launch { runCatching { repo.addItem(listId, fav) } } }, label = { Text(fav) }) }
                    }
                }
            }
        }
        if (items.isEmpty()) item { Text(stringResource(R.string.home_list_empty), color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(Spacing.sm)) }
        items(items, key = { it.id }) { item -> ItemRow(item, onCheck = { scope.launch { repo.setChecked(item.id, it) } },
            onFavorite = { scope.launch { repo.setFavorite(item.id, !item.isFavorite) } }, onDelete = { scope.launch { repo.deleteItem(item.id) } }) }
        item {
            val checked = items.filter { it.isChecked }
            if (checked.isNotEmpty()) Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm), modifier = Modifier.padding(top = Spacing.md)) {
                Shopping.totals(checked.map { it.priceMinor to it.currency }).forEach { (cur, total) ->
                    Text(stringResource(R.string.home_checked_total, f.money(total, cur)), style = MaterialTheme.typography.titleSmall)
                }
                Button(onClick = { purchase = true }, modifier = Modifier.fillMaxWidth().testTag("record_purchase")) { Text(stringResource(R.string.home_record_purchase)) }
                OutlinedButton(onClick = { scope.launch { repo.clearBought(listId) } }, modifier = Modifier.fillMaxWidth().testTag("clear_bought")) { Text(stringResource(R.string.home_clear_bought)) }
            }
            if (all.size > 1) TextButton(onClick = { confirmDelete = true }) { Text(stringResource(R.string.home_delete_list), color = MaterialTheme.colorScheme.error) }
        }
    }
    if (newList) NameDialog(stringResource(R.string.home_new_list), onDismiss = { newList = false }) { n -> newList = false; scope.launch { selected = repo.createList(n) } }
    if (purchase) PurchaseDialog(listId, items.filter { it.isChecked }, onDismiss = { purchase = false })
    if (confirmDelete) ConfirmDialog(stringResource(R.string.home_delete_list), stringResource(R.string.home_delete_list_body), stringResource(R.string.action_delete), true,
        { scope.launch { repo.deleteList(listId); selected = null } }, { confirmDelete = false })
}

@Composable
private fun ItemRow(item: ShoppingItemEntity, onCheck: (Boolean) -> Unit, onFavorite: () -> Unit, onDelete: () -> Unit) {
    val f = LocalFormatters.current
    Row(Modifier.fillMaxWidth().testTag("item_${item.id}"), verticalAlignment = Alignment.CenterVertically) {
        Checkbox(item.isChecked, onCheck, modifier = Modifier.testTag("item_check_${item.id}"))
        Column(Modifier.weight(1f)) {
            Text(item.name, textDecoration = if (item.isChecked) TextDecoration.LineThrough else null,
                color = if (item.isChecked) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface)
            val sub = listOfNotNull(item.quantity.takeIf { it.isNotBlank() }, if (item.priceMinor != null && item.currency != null) f.money(item.priceMinor, item.currency) else null)
            if (sub.isNotEmpty()) Text(sub.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        IconButton(onClick = onFavorite) { Icon(if (item.isFavorite) Icons.Filled.Star else Icons.Filled.StarBorder, stringResource(R.string.home_favorite)) }
        IconButton(onClick = onDelete) { Icon(Icons.Filled.Delete, stringResource(R.string.action_delete)) }
    }
}

@Composable
private fun NameDialog(title: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss, title = { Text(title) },
        text = { OutlinedTextField(text, { text = it }, singleLine = true, modifier = Modifier.fillMaxWidth()) },
        confirmButton = { TextButton(onClick = { onConfirm(text) }, enabled = text.isNotBlank()) { Text(stringResource(R.string.action_ok)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

/** Records the ticked items as one expense: account, amount (prefilled from prices) and category. */
@Composable
private fun PurchaseDialog(listId: Long, checked: List<ShoppingItemEntity>, onDismiss: () -> Unit) {
    val c = appContainer()
    val accounts by remember { c.financeRepository.observeAccounts() }.collectAsStateWithLifecycle(emptyList())
    val categories by remember { c.financeRepository.observeCategories(CategoryKind.EXPENSE) }.collectAsStateWithLifecycle(emptyList())
    val scope = rememberCoroutineScope()
    var account by remember { mutableStateOf<AccountWithBalance?>(null) }
    var category by remember { mutableStateOf<CategoryEntity?>(null) }
    var amount by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf<Int?>(null) }
    if (account == null) accounts.firstOrNull { !it.account.isArchived }?.let { a ->
        account = a
        Shopping.totals(checked.map { it.priceMinor to it.currency })[a.account.currency]?.let { amount = com.sfary.namaa.domain.money.MoneyParser.toEditable(it, a.account.currency) }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.home_record_purchase)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                if (accounts.isEmpty()) Text(stringResource(R.string.household_no_accounts))
                DropdownField(stringResource(R.string.fin_account), accounts, account, { "${it.account.name} (${it.account.currency})" }, { account = it })
                account?.let { a -> MoneyField(stringResource(R.string.fin_amount), amount, { amount = it }, a.account.currency, testTag = "purchase_amount") }
                DropdownField(stringResource(R.string.fin_category), listOf<CategoryEntity?>(null) + categories, category, { categoryName(it) }, { category = it },
                    placeholder = stringResource(R.string.fin_uncategorized))
                error?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val a = account ?: return@TextButton
                val minor = parsedMinor(amount, a.account.currency) ?: run { error = R.string.fin_error_amount; return@TextButton }
                scope.launch {
                    try { c.householdRepository.recordPurchase(listId, a.account.id, minor, category?.id); onDismiss() } catch (e: ValidationException) { error = e.messageRes }
                }
            }, enabled = account != null, modifier = Modifier.testTag("purchase_save")) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

// ------------------------------------------------------------------ Chores

@Composable
private fun ChoresTab(nav: NavController) {
    val c = appContainer()
    val f = LocalFormatters.current
    val repo = c.householdRepository
    val chores by remember { repo.observeChores() }.collectAsStateWithLifecycle(null)
    val scope = rememberCoroutineScope()
    val today = c.time.today()
    val list = chores ?: return
    if (list.isEmpty()) { EmptyState(Icons.Filled.CleaningServices, stringResource(R.string.home_chores), stringResource(R.string.chore_empty)); return }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        items(list, key = { it.chore.id }) { v -> ChoreCard(v, today, onOpen = { nav.navigate(Routes.choreEditor(v.chore.id)) }, onDone = { scope.launch { repo.markDone(v.chore.id) } }) }
    }
}

@Composable
private fun ChoreCard(v: ChoreView, today: java.time.LocalDate, onOpen: () -> Unit, onDone: () -> Unit) {
    val f = LocalFormatters.current
    val c = v.chore
    val days = ChronoUnit.DAYS.between(today, c.nextDue)
    val due = when {
        days < 0 -> stringResource(R.string.chore_overdue)
        days == 0L -> stringResource(R.string.fam_today)
        days == 1L -> stringResource(R.string.fam_tomorrow)
        else -> f.date(c.nextDue)
    }
    SectionCard(onClick = onOpen, modifier = Modifier.testTag("chore_${c.id}")) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(c.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(listOfNotNull(choreFreqLabel(c.freq), v.assignee?.let { stringResource(R.string.chore_turn_of, it.name) }).joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(due, style = MaterialTheme.typography.labelLarge, color = if (days <= 0) negativeColor() else MaterialTheme.colorScheme.primary)
            }
            if (c.isActive) Button(onClick = onDone, modifier = Modifier.testTag("chore_done_${c.id}")) { Text(stringResource(R.string.action_done)) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChoreEditorScreen(nav: NavController, id: Long) {
    val c = appContainer()
    val repo = c.householdRepository
    val members by remember { c.familyRepository.observeMembers() }.collectAsStateWithLifecycle(emptyList())
    val scope = rememberCoroutineScope()
    var loaded by rememberSaveable { mutableStateOf(id == 0L) }
    var title by rememberSaveable { mutableStateOf("") }
    var freq by rememberSaveable { mutableStateOf(ChoreFreq.WEEKLY) }
    var interval by rememberSaveable { mutableStateOf("1") }
    var next by rememberSaveable { mutableStateOf(c.time.today()) }
    val assignees = remember { mutableStateListOf<Long>() }
    var remind by rememberSaveable { mutableStateOf<Int?>(null) }
    var notes by rememberSaveable { mutableStateOf("") }
    var active by rememberSaveable { mutableStateOf(true) }
    var error by remember { mutableStateOf<Int?>(null) }
    var original by remember { mutableStateOf<ChoreEntity?>(null) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(id) {
        val ch = if (id != 0L) repo.chore(id) else null
        original = ch
        if (ch != null && !loaded) {
            title = ch.title; freq = ch.freq; interval = ch.interval.toString(); next = ch.nextDue; assignees.clear(); assignees.addAll(Chores.idsFromText(ch.assignees))
            remind = ch.remindMinutes; notes = ch.notes; active = ch.isActive
        }
        loaded = true
    }
    Scaffold(topBar = {
        NamaaTopBar(stringResource(if (id == 0L) R.string.chore_new else R.string.chore_edit), onBack = { nav.popBackStack() }) {
            if (id != 0L) IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Filled.Delete, stringResource(R.string.action_delete)) }
            TextButton(onClick = {
                scope.launch {
                    error = null
                    val n = interval.toIntOrNull() ?: run { error = R.string.med_error_units; return@launch }
                    try {
                        val base = original ?: ChoreEntity(title = "", anchorDate = next, nextDue = next, createdAt = 0, updatedAt = 0)
                        repo.saveChore(base.copy(title = title, freq = freq, interval = n, nextDue = next, assignees = Chores.idsToText(assignees.toList()),
                            remindMinutes = remind, notes = notes, isActive = active))
                        nav.popBackStack()
                    } catch (e: ValidationException) { error = e.messageRes }
                }
            }, modifier = Modifier.testTag("chore_save")) { Text(stringResource(R.string.action_save)) }
        }
    }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).imePadding().verticalScroll(rememberScrollState()).padding(Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            FormTextField(title, { title = it }, stringResource(R.string.chore_title), Modifier.testTag("chore_title"))
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                DropdownField(stringResource(R.string.chore_repeat), ChoreFreq.entries, freq, { choreFreqLabel(it) }, { freq = it }, Modifier.weight(2f))
                FormTextField(interval, { interval = it.filter(Char::isDigit).take(3) }, stringResource(R.string.fin_interval), Modifier.weight(1f), keyboardType = KeyboardType.Number)
            }
            DateField(stringResource(R.string.chore_next), next, { next = it ?: next })
            Text(stringResource(R.string.chore_assignees), style = MaterialTheme.typography.titleSmall)
            if (members.isEmpty()) Text(stringResource(R.string.chore_no_members), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                members.forEach { m ->
                    val pos = assignees.indexOf(m.id)
                    FilterChip(selected = pos >= 0, onClick = { if (pos >= 0) assignees.remove(m.id) else assignees.add(m.id) },
                        label = { Text(if (pos >= 0) "${pos + 1}. ${m.name}" else m.name) })
                }
            }
            if (assignees.size > 1) Text(stringResource(R.string.chore_rotation_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            TimeField(stringResource(R.string.chore_remind), remind?.let { LocalTime.of(it / 60, it % 60) }, { t -> remind = t?.let { it.hour * 60 + it.minute } }, clearable = true)
            FormTextField(notes, { notes = it }, stringResource(R.string.fam_notes), singleLine = false, minLines = 2)
            SwitchRow(stringResource(R.string.chore_active), active, { active = it })
            error?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error) }
        }
    }
    if (confirmDelete) ConfirmDialog(stringResource(R.string.confirm_delete_title), stringResource(R.string.chore_delete_body), stringResource(R.string.action_delete), true,
        { scope.launch { repo.deleteChore(id); nav.popBackStack() } }, { confirmDelete = false })
}
