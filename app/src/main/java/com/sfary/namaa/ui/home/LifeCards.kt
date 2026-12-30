package com.sfary.namaa.ui.home

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.sfary.namaa.R
import com.sfary.namaa.adhkar.AdhkarSessionKind
import com.sfary.namaa.ui.LocalFormatters
import com.sfary.namaa.ui.appContainer
import com.sfary.namaa.ui.components.LabeledValue
import com.sfary.namaa.ui.components.ProgressRow
import com.sfary.namaa.ui.components.SectionCard
import com.sfary.namaa.ui.components.negativeColor
import com.sfary.namaa.ui.components.positiveColor
import com.sfary.namaa.ui.family.upcomingTitle
import com.sfary.namaa.ui.family.upcomingWhen
import com.sfary.namaa.ui.navigation.Routes
import com.sfary.namaa.ui.subscriptions.renewalText
import kotlinx.coroutines.launch

/** Dashboard cards of the phase 12–16 modules; each one reads its own figures from the database. */

@Composable
fun AdhkarCard(nav: NavController) {
    val repo = appContainer().adhkarRepository
    val morning by remember { repo.observeSession(AdhkarSessionKind.MORNING) }.collectAsStateWithLifecycle(null)
    val evening by remember { repo.observeSession(AdhkarSessionKind.EVENING) }.collectAsStateWithLifecycle(null)
    val totals by remember { repo.observeTotals() }.collectAsStateWithLifecycle(null)
    val f = LocalFormatters.current
    SectionCard(title = stringResource(R.string.module_adhkar), onClick = { nav.navigate(Routes.ADHKAR) }, modifier = Modifier.testTag("card_adhkar")) {
        listOfNotNull(morning, evening).forEach { s ->
            ProgressRow(s.percent, label = stringResource(if (s.kind == AdhkarSessionKind.MORNING) R.string.adhkar_morning else R.string.adhkar_evening) + " · " + f.percent(s.percent),
                color = if (s.complete) positiveColor() else MaterialTheme.colorScheme.primary)
        }
        totals?.let { Text(stringResource(R.string.counter_today, f.number(it.today)), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary) }
    }
}

@Composable
fun MedicationsCard(nav: NavController) {
    val repo = appContainer().medicationRepository
    val doses by remember { repo.observeDay() }.collectAsStateWithLifecycle(emptyList())
    val low by remember { repo.observeLowStock() }.collectAsStateWithLifecycle(emptyList())
    val scope = rememberCoroutineScope()
    val f = LocalFormatters.current
    SectionCard(title = stringResource(R.string.module_medications), onClick = { nav.navigate(Routes.MEDICATIONS) }, modifier = Modifier.testTag("card_medications")) {
        val pending = doses.filter { it.status == null }
        if (pending.isEmpty()) Text(stringResource(R.string.home_no_doses), color = MaterialTheme.colorScheme.onSurfaceVariant)
        pending.take(4).forEach { d ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(f.time(d.at.toLocalTime()) + "  " + d.medication.name, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                TextButton(onClick = { scope.launch { repo.markTaken(d.medication.id, d.at) } }) { Text(stringResource(R.string.med_taken_action)) }
            }
        }
        low.take(3).forEach { m -> Text(stringResource(R.string.rem_stock_title, m.name), color = negativeColor(), style = MaterialTheme.typography.labelLarge) }
    }
}

@Composable
fun SubscriptionsCard(nav: NavController) {
    val c = appContainer()
    val upcoming by remember { c.subscriptionRepository.observeUpcoming(14, 4) }.collectAsStateWithLifecycle(emptyList())
    val totals by remember { c.subscriptionRepository.observeTotals() }.collectAsStateWithLifecycle(emptyList())
    val f = LocalFormatters.current
    val today = c.time.today()
    SectionCard(title = stringResource(R.string.module_subscriptions), onClick = { nav.navigate(Routes.SUBSCRIPTIONS) }, modifier = Modifier.testTag("card_subscriptions")) {
        if (upcoming.isEmpty()) Text(stringResource(R.string.home_no_renewals), color = MaterialTheme.colorScheme.onSurfaceVariant)
        upcoming.forEach { s -> LabeledValue(s.name + " · " + f.money(s.amountMinor, s.currency), renewalText(s.nextRenewal, today), valueColor = if (s.nextRenewal <= today) negativeColor() else MaterialTheme.colorScheme.onSurface) }
        totals.forEach { t -> Text(stringResource(R.string.sub_per_month) + ": " + f.money(t.monthly, t.currency), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

@Composable
fun FamilyCard(nav: NavController) {
    val repo = appContainer().familyRepository
    val upcoming by remember { repo.observeUpcoming(14) }.collectAsStateWithLifecycle(emptyList())
    SectionCard(title = stringResource(R.string.module_family), onClick = { nav.navigate(Routes.FAMILY) }, modifier = Modifier.testTag("card_family")) {
        if (upcoming.isEmpty()) Text(stringResource(R.string.home_no_occasions), color = MaterialTheme.colorScheme.onSurfaceVariant)
        upcoming.take(4).forEach { o ->
            Text(upcomingTitle(o), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(upcomingWhen(o), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
fun HouseholdCard(nav: NavController) {
    val c = appContainer()
    val chores by remember { c.householdRepository.observeChores() }.collectAsStateWithLifecycle(emptyList())
    val lists by remember { c.householdRepository.observeLists() }.collectAsStateWithLifecycle(emptyList())
    val scope = rememberCoroutineScope()
    val today = c.time.today()
    SectionCard(title = stringResource(R.string.module_household), onClick = { nav.navigate(Routes.HOUSEHOLD) }, modifier = Modifier.testTag("card_household")) {
        val due = chores.filter { it.chore.isActive && !it.chore.nextDue.isAfter(today) }
        if (due.isEmpty()) Text(stringResource(R.string.home_no_chores), color = MaterialTheme.colorScheme.onSurfaceVariant)
        due.take(4).forEach { v ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(v.chore.title + (v.assignee?.let { " · " + it.name } ?: ""), Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                TextButton(onClick = { scope.launch { c.householdRepository.markDone(v.chore.id) } }) { Text(stringResource(R.string.action_done)) }
            }
        }
        val remaining = lists.sumOf { it.remaining }
        if (remaining > 0) Text(stringResource(R.string.home_items_to_buy, remaining), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
    }
}
