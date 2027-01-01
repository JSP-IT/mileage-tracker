package fi.jspit.mileagetracker.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import fi.jspit.mileagetracker.data.ConflictException
import fi.jspit.mileagetracker.data.RatesOverlapException
import fi.jspit.mileagetracker.data.Store
import fi.jspit.mileagetracker.domain.Checked
import fi.jspit.mileagetracker.domain.Field
import fi.jspit.mileagetracker.domain.Journey
import fi.jspit.mileagetracker.domain.JourneyForm
import fi.jspit.mileagetracker.domain.Language
import fi.jspit.mileagetracker.domain.Log
import fi.jspit.mileagetracker.domain.Problem
import fi.jspit.mileagetracker.domain.Rate
import fi.jspit.mileagetracker.domain.RateForm
import fi.jspit.mileagetracker.domain.ReferencePlan
import fi.jspit.mileagetracker.domain.References
import fi.jspit.mileagetracker.domain.Report
import fi.jspit.mileagetracker.domain.RestoreMode
import fi.jspit.mileagetracker.domain.RestorePlan
import fi.jspit.mileagetracker.domain.UNSAVED
import fi.jspit.mileagetracker.domain.Vehicle
import fi.jspit.mileagetracker.domain.VehicleForm
import fi.jspit.mileagetracker.domain.Warning
import fi.jspit.mileagetracker.domain.planReferences
import fi.jspit.mileagetracker.domain.planRestore
import fi.jspit.mileagetracker.domain.report
import fi.jspit.mileagetracker.domain.warnings
import fi.jspit.mileagetracker.io.Backup
import fi.jspit.mileagetracker.io.Csv
import fi.jspit.mileagetracker.io.CsvImport
import fi.jspit.mileagetracker.io.CsvOptions
import fi.jspit.mileagetracker.io.CsvTable
import fi.jspit.mileagetracker.io.ImportPlan
import fi.jspit.mileagetracker.io.JourneyFile
import fi.jspit.mileagetracker.io.ReferenceFile
import fi.jspit.mileagetracker.text.Numbers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.minus
import kotlinx.datetime.number
import kotlinx.datetime.plus
import kotlinx.datetime.todayIn
import kotlin.time.Clock

enum class Screen { JOURNEYS, VEHICLES, RATES, SETTINGS }

enum class Theme { SYSTEM, LIGHT, DARK }

/** A calendar month or a calendar year. */
data class Period(
    val first: LocalDate,
    val wholeYear: Boolean = false,
) {
    val last: LocalDate get() = first.plus(1, unit).minus(1, DateTimeUnit.DAY)
    val fileName: String get() = if (wholeYear) "${first.year}" else first.toString().take(YEAR_AND_MONTH)
    private val unit get() = if (wholeYear) DateTimeUnit.YEAR else DateTimeUnit.MONTH

    fun move(by: Int): Period = copy(first = first.plus(by, unit))

    companion object {
        private const val YEAR_AND_MONTH = 7

        fun month(date: LocalDate) = Period(LocalDate(date.year, date.month, 1))

        fun year(date: LocalDate) = Period(LocalDate(date.year, 1, 1), wholeYear = true)
    }
}

/** The form that is open, over the screen. */
sealed interface Editor {
    data class OfJourney(
        val form: JourneyForm,
    ) : Editor

    data class OfVehicle(
        val form: VehicleForm,
    ) : Editor

    data class OfRate(
        val form: RateForm,
    ) : Editor

    /** Not a form, but the preview of a backup. */
    data class OfRestore(
        val backup: Backup,
        val inBackup: Summary,
        val onDevice: Summary,
        val plans: Map<RestoreMode, RestorePlan>,
        val mode: RestoreMode?,
    ) : Editor {
        val plan: RestorePlan? get() = plans[mode]

        /** The way has been chosen, and there is something to do. */
        val possible: Boolean get() = plan?.let { it.mode == RestoreMode.REPLACE || !it.add.isEmpty } == true
    }

    /** The preview of a CSV file. */
    data class OfImport(
        val table: CsvTable,
        val options: CsvOptions,
        val plan: ImportPlan,
    ) : Editor

    /** The preview of a file of customers and projects. */
    data class OfReferences(
        val file: ReferenceFile,
        val plan: ReferencePlan,
    ) : Editor
}

/** A question on top of everything. */
sealed interface Question {
    data class SaveJourney(
        val journey: Journey,
        val warnings: List<Warning>,
    ) : Question

    data class ChangeReports(
        val journeys: Int,
        val then: () -> Unit,
    ) : Question

