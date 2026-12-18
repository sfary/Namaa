package com.sfary.namaa.ui.finance

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavController
import com.sfary.namaa.R
import com.sfary.namaa.data.db.entity.AccountEntity
import com.sfary.namaa.data.db.entity.AccountType
import com.sfary.namaa.data.repo.FinanceRepository
import com.sfary.namaa.data.repo.ValidationException
import com.sfary.namaa.domain.money.CurrencyRules
import com.sfary.namaa.domain.money.MoneyParser
import com.sfary.namaa.ui.LocalFormatters
import com.sfary.namaa.ui.LocalSettings
import com.sfary.namaa.ui.components.ConfirmDialog
import com.sfary.namaa.ui.components.DropdownField
import com.sfary.namaa.ui.components.EmptyState
import com.sfary.namaa.ui.components.FormTextField
import com.sfary.namaa.ui.components.MoneyField
import com.sfary.namaa.ui.components.NamaaTopBar
import com.sfary.namaa.ui.components.SectionCard
import com.sfary.namaa.ui.components.SwitchRow
import com.sfary.namaa.ui.components.negativeColor
import com.sfary.namaa.ui.components.parsedMinor
import com.sfary.namaa.ui.containerViewModel
import com.sfary.namaa.ui.navigation.Routes
import com.sfary.namaa.ui.settings.currencyLabel
import com.sfary.namaa.ui.theme.Spacing
import kotlinx.coroutines.launch

@Composable
fun AccountsScreen(nav: NavController) {
    val repo = com.sfary.namaa.ui.appContainer().financeRepository
    val accounts by repo.observeAccounts(includeArchived = true).collectAsStateWithLifecycle(null)
    val f = LocalFormatters.current
    Scaffold(
        topBar = { NamaaTopBar(stringResource(R.string.fin_accounts), onBack = { nav.popBackStack() }) },
        floatingActionButton = { FloatingActionButton(onClick = { nav.navigate(Routes.accountEditor(0)) }, modifier = Modifier.testTag("new_account")) { Icon(Icons.Filled.Add, stringResource(R.string.fin_new_account)) } },
    ) { padding ->
        val list = accounts ?: return@Scaffold
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            if (list.isEmpty()) EmptyState(Icons.Filled.AccountBalance, stringResource(R.string.fin_no_accounts), stringResource(R.string.fin_no_accounts_body))
            list.forEach { a ->
                SectionCard(onClick = { nav.navigate(Routes.accountDetail(a.account.id)) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(a.account.name, fontWeight = FontWeight.SemiBold)
                            Text(accountTypeLabel(a.account.type) + if (a.account.isArchived) " · " + stringResource(R.string.fin_archived) else "",
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(f.money(a.balance, a.account.currency), color = if (a.balance < 0) negativeColor() else MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Medium,
                            modifier = Modifier.testTag("balance_${a.account.id}"))
                    }
                }
            }
        }
    }
}

@Composable
fun AccountDetailScreen(nav: NavController, id: Long) {
    val repo = com.sfary.namaa.ui.appContainer().financeRepository
    val account by repo.observeAccount(id).collectAsStateWithLifecycle(null)
    val f = LocalFormatters.current
    val a = account
    Scaffold(topBar = {
        NamaaTopBar(a?.account?.name ?: "", onBack = { nav.popBackStack() }) {
            IconButton(onClick = { nav.navigate(Routes.accountEditor(id)) }) { Icon(Icons.Filled.Edit, stringResource(R.string.action_edit)) }
        }
    }) { padding ->
        if (a == null) return@Scaffold
        Column(Modifier.fillMaxSize().padding(padding)) {
            SectionCard(Modifier.padding(horizontal = Spacing.lg)) {
                Text(stringResource(R.string.fin_balance), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(f.money(a.balance, a.account.currency), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold,
                    color = if (a.balance < 0) negativeColor() else MaterialTheme.colorScheme.onSurface, modifier = Modifier.testTag("account_balance"))
                Text(accountTypeLabel(a.account.type) + " · " + stringResource(R.string.fin_opening_balance) + " " + f.money(a.account.openingBalanceMinor, a.account.currency),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(Spacing.sm))
            TransactionsScreenContent(nav, id)
        }
    }
}

/** The account history list without its own app bar. */
@Composable
private fun TransactionsScreenContent(nav: NavController, accountId: Long) {
    val repo = com.sfary.namaa.ui.appContainer().financeRepository
    val rows by repo.observeTransactions(accountId = accountId).collectAsStateWithLifecycle(null)
    val f = LocalFormatters.current
    val list = rows ?: return
    Text(stringResource(R.string.fin_account_history), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(horizontal = Spacing.lg))
    if (list.isEmpty()) Text(stringResource(R.string.fin_no_transactions), color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(Spacing.lg))
    androidx.compose.foundation.lazy.LazyColumn(contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = Spacing.lg)) {
        list.groupBy { it.date }.forEach { (date, dayRows) ->
            item { Text(f.date(date), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = Spacing.sm)) }
            dayRows.forEach { r -> item(key = r.id) { TransactionRowItem(r, perspectiveAccountId = accountId) { nav.navigate(Routes.transactionEditor(r.id, r.type)) } } }
        }
    }
}

