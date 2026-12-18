package com.sfary.namaa.ui.finance

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavController
import com.sfary.namaa.R
import com.sfary.namaa.core.TimeProvider
import com.sfary.namaa.data.db.dao.AccountWithBalance
import com.sfary.namaa.data.db.dao.TransactionRow
import com.sfary.namaa.data.db.entity.CategoryEntity
import com.sfary.namaa.data.db.entity.TxType
import com.sfary.namaa.data.repo.FinanceRepository
import com.sfary.namaa.domain.time.Periods
import com.sfary.namaa.ui.LocalFormatters
import com.sfary.namaa.ui.components.ChipRow
import com.sfary.namaa.ui.components.DropdownField
import com.sfary.namaa.ui.components.EmptyState
import com.sfary.namaa.ui.components.NamaaTopBar
import com.sfary.namaa.ui.components.SearchField
import com.sfary.namaa.ui.components.negativeColor
import com.sfary.namaa.ui.components.positiveColor
import com.sfary.namaa.ui.containerViewModel
import com.sfary.namaa.ui.navigation.Routes
import com.sfary.namaa.ui.theme.Spacing
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import java.time.LocalDate

data class TxFilter(
    val month: LocalDate,
    val type: TxType? = null,
    val accountId: Long? = null,
    val categoryId: Long? = null,
    val search: String = "",
    val allTime: Boolean = false,
)

@OptIn(ExperimentalCoroutinesApi::class)
class TransactionsViewModel(private val repo: FinanceRepository, time: TimeProvider, accountId: Long?) : ViewModel() {
    val filter = MutableStateFlow(TxFilter(month = time.today().withDayOfMonth(1), accountId = accountId, allTime = accountId != null))
    val rows: StateFlow<List<TransactionRow>?> = filter.flatMapLatest { f ->
        repo.observeTransactions(
            range = if (f.allTime) null else Periods.month(f.month), accountId = f.accountId, categoryId = f.categoryId,
            type = f.type, search = f.search,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    val accounts: StateFlow<List<AccountWithBalance>> = repo.observeAccounts(includeArchived = true).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val categories: StateFlow<List<CategoryEntity>> = repo.observeCategories(includeArchived = true).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun update(block: (TxFilter) -> TxFilter) = filter.update(block)
}

@Composable
fun TransactionsScreen(nav: NavController, accountId: Long? = null) {
    val vm = containerViewModel(key = "tx-$accountId") { TransactionsViewModel(it.financeRepository, it.time, accountId) }
    val rows by vm.rows.collectAsStateWithLifecycle()
    val filter by vm.filter.collectAsStateWithLifecycle()
    val accounts by vm.accounts.collectAsStateWithLifecycle()
    val categories by vm.categories.collectAsStateWithLifecycle()
    val f = LocalFormatters.current

    Scaffold(
        topBar = { NamaaTopBar(stringResource(R.string.fin_transactions), onBack = { nav.popBackStack() }) },
        floatingActionButton = {
            FloatingActionButton(onClick = { nav.navigate(Routes.transactionEditor(0, TxType.EXPENSE, accountId)) }) { Icon(Icons.Filled.Add, stringResource(R.string.fin_new_transaction)) }
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Column(Modifier.padding(horizontal = Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                SearchField(filter.search, { s -> vm.update { it.copy(search = s) } }, stringResource(R.string.action_search))
                if (!filter.allTime) Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { vm.update { it.copy(month = it.month.minusMonths(1)) } }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, stringResource(R.string.fin_previous)) }
                    Text(f.month(filter.month), Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.titleSmall)
                    IconButton(onClick = { vm.update { it.copy(month = it.month.plusMonths(1)) } }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, stringResource(R.string.fin_next)) }
                }
                ChipRow(listOf<TxType?>(null) + TxType.entries, filter.type, { it?.let { t -> txTypeLabel(t) } ?: stringResource(R.string.fin_all_types) }) { t -> vm.update { it.copy(type = t) } }
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    if (accountId == null) DropdownField(
                        stringResource(R.string.fin_account), listOf<AccountWithBalance?>(null) + accounts, accounts.firstOrNull { it.account.id == filter.accountId },
                        { it?.account?.name ?: stringResource(R.string.fin_all_accounts) }, { a -> vm.update { it.copy(accountId = a?.account?.id) } },
                        Modifier.weight(1f), placeholder = stringResource(R.string.fin_all_accounts),
                    )
                    DropdownField(
                        stringResource(R.string.fin_category), listOf<CategoryEntity?>(null) + categories, categories.firstOrNull { it.id == filter.categoryId },
                        { it?.let { c -> categoryName(c) } ?: stringResource(R.string.fin_all_categories) }, { c -> vm.update { it.copy(categoryId = c?.id) } },
                        Modifier.weight(1f), placeholder = stringResource(R.string.fin_all_categories),
                    )
                }
            }
            val list = rows ?: return@Column
            if (list.isEmpty()) EmptyState(Icons.AutoMirrored.Filled.ReceiptLong, stringResource(R.string.fin_no_transactions))
            else LazyColumn(contentPadding = PaddingValues(start = Spacing.lg, end = Spacing.lg, top = Spacing.sm, bottom = 88.dp), modifier = Modifier.testTag("tx_list")) {
                list.groupBy { it.date }.forEach { (date, dayRows) ->
                    item(key = "h$date") {
                        Text(f.longDate(date), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = Spacing.md, bottom = Spacing.xs))
                    }
                    items(dayRows, key = { it.id }) { r -> TransactionRowItem(r, perspectiveAccountId = accountId) { nav.navigate(Routes.transactionEditor(r.id, r.type)) } }
                }
            }
        }
    }
}

@Composable
fun TransactionRowItem(r: TransactionRow, perspectiveAccountId: Long? = null, onClick: () -> Unit) {
    val f = LocalFormatters.current
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = Spacing.sm).testTag("tx_${r.id}"), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            val title = when (r.type) {
                TxType.TRANSFER -> stringResource(R.string.fin_transfer_desc, r.accountName, r.toAccountName ?: "")
                else -> categoryName(r.categoryKey, r.categoryName)
            }
            Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
            val sub = listOfNotNull(r.description.takeIf { it.isNotBlank() }, if (r.type != TxType.TRANSFER) r.accountName else null).joinToString(" · ")
            if (sub.isNotEmpty()) Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (r.attachmentCount > 0) Icon(Icons.Filled.AttachFile, null, Modifier.padding(horizontal = Spacing.xs), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        when (r.type) {
            TxType.INCOME -> Text(f.money(r.amountMinor, r.currency, signed = true), color = positiveColor())
            TxType.EXPENSE -> Text(f.money(-r.amountMinor, r.currency, signed = true), color = negativeColor())
            TxType.TRANSFER -> when (perspectiveAccountId) {
                r.toAccountId -> Text(f.money(r.toAmountMinor ?: r.amountMinor, r.toCurrency ?: r.currency, signed = true), color = positiveColor())
                r.accountId -> Text(f.money(-r.amountMinor, r.currency, signed = true), color = negativeColor())
                else -> Text(f.money(r.amountMinor, r.currency), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
