package fi.jspit.mileagetracker.desktop

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import fi.jspit.mileagetracker.data.Store
import fi.jspit.mileagetracker.domain.Field
import fi.jspit.mileagetracker.domain.JourneyForm
import fi.jspit.mileagetracker.domain.Kind
import fi.jspit.mileagetracker.domain.Language
import fi.jspit.mileagetracker.domain.RestoreMode
import fi.jspit.mileagetracker.ui.App
import fi.jspit.mileagetracker.ui.AppState
import fi.jspit.mileagetracker.ui.Editor
import fi.jspit.mileagetracker.ui.Screen
import fi.jspit.mileagetracker.ui.Theme
import org.jetbrains.skia.EncodedImageFormat
import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.writeBytes

private class Size(
    val width: Int,
    val height: Int,
    val density: Float,
)

private val window = Size(1100, 800, 1f)
private val phone = Size(824, 1784, 2f)

/** The README pictures: `./gradlew screenshots`. The Finnish ones have the same names in the folder fi. */
fun main(args: Array<String>) {
    val folder = Path.of(args.single())
    pictures(Language.EN, folder)
    pictures(Language.FI, folder.resolve("fi"))
}

private fun pictures(
    language: Language,
    folder: Path,
) {
    folder.createDirectories()

    fun picture(
        name: String,
        size: Size,
        prepare: AppState.(Store, TestPlatform) -> Unit,
    ) {
        val store = memoryStore().apply { fillWithExamples(language) }
        val platform = TestPlatform(language)
        val state = state(store, platform).apply { prepare(store, platform) }
        val scene = ImageComposeScene(size.width, size.height, Density(size.density)) { App(state) }
        // The first frames are for the animations.
        for (frame in 0..9) scene.render(frame * 100_000_000L)
        val image = scene.render(1_000_000_000L).encodeToData(EncodedImageFormat.PNG)!!
        folder.resolve("$name.png").writeBytes(image.bytes)
        scene.close()
        store.close()
    }
    picture("journeys", window) { _, _ -> }
    picture("journeys-dark", window) { _, _ -> choose(Theme.DARK) }
    picture("rates", window) { _, _ -> open(Screen.RATES) }
    picture("journey-phone", phone) { _, _ -> newVisit(language) }
    picture("journeys-phone", phone) { _, _ -> }
    picture("check-phone", phone) { _, _ ->
        newVisit(language)
        save()
    }
    picture("restore-phone", phone) { store, platform ->
        backUp()
        platform.toOpen =
            platform.files.values
                .single()
                .encodeToByteArray()
        // Two of the journeys are only in the backup.
        store
            .journeys()
            .takeLast(2)
            .forEach { store.deleteJourney(it.id) }
        openBackup()
        choose(RestoreMode.MERGE)
    }
}

/** A journey whose first reading leaves out 12 kilometres. */
private fun AppState.newVisit(language: Language) {
    newJourney()
    val form = (editor as Editor.OfJourney).form
    val visit =
        if (language == Language.FI) {
            form.copy(origin = "Toimisto", destination = "Asiakas, Porvoo", purpose = "Huoltokäynti")
        } else {
            form.copy(origin = "Office", destination = "Customer, Swindon", purpose = "Maintenance visit")
        }
    change(Editor.OfJourney(visit.withReadings()), Field.ORIGIN)
}

private fun JourneyForm.withReadings() = copy(kind = Kind.BUSINESS, odometerStart = "48425", odometerEnd = "48476")
