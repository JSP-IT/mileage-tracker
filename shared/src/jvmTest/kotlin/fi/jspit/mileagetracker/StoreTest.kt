package fi.jspit.mileagetracker

import androidx.sqlite.SQLiteException
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import fi.jspit.mileagetracker.data.ConflictException
import fi.jspit.mileagetracker.data.NewerDatabaseException
import fi.jspit.mileagetracker.data.RatesOverlapException
import fi.jspit.mileagetracker.data.Schema
import fi.jspit.mileagetracker.data.Store
import fi.jspit.mileagetracker.domain.Kind
import fi.jspit.mileagetracker.domain.Recorded
import fi.jspit.mileagetracker.domain.Reference
import fi.jspit.mileagetracker.domain.References
import fi.jspit.mileagetracker.domain.SourceId
import kotlin.io.path.createTempDirectory
import kotlin.io.path.readBytes
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class StoreTest {
    private val folder = createTempDirectory("mileage")
    private val file = folder.resolve("log.db")
    private var store = open()

    private fun open() = Store.open(BundledSQLiteDriver(), file.toString())

    /** Reaches the file past the application, as a mistake in it would. */
    private fun sql(statement: String) {
        store.close()
        BundledSQLiteDriver().open(file.toString()).use {
            it.execSQL("PRAGMA foreign_keys = ON")
            it.execSQL(statement)
        }
        store = open()
    }

    @AfterTest
    fun end() {
        store.close()
        folder.toFile().deleteRecursively()
    }

    @Test
    fun everythingIsThereAfterARestart() {
        val vehicle = store.save(van)
        val first = store.save(journey("a", odometer = 1_000L to 1_012L).copy(notes = "Lunta, 'räntää'; -- ja tuulta"))
        val second = store.save(journey("b", "2027-01-31", kind = Kind.PRIVATE))
        val rate = store.save(rate("r", "2027-01-01"))
        store.setSetting("language", "FI")
        store.close()
        store = open()
        assertEquals(listOf(vehicle), store.vehicles())
        assertEquals(listOf(second, first), store.journeys(day("2027-01-01"), day("2027-02-28")))
        assertEquals(listOf(rate), store.rates())
        assertEquals("FI", store.setting("language"))
        assertEquals(1, vehicle.version)
    }

    @Test
    fun aPeriodHasBothOfItsDays() {
        store.save(van)
        for (date in listOf("2027-01-31", "2027-02-01", "2027-02-28", "2027-03-01")) store.save(journey(date, date))
        assertEquals(listOf("2027-02-01", "2027-02-28"), store.journeys(day("2027-02-01"), day("2027-02-28")).map { it.id })
    }

    @Test
    fun savingTheSameNewRecordTwiceMakesOne() {
        store.save(van)
        val saved = store.save(journey("a"))
        assertEquals(saved, store.save(journey("a")))
        assertEquals(1, store.journeysOf(van.id).size)
        assertFailsWith<ConflictException> { store.save(journey("a", meters = 1)) }
        assertEquals(12_500, store.journeysOf(van.id).single().meters)
    }

    @Test
    fun anEditOfAnOldVersionIsRefused() {
        store.save(van)
        val saved = store.save(journey("a"))
        assertEquals(2, store.save(saved.copy(meters = 13_000)).version)
        assertFailsWith<ConflictException> { store.save(saved.copy(meters = 14_000)) }
        assertEquals(13_000, store.journeysOf(van.id).single().meters)
        store.deleteJourney("a")
        assertFailsWith<ConflictException> { store.save(saved.copy(version = 2)) }
    }

    @Test
    fun aVehicleWithJourneysIsNotDeleted() {
        store.save(van)
        store.save(journey("a"))
        assertFalse(store.deleteVehicle(van.id))
        assertFailsWith<SQLiteException> { sql("DELETE FROM vehicles") }
        store = open()
        store.deleteJourney("a")
        store.save(rate("own", "2027-01-01", vehicleId = van.id))
        assertTrue(store.deleteVehicle(van.id))
        assertEquals(emptyList(), store.rates(), "its own rates go with it")
    }

    @Test
    fun aNewRateEndsTheOneBefore() {
        store.save(van)
        store.save(rate("own", "2026-01-01", vehicleId = van.id))
        store.save(rate("old", "2026-01-01", perKm = 5700))
        store.save(rate("new", "2027-01-01"))
        val rates = store.rates().associateBy { it.id }
        assertEquals(day("2026-12-31"), rates.getValue("old").until)
        assertEquals(null, rates.getValue("new").until)
        assertEquals(null, rates.getValue("own").until, "the rate of one vehicle is apart")
    }

    @Test
    fun ratesDoNotOverlap() {
        store.save(rate("a", "2027-01-01", "2027-06-30"))
        assertFailsWith<RatesOverlapException> { store.save(rate("b", "2027-06-30")) }
        assertFailsWith<RatesOverlapException> { store.save(rate("b", "2026-01-01")) }
        val b = store.save(rate("b", "2027-07-01"))
        assertFailsWith<RatesOverlapException> { store.save(b.copy(from = day("2027-06-01"))) }
        assertFailsWith<RatesOverlapException> { store.save(rate("c", "2027-01-01", "2027-01-01")) }
        assertEquals(2, store.rates().size)
        assertEquals(day("2027-06-30"), store.rates().last().until, "a refused change leaves the others as they were")
        for (statement in listOf(
            "INSERT INTO rates VALUES ('x', NULL, '2027-06-30', NULL, 5500, 1)",
            "UPDATE rates SET valid_until = '2027-07-01' WHERE id = 'a'",
        )) {
            assertFailsWith<SQLiteException>(statement) { sql(statement) }
            store = open()
        }
    }

    @Test
    fun theDatabaseRefusesWhatTheApplicationShouldNotSave() {
        store.save(van)
        val good = "'j', 'van', '2027-02-01', 'A', 'B', 'Visit', 'BUSINESS', 1000, 1, 2, '', 1, NULL, NULL"
        val none = "NULL, NULL, NULL, NULL, NULL, NULL, NULL"
        val customer = "'crm', 'customer:1', 'Name', NULL, NULL, NULL, NULL"
        val bad =
            mapOf(
                "no such vehicle" to good.replace("'van'", "'bus'"),
                "no such day" to good.replace("2027-02-01", "2027-02-30"),
                "no distance" to good.replace("1000", "0"),
                "a distance with decimals" to good.replace("1000", "1000.5"),
                "one reading" to good.replace(", 2,", ", NULL,"),
                "readings backwards" to good.replace(", 2,", ", 0,"),
                "a compensation of less than nothing" to good.replace("NULL, NULL", "-1, NULL"),
                "a rate without its compensation" to good.replace("NULL, NULL", "NULL, 5500"),
                "a private journey with a compensation" to good.replace("NULL, NULL", "100, NULL").replace("BUSINESS", "PRIVATE"),
                "a business journey without a purpose" to good.replace("'Visit'", "''"),
            )
        for ((why, values) in bad) {
            assertFailsWith<SQLiteException>(why) { sql("INSERT INTO journeys VALUES ($values, $none)") }
            store = open()
        }
        val references =
            mapOf(
                "a customer without an identifier" to "$good, ${customer.replace("'customer:1'", "NULL")}",
                "a customer without a name" to "$good, ${customer.replace("'Name'", "NULL")}",
                "a customer with an empty name" to "$good, ${customer.replace("'Name'", "''")}",
                "a project without a code or null" to "$good, NULL, NULL, NULL, 'pm', 'project:1', NULL, 'Name'",
                "a private journey with a customer" to "${good.replace("BUSINESS", "PRIVATE")}, $customer",
            )
        for ((why, values) in references) {
            assertFailsWith<SQLiteException>(why) { sql("INSERT INTO journeys VALUES ($values)") }
            store = open()
        }
        sql("INSERT INTO journeys VALUES ($good, $customer)")
        assertEquals(1, store.journeysOf(van.id).size)
    }

    /** The database that version 0.1 of the application made. */
    @Test
    fun aDatabaseOfTheFirstVersionIsBroughtUpToDate() {
        val old = folder.resolve("old.db").toString()
        BundledSQLiteDriver().open(old).use { db ->
            Schema.versions.first().forEach(db::execSQL)
            db.execSQL("PRAGMA user_version = 1")
            db.execSQL("INSERT INTO vehicles VALUES ('van', 'Van', 'ABC-123', 0, 1)")
            db.execSQL("INSERT INTO rates VALUES ('r', NULL, '2027-01-01', NULL, 5500, 1)")
            db.execSQL("INSERT INTO journeys VALUES ('a', 'van', '2027-02-01', 'Office', 'Customer', 'Visit', 'BUSINESS', 12500, NULL, NULL, '', 3)")
        }
        Store.open(BundledSQLiteDriver(), old).use { upgraded ->
            val journey = journey("a").copy(version = 3)
            assertEquals(listOf(journey), upgraded.journeys())
            assertEquals(mapOf<String, Long?>("a" to 688), upgraded.log().compensations())
            assertEquals(Recorded(700, null), upgraded.save(journey.copy(recorded = Recorded(700, null))).recorded)
            assertEquals(mapOf<String, Long?>("a" to 700), upgraded.log().compensations())
        }
    }

    /** The database before customers and projects. */
    @Test
    fun aDatabaseOfTheSecondVersionIsBroughtUpToDate() {
        val old = folder.resolve("old.db").toString()
        BundledSQLiteDriver().open(old).use { db ->
            Schema.versions.take(2).forEach { it.forEach(db::execSQL) }
            db.execSQL("PRAGMA user_version = 2")
            db.execSQL("INSERT INTO vehicles VALUES ('van', 'Van', 'ABC-123', 0, 1)")
            db.execSQL(
                "INSERT INTO journeys VALUES ('a', 'van', '2027-02-01', 'Office', 'Customer', 'Visit', 'BUSINESS', 12500, NULL, NULL, '', 3, 700, 5600)",
            )
        }
        Store.open(BundledSQLiteDriver(), old).use { upgraded ->
            val journey = journey("a").copy(version = 3, recorded = Recorded(700, 5600))
            assertEquals(listOf(journey), upgraded.journeys())
            assertTrue(upgraded.references().isEmpty)
            val customer = Reference(SourceId("customer-management", "customer:1"), "Asunto Oy Koivurinne")
            upgraded.save(References(listOf(customer)))
            upgraded.save(journey.copy(customer = customer))
        }
        Store.open(BundledSQLiteDriver(), old).use { again ->
            assertEquals(again.references().customers.single(), again.journeys().single().customer)
        }
    }

    @Test
    fun aDatabaseOfALaterVersionIsLeftAlone() {
        store.close()
        BundledSQLiteDriver().open(file.toString()).use { it.execSQL("PRAGMA user_version = 99") }
        val before = file.readBytes()
        assertFailsWith<NewerDatabaseException> { open() }
        assertContentEquals(before, file.readBytes())
        BundledSQLiteDriver().open(file.toString()).use { it.execSQL("PRAGMA user_version = ${Schema.versions.size}") }
        store = open()
    }

    @Test
    fun deletingEverythingLeavesNothingInTheFile() {
        store.save(van)
        store.save(journey("a", origin = "Secret place"))
        store.setSetting("language", "FI")
        store.deleteAll()
        assertEquals(emptyList(), store.vehicles())
        assertEquals("FI", store.setting("language"))
        store.close()
        assertFalse(String(file.readBytes(), Charsets.ISO_8859_1).contains("Secret place"))
        store = open()
    }
}
