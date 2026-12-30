package com.sfary.namaa.ui.subscriptions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavController
import com.sfary.namaa.R
import com.sfary.namaa.core.TimeProvider
import com.sfary.namaa.data.db.dao.SubscriptionRow
import com.sfary.namaa.data.db.entity.CategoryKind
import com.sfary.namaa.data.db.entity.SubscriptionEntity
import com.sfary.namaa.data.db.entity.SubscriptionStatus
import com.sfary.namaa.data.repo.FinanceRepository
import com.sfary.namaa.data.repo.SubscriptionRepository
import com.sfary.namaa.data.repo.ValidationException
import com.sfary.namaa.domain.money.CurrencyRules
import com.sfary.namaa.domain.money.MoneyParser
import com.sfary.namaa.domain.subscriptions.Cycle
import com.sfary.namaa.ui.LocalFormatters
import com.sfary.namaa.ui.LocalSettings
import com.sfary.namaa.ui.appContainer
import com.sfary.namaa.ui.components.ConfirmDialog
import com.sfary.namaa.ui.components.DateField
import com.sfary.namaa.ui.components.DropdownField
import com.sfary.namaa.ui.components.EmptyState
import com.sfary.namaa.ui.components.FormTextField
import com.sfary.namaa.ui.components.LabeledValue
import com.sfary.namaa.ui.components.MoneyField
import com.sfary.namaa.ui.components.NamaaTopBar
import com.sfary.namaa.ui.components.SectionCard
import com.sfary.namaa.ui.components.SegmentedChoice
import com.sfary.namaa.ui.components.ThinDivider
import com.sfary.namaa.ui.components.negativeColor
import com.sfary.namaa.ui.components.parsedMinor
import com.sfary.namaa.ui.containerViewModel
import com.sfary.namaa.ui.finance.categoryName
import com.sfary.namaa.ui.navigation.Routes
import com.sfary.namaa.ui.theme.Spacing
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.temporal.ChronoUnit

@Composable
fun cycleLabel(c: Cycle): String = stringResource(
    when (c) {
        Cycle.WEEKLY -> R.string.sub_cycle_weekly; Cycle.MONTHLY -> R.string.sub_cycle_monthly; Cycle.QUARTERLY -> R.string.sub_cycle_quarterly
        Cycle.SEMIANNUAL -> R.string.sub_cycle_semiannual; Cycle.YEARLY -> R.string.sub_cycle_yearly
    },
)

@Composable
fun subStatusLabel(s: SubscriptionStatus): String = stringResource(
    when (s) { SubscriptionStatus.ACTIVE -> R.string.sub_status_active; SubscriptionStatus.PAUSED -> R.string.sub_status_paused; SubscriptionStatus.CANCELLED -> R.string.sub_status_cancelled },
)

/** "Renews in 3 days", "Renews today" or "Renewal due" for a past date that was not confirmed. */
@Composable
fun renewalText(next: LocalDate, today: LocalDate): String {
    val days = ChronoUnit.DAYS.between(today, next)
    return when {
        days < 0 -> stringResource(R.string.sub_due)
        days == 0L -> stringResource(R.string.sub_renews_today)
        else -> stringResource(R.string.sub_renews_in, days.toInt())
    }
}

