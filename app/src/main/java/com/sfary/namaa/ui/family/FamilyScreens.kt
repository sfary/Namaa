package com.sfary.namaa.ui.family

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
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Celebration
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Event
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.style.TextDecoration
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.sfary.namaa.R
import com.sfary.namaa.data.db.entity.FamilyMemberEntity
import com.sfary.namaa.data.db.entity.OccasionEntity
import com.sfary.namaa.data.db.entity.OccasionType
import com.sfary.namaa.data.db.entity.OwnerType
import com.sfary.namaa.data.db.entity.Relation
import com.sfary.namaa.data.repo.UpcomingKind
import com.sfary.namaa.data.repo.UpcomingOccasion
import com.sfary.namaa.data.repo.ValidationException
import com.sfary.namaa.domain.money.CurrencyRules
import com.sfary.namaa.domain.money.MoneyParser
import com.sfary.namaa.ui.LocalFormatters
import com.sfary.namaa.ui.LocalSettings
import com.sfary.namaa.ui.appContainer
import com.sfary.namaa.ui.components.ConfirmDialog
import com.sfary.namaa.ui.components.DateField
import com.sfary.namaa.ui.components.DropdownField
import com.sfary.namaa.ui.components.FormTextField
import com.sfary.namaa.ui.components.LinksSection
import com.sfary.namaa.ui.components.MoneyField
import com.sfary.namaa.ui.components.NamaaTopBar
import com.sfary.namaa.ui.components.SectionCard
import com.sfary.namaa.ui.components.SegmentedChoice
import com.sfary.namaa.ui.components.SettingsRow
import com.sfary.namaa.ui.components.SwitchRow
import com.sfary.namaa.ui.components.ThinDivider
import com.sfary.namaa.ui.components.parsedMinor
import com.sfary.namaa.ui.navigation.Routes
import com.sfary.namaa.ui.theme.Spacing
import kotlinx.coroutines.launch

@Composable
fun relationLabel(r: Relation): String = stringResource(
    when (r) {
        Relation.SPOUSE -> R.string.rel_spouse; Relation.SON -> R.string.rel_son; Relation.DAUGHTER -> R.string.rel_daughter
        Relation.FATHER -> R.string.rel_father; Relation.MOTHER -> R.string.rel_mother; Relation.BROTHER -> R.string.rel_brother
        Relation.SISTER -> R.string.rel_sister; Relation.GRANDPARENT -> R.string.rel_grandparent; Relation.RELATIVE -> R.string.rel_relative
        Relation.FRIEND -> R.string.rel_friend; Relation.OTHER -> R.string.rel_other
    },
)

@Composable
fun upcomingTitle(o: UpcomingOccasion): String = when (o.kind) {
    UpcomingKind.BIRTHDAY -> stringResource(R.string.fam_birthday_of, o.title)
    else -> o.title + (o.memberName?.let { " · $it" } ?: "")
}

@Composable
fun upcomingWhen(o: UpcomingOccasion): String {
    val f = LocalFormatters.current
    val day = when (o.daysUntil) { 0L -> stringResource(R.string.fam_today); 1L -> stringResource(R.string.fam_tomorrow); else -> stringResource(R.string.fam_in_days, o.daysUntil.toInt()) }
    val years = o.years?.takeIf { it > 0 }?.let {
        if (o.kind == UpcomingKind.BIRTHDAY) stringResource(R.string.fam_turns, it) else stringResource(R.string.fam_years, it)
    }
    return listOfNotNull(f.date(o.next), day, years).joinToString(" · ")
}

