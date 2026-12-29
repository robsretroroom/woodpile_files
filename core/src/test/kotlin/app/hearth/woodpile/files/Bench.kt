package app.hearth.woodpile.files

import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path

/** Real folders on two real storages: the normal one and one in memory, so moving between them has to copy. */
class Bench(val disk: Disk = Disk(), small: Boolean = false) : AutoCloseable {
    private val a = Files.createTempDirectory("woodpile-a").toFile()
    private val b = (if (small) smallRoot!! else secondRoot).let { Files.createTempDirectory(it.toPath(), "woodpile-b").toFile() }
    val inside = Volume("primary", "This device", File(a, "0").apply { mkdirs() }, false)
    val card = Volume("1234-5678", "SD card", File(b, "card").apply { mkdirs() }, true)
    val notes = File(a, "app/jobs")
    var time = System.currentTimeMillis().coerceAtLeast(Trash.FIRST + 1000)
    val trash = Trash(disk) { time }
    val journal = Journal(notes, disk)
    val hearth = HearthRules { listOf(inside.root, card.root) }
    val mover = Mover({ listOf(inside, card) }, trash, journal, hearth, disk)

    fun file(v: Volume, path: String, bytes: Int = 1000, seed: Int = path.hashCode()): File = File(v.root, path).apply {
        parentFile.mkdirs(); writeBytes(kotlin.random.Random(seed).nextBytes(bytes))
    }
    fun big(v: Volume, path: String, size: Long): File = File(v.root, path).apply {
        parentFile.mkdirs(); java.io.RandomAccessFile(this, "rw").use { it.setLength(size); it.seek(0); it.write("start".toByteArray()); it.seek(size - 3); it.write("end".toByteArray()); it.seek(size / 2); it.write("middle".toByteArray()) }
    }
    fun dir(v: Volume, path: String) = File(v.root, path).apply { mkdirs() }

    override fun close() { a.deleteRecursively(); b.deleteRecursively() }

    companion object {
        val secondRoot: File = File(System.getProperty("woodpile.second") ?: "/dev/shm")
        val smallRoot: File? = System.getProperty("woodpile.small")?.let(::File)
    }
}

/** Path to checksum for everything in [f], with folders, so two trees can be compared. */
fun tree(f: File): Map<String, String> = f.walkTopDown().filter { it != f && it.name != Trash.FOLDER && !it.path.contains("/" + Trash.FOLDER) }.associate {
    it.relativeTo(f).path to if (it.isDirectory) "folder" else sha(it)
}
fun sha(f: File): String = java.security.MessageDigest.getInstance("SHA-256").let { d ->
    val b = ByteArray(1 shl 16); f.inputStream().use { i -> while (true) { val n = i.read(b); if (n < 0) break; d.update(b, 0, n) } }; d.digest().joinToString("") { "%02x".format(it) } }

/** Nothing of Woodpile's own unfinished files lies around. */
fun leftovers(vararg v: Volume) = v.flatMap { x -> x.root.walkTopDown().filter { Journal.isTemp(it.name) }.toList() }

/** Full after [room] bytes were written. */
class FullDisk(var room: Long, private val says: Long = Long.MAX_VALUE) : Disk() {
    override fun wrote(path: Path, bytes: Long) { room -= bytes; if (room < 0) throw IOException("No space left on device") }
    override fun free(dir: Path) = says
}
/** The storage [gone] vanishes after [after] bytes. */
class VanishingDisk(var after: Long) : Disk() {
    lateinit var gone: File; var out = false
    override fun wrote(path: Path, bytes: Long) { after -= bytes; if (after < 0) { out = true; throw IOException("Input/output error") } }
    override fun there(path: Path) = !(out && path.startsWith(gone.toPath()))
    override fun rename(from: Path, to: Path) { if (!there(to) || !there(from)) throw IOException("No such device"); super.rename(from, to) }
}
/** The disk keeps something else than what was written. */
class LyingDisk : Disk() {
    var lie = true
    override fun flush(path: Path) { super.flush(path); if (lie) java.io.RandomAccessFile(path.toFile(), "rw").use { if (it.length() > 10) { it.seek(5); val c = it.read(); it.seek(5); it.write(c xor 1) } } }
}
