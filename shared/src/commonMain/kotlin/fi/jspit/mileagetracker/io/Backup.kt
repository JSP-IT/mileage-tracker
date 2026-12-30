package fi.jspit.mileagetracker.io

import fi.jspit.mileagetracker.domain.Journey
import fi.jspit.mileagetracker.domain.Kind
import fi.jspit.mileagetracker.domain.Limits
import fi.jspit.mileagetracker.domain.Log
import fi.jspit.mileagetracker.domain.Odometer
import fi.jspit.mileagetracker.domain.Rate
import fi.jspit.mileagetracker.domain.Recorded
import fi.jspit.mileagetracker.domain.Vehicle
import fi.jspit.mileagetracker.domain.overlaps
import fi.jspit.mileagetracker.text.Numbers
import kotlinx.datetime.LocalDate

/** The whole log and the settings of the interface, as one file. docs/data-formats.md describes the format. */
data class Backup(
    val created: LocalDate,
    /** The version of the application that made the file. */
    val app: String,
    val log: Log,
    val settings: Map<String, String> = emptyMap(),
    /** Fields that this version does not know, like "journeys.colour". They are not restored, and the person is told. */
    val unknown: Set<String> = emptySet(),
) {
    /** The file, or null if the log is too long for one that could be restored. */
    fun write(): ByteArray? {
        if (log.vehicles.size > MAX_VEHICLES || log.journeys.size > MAX_JOURNEYS || log.rates.size > MAX_RATES) return null
        val text =
            buildString {
                append("{\n")
                append("\"format\":").append(written(FORMAT)).append(",\n")
                append("\"version\":").append(VERSION).append(",\n")
                append("\"created\":").append(written(created.toString())).append(",\n")
                append("\"app\":").append(written(app)).append(",\n")
                append("\"settings\":").append(settingsJson().text).append(",\n")
                list("vehicles", log.vehicles.map(::vehicleJson)).append(",\n")
                list("rates", log.rates.map(::rateJson)).append(",\n")
                list("journeys", log.journeys.map(::journeyJson)).append("\n}\n")
            }
        return text.encodeToByteArray().takeIf { it.size <= MAX_BYTES }
    }

    private fun StringBuilder.list(
        name: String,
        records: List<JsonText>,
    ) = append(records.joinToString(",\n", "\"$name\":[\n", "\n]") { it.text })

    private fun settingsJson() = json(*KNOWN_SETTINGS.keys.map { it to settings[it].orEmpty().lowercase() }.toTypedArray())

    private fun vehicleJson(vehicle: Vehicle) =
        json(
            "id" to vehicle.id,
            "name" to vehicle.name,
            "plate" to vehicle.plate,
            "archived" to vehicle.archived,
            "version" to vehicle.version,
        )

    private fun rateJson(rate: Rate) =
        json(
            "id" to rate.id,
            "vehicleId" to rate.vehicleId,
            "from" to rate.from.toString(),
            "until" to rate.until?.toString(),
            "perKmTenThousandths" to rate.perKm,
            "version" to rate.version,
        )

    private fun journeyJson(journey: Journey) =
        json(
            "id" to journey.id,
            "vehicleId" to journey.vehicleId,
            "date" to journey.date.toString(),
            "origin" to journey.origin,
            "destination" to journey.destination,
            "purpose" to journey.purpose,
            "kind" to journey.kind.name.lowercase(),
            "meters" to journey.meters,
            "odometerStart" to journey.odometer?.start,
            "odometerEnd" to journey.odometer?.end,
            "notes" to journey.notes,
            "version" to journey.version,
            *recorded(journey.recorded),
        )

    /** Few journeys have these, so the others are written without them. */
    private fun recorded(recorded: Recorded?): Array<Pair<String, Any?>> =
        if (recorded == null) {
            emptyArray()
        } else {
            arrayOf("recordedCents" to recorded.cents, "recordedPerKmTenThousandths" to recorded.perKm)
        }

    /** Why a file is not restored. */
    enum class Problem { TOO_LARGE, NOT_A_BACKUP, NEWER, DAMAGED, INVALID }

    enum class Reason { MISSING, INVALID, DUPLICATE, UNKNOWN_VEHICLE, OVERLAP }

    /** One mistake in the file, and where: "journeys 12: date". */
    data class Fault(
        val where: String,
        val reason: Reason,
    )

    sealed interface Result {
        data class Good(
            val backup: Backup,
        ) : Result

        /** The [faults] are the first [MAX_FAULTS] at most. */
        data class Bad(
            val problem: Problem,
            val faults: List<Fault> = emptyList(),
        ) : Result
    }

    companion object {
        const val FORMAT = "jsp-it/mileage-tracker-backup"

        /**
         * Raise this when an earlier version of the application would lose something important by leaving out what it does
         * not know. The reader must go on reading every earlier version. Version 2 brought the compensation of imported
         * journeys, which the rates of the log could otherwise change.
         */
        const val VERSION = 2

        const val MAX_BYTES = 20_000_000
        const val MAX_JOURNEYS = 50_000
        const val MAX_VEHICLES = 1_000
        const val MAX_RATES = 1_000
        const val MAX_FAULTS = 50

        const val LANGUAGE = "language"
        const val THEME = "theme"

        /** The settings that go to a backup, and their values. An empty one follows the device. */
        val KNOWN_SETTINGS = mapOf(LANGUAGE to setOf("", "FI", "EN"), THEME to setOf("", "SYSTEM", "LIGHT", "DARK"))

        /** Reads and checks the whole file. Nothing is written anywhere. */
        fun read(file: ByteArray): Result {
            if (file.size > MAX_BYTES) return Result.Bad(Problem.TOO_LARGE)
            val text =
                try {
                    file.decodeToString(throwOnInvalidSequence = true).removePrefix("\uFEFF")
                } catch (_: CharacterCodingException) {
                    return Result.Bad(Problem.NOT_A_BACKUP)
                }
            val root =
                try {
                    JsonReader.read(text)
                } catch (_: JsonException) {
                    return Result.Bad(if (FORMAT in text) Problem.DAMAGED else Problem.NOT_A_BACKUP)
                }
            if (root !is Map<*, *> || root["format"] != FORMAT) return Result.Bad(Problem.NOT_A_BACKUP)
            val version = (root["version"] as? JsonNumber)?.text?.toLongOrNull()
            if (version != null && version > VERSION) return Result.Bad(Problem.NEWER)
            return BackupReader().read(root)
        }
    }
}

