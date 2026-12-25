package fi.jspit.mileagetracker.ui

import fi.jspit.mileagetracker.domain.Language

/** What differs between the desktop and a phone. */
interface Platform {
    val version: String

    val systemLanguage: Language

    /** The licences of the libraries, from the file notices/licences.txt. */
    fun licences(): String

    /** Asks the person where to save. False when they cancel. */
    suspend fun saveFile(
        name: String,
        content: ByteArray,
    ): Boolean
}
