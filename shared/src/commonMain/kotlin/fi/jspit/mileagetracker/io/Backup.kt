package fi.jspit.mileagetracker.io

import fi.jspit.mileagetracker.domain.Journey
import fi.jspit.mileagetracker.domain.Kind
import fi.jspit.mileagetracker.domain.Limits
import fi.jspit.mileagetracker.domain.Log
import fi.jspit.mileagetracker.domain.Odometer
import fi.jspit.mileagetracker.domain.Project
import fi.jspit.mileagetracker.domain.Rate
import fi.jspit.mileagetracker.domain.Recorded
import fi.jspit.mileagetracker.domain.Reference
import fi.jspit.mileagetracker.domain.References
import fi.jspit.mileagetracker.domain.Vehicle
import fi.jspit.mileagetracker.domain.overlaps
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
        if (log.references.customers.size > Limits.REFERENCES || log.references.projects.size > Limits.REFERENCES) return null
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
                list("journeys", log.journeys.map(::journeyJson)).append(",\n")
                list("customers", log.references.customers.map { json(*named(it)) }).append(",\n")
                list("projects", log.references.projects.map(::projectJson)).append("\n}\n")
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
            *reference("customer", journey.customer?.let { json(*named(it)) }),
            *reference("project", journey.project?.let { json(*named(it), "code" to it.code) }),
        )

    private fun projectJson(project: Project) =
        json(
            *named(project.reference),
            "code" to project.reference.code,
            "customer" to project.customer?.let { json("app" to it.app, "id" to it.id) },
        )

    private fun named(reference: Reference): Array<Pair<String, Any?>> =
        arrayOf("app" to reference.source.app, "id" to reference.source.id, "name" to reference.name)

    private fun reference(
        name: String,
        written: JsonText?,
    ): Array<Pair<String, Any?>> = if (written == null) emptyArray() else arrayOf(name to written)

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
         * journeys, which the rates of the log could otherwise change, and version 3 the customers and projects.
         */
        const val VERSION = 3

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
            val json = JsonFile.read(file, FORMAT)
            val root = json.root ?: return Result.Bad(if (json.damaged) Problem.DAMAGED else Problem.NOT_A_BACKUP)
            if (json.version != null && json.version > VERSION) return Result.Bad(Problem.NEWER)
            return BackupReader().read(root)
        }
    }
}

/** Collects every mistake, so that nothing is restored from a file that has one. */
private class BackupReader {
    private val records = JsonRecords()

    fun read(root: Map<*, *>): Backup.Result {
        val file = records.Fields(root)
        file.text("format", MAX_WORD)
        val version = file.number("version", 1L..Backup.VERSION)
        val created = file.date("created")
        val app = file.text("app", MAX_WORD)
        val settings = file.obj("settings")?.let(::settings).orEmpty()
        val vehicles = file.records("vehicles", Backup.MAX_VEHICLES, ::vehicle)
        val rates = file.records("rates", Backup.MAX_RATES, ::rate)
        val journeys = file.records("journeys", Backup.MAX_JOURNEYS, ::journey)
        // Before version 3 there were none.
        val references = if (version < WITH_REFERENCES) References() else references(file)
        file.end()

        records.unique("vehicles", vehicles.map { it.id })
        records.unique("rates", rates.map { it.id })
        records.unique("journeys", journeys.map { it.id })
        val ids = vehicles.mapTo(HashSet()) { it.id }
        rates.forEachIndexed { i, rate ->
            if (rate.vehicleId != null && rate.vehicleId !in ids) records.fault("rates ${i + 1}: vehicleId", Backup.Reason.UNKNOWN_VEHICLE)
            if (rates
                    .subList(
                        0,
                        i,
                    ).any { it.vehicleId == rate.vehicleId && it.overlaps(rate) }
            ) {
                records.fault("rates ${i + 1}", Backup.Reason.OVERLAP)
            }
        }
        journeys.forEachIndexed { i, journey ->
            if (journey.vehicleId !in ids) records.fault("journeys ${i + 1}: vehicleId", Backup.Reason.UNKNOWN_VEHICLE)
        }
        if (records.faults.isNotEmpty() || created == null) return Backup.Result.Bad(Backup.Problem.INVALID, records.faults)
        return Backup.Result.Good(Backup(created, app, Log(vehicles, journeys, rates, references), settings, records.unknown))
    }

    private fun references(file: JsonRecords.Fields): References {
        val customers = file.records("customers", Limits.REFERENCES) { Reference(it.source(), it.text("name", Limits.REFERENCE)) }
        val projects = file.records("projects", Limits.REFERENCES, ReferenceFile::project)
        records.unique("customers", customers.map { it.source })
        records.unique("projects", projects.map { it.reference.source })
        return References(customers, projects)
    }

    private fun settings(fields: JsonRecords.Fields): Map<String, String> =
        Backup.KNOWN_SETTINGS
            .mapValues { (name, values) ->
                val value = fields.text(name, MAX_WORD, required = false).uppercase()
                if (value !in values) fields.fault(name, Backup.Reason.INVALID)
                value
            }.also { fields.end() }

    private fun vehicle(fields: JsonRecords.Fields) =
        Vehicle(
            id = fields.text("id", MAX_ID),
            name = fields.text("name", Limits.NAME),
            plate = fields.text("plate", Limits.PLATE, required = false),
            archived = fields.flag("archived"),
            version = fields.number("version", versions),
        )

    private fun rate(fields: JsonRecords.Fields): Rate {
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

    private fun journey(fields: JsonRecords.Fields): Journey {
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
        val customer = reference(fields, "customer", kind)
        val project = reference(fields, "project", kind)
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
            customer = customer,
            project = project,
        )
    }

    /** The customer or the project of a business journey. Only a project can have a code. */
    private fun reference(
        fields: JsonRecords.Fields,
        name: String,
        kind: Kind?,
    ): Reference? {
        val reference = fields.obj(name) ?: return null
        if (kind == Kind.PRIVATE) fields.fault(name, Backup.Reason.INVALID)
        val code = if (name == "project") reference.text("code", Limits.CODE, required = false) else ""
        return Reference(reference.source(), reference.text("name", Limits.REFERENCE), code).also { reference.end() }
    }

    private companion object {
        const val WITH_REFERENCES = 3
        const val MAX_ID = 100
        const val MAX_WORD = JsonRecords.MAX_WORD
        val versions = 1L..1_000_000_000L

        /** In the place of a date that is wrong. The file is refused then, so it is never saved. */
        val nowhen = LocalDate(1990, 1, 1)
    }
}
