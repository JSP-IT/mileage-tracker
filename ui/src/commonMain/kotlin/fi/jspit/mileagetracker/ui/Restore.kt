package fi.jspit.mileagetracker.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import fi.jspit.mileagetracker.domain.Log
import fi.jspit.mileagetracker.domain.RestoreMode
import fi.jspit.mileagetracker.domain.RestorePlan
import kotlinx.datetime.LocalDate

/** What a backup has and what restoring it would do. Nothing has been changed yet. */
@Composable
fun RestoreScreen(
    state: AppState,
    restore: Editor.OfRestore,
) {
    val s = state.strings
    val backup = restore.backup
    Column(
        Modifier.widthIn(max = 640.dp).verticalScroll(rememberScrollState()).padding(listPadding),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Heading(s.restoreBackup)
        Section(s.inBackup) {
            Text(s.backupMade(state.numbers.date(backup.created), backup.app))
            Amounts(state, restore.inBackup)
            if (backup.unknown.isNotEmpty()) Caution("${s.unknownFields} ${backup.unknown.joinToString()}")
        }
        Section(s.onDevice) {
            if (restore.onDevice.isEmpty) Text(s.logIsEmpty) else Amounts(state, restore.onDevice)
        }
        if (!restore.onDevice.isEmpty) {
            Section(s.howToRestore) {
                Choice(null, listOf(RestoreMode.MERGE to s.merge, RestoreMode.REPLACE to s.replace), restore.mode) { state.choose(it!!) }
                when (restore.mode) {
                    RestoreMode.REPLACE -> {
                        Caution(s.replaceText)
                        OutlinedButton(onClick = state::backUp) { Text(s.backUpFirst) }
                    }
                    RestoreMode.MERGE -> restore.plan?.let { MergeText(state, it) }
                    null -> Unit
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = state::save, enabled = restore.possible && !state.busy) { Text(s.restore) }
            TextButton(onClick = { state.leaveEditor() }) { Text(s.cancel) }
        }
    }
}

@Composable
private fun Amounts(
    state: AppState,
    summary: Summary,
) {
    val s = state.strings
    val n = state.numbers
    Amount(s.journeys, summary.journeys)
    if (summary.first != null && summary.last != null) Quiet("${n.date(summary.first)} – ${n.date(summary.last)}")
    Amount(s.vehicles, summary.vehicles)
    Amount(s.rateCount, summary.rates)
    if (summary.references > 0) Amount(s.references, summary.references)
    Text("${s.compensation}: ${n.euros(summary.cents)}")
}

@Composable
internal fun Amount(
    label: String,
    count: Int,
) = Text("$label: $count")

/** Something to notice. The words tell it, not only the colour. */
@Composable
internal fun Caution(text: String) = Text(text, color = MaterialTheme.colorScheme.error)

@Composable
private fun MergeText(
    state: AppState,
    plan: RestorePlan,
) {
    val s = state.strings
    Text(if (plan.add.isEmpty) s.nothingToAdd else s.mergeText)
    Amount(s.journeysToAdd, plan.add.journeys.size)
    Amount(s.vehiclesToAdd, plan.add.vehicles.size)
    Amount(s.ratesToAdd, plan.add.rates.size)
    if (!plan.add.references.isEmpty) Amount(s.referencesToAdd, plan.add.references.size)
    for ((label, count) in listOf(
        s.alreadySame to plan.same,
        s.keptOwn to plan.keptOwn,
        s.duplicatesLeftOut to plan.duplicates,
        s.ratesLeftOut to plan.ratesLeftOut,
        s.matchedVehicles to plan.matchedVehicles,
    )) {
        if (count > 0) Amount(label, count)
    }
    if (plan.changedJourneys > 0) Caution("${s.changedByRates}: ${plan.changedJourneys}")
    if (plan.differentCompensation > 0) Caution("${s.differentCompensation}: ${plan.differentCompensation}")
}

/** The amounts of a log, counted once. */
data class Summary(
    val journeys: Int,
    val vehicles: Int,
    val rates: Int,
    val first: LocalDate?,
    val last: LocalDate?,
    val cents: Long,
    val references: Int,
) {
    constructor(log: Log) : this(
        journeys = log.journeys.size,
        vehicles = log.vehicles.size,
        rates = log.rates.size,
        first = log.journeys.minOfOrNull { it.date },
        last = log.journeys.maxOfOrNull { it.date },
        cents = log.compensations().values.sumOf { it ?: 0 },
        references = log.references.size,
    )

    val isEmpty: Boolean get() = journeys + vehicles + rates + references == 0
}
