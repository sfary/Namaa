package com.sfary.namaa.ui.vault

import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.Inventory2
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavController
import com.sfary.namaa.R
import com.sfary.namaa.data.db.dao.AccountWithBalance
import com.sfary.namaa.data.db.entity.AssetEntity
import com.sfary.namaa.data.db.entity.AssetType
import com.sfary.namaa.data.db.entity.OwnerType
import com.sfary.namaa.data.db.entity.TxType
import com.sfary.namaa.data.repo.ValidationException
import com.sfary.namaa.data.repo.VaultRepository
import com.sfary.namaa.data.repo.ownership
import com.sfary.namaa.domain.money.CurrencyRules
import com.sfary.namaa.domain.money.MoneyParser
import com.sfary.namaa.domain.projects.Ownership
import com.sfary.namaa.ui.LocalFormatters
import com.sfary.namaa.ui.LocalSettings
import com.sfary.namaa.ui.appContainer
import com.sfary.namaa.ui.components.AttachmentsSection
import com.sfary.namaa.ui.components.ConfirmDialog
import com.sfary.namaa.ui.components.DateField
import com.sfary.namaa.ui.components.DropdownField
import com.sfary.namaa.ui.components.EmptyState
import com.sfary.namaa.ui.components.FormTextField
import com.sfary.namaa.ui.components.LabeledValue
import com.sfary.namaa.ui.components.LinksSection
import com.sfary.namaa.ui.components.MoneyField
import com.sfary.namaa.ui.components.NamaaTopBar
import com.sfary.namaa.ui.components.SectionCard
import com.sfary.namaa.ui.components.SwitchRow
import com.sfary.namaa.ui.components.ThinDivider
import com.sfary.namaa.ui.components.negativeColor
import com.sfary.namaa.ui.components.parsedMinor
import com.sfary.namaa.ui.components.positiveColor
import com.sfary.namaa.ui.containerViewModel
import com.sfary.namaa.ui.finance.TransactionRowItem
import com.sfary.namaa.ui.navigation.Routes
import com.sfary.namaa.ui.settings.currencyLabel
import com.sfary.namaa.ui.theme.Spacing
import kotlinx.coroutines.launch
import java.time.LocalDate

@Composable
fun AssetsScreen(nav: NavController) {
    val assets by appContainer().vaultRepository.observeAssets().collectAsStateWithLifecycle(null)
    val f = LocalFormatters.current
    Scaffold(
        topBar = { NamaaTopBar(stringResource(R.string.module_assets), onBack = { nav.popBackStack() }) },
        floatingActionButton = { FloatingActionButton(onClick = { nav.navigate(Routes.assetEditor(0)) }, modifier = Modifier.testTag("new_asset")) { Icon(Icons.Filled.Add, stringResource(R.string.asset_new)) } },
    ) { padding ->
        val list = assets ?: return@Scaffold
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            if (list.isEmpty()) EmptyState(Icons.Filled.Inventory2, stringResource(R.string.asset_empty), stringResource(R.string.asset_empty_body))
            list.forEach { a ->
                SectionCard(onClick = { nav.navigate(Routes.assetDetail(a.asset.id)) }, modifier = Modifier.testTag("asset_${a.asset.id}")) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(a.asset.name, fontWeight = FontWeight.SemiBold)
                            Text(assetTypeLabel(a.asset.type) + (a.asset.nextMaintenanceDate?.let { " · " + stringResource(R.string.asset_next_maintenance) + " " + f.date(it) } ?: "") +
                                if (a.asset.isDisposed) " · " + stringResource(R.string.asset_disposed) else "", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(f.money(a.asset.currentValueMinor ?: a.asset.purchaseValueMinor, a.asset.currency))
                    }
                }
            }
            if (list.isNotEmpty()) SectionCard(title = stringResource(R.string.asset_cost_report)) {
                list.groupBy { it.asset.currency }.forEach { (cur, items) ->
                    LabeledValue(stringResource(R.string.asset_cost_total) + " · " + cur, f.money(items.sumOf { it.ownership().total }, cur), Modifier.testTag("ownership_total_$cur"))
                }
            }
        }
    }
}

