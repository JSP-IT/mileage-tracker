package fi.jspit.mileagetracker

import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import fi.jspit.mileagetracker.data.Store
import fi.jspit.mileagetracker.domain.JourneyForm
import fi.jspit.mileagetracker.domain.Kind
import fi.jspit.mileagetracker.domain.Language
import fi.jspit.mileagetracker.domain.Limits
import fi.jspit.mileagetracker.domain.Log
import fi.jspit.mileagetracker.domain.Project
import fi.jspit.mileagetracker.domain.Reference
import fi.jspit.mileagetracker.domain.References
import fi.jspit.mileagetracker.domain.RestoreMode
import fi.jspit.mileagetracker.domain.SourceId
import fi.jspit.mileagetracker.domain.planReferences
import fi.jspit.mileagetracker.domain.planRestore
import fi.jspit.mileagetracker.domain.report
import fi.jspit.mileagetracker.io.Backup
import fi.jspit.mileagetracker.io.Csv
import fi.jspit.mileagetracker.io.CsvImport
import fi.jspit.mileagetracker.io.CsvOptions
import fi.jspit.mileagetracker.io.CsvTable
import fi.jspit.mileagetracker.io.ImportPlan
import fi.jspit.mileagetracker.io.ReferenceFile
import fi.jspit.mileagetracker.text.Numbers
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ReferencesTest {
    private val stores = mutableListOf<Store>()

    private fun installation() = Store.open(BundledSQLiteDriver(), ":memory:").also(stores::add)

    @AfterTest
    fun end() = stores.forEach(Store::close)

    private val koivurinne = Reference(SourceId("customer-management", "customer:12"), "Asunto Oy Koivurinne")
    private val own = Reference(SourceId("timesheet", "timesheet-customer:3"), "Lone Oy")
    private val clubRoom = Reference(SourceId("project-management", "project:5"), "Club room renovation", "P-2027-005")
    private val internal = Reference(SourceId("timesheet", "timesheet-project:7"), "Sisäinen työ")
    private val list = References(listOf(koivurinne, own), listOf(Project(clubRoom, koivurinne.source), Project(internal)))

    /** The example of the integration contract of Business Suite, "Project reference file". */
    private val contract =
        """
        {
          "format": "business-suite/project-references",
          "version": 1,
          "app": "project-management",
          "exportedAt": "2027-01-29T12:00:00Z",
          "customers": [ { "app": "customer-management", "id": "customer:12", "name": "Asunto Oy Koivurinne" } ],
          "projects": [
            { "app": "project-management", "id": "project:5", "code": "P-2027-005", "name": "Club room renovation", "customer": { "app": "customer-management", "id": "customer:12" } }
          ]
        }
        """.trimIndent()

    /** What the export of Timesheet gives, from its own test: a project without a code and without a customer. */
    private val timesheet =
        """
        {
          "format": "business-suite/project-references", "version": 1, "app": "timesheet", "exportedAt": "2027-02-10T10:00:00Z",
          "customers": [
            {"app": "customer-management", "id": "customer:12", "name": "Koivurinne"},
            {"app": "timesheet", "id": "timesheet-customer:3", "name": "Lone Oy"}
          ],
          "projects": [
            {"app": "project-management", "id": "project:5", "code": "CLUB", "name": "Club room", "customer": {"app": "customer-management", "id": "customer:12"}},
            {"app": "timesheet", "id": "timesheet-project:7", "code": "", "name": "Sisäinen työ", "customer": null}
          ]
        }
        """.trimIndent()

    private fun read(text: String): ReferenceFile = assertIs<ReferenceFile.Result.Good>(ReferenceFile.read(text.encodeToByteArray())).file

    private fun bad(text: String): ReferenceFile.Result.Bad = assertIs<ReferenceFile.Result.Bad>(ReferenceFile.read(text.encodeToByteArray()), text)

    @Test
    fun theFileOfTheContractIsRead() {
        val file = read(contract)
        assertEquals("project-management" to day("2027-01-29"), file.app to file.exported)
        assertEquals(References(listOf(koivurinne), listOf(Project(clubRoom, koivurinne.source))), file.references)

        // The file of Customer Management has customers only.
        val customers =
            """{"format":"business-suite/project-references","version":1,"app":"customer-management","exportedAt":"2026-03-10T10:00:00Z",""" +
                """"customers":[{"app":"customer-management","id":"customer:1","name":"Räätäli \"Ylönen\" Oy"}],"projects":[]}"""
        assertEquals(listOf("Räätäli \"Ylönen\" Oy"), read(customers).references.customers.map { it.name })
        assertEquals(listOf("Club room", "Sisäinen työ"), read(timesheet).references.projects.map { it.reference.name })
        // Unknown fields are ignored, and a customer of a project can be missing from the file.
        val later =
            contract
                .replace(
                    "\"code\"",
                    "\"colour\": {\"a\": [1]}, \"code\"",
                ).replace("\"customers\": [ {", "\"more\": 1, \"customers\": [ {")
        assertEquals(file, read(later))
        assertEquals(
            koivurinne.source,
            read(contract.replace(Regex("\"customers\": .*"), "\"customers\": [],"))
                .references.projects
                .single()
                .customer,
        )
    }

    @Test
    fun aFileWithAMistakeIsRefusedAsAWhole() {
        fun faults(
            old: String,
            new: String,
        ): List<String> {
            assertTrue(old in contract, old)
            val result = bad(contract.replaceFirst(old, new))
            assertEquals(ReferenceFile.Problem.INVALID, result.problem)
            return result.faults.map { "${it.where} ${it.reason}" }
        }
        assertEquals(listOf("version INVALID"), faults("\"version\": 1", "\"version\": 0"))
        assertEquals(listOf("version INVALID"), faults("\"version\": 1", "\"version\": \"1\""))
        assertEquals(listOf("version MISSING"), faults("\"version\": 1,", ""))
        assertEquals(listOf("exportedAt INVALID"), faults("2027-01-29T12:00:00Z", "yesterday"))
        assertEquals(listOf("app INVALID"), faults("\"app\": \"project-management\"", "\"app\": \"Project Management\""))
        assertEquals(listOf("customers MISSING"), faults("\"customers\"", "\"clients\""))
        assertEquals(listOf("customers 1: id INVALID"), faults("\"id\": \"customer:12\"", "\"id\": \"customer 12\""))
        assertEquals(listOf("customers 1: id INVALID"), faults("\"id\": \"customer:12\"", "\"id\": \"${"x".repeat(81)}\""))
        assertEquals(listOf("customers 1: id INVALID"), faults("\"id\": \"customer:12\"", "\"id\": 12"))
        assertEquals(listOf("customers 1: name MISSING"), faults("Asunto Oy Koivurinne", " "))
        assertEquals(listOf("customers 1: name INVALID"), faults("Asunto Oy Koivurinne", "x".repeat(201)))
        assertEquals(listOf("projects 1: code INVALID"), faults("P-2027-005", "x".repeat(31)))
        assertEquals(
            listOf("projects 1: customer INVALID"),
            faults("\"customer\": { \"app\": \"customer-management\", \"id\": \"customer:12\" }", "\"customer\": 12"),
        )
        assertEquals(
            listOf("projects 1: customer: id MISSING"),
            faults(
                "\"customer\": { \"app\": \"customer-management\", \"id\": \"customer:12\" }",
                "\"customer\": { \"app\": \"customer-management\" }",
            ),
        )
        val customer = "{ \"app\": \"customer-management\", \"id\": \"customer:12\", \"name\": \"Asunto Oy Koivurinne\" }"
        assertEquals(listOf("customers 2: id DUPLICATE"), faults(customer, "$customer, $customer"))

        assertEquals(ReferenceFile.Problem.NEWER, bad(contract.replace("\"version\": 1", "\"version\": 2")).problem)
        assertEquals(ReferenceFile.Problem.DAMAGED, bad(contract.dropLast(5)).problem)
        assertEquals(ReferenceFile.Problem.NOT_REFERENCES, bad("Date,Vehicle").problem)
        assertEquals(ReferenceFile.Problem.NOT_REFERENCES, bad(contract.replace("business-suite/", "other/")).problem)
        val header = """"format":"${ReferenceFile.FORMAT}","version":1,"app":"timesheet","exportedAt":"2027-01-29T12:00:00Z""""
        val empty = """{$header,"customers":[],"projects":[]}"""
        assertEquals(ReferenceFile.Problem.EMPTY, bad(empty).problem)
        val padded = contract + " ".repeat(ReferenceFile.MAX_BYTES - contract.encodeToByteArray().size)
        assertEquals(read(contract), read(padded))
        assertEquals(ReferenceFile.Problem.TOO_LARGE, bad("$padded ").problem)

        fun customers(count: Int) =
            empty.replace("\"customers\":[]", (1..count).joinToString(",", "\"customers\":[", "]") { """{"app":"a","id":"$it","name":"n"}""" })
        assertEquals(ReferenceFile.MAX_RECORDS, read(customers(ReferenceFile.MAX_RECORDS)).references.size)
        assertEquals(ReferenceFile.Problem.INVALID, bad(customers(ReferenceFile.MAX_RECORDS + 1)).problem)
    }

    @Test
    fun importingAgainUpdatesNamesAndRemovesNothing() {
        val store = installation()
        store.save(van)
        store.save(list)
        assertTrue(list.hasTheSameAs(store.references()))
        val recorded = store.save(journey("a").copy(customer = koivurinne, project = clubRoom))

        val file = read(timesheet).references
        val plan = planReferences(store.references(), file)
        assertEquals(0, plan.new.size)
        assertEquals(
            listOf("Koivurinne") to listOf("CLUB"),
            plan.changed.customers.map { it.name } to plan.changed.projects.map { it.reference.code },
        )
        assertEquals(2, plan.same)
        store.save(plan.toWrite)
        assertTrue(store.references().hasTheSameAs(file))
        assertEquals(listOf(recorded), store.journeys(), "the journey keeps the names it was recorded with")
        assertEquals(koivurinne to clubRoom, store.journeys().single().let { it.customer to it.project })

        val other = References(customers = listOf(Reference(SourceId("customer-management", "customer:99"), "Koivurinne")))
        store.save(planReferences(store.references(), other).toWrite)
        assertEquals(3 to 2, store.references().let { it.customers.size to it.projects.size })
        // The same id in another application is another customer.
        assertEquals(
            1,
            planReferences(store.references(), References(listOf(Reference(SourceId("quotation-calculator", "customer:12"), "X")))).new.size,
        )

        store.deleteReferences()
        assertTrue(store.references().isEmpty)
        assertEquals(listOf(recorded), store.journeys())
        store.save(list)
        store.deleteAll()
        assertTrue(store.log().isEmpty)
    }

    @Test
    fun theListHasALimit() {
        val customers = List(Limits.REFERENCES) { Reference(SourceId("a", "$it"), "n") }
        assertFalse(planReferences(References(customers.drop(1)), References(customers.take(1))).tooMany)
        assertFalse(planReferences(References(customers), References(customers.take(1))).tooMany)
        assertTrue(planReferences(References(customers), References(listOf(Reference(SourceId("b", "0"), "n")))).tooMany)
    }

    @Test
    fun choosingAProjectBringsItsCustomer() {
        val numbers = Numbers(Language.EN)
        val today = day("2027-02-19")
        val form = JourneyForm(journey("a"), numbers)
        val project = form.withProject(list.projects[0], list)
        assertEquals(koivurinne to clubRoom, project.customer to project.project)
        assertEquals(clubRoom, project.withCustomer(koivurinne, list).project)
        assertEquals(own to null, project.withCustomer(own, list).let { it.customer to it.project })
        assertEquals(null to clubRoom, project.withCustomer(null, list).let { it.customer to it.project })
        // Internal work has no customer of its own, and a project is taken away without its customer.
        assertEquals(koivurinne to internal, project.withProject(list.projects[1], list).let { it.customer to it.project })
        assertEquals(koivurinne to null, project.withProject(null, list).let { it.customer to it.project })

        val saved = assertNotNull(project.check(numbers, today).value)
        assertEquals(koivurinne to clubRoom, saved.customer to saved.project)
        assertEquals(project, JourneyForm(saved, numbers))
        val private = assertNotNull(project.copy(kind = Kind.PRIVATE).check(numbers, today).value)
        assertNull(private.customer ?: private.project)
    }

    private fun filled(): Store =
        installation().apply {
            save(van)
            save(rate("r", "2027-01-01"))
            save(journey("a").copy(customer = koivurinne, project = clubRoom))
            save(journey("b", "2027-02-02").copy(project = internal))
            save(journey("c", "2027-02-03"))
            save(list)
        }

    @Test
    fun theBackupHasTheListAndTheJourneysTheirNames() {
        val original = filled()
        // The names have changed since the journey.
        original.save(References(listOf(koivurinne.copy(name = "New name"))))
        val log = original.log()
        val file = assertNotNull(Backup(day("2027-02-19"), "0.2.0", log).write())
        val backup = assertIs<Backup.Result.Good>(Backup.read(file)).backup
        assertEquals(emptySet(), backup.unknown)
        assertEquals(log, backup.log)
        for (mode in RestoreMode.entries) {
            val clean = installation()
            clean.restore(planRestore(clean.log(), backup.log, mode))
            assertEquals(log, clean.log(), "$mode")
            assertContentEquals(file, Backup(day("2027-02-19"), "0.2.0", clean.log()).write())
        }

        val other = installation()
        other.save(References(listOf(koivurinne, Reference(SourceId("b", "1"), "Mine")), list.projects.take(1)))
        val plan = planRestore(other.log(), backup.log, RestoreMode.MERGE)
        assertEquals(References(listOf(own), listOf(Project(internal))), plan.add.references)
        assertEquals(1 to 1, plan.same to plan.keptOwn, "the project, and the customer that has another name here")
        other.restore(plan)
        assertEquals(setOf("Asunto Oy Koivurinne", "Lone Oy", "Mine"), other.references().customers.mapTo(HashSet()) { it.name })
        assertEquals(koivurinne, other.journeys().first().customer)
        other.restore(planRestore(other.log(), backup.log, RestoreMode.REPLACE))
        assertEquals(log, other.log())
    }

    @Test
    fun mistakesInTheReferencesOfABackupAreFound() {
        val text = assertNotNull(Backup(day("2027-02-19"), "0.2.0", filled().log()).write()).decodeToString()

        fun faults(
            old: String,
            new: String,
        ): List<String> {
            assertTrue(old in text, old)
            val result = assertIs<Backup.Result.Bad>(Backup.read(text.replaceFirst(old, new).encodeToByteArray()), new)
            return result.faults.map { "${it.where} ${it.reason}" }
        }
        val customer = "\"customer\":{\"app\":\"customer-management\",\"id\":\"customer:12\",\"name\":\"Asunto Oy Koivurinne\"}"
        assertEquals(listOf("journeys 1: customer INVALID"), faults(customer, "\"customer\":5"))
        assertEquals(listOf("journeys 1: customer: id MISSING"), faults(customer, "\"customer\":{\"app\":\"a\",\"name\":\"b\"}"))
        assertEquals(listOf("customers MISSING"), faults("\"customers\":", "\"clients\":"))
        assertEquals(
            listOf("customers 2: id DUPLICATE"),
            faults("timesheet\",\"id\":\"timesheet-customer:3", "customer-management\",\"id\":\"customer:12"),
        )
        assertEquals(
            listOf("journeys 1: customer INVALID", "journeys 1: project INVALID"),
            faults("\"kind\":\"business\"", "\"kind\":\"private\""),
        )
        // A field that a later version adds is told also when it is inside another.
        val later = Backup.read(text.replaceFirst(customer, customer.dropLast(1) + ",\"city\":\"X\"}").encodeToByteArray())
        assertEquals(setOf("journeys.customer.city"), assertIs<Backup.Result.Good>(later).backup.unknown)
    }

    private fun plan(
        text: String,
        log: Log = Log(listOf(van.copy(version = 1))),
    ): ImportPlan {
        val table = assertIs<CsvTable.Result.Good>(CsvTable.read(text.encodeToByteArray())).table
        return CsvImport(table, CsvOptions.of(table), log, day("2027-02-19")).plan()
    }

    @Test
    fun theCsvHasTheColumnsOnlyWhenTheyAreNeeded() {
        val log = filled().log()
        val lines = Csv.export(report(log.journeys, log.rates), log.vehicles, Language.EN).split("\r\n")
        assertTrue(lines[0].endsWith(",Notes,Customer,Customer ID,Project code,Project,Project ID"))
        assertTrue(
            lines[1].endsWith(",,Asunto Oy Koivurinne,customer-management/customer:12,P-2027-005,Club room renovation,project-management/project:5"),
            lines[1],
        )
        assertTrue(lines[2].endsWith(",,,,,Sisäinen työ,timesheet/timesheet-project:7"), lines[2])
        assertTrue(lines[3].endsWith(",,,,,,"), lines[3])
        val without = Csv.export(report(log.journeys.takeLast(1), log.rates), log.vehicles, Language.FI)
        assertTrue(without.lineSequence().first().endsWith(";Muistiinpanot"))
    }

    @Test
    fun customersAndProjectsComeBackFromTheCsvTheSame() {
        val odd = Reference(SourceId("-a", "-1"), "=1+1; \"x\"", "+2")
        val journeys =
            filled().journeys() + journey("d", "2027-02-04").copy(customer = odd.copy(code = ""), project = odd, version = 1)
        for (language in Language.entries) {
            val csv = Csv.export(report(journeys, emptyList()), listOf(van), language)
            val plan = plan(csv)
            assertEquals(emptyList(), plan.faults)
            assertEquals(journeys, plan.journeys.zip(journeys) { new, old -> new.copy(id = old.id) })
            assertEquals(csv, Csv.export(report(plan.journeys, emptyList()), listOf(van), language))
            assertEquals(0, plan.withoutId)
        }
    }

    @Test
    fun aNameIsNotEnoughInACsv() {
        val header = "Date;Vehicle;From;To;Purpose;Type;Km;Customer;Customer ID;Project code;Project;Project ID\n"

        fun row(rest: String) = plan(header + "2027-02-01;Van;Office;Customer;Visit;$rest\n")
        val named = row("business;5;Koivurinne;;CLUB;;")
        assertEquals(1, named.withoutId)
        assertNull(named.journeys.single().let { it.customer ?: it.project })
        val mistakes =
            mapOf(
                "business;5;Koivurinne;customer:12;;;" to "CUSTOMER_ID NOT_AN_ID",
                "business;5;Koivurinne;customer-management/;;;" to "CUSTOMER_ID NOT_AN_ID",
                "business;5;Koivurinne;Customer Management/12;;;" to "CUSTOMER_ID NOT_AN_ID",
                "business;5;;customer-management/customer:12;;;" to "CUSTOMER REQUIRED",
                "business;5;;;;;timesheet/1" to "PROJECT REQUIRED",
                "business;5;;;${"x".repeat(31)};Club;timesheet/1" to "PROJECT_CODE TOO_LONG",
                "business;5;;;;${"x".repeat(201)};timesheet/1" to "PROJECT TOO_LONG",
                "private;5;;;;Club;timesheet/1" to "PROJECT_ID PRIVATE_REFERENCE",
            )
        for ((cells, mistake) in mistakes) assertEquals(listOf(mistake), row(cells).faults.map { "${it.column} ${it.problem}" }, cells)
    }
}
