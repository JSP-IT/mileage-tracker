package fi.jspit.mileagetracker.android

import android.app.Application
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import fi.jspit.mileagetracker.data.Store
import fi.jspit.mileagetracker.ui.AppState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** Keeps the state, so that an open form is still there when the phone is turned. */
class MileageTrackerApp : Application() {
    val platform by lazy { AndroidPlatform(this) }

    val state by lazy {
        val file = getDatabasePath("mileage.db")
        file.parentFile?.mkdirs()
        val store = Store.open(BundledSQLiteDriver(), file.path)
        AppState(store, platform, CoroutineScope(SupervisorJob() + Dispatchers.Main), Dispatchers.IO.limitedParallelism(1))
    }
}
