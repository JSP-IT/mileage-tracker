package fi.jspit.mileagetracker.desktop

import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import fi.jspit.mileagetracker.data.NewerDatabaseException
import fi.jspit.mileagetracker.data.Store
import fi.jspit.mileagetracker.domain.Language
import fi.jspit.mileagetracker.ui.App
import fi.jspit.mileagetracker.ui.AppIcon
import fi.jspit.mileagetracker.ui.AppState
import fi.jspit.mileagetracker.ui.FileTooLargeException
import fi.jspit.mileagetracker.ui.FileType
import fi.jspit.mileagetracker.ui.Platform
import fi.jspit.mileagetracker.ui.Strings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.withContext
import java.awt.Dimension
import java.awt.FileDialog
import java.awt.Frame
import java.nio.channels.FileChannel
import java.nio.channels.FileLock
import java.nio.file.Path
import java.nio.file.StandardOpenOption
import java.util.Locale
import java.util.Properties
import javax.swing.JOptionPane
import kotlin.io.path.inputStream
import kotlin.io.path.writeBytes
import kotlin.system.exitProcess

/** The operating system's own dialogs. */
class DesktopPlatform : Platform {
    var window: Frame? = null

    override val version: String =
        Properties().apply { DesktopPlatform::class.java.getResourceAsStream("/version.properties")?.use(::load) }.getProperty("version", "")

    override val systemLanguage: Language get() = if (Locale.getDefault().language == "fi") Language.FI else Language.EN

    override fun licences(): String = DesktopPlatform::class.java.getResource("/licences.txt")!!.readText()

    override suspend fun saveFile(
        name: String,
        content: ByteArray,
    ): Boolean {
        val dialog = FileDialog(window, name, FileDialog.SAVE).apply { file = name }
        dialog.isVisible = true
        val chosen = dialog.file ?: return false
        withContext(Dispatchers.IO) { Path.of(dialog.directory, chosen).writeBytes(content) }
        return true
    }

    override suspend fun openFile(
        type: FileType,
        maxBytes: Int,
    ): ByteArray? {
        val dialog = FileDialog(window, type.extension.uppercase(), FileDialog.LOAD)
        dialog.setFilenameFilter { _, name -> name.lowercase().endsWith(".${type.extension}") }
        dialog.isVisible = true
        val chosen = dialog.file ?: return null
        return withContext(Dispatchers.IO) {
            val content = Path.of(dialog.directory, chosen).inputStream().use { it.readNBytes(maxBytes + 1) }
            if (content.size > maxBytes) throw FileTooLargeException()
            content
        }
    }
}

/** Kept here, because the lock ends when nothing refers to it any more. */
private var lock: FileLock? = null

fun main() {
    val platform = DesktopPlatform()
    val finnish = platform.systemLanguage == Language.FI

    fun stop(text: String): Nothing {
        JOptionPane.showMessageDialog(null, text, Strings.of(platform.systemLanguage).appName, JOptionPane.ERROR_MESSAGE)
        exitProcess(1)
    }
    val store =
        try {
            val file = databaseFile()
            // Two windows at once would show each other's old data. The lock goes away with the process.
            lock = FileChannel.open(file.resolveSibling("lock"), StandardOpenOption.CREATE, StandardOpenOption.WRITE).tryLock()
            if (lock == null) stop(if (finnish) "Sovellus on jo auki." else "The application is already open.")
            Store.open(BundledSQLiteDriver(), file.toString())
        } catch (_: NewerDatabaseException) {
            val problem = if (finnish) "Tiedot on tallennettu uudemmalla versiolla." else "The data is from a later version."
            stop(problem + if (finnish) " Päivitä sovellus." else " Update the application.")
        } catch (e: Exception) {
            stop((if (finnish) "Tietoja ei voitu avata: " else "The data could not be opened: ") + e.message)
        }
    val state = AppState(store, platform, CoroutineScope(SupervisorJob() + Dispatchers.Main), Dispatchers.IO.limitedParallelism(1))

    application {
        Window(
            onCloseRequest = ::exitApplication,
            title = state.strings.appName,
            icon = rememberVectorPainter(AppIcon),
            state = rememberWindowState(size = DpSize(1100.dp, 800.dp)),
        ) {
            window.minimumSize = Dimension(400, 500)
            platform.window = window
            App(state)
        }
    }
}
