package fi.jspit.mileagetracker

import androidx.sqlite.SQLiteException
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import fi.jspit.mileagetracker.data.ConflictException
import fi.jspit.mileagetracker.data.Store
import fi.jspit.mileagetracker.domain.Kind
import fi.jspit.mileagetracker.domain.Limits
import fi.jspit.mileagetracker.domain.Log
import fi.jspit.mileagetracker.domain.Recorded
import fi.jspit.mileagetracker.domain.RestoreMode
import fi.jspit.mileagetracker.domain.Vehicle
import fi.jspit.mileagetracker.domain.planRestore
import fi.jspit.mileagetracker.domain.report
import fi.jspit.mileagetracker.io.Backup
import fi.jspit.mileagetracker.io.Csv
import java.nio.file.Path
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BackupTest {
    private val folder = createTempDirectory("backup")
    private val stores = mutableListOf<Store>()

    /** An installation of its own: another file. */
    private fun installation(name: String): Store = Store.open(BundledSQLiteDriver(), file(name).toString()).also(stores::add)

    private fun file(name: String): Path = folder.resolve("$name.db")

    @AfterTest
    fun end() {
        stores.forEach(Store::close)
        folder.toFile().deleteRecursively()
    }

    private val car = Vehicle("car", "Auto \"Ä\" \\ €", "XYZ-789", archived = true)

    /** Two vehicles, rates that have changed, and journeys with and without readings, notes and a rate. */
    private fun Store.fill(): Log {
        save(van)
        save(car)
        save(rate("old", "2026-01-01", perKm = 5300))
        save(rate("common", "2027-01-01", perKm = 5500))
        save(rate("own", "2027-02-01", "2027-02-10", perKm = 6123, vehicleId = van.id))
        save(journey("a", odometer = 1_000L to 1_012L).copy(notes = "Rain; \"heavy\"\nand wind, =1+1"))
        save(journey("b", "2026-12-31", meters = 33_333))
        val edited = save(journey("c", "2027-02-11", meters = 1))
        save(edited.copy(meters = 45_678))
        save(journey("d", "2025-06-01", meters = 9_000, vehicleId = car.id))
        save(journey("e", "2027-02-12", kind = Kind.PRIVATE, vehicleId = car.id).copy(purpose = ""))
        // Two alike on the same day, without readings: their order is only in the database.
        save(journey("z", "2027-02-13"))
        save(journey("y", "2027-02-13"))
        return log()
    }

    private val settings = mapOf(Backup.LANGUAGE to "FI", Backup.THEME to "DARK")

    private fun backup(log: Log) = Backup(day("2027-02-19"), "0.1.1", log, settings)

    private fun written(log: Log): ByteArray = assertNotNull(backup(log).write())

    private fun read(file: ByteArray): Backup = assertIs<Backup.Result.Good>(Backup.read(file)).backup

    private fun bad(text: String): Backup.Result.Bad = assertIs<Backup.Result.Bad>(Backup.read(text.encodeToByteArray()), text)

    @Test
    fun aBackupOfOneInstallationIsRestoredIntoACleanOne() {
        val original = installation("first").fill()
        val before = report(original.journeys, original.rates)
        val file = written(original)

        val backup = read(file)
        val clean = installation("second")
        clean.restore(planRestore(clean.log(), backup.log, RestoreMode.REPLACE), backup.settings)
        clean.close()
        val restored = installation("second")

        assertEquals(original, restored.log(), "every record with its identifier and version, in the same order")
        assertEquals("FI" to "DARK", restored.setting("language") to restored.setting("theme"))
        val after = report(restored.journeys(), restored.rates())
        assertEquals(before.rows.map { it.journey.id to it.cents }, after.rows.map { it.journey.id to it.cents })
        // d without a rate; b 33.333 km × 0.53; a 12 km × 0.6123; c 45.678 km × 0.55; e private; z and y 12.5 km × 0.55
        assertEquals(listOf(null, 1767L, 735L, 2512L, null, 688L, 688L), after.rows.map { it.cents })
        assertEquals(6390L, after.cents)
        assertEquals(
            Csv.export(before, original.vehicles, fi.jspit.mileagetracker.domain.Language.FI),
            Csv.export(after, restored.vehicles(), fi.jspit.mileagetracker.domain.Language.FI),
        )
        assertContentEquals(file, written(restored.log()), "a backup of the restored log is the same file")

        // The restored records can be edited, and a new one can be added.
        assertEquals(3, restored.save(restored.journeys().single { it.id == "c" }).version)
        restored.save(journey("new"))
    }

    @Test
    fun aFailureInTheMiddleLeavesTheOldLog() {
        val file = written(installation("first").fill())
        val backup = read(file)
        for (mode in RestoreMode.entries) {
            var store = installation("own-$mode")
            store.save(Vehicle("bus", "Bus", "BUS-1"))
            store.save(rate("own-rate", "2027-01-01", "2027-01-31", 7000, "bus"))
            store.save(journey("own-journey", "2027-01-05", vehicleId = "bus"))
            store.setSetting("language", "EN")
            val own = store.log()
            store.close()
            // The vehicles, the rates and the first journeys go in before the database stops at this one.
            BundledSQLiteDriver().open(file("own-$mode").toString()).use {
                it.execSQL("CREATE TRIGGER full BEFORE INSERT ON journeys WHEN NEW.id = 'e' BEGIN SELECT RAISE(ABORT, 'disk full'); END")
            }
            store = installation("own-$mode")
            val plan = planRestore(store.log(), backup.log, mode)
            assertTrue(plan.add.journeys.indexOfFirst { it.id == "e" } > 0)
            assertFailsWith<SQLiteException> { store.restore(plan, backup.settings) }
            assertEquals(own, store.log(), "$mode")
            assertEquals("EN", store.setting("language"))
            store.close()
            store = installation("own-$mode")
            assertEquals(own, store.log(), "$mode after a restart")
            store.save(journey("next", vehicleId = "bus"))
        }
    }

    @Test
    fun aFailureAtTheLastStepLeavesTheOldLog() {
        val store = installation("own")
        store.save(van)
        store.save(journey("mine"))
        store.setSetting("language", "EN")
        store.close()
        BundledSQLiteDriver().open(file("own").toString()).use {
            it.execSQL("CREATE TRIGGER full BEFORE UPDATE ON settings BEGIN SELECT RAISE(ABORT, 'disk full'); END")
        }
        val again = installation("own")
        val own = again.log()
        assertFailsWith<SQLiteException> { again.restore(planRestore(own, installation("first").fill(), RestoreMode.REPLACE), settings) }
        assertEquals(own, again.log())
    }

    @Test
    fun aPlanForAnotherLogIsNotUsed() {
        val store = installation("own")
        store.save(van)
        val plan = planRestore(store.log(), Log(), RestoreMode.REPLACE)
        store.save(journey("written after the preview"))
        assertFailsWith<ConflictException> { store.restore(plan) }
        assertEquals(1, store.journeys().size)
    }

    @Test
    fun replacingLeavesOnlyTheBackup() {
        val original = installation("first").fill()
        val store = installation("own")
        store.save(Vehicle("bus", "Bus", "BUS-1"))
        store.save(rate("own-rate", "2027-01-01", vehicleId = "bus"))
        store.save(rate("overlapping", "2026-05-01"))
        store.save(journey("a", vehicleId = "bus"))
        store.restore(planRestore(store.log(), original, RestoreMode.REPLACE), settings)
        assertEquals(original, store.log())
    }

    @Test
    fun mergingAddsWhatIsMissingAndChangesNothing() {
        val original = installation("first").fill()
        val store = installation("own")
        store.save(van)
        // The same record, an edited one, and the same drive written again.
        store.save(original.journeys.single { it.id == "b" }.copy(version = 0))
        store.save(journey("a", odometer = 1_000L to 1_013L))
        store.save(journey("mine", "2027-02-11", meters = 45_678))
        store.save(rate("my-rate", "2027-01-01", "2027-12-31", 6000))
        val own = store.log()
        val plan = planRestore(own, original, RestoreMode.MERGE)

        assertEquals(listOf("car"), plan.add.vehicles.map { it.id })
        assertEquals(listOf("d", "e", "z", "y"), plan.add.journeys.map { it.id })
        assertEquals(
            setOf("old", "own"),
            plan.add.rates
                .map { it.id }
                .toSet(),
        )
        assertEquals(2, plan.same, "the van and journey b")
        assertEquals(1, plan.keptOwn, "journey a")
        assertEquals(1, plan.duplicates, "journey c")
        assertEquals(1, plan.ratesLeftOut, "common")
        // b gets a rate, and a gets the van's own one instead of the common one.
        assertEquals(2, plan.changedJourneys)
        // z and y were 0.55 €/km and are 0.60 here.
        assertEquals(2, plan.differentCompensation)

        store.restore(plan)
        val merged = store.log()
        assertTrue(merged.hasTheSameAs(plan.after))
        assertTrue(merged.vehicles.containsAll(own.vehicles) && merged.journeys.containsAll(own.journeys) && merged.rates.containsAll(own.rates))
        assertNull(store.setting("language"), "merging leaves the settings")
        assertTrue(planRestore(merged, original, RestoreMode.MERGE).add.isEmpty, "merging again adds nothing")
    }

    @Test
    fun aVehicleThatWasAddedAgainIsFoundByItsRegistrationNumber() {
        val original = installation("first").fill()
        val store = installation("own")
        store.save(Vehicle("new-van", "My van", "abc 123"))
        store.save(Vehicle("no-plate", "Bicycle", "-"))
        val plan = planRestore(store.log(), original.copy(vehicles = original.vehicles + Vehicle("x", "Trailer", "", version = 1)), RestoreMode.MERGE)
        assertEquals(1, plan.matchedVehicles)
        assertEquals(listOf("car", "x"), plan.add.vehicles.map { it.id })
        store.restore(plan)
        assertEquals(setOf("a", "b", "c", "z", "y"), store.journeysOf("new-van").map { it.id }.toSet())
        assertEquals("new-van", store.rates().single { it.id == "own" }.vehicleId)
        assertEquals(0, plan.differentCompensation)
        assertTrue(planRestore(store.log(), original, RestoreMode.MERGE).add.isEmpty)
    }

    @Test
    fun otherFilesAreRefused() {
        val good = written(installation("first").fill()).decodeToString()
        assertEquals(Backup.Problem.NOT_A_BACKUP, bad("").problem)
        assertEquals(Backup.Problem.NOT_A_BACKUP, bad("Date,Vehicle\r\n").problem)
        assertEquals(Backup.Problem.NOT_A_BACKUP, bad("[]").problem)
        assertEquals(Backup.Problem.NOT_A_BACKUP, bad("{\"format\":\"something else\",\"version\":1}").problem)
        assertEquals(Backup.Problem.DAMAGED, bad(good.dropLast(3)).problem)
        assertEquals(Backup.Problem.DAMAGED, bad(good.take(good.length / 2)).problem)
        assertEquals(Backup.Problem.NEWER, bad(good.replaceFirst("\"version\":3", "\"version\":4")).problem)
        assertEquals(Backup.Problem.INVALID, bad(good.replaceFirst("\"version\":3", "\"version\":\"3\"")).problem)
        assertEquals(Backup.Result.Bad(Backup.Problem.NOT_A_BACKUP), Backup.read(byteArrayOf(0xC3.toByte(), 0x28)))
        assertEquals(Backup.Result.Bad(Backup.Problem.TOO_LARGE), Backup.read(ByteArray(Backup.MAX_BYTES + 1)))
    }

    @Test
    fun everyMistakeIsFoundBeforeAnythingIsWritten() {
        val good = written(installation("first").fill()).decodeToString()

        fun faults(
            old: String,
            new: String,
        ): List<String> {
            assertTrue(old in good, old)
            val result = bad(good.replaceFirst(old, new))
            assertEquals(Backup.Problem.INVALID, result.problem)
            return result.faults.map { "${it.where} ${it.reason}" }
        }
        assertEquals(listOf("created MISSING"), faults("\"created\":\"2027-02-19\",", ""))
        assertEquals(listOf("journeys MISSING"), faults("\"journeys\":", "\"other\":"))
        assertEquals(listOf("journeys INVALID"), faults("\"journeys\":[", "\"journeys\":7,\"other\":["))
        assertEquals(listOf("settings: language INVALID"), faults("\"language\":\"fi\"", "\"language\":\"sv\""))
        // The journeys are the oldest first: d, b, a, c, e, z, y.
        assertEquals(listOf("journeys 7: id DUPLICATE"), faults("{\"id\":\"y\"", "{\"id\":\"z\""))
        assertEquals(listOf("journeys 7: id MISSING"), faults("{\"id\":\"y\"", "{\"id\":\"\""))
        assertEquals(
            listOf("journeys 1: vehicleId UNKNOWN_VEHICLE"),
            faults("\"id\":\"d\",\"vehicleId\":\"car\"", "\"id\":\"d\",\"vehicleId\":\"tram\""),
        )
        assertEquals(listOf("journeys 1: date INVALID"), faults("2025-06-01", "2025-06-31"))
        assertEquals(listOf("journeys 1: date INVALID"), faults("2025-06-01", "1.6.2025"))
        assertEquals(listOf("journeys 1: meters INVALID"), faults("\"meters\":9000", "\"meters\":9000.5"))
        assertEquals(listOf("journeys 1: meters INVALID"), faults("\"meters\":9000", "\"meters\":0"))
        assertEquals(listOf("journeys 1: meters INVALID"), faults("\"meters\":9000", "\"meters\":\"9000\""))
        assertEquals(listOf("journeys 1: kind INVALID"), faults("\"kind\":\"business\"", "\"kind\":\"holiday\""))
        assertEquals(listOf("journeys 1: origin INVALID"), faults("\"origin\":\"Office\"", "\"origin\":\"${"x".repeat(Limits.PLACE + 1)}\""))
        assertEquals(listOf("journeys 1: origin INVALID"), faults("\"origin\":\"Office\"", "\"origin\":\"a\\u0000b\""))
        assertEquals(listOf("journeys 1: origin INVALID"), faults("\"origin\":\"Office\"", "\"origin\":\"\\ud800\""))
        assertEquals(listOf("journeys 1: purpose MISSING"), faults("\"purpose\":\"Visit\"", "\"purpose\":\" \""))
        assertEquals(listOf("journeys 3: odometerEnd INVALID"), faults("\"odometerEnd\":1012", "\"odometerEnd\":999"))
        assertEquals(listOf("journeys 3: odometerEnd MISSING"), faults("\"odometerEnd\":1012", "\"odometerEnd\":null"))
        assertEquals(listOf("vehicles 1: archived INVALID"), faults("\"archived\":false", "\"archived\":0"))
        assertEquals(listOf("rates 3 OVERLAP"), faults("\"until\":\"2026-12-31\"", "\"until\":\"2027-01-01\""))
        assertEquals(listOf("rates 1: until INVALID"), faults("\"until\":\"2027-02-10\"", "\"until\":\"2027-01-10\""))
        assertEquals(
            listOf("vehicles 1: version INVALID", "journeys 1: meters MISSING"),
            faults("\"archived\":false,\"version\":1", "\"archived\":false,\"version\":-1").plus(faults("\"meters\":9000,", "")),
        )
    }

    @Test
    fun whatThisVersionDoesNotKnowIsToldAndLeftOut() {
        val original = installation("first").fill()
        val text = written(original).decodeToString()
        val file =
            text
                .replace(
                    "\"kind\":",
                    "\"projectId\":\"p-1\",\"kind\":",
                ).replaceFirst("\"app\":", "\"trips\":[{\"id\":\"p-1\",\"size\":1.5}],\"app\":")
        val backup = read(file.encodeToByteArray())
        assertEquals(setOf("trips", "journeys.projectId"), backup.unknown)
        assertEquals(original, backup.log)
    }

    /** A file as version 1 wrote it. Later versions of the application must read it for ever. */
    @Test
    fun theFirstVersionOfTheFormat() {
        val file =
            """
            {"format":"jsp-it/mileage-tracker-backup","version":1,"created":"2027-02-19","app":"0.2.0",
            "settings":{"language":"","theme":"dark"},
            "vehicles":[{"id":"van","name":"Van","plate":"ABC-123","archived":false,"version":2}],
            "rates":[{"id":"r","vehicleId":null,"from":"2027-01-01","until":null,"perKmTenThousandths":5500,"version":1}],
            "journeys":[{"id":"a","vehicleId":"van","date":"2027-02-01","origin":"Office","destination":"Customer","purpose":"Visit",
            "kind":"business","meters":12000,"odometerStart":1000,"odometerEnd":1012,"notes":"","version":1}]}
            """.trimIndent()
        val backup = read(file.encodeToByteArray())
        val log =
            Log(
                listOf(van.copy(version = 2)),
                listOf(journey("a", odometer = 1000L to 1012L).copy(version = 1)),
                listOf(rate("r", "2027-01-01").copy(version = 1)),
            )
        assertEquals(Backup(day("2027-02-19"), "0.2.0", log, mapOf("language" to "", "theme" to "DARK")), backup)
    }

    /** Version 2 had the compensation of imported journeys, and no customers or projects. */
    @Test
    fun theSecondVersionOfTheFormat() {
        val file =
            """
            {"format":"jsp-it/mileage-tracker-backup","version":2,"created":"2027-02-19","app":"0.2.0","settings":{"language":"fi","theme":""},
            "vehicles":[{"id":"van","name":"Van","plate":"ABC-123","archived":false,"version":1}],"rates":[],
            "journeys":[{"id":"a","vehicleId":"van","date":"2027-02-01","origin":"Office","destination":"Customer","purpose":"Visit",
            "kind":"business","meters":12500,"odometerStart":null,"odometerEnd":null,"notes":"","version":1,
            "recordedCents":700,"recordedPerKmTenThousandths":null}]}
            """.trimIndent()
        val backup = read(file.encodeToByteArray())
        val journey = journey("a").copy(version = 1, recorded = Recorded(700, null))
        assertEquals(Log(listOf(van.copy(version = 1)), listOf(journey)) to emptySet(), backup.log to backup.unknown)
    }

    @Test
    fun importedCompensationsAreInTheBackup() {
        val first = installation("first")
        first.save(van)
        first.save(rate("r", "2020-01-01", perKm = 9000))
        val paid = first.save(journey("paid", "2024-05-02", meters = 10_000).copy(recorded = Recorded(570, 5700)))
        val sum = first.save(journey("sum", "2024-05-03").copy(recorded = Recorded(1, null)))
        val file = written(first.log())
        val clean = installation("second")
        clean.restore(planRestore(clean.log(), read(file).log, RestoreMode.REPLACE))
        assertEquals(listOf(paid, sum), clean.journeys())
        assertEquals(mapOf<String, Long?>("paid" to 570, "sum" to 1), clean.log().compensations())

        val merged = installation("third")
        merged.save(van)
        merged.save(rate("other", "2020-01-01", perKm = 1000))
        val plan = planRestore(merged.log(), read(file).log, RestoreMode.MERGE)
        assertEquals(2 to 0, plan.add.journeys.size to plan.differentCompensation)

        val text = file.decodeToString()
        for ((old, new) in listOf("\"recordedCents\":570," to "", "\"recordedCents\":570" to "\"recordedCents\":-1", ":5700}" to ":0}")) {
            assertTrue(old in text, old)
            assertEquals(Backup.Problem.INVALID, bad(text.replaceFirst(old, new)).problem)
        }
    }

    @Test
    fun aLogThatWouldNotFitIsNotWritten() {
        val vehicles = listOf(van.copy(version = 1))
        val journeys = List(Backup.MAX_JOURNEYS) { journey("%036d".format(it), meters = it + 1L).copy(version = 1) }
        val file = written(Log(vehicles, journeys))
        assertEquals(journeys, read(file).log.journeys, "the longest log is written and read")
        assertNull(backup(Log(vehicles, journeys + journey("more"))).write())
        assertNull(backup(Log(vehicles, journeys.map { it.copy(notes = "x".repeat(Limits.NOTES)) })).write())
    }

    @Test
    fun theFileHasNoMoreSettingsThanItSays() {
        val file = Backup(day("2027-02-19"), "0.1.1", Log(), settings + ("secret" to "do not write this")).write()
        assertFalse("do not write this" in assertNotNull(file).decodeToString())
    }
}
