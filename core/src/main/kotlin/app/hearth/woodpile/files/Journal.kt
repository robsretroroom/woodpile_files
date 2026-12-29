package app.hearth.woodpile.files

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.nio.file.Files
import java.nio.file.Path

/**
 * What is being written right now, kept in the app's own folder. When the app is killed halfway, the next start finds the
 * note, clears away Woodpile's own unfinished files and says what was not finished. Only names Woodpile gave itself are ever cleared.
 */
class Journal(private val dir: File, private val disk: Disk = Disk()) {
    @Serializable data class Note(val what: String, val temps: List<String> = emptyList(), val asides: List<Aside> = emptyList())
    /** A file that went into the trash to make room for its replacement, until that one is there. */
    @Serializable data class Aside(val trashed: String, val back: String)

    companion object {
        const val PRE = ".woodpile-"
        const val POST = ".part"
        fun isTemp(name: String) = name.startsWith(PRE) && name.endsWith(POST)
        private val json = Json { ignoreUnknownKeys = true }
        private val count = java.util.concurrent.atomic.AtomicInteger()
    }

    inner class Entry(what: String) {
        private val file = File(dir, "job-${System.currentTimeMillis()}-${count.incrementAndGet()}.json")
        private var note = Note(what)
        init { dir.mkdirs(); save() }
        private fun save() = writeSafely(file, json.encodeToString(Note.serializer(), note))
        /** A new unfinished file or folder in [folder]: noted first, made afterwards. */
        fun temp(folder: Path): Path {
            val p = folder.resolve(PRE + java.util.UUID.randomUUID().toString().take(13) + POST)
            note = note.copy(temps = note.temps + p.toString()); save(); return p
        }
        fun aside(a: Aside) { note = note.copy(asides = note.asides + a); save() }
        fun asideDone(a: Aside) { note = note.copy(asides = note.asides - a); save() }
        fun done() { file.delete() }
    }

    fun begin(what: String) = Entry(what)

    /** At the start of the app. Returns what was not finished. A note about a card that is out waits for the card. */
    fun recover(): List<String> {
        val out = mutableListOf<String>()
        // killed while a note was being written: the note before it still counts, and the half new one goes
        dir.listFiles { f -> f.name.startsWith(".job-") && f.name.endsWith(".new") }.orEmpty().forEach { it.delete() }
        dir.listFiles { f -> f.name.startsWith("job-") && f.name.endsWith(".json") }.orEmpty().sorted().forEach { f ->
            val n = runCatching { json.decodeFromString(Note.serializer(), f.readText()) }.getOrNull()
            if (n == null) { f.delete(); return@forEach }
            val paths = n.temps.map { File(it).toPath() }
            if ((paths + n.asides.map { File(it.back).toPath() }).any { !disk.there(it) }) return@forEach
            paths.filter { isTemp(it.fileName.toString()) && it.isThere() }.forEach { p -> runCatching { deleteTree(p) } }
            // the old file goes back when its replacement never came
            n.asides.forEach { a -> runCatching {
                val from = File(a.trashed).toPath(); val to = File(a.back).toPath()
                if (from.isThere() && !to.isThere()) disk.rename(from, to)
            } }
            out += n.what; f.delete()
        }
        return out
    }
}

/** Deletes [p] and everything in it, without following links. */
fun deleteTree(p: Path, each: (Path) -> Unit = {}) {
    if (p.isFolder()) Files.newDirectoryStream(p).use { s -> s.toList() }.forEach { deleteTree(it, each) }
    each(p)
    Files.deleteIfExists(p)
}
