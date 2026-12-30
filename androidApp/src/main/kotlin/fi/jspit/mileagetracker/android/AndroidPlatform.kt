package fi.jspit.mileagetracker.android

import android.content.Context
import android.net.Uri
import fi.jspit.mileagetracker.domain.Language
import fi.jspit.mileagetracker.ui.FileTooLargeException
import fi.jspit.mileagetracker.ui.FileType
import fi.jspit.mileagetracker.ui.Platform
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream

/** The phone's own file dialog. It needs no permission to the files. */
class AndroidPlatform(
    private val context: Context,
) : Platform {
    /** Opens the dialog with a file name and a type. The activity that is on the screen sets these. */
    var askWhereToSave: ((String, String) -> Unit)? = null
    var askWhatToOpen: (() -> Unit)? = null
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
        val ask = askWhereToSave ?: return false
        val file = answerTo { ask(name, if (name.endsWith(".json")) JSON else CSV) } ?: return false
        withContext(Dispatchers.IO) {
            val stream = context.contentResolver.openOutputStream(file, "wt") ?: throw IOException("The file could not be opened")
            stream.use { it.write(content) }
        }
        return true
    }

    override suspend fun openFile(
        type: FileType,
        maxBytes: Int,
    ): ByteArray? {
        val ask = askWhatToOpen ?: return null
        val file = answerTo(ask) ?: return null
        return withContext(Dispatchers.IO) {
            val stream = context.contentResolver.openInputStream(file) ?: throw IOException("The file could not be opened")
            stream.use { it.readAtMost(maxBytes) }
        }
    }

    private suspend fun answerTo(ask: () -> Unit): Uri? {
        val waiting = CompletableDeferred<Uri?>()
        answer?.complete(null)
        answer = waiting
        ask()
        return waiting.await()
    }

    /** The size that another application tells can be wrong, so the bytes are counted. */
    private fun InputStream.readAtMost(maxBytes: Int): ByteArray {
        val content = ByteArrayOutputStream()
        val part = ByteArray(DEFAULT_BUFFER_SIZE)
        while (true) {
            val count = read(part)
            if (count < 0) return content.toByteArray()
            if (content.size() + count > maxBytes) throw FileTooLargeException()
            content.write(part, 0, count)
        }
    }

    fun fileChosen(file: Uri?) {
        answer?.complete(file)
        answer = null
    }

    companion object {
        const val CSV = "text/csv"
        const val JSON = "application/json"
    }
}
