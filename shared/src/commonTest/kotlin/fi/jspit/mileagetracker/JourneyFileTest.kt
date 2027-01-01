package fi.jspit.mileagetracker

import fi.jspit.mileagetracker.domain.Journey
import fi.jspit.mileagetracker.domain.Kind
import fi.jspit.mileagetracker.domain.Recorded
import fi.jspit.mileagetracker.domain.Reference
import fi.jspit.mileagetracker.domain.SourceId
import fi.jspit.mileagetracker.io.JourneyFile
import fi.jspit.mileagetracker.io.JsonReader
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.time.Instant

class JourneyFileTest {
    private val exported = Instant.parse("2027-02-19T12:00:00.123456Z")
    private val koivurinne = Reference(SourceId("customer-management", "customer:12"), "Asunto Oy Koivurinne")
    private val clubRoom = Reference(SourceId("project-management", "project:5"), "Club room \"A\"", "P-2027-005")
    private val training = Reference(SourceId("project-management", "project:12"), "Site training")

    private fun file(vararg journeys: Journey) = JourneyFile.of(day("2027-02-01"), day("2027-02-28"), journeys.toList())

    private fun visit(id: String) = journey(id).copy(customer = koivurinne)

    /** The same text is the example of docs/data-formats.md and a test of Invoicing. */
    @Test
    fun theFileHasOnlyWhatAnInvoiceNeeds() {
        val secret = visit("c2d4-1").copy(project = clubRoom, notes = "Key under the mat", recorded = Recorded(1_234, 5_500), version = 2)
        val file = file(secret, journey("c2d4-2", date = "2027-02-03", odometer = 1_000L to 1_041L).copy(project = training, version = 1))
        assertEquals(
            """
            {
            "format":"business-suite/customer-journeys",
            "version":1,
            "app":"mileage-tracker",
            "exportedAt":"2027-02-19T12:00:00Z",
            "from":"2027-02-01",
            "to":"2027-02-28",
            "journeys":[
            {"id":"c2d4-1","version":2,"date":"2027-02-01","origin":"Office","destination":"Customer","purpose":"Visit","meters":12500,"customer":{"app":"customer-management","id":"customer:12","name":"Asunto Oy Koivurinne"},"project":{"app":"project-management","id":"project:5","name":"Club room \"A\"","code":"P-2027-005"}},
            {"id":"c2d4-2","version":1,"date":"2027-02-03","origin":"Office","destination":"Customer","purpose":"Visit","meters":41000,"customer":null,"project":{"app":"project-management","id":"project:12","name":"Site training","code":""}}
            ]
            }

            """.trimIndent(),
            file.write(exported)?.decodeToString(),
        )
        assertEquals(2, file.customers)
    }

    @Test
    fun privateJourneysAndThoseOfNobodyAreLeftOut() {
        val file = file(visit("a"), journey("b"), journey("c", kind = Kind.PRIVATE), visit("d"))
        assertEquals(listOf("a", "d"), file.journeys.map { it.id })
        assertEquals(1, file.leftOut)
        assertEquals(1, file.customers)
    }

    @Test
    fun aFileThatWouldBeRefusedIsNotWritten() {
        assertNull(file().write(exported))
        assertNull(file(visit("not an id")).write(exported))
        val many = Array(JourneyFile.MAX_JOURNEYS + 1) { visit("j$it") }
        assertNull(file(*many).write(exported))
        val most = assertNotNull(file(*many.copyOf(JourneyFile.MAX_JOURNEYS).requireNoNulls()).write(exported))
        assertEquals(JourneyFile.MAX_JOURNEYS, ((JsonReader.read(most.decodeToString()) as Map<*, *>)["journeys"] as List<*>).size)
    }
}