class AccountEditorViewModel(private val repo: FinanceRepository, val id: Long, defaultCurrency: String) : ViewModel() {
    var name by mutableStateOf("")
    var type by mutableStateOf(AccountType.BANK)
    var currency by mutableStateOf(defaultCurrency)
    var opening by mutableStateOf("0")
    var includeInNetWorth by mutableStateOf(true)
    var archived by mutableStateOf(false)
    var error by mutableStateOf<Int?>(null); private set
    var loaded by mutableStateOf(id == 0L); private set
    private var original: AccountEntity? = null

    init {
        if (id != 0L) viewModelScope.launch {
            repo.account(id)?.let { a ->
                original = a; name = a.name; type = a.type; currency = a.currency
                opening = MoneyParser.toEditable(a.openingBalanceMinor, a.currency); includeInNetWorth = a.includeInNetWorth; archived = a.isArchived
            }
            loaded = true
        }
    }

    suspend fun save(): Boolean {
        error = null
        val minor = parsedMinor(opening.ifBlank { "0" }, currency, allowNegative = true) ?: run { error = R.string.fin_error_amount; return false }
        return try {
            val base = original ?: AccountEntity(name = name, type = type, currency = currency, createdAt = 0, updatedAt = 0)
            repo.saveAccount(base.copy(name = name, type = type, currency = currency, openingBalanceMinor = minor, includeInNetWorth = includeInNetWorth, isArchived = archived))
            true
        } catch (e: ValidationException) { error = e.messageRes; false }
    }

    suspend fun delete(): Boolean = try { repo.deleteAccount(id); true } catch (e: ValidationException) { error = e.messageRes; false }
}

@Composable
fun AccountEditorScreen(nav: NavController, id: Long) {
    val primary = LocalSettings.current.primaryCurrency
    val vm = containerViewModel(key = "acct-$id") { AccountEditorViewModel(it.financeRepository, id, primary) }
    val scope = rememberCoroutineScope()
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    Scaffold(topBar = {
        NamaaTopBar(stringResource(if (id == 0L) R.string.fin_new_account else R.string.fin_edit_account), onBack = { nav.popBackStack() }) {
            if (id != 0L) IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Filled.Delete, stringResource(R.string.action_delete)) }
            TextButton(onClick = { scope.launch { if (vm.save()) nav.popBackStack() } }, modifier = Modifier.testTag("save_account")) { Text(stringResource(R.string.action_save)) }
        }
    }) { padding ->
        if (!vm.loaded) return@Scaffold
        Column(Modifier.fillMaxSize().padding(padding).imePadding().verticalScroll(rememberScrollState()).padding(Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            FormTextField(vm.name, { vm.name = it }, stringResource(R.string.fin_account_name), Modifier.testTag("account_name"))
            DropdownField(stringResource(R.string.fin_account_type), AccountType.entries, vm.type, { accountTypeLabel(it) }, { vm.type = it })
            DropdownField(stringResource(R.string.fin_currency), CurrencyRules.allCodes(), vm.currency, { currencyLabel(it) }, { vm.currency = it },
                searchable = true, searchText = { currencyLabel(it) })
            MoneyField(stringResource(R.string.fin_opening_balance), vm.opening, { vm.opening = it }, vm.currency, allowNegative = true, testTag = "account_opening")
            SwitchRow(stringResource(R.string.fin_include_net_worth), vm.includeInNetWorth, { vm.includeInNetWorth = it })
            if (id != 0L) SwitchRow(stringResource(R.string.fin_archived), vm.archived, { vm.archived = it }, description = stringResource(R.string.fin_archive_hint))
            vm.error?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error) }
        }
    }
    if (confirmDelete) ConfirmDialog(stringResource(R.string.fin_delete_account_confirm), stringResource(R.string.confirm_delete_body), stringResource(R.string.action_delete), true,
        { scope.launch { if (vm.delete()) nav.popBackStack(Routes.ACCOUNTS, inclusive = false).let { if (!it) nav.popBackStack() } } }, { confirmDelete = false })
}
