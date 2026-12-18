package com.sfary.namaa.ui.finance

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavController
import com.sfary.namaa.R
import com.sfary.namaa.core.TimeProvider
import com.sfary.namaa.data.db.dao.AccountWithBalance
import com.sfary.namaa.data.db.entity.CategoryEntity
import com.sfary.namaa.data.db.entity.CategoryKind
import com.sfary.namaa.data.db.entity.OwnerType
import com.sfary.namaa.data.db.entity.PaymentMethod
import com.sfary.namaa.data.db.entity.TxType
import com.sfary.namaa.data.repo.FinanceRepository
import com.sfary.namaa.data.repo.TransactionInput
import com.sfary.namaa.data.repo.ValidationException
import com.sfary.namaa.domain.money.MoneyParser
import com.sfary.namaa.ui.components.AttachmentsSection
import com.sfary.namaa.ui.components.ConfirmDialog
import com.sfary.namaa.ui.components.DateField
import com.sfary.namaa.ui.components.DropdownField
import com.sfary.namaa.ui.components.FormTextField
import com.sfary.namaa.ui.components.MoneyField
import com.sfary.namaa.ui.components.NamaaTopBar
import com.sfary.namaa.ui.components.SegmentedChoice
import com.sfary.namaa.ui.components.parsedMinor
import com.sfary.namaa.ui.containerViewModel
import com.sfary.namaa.ui.theme.Spacing
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

class TransactionEditorViewModel(
    private val repo: FinanceRepository,
    time: TimeProvider,
    private val txId: Long,
    initialType: TxType,
    presetAccountId: Long?,
    val goalId: Long?,
    val projectId: Long?,
    val assetId: Long?,
) : ViewModel() {
    var id by mutableStateOf(txId); private set
    var type by mutableStateOf(initialType)
    var amount by mutableStateOf("")
    var toAmount by mutableStateOf("")
    var accountId by mutableStateOf(presetAccountId)
    var toAccountId by mutableStateOf<Long?>(null)
    var categoryId by mutableStateOf<Long?>(null)
    var date by mutableStateOf(time.today())
    var description by mutableStateOf("")
    var paymentMethod by mutableStateOf(PaymentMethod.CASH)
    var linkedGoal by mutableStateOf(goalId)
    var linkedProject by mutableStateOf(projectId)
    var linkedAsset by mutableStateOf(assetId)
    var error by mutableStateOf<Int?>(null); private set
    var loaded by mutableStateOf(txId == 0L); private set

    val accounts: StateFlow<List<AccountWithBalance>> = repo.observeAccounts(includeArchived = txId != 0L).stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val categories: StateFlow<List<CategoryEntity>> = repo.observeCategories().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    init {
        viewModelScope.launch {
            if (txId != 0L) repo.transaction(txId)?.let { t ->
                type = t.type; amount = MoneyParser.toEditable(t.amountMinor, t.currency); accountId = t.accountId
                toAccountId = t.toAccountId; categoryId = t.categoryId; date = t.date; description = t.description
                paymentMethod = t.paymentMethod; linkedGoal = t.goalId; linkedProject = t.projectId; linkedAsset = t.assetId
                if (t.toAmountMinor != null && t.toAccountId != null) {
                    toAmount = MoneyParser.toEditable(t.toAmountMinor, repo.account(t.toAccountId)?.currency ?: t.currency)
                }
            } else if (accountId == null) {
                accountId = repo.accounts().firstOrNull { !it.account.isArchived }?.account?.id
            }
            loaded = true
        }
    }

    fun currencyOf(id: Long?) = accounts.value.firstOrNull { it.account.id == id }?.account?.currency ?: "USD"

    private fun input(): TransactionInput? {
        val cur = currencyOf(accountId)
        val minor = parsedMinor(amount, cur) ?: run { error = R.string.fin_error_amount; return null }
        val toCur = currencyOf(toAccountId)
        return TransactionInput(
            id = id, type = type, amountMinor = minor, accountId = accountId ?: run { error = R.string.fin_error_account; return null },
            date = date, toAccountId = toAccountId, toAmountMinor = if (type == TxType.TRANSFER && toCur != cur) parsedMinor(toAmount, toCur) else null,
            categoryId = if (type == TxType.TRANSFER) null else categoryId, description = description, paymentMethod = paymentMethod,
            goalId = linkedGoal, projectId = linkedProject, assetId = linkedAsset,
        )
    }

    /** Saves and returns the id, or null after showing a validation message. */
    suspend fun save(): Long? {
        error = null
        val i = input() ?: return null
        return try {
            repo.saveTransaction(i).also { id = it }
        } catch (e: ValidationException) {
            error = e.messageRes; null
        }
    }

    fun delete(done: () -> Unit) = viewModelScope.launch { if (id != 0L) repo.deleteTransaction(id); done() }
}

