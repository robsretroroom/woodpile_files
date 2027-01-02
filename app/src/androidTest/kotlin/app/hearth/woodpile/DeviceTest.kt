package app.hearth.woodpile

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.IBinder
import android.os.Parcel
import android.os.ParcelFileDescriptor
import android.system.Os
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.hearth.woodpile.archive.Archives
import app.hearth.woodpile.archive.Pack
import app.hearth.woodpile.files.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.BeforeClass
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.nio.file.Path
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * On a real Android, in the real shared storage and on a real SD card, with the access people give Woodpile. The computer's Java can do
 * things Android's can't, and Android's storages have rules of their own: what passes here works on a device.
 */
@RunWith(AndroidJUnit4::class)
class DeviceTest {
    companion object {
        private val ctx: Context get() = InstrumentationRegistry.getInstrumentation().targetContext
        fun shell(c: String): String = ParcelFileDescriptor.AutoCloseInputStream(InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(c)).use { it.readBytes().decodeToString() }
        fun card(d: AndroidDevice) = d.volumes().firstOrNull { it.card }
        /** File access as in Android's settings, and an SD card when the emulator has none. */
        @JvmStatic @BeforeClass fun allow() {
            shell("settings put secure immersive_mode_confirmations confirmed") // Android's own hint about full screens would take the first presses
            shell("settings put global hide_error_dialogs 1") // "System UI isn't responding" on a slow emulator would stand over Woodpile
            shell("appops set --uid ${ctx.packageName} MANAGE_EXTERNAL_STORAGE allow"); val d = AndroidDevice(ctx)
            for (i in 1..50) { if (d.hasFiles()) break; Thread.sleep(100) }
            if (card(d) == null) { shell("sm set-virtual-disk true"); var disk = ""; for (i in 1..50) { disk = shell("sm list-disks").trim().lines().last().trim(); if (disk.isNotEmpty()) break; Thread.sleep(200) }; shell("sm partition $disk public"); for (i in 1..150) { if (card(d) != null) break; Thread.sleep(200) } }
        }
        /**
         * The checksum of what is in [f]. After a process was killed while it wrote, Android sometimes reports that at the next closing of
         * the file, once, although the file is whole (2 of 600 kills). So a file whose closing fails is read again, and then nothing may fail.
         */
        fun sha(f: File): String { val d = java.security.MessageDigest.getInstance("SHA-256"); val b = ByteArray(1 shl 16); fun read(i: java.io.InputStream): String { while (true) { val n = i.read(b); if (n < 0) break; d.update(b, 0, n) }; return d.digest().joinToString("") { "%02x".format(it) } }
            val i = f.inputStream(); val x = read(i); return try { i.close(); x } catch (e: java.io.IOException) { f.inputStream().use(::read).also { assertEquals("${f.path} reads the same again", x, it) } } }
        /** Path to checksum for everything in [f], with folders. */
        fun tree(f: File) = f.walkTopDown().filter { it != f }.associate { it.relativeTo(f).path to if (it.isDirectory) "folder" else sha(it) }
    }

    /** A test that hangs fails, and says where it stood. */
    @get:org.junit.Rule val timeout: org.junit.rules.Timeout = org.junit.rules.Timeout.builder().withTimeout(200, java.util.concurrent.TimeUnit.SECONDS).withLookingForStuckThread(true).build()
    private val device = AndroidDevice(ctx); private val notes = File(ctx.filesDir, "test-jobs")
    /** Counts what is really written, so a move that quietly copies is noticed. */
    private inner class Counting : Disk() { @Volatile var written = 0L; override fun there(path: Path) = device.there(path.toFile()); override fun wrote(path: Path, bytes: Long) { written += bytes } }
    private val disk = Counting(); private val trash = Trash(disk); private val journal = Journal(notes, disk)
    private val hearth = HearthRules { device.volumes().map { it.root } }; private val mover = Mover({ device.volumes() }, trash, journal, hearth, disk); private val archives = Archives(mover, journal, disk)
    private lateinit var inner: Volume; private lateinit var card: Volume; private lateinit var a: File; private lateinit var b: File

