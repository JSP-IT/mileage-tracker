package fi.jspit.mileagetracker.android

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.compose.runtime.SideEffect
import fi.jspit.mileagetracker.ui.App
import fi.jspit.mileagetracker.ui.isDark

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as MileageTrackerApp
        val dialog = registerForActivityResult(CreateDocument("text/csv")) { app.platform.fileChosen(it) }
        app.platform.askForFile = dialog::launch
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