@Composable
fun TransactionEditorScreen(nav: NavController, txId: Long, type: TxType, accountId: Long?, goalId: Long?, projectId: Long?, assetId: Long?) {
    val vm = containerViewModel(key = "txe-$txId-$type-$goalId-$projectId-$assetId") {
        TransactionEditorViewModel(it.financeRepository, it.time, txId, type, accountId, goalId, projectId, assetId)
    }
    val accounts by vm.accounts.collectAsStateWithLifecycle()
    val categories by vm.categories.collectAsStateWithLifecycle()
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()

    Scaffold(topBar = {
        NamaaTopBar(stringResource(if (txId == 0L) R.string.fin_new_transaction else R.string.fin_edit_transaction), onBack = { nav.popBackStack() }) {
            if (vm.id != 0L) IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Filled.Delete, stringResource(R.string.action_delete)) }
            TextButton(onClick = { scope.launch { if (vm.save() != null) nav.popBackStack() } }, modifier = Modifier.testTag("save_tx")) { Text(stringResource(R.string.action_save)) }
        }
    }) { padding ->
        if (!vm.loaded) return@Scaffold
        Column(
            Modifier.fillMaxSize().padding(padding).imePadding().verticalScroll(rememberScrollState()).padding(Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            SegmentedChoice(TxType.entries, vm.type, { txTypeLabel(it) }, { vm.type = it; vm.categoryId = null })
            val currency = vm.currencyOf(vm.accountId)
            MoneyField(stringResource(R.string.fin_amount), vm.amount, { vm.amount = it }, currency, testTag = "tx_amount")
            val active = accounts.filter { !it.account.isArchived || it.account.id == vm.accountId || it.account.id == vm.toAccountId }
            DropdownField(
                stringResource(if (vm.type == TxType.TRANSFER) R.string.fin_from_account else R.string.fin_account),
                active, active.firstOrNull { it.account.id == vm.accountId }, { "${it.account.name} (${it.account.currency})" }, { vm.accountId = it.account.id },
            )
            if (vm.type == TxType.TRANSFER) {
                val targets = active.filter { it.account.id != vm.accountId }
                DropdownField(stringResource(R.string.fin_to_account), targets, targets.firstOrNull { it.account.id == vm.toAccountId },
                    { "${it.account.name} (${it.account.currency})" }, { vm.toAccountId = it.account.id })
                val toCur = vm.currencyOf(vm.toAccountId)
                if (vm.toAccountId != null && toCur != currency) {
                    MoneyField(stringResource(R.string.fin_received_amount), vm.toAmount, { vm.toAmount = it }, toCur, testTag = "tx_to_amount")
                }
            } else {
                val kind = if (vm.type == TxType.INCOME) CategoryKind.INCOME else CategoryKind.EXPENSE
                val options = categories.filter { it.kind == kind }
                DropdownField(stringResource(R.string.fin_category), options, options.firstOrNull { it.id == vm.categoryId }, { categoryName(it) }, { vm.categoryId = it.id },
                    placeholder = stringResource(R.string.fin_uncategorized))
                DropdownField(stringResource(R.string.fin_payment_method), PaymentMethod.entries, vm.paymentMethod, { paymentMethodLabel(it) }, { vm.paymentMethod = it })
            }
            DateField(stringResource(R.string.fin_date), vm.date, { vm.date = it ?: vm.date })
            FormTextField(vm.description, { vm.description = it }, stringResource(R.string.fin_description))
            RelatedPickers(vm)
            vm.error?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("tx_error")) }
            AttachmentsSection(OwnerType.TRANSACTION, vm.id, ensureOwner = { vm.save() ?: 0L })
        }
    }
    if (confirmDelete) ConfirmDialog(stringResource(R.string.confirm_delete_title), stringResource(R.string.fin_delete_tx_confirm), stringResource(R.string.action_delete), true,
        { vm.delete { nav.popBackStack() } }, { confirmDelete = false })
}

/** Goal / project / asset links (filled in once those modules hold data). */
@Composable
private fun RelatedPickers(vm: TransactionEditorViewModel) {
    val options = com.sfary.namaa.ui.appContainer().relationOptions()
    val goals by options.goals.collectAsStateWithLifecycle(emptyList())
    val projects by options.projects.collectAsStateWithLifecycle(emptyList())
    val assets by options.assets.collectAsStateWithLifecycle(emptyList())
    if (goals.isNotEmpty() || vm.linkedGoal != null) RelationField(stringResource(R.string.fin_related_goal), goals, vm.linkedGoal) { vm.linkedGoal = it }
    if (projects.isNotEmpty() || vm.linkedProject != null) RelationField(stringResource(R.string.fin_related_project), projects, vm.linkedProject) { vm.linkedProject = it }
    if (assets.isNotEmpty() || vm.linkedAsset != null) RelationField(stringResource(R.string.fin_related_asset), assets, vm.linkedAsset) { vm.linkedAsset = it }
}

@Composable
fun RelationField(label: String, options: List<com.sfary.namaa.data.db.dao.IdTitle>, selected: Long?, onSelect: (Long?) -> Unit) {
    val none = com.sfary.namaa.data.db.dao.IdTitle(0, stringResource(R.string.none))
    DropdownField(label, listOf(none) + options, options.firstOrNull { it.id == selected }, { it.title }, { onSelect(it.id.takeIf { id -> id != 0L }) },
        placeholder = stringResource(R.string.none))
}

