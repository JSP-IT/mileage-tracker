package fi.jspit.mileagetracker.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import fi.jspit.mileagetracker.domain.JourneyForm
import fi.jspit.mileagetracker.domain.Reference
import fi.jspit.mileagetracker.domain.SourceId

/** The list of customers and projects on the settings page. Without it, the forms do not mention them. */
@Composable
fun ReferencesSection(state: AppState) {
    val s = state.strings
    val list = state.references
    Section(s.references) {
        Text(s.referencesHint)
        if (!list.isEmpty) Quiet("${s.customers}: ${list.customers.size} · ${s.projects}: ${list.projects.size}")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = state::openReferences) { Text(s.importList) }
            if (!list.isEmpty) TextButton(onClick = state::askToDeleteReferences) { Text(s.removeList) }
        }
    }
}

/** What a file of customers and projects has and what it would change. Nothing has been changed yet. */
@Composable
fun ReferencesScreen(
    state: AppState,
    open: Editor.OfReferences,
) {
    val s = state.strings
    val plan = open.plan
    Column(
        Modifier.widthIn(max = 640.dp).verticalScroll(rememberScrollState()).padding(listPadding),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Heading(s.importList)
        Section(s.inFile) {
            Text(s.listMade(state.numbers.date(open.file.exported), s.suiteApp(open.file.app)))
            Amount(s.customers, open.file.references.customers.size)
            Amount(s.projects, open.file.references.projects.size)
        }
        Section(s.whatChanges) {
            Amount(s.newOnes, plan.new.size)
            Amount(s.changedOnes, plan.changed.size)
            Amount(s.sameOnes, plan.same)
            Quiet(s.listOnlyGrows)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = state::save, enabled = !plan.toWrite.isEmpty) { Text(s.addToList) }
            TextButton(onClick = { state.leaveEditor() }) { Text(s.cancel) }
        }
    }
}

/** The customer and the project of a journey, if there is something to choose from or the journey has them already. */
@Composable
fun ReferenceFields(
    state: AppState,
    form: JourneyForm,
    onChange: (JourneyForm) -> Unit,
) {
    val s = state.strings
    val list = state.references
    val customers =
        remember(list, s) {
            // The same name can come from two applications.
            val several = list.customers.distinctBy { it.source.app }.size > 1
            list.customers.map { Option(it.source, it.title, if (several) s.suiteApp(it.source.app) else "") }
        }
    val projects =
        remember(list) {
            val names = list.customers.associate { it.source to it.name }
            list.projects.map { Option(it.reference.source, it.reference.title, names[it.customer].orEmpty()) }
        }
    if (customers.isNotEmpty() || form.customer != null) {
        ReferenceChoice(s, s.customer, form.customer, customers) { chosen ->
            onChange(form.withCustomer(list.customers.find { it.source == chosen }, list))
        }
    }
    if (projects.isNotEmpty() || form.project != null) {
        ReferenceChoice(s, s.project, form.project, projects) { chosen ->
            onChange(form.withProject(list.projects.find { it.reference.source == chosen }, list))
        }
    }
}

private data class Option(
    val source: SourceId,
    val title: String,
    val detail: String,
)

/** A button that tells what is chosen, and opens the list with a search. */
@Composable
private fun ReferenceChoice(
    s: Strings,
    label: String,
    chosen: Reference?,
    options: List<Option>,
    onChoose: (SourceId?) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    OutlinedButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(label)
            Text(
                chosen?.title ?: s.notChosen,
                Modifier.weight(1f),
                color = if (chosen == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.End,
            )
        }
    }
    if (!open) return
    var search by remember { mutableStateOf("") }
    val found = remember(search, options) { options.filter { search.trim().lowercase() in "${it.title}\n${it.detail}".lowercase() } }

    fun choose(source: SourceId?) {
        open = false
        // What the journey has already stays with the name it was recorded with.
        if (source != chosen?.source) onChoose(source)
    }
    AlertDialog(
        onDismissRequest = { open = false },
        title = { Text(label) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(search, { search = it }, Modifier.fillMaxWidth(), label = { Text(s.search) }, singleLine = true)
                if (found.isEmpty()) Quiet(s.nothingFound)
                LazyColumn(Modifier.weight(1f, fill = false).selectableGroup()) {
                    item { OptionRow(s.notChosen, "", chosen == null) { choose(null) } }
                    items(found, key = { it.source.toString() }) { option ->
                        OptionRow(option.title, option.detail, option.source == chosen?.source) { choose(option.source) }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { open = false }) { Text(s.cancel) } },
    )
}

@Composable
private fun OptionRow(
    title: String,
    detail: String,
    selected: Boolean,
    onClick: () -> Unit,
) = Row(
    Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(selected, role = Role.RadioButton, onClick = onClick),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
) {
    RadioButton(selected, onClick = null)
    Column {
        Text(title)
        if (detail.isNotEmpty()) Quiet(detail)
    }
}