    data class Delete(
        val title: (Strings) -> String,
        val text: ((Strings) -> String)? = null,
        val then: () -> Unit,
    ) : Question

    data class Discard(
        val then: () -> Unit,
    ) : Question

    data class Replace(
        val then: () -> Unit,
    ) : Question

    /** What the file for invoices would have. */
    data class ExportJourneys(
        val file: JourneyFile,
        val then: () -> Unit,
    ) : Question

    /** Not a question, but on top of everything too. */
    data class Notice(
        val title: (Strings) -> String,
        val paragraphs: (Strings) -> List<String>,
    ) : Question
}

/**
 * What the interface shows, and what it can do. The database is used by one task at a time, on [io]; everything else
 * happens on the thread of the interface, which [scope] belongs to.
 */
class AppState(
    private val store: Store,
    val platform: Platform,
    private val scope: CoroutineScope,
    private val io: CoroutineDispatcher,
    val today: () -> LocalDate = { Clock.System.todayIn(TimeZoneContext.System.currentTimeZone()) },
) {
    var ready by mutableStateOf(false)
        private set
    var screen by mutableStateOf(Screen.JOURNEYS)
        private set
    var languageSetting by mutableStateOf<Language?>(null)
        private set
    var theme by mutableStateOf(Theme.SYSTEM)
        private set
    var period by mutableStateOf(Period.month(today()))
        private set
    var vehicles by mutableStateOf(emptyList<Vehicle>())
        private set
    var rates by mutableStateOf(emptyList<Rate>())
        private set
    var report by mutableStateOf(Report(emptyList()))
        private set

    /** The customers and projects that can be chosen for a journey. */
    var references by mutableStateOf(References())
        private set
    var editor by mutableStateOf<Editor?>(null)
        private set
    var question by mutableStateOf<Question?>(null)
        private set

    /** Shown for a moment. */
    var message by mutableStateOf<((Strings) -> String)?>(null)

    /** Set when saving was tried, so that a new form does not begin with errors. */
    var problems by mutableStateOf(emptyMap<Field, Problem>())
        private set

    /** The last odometer reading of each vehicle. */
    var lastReadings by mutableStateOf(emptyMap<String, Long>())
        private set

    /** A restore is being written. */
    var busy by mutableStateOf(false)
        private set

    val language: Language get() = languageSetting ?: platform.systemLanguage
    val strings: Strings get() = Strings.of(language)
    val numbers: Numbers get() = Numbers(language)

    /** The form as it was opened, to notice what would be lost. */
    private var opened: Editor? = null

    val canGoBack: Boolean get() = question != null || editor != null || screen != Screen.JOURNEYS

    init {
        work {
            loadSettings()
            load()
            ready = true
        }
    }

    private suspend fun loadSettings() {
        val saved = withContext(io) { store.setting(LANGUAGE) to store.setting(THEME) }
        languageSetting = Language.entries.find { it.name == saved.first }
        theme = Theme.entries.find { it.name == saved.second } ?: Theme.SYSTEM
    }

    private suspend fun load() {
        val shown = period
        val (vehicles, rates, journeys) = withContext(io) { Triple(store.vehicles(), store.rates(), store.journeys(shown.first, shown.last)) }
        val readings = withContext(io) { vehicles.associate { v -> v.id to store.journeysOf(v.id).mapNotNull { it.odometer?.end }.maxOrNull() } }
        references = withContext(io) { store.references() }
        this.vehicles = vehicles
        this.rates = rates
        lastReadings = readings.mapNotNull { (id, km) -> km?.let { id to it } }.toMap()
        if (shown == period) report = report(journeys, rates)
    }

    /** Runs a task and shows what went wrong, if something did. */
    private fun work(task: suspend () -> Unit) {
        scope.launch {
            try {
                task()
            } catch (e: CancellationException) {
                throw e
            } catch (_: ConflictException) {
                message = { it.conflict }
                load()
            } catch (_: RatesOverlapException) {
                message = { it.ratesOverlap }
            } catch (_: Exception) {
                message = { it.failed }
            }
        }
    }

    fun back() {
        when {
            question != null -> question = null
            editor != null -> leaveEditor()
            else -> screen = Screen.JOURNEYS
        }
    }

    fun open(screen: Screen) = leaveEditor { this.screen = screen }

    /** Closes the form. If something was typed in it, asks first. */
    fun leaveEditor(then: () -> Unit = {}) {
        val leave = {
            closeEditor()
            then()
        }
        if (editor == opened) leave() else question = Question.Discard(leave)
    }

    fun show(period: Period) {
        this.period = period
        work { load() }
    }

    private fun closeEditor() {
        editor = null
        opened = null
        problems = emptyMap()
    }

    fun edit(editor: Editor) {
        problems = emptyMap()
        // An old message would cover the buttons of the form.
        message = null
        opened = editor
        this.editor = editor
    }

    /** A change in the open form. Its errors stay until the next try, except the ones of the fields that changed. */
    fun change(
        editor: Editor,
        vararg fields: Field,
    ) {
        this.editor = editor
        problems = problems - fields.toSet()
    }

    fun newJourney() {
        val vehicle =
            report.rows
                .lastOrNull()
                ?.journey
                ?.vehicleId
                ?.takeIf { id -> vehicles.any { it.id == id && !it.archived } }
        val first = vehicle ?: vehicles.firstOrNull { !it.archived }?.id
        if (first == null) {
            message = { it.firstVehicle }
            return
        }
        edit(Editor.OfJourney(JourneyForm(vehicleId = first, date = numbers.date(today()))))
    }

    private fun <T : Any> checked(checked: Checked<T>): T? {
        problems = checked.problems
        return checked.value
    }

    fun save() {
        when (val open = editor) {
            is Editor.OfJourney -> checked(open.form.check(numbers, today()))?.let(::saveJourney)
            is Editor.OfVehicle -> checked(open.form.check())?.let { vehicle -> store({ it.saved }) { save(vehicle) } }
            is Editor.OfRate -> checked(open.form.check(numbers))?.let(::saveRate)
            is Editor.OfRestore -> restore(open)
            is Editor.OfImport -> import(open.plan)
            is Editor.OfReferences -> store({ it.listChanged }) { save(open.plan.toWrite) }
            null -> Unit
        }
    }

    private fun saveJourney(journey: Journey) =
        work {
            val found = withContext(io) { warnings(journey, store.journeysOf(journey.vehicleId)) }
            if (found.isEmpty()) store({ it.saved }) { save(journey) } else question = Question.SaveJourney(journey, found)
        }

    /** Adding a rate leaves old reports as they were unless it is for old days. Editing one can change them. */
    private fun saveRate(rate: Rate) =
        work {
            val changed =
                journeysThatChange { all ->
                    val rest = all.filter { it.id != rate.id }
                    val open = rest.find { rate.version == UNSAVED && it.vehicleId == rate.vehicleId && it.until == null && it.from < rate.from }
                    rest.map { if (it == open) it.copy(until = rate.from.minus(1, DateTimeUnit.DAY)) else it } + rate
                }
            val save = { store({ it.saved }) { save(rate) } }
            if (changed == 0) save() else question = Question.ChangeReports(changed, save)
        }

    /** How many journeys have a compensation that another set of rates would change. A first one is not a change. */
    private suspend fun journeysThatChange(change: (List<Rate>) -> List<Rate>): Int {
        val (old, all) = withContext(io) { store.rates() to store.vehicles().flatMap { store.journeysOf(it.id) } }
        val before = report(all, old).rows
        val after = report(all, change(old)).rows
        return before.indices.count { before[it].cents != null && before[it].cents != after[it].cents }
    }

    /** Makes a change in the database and shows it. */
    private fun store(
        done: (Strings) -> String,
        change: Store.() -> Unit,
    ) = work {
        withContext(io) { store.change() }
        question = null
        closeEditor()
        message = done
        load()
    }

    fun saveAnyway(journey: Journey) = store({ it.saved }) { save(journey) }

    fun dismiss() {
        question = null
    }

    fun answer(then: () -> Unit) {
        question = null
        then()
    }

    fun askToDelete(journey: JourneyForm) {
        question = Question.Delete({ it.deleteJourney }) { store({ it.deleted }) { deleteJourney(journey.id) } }
    }

    fun askToDelete(vehicle: VehicleForm) {
        question =
            Question.Delete({ it.deleteVehicle }) {
                work {
                    if (withContext(io) { store.deleteVehicle(vehicle.id) }) {
                        closeEditor()
                        message = { it.deleted }
                        load()
                    } else {
                        message = { it.vehicleInUse }
                    }
                }
            }
    }

    fun askToDelete(rate: RateForm) =
        work {
            val changed = journeysThatChange { all -> all.filter { it.id != rate.id } }
            val text: ((Strings) -> String)? = if (changed == 0) null else ({ it.changesReportsText(changed) })
            question = Question.Delete({ it.deleteRate }, text) { store({ it.deleted }) { deleteRate(rate.id) } }
        }

    fun showLicences() =
        work {
            val text = withContext(io) { platform.licences() }
            question = Question.Notice({ it.licences }) { text.trim().split("\n\n") }
        }

    fun askToDeleteAll() {
        question = Question.Delete({ it.deleteAll }, { it.deleteAllText }) { store({ it.deleted }) { deleteAll() } }
    }

    fun choose(language: Language?) {
        languageSetting = language
        work { withContext(io) { store.setSetting(LANGUAGE, language?.name.orEmpty()) } }
    }

    fun choose(theme: Theme) {
        this.theme = theme
        work { withContext(io) { store.setSetting(THEME, theme.name) } }
    }

    fun export() {
        val name = if (language == Language.FI) "matkat" else "journeys"
        val csv = Csv.export(report, vehicles, language).encodeToByteArray()
        work { if (platform.saveFile("$name-${period.fileName}.csv", csv)) message = { it.exported } }
    }

    /** The period has journeys for a customer, or there is a list to choose customers from. */
    val hasCustomerJourneys: Boolean
        get() = !references.isEmpty || report.rows.any { it.journey.customer != null || it.journey.project != null }

    /** Tells what the file would have, and what not, before it is saved. */
    fun exportForInvoices() {
        val file = JourneyFile.of(period.first, period.last, report.rows.map { it.journey })
        if (file.journeys.isEmpty()) {
            message = { it.noCustomerJourneys }
            return
        }
        val name = "${strings.journeysFile}-${period.fileName}.json"
        question =
            Question.ExportJourneys(file) {
                work {
                    val json = file.write(Clock.System.now())
                    when {
                        json == null -> message = { it.failed }
                        platform.saveFile(name, json) -> message = { it.exported }
                    }
                }
            }
    }

    fun backUp() =
        work {
            val file = withContext(io) { backup() }
            if (file == null) {
                message = { it.backupImpossible }
            } else if (platform.saveFile("${strings.backupFile}-${today()}.json", file)) {
                message = { it.exported }
            }
        }

    /** Null if the application could not restore the file: it would only look like a backup. */
    private fun backup(): ByteArray? {
        val settings = Backup.KNOWN_SETTINGS.mapValues { (name, values) -> store.setting(name)?.takeIf { it in values }.orEmpty() }
        val backup = Backup(today(), platform.version, store.log(), settings)
        return backup.write()?.takeIf { Backup.read(it) == Backup.Result.Good(backup) }
    }

    /** Asks for a backup, checks it and shows what is in it. */
    fun openBackup() =
        work {
            when (val result = pick<Backup.Result>(FileType.BACKUP, Backup.MAX_BYTES, Backup.Result.Bad(Backup.Problem.TOO_LARGE), Backup::read)) {
                null -> Unit
                is Backup.Result.Good -> edit(withContext(io) { preview(result.backup, store.log()) })
                is Backup.Result.Bad -> refuse({ it.cannotRestore }, { it.backupProblem(result.problem) }, result.faults)
            }
        }

    /** Asks for a file and reads it. Null when the person cancels, or when the file cannot be opened. */
    private suspend fun <T : Any> pick(
        type: FileType,
        maxBytes: Int,
        tooLarge: T,
        read: (ByteArray) -> T,
    ): T? =
        try {
            platform.openFile(type, maxBytes)?.let { file -> withContext(io) { read(file) } }
        } catch (_: FileTooLargeException) {
            tooLarge
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            message = { it.unreadable }
            null
        }

    private fun refuse(
        title: (Strings) -> String,
        problem: (Strings) -> String,
        faults: List<Backup.Fault>,
    ) {
        question = Question.Notice(title) { s -> listOf(problem(s)) + faults.map { "${it.where}: ${s.backupFault(it.reason)}" } }
    }

    /** Asks for a file of customers and projects, checks it and shows what it would change. */
    fun openReferences() =
        work {
            val tooLarge = ReferenceFile.Result.Bad(ReferenceFile.Problem.TOO_LARGE)
            val result = pick<ReferenceFile.Result>(FileType.REFERENCES, ReferenceFile.MAX_BYTES, tooLarge, ReferenceFile::read)
            val good = (result as? ReferenceFile.Result.Good)?.file
            val plan = good?.let { withContext(io) { planReferences(store.references(), it.references) } }
            when {
                result is ReferenceFile.Result.Bad -> refuse({ it.cannotImport }, { it.listProblem(result.problem) }, result.faults)
                good == null || plan == null -> Unit
                plan.tooMany -> refuse({ it.cannotImport }, { it.listProblem(ReferenceFile.Problem.LIST_FULL) }, emptyList())
                else -> edit(Editor.OfReferences(good, plan))
            }
        }

    fun askToDeleteReferences() {
        question = Question.Delete({ it.removeListQuestion }, { it.removeListText }) { store({ it.deleted }) { deleteReferences() } }
    }

    private fun preview(
        backup: Backup,
        log: Log,
    ) = Editor.OfRestore(
        backup,
        Summary(backup.log),
        Summary(log),
        RestoreMode.entries.associateWith { planRestore(log, backup.log, it) },
        if (log.isEmpty) RestoreMode.REPLACE else null,
    )

    fun choose(mode: RestoreMode) {
        val open = editor as? Editor.OfRestore ?: return
        // Choosing is not typing: leaving the preview loses nothing.
        opened = open.copy(mode = mode)
        editor = opened
    }

    /** Asks once more before the log on the device is deleted. */
    private fun restore(open: Editor.OfRestore) {
        val plan = open.plan ?: return
        val write = {
            busy = true
            work {
                try {
                    // Merging changes nothing that is on the device, so its settings stay too.
                    val settings = if (plan.mode == RestoreMode.REPLACE) open.backup.settings else emptyMap()
                    withContext(io) { store.restore(plan, settings) }
                    closeEditor()
                    message = { it.restored }
                    loadSettings()
                    load()
                } finally {
                    busy = false
                }
            }
        }
        if (plan.mode == RestoreMode.REPLACE && !plan.before.isEmpty) question = Question.Replace(write) else write()
    }

    /** Asks for a CSV file and shows what is in it. */
    fun openCsv() =
        work {
            when (
                val result =
                    pick<CsvTable.Result>(
                        FileType.CSV,
                        CsvTable.MAX_BYTES,
                        CsvTable.Result.Bad(CsvTable.Problem.TOO_LARGE),
                        CsvTable::read,
                    )
            ) {
                null -> Unit
                is CsvTable.Result.Good -> edit(withContext(io) { preview(result.table, CsvOptions.of(result.table), store.log()) })
                is CsvTable.Result.Bad -> refuse({ it.cannotImport }, { it.csvProblem(result.problem) }, emptyList())
            }
        }

    private fun preview(
        table: CsvTable,
        options: CsvOptions,
        log: Log,
    ) = Editor.OfImport(table, options, CsvImport(table, options, log, today()).plan())

    fun change(options: CsvOptions) = previewAgain { preview(it.table, options, it.plan.before) }

    /** Another delimiter makes other columns, so they are looked for again. */
    fun change(delimiter: Char) =
        previewAgain { open ->
            val table = open.table.with(delimiter)
            if (table == null) null else preview(table, CsvOptions.of(table), open.plan.before)
        }

    private fun previewAgain(make: (Editor.OfImport) -> Editor.OfImport?) {
        val open = editor as? Editor.OfImport ?: return
        work {
            val next = withContext(io) { make(open) }
            when {
                // Closed or changed meanwhile
                editor !== open -> Unit
                next == null -> message = { it.csvProblem(CsvTable.Problem.OPEN_QUOTE) }
                else -> {
                    // The file is as it was, so leaving the preview loses nothing.
                    opened = next
                    editor = next
                }
            }
        }
    }

    private fun import(plan: ImportPlan) {
        if (plan.journeys.isEmpty()) return
        busy = true
        work {
            try {
                withContext(io) { store.restore(plan.toWrite()) }
                closeEditor()
                message = { it.imported(plan.journeys.size) }
                screen = Screen.JOURNEYS
                period = Period.month(plan.journeys.maxOf { it.date })
                load()
            } finally {
                busy = false
            }
        }
    }

    /** The mistakes of the file, for correcting them in it. */
    fun saveFaults(plan: ImportPlan) =
        work {
            val s = strings
            val delimiter = if (language == Language.FI) ';' else ','
            val header = listOf(s.row, s.column, s.content, s.mistake)
            val csv = CsvImport.report(header, plan.faults, delimiter, { it.header(language) }, s::problem)
            if (platform.saveFile("${s.mistakesFile}-${today()}.csv", csv.encodeToByteArray())) message = { it.exported }
        }

    fun title(period: Period): String =
        if (period.wholeYear) "${period.first.year}" else "${strings.months[period.first.month.number - 1]} ${period.first.year}"

    private companion object {
        const val LANGUAGE = Backup.LANGUAGE
        const val THEME = Backup.THEME
    }
}