/** Collects every mistake, so that nothing is restored from a file that has one. */
private class BackupReader {
    private val faults = mutableListOf<Backup.Fault>()
    private val unknown = mutableSetOf<String>()

    private fun fault(
        where: String,
        reason: Backup.Reason,
    ) {
        if (faults.size < Backup.MAX_FAULTS) faults += Backup.Fault(where, reason)
    }

    fun read(root: Map<*, *>): Backup.Result {
        val file = Fields("", "", root)
        file.text("format", MAX_WORD)
        file.number("version", 1L..Backup.VERSION)
        val created = file.date("created")
        val app = file.text("app", MAX_WORD)
        val settings = file.obj("settings")?.let(::settings).orEmpty()
        val vehicles = file.records("vehicles", Backup.MAX_VEHICLES, ::vehicle)
        val rates = file.records("rates", Backup.MAX_RATES, ::rate)
        val journeys = file.records("journeys", Backup.MAX_JOURNEYS, ::journey)
        file.end()

        unique("vehicles", vehicles.map { it.id })
        unique("rates", rates.map { it.id })
        unique("journeys", journeys.map { it.id })
        val ids = vehicles.mapTo(HashSet()) { it.id }
        rates.forEachIndexed { i, rate ->
            if (rate.vehicleId != null && rate.vehicleId !in ids) fault("rates ${i + 1}: vehicleId", Backup.Reason.UNKNOWN_VEHICLE)
            if (rates.subList(0, i).any { it.vehicleId == rate.vehicleId && it.overlaps(rate) }) fault("rates ${i + 1}", Backup.Reason.OVERLAP)
        }
        journeys.forEachIndexed { i, journey ->
            if (journey.vehicleId !in ids) fault("journeys ${i + 1}: vehicleId", Backup.Reason.UNKNOWN_VEHICLE)
        }
        if (faults.isNotEmpty() || created == null) return Backup.Result.Bad(Backup.Problem.INVALID, faults)
        return Backup.Result.Good(Backup(created, app, Log(vehicles, journeys, rates), settings, unknown))
    }