@Composable
fun AssetDetailScreen(nav: NavController, id: Long) {
    val c = appContainer()
    val repo = c.vaultRepository
    val row by repo.observeAsset(id).collectAsStateWithLifecycle(null)
    val maintenance by repo.observeMaintenance(id).collectAsStateWithLifecycle(emptyList())
    val documents by repo.observeDocuments(assetId = id).collectAsStateWithLifecycle(emptyList())
    val expenses by c.financeRepository.observeTransactions(assetId = id, type = TxType.EXPENSE).collectAsStateWithLifecycle(emptyList())
    val accounts by c.financeRepository.observeAccounts().collectAsStateWithLifecycle(emptyList())
    val f = LocalFormatters.current
    val scope = rememberCoroutineScope()
    var adding by rememberSaveable { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<Long?>(null) }
    val today = c.time.today()
    val a = row
    Scaffold(topBar = {
        NamaaTopBar(a?.asset?.name ?: "", onBack = { nav.popBackStack() }) {
            IconButton(onClick = { nav.navigate(Routes.assetEditor(id)) }) { Icon(Icons.Filled.Edit, stringResource(R.string.action_edit)) }
        }
    }) { padding ->
        if (a == null) return@Scaffold
        val asset = a.asset
        val cost = a.ownership()
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            SectionCard {
                LabeledValue(stringResource(R.string.asset_type), assetTypeLabel(asset.type))
                asset.purchaseDate?.let { LabeledValue(stringResource(R.string.asset_purchase_date), f.date(it)) }
                LabeledValue(stringResource(R.string.asset_purchase_value), f.money(asset.purchaseValueMinor, asset.currency))
                asset.currentValueMinor?.let { LabeledValue(stringResource(R.string.asset_current_value), f.money(it, asset.currency)) }
                asset.serialNumber?.let { LabeledValue(stringResource(R.string.asset_serial), it) }
                asset.warrantyUntil?.let {
                    val active = Ownership.warrantyActive(it, today)
                    Text(stringResource(if (active) R.string.asset_warranty_active else R.string.asset_warranty_expired, f.date(it)), color = if (active) positiveColor() else MaterialTheme.colorScheme.onSurfaceVariant)
                }
                asset.nextMaintenanceDate?.let { LabeledValue(stringResource(R.string.asset_next_maintenance), f.date(it), valueColor = if (it.isBefore(today)) negativeColor() else androidx.compose.ui.graphics.Color.Unspecified) }
                if (asset.notes.isNotBlank()) Text(asset.notes, Modifier.padding(top = Spacing.sm))
            }
            SectionCard(title = stringResource(R.string.asset_cost)) {
                LabeledValue(stringResource(R.string.asset_cost_purchase), f.money(cost.purchase, asset.currency))
                LabeledValue(stringResource(R.string.asset_cost_maintenance), f.money(cost.maintenance, asset.currency))
                LabeledValue(stringResource(R.string.asset_cost_repairs), f.money(cost.repairs, asset.currency))
                LabeledValue(stringResource(R.string.asset_cost_other), f.money(cost.otherExpenses, asset.currency))
                ThinDivider()
                LabeledValue(stringResource(R.string.asset_cost_total), f.money(cost.total, asset.currency), Modifier.testTag("asset_total_cost"))
                cost.depreciation(asset.currentValueMinor)?.let { LabeledValue(stringResource(R.string.asset_depreciation), f.money(-it, asset.currency, signed = true)) }
            }
            SectionCard(title = stringResource(R.string.asset_maintenance), action = { TextButton(onClick = { adding = true }, modifier = Modifier.testTag("add_maintenance")) { Text(stringResource(R.string.asset_add_maintenance)) } }) {
                if (maintenance.isEmpty()) Text(stringResource(R.string.asset_no_maintenance), color = MaterialTheme.colorScheme.onSurfaceVariant)
                maintenance.forEachIndexed { i, m ->
                    if (i > 0) ThinDivider()
                    Row(Modifier.fillMaxWidth().padding(vertical = Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(m.title + if (m.isRepair) " · " + stringResource(R.string.asset_is_repair) else "", fontWeight = FontWeight.Medium)
                            Text(f.date(m.date) + if (m.description.isNotBlank()) " · " + m.description else "", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(f.money(m.costMinor, asset.currency))
                        IconButton(onClick = { deleting = m.id }) { Icon(Icons.Filled.Delete, stringResource(R.string.action_delete)) }
                    }
                }
            }
            SectionCard(title = stringResource(R.string.asset_documents), action = { TextButton(onClick = { nav.navigate(Routes.documentEditor(0, assetId = id)) }) { Text(stringResource(R.string.proj_add_document)) } }) {
                documents.forEach { d -> Text(d.document.title, Modifier.fillMaxWidth().clickable { nav.navigate(Routes.documentDetail(d.document.id)) }.padding(vertical = Spacing.sm)) }
            }
            SectionCard(title = stringResource(R.string.asset_expenses), action = { TextButton(onClick = { nav.navigate(Routes.transactionEditor(0, TxType.EXPENSE, assetId = id)) }) { Text(stringResource(R.string.proj_add_expense)) } }) {
                expenses.forEach { t -> TransactionRowItem(t) { nav.navigate(Routes.transactionEditor(t.id, t.type)) } }
            }
            LinksSection(OwnerType.ASSET, id, onOpen = { nav.navigate(Routes.open(it.type, it.id)) })
            AttachmentsSection(OwnerType.ASSET, id)
        }
        if (adding) MaintenanceDialog(asset, accounts.filter { it.account.currency == asset.currency }, today,
            onSave = { date, title, desc, cost, repair, acc -> repo.addMaintenance(id, date, title, desc, cost, repair, acc) }, onDismiss = { adding = false })
    }
    deleting?.let { mid -> ConfirmDialog(stringResource(R.string.confirm_delete_title), stringResource(R.string.confirm_delete_body), stringResource(R.string.action_delete), true,
        { scope.launch { repo.deleteMaintenance(mid) } }, { deleting = null }) }
}

@Composable
private fun MaintenanceDialog(asset: AssetEntity, accounts: List<AccountWithBalance>, today: LocalDate,
                              onSave: suspend (LocalDate, String, String, Long, Boolean, Long?) -> Unit, onDismiss: () -> Unit) {
    var date by remember { mutableStateOf(today) }
    var title by rememberSaveable { mutableStateOf("") }
    var desc by rememberSaveable { mutableStateOf("") }
    var cost by rememberSaveable { mutableStateOf("") }
    var repair by rememberSaveable { mutableStateOf(false) }
    var accountId by remember { mutableStateOf<Long?>(null) }
    var error by remember { mutableStateOf<Int?>(null) }
    val scope = rememberCoroutineScope()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.asset_add_maintenance)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                FormTextField(title, { title = it }, stringResource(R.string.asset_maint_title), Modifier.testTag("maint_title"))
                DateField(stringResource(R.string.fin_date), date, { date = it ?: date })
                MoneyField(stringResource(R.string.asset_maint_cost), cost, { cost = it }, asset.currency, testTag = "maint_cost")
                SwitchRow(stringResource(R.string.asset_is_repair), repair, { repair = it })
                val none: AccountWithBalance? = null
                DropdownField(stringResource(R.string.asset_record_from), listOf(none) + accounts, accounts.firstOrNull { it.account.id == accountId },
                    { it?.account?.name ?: stringResource(R.string.fin_dont_record_tx) }, { accountId = it?.account?.id }, placeholder = stringResource(R.string.fin_dont_record_tx))
                FormTextField(desc, { desc = it }, stringResource(R.string.fin_description))
                error?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val minor = parsedMinor(cost.ifBlank { "0" }, asset.currency) ?: run { error = R.string.fin_error_amount; return@TextButton }
                scope.launch { try { onSave(date, title, desc, minor, repair, accountId); onDismiss() } catch (e: ValidationException) { error = e.messageRes } }
            }, modifier = Modifier.testTag("save_maintenance")) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

