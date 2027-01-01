package fi.jspit.mileagetracker.io

import fi.jspit.mileagetracker.domain.Journey
import fi.jspit.mileagetracker.domain.Kind
import fi.jspit.mileagetracker.domain.Reference
import fi.jspit.mileagetracker.domain.SourceId
import kotlinx.datetime.LocalDate
import kotlin.time.Instant

/**
 * The journeys of a period that were made for a customer or a project, for the application that invoices them. The format
 * is agreed in the integration contract of Business Suite, "Journeys for invoices". It has nothing of the vehicle, the
 * odometer, the notes or the compensation, and no private journeys.
 */
data class JourneyFile(
    val from: LocalDate,
    val to: LocalDate,
    val journeys: List<Journey>,
    /** Business journeys that have no customer and no project, so nobody can tell whose invoice they belong to. */
    val leftOut: Int,
) {
    /** How many customers the journeys have. A project without a customer counts as one of its own. */
    val customers: Int = journeys.distinctBy { it.customer?.source ?: it.project?.source }.size

    /** Null when the receiver would refuse the file. */
    fun write(exported: Instant): ByteArray? {
        if (journeys.isEmpty() || journeys.size > MAX_JOURNEYS || journeys.any { !SourceId.ID.matches(it.id) }) return null
        val text =
            buildString {
                append("{\n")
                append("\"format\":").append(written(FORMAT)).append(",\n")
                append("\"version\":").append(VERSION).append(",\n")
                append("\"app\":").append(written(APP)).append(",\n")
                append("\"exportedAt\":").append(written(Instant.fromEpochSeconds(exported.epochSeconds).toString())).append(",\n")
                append("\"from\":").append(written(from.toString())).append(",\n")
                append("\"to\":").append(written(to.toString())).append(",\n")
                append("\"journeys\":[\n")
                append(journeys.joinToString(",\n") { line(it).text })
                append("\n]\n}\n")
            }
        return text.encodeToByteArray().takeIf { it.size <= MAX_BYTES }
    }

    private fun line(journey: Journey) =
        json(
            "id" to journey.id,
            "version" to journey.version,
            "date" to journey.date.toString(),
            "origin" to journey.origin,
            "destination" to journey.destination,
            "purpose" to journey.purpose,
            "meters" to journey.meters,
            "customer" to journey.customer?.let { json(*fields(it)) },
            "project" to journey.project?.let { json(*fields(it), "code" to it.code) },
        )

    private fun fields(reference: Reference) =
        arrayOf<Pair<String, Any?>>("app" to reference.source.app, "id" to reference.source.id, "name" to reference.name)

    companion object {
        const val FORMAT = "business-suite/customer-journeys"
        const val VERSION = 1L
        const val APP = "mileage-tracker"
        const val MAX_JOURNEYS = 5_000
        const val MAX_BYTES = 4 * 1024 * 1024

        fun of(
            from: LocalDate,
            to: LocalDate,
            journeys: List<Journey>,
        ): JourneyFile {
            val (chosen, rest) = journeys.filter { it.kind == Kind.BUSINESS }.partition { it.customer != null || it.project != null }
            return JourneyFile(from, to, chosen, rest.size)
        }
    }
}
