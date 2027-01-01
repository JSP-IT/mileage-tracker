package fi.jspit.mileagetracker.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import fi.jspit.mileagetracker.domain.RateForm
import fi.jspit.mileagetracker.domain.VehicleForm
import fi.jspit.mileagetracker.domain.Warning

private val Screen.icon: ImageVector
    get() =
        when (this) {
            Screen.JOURNEYS -> Icons.AutoMirrored.Filled.List
            Screen.VEHICLES -> CarIcon
            Screen.RATES -> EuroIcon
            Screen.SETTINGS -> Icons.Filled.Settings
        }

private fun Screen.title(s: Strings) =
    when (this) {
        Screen.JOURNEYS -> s.journeys
        Screen.VEHICLES -> s.vehicles
        Screen.RATES -> s.rates
        Screen.SETTINGS -> s.settings
    }

@Composable
fun App(state: AppState) {
    AppTheme(state.theme) {
        val snackbar = remember { SnackbarHostState() }
        val message = state.message
        LaunchedEffect(message) {
            if (message != null) {
                snackbar.showSnackbar(message(state.strings))
                state.message = null
            }
        }
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val wide = maxWidth >= 640.dp
            val navigation = state.editor == null
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbar) },
                bottomBar = { if (!wide && navigation) BottomNavigation(state) },
                floatingActionButton = { if (state.ready && navigation) AddButton(state) },
            ) { padding ->
                Row(Modifier.fillMaxSize().padding(padding)) {
                    if (wide) SideNavigation(state)
                    Box(Modifier.weight(1f), contentAlignment = Alignment.TopCenter) {
                        if (state.ready) Box(Modifier.widthIn(max = 960.dp)) { Content(state) }
                    }
                }
            }
        }
        when (val question = state.question) {
            null -> Unit
            is Question.Notice -> NoticeDialog(state, question)
            else -> QuestionDialog(state, question)
        }
    }
}

@Composable
private fun Content(state: AppState) {
    when (val editor = state.editor) {
        is Editor.OfJourney -> JourneyEditor(state, editor.form)
        is Editor.OfVehicle -> VehicleEditor(state, editor.form)
        is Editor.OfRate -> RateEditor(state, editor.form)
        is Editor.OfRestore -> RestoreScreen(state, editor)
        is Editor.OfImport -> ImportScreen(state, editor)
        is Editor.OfReferences -> ReferencesScreen(state, editor)
        null ->
            when (state.screen) {
                Screen.JOURNEYS -> JourneysScreen(state)
                Screen.VEHICLES -> VehiclesScreen(state)
                Screen.RATES -> RatesScreen(state)
                Screen.SETTINGS -> SettingsScreen(state)
            }
    }
}

@Composable
private fun BottomNavigation(state: AppState) =
    NavigationBar {
        for (screen in Screen.entries) {
            NavigationBarItem(
                selected = state.screen == screen,
                onClick = { state.open(screen) },
                icon = { Icon(screen.icon, contentDescription = null) },
                label = { Text(screen.title(state.strings), maxLines = 1) },
            )
        }
    }

@Composable
private fun SideNavigation(state: AppState) =
    NavigationRail(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
        for (screen in Screen.entries) {
            NavigationRailItem(
                selected = state.screen == screen,
                onClick = { state.open(screen) },
                icon = { Icon(screen.icon, contentDescription = null) },
                label = { Text(screen.title(state.strings)) },
            )
        }
    }

@Composable
private fun AddButton(state: AppState) {
    val s = state.strings
    val text: String
    val action: () -> Unit
    when (state.screen) {
        Screen.JOURNEYS -> {
            text = s.addJourney
            action = state::newJourney
        }
        Screen.VEHICLES -> {
            text = s.addVehicle
            action = { state.edit(Editor.OfVehicle(VehicleForm())) }
        }
        Screen.RATES -> {
            text = s.addRate
            action = { state.edit(Editor.OfRate(RateForm(from = state.numbers.date(state.today())))) }
        }
        Screen.SETTINGS -> return
    }
    // The version with separate text and icon hides the text from screen readers.
    ExtendedFloatingActionButton(
        onClick = action,
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
    ) {
        Icon(Icons.Filled.Add, contentDescription = null)
        Spacer(Modifier.width(12.dp))
        Text(text)
    }
}

@Composable
private fun QuestionDialog(
    state: AppState,
    question: Question,
) {
    val s = state.strings
    val title: String
    val text: String?
    val confirm: String
    val action: () -> Unit
    when (question) {
        is Question.SaveJourney -> {
            title = s.checkFirst
            text = question.warnings.joinToString("\n\n") { warningText(state, it) }
            confirm = s.saveAnyway
            action = { state.saveAnyway(question.journey) }
        }
        is Question.ChangeReports -> {
            title = s.changesReports
            text = s.changesReportsText(question.journeys)
            confirm = s.save
            action = { state.answer(question.then) }
        }
        is Question.Delete -> {
            title = question.title(s)
            text = question.text?.invoke(s)
            confirm = s.delete
            action = { state.answer(question.then) }
        }
        is Question.Discard -> {
            title = s.discardText
            text = null
            confirm = s.discard
            action = { state.answer(question.then) }
        }
        is Question.Replace -> {
            title = s.replaceQuestion
            text = s.replaceText
            confirm = s.replace
            action = { state.answer(question.then) }
        }
        is Question.ExportJourneys -> {
            title = s.exportForInvoices
            text = with(question.file) { s.customerJourneys(journeys.size, customers, state.numbers.km(journeys.sumOf { it.meters }), leftOut) }
            confirm = s.saveFile
            action = { state.answer(question.then) }
        }
        is Question.Notice -> return
    }
    AlertDialog(
        onDismissRequest = state::dismiss,
        title = { Text(title) },
        text = text?.let { { Text(it) } },
        confirmButton = { TextButton(onClick = action) { Text(confirm) } },
        dismissButton = { TextButton(onClick = state::dismiss) { Text(s.cancel) } },
    )
}

@Composable
private fun NoticeDialog(
    state: AppState,
    notice: Question.Notice,
) {
    val s = state.strings
    val paragraphs = remember(notice, s) { notice.paragraphs(s) }
    AlertDialog(
        onDismissRequest = state::dismiss,
        title = { Text(notice.title(s)) },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(paragraphs) { Text(it, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = { TextButton(onClick = state::dismiss) { Text(s.close) } },
    )
}

private fun warningText(
    state: AppState,
    warning: Warning,
): String {
    val s = state.strings
    val n = state.numbers
    return when (warning) {
        is Warning.Duplicate -> s.duplicate(n.date(warning.other.date))
        is Warning.DistanceDiffers -> s.distanceDiffers(n.km(warning.meters), n.km(warning.odometerMeters))
        is Warning.RecordedDiffers -> s.recordedDiffers(n.euros(warning.cents), n.euros(warning.counted))
        is Warning.Gap -> s.gap(n.wholeKm(warning.km), n.date(warning.other.date))
        is Warning.Overlap -> s.overlap(n.wholeKm(warning.km), n.date(warning.other.date))
    }
}