    private fun unique(
        list: String,
        ids: List<String>,
    ) {
        val seen = HashSet<String>()
        ids.forEachIndexed { i, id -> if (!seen.add(id)) fault("$list ${i + 1}: id", Backup.Reason.DUPLICATE) }
    }

    private fun settings(fields: Fields): Map<String, String> =
        Backup.KNOWN_SETTINGS
            .mapValues { (name, values) ->
                val value = fields.text(name, MAX_WORD, required = false).uppercase()
                if (value !in values) fields.fault(name, Backup.Reason.INVALID)
                value
            }.also { fields.end() }

    private fun vehicle(fields: Fields) =
        Vehicle(
            id = fields.text("id", MAX_ID),
            name = fields.text("name", Limits.NAME),
            plate = fields.text("plate", Limits.PLATE, required = false),
            archived = fields.flag("archived"),
            version = fields.number("version", versions),
        )

    private fun rate(fields: Fields): Rate {
        val from = fields.date("from")
        val until = fields.date("until", required = false)
        if (from != null && until != null && until < from) fields.fault("until", Backup.Reason.INVALID)
        return Rate(
            id = fields.text("id", MAX_ID),
            vehicleId = fields.text("vehicleId", MAX_ID, required = false).ifEmpty { null },
            from = from ?: nowhen,
            until = until,
            perKm = fields.number("perKmTenThousandths", 1..Limits.PER_KM),
            version = fields.number("version", versions),
        )
    }

    private fun journey(fields: Fields): Journey {
        val kind = Kind.entries.find { it.name.lowercase() == fields.text("kind", MAX_WORD) }
        if (kind == null) fields.fault("kind", Backup.Reason.INVALID)
        val start = fields.numberOrNull("odometerStart", 0..Limits.ODOMETER)
        val end = fields.numberOrNull("odometerEnd", 0..Limits.ODOMETER)
        if ((start == null) != (end == null)) fields.fault(if (start == null) "odometerStart" else "odometerEnd", Backup.Reason.MISSING)
        if (start != null && end != null && end < start) fields.fault("odometerEnd", Backup.Reason.INVALID)
        val cents = fields.numberOrNull("recordedCents", 0..Limits.CENTS)
        val perKm = fields.numberOrNull("recordedPerKmTenThousandths", 1..Limits.PER_KM)
        if (cents != null && kind == Kind.PRIVATE) fields.fault("recordedCents", Backup.Reason.INVALID)
        if (cents == null && perKm != null) fields.fault("recordedCents", Backup.Reason.MISSING)
        return Journey(
            id = fields.text("id", MAX_ID),
            vehicleId = fields.text("vehicleId", MAX_ID),
            date = fields.date("date") ?: nowhen,
            origin = fields.text("origin", Limits.PLACE),
            destination = fields.text("destination", Limits.PLACE),
            purpose = fields.text("purpose", Limits.PURPOSE, required = kind == Kind.BUSINESS),
            kind = kind ?: Kind.PRIVATE,
            meters = fields.number("meters", 1..Limits.METERS),
            odometer = if (start == null || end == null) null else Odometer(start, end),
            notes = fields.text("notes", Limits.NOTES, required = false),
            version = fields.number("version", versions),
            recorded = cents?.let { Recorded(it, perKm) },
        )
    }

    /** The fields of one object. The ones that nobody asks for are unknown. */
    private inner class Fields(
        private val where: String,
        private val kind: String,
        private val values: Map<*, *>,
    ) {
        private val asked = HashSet<String>()

        private fun get(name: String): Any? {
            asked += name
            return values[name]
        }

        fun fault(
            name: String,
            reason: Backup.Reason,
        ) = this@BackupReader.fault(if (where.isEmpty()) name else "$where: $name", reason)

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
            if (value is Map<*, *>) return Fields(name, name, value)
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

    private companion object {
        const val MAX_ID = 100
        const val MAX_WORD = 60
        val versions = 1L..1_000_000_000L

        /** In the place of a date that is wrong. The file is refused then, so it is never saved. */
        val nowhen = LocalDate(1990, 1, 1)

        /** SQLite ends a text at the character zero, and half of a surrogate pair cannot be written as UTF-8. */
        fun storable(text: String) = '\u0000' !in text && text.encodeToByteArray().decodeToString() == text
    }
}
