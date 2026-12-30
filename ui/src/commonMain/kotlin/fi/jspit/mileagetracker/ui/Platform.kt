package fi.jspit.mileagetracker.ui

import fi.jspit.mileagetracker.domain.Language

/** What differs between the desktop and a phone. */
interface Platform {
    val version: String

    val systemLanguage: Language

    /** The licences of the libraries, from the file notices/licences.txt. */
    fun licences(): String

    /** Asks the person where to save. False when they cancel. The end of the name tells the type of the file. */
    suspend fun saveFile(
        name: String,
        content: ByteArray,
    ): Boolean

    /** Asks the person which file to open, and reads it. Null when they cancel. */
    suspend fun openFile(
        type: FileType,
        maxBytes: Int,
    ): ByteArray?
}

enum class FileType(
    val extension: String,
) {
    BACKUP("json"),
    CSV("csv"),
    REFERENCES("json"),
}

/** The chosen file is larger than what the application reads. */
class FileTooLargeException : Exception("The file is too large")
