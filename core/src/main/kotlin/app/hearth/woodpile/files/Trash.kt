package app.hearth.woodpile.files

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.nio.file.Files
import java.nio.file.Path

/** One thing in the trash. [origin] is where it was, "" when nobody knows any more. */
data class TrashItem(val id: String, val volume: Volume, val file: File, val origin: String, val at: Long, val bytes: Long, val files: Int, val folder: Boolean) {
    val name get() = file.name
}

/**
 * The trash: a hidden folder at the top of each storage, outside the Hearth folder, so deleting never copies anything and no
 * app finds a deleted game. Each thing lies in a folder of its own, under its own name, with a note beside it saying where it was.
 */
class Trash(private val disk: Disk = Disk(), private val now: () -> Long = System::currentTimeMillis) {
    @Serializable private data class Note(val origin: String, val at: Long, val bytes: Long, val files: Int, val folder: Boolean)

    companion object {
        const val FOLDER = ".woodpile-trash"
        const val DAYS = 30
        const val KEEP = DAYS * 24 * 3600_000L
        /** After a leap of the clock nothing goes for so long. */
        const val WAIT = 7 * 24 * 3600_000L
        /** 1 December 2026: a note from before it was written with a wrong clock. */
        const val FIRST = 1_796_083_200_000L
        private val json = Json { ignoreUnknownKeys = true }
        fun isTrash(f: File) = f.absolutePath.split('/').any { it == FOLDER }
    }

    fun folder(v: Volume) = File(v.root, FOLDER)

    private fun ready(v: Volume): File = folder(v).also { d ->
        if (!d.isDirectory && !d.mkdirs() && !d.isDirectory) throw FileTrouble(if (disk.there(v.root.toPath())) Why.NOT_ALLOWED else Why.GONE, d.path)
        File(d, ".nomedia").let { if (!it.exists()) runCatching { it.createNewFile() } }
    }

    /** Makes a place for [origin] in the trash: the note first, so nothing ever lies there without one. */
    internal fun place(v: Volume, origin: File, size: Size, folder: Boolean): Pair<String, File> {
        val id = now().toString(36) + "-" + java.util.UUID.randomUUID().toString().take(8)
        val d = File(ready(v), id)
        if (!d.mkdir()) throw FileTrouble(whyNoPlace(v), d.path)
        writeSafely(File(folder(v), "$id.json"), json.encodeToString(Note.serializer(), Note(rel(v, origin), now(), size.bytes, size.files, folder)))
        return id to File(d, origin.name)
    }

    private fun whyNoPlace(v: Volume) = if (disk.there(v.root.toPath())) Why.NOT_ALLOWED else Why.GONE
    private fun rel(v: Volume, f: File) = f.absoluteFile.toRelativeString(v.root.absoluteFile)

    internal fun item(v: Volume, id: String, f: File): TrashItem {
        val n = runCatching { json.decodeFromString(Note.serializer(), File(folder(v), "$id.json").readText()) }.getOrNull()
        return if (n != null) TrashItem(id, v, f, if (n.origin.isEmpty()) "" else File(v.root, n.origin).path, n.at, n.bytes, n.files, n.folder)
        else sizeOf(f.toPath()).let { TrashItem(id, v, f, "", File(folder(v), id).lastModified(), it.bytes, it.files, f.isDirectory) }
    }

    internal fun forget(v: Volume, id: String) {
        File(folder(v), "$id.json").delete()
        File(folder(v), id).delete()
    }

    /** What lies in the trash of [v], the newest first. Notes and places with nothing in them are cleared away. */
    fun list(v: Volume): List<TrashItem> {
        val d = folder(v)
        val all = d.listFiles().orEmpty()
        val out = all.filter { it.isDirectory && !Journal.isTemp(it.name) }.mapNotNull { p ->
            val f = p.listFiles()?.firstOrNull()
            // a place made less than a minute ago may be filled this moment
            if (f == null) { if (now() - p.lastModified() > 60_000) forget(v, p.name); null } else item(v, p.name, f)
        }
        val ids = all.filter { it.isDirectory }.map { it.name }.toSet()
        all.filter { it.name.endsWith(".json") && !it.name.startsWith(".") && it.name.removeSuffix(".json") !in ids }.forEach { it.delete() }
        return out.sortedByDescending { it.at }
    }

    /**
     * Deletes for good what has been in the trash for 30 days. A clock that is wrong never empties it: a date before Woodpile
     * existed starts the 30 days again, and one in the future is left alone. When the clock leaps by more than 30 days since
     * [last], forwards or back, or nobody knows when it was looked at last, everything stays for at least 7 more days.
     * [hold] is that day, as the sweep before said it; nothing goes before it.
     */
    fun sweep(volumes: List<Volume>, last: Long, hold: Long = 0): Swept {
        val t = now()
        val until = when {
            last <= 0 || t - last > KEEP || last - t > KEEP -> t + WAIT
            // set by a clock that ran ahead: seven days from today are enough
            else -> minOf(hold, t + WAIT)
        }
        if (t < FIRST) return Swept(0, until)
        var n = 0
        for (v in volumes) for (i in list(v)) {
            if (i.at < FIRST) { runCatching { writeSafely(File(folder(v), "${i.id}.json"), json.encodeToString(Note.serializer(), Note(if (i.origin.isEmpty()) "" else rel(v, File(i.origin)), t, i.bytes, i.files, i.folder))) }; continue }
            if (t < until) continue
            if (t - i.at >= KEEP) runCatching { remove(i); n++ }
        }
        return Swept(n, until)
    }

    /** Gone for good. */
    fun remove(i: TrashItem, each: (Path) -> Unit = {}) {
        deleteTree(i.file.toPath(), each)
        forget(i.volume, i.id)
    }
}

/** What a sweep did: how many went, and before when nothing goes. */
data class Swept(val gone: Int, val hold: Long)

data class Size(val files: Int, val bytes: Long, val folders: Int = 0)

/** Counts what lies in [p], without following links. */
fun sizeOf(p: Path, stop: Stopper? = null): Size {
    var f = 0; var b = 0L; var d = 0
    fun go(x: Path) {
        stop?.check()
        if (x.isFolder()) { d++; runCatching { Files.newDirectoryStream(x).use { s -> s.toList() } }.getOrDefault(emptyList()).forEach(::go) }
        else { f++; b += runCatching { Files.size(x) }.getOrDefault(0L) }
    }
    go(p)
    return Size(f, b, d)
}
