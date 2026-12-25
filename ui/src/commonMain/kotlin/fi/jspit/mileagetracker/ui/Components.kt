package fi.jspit.mileagetracker.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import fi.jspit.mileagetracker.domain.Field
import kotlinx.datetime.LocalDate

private const val MILLIS_PER_DAY = 86_400_000L

/** A text field of the open form, with what is wrong with it below. */
@Composable
fun AppState.FormField(
    field: Field,
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    keyboard: KeyboardType = KeyboardType.Text,
    lines: Int = 1,
    hint: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    onChange: (String) -> Unit,
) {
    val problem = problems[field]
    val below = problem?.let(strings::problem) ?: hint
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        modifier = modifier.fillMaxWidth(),
        label = { Text(label) },
        isError = problem != null,
        supportingText = below?.let { { Text(it) } },
        trailingIcon = trailing,
        singleLine = lines == 1,
        minLines = lines,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, keyboardType = keyboard),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppState.DateField(
    field: Field,
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    hint: String? = null,
    onChange: (String) -> Unit,
) {
    var choosing by remember { mutableStateOf(false) }
    val s = strings
    FormField(field, label, value, modifier, hint = hint, trailing = {
        IconButton(onClick = { choosing = true }) { Icon(Icons.Filled.DateRange, contentDescription = "${s.chooseDate}: $label") }
    }, onChange = onChange)
    if (!choosing) return
    val shown = numbers.parseDate(value) ?: today()
    val picker = rememberDatePickerState(initialSelectedDateMillis = shown.toEpochDays() * MILLIS_PER_DAY)
    DatePickerDialog(
        onDismissRequest = { choosing = false },
        confirmButton = {
            TextButton(onClick = {
                picker.selectedDateMillis?.let { onChange(numbers.date(LocalDate.fromEpochDays(it / MILLIS_PER_DAY))) }
                choosing = false
            }) { Text("OK") }
        },
        dismissButton = { TextButton(onClick = { choosing = false }) { Text(s.cancel) } },
    ) { DatePicker(picker) }
}

/** One of a few choices, all in sight. */
@Composable
fun <T> Choice(
    label: String?,
    options: List<Pair<T, String>>,
    selected: T,
    modifier: Modifier = Modifier,
    onSelect: (T) -> Unit,
) {
    Column(modifier.fillMaxWidth()) {
        if (label != null) Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Column(Modifier.selectableGroup()) {
            for ((value, text) in options) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .selectable(value == selected, role = Role.RadioButton) { onSelect(value) },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    RadioButton(selected = value == selected, onClick = null)
                    Text(text)
                }
            }
        }
    }
}

@Composable
fun Heading(
    text: String,
    modifier: Modifier = Modifier,
) = Text(text, modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall)

@Composable
fun Section(
    title: String?,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (title != null) Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

/** A row of a list that opens its form. */
@Composable
fun ItemCard(
    onClick: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        onClick,
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) { Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp), content = content) }
}

@Composable
fun Quiet(
    text: String,
    modifier: Modifier = Modifier,
) = Text(text, modifier, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

/** Two fields next to each other, or one below the other when there is no room. */
@Composable
fun SideBySide(
    first: @Composable (Modifier) -> Unit,
    second: @Composable (Modifier) -> Unit,
) = BoxWithConstraints {
    if (maxWidth >= 480.dp) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            first(Modifier.weight(1f))
            second(Modifier.weight(1f))
        }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            first(Modifier)
            second(Modifier)
        }
    }
}

/** A form with its buttons. */
@Composable
fun EditorPage(
    state: AppState,
    title: String,
    onDelete: (() -> Unit)?,
    fields: @Composable ColumnScope.() -> Unit,
) {
    val s = state.strings
    Column(
        Modifier.widthIn(max = 640.dp).verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Heading(title)
        Section(title = null, content = fields)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = state::save) { Text(s.save) }
            TextButton(onClick = { state.leaveEditor() }) { Text(s.cancel) }
            Spacer(Modifier.weight(1f))
            if (onDelete != null) {
                TextButton(onClick = onDelete, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) {
                    Text(s.delete)
                }
            }
        }
    }
}
