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
import fi.jspit.mileagetracker.domain.Problem
import fi.jspit.mileagetracker.domain.Rate
import fi.jspit.mileagetracker.domain.RateForm
import fi.jspit.mileagetracker.domain.Report
import fi.jspit.mileagetracker.domain.UNSAVED
import fi.jspit.mileagetracker.domain.Vehicle
import fi.jspit.mileagetracker.domain.VehicleForm
import fi.jspit.mileagetracker.domain.Warning
import fi.jspit.mileagetracker.domain.report
import fi.jspit.mileagetracker.domain.warnings
import fi.jspit.mileagetracker.io.Csv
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

    /** Not a question, but on top of everything too. */
    data class Licences(
        val text: String,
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

    val language: Language get() = languageSetting ?: platform.systemLanguage
    val strings: Strings get() = Strings.of(language)
    val numbers: Numbers get() = Numbers(language)

    /** The form as it was opened, to notice what would be lost. */
    private var opened: Editor? = null

    val canGoBack: Boolean get() = question != null || editor != null || screen != Screen.JOURNEYS

    init {
        work {
            val saved = withContext(io) { store.setting(LANGUAGE) to store.setting(THEME) }
            languageSetting = Language.entries.find { it.name == saved.first }
            theme = Theme.entries.find { it.name == saved.second } ?: Theme.SYSTEM
            load()
            ready = true
        }
    }

    private suspend fun load() {
        val shown = period
        val (vehicles, rates, journeys) = withContext(io) { Triple(store.vehicles(), store.rates(), store.journeys(shown.first, shown.last)) }
        val readings = withContext(io) { vehicles.associate { v -> v.id to store.journeysOf(v.id).mapNotNull { it.odometer?.end }.maxOrNull() } }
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
            question = Question.Licences(text)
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

    fun title(period: Period): String =
        if (period.wholeYear) "${period.first.year}" else "${strings.months[period.first.month.number - 1]} ${period.first.year}"

    private companion object {
        const val LANGUAGE = "language"
        const val THEME = "theme"
    }
}
