package com.sfary.namaa.ui.finance

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Handshake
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
import com.sfary.namaa.core.TimeProvider
import com.sfary.namaa.data.db.dao.AccountWithBalance
import com.sfary.namaa.data.db.dao.DebtWithOutstanding
import com.sfary.namaa.data.db.entity.DebtDirection
import com.sfary.namaa.data.db.entity.DebtEntity
import com.sfary.namaa.data.db.entity.Frequency
import com.sfary.namaa.data.db.entity.OwnerType
import com.sfary.namaa.data.repo.FinanceRepository
import com.sfary.namaa.data.repo.ValidationException
import com.sfary.namaa.domain.money.CurrencyRules
import com.sfary.namaa.domain.money.MoneyMath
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
import com.sfary.namaa.ui.components.LabeledValue
import com.sfary.namaa.ui.components.LinksSection
import com.sfary.namaa.ui.components.MoneyField
import com.sfary.namaa.ui.components.NamaaTopBar
import com.sfary.namaa.ui.components.ProgressRow
import com.sfary.namaa.ui.components.SectionCard
import com.sfary.namaa.ui.components.SegmentedChoice
import com.sfary.namaa.ui.components.ThinDivider
import com.sfary.namaa.ui.components.negativeColor
import com.sfary.namaa.ui.components.parsedMinor
import com.sfary.namaa.ui.components.positiveColor
import com.sfary.namaa.ui.containerViewModel
import com.sfary.namaa.ui.navigation.Routes
import com.sfary.namaa.ui.settings.currencyLabel
import com.sfary.namaa.ui.theme.Spacing
import kotlinx.coroutines.launch

@Composable
fun DebtsScreen(nav: NavController) {
    val repo = appContainer().financeRepository
    val debts by repo.observeDebts().collectAsStateWithLifecycle(null)
    var filter by rememberSaveable { mutableStateOf<DebtDirection?>(null) }
    Scaffold(
        topBar = { NamaaTopBar(stringResource(R.string.fin_debts), onBack = { nav.popBackStack() }) },
        floatingActionButton = { FloatingActionButton(onClick = { nav.navigate(Routes.debtEditor(0)) }, modifier = Modifier.testTag("new_debt")) { Icon(Icons.Filled.Add, stringResource(R.string.fin_new_debt)) } },
    ) { padding ->
        val list = debts ?: return@Scaffold
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            ChipRow(listOf<DebtDirection?>(null) + DebtDirection.entries, filter, { it?.let { d -> debtDirectionLabel(d) } ?: stringResource(R.string.notes_filter_all) }) { filter = it }
            val shown = list.filter { filter == null || it.debt.direction == filter }
            if (shown.isEmpty()) EmptyState(Icons.Filled.Handshake, stringResource(R.string.fin_no_debts))
            shown.forEach { d -> DebtCard(d) { nav.navigate(Routes.debtDetail(d.debt.id)) } }
        }
    }
}

