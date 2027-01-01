package fi.jspit.mileagetracker.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import fi.jspit.mileagetracker.domain.Field
import fi.jspit.mileagetracker.domain.Journey
import fi.jspit.mileagetracker.domain.JourneyForm
import fi.jspit.mileagetracker.domain.Kind
import fi.jspit.mileagetracker.domain.Report
import fi.jspit.mileagetracker.domain.ReportRow
import fi.jspit.mileagetracker.domain.UNSAVED

/** Room below a list, so that the button does not cover the last row. */
internal val listPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 96.dp)

@Composable
fun JourneysScreen(state: AppState) {
    val s = state.strings
    LazyColumn(Modifier.fillMaxWidth(), contentPadding = listPadding, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item { PeriodBar(state) }
        item { Totals(state, state.report) }
        if (state.report.rows.isEmpty()) item { Quiet(if (state.vehicles.isEmpty()) s.firstVehicle else s.noJourneys) }
        items(state.report.rows.asReversed(), key = { it.journey.id }) { JourneyCard(state, it) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PeriodBar(state: AppState) {
    val s = state.strings
    val period = state.period
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { state.show(period.move(-1)) }) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = s.previous)
            }
            Heading(state.title(period))
            IconButton(onClick = { state.show(period.move(1)) }) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = s.next)
            }
        }
        FilterChip(!period.wholeYear, onClick = { state.show(Period.month(dayToShow(state))) }, label = { Text(s.month) })
        FilterChip(period.wholeYear, onClick = { state.show(Period.year(period.first)) }, label = { Text(s.year) })
        OutlinedButton(onClick = state::export, enabled = state.report.rows.isNotEmpty()) { Text(s.export) }
        // Only someone who uses customers and projects needs this.
        if (state.hasCustomerJourneys) OutlinedButton(onClick = state::exportForInvoices) { Text(s.exportForInvoices) }
    }
}

/** From the current year to the current month, and from another year to its January. */
private fun dayToShow(state: AppState) =
    if (state.period.wholeYear && state.today().year == state.period.first.year) state.today() else state.period.first

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Totals(
    state: AppState,
    report: Report,
) {
    val s = state.strings
    Section(title = null) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(32.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Total(s.business, state.numbers.km(report.businessMeters))
            Total(s.private, state.numbers.km(report.privateMeters))
            Total(s.compensation, state.numbers.euros(report.cents))
        }
        if (report.withoutRate > 0) Text(s.withoutRateCount(report.withoutRate), color = MaterialTheme.colorScheme.error)
    }
}

@Composable
private fun Total(
    label: String,
    value: String,
) = Column {
    Quiet(label)
    Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
}

@Composable
private fun JourneyCard(
    state: AppState,
    row: ReportRow,
) {
    val s = state.strings
    val n = state.numbers
    val journey = row.journey
    ItemCard(onClick = { state.edit(Editor.OfJourney(JourneyForm(journey, n))) }) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Text("${journey.origin} – ${journey.destination}", Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
            Text(n.km(journey.meters), fontWeight = FontWeight.SemiBold)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            val vehicle = state.vehicles.find { it.id == journey.vehicleId }?.name
            val kind = if (journey.kind == Kind.PRIVATE) s.private else journey.purpose
            Quiet(listOfNotNull(n.date(journey.date), kind, vehicle).joinToString(" · "), Modifier.weight(1f))
            val cents = row.cents
            when {
                cents != null -> Quiet(n.euros(cents))
                journey.kind == Kind.BUSINESS -> Text(s.withoutRate, color = MaterialTheme.colorScheme.error)
            }
        }
        ReferencesOf(journey)
    }
}

/** The customer and the project of a journey, if it has them. */
@Composable
internal fun ReferencesOf(journey: Journey) {
    val names = listOfNotNull(journey.customer?.title, journey.project?.title)
    if (names.isNotEmpty()) Quiet(names.joinToString(" · "))
}

@Composable
fun JourneyEditor(
    state: AppState,
    form: JourneyForm,
) {
    val s = state.strings

    fun change(
        form: JourneyForm,
        vararg fields: Field,
    ) = state.change(Editor.OfJourney(form), *fields)
    EditorPage(
        state,
        title = if (form.version == UNSAVED) s.addJourney else s.editJourney,
        onDelete = if (form.version == UNSAVED) null else ({ state.askToDelete(form) }),
    ) {
        state.DateField(Field.DATE, s.date, form.date) { change(form.copy(date = it), Field.DATE) }
        SideBySide({ modifier ->
            state.FormField(Field.ORIGIN, s.origin, form.origin, modifier) { change(form.copy(origin = it), Field.ORIGIN) }
        }, { modifier ->
            state.FormField(Field.DESTINATION, s.destination, form.destination, modifier) { change(form.copy(destination = it), Field.DESTINATION) }
        })
        Choice(null, listOf(Kind.BUSINESS to s.business, Kind.PRIVATE to s.private), form.kind) { change(form.copy(kind = it), Field.PURPOSE) }
        state.FormField(Field.PURPOSE, s.purpose, form.purpose) { change(form.copy(purpose = it), Field.PURPOSE) }
        if (form.kind == Kind.BUSINESS) ReferenceFields(state, form) { change(it) }
        val choices = state.vehicles.filter { !it.archived || it.id == form.vehicleId }
        Choice(s.vehicle, choices.map { it.id to it.name }, form.vehicleId) { change(form.copy(vehicleId = it), Field.VEHICLE) }
        val readings = arrayOf(Field.ODOMETER_START, Field.ODOMETER_END, Field.DISTANCE)
        SideBySide({ modifier ->
            state.FormField(
                Field.ODOMETER_START,
                s.odometerStart,
                form.odometerStart,
                modifier,
                KeyboardType.Number,
                hint = state.lastReadings[form.vehicleId]?.let { s.lastReading(state.numbers.wholeKm(it)) },
            ) { change(form.copy(odometerStart = it), *readings) }
        }, { modifier ->
            state.FormField(Field.ODOMETER_END, s.odometerEnd, form.odometerEnd, modifier, KeyboardType.Number) {
                change(form.copy(odometerEnd = it), *readings)
            }
        })
        state.FormField(Field.DISTANCE, s.distance, form.distance, keyboard = KeyboardType.Decimal, hint = s.distanceHint) {
            change(form.copy(distance = it), Field.DISTANCE)
        }
        form.recorded?.takeIf { form.kind == Kind.BUSINESS }?.let { recorded ->
            val rate = recorded.perKm?.let { " (${state.numbers.perKm(it)})" }.orEmpty()
            val choices = listOf(true to s.keepRecorded(state.numbers.euros(recorded.cents) + rate), false to s.countFromRates)
            Choice(s.compensation, choices, form.keepRecorded) { change(form.copy(keepRecorded = it)) }
        }
        state.FormField(Field.NOTES, s.notes, form.notes, lines = 2) { change(form.copy(notes = it), Field.NOTES) }
    }
}
