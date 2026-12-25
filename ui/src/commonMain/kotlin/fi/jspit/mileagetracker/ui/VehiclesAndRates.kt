package fi.jspit.mileagetracker.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import fi.jspit.mileagetracker.domain.Field
import fi.jspit.mileagetracker.domain.RateForm
import fi.jspit.mileagetracker.domain.UNSAVED
import fi.jspit.mileagetracker.domain.VehicleForm

@Composable
fun VehiclesScreen(state: AppState) {
    val s = state.strings
    LazyColumn(Modifier.fillMaxWidth(), contentPadding = listPadding, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item { Heading(s.vehicles) }
        if (state.vehicles.isEmpty()) item { Quiet(s.noVehicles) }
        items(state.vehicles, key = { it.id }) { vehicle ->
            ItemCard(onClick = { state.edit(Editor.OfVehicle(VehicleForm(vehicle))) }) {
                Text(vehicle.name, fontWeight = FontWeight.SemiBold)
                val reading = state.lastReadings[vehicle.id]?.let { s.lastReading(state.numbers.wholeKm(it)) }
                val details = listOfNotNull(vehicle.plate.ifEmpty { null }, reading, s.archived.takeIf { vehicle.archived })
                if (details.isNotEmpty()) Quiet(details.joinToString(" · "))
            }
        }
    }
}

@Composable
fun VehicleEditor(
    state: AppState,
    form: VehicleForm,
) {
    val s = state.strings
    EditorPage(
        state,
        title = if (form.version == UNSAVED) s.addVehicle else s.editVehicle,
        onDelete = if (form.version == UNSAVED) null else ({ state.askToDelete(form) }),
    ) {
        state.FormField(Field.NAME, s.name, form.name) { state.change(Editor.OfVehicle(form.copy(name = it)), Field.NAME) }
        state.FormField(Field.PLATE, s.plate, form.plate) { state.change(Editor.OfVehicle(form.copy(plate = it)), Field.PLATE) }
        if (form.version != UNSAVED) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .toggleable(form.archived, role = Role.Checkbox) { state.change(Editor.OfVehicle(form.copy(archived = it))) },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Checkbox(form.archived, onCheckedChange = null)
                Column {
                    Text(s.archived)
                    Quiet(s.archivedHint)
                }
            }
        }
    }
}

@Composable
fun RatesScreen(state: AppState) {
    val s = state.strings
    val n = state.numbers
    LazyColumn(Modifier.fillMaxWidth(), contentPadding = listPadding, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item { Heading(s.rates) }
        item { Quiet(s.ratesHint) }
        if (state.rates.isEmpty()) item { Quiet(s.noRates) }
        items(state.rates, key = { it.id }) { rate ->
            ItemCard(onClick = { state.edit(Editor.OfRate(RateForm(rate, n))) }) {
                Text(n.perKm(rate.perKm), fontWeight = FontWeight.SemiBold)
                val vehicle =
                    if (rate.vehicleId == null) {
                        s.allVehicles
                    } else {
                        state.vehicles
                            .find { it.id == rate.vehicleId }
                            ?.name
                            .orEmpty()
                    }
                Quiet("${s.period(n.date(rate.from), rate.until?.let(n::date))} · $vehicle")
            }
        }
    }
}

@Composable
fun RateEditor(
    state: AppState,
    form: RateForm,
) {
    val s = state.strings

    fun change(
        form: RateForm,
        vararg fields: Field,
    ) = state.change(Editor.OfRate(form), *fields)
    EditorPage(
        state,
        title = if (form.version == UNSAVED) s.addRate else s.editRate,
        onDelete = if (form.version == UNSAVED) null else ({ state.askToDelete(form) }),
    ) {
        state.FormField(Field.PER_KM, s.perKm, form.perKm, keyboard = KeyboardType.Decimal) { change(form.copy(perKm = it), Field.PER_KM) }
        SideBySide({ modifier ->
            state.DateField(Field.FROM, s.from, form.from, modifier) { change(form.copy(from = it), Field.FROM, Field.UNTIL) }
        }, { modifier ->
            state.DateField(Field.UNTIL, s.until, form.until, modifier, hint = s.untilHint) { change(form.copy(until = it), Field.UNTIL) }
        })
        val choices = state.vehicles.filter { !it.archived || it.id == form.vehicleId }
        Choice(s.vehicle, listOf<Pair<String?, String>>(null to s.allVehicles) + choices.map { it.id to it.name }, form.vehicleId) {
            change(form.copy(vehicleId = it))
        }
    }
}
