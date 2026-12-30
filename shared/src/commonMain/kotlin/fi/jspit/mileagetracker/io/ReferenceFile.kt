package fi.jspit.mileagetracker.io

import fi.jspit.mileagetracker.domain.Limits
import fi.jspit.mileagetracker.domain.Project
import fi.jspit.mileagetracker.domain.Reference
import fi.jspit.mileagetracker.domain.References
import fi.jspit.mileagetracker.domain.SourceId
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

/**
 * Customers and projects that a person has exported from another application of Business Suite. The format is agreed in
 * the integration contract of the suite, "Project reference file".
 */
data class ReferenceFile(
    /** The application that made the file, such as "timesheet". */
    val app: String,
    val exported: LocalDate,
    val references: References,
) {
    /** Why a file is not read. */
    enum class Problem { TOO_LARGE, NOT_REFERENCES, NEWER, DAMAGED, INVALID, EMPTY, LIST_FULL }

    sealed interface Result {
        data class Good(
            val file: ReferenceFile,
        ) : Result

        data class Bad(
            val problem: Problem,
            val faults: List<Backup.Fault> = emptyList(),
        ) : Result
    }

    companion object {
        const val FORMAT = "business-suite/project-references"
        const val VERSION = 1L
        const val MAX_BYTES = 2 * 1024 * 1024
        const val MAX_RECORDS = 5_000

        /** Reads and checks the whole file. One mistake is enough to refuse it, and fields that are not known are ignored. */
        fun read(file: ByteArray): Result {
            if (file.size > MAX_BYTES) return Result.Bad(Problem.TOO_LARGE)
            val json = JsonFile.read(file, FORMAT)
            val root = json.root ?: return Result.Bad(if (json.damaged) Problem.DAMAGED else Problem.NOT_REFERENCES)
            if (json.version != null && json.version > VERSION) return Result.Bad(Problem.NEWER)

            val records = JsonRecords()
            val fields = records.Fields(root)
            fields.number("version", VERSION..VERSION)
            val app = fields.word("app", SourceId.APP)
            val exported = Instant.parseOrNull(fields.text("exportedAt", JsonRecords.MAX_WORD))
            if (exported == null && records.faults.none { it.where == "exportedAt" }) fields.fault("exportedAt", Backup.Reason.INVALID)
            val customers = fields.records("customers", MAX_RECORDS) { Reference(it.source(), it.text("name", Limits.REFERENCE).trim()) }
            val projects = fields.records("projects", MAX_RECORDS, ::project)
            records.unique("customers", customers.map { it.source })
            records.unique("projects", projects.map { it.reference.source })

            if (records.faults.isNotEmpty() || exported == null) return Result.Bad(Problem.INVALID, records.faults)
            val references = References(customers, projects)
            if (references.isEmpty) return Result.Bad(Problem.EMPTY)
            return Result.Good(ReferenceFile(app, exported.toLocalDateTime(TimeZone.UTC).date, references))
        }

        /** A project is the same in a backup. */
        internal fun project(fields: JsonRecords.Fields) =
            Project(
                Reference(
                    fields.source(),
                    fields.text("name", Limits.REFERENCE).trim(),
                    fields.text("code", Limits.CODE, required = false).trim(),
                ),
                fields.obj("customer")?.source(),
            )
    }
}