    @Before fun places() {
        assertTrue("file access is allowed", device.hasFiles()); inner = device.volumes().first { !it.card }; card = card(device) ?: throw AssertionError("there is no SD card: ${shell("sm list-volumes all")}")
        notes.deleteRecursively(); a = File(inner.root, "Download/Woodpile test"); b = File(card.root, "Woodpile test"); tidy(); a.mkdirs(); b.mkdirs(); assertTrue("both can be written to", a.isDirectory && b.isDirectory)
    }
    @After fun tidy() { listOf(a, b).forEach { it.deleteRecursively() }; listOf(inner, card).forEach { File(it.root, Trash.FOLDER).deleteRecursively() } }
    private fun file(f: File, size: Int = 1000, seed: Int = f.path.hashCode()) = f.apply { parentFile!!.mkdirs(); writeBytes(kotlin.random.Random(seed).nextBytes(size)) }
    private fun clean() { val l = listOf(a, b).flatMap { r -> r.walkTopDown().filter { Journal.isTemp(it.name) }.toList() }; assertEquals(emptyList<File>(), l); assertEquals("no note is left", emptyList<String>(), notes.list()?.toList().orEmpty()) }
    private fun fine(o: Outcome) = o.also { assertTrue("${o.failures}", it.ok) }
    /** Names people really have, folders in folders, an empty one, and a file of some size. */
    private fun fill(d: File): Map<String, String> { file(File(d, "Grüße aus Wien.txt"), 40); file(File(d, "Bilder/Sommer 🔥/a.png"), 300_000); file(File(d, "Bilder/.still"), 5); File(d, "Bilder/leer").mkdirs(); file(File(d, "big.bin"), 9_000_000); File(d, "Bilder/.still").setLastModified(1_700_000_000_000); return tree(d) }

    @Test fun theStoragesSayHowMuchRoomThereIs() { for (v in listOf(inner, card)) { assertTrue(v.name, disk.free(v.root.toPath()) > 10_000_000); assertTrue(device.total(v) >= device.free(v)); assertEquals(v, mover.volumeOf(File(v.root, "x/y"))) } }

    /** What Android itself says about the apps for a file: never Woodpile, each with a name and an icon, and one that is gone is no crash. */
    @Test fun theAppsForAFile() { val f = file(File(a, "x.txt"), 40); val g = file(File(b, "y.png"), 40)
        for ((l, open) in listOf(listOf(f) to true, listOf(f) to false, listOf(f, g) to false)) { val apps = device.takers(l, open); android.util.Log.i("TestRunner", "TAKERS ${l.size} $open: ${apps.map { it.id }}"); assertTrue(apps.none { it.id.startsWith(ctx.packageName + "/") }); assertEquals(apps.size, apps.map { it.id }.toSet().size)
            for (x in apps) { assertTrue(x.id, x.name.isNotBlank()); val i = x.icon(44); assertNotNull(x.id, i); assertEquals(44, i!!.width) }; assertFalse("gone", device.hand(l, open, app.hearth.woodpile.Taker("gone.app/gone.app.Main", "Gone"))) } }

    @Test fun copies() { val from = File(a, "From"); val want = fill(from)
        for (to in listOf(File(a, "Here"), File(b, "There"))) { to.mkdirs(); fine(mover.copy(from.listFiles()!!.toList(), to)); assertEquals(want, tree(to)); assertEquals(want, tree(from)); assertTrue("the time comes along", kotlin.math.abs(File(to, "Bilder/.still").lastModified() - 1_700_000_000_000) <= 2000) }
        val back = File(a, "Back").apply { mkdirs() }; fine(mover.copy(File(b, "There").listFiles()!!.toList(), back)); assertEquals(want, tree(back)); clean() }

    @Test fun movesOnTheSameStorageByRenamingOnly() { for (r in listOf(a, b)) { val from = File(r, "From"); val want = fill(from); val to = File(r, "To").apply { mkdirs() }; val ino = Os.stat(File(from, "big.bin").path).st_ino; disk.written = 0
        fine(mover.move(from.listFiles()!!.toList(), to)); assertEquals(want, tree(to)); assertEquals(0, from.list()!!.size); assertEquals("nothing is written again", 0L, disk.written); if (r == a) assertEquals("it is the very same file", ino, Os.stat(File(to, "big.bin").path).st_ino) }; clean() }

    @Test fun movesBetweenTheStorages() { val from = File(a, "From"); val want = fill(from); val to = File(b, "To").apply { mkdirs() }; fine(mover.move(from.listFiles()!!.toList(), to)); assertEquals(want, tree(to)); assertEquals(0, from.list()!!.size)
        fine(mover.move(to.listFiles()!!.toList(), from)); assertEquals(want, tree(from)); assertEquals(0, to.list()!!.size); clean() }

