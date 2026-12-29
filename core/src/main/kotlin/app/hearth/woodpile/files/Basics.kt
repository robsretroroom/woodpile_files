package app.hearth.woodpile.files

import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path

/** A storage of the device: the internal one or an SD card. [root] is its topmost folder. */
data class Volume(val id: String, val name: String, val root: File, val card: Boolean)

/** Why something could not be done. The words for it are the screen's business. */
enum class Why {
    /** No room left on the storage. */ FULL,
    /** The storage is gone (the SD card was taken out). */ GONE,
    /** Android or the file system doesn't allow it. */ NOT_ALLOWED,
    /** A folder can't go into itself. */ INTO_ITSELF,
    /** It is there already: moving into the folder it is in. */ SAME_PLACE,
    /** The storage can't hold a file this big (FAT32: 4 GB). */ TOO_BIG,
    /** The storage doesn't take this name. */ NAME,
    /** The original changed while it was copied. */ CHANGED,
    /** The copy is not the same as the original. */ NOT_THE_SAME,
    /** suite.json and the Hearth folder itself stay where they are. */ HEARTH,
    /** It isn't there any more. */ MISSING,
    /** An archive is damaged or cut off. */ DAMAGED,
    /** An archive needs a password, or the one given is wrong. */ PASSWORD,
    /** An archive of a kind that can't be opened with its password. */ LOCKED_KIND,
    /** An archive of a kind, or packed in a way, that libarchive doesn't know. */ KIND,
    /** An archive wants to write outside the folder it is unpacked into. */ OUTSIDE,
    /** A part of an archive in several parts is missing. */ PART,
    /** There are links in the archive, which would get lost when it is written anew. */ LINKS,
    OTHER,
}

class FileTrouble(val why: Why, val path: String, cause: Throwable? = null) : IOException("$why: $path" + (cause?.message?.let { " ($it)" } ?: ""), cause) {
    /** Nothing after it can work either: the whole job ends. */
    val fatal get() = why == Why.FULL || why == Why.GONE
}

/** Thrown inside a job when it was stopped. */
class Stopped : RuntimeException()

/** Lets a job be stopped from outside. */
class Stopper {
    @Volatile var stopped = false
        private set
    fun stop() { stopped = true }
    fun check() { if (stopped) throw Stopped() }
}

/** How far a job is. [bytes] counts writing and comparing half each, so it is full only when the copies have been compared. */
data class Progress(val files: Int, val filesTotal: Int, val bytes: Long, val bytesTotal: Long, val name: String) {
    val share: Float? get() = when {
        bytesTotal > 0 -> (bytes.toDouble() / bytesTotal).toFloat().coerceIn(0f, 1f)
        filesTotal > 0 -> (files.toFloat() / filesTotal).coerceIn(0f, 1f)
        else -> null
    }
}

enum class Choice { KEEP_BOTH, REPLACE, SKIP, STOP }

/** A name that is taken. For two folders [Choice.REPLACE] means: put them together, and ask again for each file in them. */
data class Clash(val there: File, val coming: File, val folders: Boolean, val mayReplace: Boolean, /** So many more marked things have a taken name too. */ val others: Int)

data class Answer(val choice: Choice, val forAll: Boolean = false)

data class Failure(val path: String, val why: Why)

/** What a job did. [made] are the new places of what was marked, for the focus and the message. */
data class Outcome(val done: Int, val skipped: Int, val failures: List<Failure>, val stopped: Boolean, val made: List<File> = emptyList(), val trashed: List<TrashItem> = emptyList()) {
    val ok get() = failures.isEmpty() && !stopped
}

/** The few things the engine asks the disk for. Tests put a disk in here that is full or vanishes. */
open class Disk {
    open fun wrote(path: Path, bytes: Long) {}
    /** Not through Files.getFileStore: on Android that always throws a SecurityException. */
    open fun free(dir: Path): Long = dir.toFile().usableSpace
    /** Whether the storage [path] is on is there. */
    open fun there(path: Path): Boolean = true
    open fun rename(from: Path, to: Path) { Files.move(from, to, java.nio.file.StandardCopyOption.ATOMIC_MOVE) }
    open fun flush(path: Path) { java.nio.channels.FileChannel.open(path, java.nio.file.StandardOpenOption.WRITE).use { it.force(true) } }
}

/** A file or folder is there, also a link that leads nowhere. */
fun Path.isThere(): Boolean = Files.exists(this, NOFOLLOW_LINKS)
fun Path.isFolder(): Boolean = Files.isDirectory(this, NOFOLLOW_LINKS)

/** The folder's change goes to the disk too. Not every file system on Android can do it; then nothing is lost but this. */
fun flushFolder(dir: Path) { runCatching { java.nio.channels.FileChannel.open(dir, java.nio.file.StandardOpenOption.READ).use { it.force(true) } } }

/** Writes a small file so that it is either the old one or the new one, never half of it. */
fun writeSafely(file: File, text: String) {
    val tmp = File(file.parentFile, "." + file.name.take(80) + ".new")
    tmp.outputStream().use { it.write(text.toByteArray()); it.fd.sync() }
    Files.move(tmp.toPath(), file.toPath(), java.nio.file.StandardCopyOption.ATOMIC_MOVE, java.nio.file.StandardCopyOption.REPLACE_EXISTING)
    flushFolder(file.parentFile.toPath())
}

/** What went wrong, from Java's many ways of saying it. */
fun whyOf(e: Throwable, disk: Disk = Disk(), vararg places: Path): Why {
    if (e is FileTrouble) return e.why
    if (places.any { !disk.there(it) }) return Why.GONE
    val m = generateSequence(e) { it.cause }.mapNotNull { it.message }.joinToString(" ").lowercase()
    return when {
        "no space left" in m || "enospc" in m || "quota exceeded" in m || "edquot" in m -> Why.FULL
        "file too large" in m || "efbig" in m -> Why.TOO_BIG
        "transport endpoint" in m || "no such device" in m || "input/output error" in m || "enodev" in m || "enotconn" in m || "stale file" in m -> Why.GONE
        "file name too long" in m || "enametoolong" in m || "invalid argument" in m || "einval" in m || "malformed input" in m || e is java.nio.file.InvalidPathException -> Why.NAME
        e is java.nio.file.NoSuchFileException || e is java.io.FileNotFoundException && "permission" !in m || "no such file" in m -> Why.MISSING
        e is java.nio.file.AccessDeniedException || "permission denied" in m || "not permitted" in m || "read-only" in m || e is SecurityException -> Why.NOT_ALLOWED
        else -> Why.OTHER
    }
}
