package app.hearth.woodpile

import app.hearth.woodpile.files.writeSafely
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File

@Serializable enum class Sort(val words: String) { NEWEST("Newest first"), OLDEST("Oldest first"), NAME("By name"), BIGGEST("Biggest first") }

/** Everything Woodpile remembers. */
@Serializable
data class Settings(
    val theme: String = "Dark", val accent: Int = 0,
    /** "See-through menus": the menus and lists are blurred glass. */
    val seeThrough: Boolean = false,
    val matchHearth: Boolean = false, val hearthButtons: Boolean = false,
    /** The button Android calls B confirms. */
    val confirmIsB: Boolean = false,
    /** The letter printed on the button that confirms, "" while nobody said. */
    val confirmLetter: String = "",
    val controller: Int = 0,
    val sounds: Boolean = true, val soundVolume: Int = 60, val vibration: Boolean = true, val animations: Boolean = true,
    val hidden: Boolean = false, val foldersFirst: Boolean = true, val sort: Sort = Sort.NEWEST,
    /** Folders with an order or a look of their own. */
    val sorts: Map<String, Sort> = emptyMap(), val grids: Map<String, Boolean> = emptyMap(),
    /** The pinned folders; null until the first start has chosen some. */
    val pins: List<String>? = null,
    val background: Boolean = true, val resume: Boolean = true, val subtitleSize: Int = 100,
    val weeklyBackup: Boolean = true, val autoUpdate: Boolean = true, val prerelease: Boolean = false,
    // from here on: what belongs to this device and never goes into a backup
    /** Whether [prerelease] was chosen here. Until then a test version looks for test versions, and a full one doesn't. */
    val prereleaseSet: Boolean = false,
    val setupDone: Boolean = false, val setupStep: Int = 0, /** What was set by hand in the setup that is running: "match", "layout", "confirm". */ val setupByHand: List<String> = emptyList(), val tourDone: Boolean = false,
    val lastFolder: String = "", val lastSweep: Long = 0, /** After a leap of the clock nothing leaves the trash before this. */ val trashHold: Long = 0, val lastBackup: Long = 0, val lastPrint: String = "",
    val lastCheck: Long = 0, val toldVersion: String = "", /** When "Install apps" was asked for because of an update: it goes on once Android allows it. */ val updateWaits: Long = 0, val hearthFolder: String = "",
    /** "See-through menus" as Hearth has it: 0 or 1, -1 while it doesn't say. */ val hearthSeeThrough: Int = -1, /** The app that "Share" opened last, and "Open with" for each type of file. */ val lastShare: String = "", val lastOpen: Map<String, String> = emptyMap(),
    val hearthTheme: String = "", val hearthAccent: String = "", val hearthConfirm: String = "", val hearthLetter: String = "", val hearthVolume: Int = -1,
    /** Where videos were stopped, in milliseconds. The newest last. */
    val places: Map<String, Long> = emptyMap(),
    val unfinished: List<String> = emptyList(),
) {
    companion object {
        /** What a backup leaves out. A test fails when a new setting is in neither. */
        val DEVICE = setOf("confirmLetter", "prereleaseSet", "setupDone", "setupStep", "setupByHand", "tourDone", "lastFolder", "lastSweep", "trashHold", "lastBackup", "lastPrint", "lastCheck", "toldVersion", "updateWaits", "hearthFolder", "hearthSeeThrough", "lastShare", "lastOpen",
            "hearthTheme", "hearthAccent", "hearthConfirm", "hearthLetter", "hearthVolume", "places", "unfinished")
        val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; prettyPrint = false }
    }
}

/** The settings on the disk: one writer, never a half file, and the last good one beside it. */
class Store(private val dir: File) {
    private val file = File(dir, "settings.json"); private val spare = File(dir, "settings.old.json")
    private fun read(f: File) = runCatching { Settings.json.decodeFromString(Settings.serializer(), f.readText()) }.getOrNull()
    fun load(): Settings = read(file) ?: read(spare) ?: Settings()
    @Synchronized fun save(s: Settings) {
        dir.mkdirs(); if (read(file) != null) runCatching { file.copyTo(spare, overwrite = true) }
        writeSafely(file, Settings.json.encodeToString(Settings.serializer(), s))
    }
}