class AssetEditorViewModel(private val repo: VaultRepository, val id: Long, defaultCurrency: String) : ViewModel() {
    var name by mutableStateOf("")
    var type by mutableStateOf(AssetType.ELECTRONICS)
    var purchaseDate by mutableStateOf<LocalDate?>(null)
    var currency by mutableStateOf(defaultCurrency)
    var purchaseValue by mutableStateOf("")
    var currentValue by mutableStateOf("")
    var serial by mutableStateOf("")
    var warranty by mutableStateOf<LocalDate?>(null)
    var nextMaintenance by mutableStateOf<LocalDate?>(null)
    var interval by mutableStateOf("")
    var notes by mutableStateOf("")
    var includeNw by mutableStateOf(true)
    var disposed by mutableStateOf(false)
    var error by mutableStateOf<Int?>(null); private set
    private var original: AssetEntity? = null

    init {
        if (id != 0L) viewModelScope.launch {
            repo.asset(id)?.let { a ->
                original = a; name = a.name; type = a.type; purchaseDate = a.purchaseDate; currency = a.currency
                purchaseValue = MoneyParser.toEditable(a.purchaseValueMinor, a.currency); currentValue = a.currentValueMinor?.let { MoneyParser.toEditable(it, a.currency) } ?: ""
                serial = a.serialNumber ?: ""; warranty = a.warrantyUntil; nextMaintenance = a.nextMaintenanceDate; interval = a.maintenanceIntervalMonths?.toString() ?: ""
                notes = a.notes; includeNw = a.includeInNetWorth; disposed = a.isDisposed
            }
        }
    }

