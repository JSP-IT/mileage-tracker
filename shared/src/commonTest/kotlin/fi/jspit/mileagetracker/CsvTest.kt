package fi.jspit.mileagetracker

import fi.jspit.mileagetracker.domain.Kind
import fi.jspit.mileagetracker.domain.Language
import fi.jspit.mileagetracker.domain.report
import fi.jspit.mileagetracker.io.Csv
import kotlin.test.Test
import kotlin.test.assertEquals

class CsvTest {
    private val journeys =
        listOf(
            journey("a", odometer = 1_000L to 1_012L).copy(notes = "Rain; \"heavy\"\nand wind"),
            journey("b", meters = 1_234_500, kind = Kind.PRIVATE, origin = "=1+1").copy(purpose = ""),
        )
    private val report = report(journeys, listOf(rate("r", "2027-01-01")))

    @Test
    fun finnish() =
        assertEquals(
            "\uFEFFPäivä;Ajoneuvo;Rekisteritunnus;Mistä;Minne;Tarkoitus;Laji;Matka km;Mittari alussa;Mittari lopussa;" +
                "Korvaus EUR/km;Korvaus EUR;Muistiinpanot\r\n" +
                "2027-02-01;Van;ABC-123;Office;Customer;Visit;työ;12;1000;1012;0,55;6,60;\"Rain; \"\"heavy\"\"\nand wind\"\r\n" +
                "2027-02-01;Van;ABC-123;'=1+1;Customer;;yksityinen;1234,5;;;;;\r\n",
            Csv.export(report, listOf(van), Language.FI),
        )

    @Test
    fun english() {
        val lines = Csv.export(report, listOf(van), Language.EN).split("\r\n")
        assertEquals("2027-02-01,Van,ABC-123,'=1+1,Customer,,private,1234.5,,,,,", lines[2])
        assertEquals(true, lines[1].startsWith("2027-02-01,Van,ABC-123,Office,Customer,Visit,business,12,1000,1012,0.55,6.60,"))
    }

    @Test
    fun formulasAreMadeHarmless() {
        for (text in listOf("=1", "+1", "-1", "@x", "\tx", " =1")) assertEquals("'$text", Csv.cell(text, ';'), text)
        assertEquals("a=1", Csv.cell("a=1", ';'))
        // The reader takes one apostrophe away, so a text that had one before gets another.
        assertEquals("''=1", Csv.cell("'=1", ';'))
        for (text in listOf("=1", " =1", "'=1", "''=1", "'a'", "it's", "", "'")) assertEquals(text, Csv.unescaped(Csv.cell(text, ';')), text)
    }
}
