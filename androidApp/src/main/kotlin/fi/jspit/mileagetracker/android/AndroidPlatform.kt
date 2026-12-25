package fi.jspit.mileagetracker.android

import android.content.Context
import android.net.Uri
import fi.jspit.mileagetracker.domain.Language
import fi.jspit.mileagetracker.ui.Platform
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

/** The phone's own file dialog. It needs no permission to the files. */
class AndroidPlatform(
    private val context: Context,
) : Platform {
    /** Opens the dialog with a file name. The activity that is on the screen sets it. */
    var askForFile: ((String) -> Unit)? = null
    private var answer: CompletableDeferred<Uri?>? = null

    override val version: String
        get() {
            val app = context.packageManager.getPackageInfo(context.packageName, 0)
            return app.versionName.orEmpty()
        }

    override val systemLanguage: Language
        get() {
            val locales = context.resources.configuration.locales
            return if (locales[0].language == "fi") Language.FI else Language.EN
        }

    override fun licences(): String =
        context.assets
            .open("licences.txt")
            .bufferedReader()
            .use { it.readText() }

    override suspend fun saveFile(
        name: String,
        content: ByteArray,
    ): Boolean {
        val ask = askForFile ?: return false
        val waiting = CompletableDeferred<Uri?>()
        answer?.complete(null)
        answer = waiting
        ask(name)
        val file = waiting.await() ?: return false
        withContext(Dispatchers.IO) {
            val stream = context.contentResolver.openOutputStream(file, "wt") ?: throw IOException("The file could not be opened")
            stream.use { it.write(content) }
        }
        return true
    }

    fun fileChosen(file: Uri?) {
        answer?.complete(file)
        answer = null
    }
}
