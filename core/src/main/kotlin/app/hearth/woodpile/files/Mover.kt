package app.hearth.woodpile.files

import java.io.File
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import java.nio.file.StandardOpenOption.CREATE_NEW
import java.nio.file.StandardOpenOption.READ
import java.nio.file.StandardOpenOption.WRITE
import java.nio.file.attribute.BasicFileAttributes
import java.nio.file.attribute.FileTime
import java.util.concurrent.Executors
import java.util.zip.Adler32
import java.util.zip.CRC32

/**
 * Copies, moves, deletes and restores. No file is ever lost, whatever goes wrong in between:
 * a copy is written under a name of Woodpile's own, flushed to the disk, read again and compared, and only then gets its real
 * name; the original of a move goes only after that; what is replaced goes into the trash first.
 */
class Mover(
    private val volumes: () -> List<Volume>, private val trash: Trash, private val journal: Journal, private val hearth: HearthRules,
    private val disk: Disk = Disk(),
) {
    fun volumeOf(f: File): Volume? = f.absoluteFile.normalize().path.let { p -> volumes().filter { v -> (p + "/").startsWith(v.root.absolutePath + "/") }.maxByOrNull { it.root.path.length } }

    /** [ask] is called when a name is taken and waits for the person. [report] is called often, from the job's own thread. */
    fun copy(what: List<File>, to: File, stop: Stopper = Stopper(), ask: (Clash) -> Answer = { Answer(Choice.KEEP_BOTH) }, report: (Progress) -> Unit = {}): Outcome =
        Job("copy", what, to.toPath(), false, stop, ask, report).run()

    fun move(what: List<File>, to: File, stop: Stopper = Stopper(), ask: (Clash) -> Answer = { Answer(Choice.KEEP_BOTH) }, report: (Progress) -> Unit = {}): Outcome =
        Job("move", what, to.toPath(), true, stop, ask, report).run()

    /** Gives [f] the name [name]. A taken name is refused, unless only capitals change. */
    fun rename(f: File, name: String): File {
        if (hearth.fixed(f)) throw FileTrouble(Why.HEARTH, f.path)
        if (Names.wrong(name) != null) throw FileTrouble(Why.NAME, name)
        val from = f.toPath(); val to = File(f.parentFile, name).toPath()
        if (f.name == name) return f
        if (!from.isThere()) throw FileTrouble(if (disk.there(from)) Why.MISSING else Why.GONE, f.path)
        if (to.isThere() && !(f.name.equals(name, true) && runCatching { Files.isSameFile(from, to) }.getOrDefault(false))) throw FileTrouble(Why.SAME_PLACE, to.toString())
        try { if (to.isThere()) capitals(from, to) else disk.rename(from, to) } catch (e: Exception) { throw FileTrouble(whyOf(e, disk, from), f.path, e) }
        return to.toFile()
    }

    /**
     * Only capitals change: to Android's storages both names are the same, and a plain rename does nothing at all. So it takes a step
     * in between, under a name people can see, and the journal gives the old name back when the app is killed right then.
     */
    private fun capitals(from: Path, to: Path) {
        val dir = from.parent; val between = dir.resolve(Names.free(dir, from.fileName.toString() + " (renaming)", true))
        val note = journal.begin("rename"); val a = Journal.Aside(between.toString(), from.toString()); note.aside(a)
        disk.rename(from, between)
        try { disk.rename(between, to) } catch (e: Exception) { runCatching { disk.rename(between, from) }.onSuccess { note.done() }; throw e }
        note.done(); flushFolder(dir)
    }

    fun newFolder(dir: File, name: String): File {
        if (Names.wrong(name) != null) throw FileTrouble(Why.NAME, name)
        val d = File(dir, name)
        if (d.toPath().isThere()) throw FileTrouble(Why.SAME_PLACE, d.path)
        try { Files.createDirectory(d.toPath()) } catch (e: Exception) { throw FileTrouble(whyOf(e, disk, dir.toPath()), d.path, e) }
        return d
    }

    /** Into the trash of the storage it is on. */
    fun trash(what: List<File>, stop: Stopper = Stopper(), report: (Progress) -> Unit = {}): Outcome {
        val failures = mutableListOf<Failure>(); val items = mutableListOf<TrashItem>(); var stopped = false
        for ((n, f) in what.withIndex()) {
            if (stop.stopped) { stopped = true; break }
            report(Progress(n, what.size, 0, 0, f.name))
            try { items += toTrash(f, stop) } catch (_: Stopped) { stopped = true; break }
            catch (e: Exception) { val w = whyOf(e, disk, f.toPath()); failures += Failure(f.path, w); if (w == Why.GONE) break }
        }
        return Outcome(items.size, 0, failures, stopped, trashed = items)
    }

    /** [before] hears where it will lie, just before it goes there. */
    private fun toTrash(f: File, stop: Stopper, before: (File) -> Unit = {}): TrashItem {
        if (hearth.fixed(f)) throw FileTrouble(Why.HEARTH, f.path)
        val p = f.toPath()
        if (!disk.there(p)) throw FileTrouble(Why.GONE, f.path)
        if (!p.isThere()) throw FileTrouble(Why.MISSING, f.path)
        val v = volumeOf(f) ?: throw FileTrouble(Why.NOT_ALLOWED, f.path)
        if (Trash.isTrash(f) || f.absoluteFile == v.root.absoluteFile) throw FileTrouble(Why.NOT_ALLOWED, f.path)
        val (id, place) = trash.place(v, f, sizeOf(p, stop), p.isFolder())
        try { before(place); disk.rename(p, place.toPath()) }
        catch (e: Exception) { trash.forget(v, id); throw e }
        flushFolder(place.parentFile.toPath()); f.parentFile?.let { flushFolder(it.toPath()) }
        return trash.item(v, id, place)
    }

    /**
     * [old] goes into the trash and [then] puts something else in its place. The journal knows of it before anything moves: if
     * the app is killed in between, or [then] fails, the old one goes back.
     */
    private fun replace(old: Path, note: Journal.Entry, stop: Stopper, then: () -> Unit) {
        var aside: Journal.Aside? = null
        val gone = toTrash(old.toFile(), stop) { place -> aside = Journal.Aside(place.path, old.toString()).also(note::aside) }
        try { then() } catch (e: Exception) {
            runCatching { disk.rename(gone.file.toPath(), old); trash.forget(gone.volume, gone.id); note.asideDone(aside!!) }
            throw e
        }
        flushFolder(old.parent); note.asideDone(aside!!)
    }

    /** Puts things back where they were. A folder that is gone is made again; without a known place they go to the top of the storage. */
    fun restore(items: List<TrashItem>, stop: Stopper = Stopper(), ask: (Clash) -> Answer = { Answer(Choice.KEEP_BOTH) }, report: (Progress) -> Unit = {}): Outcome {
        val failures = mutableListOf<Failure>(); val made = mutableListOf<File>(); var skipped = 0; var forAll: Choice? = null
        for ((n, i) in items.withIndex()) {
            if (stop.stopped) return Outcome(made.size, skipped, failures, true, made)
            report(Progress(n, items.size, 0, 0, i.name))
            try {
                if (!disk.there(i.file.toPath())) throw FileTrouble(Why.GONE, i.file.path)
                if (!i.file.toPath().isThere()) throw FileTrouble(Why.MISSING, i.file.path)
                val want = if (i.origin.isEmpty()) File(i.volume.root, i.name) else File(i.origin)
                val dir = want.parentFile.let { d -> if (d.isDirectory || runCatching { Files.createDirectories(d.toPath()); true }.getOrDefault(false)) d else i.volume.root }
                var to = File(dir, want.name)
                if (to.toPath().isThere()) {
                    val may = !hearth.fixed(to) && !i.folder && !to.isDirectory
                    val c = forAll?.takeIf { it != Choice.REPLACE || may } ?: ask(Clash(to, i.file, i.folder && to.isDirectory, may, items.size - n - 1)).let { a -> if (a.forAll) forAll = a.choice; a.choice }
                    when (c) {
                        Choice.STOP -> return Outcome(made.size, skipped, failures, true, made)
                        Choice.REPLACE -> {
                            if (!may) throw FileTrouble(Why.HEARTH, to.path)
                            val note = journal.begin("restore")
                            replace(to.toPath(), note, stop) { disk.rename(i.file.toPath(), to.toPath()) }
                            note.done(); trash.forget(i.volume, i.id); made += to; continue
                        }
                        Choice.SKIP -> { skipped++; continue }
                        Choice.KEEP_BOTH -> to = File(dir, Names.free(dir.toPath(), want.name, i.folder))
                    }
                }
                disk.rename(i.file.toPath(), to.toPath())
                flushFolder(dir.toPath()); trash.forget(i.volume, i.id); made += to
            } catch (e: Exception) { val w = whyOf(e, disk, i.file.toPath()); failures += Failure(i.name, w); if (w == Why.GONE) break }
        }
        return Outcome(made.size, skipped, failures, false, made)
    }

    /** Deletes for good, out of the trash only. */
    fun empty(items: List<TrashItem>, stop: Stopper = Stopper(), report: (Progress) -> Unit = {}): Outcome {
        val total = items.sumOf { it.files }; var n = 0; var gone = 0; val failures = mutableListOf<Failure>()
        for (i in items) {
            if (stop.stopped) return Outcome(gone, 0, failures, true)
            try { trash.remove(i) { if (!it.isFolder()) { n++; if (n % 20 == 1) report(Progress(n, total, 0, 0, i.name)) } }; gone++ }
            catch (e: Exception) { val w = whyOf(e, disk, i.file.toPath()); failures += Failure(i.name, w); if (w == Why.GONE) break }
        }
        return Outcome(gone, 0, failures, false)
    }

    // ---- one job of copying or moving ----

    private class Waiting(val from: Path, val temp: Path, val was: BasicFileAttributes, val sum: Long, val then: (() -> Unit)?)

    private inner class Job(
        private val what: String, private val marked: List<File>, private val to: Path, private val move: Boolean,
        private val stop: Stopper, private val ask: (Clash) -> Answer, private val report: (Progress) -> Unit,
    ) {
        private var files = 0; private var filesTotal = 0; private var bytes = 0L; private var bytesTotal = 0L; private var last = 0L; private var current = ""
        private var skipped = 0; private var done = 0; private var left = 0
        private val failures = mutableListOf<Failure>(); private val made = mutableListOf<File>()
        private var forFiles: Choice? = null; private var forFolders: Choice? = null
        private var note: Journal.Entry? = null
        /** Woodpile's own folder in the folder everything goes to: whatever is not finished lies in here. */
        private var work: Path? = null
        private var count = 0
        private val waiting = mutableListOf<Waiting>(); private var waitingBytes = 0L
        private val buffer = ByteBuffer.allocateDirect(1 shl 20)
        private val reserved = HashSet<Path>()
        /** Originals whose copy turned out wrong: they stay. */
        private val bad = HashSet<Path>()

        fun run(): Outcome {
            var stopped = false
            try {
                if (!disk.there(to)) throw FileTrouble(Why.GONE, to.toString())
                if (!Files.isDirectory(to)) throw FileTrouble(Why.MISSING, to.toString())
                left = marked.size
                val sizes = marked.associateWith { f ->
                    if (move && sameStorage(f.toPath())) Size(1, 0) else sizeOf(f.toPath(), stop)
                }
                filesTotal = sizes.values.sumOf { it.files }; bytesTotal = sizes.values.sumOf { it.bytes }
                // without a taken name everything needs its room: say so before anything is written
                if (marked.none { to.resolve(it.name).isThere() } && bytesTotal > disk.free(to)) throw FileTrouble(Why.FULL, to.toString())
                for (f in marked) {
                    stop.check(); left--
                    val before = failures.size; val skippedBefore = skipped
                    try { top(f.toPath(), sizes.getValue(f)); settle() }
                    catch (e: Exception) {
                        drop()
                        if (e is Stopped) throw e
                        val w = whyOf(e, disk, to, f.toPath())
                        failures += Failure((e as? FileTrouble)?.path ?: f.path, w)
                        if (w == Why.FULL || w == Why.GONE) break
                    }
                    if (failures.size == before && skipped == skippedBefore) done++
                }
            } catch (_: Stopped) { stopped = true }
            catch (e: Exception) { failures += Failure((e as? FileTrouble)?.path ?: to.toString(), whyOf(e, disk, to)) }
            finally { clear() }
            if (!stopped && failures.isEmpty()) report(Progress(filesTotal, filesTotal, bytesTotal, bytesTotal, current))
            return Outcome(done, skipped, failures, stopped, made)
        }

        private fun drop() { waiting.clear(); waitingBytes = 0; reserved.clear() }

        private fun clear() {
            val w = work
            val clean = w == null || runCatching { deleteTree(w); true }.getOrDefault(false)
            // when it can't be cleared now (the card is out), the note stays and the next start does it
            if (clean) note?.done()
        }

        private fun entry() = note ?: journal.begin(what).also { note = it }

        private fun temp(): Path {
            val w = work ?: run {
                entry().temp(to).also { Files.createDirectory(it); work = it }
            }
            return w.resolve((++count).toString())
        }

        /** By Woodpile's own storages, the ones Android names. Should a name not simply change between two places all the same, [quick] copies. */
        private val toVolume = volumeOf(to.toFile())
        private fun sameStorage(p: Path) = volumeOf(p.toFile()) == toVolume

        private fun tell(name: String = current, force: Boolean = false) {
            current = name
            val t = System.nanoTime()
            if (force || t - last > 60_000_000) { last = t; report(Progress(files.coerceAtMost(filesTotal), filesTotal, (bytes / 2).coerceAtMost(bytesTotal), bytesTotal, name)) }
        }

        private fun top(from: Path, size: Size) {
            if (!from.isThere()) throw FileTrouble(if (disk.there(from)) Why.MISSING else Why.GONE, from.toString())
            if (move && hearth.fixed(from.toFile())) throw FileTrouble(Why.HEARTH, from.toString())
            val real = from.toRealPath(NOFOLLOW_LINKS); val dir = to.toRealPath()
            if (from.isFolder() && dir.startsWith(real)) throw FileTrouble(Why.INTO_ITSELF, from.toString())
            if (move && real.parent == dir) throw FileTrouble(Why.SAME_PLACE, from.toString())
            item(from, to, size, true)
        }

        private fun taken(p: Path) = p.isThere() || p in reserved

        /** Copies or moves [from] into [dir], asking when the name is taken. */
        private fun item(from: Path, dir: Path, size: Size?, top: Boolean) {
            stop.check(); tell(from.fileName.toString())
            var name = from.fileName.toString()
            var replace: Path? = null
            val there = dir.resolve(name)
            if (there in reserved) settle()
            if (taken(there)) {
                val self = runCatching { Files.isSameFile(from, there) }.getOrDefault(false)
                val both = from.isFolder() && there.isFolder()
                val may = !self && (both || (!from.isFolder() && !there.isFolder() && there.isThere() && !hearth.fixed(there.toFile())))
                val before = (if (both) forFolders else forFiles)?.takeIf { it != Choice.REPLACE || may }
                val c = when {
                    self -> Choice.KEEP_BOTH
                    before != null -> before
                    else -> ask(Clash(there.toFile(), from.toFile(), both, may, clashesLeft(from))).let { a -> if (a.forAll) { if (both) forFolders = a.choice else forFiles = a.choice }; a.choice }
                }
                stop.check()
                when (c) {
                    Choice.STOP -> { stop.stop(); throw Stopped() }
                    Choice.SKIP -> { skipped++; val s = size ?: sizeOf(from); files += s.files; bytes += s.bytes * 2; return }
                    Choice.KEEP_BOTH -> name = Names.free(dir, name, from.isFolder()) { it in reserved }
                    Choice.REPLACE -> if (!may) throw FileTrouble(Why.HEARTH, there.toString()) else if (both) { together(from, there); if (top) made += there.toFile(); return } else replace = there
                }
            }
            val target = dir.resolve(name)
            if (move && quick(from, target, replace)) {
                files += size?.files ?: 1; bytes += (size?.bytes ?: 0) * 2; if (top) made += target.toFile(); return
            }
            val s = sizeOf(from, stop)
            if (move && size != null && size.bytes == 0L && s.bytes > 0) { bytesTotal += s.bytes; filesTotal += s.files - size.files }
            if (s.bytes > disk.free(to)) throw FileTrouble(Why.FULL, target.toString())
            if (from.isFolder()) folder(from, target, top) else { reserved.add(target); file(from, temp()) { finish(from, it, target, replace); if (top) made += target.toFile() } }
        }

        /** Moving on the same storage: only the name changes. False when it has to be copied. */
        private fun quick(from: Path, target: Path, replace: Path?): Boolean {
            if (!sameStorage(from)) return false
            try { if (replace != null) replace(replace, entry(), stop) { disk.rename(from, target) } else disk.rename(from, target) } catch (e: Exception) {
                if (e is java.nio.file.AtomicMoveNotSupportedException || "cross-device" in (e.message ?: "").lowercase() || "exdev" in (e.message ?: "").lowercase()) return false
                throw e
            }
            flushFolder(target.parent); from.parent?.let { flushFolder(it) }
            return true
        }

        private fun clashesLeft(now: Path) = if (now.parent?.toFile()?.absoluteFile == marked.firstOrNull()?.absoluteFile?.parentFile) marked.takeLast(left).count { to.resolve(it.name).isThere() } else 0

        /** Two folders with one name: everything of [from] goes into [there]. */
        private fun together(from: Path, there: Path) {
            for (c in children(from)) try { item(c, there, null, false) } catch (e: Exception) {
                if (e is Stopped) throw e
                val w = whyOf(e, disk, to, c)
                if (w == Why.FULL || w == Why.GONE) throw e
                failures += Failure((e as? FileTrouble)?.path ?: c.toString(), w)
            }
            settle()
            if (move) runCatching { Files.delete(from) } // only when it is empty now
        }

        private fun children(p: Path) = Files.newDirectoryStream(p).use { s -> s.toList() }.sortedBy { it.fileName.toString() }

        /** A folder is made complete under a name of Woodpile's own and gets its real one at the end. */
        private fun folder(from: Path, target: Path, top: Boolean) {
            settle()
            val stage = temp(); val copied = mutableListOf<Pair<Path, BasicFileAttributes>>(); val folders = mutableListOf<Pair<Path, Path>>()
            val before = failures.size
            fun go(f: Path, t: Path) {
                Files.createDirectory(t); folders += f to t
                for (c in children(f)) {
                    stop.check(); tell(c.fileName.toString())
                    if (Journal.isTemp(c.fileName.toString())) continue
                    try {
                        if (c.isFolder()) go(c, t.resolve(c.fileName.toString()))
                        else { val was = attributes(c); file(c, t.resolve(c.fileName.toString()), null); copied += c to was }
                    } catch (e: Exception) {
                        if (e is Stopped) throw e
                        val w = whyOf(e, disk, to, c)
                        if (w == Why.FULL || w == Why.GONE) throw e
                        failures += Failure((e as? FileTrouble)?.path ?: c.toString(), w)
                    }
                }
            }
            go(from, stage)
            settle()
            folders.asReversed().forEach { (f, t) -> runCatching { Files.setLastModifiedTime(t, Files.getLastModifiedTime(f)) }; flushFolder(t) }
            if (taken(target)) throw FileTrouble(Why.SAME_PLACE, target.toString())
            disk.rename(stage, target); flushFolder(target.parent)
            if (top) made += target.toFile()
            if (move) {
                copied.forEach { (f, was) -> if (f !in bad) letGo(f, was) }
                folders.asReversed().forEach { (f, _) -> runCatching { Files.delete(f) } }
                if (from.isThere() && failures.size == before) failures += Failure(from.toString(), Why.CHANGED)
            }
        }

        /** The original of a move goes, unless it changed since it was read. */
        private fun letGo(f: Path, was: BasicFileAttributes) {
            val n = attributes(f)
            if (n.size() == was.size() && n.lastModifiedTime() == was.lastModifiedTime()) Files.delete(f)
        }

        private fun attributes(p: Path): BasicFileAttributes = Files.readAttributes(p, BasicFileAttributes::class.java, NOFOLLOW_LINKS)

        /** The copy [temp] is compared: the old file makes room, the copy gets its name, and the original of a move goes. */
        private fun finish(from: Path, w: Waiting, target: Path, replace: Path?) {
            if (replace != null && replace.isThere()) replace(replace, entry(), stop) { disk.rename(w.temp, target) }
            else { if (target.isThere()) throw FileTrouble(Why.SAME_PLACE, target.toString()); disk.rename(w.temp, target) }
            flushFolder(target.parent); reserved.remove(target)
            if (move) letGo(from, w.was)
        }

        /** Writes the copy of [from] to [temp]. Flushing and comparing are done for many small files together ([settle]). */
        private fun file(from: Path, temp: Path, then: ((Waiting) -> Unit)?) {
            val was = attributes(from)
            if (was.isSymbolicLink) { Files.createSymbolicLink(temp, Files.readSymbolicLink(from)); files++; then?.invoke(Waiting(from, temp, was, 0, null)); return }
            if (!was.isRegularFile) throw FileTrouble(Why.NOT_ALLOWED, from.toString())
            try { write(from, temp, was, then) } catch (e: Throwable) { runCatching { Files.deleteIfExists(temp) }; throw e }
            if (waiting.size >= 64 || waitingBytes > 64L shl 20) settle()
        }

        private fun write(from: Path, temp: Path, was: BasicFileAttributes, then: ((Waiting) -> Unit)?) {
            val sum = Sum(); var at = 0L
            FileChannel.open(from, READ).use { i -> FileChannel.open(temp, CREATE_NEW, WRITE).use { o ->
                while (true) {
                    stop.check(); buffer.clear()
                    val n = i.read(buffer); if (n < 0) break
                    buffer.flip(); sum.add(buffer)
                    // a stretch of nothing but zeros is left out: it takes no room and reads the same
                    if (n < buffer.capacity() || !zeros(buffer)) { while (buffer.hasRemaining()) at += o.write(buffer, at) } else at += n
                    disk.wrote(temp, n.toLong()); bytes += n; tell()
                }
                if (o.size() < at) o.write(ByteBuffer.allocate(1), at - 1)
            } }
            val now = attributes(from)
            if (at != was.size() || now.size() != was.size() || now.lastModifiedTime() != was.lastModifiedTime()) throw FileTrouble(Why.CHANGED, from.toString())
            lateinit var w: Waiting
            w = Waiting(from, temp, was, sum.value, then?.let { t -> { t(w) } })
            waiting += w; waitingBytes += at
        }

        /** Flushes what was written to the disk, reads it again and compares it with what was read from the originals. */
        private fun settle() {
            if (waiting.isEmpty()) return
            val all = waiting.toList(); waiting.clear(); waitingBytes = 0
            val flushed = all.map { w -> flusher.submit { disk.flush(w.temp) } }
            // one that fails is left out, and its original stays; the others go on
            fun out(w: Waiting, e: Throwable) {
                if (e is Stopped) throw e
                runCatching { Files.deleteIfExists(w.temp) }; reserved.clear(); bad.add(w.from)
                val y = whyOf(e, disk, to, w.from)
                if (y == Why.FULL || y == Why.GONE) throw FileTrouble(y, w.from.toString(), e)
                failures += Failure((e as? FileTrouble)?.path ?: w.from.toString(), y)
            }
            for ((k, w) in all.withIndex()) {
                try { flushed[k].get() } catch (e: java.util.concurrent.ExecutionException) { out(w, e.cause ?: e); continue }
                try {
                    val sum = Sum(); var n = 0L
                    FileChannel.open(w.temp, READ).use { i -> while (true) { stop.check(); buffer.clear(); val r = i.read(buffer); if (r < 0) break; buffer.flip(); sum.add(buffer); n += r; bytes += r; tell() } }
                    if (n != w.was.size() || sum.value != w.sum) throw FileTrouble(Why.NOT_THE_SAME, w.from.toString())
                    runCatching { Files.setLastModifiedTime(w.temp, w.was.lastModifiedTime()) }
                    w.then?.invoke()
                } catch (e: Exception) { out(w, e); continue }
                files++; tell()
            }
        }
    }

    private companion object {
        val flusher = Executors.newFixedThreadPool(8) { r -> Thread(r, "flush").apply { isDaemon = true } }
        fun zeros(b: ByteBuffer): Boolean {
            val l = b.duplicate(); while (l.remaining() >= 8) if (l.long != 0L) return false
            while (l.hasRemaining()) if (l.get() != 0.toByte()) return false
            return true
        }
    }
}

/** Two different checksums side by side: 64 bits, and as fast as the disk. */
class Sum {
    // both have been in Android from its first version on; CRC32C only came with Android 14
    private val a = CRC32(); private val b = Adler32()
    fun add(x: ByteBuffer) { a.update(x.duplicate()); b.update(x.duplicate()) }
    val value: Long get() = (a.value shl 32) or b.value
}
