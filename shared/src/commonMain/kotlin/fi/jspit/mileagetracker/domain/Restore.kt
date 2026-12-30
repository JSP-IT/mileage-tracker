package fi.jspit.mileagetracker.domain

/** The whole log: what a backup has and what a restore changes. */
data class Log(
    val vehicles: List<Vehicle> = emptyList(),
    val journeys: List<Journey> = emptyList(),
    val rates: List<Rate> = emptyList(),
    val references: References = References(),
) {
    val isEmpty: Boolean get() = vehicles.isEmpty() && journeys.isEmpty() && rates.isEmpty() && references.isEmpty

    /** The compensation of every journey by its identifier, or null for one without. */
    fun compensations(): Map<String, Long?> = report(journeys, rates).rows.associate { it.journey.id to it.cents }

    /** The same records, in any order. */
    fun hasTheSameAs(other: Log): Boolean =
        vehicles.size == other.vehicles.size &&
            journeys.size == other.journeys.size &&
            rates.size == other.rates.size &&
            vehicles.toSet() == other.vehicles.toSet() &&
            journeys.toSet() == other.journeys.toSet() &&
            rates.toSet() == other.rates.toSet() &&
            references.hasTheSameAs(other.references)
}

/** What happens to the log that is on the device. The person always chooses, unless the log is empty. */
enum class RestoreMode {
    /** The log on the device is deleted, and the backup takes its place. */
    REPLACE,

    /** What is missing is added. Nothing on the device is changed or deleted. */
    MERGE,
}

/** What a restore would do, counted before anything is written. */
data class RestorePlan(
    val mode: RestoreMode,
    /** The log for which the plan was made. If it has changed since, the plan is not used. */
    val before: Log,
    val add: Log,
    /** Records that are on the device already, just as they are in the backup. */
    val same: Int = 0,
    /** Records with the same identifier but another content. The ones on the device are kept. */
    val keptOwn: Int = 0,
    /** Journeys that seem to be on the device already with another identifier. They are left out. */
    val duplicates: Int = 0,
    /** Rates that would be in force at the same time as one on the device. They are left out. */
    val ratesLeftOut: Int = 0,
    /** Vehicles of the backup whose journeys go to a vehicle on the device that has the same registration number. */
    val matchedVehicles: Int = 0,
    /** Journeys on the device whose compensation the added rates change. */
    val changedJourneys: Int = 0,
    /** Added journeys whose compensation is not what it was in the backup, because the rates on the device differ. */
    val differentCompensation: Int = 0,
) {
    val after: Log
        get() =
            if (mode == RestoreMode.REPLACE) {
                add
            } else {
                Log(
                    before.vehicles + add.vehicles,
                    before.journeys + add.journeys,
                    before.rates + add.rates,
                    before.references + add.references,
                )
            }
}

fun planRestore(
    before: Log,
    backup: Log,
    mode: RestoreMode,
): RestorePlan = if (mode == RestoreMode.REPLACE) RestorePlan(mode, before, backup) else planMerge(before, backup)

private fun planMerge(
    before: Log,
    backup: Log,
): RestorePlan {
    var same = 0
    var keptOwn = 0

    /** Counts a record whose identifier is on the device already. */
    fun <T> known(
        own: T?,
        other: T,
    ): Boolean {
        if (own == null) return false
        if (own == other) same++ else keptOwn++
        return true
    }

    val ownVehicles = before.vehicles.associateBy { it.id }
    val ownPlates = before.vehicles.filter { plainPlate(it.plate).isNotEmpty() }.groupBy { plainPlate(it.plate) }
    val matched =
        backup.vehicles
            .filter { it.id !in ownVehicles }
            .mapNotNull { vehicle -> ownPlates[plainPlate(vehicle.plate)]?.singleOrNull()?.let { vehicle.id to it.id } }
            .toMap()
    val vehicles = backup.vehicles.filter { it.id !in matched && !known(ownVehicles[it.id]?.copy(version = it.version), it) }

    val ownRates = before.rates.associateBy { it.id }
    val rates = mutableListOf<Rate>()
    var ratesLeftOut = 0
    for (rate in backup.rates.map { it.copy(vehicleId = matched[it.vehicleId] ?: it.vehicleId) }) {
        if (known(ownRates[rate.id]?.copy(version = rate.version), rate)) continue
        val overlapping = (before.rates + rates).filter { it.vehicleId == rate.vehicleId && it.overlaps(rate) }
        when {
            overlapping.isEmpty() -> rates += rate
            overlapping.any { it.copy(id = rate.id, version = rate.version) == rate } -> same++
            else -> ratesLeftOut++
        }
    }

    val ownJourneys = before.journeys.associateBy { it.id }
    val drives = Drives(before.journeys)
    var duplicates = 0
    val journeys =
        backup.journeys.map { it.copy(vehicleId = matched[it.vehicleId] ?: it.vehicleId) }.filter { journey ->
            when {
                known(ownJourneys[journey.id]?.copy(version = journey.version), journey) -> false
                drives.find(journey) != null -> {
                    duplicates++
                    false
                }
                else -> true
            }
        }

    val ownCustomers = before.references.customers.associateBy { it.source }
    val ownProjects = before.references.projects.associateBy { it.reference.source }
    val references =
        References(
            backup.references.customers.filter { !known(ownCustomers[it.source], it) },
            backup.references.projects.filter { !known(ownProjects[it.reference.source], it) },
        )

    val add = Log(vehicles, journeys, rates, references)
    val plan = RestorePlan(RestoreMode.MERGE, before, add, same, keptOwn, duplicates, ratesLeftOut, matched.size)
    val old = before.compensations()
    val wanted = backup.compensations()
    val new = plan.after.compensations()
    return plan.copy(
        changedJourneys = old.count { (id, cents) -> new[id] != cents },
        differentCompensation = journeys.count { new[it.id] != wanted[it.id] },
    )
}

/** ABC-123, abc 123 and ABC123 are the same registration number. */
internal fun plainPlate(plate: String): String = plate.filter { it.isLetterOrDigit() }.uppercase()