    suspend fun save(): Long? {
        error = null
        val pv = parsedMinor(purchaseValue.ifBlank { "0" }, currency) ?: run { error = R.string.fin_error_amount; return null }
        val cv = if (currentValue.isBlank()) null else parsedMinor(currentValue, currency) ?: run { error = R.string.fin_error_amount; return null }
        val base = original ?: AssetEntity(name = "", type = type, currency = currency, createdAt = 0, updatedAt = 0)
        return try {
            repo.saveAsset(base.copy(name = name, type = type, purchaseDate = purchaseDate, purchaseValueMinor = pv, currentValueMinor = cv, currency = currency,
                serialNumber = serial, warrantyUntil = warranty, nextMaintenanceDate = nextMaintenance, maintenanceIntervalMonths = interval.trim().toIntOrNull(),
                notes = notes, includeInNetWorth = includeNw, isDisposed = disposed))
        } catch (e: ValidationException) { error = e.messageRes; null }
    }

    fun delete(done: () -> Unit) = viewModelScope.launch { repo.deleteAsset(id); done() }
}

@Composable
fun AssetEditorScreen(nav: NavController, id: Long) {
    val primary = LocalSettings.current.primaryCurrency
    val vm = containerViewModel(key = "asset-$id") { AssetEditorViewModel(it.vaultRepository, id, primary) }
    val scope = rememberCoroutineScope()
    var confirm by rememberSaveable { mutableStateOf(false) }
    Scaffold(topBar = {
        NamaaTopBar(stringResource(if (id == 0L) R.string.asset_new else R.string.asset_edit), onBack = { nav.popBackStack() }) {
            if (id != 0L) IconButton(onClick = { confirm = true }) { Icon(Icons.Filled.Delete, stringResource(R.string.action_delete)) }
            TextButton(onClick = { scope.launch { vm.save()?.let { newId -> nav.popBackStack(); if (id == 0L) nav.navigate(Routes.assetDetail(newId)) } } }, modifier = Modifier.testTag("save_asset")) { Text(stringResource(R.string.action_save)) }
        }
    }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).imePadding().verticalScroll(rememberScrollState()).padding(Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            FormTextField(vm.name, { vm.name = it }, stringResource(R.string.asset_name), Modifier.testTag("asset_name"))
            DropdownField(stringResource(R.string.asset_type), AssetType.entries, vm.type, { assetTypeLabel(it) }, { vm.type = it })
            DateField(stringResource(R.string.asset_purchase_date), vm.purchaseDate, { vm.purchaseDate = it }, clearable = true)
            DropdownField(stringResource(R.string.fin_currency), CurrencyRules.allCodes(), vm.currency, { currencyLabel(it) }, { vm.currency = it }, searchable = true, searchText = { currencyLabel(it) })
            MoneyField(stringResource(R.string.asset_purchase_value), vm.purchaseValue, { vm.purchaseValue = it }, vm.currency, testTag = "asset_purchase")
            MoneyField(stringResource(R.string.asset_current_value), vm.currentValue, { vm.currentValue = it }, vm.currency, testTag = "asset_current")
            FormTextField(vm.serial, { vm.serial = it }, stringResource(R.string.asset_serial))
            DateField(stringResource(R.string.asset_warranty), vm.warranty, { vm.warranty = it }, clearable = true)
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                DateField(stringResource(R.string.asset_next_maintenance), vm.nextMaintenance, { vm.nextMaintenance = it }, Modifier.weight(1f), clearable = true)
                FormTextField(vm.interval, { vm.interval = it }, stringResource(R.string.asset_interval), Modifier.weight(1f), keyboardType = KeyboardType.Number)
            }
            FormTextField(vm.notes, { vm.notes = it }, stringResource(R.string.asset_notes), singleLine = false, minLines = 2)
            SwitchRow(stringResource(R.string.fin_include_net_worth), vm.includeNw, { vm.includeNw = it })
            if (id != 0L) SwitchRow(stringResource(R.string.asset_disposed), vm.disposed, { vm.disposed = it })
            vm.error?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error) }
        }
    }
    if (confirm) ConfirmDialog(stringResource(R.string.confirm_delete_title), stringResource(R.string.asset_delete_confirm), stringResource(R.string.action_delete), true,
        { vm.delete { nav.popBackStack(Routes.ASSETS, inclusive = false) } }, { confirm = false })
}