@Composable
fun FamilyScreen(nav: NavController) {
    val c = appContainer()
    val repo = c.familyRepository
    val upcoming by remember { repo.observeUpcoming(60) }.collectAsStateWithLifecycle(emptyList())
    val members by remember { repo.observeMembers() }.collectAsStateWithLifecycle(emptyList())
    val occasions by remember { repo.observeOccasions() }.collectAsStateWithLifecycle(emptyList())
    val f = LocalFormatters.current
    Scaffold(topBar = { NamaaTopBar(stringResource(R.string.module_family), onBack = { nav.popBackStack() }) }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(Spacing.lg).testTag("family"), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            SectionCard(title = stringResource(R.string.fam_upcoming)) {
                if (upcoming.isEmpty()) Text(stringResource(R.string.fam_upcoming_empty), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                upcoming.forEachIndexed { i, o ->
                    if (i > 0) ThinDivider()
                    SettingsRow(upcomingTitle(o), upcomingWhen(o), if (o.kind == UpcomingKind.BIRTHDAY) Icons.Filled.Cake else Icons.Filled.Celebration,
                        onClick = { nav.navigate(if (o.kind == UpcomingKind.BIRTHDAY) Routes.memberEditor(o.sourceId) else Routes.occasionEditor(o.sourceId)) })
                }
            }
            SectionCard(title = stringResource(R.string.fam_members), action = {
                TextButton(onClick = { nav.navigate(Routes.memberEditor(0)) }, modifier = Modifier.testTag("member_add")) { Icon(Icons.Filled.Add, null); Text(stringResource(R.string.action_add)) }
            }) {
                if (members.isEmpty()) Text(stringResource(R.string.fam_members_empty), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                members.forEachIndexed { i, m ->
                    if (i > 0) ThinDivider()
                    SettingsRow(m.name, relationLabel(m.relation) + (m.birthDate?.let { " · " + f.date(it) } ?: ""), onClick = { nav.navigate(Routes.memberEditor(m.id)) })
                }
            }
            SectionCard(title = stringResource(R.string.fam_occasions), action = {
                TextButton(onClick = { nav.navigate(Routes.occasionEditor(0)) }, modifier = Modifier.testTag("occasion_add")) { Icon(Icons.Filled.Add, null); Text(stringResource(R.string.action_add)) }
            }) {
                if (occasions.isEmpty()) Text(stringResource(R.string.fam_occasions_empty), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                occasions.forEachIndexed { i, o ->
                    if (i > 0) ThinDivider()
                    SettingsRow(o.title, f.date(o.date) + if (o.yearly) " · " + stringResource(R.string.fam_yearly) else "", Icons.Filled.Event, onClick = { nav.navigate(Routes.occasionEditor(o.id)) })
                }
            }
        }
    }
}

/** Gift ideas for a member or an occasion: add, tick as bought, delete; prices add up per currency. */
@Composable
private fun GiftIdeas(memberId: Long?, occasionId: Long?, budget: Pair<Long, String>? = null) {
    val c = appContainer()
    val f = LocalFormatters.current
    val repo = c.familyRepository
    val gifts by remember(memberId, occasionId) { repo.observeGifts(memberId, occasionId) }.collectAsStateWithLifecycle(emptyList())
    val scope = rememberCoroutineScope()
    var title by rememberSaveable { mutableStateOf("") }
    var price by rememberSaveable { mutableStateOf("") }
    val currency = budget?.second ?: LocalSettings.current.primaryCurrency
    SectionCard(title = stringResource(R.string.fam_gifts)) {
        gifts.forEach { g ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(g.isBought, { scope.launch { repo.setBought(g.id, it) } })
                Column(Modifier.weight(1f)) {
                    Text(g.title, textDecoration = if (g.isBought) TextDecoration.LineThrough else null)
                    if (g.priceMinor != null && g.currency != null) Text(f.money(g.priceMinor, g.currency), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = { scope.launch { repo.deleteGift(g.id) } }) { Icon(Icons.Filled.Delete, stringResource(R.string.action_delete)) }
            }
        }
        budget?.let { (amount, cur) ->
            val spent = gifts.filter { it.currency == cur }.sumOf { it.priceMinor ?: 0 }
            Text(stringResource(R.string.fam_budget_used, f.money(spent, cur), f.money(amount, cur)), style = MaterialTheme.typography.labelLarge,
                color = if (spent > amount) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
        }
        OutlinedTextField(title, { title = it }, label = { Text(stringResource(R.string.fam_gift_idea)) }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("gift_title"))
        Row(verticalAlignment = Alignment.CenterVertically) {
            MoneyField(stringResource(R.string.fam_gift_price), price, { price = it }, currency, Modifier.weight(1f), testTag = "gift_price")
            TextButton(onClick = {
                scope.launch {
                    runCatching { repo.addGift(title, memberId, occasionId, parsedMinor(price, currency), currency) }.onSuccess { title = ""; price = "" }
                }
            }, enabled = title.isNotBlank(), modifier = Modifier.testTag("gift_add")) { Icon(Icons.Filled.CardGiftcard, null); Text(stringResource(R.string.action_add)) }
        }
    }
}

@Composable
fun MemberEditorScreen(nav: NavController, id: Long) {
    val c = appContainer()
    val repo = c.familyRepository
    val scope = rememberCoroutineScope()
    var loaded by rememberSaveable { mutableStateOf(id == 0L) }
    var name by rememberSaveable { mutableStateOf("") }
    var relation by rememberSaveable { mutableStateOf(Relation.OTHER) }
    var birth by rememberSaveable { mutableStateOf<java.time.LocalDate?>(null) }
    var notes by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf<Int?>(null) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var original by remember { mutableStateOf<FamilyMemberEntity?>(null) }
    androidx.compose.runtime.LaunchedEffect(id) {
        if (id != 0L && !loaded) repo.member(id)?.let { m -> original = m; name = m.name; relation = m.relation; birth = m.birthDate; notes = m.notes }
        else if (id != 0L) original = repo.member(id)
        loaded = true
    }
    Scaffold(topBar = {
        NamaaTopBar(stringResource(if (id == 0L) R.string.fam_new_member else R.string.fam_edit_member), onBack = { nav.popBackStack() }) {
            if (id != 0L) IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Filled.Delete, stringResource(R.string.action_delete)) }
            TextButton(onClick = {
                scope.launch {
                    try {
                        val base = original ?: FamilyMemberEntity(name = "", createdAt = 0, updatedAt = 0)
                        repo.saveMember(base.copy(name = name, relation = relation, birthDate = birth, notes = notes)); nav.popBackStack()
                    } catch (e: ValidationException) { error = e.messageRes }
                }
            }, modifier = Modifier.testTag("member_save")) { Text(stringResource(R.string.action_save)) }
        }
    }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).imePadding().verticalScroll(rememberScrollState()).padding(Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            FormTextField(name, { name = it }, stringResource(R.string.fam_name), Modifier.testTag("member_name"))
            DropdownField(stringResource(R.string.fam_relation), Relation.entries, relation, { relationLabel(it) }, { relation = it })
            DateField(stringResource(R.string.fam_birth_date), birth, { birth = it }, clearable = true)
            Text(stringResource(R.string.fam_birthday_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FormTextField(notes, { notes = it }, stringResource(R.string.fam_notes), singleLine = false, minLines = 2)
            error?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error) }
            if (id != 0L) {
                GiftIdeas(memberId = id, occasionId = null)
                Text(stringResource(R.string.fam_documents_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                LinksSection(OwnerType.MEMBER, id, onOpen = { nav.navigate(Routes.open(it.type, it.id)) })
            }
        }
    }
    if (confirmDelete) ConfirmDialog(stringResource(R.string.confirm_delete_title), stringResource(R.string.fam_delete_member_body), stringResource(R.string.action_delete), true,
        { scope.launch { repo.deleteMember(id); nav.popBackStack() } }, { confirmDelete = false })
}

@Composable
fun OccasionEditorScreen(nav: NavController, id: Long) {
    val c = appContainer()
    val repo = c.familyRepository
    val members by remember { repo.observeMembers() }.collectAsStateWithLifecycle(emptyList())
    val scope = rememberCoroutineScope()
    val defaultCurrency = LocalSettings.current.primaryCurrency
    var loaded by rememberSaveable { mutableStateOf(id == 0L) }
    var title by rememberSaveable { mutableStateOf("") }
    var type by rememberSaveable { mutableStateOf(OccasionType.OCCASION) }
    var date by rememberSaveable { mutableStateOf(c.time.today()) }
    var yearly by rememberSaveable { mutableStateOf(true) }
    var memberId by rememberSaveable { mutableStateOf<Long?>(null) }
    var remindDays by rememberSaveable { mutableStateOf("3") }
    var budget by rememberSaveable { mutableStateOf("") }
    var currency by rememberSaveable { mutableStateOf(defaultCurrency) }
    var notes by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf<Int?>(null) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var original by remember { mutableStateOf<OccasionEntity?>(null) }
    androidx.compose.runtime.LaunchedEffect(id) {
        val o = if (id != 0L) repo.occasion(id) else null
        original = o
        if (o != null && !loaded) {
            title = o.title; type = o.type; date = o.date; yearly = o.yearly; memberId = o.memberId; remindDays = o.remindDaysBefore.toString()
            budget = o.budgetMinor?.let { MoneyParser.toEditable(it, o.currency ?: defaultCurrency) } ?: ""; currency = o.currency ?: defaultCurrency; notes = o.notes
        }
        loaded = true
    }
    Scaffold(topBar = {
        NamaaTopBar(stringResource(if (id == 0L) R.string.fam_new_occasion else R.string.fam_edit_occasion), onBack = { nav.popBackStack() }) {
            if (id != 0L) IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Filled.Delete, stringResource(R.string.action_delete)) }
            TextButton(onClick = {
                scope.launch {
                    error = null
                    val budgetMinor = if (budget.isBlank()) null else parsedMinor(budget, currency) ?: run { error = R.string.fin_error_amount; return@launch }
                    val days = remindDays.ifBlank { "0" }.toIntOrNull() ?: run { error = R.string.sub_error_remind_days; return@launch }
                    try {
                        val base = original ?: OccasionEntity(title = "", date = date, createdAt = 0, updatedAt = 0)
                        repo.saveOccasion(base.copy(title = title, type = type, date = date, yearly = yearly, memberId = memberId, remindDaysBefore = days,
                            budgetMinor = budgetMinor, currency = currency, notes = notes))
                        nav.popBackStack()
                    } catch (e: ValidationException) { error = e.messageRes }
                }
            }, modifier = Modifier.testTag("occasion_save")) { Text(stringResource(R.string.action_save)) }
        }
    }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).imePadding().verticalScroll(rememberScrollState()).padding(Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            FormTextField(title, { title = it }, stringResource(R.string.fam_occasion_title), Modifier.testTag("occasion_title"))
            SegmentedChoice(OccasionType.entries, type, { stringResource(if (it == OccasionType.ANNIVERSARY) R.string.fam_type_anniversary else R.string.fam_type_occasion) }, { type = it })
            DateField(stringResource(R.string.fam_date), date, { date = it ?: date })
            SwitchRow(stringResource(R.string.fam_yearly), yearly, { yearly = it })
            DropdownField(stringResource(R.string.fam_member), listOf<FamilyMemberEntity?>(null) + members, members.firstOrNull { it.id == memberId },
                { it?.name ?: stringResource(R.string.fam_no_member) }, { memberId = it?.id }, placeholder = stringResource(R.string.fam_no_member))
            FormTextField(remindDays, { remindDays = it.filter(Char::isDigit).take(2) }, stringResource(R.string.sub_remind_days), keyboardType = KeyboardType.Number)
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                MoneyField(stringResource(R.string.fam_budget), budget, { budget = it }, currency, Modifier.weight(2f), testTag = "occasion_budget")
                DropdownField(stringResource(R.string.settings_currency), CurrencyRules.allCodes(), currency, { it }, { currency = it }, Modifier.weight(1f), searchable = true)
            }
            FormTextField(notes, { notes = it }, stringResource(R.string.fam_notes), singleLine = false, minLines = 2)
            error?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error) }
            if (id != 0L) GiftIdeas(memberId = null, occasionId = id, budget = original?.budgetMinor?.let { it to (original?.currency ?: currency) })
        }
    }
    if (confirmDelete) ConfirmDialog(stringResource(R.string.confirm_delete_title), stringResource(R.string.fam_delete_occasion_body), stringResource(R.string.action_delete), true,
        { scope.launch { repo.deleteOccasion(id); nav.popBackStack() } }, { confirmDelete = false })
}
