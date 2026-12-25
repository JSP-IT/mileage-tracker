package fi.jspit.mileagetracker.desktop

import java.nio.file.Path
import java.nio.file.attribute.PosixFilePermissions
import kotlin.io.path.createDirectories
import kotlin.io.path.fileStore
import kotlin.io.path.setPosixFilePermissions

/** The person's own data folder of each operating system, or the one that MILEAGE_TRACKER_DATA names. */
internal fun dataFolder(
    environment: Map<String, String>,
    system: String,
    home: Path,
): Path {
    fun set(name: String) = environment[name]?.takeIf { it.isNotBlank() }?.let(Path::of)
    set("MILEAGE_TRACKER_DATA")?.let { return it }
    val name = system.lowercase()
    return when {
        "win" in name && "darwin" !in name -> (set("LOCALAPPDATA") ?: home.resolve("AppData/Local")).resolve("JSP-MileageTracker")
        "mac" in name -> home.resolve("Library/Application Support/JSP-MileageTracker")
        else -> (set("XDG_DATA_HOME") ?: home.resolve(".local/share")).resolve("mileage-tracker")
    }
}

/** The journeys tell where a person has been, so other users of the computer cannot open the folder. */
internal fun databaseFile(): Path {
    val folder = dataFolder(System.getenv(), System.getProperty("os.name"), Path.of(System.getProperty("user.home"))).createDirectories()
    if (folder.fileStore().supportsFileAttributeView("posix")) folder.setPosixFilePermissions(PosixFilePermissions.fromString("rwx------"))
    return folder.resolve("mileage.db")
}
