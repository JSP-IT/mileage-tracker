package fi.jspit.mileagetracker.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import fi.jspit.mileagetracker.domain.Language

@Composable
fun SettingsScreen(state: AppState) {
    val s = state.strings
    val languages = listOf(null to s.systemDefault, Language.FI to "Suomi", Language.EN to "English")
    val themes = listOf(Theme.SYSTEM to s.systemDefault, Theme.LIGHT to s.light, Theme.DARK to s.dark)
    // A short page: everything is there at once, also for screen readers.
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(listPadding), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Heading(s.settings)
        Section(null) { Choice(s.language, languages, state.languageSetting) { state.choose(it) } }
        Section(null) { Choice(s.theme, themes, state.theme) { state.choose(it) } }
        Section(s.importCsv) {
            Text(s.importHint)
            OutlinedButton(onClick = state::openCsv) { Text(s.chooseFile) }
        }
        ReferencesSection(state)
        Section(s.data) {
            Text(s.dataHint)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = state::backUp) { Text(s.backUp) }
                OutlinedButton(onClick = state::openBackup) { Text(s.restoreBackup) }
            }
            Quiet(s.backupHint)
            OutlinedButton(
                onClick = state::askToDeleteAll,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
            ) { Text(s.deleteAll) }
        }
        Section(s.about) {
            Text("${s.appName} ${state.platform.version}")
            Text(s.aboutText)
            Quiet("© JSP-IT Solutions · MIT")
            TextButton(onClick = state::showLicences) { Text(s.licences) }
        }
    }
}
