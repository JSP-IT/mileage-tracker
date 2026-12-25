package fi.jspit.mileagetracker

import fi.jspit.mileagetracker.domain.Language
import fi.jspit.mileagetracker.text.Numbers
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class NumbersTest {
    private val fi = Numbers(Language.FI)
    private val en = Numbers(Language.EN)

    @Test
    fun readsWhatPeopleWrite() {
        assertEquals(12_500, fi.parse("12,5", 3))
        assertEquals(12_500, fi.parse(" 12.5 ", 3), "the keyboard of a phone may have only a point")
        assertEquals(1_234_000, fi.parse("1 234", 3))
        assertEquals(1_234, fi.parse("1,234", 3))
        assertEquals(5_500, en.parse("0.55", 4))
        assertEquals(12, en.parse("12.0", 0))
    }

    @Test
    fun refusesWhatItWouldHaveToGuess() {
        assertNull(fi.parse("1.234", 3))
        assertNull(en.parse("1,234", 3))
        for (text in listOf("", "-5", "+5", "1e3", "12,", ",5", "1,2,3", "12 km", "0,12345", "1234567890", "١٢")) assertNull(fi.parse(text, 3), text)
        assertNull(fi.parse("12,5", 0))
    }

    @Test
    fun writesNumbers() {
        assertEquals("1\u00A0234,5 km", fi.km(1_234_500))
        assertEquals("1,234.5 km", en.km(1_234_500))
        assertEquals("0,001 km", fi.km(1))
        assertEquals("6,88 €", fi.euros(688))
        assertEquals("0.05 €", en.euros(5))
        assertEquals("0,55 €/km", fi.perKm(5_500))
        assertEquals("0,5525 €/km", fi.perKm(5_525))
        assertEquals("123\u00A0456 km", fi.wholeKm(123_456))
    }

    @Test
    fun whatIsWrittenIsReadBack() {
        for (value in listOf(1L, 10, 999, 1_000, 1_001, 1_234, 12_500, 9_999_999)) {
            for (numbers in listOf(fi, en)) assertEquals(value, numbers.parse(numbers.format(value, 3, grouped = false), 3), "$value")
        }
    }

    @Test
    fun readsAndWritesDates() {
        val date = day("2027-02-01")
        assertEquals("1.2.2027", fi.date(date))
        assertEquals("01/02/2027", en.date(date))
        for (text in listOf("1.2.2027", "01.02.2027", "1/2/2027", "2027-02-01")) assertEquals(date, fi.parseDate(text), text)
        for (text in listOf("", "30.2.2027", "1.13.2027", "1.2.27", "1.2.0027", "tomorrow")) assertNull(fi.parseDate(text), text)
    }
}
