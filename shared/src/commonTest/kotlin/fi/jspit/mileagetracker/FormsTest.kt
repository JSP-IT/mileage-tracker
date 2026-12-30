package fi.jspit.mileagetracker

import fi.jspit.mileagetracker.domain.Field
import fi.jspit.mileagetracker.domain.JourneyForm
import fi.jspit.mileagetracker.domain.Kind
import fi.jspit.mileagetracker.domain.Language
import fi.jspit.mileagetracker.domain.Odometer
import fi.jspit.mileagetracker.domain.Problem
import fi.jspit.mileagetracker.domain.RateForm
import fi.jspit.mileagetracker.domain.Recorded
import fi.jspit.mileagetracker.domain.VehicleForm
import fi.jspit.mileagetracker.text.Numbers
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class FormsTest {
    private val fi = Numbers(Language.FI)
    private val today = day("2027-02-10")
    private val good =
        JourneyForm(
            id = "a",
            vehicleId = "van",
            date = "1.2.2027",
            origin = " Office ",
            destination = "Customer",
            purpose = "Visit",
            distance = "12,5",
        )

    private fun problems(form: JourneyForm) = form.check(fi, today).problems

    @Test
    fun aJourneyIsRead() {
        assertEquals(journey("a"), good.check(fi, today).value)
        assertEquals(good.copy(origin = "Office"), JourneyForm(journey("a"), fi))
    }

    @Test
    fun anImportedCompensationStaysUntilThePersonSaysOtherwise() {
        val imported = journey("a").copy(recorded = Recorded(500, null))
        val form = JourneyForm(imported, fi)
        assertEquals(imported, form.check(fi, today).value)
        assertNull(
            form
                .copy(keepRecorded = false)
                .check(fi, today)
                .value!!
                .recorded,
        )
        assertNull(
            form
                .copy(kind = Kind.PRIVATE)
                .check(fi, today)
                .value!!
                .recorded,
        )
    }

    @Test
    fun theReadingsGiveTheDistance() {
        val checked = good.copy(distance = "", odometerStart = "1 000", odometerEnd = "1 012").check(fi, today).value
        assertEquals(12_000, checked?.meters)
        assertEquals(Odometer(1_000, 1_012), checked?.odometer)
        assertEquals(
            12_500,
            good
                .copy(odometerStart = "1000", odometerEnd = "1012")
                .check(fi, today)
                .value
                ?.meters,
            "what was typed is kept",
        )
    }

    @Test
    fun whatIsMissingOrWrongIsTold() {
        assertEquals(
            mapOf(
                Field.VEHICLE to Problem.REQUIRED,
                Field.DATE to Problem.REQUIRED,
                Field.ORIGIN to Problem.REQUIRED,
                Field.DESTINATION to Problem.REQUIRED,
                Field.PURPOSE to Problem.REQUIRED,
                Field.DISTANCE to Problem.REQUIRED,
            ),
            problems(JourneyForm()),
        )
        assertEquals(mapOf(Field.DATE to Problem.FUTURE), problems(good.copy(date = "11.2.2027")))
        assertEquals(emptyMap(), problems(good.copy(date = "10.2.2027")))
        assertEquals(mapOf(Field.DISTANCE to Problem.OUT_OF_RANGE), problems(good.copy(distance = "0")))
        assertEquals(mapOf(Field.DISTANCE to Problem.OUT_OF_RANGE), problems(good.copy(distance = "10000,001")))
        assertEquals(mapOf(Field.DISTANCE to Problem.NOT_A_NUMBER), problems(good.copy(distance = "far")))
        assertEquals(mapOf(Field.ODOMETER_END to Problem.BOTH_READINGS), problems(good.copy(odometerStart = "100")))
        assertEquals(mapOf(Field.ODOMETER_END to Problem.BEFORE_START), problems(good.copy(odometerStart = "100", odometerEnd = "99")))
        assertEquals(mapOf(Field.ORIGIN to Problem.TOO_LONG), problems(good.copy(origin = "x".repeat(121))))
        assertEquals(
            mapOf(Field.DISTANCE to Problem.OUT_OF_RANGE),
            problems(good.copy(distance = "", odometerStart = "100", odometerEnd = "100")),
        )
    }

    @Test
    fun onlyABusinessJourneyNeedsAPurpose() {
        assertEquals(mapOf(Field.PURPOSE to Problem.REQUIRED), problems(good.copy(purpose = " ")))
        assertEquals(emptyMap(), problems(good.copy(purpose = "", kind = Kind.PRIVATE)))
    }

    @Test
    fun aRateIsRead() {
        val form = RateForm(id = "r", perKm = "0,55", from = "1.1.2027")
        assertEquals(rate("r", "2027-01-01"), form.check(fi).value)
        assertEquals(form, RateForm(rate("r", "2027-01-01"), fi))
        assertEquals(mapOf(Field.UNTIL to Problem.BEFORE_START), form.copy(until = "31.12.2026").check(fi).problems)
        assertEquals(mapOf(Field.PER_KM to Problem.REQUIRED, Field.FROM to Problem.REQUIRED), RateForm().check(fi).problems)
        assertEquals(mapOf(Field.PER_KM to Problem.OUT_OF_RANGE), form.copy(perKm = "0").check(fi).problems)
    }

    @Test
    fun aVehicleNeedsAName() {
        assertNull(VehicleForm(name = " ").check().value)
        assertEquals("ABC-123", VehicleForm(name = "Van", plate = " abc-123 ").check().value?.plate)
    }
}
