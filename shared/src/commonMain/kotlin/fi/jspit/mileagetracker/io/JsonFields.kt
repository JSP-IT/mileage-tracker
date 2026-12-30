package fi.jspit.mileagetracker.io

import fi.jspit.mileagetracker.domain.SourceId
import fi.jspit.mileagetracker.text.Numbers
import kotlinx.datetime.LocalDate

/** The beginning of a file of ours: the object with the right format, or why there is none. */
internal class JsonFile private constructor(
    val root: Map<*, *>?,
    /** It looks like the right format, but cannot be read. */
    val damaged: Boolean = false,
) {
    /** Null when it is missing or not a whole number. */
    val version: Long? = (root?.get("version") as? JsonNumber)?.text?.toLongOrNull()

    companion object {
        fun read(
            file: ByteArray,
            format: String,
        ): JsonFile {
            val text =
                try {
                    file.decodeToString(throwOnInvalidSequence = true).removePrefix("\uFEFF")
                } catch (_: CharacterCodingException) {
                    return JsonFile(null)
                }
            val root =
                try {
                    JsonReader.read(text)
                } catch (_: JsonException) {
                    return JsonFile(null, damaged = format in text)
                }
            return JsonFile((root as? Map<*, *>)?.takeIf { it["format"] == format })
        }
    }
}

/** Collects every mistake of a file and the fields that nobody asked for. */
internal class JsonRecords {
    val faults = mutableListOf<Backup.Fault>()
    val unknown = mutableSetOf<String>()

    fun fault(
        where: String,
        reason: Backup.Reason,
    ) {
        if (faults.size < Backup.MAX_FAULTS) faults += Backup.Fault(where, reason)
    }

    fun <T> unique(
        list: String,
        ids: List<T>,
    ) {
        val seen = HashSet<T>()
        ids.forEachIndexed { i, id -> if (!seen.add(id)) fault("$list ${i + 1}: id", Backup.Reason.DUPLICATE) }
    }

    /** The fields of one object. The ones that nobody asks for are unknown. */
    inner class Fields(
        private val where: String,
        private val kind: String,
        private val values: Map<*, *>,
    ) {
        constructor(root: Map<*, *>) : this("", "", root)

        private val asked = HashSet<String>()

        private fun get(name: String): Any? {
            asked += name
            return values[name]
        }

        fun fault(
            name: String,
            reason: Backup.Reason,
        ) = this@JsonRecords.fault(if (where.isEmpty()) name else "$where: $name", reason)

        fun text(
            name: String,
            max: Int,
            required: Boolean = true,
        ): String {
            val value = get(name)
            val reason =
                when {
                    value == null -> Backup.Reason.MISSING.takeIf { required }
                    value !is String || value.length > max || !storable(value) -> Backup.Reason.INVALID
                    required && value.isBlank() -> Backup.Reason.MISSING
                    else -> null
                }
            if (reason != null) fault(name, reason)
            return value as? String ?: ""
        }

        fun word(
            name: String,
            pattern: Regex,
        ): String {
            val value = get(name)
            if (value !is String || !pattern.matches(value)) fault(name, if (value == null) Backup.Reason.MISSING else Backup.Reason.INVALID)
            return value as? String ?: ""
        }

        fun source() = SourceId(word("app", SourceId.APP), word("id", SourceId.ID))

        fun numberOrNull(
            name: String,
            range: LongRange,
        ): Long? {
            val value = get(name) ?: return null
            val number = (value as? JsonNumber)?.text?.toLongOrNull()
            if (number == null || number !in range) fault(name, Backup.Reason.INVALID)
            return number
        }

        fun number(
            name: String,
            range: LongRange,
        ): Long {
            if (get(name) == null) fault(name, Backup.Reason.MISSING)
            return numberOrNull(name, range) ?: 0
        }

        fun date(
            name: String,
            required: Boolean = true,
        ): LocalDate? {
            val value = get(name)
            if (value == null) {
                if (required) fault(name, Backup.Reason.MISSING)
                return null
            }
            val date = (value as? String)?.let(Numbers::isoDate)
            if (date == null) fault(name, Backup.Reason.INVALID)
            return date
        }

        fun flag(name: String): Boolean {
            val value = get(name)
            if (value !is Boolean) fault(name, if (value == null) Backup.Reason.MISSING else Backup.Reason.INVALID)
            return value == true
        }

        fun obj(name: String): Fields? {
            val value = get(name) ?: return null
            if (value is Map<*, *>) return Fields(if (where.isEmpty()) name else "$where: $name", if (kind.isEmpty()) name else "$kind.$name", value)
            fault(name, Backup.Reason.INVALID)
            return null
        }

        fun <T> records(
            name: String,
            max: Int,
            read: (Fields) -> T,
        ): List<T> {
            val list = get(name)
            if (list !is List<*> || list.size > max) {
                fault(name, if (list == null) Backup.Reason.MISSING else Backup.Reason.INVALID)
                return emptyList()
            }
            return list.mapIndexedNotNull { i, value ->
                if (value is Map<*, *>) {
                    val fields = Fields("$name ${i + 1}", name, value)
                    read(fields).also { fields.end() }
                } else {
                    fault("$name ${i + 1}", Backup.Reason.INVALID)
                    null
                }
            }
        }

        /** After every field of the object has been read. */
        fun end() {
            for (name in values.keys) {
                if (name !in asked && unknown.size < Backup.MAX_FAULTS) unknown += (if (kind.isEmpty()) "$name" else "$kind.$name").take(MAX_WORD)
            }
        }
    }

    companion object {
        const val MAX_WORD = 60

        /** SQLite ends a text at the character zero, and half of a surrogate pair cannot be written as UTF-8. */
        private fun storable(text: String) = '\u0000' !in text && text.encodeToByteArray().decodeToString() == text
    }
}
