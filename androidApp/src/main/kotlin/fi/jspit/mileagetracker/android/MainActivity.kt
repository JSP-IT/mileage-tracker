package fi.jspit.mileagetracker.android

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.compose.runtime.SideEffect
import fi.jspit.mileagetracker.ui.App
import fi.jspit.mileagetracker.ui.isDark

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as MileageTrackerApp
        val saveCsv = registerForActivityResult(CreateDocument(AndroidPlatform.CSV)) { app.platform.fileChosen(it) }
        val saveJson = registerForActivityResult(CreateDocument(AndroidPlatform.JSON)) { app.platform.fileChosen(it) }
        val open = registerForActivityResult(OpenDocument()) { app.platform.fileChosen(it) }
        app.platform.askWhereToSave = { name, type -> (if (type == AndroidPlatform.JSON) saveJson else saveCsv).launch(name) }
        // Applications name the types of the same files differently, so every file can be chosen. The content is checked.
        app.platform.askWhatToOpen = { open.launch(arrayOf("*/*")) }
        setContent {
            // The icons of the status bar follow the theme of the application, which can differ from the phone's.
            val dark = app.state.theme.isDark()
            SideEffect {
                val style = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark }
                enableEdgeToEdge(style, style)
            }
            BackHandler(app.state.canGoBack) { app.state.back() }
            App(app.state)
        }
    }
}