@Composable
private fun DebtCard(d: DebtWithOutstanding, onClick: () -> Unit) {
    val f = LocalFormatters.current
    SectionCard(onClick = onClick, modifier = Modifier.testTag("debt_${d.debt.id}")) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(d.debt.counterparty, fontWeight = FontWeight.SemiBold)
                Text(debtDirectionLabel(d.debt.direction) + (if (d.debt.title.isNotBlank()) " · " + d.debt.title else "") + if (d.debt.isClosed) " · " + stringResource(R.string.fin_closed) else "",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(f.money(d.outstanding, d.debt.currency), fontWeight = FontWeight.Medium,
                color = if (d.debt.direction == DebtDirection.OWED_TO_ME) positiveColor() else negativeColor())
        }
        ProgressRow(MoneyMath.percent(d.paid, d.debt.principalMinor) ?: 0, Modifier.padding(top = Spacing.sm))
        d.debt.dueDate?.let { Text(stringResource(R.string.fin_due_date) + ": " + f.date(it), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

@Composable
fun DebtDetailScreen(nav: NavController, id: Long) {
    val c = appContainer()
    val repo = c.financeRepository
    val debt by repo.observeDebt(id).collectAsStateWithLifecycle(null)
    val payments by repo.observePayments(id).collectAsStateWithLifecycle(emptyList())
    val accounts by repo.observeAccounts().collectAsStateWithLifecycle(emptyList())
    val f = LocalFormatters.current
    val scope = rememberCoroutineScope()
    var addPayment by rememberSaveable { mutableStateOf(false) }
    var deletePayment by remember { mutableStateOf<Long?>(null) }
    val d = debt
    Scaffold(topBar = {
        NamaaTopBar(d?.debt?.counterparty ?: "", onBack = { nav.popBackStack() }) {
            IconButton(onClick = { nav.navigate(Routes.debtEditor(id)) }) { Icon(Icons.Filled.Edit, stringResource(R.string.action_edit)) }
        }
    }) { padding ->
        if (d == null) return@Scaffold
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            SectionCard {
                Text(debtDirectionLabel(d.debt.direction), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                LabeledValue(stringResource(R.string.fin_principal), f.money(d.debt.principalMinor, d.debt.currency))
                LabeledValue(stringResource(R.string.fin_paid), f.money(d.paid, d.debt.currency))
                LabeledValue(stringResource(R.string.fin_outstanding), f.money(d.outstanding, d.debt.currency), Modifier.testTag("debt_outstanding"),
                    valueColor = if (d.debt.direction == DebtDirection.OWED_TO_ME) positiveColor() else negativeColor())
                ProgressRow(MoneyMath.percent(d.paid, d.debt.principalMinor) ?: 0)
                d.debt.dueDate?.let { LabeledValue(stringResource(R.string.fin_due_date), f.date(it)) }
                d.debt.installmentAmountMinor?.let { LabeledValue(stringResource(R.string.fin_installment), f.money(it, d.debt.currency) + (d.debt.installmentFrequency?.let { fr -> " · " + frequencyLabel(fr) } ?: "")) }
                if (d.debt.notes.isNotBlank()) Text(d.debt.notes, style = MaterialTheme.typography.bodyMedium)
                Row {
                    if (!d.debt.isClosed && d.outstanding > 0) TextButton(onClick = { addPayment = true }, modifier = Modifier.testTag("add_payment")) { Text(stringResource(R.string.fin_add_payment)) }
                    TextButton(onClick = { scope.launch { repo.setDebtClosed(id, !d.debt.isClosed) } }) {
                        Text(stringResource(if (d.debt.isClosed) R.string.fin_reopen else R.string.fin_mark_closed))
                    }
                }
            }
            SectionCard(title = stringResource(R.string.fin_payments)) {
                if (payments.isEmpty()) Text(stringResource(R.string.fin_no_payments), color = MaterialTheme.colorScheme.onSurfaceVariant)
                payments.forEachIndexed { i, p ->
                    if (i > 0) ThinDivider()
                    Row(Modifier.fillMaxWidth().padding(vertical = Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(f.money(p.amountMinor, d.debt.currency), fontWeight = FontWeight.Medium)
                            Text(f.date(p.date) + if (p.note.isNotBlank()) " · " + p.note else "", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { deletePayment = p.id }) { Icon(Icons.Filled.Delete, stringResource(R.string.action_delete)) }
                    }
                }
            }
            LinksSection(OwnerType.DEBT, id, onOpen = { nav.navigate(Routes.open(it.type, it.id)) })
        }
    }
    if (addPayment && d != null) PaymentDialog(d, accounts.filter { it.account.currency == d.debt.currency }, c.time.today(),
        onSave = { amount, date, accountId, note -> repo.addDebtPayment(id, amount, date, accountId, note) }, onDismiss = { addPayment = false })
    deletePayment?.let { pid ->
        ConfirmDialog(stringResource(R.string.confirm_delete_title), stringResource(R.string.confirm_delete_body), stringResource(R.string.action_delete), true,
            { scope.launch { repo.deleteDebtPayment(pid) } }, { deletePayment = null })
    }
}

@Composable
private fun PaymentDialog(
    d: DebtWithOutstanding,
    accounts: List<AccountWithBalance>,
    today: java.time.LocalDate,
    onSave: suspend (Long, java.time.LocalDate, Long?, String) -> Unit,
    onDismiss: () -> Unit,
) {
    var amount by rememberSaveable { mutableStateOf(MoneyParser.toEditable(d.debt.installmentAmountMinor?.coerceAtMost(d.outstanding) ?: d.outstanding, d.debt.currency)) }
    var date by remember { mutableStateOf(today) }
    var accountId by remember { mutableStateOf<Long?>(null) }
    var note by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf<Int?>(null) }
    val scope = rememberCoroutineScope()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.fin_add_payment)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                MoneyField(stringResource(R.string.fin_payment_amount), amount, { amount = it }, d.debt.currency, testTag = "payment_amount")
                DateField(stringResource(R.string.fin_date), date, { date = it ?: date })
                val none: AccountWithBalance? = null
                DropdownField(stringResource(R.string.fin_record_tx_from), listOf(none) + accounts, accounts.firstOrNull { it.account.id == accountId },
                    { it?.account?.name ?: stringResource(R.string.fin_dont_record_tx) }, { accountId = it?.account?.id }, placeholder = stringResource(R.string.fin_dont_record_tx))
                FormTextField(note, { note = it }, stringResource(R.string.fin_description))
                error?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val minor = parsedMinor(amount, d.debt.currency)
                if (minor == null) { error = R.string.fin_error_amount; return@TextButton }
                scope.launch {
                    try { onSave(minor, date, accountId, note); onDismiss() } catch (e: ValidationException) { error = e.messageRes }
                }
            }, modifier = Modifier.testTag("save_payment")) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

class DebtEditorViewModel(private val repo: FinanceRepository, time: TimeProvider, val id: Long, defaultCurrency: String) : ViewModel() {
    var direction by mutableStateOf(DebtDirection.I_OWE)
    var counterparty by mutableStateOf("")
    var title by mutableStateOf("")
    var principal by mutableStateOf("")
    var currency by mutableStateOf(defaultCurrency)
    var startDate by mutableStateOf(time.today())
    var dueDate by mutableStateOf<java.time.LocalDate?>(null)
    var installment by mutableStateOf("")
    var installmentFrequency by mutableStateOf<Frequency?>(null)
    var remindDays by mutableStateOf("3")
    var notes by mutableStateOf("")
    var error by mutableStateOf<Int?>(null); private set
    private var original: DebtEntity? = null

    init {
        if (id != 0L) viewModelScope.launch {
            repo.debt(id)?.let { d ->
                original = d; direction = d.direction; counterparty = d.counterparty; title = d.title; currency = d.currency
                principal = MoneyParser.toEditable(d.principalMinor, d.currency); startDate = d.startDate; dueDate = d.dueDate
                installment = d.installmentAmountMinor?.let { MoneyParser.toEditable(it, d.currency) } ?: ""; installmentFrequency = d.installmentFrequency
                remindDays = d.remindDaysBefore?.toString() ?: ""; notes = d.notes
            }
        }
    }

    suspend fun save(): Long? {
        error = null
        val minor = parsedMinor(principal, currency) ?: run { error = R.string.fin_error_amount; return null }
        val inst = if (installment.isBlank()) null else parsedMinor(installment, currency) ?: run { error = R.string.fin_error_amount; return null }
        return try {
            val base = original ?: DebtEntity(direction = direction, counterparty = "", title = "", principalMinor = minor, currency = currency, startDate = startDate, createdAt = 0, updatedAt = 0)
            repo.saveDebt(base.copy(direction = direction, counterparty = counterparty, title = title, principalMinor = minor, currency = currency, startDate = startDate,
                dueDate = dueDate, installmentAmountMinor = inst, installmentFrequency = installmentFrequency, remindDaysBefore = remindDays.trim().toIntOrNull(), notes = notes))
        } catch (e: ValidationException) { error = e.messageRes; null }
    }

    fun delete(done: () -> Unit) = viewModelScope.launch { repo.deleteDebt(id); done() }
}

@Composable
fun DebtEditorScreen(nav: NavController, id: Long) {
    val primary = LocalSettings.current.primaryCurrency
    val vm = containerViewModel(key = "debt-$id") { DebtEditorViewModel(it.financeRepository, it.time, id, primary) }
    val scope = rememberCoroutineScope()
    var confirm by rememberSaveable { mutableStateOf(false) }
    Scaffold(topBar = {
        NamaaTopBar(stringResource(if (id == 0L) R.string.fin_new_debt else R.string.fin_edit_debt), onBack = { nav.popBackStack() }) {
            if (id != 0L) IconButton(onClick = { confirm = true }) { Icon(Icons.Filled.Delete, stringResource(R.string.action_delete)) }
            TextButton(onClick = { scope.launch { vm.save()?.let { newId -> nav.popBackStack(); if (id == 0L) nav.navigate(Routes.debtDetail(newId)) } } }, modifier = Modifier.testTag("save_debt")) {
                Text(stringResource(R.string.action_save))
            }
        }
    }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).imePadding().verticalScroll(rememberScrollState()).padding(Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            SegmentedChoice(listOf(DebtDirection.I_OWE, DebtDirection.OWED_TO_ME), vm.direction, { debtDirectionLabel(it) }, { vm.direction = it })
            FormTextField(vm.counterparty, { vm.counterparty = it }, stringResource(R.string.fin_counterparty), Modifier.testTag("debt_counterparty"))
            FormTextField(vm.title, { vm.title = it }, stringResource(R.string.fin_debt_title))
            DropdownField(stringResource(R.string.fin_currency), CurrencyRules.allCodes(), vm.currency, { currencyLabel(it) }, { vm.currency = it }, searchable = true, searchText = { currencyLabel(it) })
            MoneyField(stringResource(R.string.fin_principal), vm.principal, { vm.principal = it }, vm.currency, testTag = "debt_principal")
            DateField(stringResource(R.string.fin_start_date), vm.startDate, { vm.startDate = it ?: vm.startDate })
            DateField(stringResource(R.string.fin_due_date), vm.dueDate, { vm.dueDate = it }, clearable = true)
            MoneyField(stringResource(R.string.fin_installment), vm.installment, { vm.installment = it }, vm.currency, testTag = "debt_installment")
            DropdownField(stringResource(R.string.fin_installment_freq), listOf<Frequency?>(null) + Frequency.entries, vm.installmentFrequency,
                { it?.let { fr -> frequencyLabel(fr) } ?: stringResource(R.string.none) }, { vm.installmentFrequency = it }, placeholder = stringResource(R.string.none))
            FormTextField(vm.remindDays, { vm.remindDays = it }, stringResource(R.string.fin_remind_days), keyboardType = androidx.compose.ui.text.input.KeyboardType.Number)
            FormTextField(vm.notes, { vm.notes = it }, stringResource(R.string.fin_description), singleLine = false, minLines = 2)
            vm.error?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error) }
        }
    }
    if (confirm) ConfirmDialog(stringResource(R.string.confirm_delete_title), stringResource(R.string.confirm_delete_body), stringResource(R.string.action_delete), true,
        { vm.delete { nav.popBackStack(Routes.DEBTS, inclusive = false) } }, { confirm = false })
}