    @Test fun replacesKeepsBothAndSkips() { for (r in listOf(a, b)) { val new = file(File(a, "New/x.txt"), 500, 1); val old = file(File(r, "Old/x.txt"), 700, 2); val was = sha(old); val v = if (r == a) inner else card
        fine(mover.copy(listOf(new), old.parentFile!!, ask = { Answer(Choice.KEEP_BOTH) })); assertEquals(setOf("x.txt", "x (2).txt"), old.parentFile!!.list()!!.toSet()); assertEquals(was, sha(old))
        assertEquals(1, mover.copy(listOf(new), old.parentFile!!, ask = { Answer(Choice.SKIP) }).skipped); assertEquals(was, sha(old))
        fine(mover.copy(listOf(new), old.parentFile!!, ask = { Answer(Choice.REPLACE) })); assertEquals(sha(new), sha(old)); assertEquals("the old one lies in the trash", was, sha(trash.list(v).single().file))
        fine(mover.move(listOf(new), old.parentFile!!, ask = { Answer(Choice.REPLACE) })); assertFalse(new.exists()); assertEquals(2, trash.list(v).size); File(v.root, Trash.FOLDER).deleteRecursively() }; clean() }

    @Test fun renamesAlsoOnlyTheCapitals() { for (r in listOf(a, b)) { val f = file(File(r, "readme.txt")); val s = sha(f); val n = mover.rename(f, "README.txt"); assertEquals(listOf("README.txt"), r.list()!!.toList()); assertEquals(s, sha(n))
        file(File(r, "other.txt")); assertThrows(FileTrouble::class.java) { mover.rename(n, "Other.txt") }; assertEquals(s, sha(File(r, "README.txt"))); assertTrue(mover.newFolder(r, "Neu").isDirectory) } }

    @Test fun trashAndBack() { for ((r, v) in listOf(a to inner, b to card)) { val want = fill(r); fine(mover.trash(r.listFiles()!!.toList())); assertEquals(0, r.list()!!.size); assertTrue(File(v.root, "${Trash.FOLDER}/.nomedia").isFile); val l = trash.list(v); assertEquals(3, l.size)
        fine(mover.restore(l)); assertEquals(want, tree(r)); assertEquals(0, trash.list(v).size)
        // the folder is gone and the name is taken
        val f = file(File(r, "Weg/a.txt"), 9); val s = sha(f); fine(mover.trash(listOf(f))); f.parentFile!!.deleteRecursively(); fine(mover.restore(trash.list(v))); assertEquals(s, sha(f)); fine(mover.trash(listOf(f))); file(f, 3, 7); fine(mover.restore(trash.list(v))); assertEquals(s, sha(File(r, "Weg/a (2).txt")))
        fine(mover.trash(listOf(File(r, "Weg")))); fine(mover.empty(trash.list(v))); assertEquals(0, trash.list(v).size) } }

    @Test fun packsAndUnpacks() { val from = File(a, "From"); val want = fill(from); disk.written = 0
        for (r in listOf(a, b)) for ((k, p) in listOf(Pack.ZIP to null, Pack.ZIP to "Schlüssel 🔑", Pack.SEVEN to null, Pack.TAR_GZ to null)) { val to = File(r, "Out").apply { mkdirs() }; val o = fine(archives.pack(from.listFiles()!!.toList(), to, "x" + k.end, k, p)); val f = o.made.single()
            assertEquals(p != null, archives.look(f, null).locked); if (p != null) assertEquals(Why.PASSWORD, archives.unpack(f, to, "No", "wrong").failures.single().why)
            fine(archives.unpack(f, to, "Inside", p)); assertEquals("$k $p", want, tree(File(to, "Inside"))); val here = File(r, "Right here").apply { mkdirs() }; fine(archives.unpack(f, here, null, p)); assertEquals(want, tree(here)); to.deleteRecursively(); here.deleteRecursively() }
        // one more file into it, and the old archive goes into the trash
        val z = archives.pack(listOf(File(from, "big.bin")), a, "y.zip", Pack.ZIP).made.single(); fine(archives.pack(listOf(File(from, "Grüße aus Wien.txt")), a, "y.zip", Pack.ZIP, onto = z)); assertEquals(2, archives.look(z).files); assertEquals(1, trash.list(inner).size); clean() }

    /** Here "A.txt" and "a.txt" really are the same name. */
    @Test fun namesThatDifferOnlyInCapitals() { for (r in listOf(a, b)) { val f = File(r, "case.zip"); java.util.zip.ZipOutputStream(f.outputStream()).use { o -> for (n in listOf("A.txt", "a.txt", "Data/x.txt", "data/X.txt")) { o.putNextEntry(java.util.zip.ZipEntry(n)); o.write(n.toByteArray()); o.closeEntry() } }
        fine(archives.unpack(f, r, "Out")); assertEquals(mapOf("A.txt" to "A.txt", "a (2).txt" to "a.txt", "Data/x.txt" to "Data/x.txt", "Data/X (2).txt" to "data/X.txt"), File(r, "Out").walkTopDown().filter { it.isFile }.associate { it.relativeTo(File(r, "Out")).path to it.readText() }) }; clean() }

