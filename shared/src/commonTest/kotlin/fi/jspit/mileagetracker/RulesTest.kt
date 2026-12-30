package fi.jspit.mileagetracker

import fi.jspit.mileagetracker.domain.Kind
import fi.jspit.mileagetracker.domain.Recorded
import fi.jspit.mileagetracker.domain.Warning
import fi.jspit.mileagetracker.domain.compensation
import fi.jspit.mileagetracker.domain.rateFor
import fi.jspit.mileagetracker.domain.report
import fi.jspit.mileagetracker.domain.warnings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class RulesTest {
    @Test
    fun compensationIsRoundedHalfUpToCents() {
        assertEquals(550, compensation(10_000, 5500))
        assertEquals(688, compensation(12_500, 5500), "6.875 €")
        assertEquals(687, compensation(12_499, 5500), "6.87445 €")
        assertEquals(1, compensation(10, 5000), "exactly half a cent")
        assertEquals(0, compensation(9, 5000))
        assertEquals(100_000_000, compensation(10_000_000, 1_000_000), "the largest of both fits")
    }

    @Test
    fun aTotalIsTheSumOfRoundedRows() {
        val rows = report(List(3) { journey("$it", meters = 1_010) }, listOf(rate("r", "2027-01-01", perKm = 5500)))
        assertEquals(56, compensation(1_010, 5500))
        assertEquals(168, rows.cents, "and not 167, which the whole distance would give")
        assertEquals(167, compensation(3_030, 5500))
    }

    @Test
    fun theRateIsTheOneInForceOnTheDay() {
        val rates = listOf(rate("old", "2026-01-01", "2026-12-31", 5700), rate("new", "2027-01-01"))
        assertEquals("old", rateFor(journey("a", "2026-12-31"), rates)?.id)
        assertEquals("new", rateFor(journey("a", "2027-01-01"), rates)?.id)
        assertNull(rateFor(journey("a", "2025-12-31"), rates))
    }

    @Test
    fun aVehiclesOwnRateComesFirst() {
        val rates = listOf(rate("common", "2027-01-01"), rate("bike", "2027-02-01", "2027-02-28", 4200, vehicleId = "bike"))
        assertEquals("bike", rateFor(journey("a", vehicleId = "bike"), rates)?.id)
        assertEquals("common", rateFor(journey("a", "2027-03-01", vehicleId = "bike"), rates)?.id)
        assertEquals("common", rateFor(journey("a"), rates)?.id)
    }

    @Test
    fun aReportKeepsPrivateKilometresApartAndCountsWhatHasNoRate() {
        val result =
            report(
                listOf(journey("a"), journey("b", meters = 4_000, kind = Kind.PRIVATE), journey("c", "2026-06-01", meters = 1_000)),
                listOf(rate("r", "2027-01-01")),
            )
        assertEquals(13_500, result.businessMeters)
        assertEquals(4_000, result.privateMeters)
        assertEquals(688, result.cents)
        assertEquals(1, result.withoutRate)
        assertNull(result.rows[1].cents)
    }

    @Test
    fun anImportedCompensationIsNotCountedAgain() {
        val imported = journey("a", meters = 10_000).copy(recorded = Recorded(570, 5700))
        val row = report(listOf(imported), listOf(rate("r", "2027-01-01"))).rows.single()
        assertEquals(570L to 5700L, row.cents to row.perKm)
        assertEquals(0, report(listOf(imported.copy(recorded = Recorded(570, null))), emptyList()).withoutRate)
        assertEquals(emptyList(), warnings(imported, emptyList()))
        assertEquals(listOf<Warning>(Warning.RecordedDiffers(570, 1140)), warnings(imported.copy(meters = 20_000), emptyList()))
    }

    @Test
    fun theSameDriveTwiceIsNoticed() {
        val first = journey("a")
        assertEquals(listOf<Warning>(Warning.Duplicate(first)), warnings(journey("b", origin = " office ", destination = "CUSTOMER"), listOf(first)))
        assertEquals(emptyList(), warnings(first.copy(notes = "edited"), listOf(first)), "not a duplicate of itself")
        assertEquals(emptyList(), warnings(journey("b", origin = "Customer", destination = "Office"), listOf(first)), "the way back")
        assertEquals(emptyList(), warnings(journey("b", date = "2027-02-02"), listOf(first)))
        assertEquals(emptyList(), warnings(journey("b", vehicleId = "bike"), listOf(first)))
    }

    @Test
    fun theSameReadingsAreTheSameDriveAndOtherReadingsAreNot() {
        val first = journey("a", odometer = 1_000L to 1_012L)
        assertEquals(listOf<Warning>(Warning.Duplicate(first)), warnings(journey("b", odometer = 1_000L to 1_012L, origin = "Home"), listOf(first)))
        assertEquals(emptyList(), warnings(journey("b", odometer = 1_012L to 1_024L), listOf(first)), "twice the same way on one day")
    }

    @Test
    fun gapsAndOverlapsOfTheOdometerAreToldOnBothSides() {
        val before = journey("a", "2027-02-01", 1_000L to 1_050L)
        val after = journey("c", "2027-02-03", 1_100L to 1_150L)
        val others = listOf(after, before, journey("no readings", "2027-02-02", meters = 7_000))
        assertEquals(emptyList(), warnings(journey("b", "2027-02-02", 1_050L to 1_100L), others))
        assertEquals(
            listOf(Warning.Gap(10, before), Warning.Overlap(5, after)),
            warnings(journey("b", "2027-02-02", 1_060L to 1_105L), others),
        )
        assertEquals(listOf<Warning>(Warning.Gap(20, after)), warnings(journey("d", "2027-02-04", 1_170L to 1_180L), others))
    }

    @Test
    fun theDistanceMayDifferFromTheOdometerByItsRounding() {
        assertEquals(emptyList(), warnings(journey("a", odometer = 100L to 112L, meters = 12_900), emptyList()))
        assertEquals(
            listOf<Warning>(Warning.DistanceDiffers(13_100, 12_000)),
            warnings(journey("a", odometer = 100L to 112L, meters = 13_100), emptyList()),
        )
    }
}
