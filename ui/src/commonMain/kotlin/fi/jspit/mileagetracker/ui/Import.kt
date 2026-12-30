package fi.jspit.mileagetracker.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import fi.jspit.mileagetracker.domain.Journey
import fi.jspit.mileagetracker.domain.Kind
import fi.jspit.mileagetracker.domain.Vehicle
import fi.jspit.mileagetracker.io.CsvColumn
import fi.jspit.mileagetracker.io.ImportPlan
import fi.jspit.mileagetracker.io.RowFault

/** How many journeys and mistakes are shown. The rest are counted, and all mistakes can be saved as a file. */
private const val SHOWN_JOURNEYS = 5
private const val SHOWN_FAULTS = 20

/** What a CSV file has and what importing it would do. Nothing has been changed yet. */
@Composable
fun ImportScreen(
    state: AppState,
    import: Editor.OfImport,
) {
    val s = state.strings
    val plan = import.plan
    val options = import.options
    Column(
        Modifier.widthIn(max = 640.dp).verticalScroll(rememberScrollState()).padding(listPadding),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Heading(s.importCsv)
        Section(s.summary) {
            if (options.missing.isEmpty()) {
                SummaryOf(plan, state)
            } else {
                Amount(s.rowsInFile, plan.rows)
                Caution("${s.chooseColumns} ${options.missing.joinToString { it.header(state.language) }}")
            }
        }
        if (plan.faults.isNotEmpty()) {
            Section(s.mistakes) {
                for (fault in plan.faults.take(SHOWN_FAULTS)) Text(faultText(state, fault))
                if (plan.faults.size > SHOWN_FAULTS) Quiet(s.andMore(plan.faults.size - SHOWN_FAULTS))
                OutlinedButton(onClick = { state.saveFaults(plan) }) { Text(s.saveMistakes) }
            }
        }
        if (plan.newVehicles.isNotEmpty()) {
            Section("${s.newVehicles}: ${plan.newVehicles.size}") {
                Text(plan.newVehicles.joinToString(limit = SHOWN_FAULTS, transform = ::nameOf))
                Choice(
                    null,
                    listOf(true to s.addThem, false to s.leaveOutJourneys),
                    options.addVehicles,
                ) { state.change(options.copy(addVehicles = it)) }
            }
        }
        if (plan.withoutVehicle > 0) {
            Section("${s.rowsWithoutVehicle}: ${plan.withoutVehicle}") {
                val choices = state.vehicles.filter { !it.archived }.map { it.id to nameOf(it) }
                Choice(null, listOf(null to s.none) + choices, options.vehicleId) { state.change(options.copy(vehicleId = it)) }
            }
        }
        if (plan.duplicates.isNotEmpty()) {
            Section("${s.duplicatesFound}: ${plan.duplicates.size}") {
                Quiet("${s.row}: ${plan.duplicates.joinToString(limit = SHOWN_FAULTS)}")
                Choice(
                    null,
                    listOf(false to s.leaveOut, true to s.addAnyway),
                    options.addDuplicates,
                ) { state.change(options.copy(addDuplicates = it)) }
            }
        }
        if (plan.journeys.isNotEmpty()) {
            Section(s.firstOnes) {
                val vehicles = (plan.before.vehicles + plan.vehicles).associateBy { it.id }
                for (journey in plan.journeys.take(SHOWN_JOURNEYS)) JourneyText(state, journey, vehicles[journey.vehicleId])
            }
        }
        Section(s.fileFormat) {
            Choice(s.delimiter, listOf(';' to s.semicolon, ',' to s.comma, '\t' to s.tab), import.table.delimiter) { state.change(it) }
            Choice(
                s.decimalSeparator,
                listOf(',' to s.decimalComma, '.' to s.decimalPoint),
                options.decimal,
            ) { state.change(options.copy(decimal = it)) }
        }
        Section(s.columns) {
            Quiet(s.columnsHint)
            for (column in CsvColumn.entries) {
                ColumnChoice(state, column, import.table.header, options.columns[column]) { chosen ->
                    state.change(options.copy(columns = if (chosen == null) options.columns - column else options.columns + (column to chosen)))
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = state::save, enabled = plan.journeys.isNotEmpty() && !state.busy) { Text(s.importCount(plan.journeys.size)) }
            TextButton(onClick = { state.leaveEditor() }) { Text(s.cancel) }
        }
    }
}

@Composable
private fun SummaryOf(
    plan: ImportPlan,
    state: AppState,
) {
    val s = state.strings
    Amount(s.rowsInFile, plan.rows)
    Amount(s.journeysToAdd, plan.journeys.size)
    if (plan.vehicles.isNotEmpty()) Amount(s.vehiclesToAdd, plan.vehicles.size)
    Text("${s.totalDistance}: ${state.numbers.km(plan.journeys.sumOf { it.meters })}")
    if (plan.recorded > 0) {
        Amount(s.withRecorded, plan.recorded)
        Text("${s.compensation}: ${state.numbers.euros(plan.journeys.sumOf { it.recorded?.cents ?: 0 })}")
    }
    val without = plan.journeys.count { it.kind == Kind.BUSINESS && it.recorded == null }
    if (without > 0) Amount(s.withoutRecorded, without)
    if (plan.withoutId > 0) Caution("${s.withoutId}: ${plan.withoutId}")
    if (plan.differFromOdometer > 0) Caution("${s.differFromOdometer}: ${plan.differFromOdometer}")
    if (plan.faultyRows > 0) Caution("${s.withMistakes}: ${plan.faultyRows}")
}

@Composable
private fun JourneyText(
    state: AppState,
    journey: Journey,
    vehicle: Vehicle?,
) {
    val s = state.strings
    val n = state.numbers
    val kind = if (journey.kind == Kind.PRIVATE) s.private else journey.purpose
    val money = journey.recorded?.let { n.euros(it.cents) }
    Column {
        Text("${journey.origin} – ${journey.destination}, ${n.km(journey.meters)}")
        Quiet(listOfNotNull(n.date(journey.date), kind, vehicle?.name, money).joinToString(" · "))
        ReferencesOf(journey)
    }
}

/** A button that tells what is chosen, and opens the names of the columns. */
@Composable
private fun ColumnChoice(
    state: AppState,
    column: CsvColumn,
    header: List<String>,
    selected: Int?,
    onSelect: (Int?) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    val none = state.strings.notInFile

    fun name(at: Int) = header.getOrNull(at).orEmpty().ifEmpty { "${at + 1}" }
    Box {
        OutlinedButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth()) {
            Text(column.header(state.language), Modifier.weight(1f))
            Text(
                selected?.let(::name) ?: none,
                color =
                    if (selected ==
                        null
                    ) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
            )
        }
        DropdownMenu(open, onDismissRequest = { open = false }) {
            for (at in listOf(null) + header.indices) {
                DropdownMenuItem(text = { Text(at?.let(::name) ?: none) }, onClick = {
                    open = false
                    onSelect(at)
                })
            }
        }
    }
}

private fun nameOf(vehicle: Vehicle) = if (vehicle.plate.isEmpty()) vehicle.name else "${vehicle.name} (${vehicle.plate})"

private fun faultText(
    state: AppState,
    fault: RowFault,
): String {
    val s = state.strings
    val what = listOfNotNull(fault.column?.header(state.language), fault.text.ifEmpty { null }?.let { "”$it”" }, s.problem(fault.problem))
    return s.mistakeAt(fault.line, what.joinToString(" – "))
}