@Composable
fun SubscriptionsScreen(nav: NavController) {
    val c = appContainer()
    val f = LocalFormatters.current
    val list by remember { c.subscriptionRepository.observeAll() }.collectAsStateWithLifecycle(null)
    val totals by remember { c.subscriptionRepository.observeTotals() }.collectAsStateWithLifecycle(emptyList())
    val today = c.time.today()
    Scaffold(
        topBar = { NamaaTopBar(stringResource(R.string.module_subscriptions), onBack = { nav.popBackStack() }) },
        floatingActionButton = {
            FloatingActionButton(onClick = { nav.navigate(Routes.subscriptionEditor(0)) }, modifier = Modifier.testTag("sub_add")) { Icon(Icons.Filled.Add, stringResource(R.string.sub_new)) }
        },
    ) { padding ->
        val items = list ?: return@Scaffold
        if (items.isEmpty()) {
            EmptyState(Icons.Filled.Autorenew, stringResource(R.string.module_subscriptions), stringResource(R.string.sub_empty), Modifier.padding(padding))
            return@Scaffold
        }
        LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            if (totals.isNotEmpty()) item {
                SectionCard(title = stringResource(R.string.sub_totals), modifier = Modifier.testTag("sub_totals")) {
                    totals.forEachIndexed { i, t ->
                        if (i > 0) ThinDivider()
                        LabeledValue(stringResource(R.string.sub_per_month), f.money(t.monthly, t.currency))
                        LabeledValue(stringResource(R.string.sub_per_year), f.money(t.yearly, t.currency))
                    }
                    Text(stringResource(R.string.sub_totals_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            items(items, key = { it.subscription.id }) { row -> SubscriptionCard(row, today) { nav.navigate(Routes.subscriptionDetail(row.subscription.id)) } }
        }
    }
}

@Composable
private fun SubscriptionCard(row: SubscriptionRow, today: LocalDate, onClick: () -> Unit) {
    val f = LocalFormatters.current
    val s = row.subscription
    SectionCard(onClick = onClick, modifier = Modifier.testTag("sub_${s.id}")) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(s.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(f.money(s.amountMinor, s.currency) + " · " + cycleLabel(s.cycle), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            val text = if (s.status == SubscriptionStatus.ACTIVE) renewalText(s.nextRenewal, today) else subStatusLabel(s.status)
            Text(text, style = MaterialTheme.typography.labelLarge, color = if (s.status == SubscriptionStatus.ACTIVE && s.nextRenewal <= today) negativeColor() else MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
fun SubscriptionDetailScreen(nav: NavController, id: Long) {
    val c = appContainer()
    val f = LocalFormatters.current
    val repo = c.subscriptionRepository
    val row by remember(id) { repo.observe(id) }.collectAsStateWithLifecycle(null)
    val renewals by remember(id) { repo.observeRenewals(id) }.collectAsStateWithLifecycle(emptyList())
    val scope = rememberCoroutineScope()
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val today = c.time.today()
    Scaffold(topBar = {
        NamaaTopBar(row?.subscription?.name.orEmpty(), onBack = { nav.popBackStack() }) {
            IconButton(onClick = { nav.navigate(Routes.subscriptionEditor(id)) }) { Icon(Icons.Filled.Edit, stringResource(R.string.action_edit)) }
            IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Filled.Delete, stringResource(R.string.action_delete)) }
        }
    }) { padding ->
        val r = row ?: return@Scaffold
        val s = r.subscription
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            SectionCard {
                LabeledValue(stringResource(R.string.fin_amount), f.money(s.amountMinor, s.currency) + " · " + cycleLabel(s.cycle))
                LabeledValue(stringResource(R.string.sub_next_renewal), f.date(s.nextRenewal), Modifier.testTag("sub_next"))
                if (s.status == SubscriptionStatus.ACTIVE) Text(renewalText(s.nextRenewal, today), color = if (s.nextRenewal <= today) negativeColor() else MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.labelLarge)
                LabeledValue(stringResource(R.string.sub_status), subStatusLabel(s.status))
                r.accountName?.let { LabeledValue(stringResource(R.string.fin_account), it) }
                s.trialEndsOn?.let { LabeledValue(stringResource(R.string.sub_trial_ends), f.date(it)) }
                LabeledValue(stringResource(R.string.sub_per_year), f.money(com.sfary.namaa.domain.subscriptions.SubscriptionMath.yearly(s.amountMinor, s.cycle), s.currency))
                if (s.notes.isNotBlank()) Text(s.notes, style = MaterialTheme.typography.bodyMedium)
            }
            if (s.status == SubscriptionStatus.ACTIVE) {
                if (s.accountId != null) Button(onClick = { scope.launch { repo.renew(id, recordExpense = true) } }, modifier = Modifier.fillMaxWidth().testTag("sub_renew_record")) {
                    Text(stringResource(R.string.sub_renew_record))
                }
                OutlinedButton(onClick = { scope.launch { repo.renew(id, recordExpense = false) } }, modifier = Modifier.fillMaxWidth().testTag("sub_renew")) {
                    Text(stringResource(if (s.accountId != null) R.string.sub_renew_no_record else R.string.sub_renew_mark))
                }
                if (s.accountId == null) Text(stringResource(R.string.sub_no_account_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            SectionCard(title = stringResource(R.string.sub_history)) {
                if (renewals.isEmpty()) Text(stringResource(R.string.sub_history_empty), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                renewals.forEachIndexed { i, rn ->
                    if (i > 0) ThinDivider()
                    LabeledValue(f.date(rn.date), f.money(rn.amountMinor, rn.currency) + if (rn.transactionId != null) " · " + stringResource(R.string.sub_recorded) else "")
                }
            }
        }
    }
    if (confirmDelete) ConfirmDialog(stringResource(R.string.confirm_delete_title), stringResource(R.string.sub_delete_body), stringResource(R.string.action_delete), true,
        { scope.launch { repo.delete(id); nav.popBackStack() } }, { confirmDelete = false })
}

class SubscriptionEditorViewModel(private val repo: SubscriptionRepository, finance: FinanceRepository, time: TimeProvider, private val defaultCurrency: String, val id: Long) : ViewModel() {
    var name by mutableStateOf("")
    var amount by mutableStateOf("")
    var currency by mutableStateOf(defaultCurrency)
    var cycle by mutableStateOf(Cycle.MONTHLY)
    var next by mutableStateOf(time.today())
    var accountId by mutableStateOf<Long?>(null)
    var categoryId by mutableStateOf<Long?>(null)
    var trialEnds by mutableStateOf<LocalDate?>(null)
    var remindDays by mutableStateOf("3")
    var status by mutableStateOf(SubscriptionStatus.ACTIVE)
    var notes by mutableStateOf("")
    var error by mutableStateOf<Int?>(null); private set
    private var original: SubscriptionEntity? = null
    val accounts = finance.observeAccounts()
    val categories = finance.observeCategories(CategoryKind.EXPENSE)

    init {
        if (id != 0L) viewModelScope.launch {
            repo.get(id)?.let { s ->
                original = s; name = s.name; amount = MoneyParser.toEditable(s.amountMinor, s.currency); currency = s.currency; cycle = s.cycle; next = s.nextRenewal
                accountId = s.accountId; categoryId = s.categoryId; trialEnds = s.trialEndsOn; remindDays = s.remindDaysBefore.toString(); status = s.status; notes = s.notes
            }
        }
    }

    suspend fun save(effectiveCurrency: String): Boolean {
        error = null
        val minor = parsedMinor(amount, effectiveCurrency) ?: run { error = R.string.fin_error_amount; return false }
        val days = remindDays.trim().ifEmpty { "0" }.toIntOrNull() ?: run { error = R.string.sub_error_remind_days; return false }
        val base = original ?: SubscriptionEntity(name = "", amountMinor = 0, currency = effectiveCurrency, cycle = cycle, anchorDate = next, nextRenewal = next, createdAt = 0, updatedAt = 0)
        return try {
            repo.save(base.copy(name = name, amountMinor = minor, currency = effectiveCurrency, cycle = cycle, nextRenewal = next, accountId = accountId,
                categoryId = categoryId, trialEndsOn = trialEnds, remindDaysBefore = days, status = status, notes = notes))
            true
        } catch (e: ValidationException) { error = e.messageRes; false }
    }
}

@Composable
fun SubscriptionEditorScreen(nav: NavController, id: Long) {
    val defaultCurrency = LocalSettings.current.primaryCurrency
    val vm = containerViewModel(key = "sub-$id") { SubscriptionEditorViewModel(it.subscriptionRepository, it.financeRepository, it.time, defaultCurrency, id) }
    val accounts by vm.accounts.collectAsStateWithLifecycle(emptyList())
    val categories by vm.categories.collectAsStateWithLifecycle(emptyList())
    val scope = rememberCoroutineScope()
    val account = accounts.firstOrNull { it.account.id == vm.accountId }
    val currency = account?.account?.currency ?: vm.currency
    Scaffold(topBar = {
        NamaaTopBar(stringResource(if (id == 0L) R.string.sub_new else R.string.sub_edit), onBack = { nav.popBackStack() }) {
            TextButton(onClick = { scope.launch { if (vm.save(currency)) nav.popBackStack() } }, modifier = Modifier.testTag("sub_save")) { Text(stringResource(R.string.action_save)) }
        }
    }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).imePadding().verticalScroll(rememberScrollState()).padding(Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            FormTextField(vm.name, { vm.name = it }, stringResource(R.string.sub_name), Modifier.testTag("sub_name"))
            MoneyField(stringResource(R.string.fin_amount), vm.amount, { vm.amount = it }, currency, testTag = "sub_amount")
            DropdownField(stringResource(R.string.sub_cycle), Cycle.entries, vm.cycle, { cycleLabel(it) }, { vm.cycle = it })
            DateField(stringResource(R.string.sub_next_renewal), vm.next, { vm.next = it ?: vm.next })
            DropdownField(stringResource(R.string.fin_account), listOf<com.sfary.namaa.data.db.dao.AccountWithBalance?>(null) + accounts, account,
                { it?.let { a -> "${a.account.name} (${a.account.currency})" } ?: stringResource(R.string.sub_no_account) }, { vm.accountId = it?.account?.id },
                placeholder = stringResource(R.string.sub_no_account))
            if (account == null) DropdownField(stringResource(R.string.settings_currency), CurrencyRules.allCodes(), vm.currency, { it }, { vm.currency = it }, searchable = true)
            DropdownField(stringResource(R.string.fin_category), listOf<com.sfary.namaa.data.db.entity.CategoryEntity?>(null) + categories, categories.firstOrNull { it.id == vm.categoryId },
                { it?.let { c -> categoryName(c) } ?: stringResource(R.string.fin_uncategorized) }, { vm.categoryId = it?.id }, placeholder = stringResource(R.string.fin_uncategorized))
            DateField(stringResource(R.string.sub_trial_ends), vm.trialEnds, { vm.trialEnds = it }, clearable = true)
            FormTextField(vm.remindDays, { vm.remindDays = it.filter(Char::isDigit).take(2) }, stringResource(R.string.sub_remind_days), keyboardType = KeyboardType.Number)
            SegmentedChoice(SubscriptionStatus.entries, vm.status, { subStatusLabel(it) }, { vm.status = it })
            FormTextField(vm.notes, { vm.notes = it }, stringResource(R.string.sub_notes), singleLine = false, minLines = 2)
            vm.error?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error) }
        }
    }
}
