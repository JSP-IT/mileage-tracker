package fi.jspit.mileagetracker.data

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteDriver
import androidx.sqlite.SQLiteStatement
import androidx.sqlite.execSQL
import fi.jspit.mileagetracker.domain.Journey
import fi.jspit.mileagetracker.domain.Kind
import fi.jspit.mileagetracker.domain.Log
import fi.jspit.mileagetracker.domain.Odometer
import fi.jspit.mileagetracker.domain.Rate
import fi.jspit.mileagetracker.domain.Recorded
import fi.jspit.mileagetracker.domain.RestoreMode
import fi.jspit.mileagetracker.domain.RestorePlan
import fi.jspit.mileagetracker.domain.UNSAVED
import fi.jspit.mileagetracker.domain.Vehicle
import fi.jspit.mileagetracker.domain.overlaps
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus

/** The record was changed or deleted after it was read. */
class ConflictException : Exception("The record has changed")

/** Two rates of the same vehicle would be in force on the same day. */
class RatesOverlapException : Exception("The rates overlap")

/** The database is from a later version of the application. It is left as it was. */
class NewerDatabaseException : Exception("The database is from a later version")

/** Everything the application keeps, in one SQLite file. Not for several threads at once: the caller takes turns. */
class Store private constructor(
    private val db: SQLiteConnection,
) : AutoCloseable {
    companion object {
        // The last two values of each are the version and the identifier.
        private const val INSERT_VEHICLE = "INSERT INTO vehicles (name, plate, archived, version, id) VALUES (?, ?, ?, ?, ?)"
        private const val INSERT_RATE = "INSERT INTO rates (vehicle_id, valid_from, valid_until, per_km, version, id) VALUES (?, ?, ?, ?, ?, ?)"
        private const val INSERT_JOURNEY =
            "INSERT INTO journeys (vehicle_id, date, origin, destination, purpose, kind, meters, odometer_start, " +
                "odometer_end, notes, recorded_cents, recorded_per_km, version, id) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)"

        fun open(
            driver: SQLiteDriver,
            file: String,
        ): Store {
            val db = driver.open(file)
            try {
                db.execSQL("PRAGMA foreign_keys = ON")
                val store = Store(db)
                store.migrate()
                return store
            } catch (e: Exception) {
                db.close()
                throw e
            }
        }
    }

    private fun migrate() {
        val from = query("PRAGMA user_version") { it.getLong(0) }.single().toInt()
        if (from > Schema.versions.size) throw NewerDatabaseException()
        Schema.versions.drop(from).forEachIndexed { i, statements ->
            transaction {
                statements.forEach(db::execSQL)
                db.execSQL("PRAGMA user_version = ${from + i + 1}")
            }
        }
    }

    // Vehicles

    fun vehicles(): List<Vehicle> =
        query("SELECT id, name, plate, archived, version FROM vehicles ORDER BY archived, name COLLATE NOCASE, id") {
            Vehicle(it.getText(0), it.getText(1), it.getText(2), it.getLong(3) == 1L, it.getLong(4))
        }

    fun save(vehicle: Vehicle): Vehicle =
        save(
            vehicle.id,
            vehicle.version,
            insert = INSERT_VEHICLE,
            update = "UPDATE vehicles SET name = ?, plate = ?, archived = ?, version = ? WHERE id = ? AND version = ?",
            values = values(vehicle),
            find = { vehicles().find { it.id == vehicle.id } },
            versioned = { vehicle.copy(version = it) },
        )

    /** False when the vehicle has journeys. It can be archived. */
    fun deleteVehicle(id: String): Boolean =
        transaction {
            val used = query("SELECT count(*) FROM journeys WHERE vehicle_id = ?", id) { it.getLong(0) }.single() > 0
            if (!used) run("DELETE FROM vehicles WHERE id = ?", id)
            !used
        }

    // Journeys

    private val journeyColumns =
        "SELECT id, vehicle_id, date, origin, destination, purpose, kind, meters, odometer_start, odometer_end, notes, version, " +
            "recorded_cents, recorded_per_km FROM journeys"
    private val oldestFirst = "ORDER BY date, odometer_start, rowid"

    /** The journeys of a period, both days included, the oldest first. */
    fun journeys(
        from: LocalDate,
        until: LocalDate,
    ): List<Journey> = query("$journeyColumns WHERE date BETWEEN ? AND ? $oldestFirst", from.toString(), until.toString(), read = ::journey)

    fun journeys(): List<Journey> = query("$journeyColumns $oldestFirst", read = ::journey)

    fun journeysOf(vehicleId: String): List<Journey> = query("$journeyColumns WHERE vehicle_id = ? $oldestFirst", vehicleId, read = ::journey)

    fun save(journey: Journey): Journey =
        save(
            journey.id,
            journey.version,
            insert = INSERT_JOURNEY,
            update =
                "UPDATE journeys SET vehicle_id = ?, date = ?, origin = ?, destination = ?, purpose = ?, kind = ?, meters = ?, odometer_start = ?, " +
                    "odometer_end = ?, notes = ?, recorded_cents = ?, recorded_per_km = ?, version = ? WHERE id = ? AND version = ?",
            values = values(journey),
            find = { query("$journeyColumns WHERE id = ?", journey.id, read = ::journey).firstOrNull() },
            versioned = { journey.copy(version = it) },
        )

    fun deleteJourney(id: String) = run("DELETE FROM journeys WHERE id = ?", id)

    private fun journey(row: SQLiteStatement) =
        Journey(
            id = row.getText(0),
            vehicleId = row.getText(1),
            date = LocalDate.parse(row.getText(2)),
            origin = row.getText(3),
            destination = row.getText(4),
            purpose = row.getText(5),
            kind = Kind.valueOf(row.getText(6)),
            meters = row.getLong(7),
            odometer = if (row.isNull(8)) null else Odometer(row.getLong(8), row.getLong(9)),
            notes = row.getText(10),
            version = row.getLong(11),
            recorded = if (row.isNull(12)) null else Recorded(row.getLong(12), if (row.isNull(13)) null else row.getLong(13)),
        )

    // Rates

    fun rates(): List<Rate> =
        query("SELECT id, vehicle_id, valid_from, valid_until, per_km, version FROM rates ORDER BY valid_from DESC, vehicle_id") {
            Rate(
                id = it.getText(0),
                vehicleId = if (it.isNull(1)) null else it.getText(1),
                from = LocalDate.parse(it.getText(2)),
                until = if (it.isNull(3)) null else LocalDate.parse(it.getText(3)),
                perKm = it.getLong(4),
                version = it.getLong(5),
            )
        }

    /** A new rate ends the one that is in force without an end, on the day before. */
    fun save(rate: Rate): Rate =
        transaction {
            val same = rates().filter { it.vehicleId == rate.vehicleId && it.id != rate.id }
            val open = same.find { it.until == null }
            if (rate.version == UNSAVED && open != null && open.from < rate.from) {
                put(open.copy(until = rate.from.minus(1, DateTimeUnit.DAY)))
            }
            val rest = rates().filter { it.vehicleId == rate.vehicleId && it.id != rate.id }
            if (rest.any { it.overlaps(rate) }) throw RatesOverlapException()
            put(rate)
        }

    private fun put(rate: Rate): Rate =
        save(
            rate.id,
            rate.version,
            insert = INSERT_RATE,
            update = "UPDATE rates SET vehicle_id = ?, valid_from = ?, valid_until = ?, per_km = ?, version = ? WHERE id = ? AND version = ?",
            values = values(rate),
            find = { rates().find { it.id == rate.id } },
            versioned = { rate.copy(version = it) },
        )

    fun deleteRate(id: String) = run("DELETE FROM rates WHERE id = ?", id)

    // Settings

    fun setting(key: String): String? = query("SELECT value FROM settings WHERE key = ?", key) { it.getText(0) }.firstOrNull()

    fun setSetting(
        key: String,
        value: String,
    ) = run("INSERT INTO settings (key, value) VALUES (?, ?) ON CONFLICT (key) DO UPDATE SET value = excluded.value", key, value)

    // The whole log

    fun log(): Log = Log(vehicles(), journeys(), rates())

    /**
     * Writes a plan and the settings of a backup, or an import, all or nothing. The records keep their identifiers and versions. If
     * anything goes wrong, or if the log is not what the plan was made for, everything stays as it was.
     */
    fun restore(
        plan: RestorePlan,
        settings: Map<String, String> = emptyMap(),
    ) = transaction {
        if (!log().hasTheSameAs(plan.before)) throw ConflictException()
        if (plan.mode == RestoreMode.REPLACE) deleteLog()
        for (vehicle in plan.add.vehicles) run(INSERT_VEHICLE, *values(vehicle).toTypedArray(), vehicle.version, vehicle.id)
        for (rate in plan.add.rates) run(INSERT_RATE, *values(rate).toTypedArray(), rate.version, rate.id)
        for (journey in plan.add.journeys) run(INSERT_JOURNEY, *values(journey).toTypedArray(), journey.version, journey.id)
        settings.forEach(::setSetting)
        check(log().hasTheSameAs(plan.after)) { "The log is not what was restored" }
    }

    private fun deleteLog() = listOf("journeys", "rates", "vehicles").forEach { run("DELETE FROM $it") }

    /** Deletes the whole log, also from the free space of the file. The settings of the interface stay. */
    fun deleteAll() {
        transaction { deleteLog() }
        db.execSQL("VACUUM")
    }

    override fun close() = db.close()

    // Below: SQL

    private fun values(vehicle: Vehicle) = listOf(vehicle.name, vehicle.plate, if (vehicle.archived) 1L else 0L)

    private fun values(rate: Rate) = listOf(rate.vehicleId, rate.from.toString(), rate.until?.toString(), rate.perKm)

    private fun values(journey: Journey) =
        listOf(
            journey.vehicleId,
            journey.date.toString(),
            journey.origin,
            journey.destination,
            journey.purpose,
            journey.kind.name,
            journey.meters,
            journey.odometer?.start,
            journey.odometer?.end,
            journey.notes,
            journey.recorded?.cents,
            journey.recorded?.perKm,
        )

    /**
     * Saves a new record or the next version of an old one. Saving the same new record twice changes nothing, and an edit
     * of an old version is refused.
     */
    private fun <T : Any> save(
        id: String,
        version: Long,
        insert: String,
        update: String,
        values: List<Any?>,
        find: () -> T?,
        versioned: (Long) -> T,
    ): T {
        if (version != UNSAVED) {
            run(update, *values.toTypedArray(), version + 1, id, version)
            if (query("SELECT changes()") { it.getLong(0) }.single() != 1L) throw ConflictException()
            return versioned(version + 1)
        }
        val first = versioned(1)
        val existing = find()
        if (existing != null) return if (existing == first) existing else throw ConflictException()
        run(insert, *values.toTypedArray(), 1L, id)
        return first
    }

    private fun <T> transaction(block: () -> T): T {
        db.execSQL("BEGIN IMMEDIATE")
        try {
            val result = block()
            db.execSQL("COMMIT")
            return result
        } catch (e: Throwable) {
            db.execSQL("ROLLBACK")
            throw e
        }
    }

    private fun <T> query(
        sql: String,
        vararg values: Any?,
        read: (SQLiteStatement) -> T,
    ): List<T> =
        db.prepare(sql).use { statement ->
            statement.bind(values)
            buildList { while (statement.step()) add(read(statement)) }
        }

    private fun run(
        sql: String,
        vararg values: Any?,
    ) {
        db.prepare(sql).use { statement ->
            statement.bind(values)
            statement.step()
        }
    }

    private fun SQLiteStatement.bind(values: Array<out Any?>) =
        values.forEachIndexed { i, value ->
            when (value) {
                null -> bindNull(i + 1)
                is Long -> bindLong(i + 1, value)
                is String -> bindText(i + 1, value)
                else -> error("Cannot bind ${value::class}")
            }
        }
}