    /** The archives of the computer's tests, made by the programs people use, opened by the app's own libraries. */
    @Test fun opensWhatOtherProgramsPacked() { val assets = InstrumentationRegistry.getInstrumentation().context.assets; val all = assets.list("")!!.toList(); val src = File(a, "Archives").apply { mkdirs() }
        fun take(n: String) = File(src, n).also { f -> assets.open(n).use { i -> f.outputStream().use { i.copyTo(it) } } }
        fun one(n: String, p: String?) { val parts = all.filter { it == n || Regex("(part\\d+\\.rar|7z\\.\\d+)$").containsMatchIn(n) && it.substringBefore('.') == n.substringBefore('.') }; assertTrue(n, parts.isNotEmpty()); parts.forEach(::take); val o = fine(archives.unpack(File(src, n), a, "Out", p)); assertTrue(n, o.done >= 4); assertTrue(n, File(a, "Out/random.bin").length() > 0); File(a, "Out").deleteRecursively() }
        for (n in listOf("a.iso", "a.tar", "a.tar.xz", "a.tar.zst", "zip_open.zip", "seven_open.7z", "seven_open_parts.7z.001", "rar5_open.rar", "rar4_open.rar", "rar5_open_parts.part1.rar")) one(n, null)
        for (n in listOf("zip_aes.zip", "zip_old_lock.zip", "seven_p.7z", "seven_hp.7z", "seven_p_parts.7z.001", "rar5_p.rar", "rar5_hp.rar", "rar5_p_parts.part1.rar", "rar4_p.rar", "rar4_hp.rar")) one(n, "test"); clean() }

    @Test fun aStoppedCopyLeavesNothingBehind() { val from = File(a, "From"); val want = fill(from); repeat(12) { file(File(from, "more/$it"), 2_000_000) }; val all = tree(from); val to = File(b, "To").apply { mkdirs() }; val stop = Stopper()
        val o = mover.move(from.listFiles()!!.toList(), to, stop, report = { p -> if (p.bytes > p.bytesTotal / 3) stop.stop() }); assertTrue(o.stopped); clean()
        val there = tree(to); val here = tree(from); for ((k, v) in all) assertTrue("$k is somewhere, whole", here[k] == v || there[k] == v); assertTrue(there.all { (k, v) -> all[k] == v }); assertTrue(want.isNotEmpty()) }

    @Test fun killedAtAnyMomentNothingIsLost() {
        var caught = 0
        for (round in 0..29) { tidy(); a.mkdirs(); b.mkdirs(); notes.deleteRecursively(); val from = File(a, "From"); repeat(5) { file(File(from, "S/d$it/f"), 700_000, it) }; file(File(from, "one"), 900_000, 9); val old = sha(file(File(b, "one"), 800_000, 5)); val was = tree(from)
            val bound = CountDownLatch(1); var binder: IBinder? = null; val c = object : ServiceConnection { override fun onServiceConnected(n: ComponentName?, s: IBinder?) { if (binder == null) { binder = s; bound.countDown() } }; override fun onServiceDisconnected(n: ComponentName?) {} }
            assertTrue(ctx.bindService(Intent(ctx, KillMe::class.java), c, Context.BIND_AUTO_CREATE)); assertTrue(bound.await(20, TimeUnit.SECONDS))
            val d = Parcel.obtain(); val r = Parcel.obtain(); listOf(from.path, b.path, notes.path).forEach(d::writeString); binder!!.transact(1, d, r, 0); val pid = r.readInt(); d.recycle(); r.recycle()
            Thread.sleep(round % 12 * 70L + 20 + round); android.os.Process.killProcess(pid); ctx.unbindService(c); for (i in 1..100) { if (!File("/proc/$pid").exists()) break; Thread.sleep(20) }; Thread.sleep(150)
            val before = tree(b).filterKeys { Journal.PRE !in it }; assertTrue("round $round: no half file under a real name", before.all { (k, v) -> was[k] == v || k == "one" && v == old })
            val left = journal.recover(); if (left.isNotEmpty()) { caught++; assertEquals(listOf("move"), left) }; clean()
            val here = tree(from); val there = tree(b); for ((k, v) in was) assertTrue("round $round: $k is somewhere", here[k] == v || there[k] == v)
            assertTrue("what was to be replaced is there or in the trash", there["one"] == old || trash.list(card).any { sha(it.file) == old }); assertTrue("one is never missing on the card", "one" in there) }
        assertTrue("some of them must have hit the middle of the work, not $caught", caught >= 3)
    }
}
