package fi.jspit.mileagetracker

import androidx.sqlite.SQLiteException
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import fi.jspit.mileagetracker.data.Store
import fi.jspit.mileagetracker.domain.Kind
import fi.jspit.mileagetracker.domain.Language
import fi.jspit.mileagetracker.domain.Log
import fi.jspit.mileagetracker.domain.Odometer
import fi.jspit.mileagetracker.domain.Recorded
import fi.jspit.mileagetracker.domain.Vehicle
import fi.jspit.mileagetracker.domain.report
import fi.jspit.mileagetracker.io.Csv
import fi.jspit.mileagetracker.io.CsvColumn
import fi.jspit.mileagetracker.io.CsvImport
import fi.jspit.mileagetracker.io.CsvOptions
import fi.jspit.mileagetracker.io.CsvTable
import fi.jspit.mileagetracker.io.ImportPlan
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class CsvImportTest {
    private val today = day("2027-02-19")
    private val own = Log(vehicles = listOf(van.copy(version = 1)))

    private fun table(text: String): CsvTable = table(text.encodeToByteArray())

    private fun table(file: ByteArray): CsvTable = assertIs<CsvTable.Result.Good>(CsvTable.read(file)).table

    private fun plan(
        text: String,
        log: Log = own,
        change: (CsvOptions) -> CsvOptions = { it },
    ): ImportPlan = table(text).let { CsvImport(it, change(CsvOptions.of(it)), log, today).plan() }

    private fun ImportPlan.problems() = faults.map { "${it.line} ${it.column} ${it.problem}" }

    /** A file with one row, in which some columns have another content. */
    private fun row(vararg cells: Pair<String, String>): String {
        val row =
            linkedMapOf(
                "Date" to "2027-02-01",
                "Vehicle" to "Van",
                "Plate" to "ABC-123",
                "From" to "Office",
                "To" to "Customer",
                "Purpose" to "Visit",
                "Type" to "business",
                "Distance km" to "12.5",
            )
        for ((name, content) in cells) row[name] = content
        return "${row.keys.joinToString(";")}\n${row.values.joinToString(";")}\n"
    }

    /** Texts that a spreadsheet would run, and ones that look like they were made harmless already. */
    private val nasty = listOf("=1+1", "+358 40", "-5", "@x", "'=1+1", "''-1", "' =x", "'quoted'", "It's; \"so\", they say\r\nand\nmore", "’", "a=1")

    @Test
    fun whatTheApplicationExportsComesBackTheSame() {
        val car = Vehicle("car", "=Car", "", version = 1)
        val journeys =
            nasty.mapIndexed { i, text ->
                journey("$i", odometer = i * 100L to i * 100L + 12, vehicleId = if (i % 2 == 0) "van" else "car")
                    .copy(origin = text, destination = text, purpose = text, notes = text, version = 1)
            } +
                journey("private", "2027-02-02", meters = 1_234_567, kind = Kind.PRIVATE).copy(purpose = "", version = 1) +
                journey("no rate", "2020-01-01", meters = 1).copy(version = 1)
        val rates = listOf(rate("r", "2027-01-01", perKm = 5500), rate("own", "2027-01-01", perKm = 6123, vehicleId = "van"))
        val first = Log(listOf(van.copy(version = 1), car), journeys, rates)
        for (language in Language.entries) {
            val csv = Csv.export(report(first.journeys, first.rates), first.vehicles, language)
            val plan = plan(csv, Log())
            assertEquals(emptyList(), plan.problems())
            assertEquals(first.vehicles.map { it.name to it.plate }.toSet(), plan.vehicles.map { it.name to it.plate }.toSet())
            val names = plan.vehicles.associate { it.id to it.name }
            for ((old, new) in journeys.zip(plan.journeys)) {
                assertEquals(old, new.copy(id = old.id, vehicleId = old.vehicleId, recorded = null))
                assertEquals(first.vehicles.single { it.id == old.vehicleId }.name, names.getValue(new.vehicleId))
            }
            // Other rates here do not change what was paid, and the file made again is the same.
            val other = listOf(rate("x", "2027-01-01", perKm = 9999))
            assertEquals(csv, Csv.export(report(plan.journeys, other), plan.vehicles, language))
            assertEquals(first.compensations().values.toList(), report(plan.journeys, other).rows.map { it.cents })

            assertEquals(0, plan(csv, first).journeys.size, "everything is in the first log already")
            assertEquals(journeys.size, plan(csv, first).duplicates.size)
        }
    }

    @Test
    fun oldCompensationsStayWhenTheRatesChange() {
        val file = createTempDirectory("import").resolve("log.db").toString()
        var store = Store.open(BundledSQLiteDriver(), file)
        store.save(van)
        store.save(rate("r", "2020-01-01", perKm = 9000))
        val text =
            "Date,Plate,From,To,Purpose,Distance km,Rate EUR/km,Compensation EUR\n" +
                "2024-05-02,ABC-123,Office,A,Visit,100,0.57,57.00\n" +
                "2024-05-03,ABC-123,Office,B,Visit,10.5,,5.99\n" +
                "2024-05-04,ABC-123,Office,C,Visit,33.333,0.5312,\n" +
                "2024-05-05,ABC-123,Office,D,Visit,10,,\n"
        val plan = plan(text, store.log())
        assertEquals(listOf(Recorded(5700, 5700), Recorded(599, null), Recorded(1771, 5312), null), plan.journeys.map { it.recorded })
        assertEquals(3, plan.recorded)
        store.restore(plan.toWrite())
        store.close()
        store = Store.open(BundledSQLiteDriver(), file)
        val rates = store.rates()
        store.save(rates.single().copy(perKm = 100))
        assertEquals(listOf(5700L, 599L, 1771L, 10L), report(store.journeys(), store.rates()).rows.map { it.cents })
        val edited = store.save(store.journeys().first().copy(notes = "edited"))
        assertEquals(Recorded(5700, 5700), edited.recorded)
        assertEquals(edited, store.journeys().first())
        store.close()
    }

    @Test
    fun aFailureInTheMiddleOfAnImportLeavesTheLog() {
        val file = createTempDirectory("import").resolve("log.db").toString()
        Store.open(BundledSQLiteDriver(), file).use { it.save(van) }
        BundledSQLiteDriver().open(file).use {
            it.execSQL("CREATE TRIGGER full BEFORE INSERT ON journeys WHEN NEW.destination = 'C' BEGIN SELECT RAISE(ABORT, 'disk full'); END")
        }
        Store.open(BundledSQLiteDriver(), file).use { store ->
            val before = store.log()
            val text = "Date;Vehicle;From;To;Purpose;Km\n" + listOf("A", "B", "C").joinToString("") { "2027-02-01;Bus;Office;$it;Visit;5\n" }
            val plan = plan(text, before)
            assertEquals(3 to 1, plan.journeys.size to plan.vehicles.size)
            assertFailsWith<SQLiteException> { store.restore(plan.toWrite()) }
            assertEquals(before, store.log())
        }
    }

    @Test
    fun headersOfBothLanguagesInAnyOrder() {
        val finnish =
            plan("Matka (km);MINNE;Mistä;Tarkoitus;Päivämäärä;Rekisterinumero;Tuntematon\n12,5;Asiakas;Toimisto;Käynti;1.2.2027;abc 123;x\n")
        assertEquals(emptyList(), finnish.problems())
        val journey = finnish.journeys.single()
        assertEquals(
            listOf("van", day("2027-02-01"), "Toimisto", "Asiakas", 12_500L),
            with(journey) { listOf(vehicleId, date, origin, destination, meters) },
        )
        val english =
            plan("date\tregistration number\tfrom\tto\tpurpose\todometer at start\todometer at end\n01/02/2027\tABC123\tA\tB\tC\t1000\t1012\n")
        assertEquals(Odometer(1000, 1012) to 12_000L, english.journeys.single().let { it.odometer to it.meters })
        for (language in Language.entries) for (column in CsvColumn.entries) assertEquals(column, CsvColumn.of(column.header(language)))
    }

    @Test
    fun columnsCanBeChosenByHand() {
        val text = "When;A;B;Why;How far\n1.2.2027;Office;Customer;Visit;5\n"
        val guessed = plan(text)
        assertEquals(0 to 1, guessed.journeys.size to guessed.rows)
        val options = CsvOptions.of(table(text))
        assertEquals(listOf(CsvColumn.DATE, CsvColumn.ORIGIN, CsvColumn.DESTINATION, CsvColumn.DISTANCE), options.missing)
        val chosen =
            plan(text) {
                it.copy(
                    columns =
                        listOf(CsvColumn.DATE, CsvColumn.ORIGIN, CsvColumn.DESTINATION, CsvColumn.PURPOSE, CsvColumn.DISTANCE)
                            .mapIndexed { i, column -> column to i }
                            .toMap(),
                    vehicleId = "van",
                )
            }
        assertEquals("van" to 5_000L, chosen.journeys.single().let { it.vehicleId to it.meters })
    }

    @Test
    fun decimalsAndThousands() {
        fun meters(
            vararg numbers: String,
            decimal: Char? = null,
        ): List<Any?> {
            val text = "Date;Vehicle;From;To;Purpose;Km\n" + numbers.withIndex().joinToString("") { (i, n) -> "2027-02-01;Van;A;B$i;C;$n\n" }
            val plan = plan(text) { if (decimal == null) it else it.copy(decimal = decimal) }
            return plan.journeys.map { it.meters } + plan.faults.map { it.problem.name }
        }
        assertEquals(listOf<Any?>(12_500L, 1_234_500L, 1_234_000L, 5_000L), meters("12,5", "1.234,5", "1 234", "5"))
        assertEquals(listOf<Any?>(12_500L, 1_234_500L), meters("12.5", "1,234.5"), "a decimal point is found also with semicolons")
        assertEquals(listOf<Any?>(12_345L), meters("12,345"))
        assertEquals(listOf<Any?>("AMBIGUOUS_NUMBER"), meters("12.345"), "12 or 12345 kilometres: not guessed")
        assertEquals(listOf<Any?>(12_345L), meters("12.345", decimal = '.'))
        assertEquals(listOf<Any?>(12_500L, "NOT_A_NUMBER"), meters("12,5", "12.5"), "both in one file")
        assertEquals(
            listOf<Any?>("NOT_A_NUMBER", "NOT_A_NUMBER", "NOT_A_NUMBER", "TOO_PRECISE", "OUT_OF_RANGE"),
            meters("-5", "5 km", "1,2,3", "1,2345", "0"),
        )
        assertEquals(listOf<Any?>("OUT_OF_RANGE", "OUT_OF_RANGE"), meters("10001", "99999999999999999999"))
    }

    @Test
    fun daysAreCheckedAndNotGuessed() {
        fun problems(vararg days: String) = plan("Date;Vehicle;From;To;Purpose;Km\n" + days.joinToString("") { "$it;Van;A;x$it;C;5\n" }).problems()
        assertEquals(emptyList(), problems("2027-02-01", "1.2.2027", "01.02.2027", "1/2/2027", "19/02/2027"))
        assertEquals(
            listOf("2 DATE NOT_A_DATE", "3 DATE NOT_A_DATE", "4 DATE NOT_A_DATE", "5 DATE FUTURE", "6 DATE REQUIRED"),
            problems("2027-02-30", "1.2.27", "yesterday", "2027-02-20", ""),
        )
        assertEquals(
            listOf("2 DATE NOT_A_DATE", "3 DATE NOT_A_DATE"),
            problems("02/03/2026", "02/17/2027", "2027-02-01"),
            "a file with the month first",
        )
    }

    @Test
    fun everyMistakeOfARowIsTold() {
        val mistakes =
            mapOf(
                row("From" to "") to "ORIGIN REQUIRED",
                row("To" to "x".repeat(121)) to "DESTINATION TOO_LONG",
                row("Purpose" to "") to "PURPOSE REQUIRED",
                row("Type" to "holiday") to "KIND UNKNOWN_KIND",
                row("Type" to "") to "KIND REQUIRED",
                row("Distance km" to "") to "DISTANCE REQUIRED",
                row("Odometer start" to "5", "Odometer end" to "") to "ODOMETER_END BOTH_READINGS",
                row("Odometer start" to "5", "Odometer end" to "4") to "ODOMETER_END BEFORE_START",
                row("Distance km" to "", "Odometer start" to "5", "Odometer end" to "5") to "ODOMETER_END OUT_OF_RANGE",
                row("Rate EUR/km" to "0.55", "Compensation EUR" to "7.00") to "COMPENSATION COMPENSATION_DIFFERS",
                row("Rate EUR/km" to "0.55555") to "RATE TOO_PRECISE",
                row("Compensation EUR" to "6.885") to "COMPENSATION TOO_PRECISE",
                row("Compensation EUR" to "1000000.01") to "COMPENSATION OUT_OF_RANGE",
                row("Type" to "private", "Compensation EUR" to "1.00") to "COMPENSATION PRIVATE_COMPENSATION",
                row("Vehicle" to "", "Plate" to "") to "VEHICLE REQUIRED",
                row("Distance km" to "12.5;extra") to "null TOO_MANY_CELLS",
            )
        for ((text, mistake) in mistakes) assertEquals(listOf("2 $mistake"), plan(text).problems(), text)
        for (fine in listOf(
            row(),
            row("Rate EUR/km" to "0.55", "Compensation EUR" to "6.87"),
            row("Rate EUR/km" to "0.00", "Compensation EUR" to "0.00"),
            row("Type" to "Yksityinen", "Purpose" to "", "Compensation EUR" to "0.00"),
            row("Distance km" to "12.5;;"),
        )) {
            assertEquals(emptyList(), plan(fine).problems(), fine)
            assertEquals(1, plan(fine).journeys.size)
        }
        val both = plan("Date;Vehicle;From;To;Purpose;Km\n\n;Van;;B;C;x\n2027-02-01;Van;A;B;C;5\n")
        assertEquals(listOf("3 DATE REQUIRED", "3 ORIGIN REQUIRED", "3 DISTANCE NOT_A_NUMBER"), both.problems())
        assertEquals(1 to 1, both.faultyRows to both.journeys.size)
    }

    @Test
    fun vehiclesAreFoundByRegistrationNumberOrName() {
        val log =
            Log(
                vehicles =
                    listOf(
                        van.copy(version = 1),
                        Vehicle("bike", "Bike", version = 1),
                        Vehicle("a", "Twin", "T-1"),
                        Vehicle("b", "Twin", "T-2"),
                    ),
            )

        fun with(change: (CsvOptions) -> CsvOptions = { it }) =
            plan(
                "Date;Vehicle;Plate;From;To;Purpose;Km\n" +
                    listOf("Other name;abc 123", "VAN;", "Bike;", "Bike;B-1", "Twin;T-2", "Twin;", "New;NEW-1", "New;", ";", ";ONLY-1")
                        .withIndex()
                        .joinToString("") { (i, vehicle) -> "2027-02-01;$vehicle;A;$i;C;5\n" },
                log,
                change,
            )
        val plan = with()
        assertEquals(listOf("7 VEHICLE AMBIGUOUS_VEHICLE", "10 VEHICLE REQUIRED"), plan.problems())
        assertEquals(listOf("New" to "NEW-1", "ONLY-1" to "ONLY-1"), plan.newVehicles.map { it.name to it.plate })
        val ids = plan.newVehicles.map { it.id }
        assertEquals(listOf("van", "van", "bike", "bike", "b", ids[0], ids[0], ids[1]), plan.journeys.map { it.vehicleId })
        assertEquals(1, plan.withoutVehicle)

        val strict = with { it.copy(addVehicles = false, vehicleId = "bike") }
        assertEquals(
            listOf("7 VEHICLE AMBIGUOUS_VEHICLE", "8 PLATE UNKNOWN_VEHICLE", "9 VEHICLE UNKNOWN_VEHICLE", "11 PLATE UNKNOWN_VEHICLE"),
            strict.problems(),
        )
        assertEquals(emptyList(), strict.vehicles)
        assertEquals("bike", strict.journeys.last().vehicleId)
    }

    @Test
    fun theSameJourneyTwiceIsLeftOutUnlessWanted() {
        val log = own.copy(journeys = listOf(journey("a").copy(version = 1), journey("b", odometer = 1_000L to 1_012L).copy(version = 1)))
        val text =
            "Date;Plate;From;To;Purpose;Km;Mittari alussa;Mittari lopussa\n" +
                "2027-02-01;ABC-123; office;CUSTOMER;Other words;12,5;;\n" +
                "2027-02-03;ABC-123;Elsewhere;Customer;Same readings;12;1000;1012\n" +
                "2027-02-04;ABC-123;Office;Customer;New;12,5;;\n" +
                "2027-02-04;ABC-123;Office;Customer;Twice in the file;12,5;;\n"
        val plan = plan(text, log)
        assertEquals(listOf(2, 3, 5), plan.duplicates)
        assertEquals(listOf("New"), plan.journeys.map { it.purpose })
        assertEquals(4, plan(text, log) { it.copy(addDuplicates = true) }.journeys.size)
    }

    @Test
    fun filesOfSpreadsheets() {
        // Windows-1252, as "CSV (semicolon)" of Excel writes it
        val windows = "Päivä;Ajoneuvo;Mistä;Minne;Tarkoitus;Korvaus (€);Km\r\n1.2.2027;Van;Jyväskylä;Ylöjärvi;Käynti;5,00;10\r\n"
        val plan = CsvImport(table(windows.toByteArray(charset("windows-1252"))), CsvOptions.of(table(windows)), own, today).plan()
        assertEquals("Jyväskylä" to Recorded(500, null), plan.journeys.single().let { it.origin to it.recorded })

        fun problem(file: ByteArray) = assertIs<CsvTable.Result.Bad>(CsvTable.read(file)).problem
        assertEquals(CsvTable.Problem.EMPTY, problem(ByteArray(0)))
        assertEquals(CsvTable.Problem.EMPTY, problem("\uFEFF\r\n;;\r\n".encodeToByteArray()))
        assertEquals(CsvTable.Problem.NOT_TEXT, problem(windows.toByteArray(Charsets.UTF_16)))
        assertEquals(CsvTable.Problem.OPEN_QUOTE, problem("Date;From\n1;\"open\n2;x\n".encodeToByteArray()))
        assertEquals(CsvTable.Problem.OPEN_QUOTE, problem("\"Date;From\n".encodeToByteArray()))
        assertEquals(CsvTable.Problem.TOO_LARGE, problem(ByteArray(CsvTable.MAX_BYTES + 1)))
        assertEquals(CsvTable.Problem.TOO_MANY_ROWS, problem(("Date\n" + "1\n".repeat(CsvTable.MAX_ROWS + 1)).encodeToByteArray()))
        assertEquals(CsvTable.MAX_ROWS, table("Date\n" + "1\n".repeat(CsvTable.MAX_ROWS)).rows.size)
    }

    @Test
    fun linesAreCountedAsAnEditorDoes() {
        val rows = table("a,b\r\n\"1\r\n2\",\"\"\"x\"\"\"\r\n\r\n3,4").rows
        assertEquals(listOf(2, 5), rows.map { it.line })
        assertEquals(listOf(listOf("1\r\n2", "\"x\""), listOf("3", "4")), rows.map { it.cells })
        assertEquals(listOf("a,b"), table("a,b\n1,2").with(';')?.header)
    }

    @Test
    fun theReportOfMistakesIsHarmlessToo() {
        val plan = plan(row("Type" to "=HYPERLINK(1)"))
        val report = CsvImport.report(listOf("Line", "Column", "Content", "Mistake"), plan.faults, ',', { it.header(Language.EN) }, { it.name })
        assertEquals("\uFEFFLine,Column,Content,Mistake\r\n2,Type,'=HYPERLINK(1),UNKNOWN_KIND\r\n", report)
        assertTrue(plan.journeys.isEmpty())
    }

    /**
     * Files that the template "mileage-tracker-journeys" of CSV and Excel Toolbox makes, version 1. They are the same as in
     * samples/suite-templates of https://github.com/JSP-IT/csv-excel-toolbox. If this fails, the template needs a new version.
     */
    @Test
    fun filesOfCsvAndExcelToolboxAreRead() {
        val plans =
            Language.entries.map { language ->
                val name = "/csv-excel-toolbox/mileage-tracker-journeys-v1-${language.name.lowercase()}.csv"
                val table = table(assertNotNull(javaClass.getResourceAsStream(name)).use { it.readBytes() })
                CsvImport(table, CsvOptions.of(table), Log(), today).plan()
            }
        for (plan in plans) {
            assertEquals(emptyList(), plan.problems())
            assertEquals(listOf("ABC-123"), plan.newVehicles.map { it.plate })
            assertEquals(0, plan.withoutId)
            val journeys = plan.journeys.sortedBy { it.date }
            assertEquals(listOf(41_500L, 12_300L, 8_000L, 23_000L), journeys.map { it.meters })
            assertEquals(listOf(Kind.BUSINESS, Kind.BUSINESS, Kind.PRIVATE, Kind.BUSINESS), journeys.map { it.kind })
            assertEquals(listOf(Odometer(48_372, 48_413), null, null, Odometer(48_500, 48_523)), journeys.map { it.odometer })
            assertEquals(listOf(Recorded(2283, 5500), null, null, null), journeys.map { it.recorded })
            assertEquals("=sovittu puhelimessa", journeys[1].notes)
            assertEquals("customer-management/customer:12", journeys[0].customer?.source.toString())
            assertEquals("P-2026-005 Kerhohuoneen remontti", journeys[0].project?.title)
        }
        val (english, finnish) = plans.map { plan -> plan.journeys.map { it.copy(id = "", vehicleId = "") } }
        assertEquals(english, finnish)
    }
}
