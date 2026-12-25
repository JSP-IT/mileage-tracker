package fi.jspit.mileagetracker.desktop

import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals

class DataFolderTest {
    private val home = Path.of("/home/me")

    private fun folder(
        system: String,
        vararg environment: Pair<String, String>,
    ) = dataFolder(mapOf(*environment), system, home)

    @Test
    fun eachSystemHasItsOwnPlace() {
        assertEquals(home.resolve(".local/share/mileage-tracker"), folder("Linux"))
        assertEquals(Path.of("/data/mileage-tracker"), folder("Linux", "XDG_DATA_HOME" to "/data"))
        assertEquals(home.resolve("Library/Application Support/JSP-MileageTracker"), folder("Mac OS X"))
        assertEquals(home.resolve("AppData/Local/JSP-MileageTracker"), folder("Windows 11"))
        assertEquals(Path.of("/local/JSP-MileageTracker"), folder("Windows 11", "LOCALAPPDATA" to "/local"))
    }

    @Test
    fun aFolderCanBeChosen() {
        assertEquals(Path.of("/safe"), folder("Linux", "MILEAGE_TRACKER_DATA" to "/safe", "XDG_DATA_HOME" to "/data"))
        assertEquals(home.resolve(".local/share/mileage-tracker"), folder("Linux", "MILEAGE_TRACKER_DATA" to " "))
    }
}
