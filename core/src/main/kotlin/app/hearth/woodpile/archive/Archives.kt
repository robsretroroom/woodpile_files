package app.hearth.woodpile.archive

import app.hearth.woodpile.files.*
import java.io.File
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardOpenOption.CREATE_NEW
import java.nio.file.StandardOpenOption.READ
import java.nio.file.StandardOpenOption.WRITE
import java.nio.file.attribute.FileTime
import me.zhanghai.android.libarchive.Archive
import me.zhanghai.android.libarchive.ArchiveEntry

/** One thing in an archive, with its place in clean form ("Super Nintendo/a.png"). */
data class Item(val path: String, val folder: Boolean, val size: Long, val time: Long)

/** What is in an archive. [locked]: it has a password. [links]: the first link in it, or null. */
data class Contents(val items: List<Item>, val locked: Boolean, val packed: Long, val parts: Int, val links: String? = null) {
    val files = items.count { !it.folder }
    val open: Long = items.sumOf { it.size.coerceAtLeast(0) }
    /** What lies directly in [folder] ("" is the top), folders first, also folders only named by what is in them. */
    fun inside(folder: String): List<Item> {
        val pre = if (folder.isEmpty()) "" else "$folder/"
        val out = LinkedHashMap<String, Item>()
        for (i in items) if (i.path.startsWith(pre) && i.path.length > pre.length) {
            val rest = i.path.substring(pre.length); val name = rest.substringBefore('/')
            if ('/' in rest) out.getOrPut(name) { Item(pre + name, true, 0, 0) } else if (!(i.folder && name in out)) out[name] = i
        }
        return out.values.sortedWith(compareBy<Item> { !it.folder }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.path })
    }
    fun count(folder: String) = items.count { !it.folder && it.path.startsWith("$folder/") }
}

enum class Pack(val end: String) { ZIP(".zip"), SEVEN(".7z"), TAR_GZ(".tar.gz") }

/** Looks into archives, unpacks and packs them. Nothing half-done ever has a real name, as with [Mover]. */
class Archives(private val mover: Mover, private val journal: Journal, private val disk: Disk = Disk()) {
    companion object {
        private val ends = listOf("zip", "7z", "rar", "tar", "gz", "tgz", "xz", "txz", "bz2", "tbz2", "tbz", "zst", "tzst", "lz4", "lzma", "iso", "cab", "lha", "lzh", "cpio", "cbz", "cbr", "cb7")
        fun isArchive(name: String): Boolean = name.substringAfterLast('.', "").lowercase() in ends || part(name) != null

        private val newRar = Regex("""(.*)\.part(\d+)\.rar""", RegexOption.IGNORE_CASE); private val oldRar = Regex("""(.*)\.r(\d\d)""", RegexOption.IGNORE_CASE); private val split = Regex("""(.*\.(?:7z|zip|rar|tar|iso))\.(\d{3})""", RegexOption.IGNORE_CASE)
        /** Which part of an archive in several parts [name] is, from 1 on; null when it is none. */
        fun part(name: String): Int? = newRar.matchEntire(name)?.let { it.groupValues[2].toIntOrNull() } ?: split.matchEntire(name)?.let { it.groupValues[2].toInt() } ?: oldRar.matchEntire(name)?.let { it.groupValues[2].toInt() + 2 }

        /** All parts of the archive [f] belongs to, in their order. */
        fun parts(f: File): List<File> {
            val dir = f.parentFile ?: File(".")
            fun all(rx: Regex, base: String) = dir.listFiles().orEmpty().mapNotNull { x -> rx.matchEntire(x.name)?.takeIf { it.groupValues[1].equals(base, true) }?.let { (it.groupValues[2].toIntOrNull() ?: 0) to x } }.sortedBy { it.first }
            fun whole(l: List<Pair<Int, File>>, first: Int): List<File> { l.forEachIndexed { i, (n, _) -> if (n != i + first) throw FileTrouble(Why.PART, f.path) }; return l.map { it.second } }
            newRar.matchEntire(f.name)?.let { return whole(all(newRar, it.groupValues[1]), 1) }
            split.matchEntire(f.name)?.let { return whole(all(split, it.groupValues[1]), 1) }
            val base = oldRar.matchEntire(f.name)?.groupValues?.get(1) ?: if (f.name.endsWith(".rar", true)) f.name.dropLast(4) else return listOf(f)
            val more = all(oldRar, base); if (more.isEmpty()) return listOf(f)
            val first = dir.listFiles().orEmpty().firstOrNull { it.name.equals("$base.rar", true) } ?: throw FileTrouble(Why.PART, f.path)
            return listOf(first) + whole(more, 0)
        }

        /** The archive's name without its ending: the folder it is unpacked into. */
        fun title(name: String): String = (newRar.matchEntire(name)?.groupValues?.get(1) ?: oldRar.matchEntire(name)?.groupValues?.get(1) ?: Names.base(split.matchEntire(name)?.groupValues?.get(1) ?: name)).ifBlank { "Unpacked" }

        /**
         * [raw] as a place inside the target: no drive, no slash in front, and never a way out. An archive that wants to write
         * somewhere else is refused as a whole.
         */
        fun clean(raw: String): String {
            val s = if ('/' !in raw && '\\' in raw) raw.replace('\\', '/') else raw
            val l = s.split('/').filter { it.isNotEmpty() && it != "." }
            if (l.any { it == ".." || '\u0000' in it } || s.split('\\').any { it == ".." }) throw FileTrouble(Why.OUTSIDE, raw)
            return l.joinToString("/")
        }
    }

    private fun reader(parts: List<File>, password: String?): Reader {
        val rar = RarUnlock.look(parts.first())
        if (rar != null) {
            if (rar.lock == RarUnlock.Lock.NAMES && password == null) throw FileTrouble(Why.PASSWORD, parts.first().path)
            val heads = RarUnlock.heads(parts, password)
            if (heads.goesOn) throw FileTrouble(Why.PART, parts.last().path)
            if (rar.lock == RarUnlock.Lock.NONE || password == null) return LibReader(parts, null, null, heads.checks)
            return LibReader(parts, null, RarUnlock.open(parts, password), heads.checks, rar.version == 4).let { r -> object : Reader by r { override fun next() = r.next()?.let { RawEntry(it.path, it.folder, it.size, it.time, true, it.link, it.same) } } }
        }
        val seven = parts.first().inputStream().use { i -> ByteArray(6).let { i.read(it) == 6 && it.contentEquals(byteArrayOf(0x37, 0x7A, 0xBC.toByte(), 0xAF.toByte(), 0x27, 0x1C)) } }
        if (seven && password != null) return SevenReader(parts, password)
        if (cutZip(parts)) throw FileTrouble(Why.DAMAGED, parts.last().path)
        val gz = parts.size == 1 && parts[0].inputStream().use { it.read() == 0x1f && it.read() == 0x8b }
        // libarchive doesn't look at gzip's checksum, Java does
        fun stream() = if (gz) java.util.zip.GZIPInputStream(parts[0].inputStream().buffered(1 shl 16), 1 shl 16) else null
        val f = parts[0]
        if (parts.size == 1 && f.name.substringAfterLast('.', "").lowercase() in listOf("gz", "xz", "bz2", "zst", "lz4", "lzma") && !f.name.substringBeforeLast('.').endsWith(".tar", true)) {
            val tar = runCatching { LibReader(parts, null, stream()).use { it.next() != null } }.getOrDefault(false)
            if (!tar) return try { LibReader(parts, null, stream(), single = f.name.substringBeforeLast('.')) } catch (e: java.io.IOException) { throw if (e is FileTrouble) e else FileTrouble(Why.DAMAGED, f.path, e) }
        }
        return try { LibReader(parts, password, stream()) } catch (e: java.io.IOException) { throw if (e is FileTrouble) e else FileTrouble(Why.DAMAGED, f.path, e) }
    }

    /** Looks inside. Nothing is unpacked. Throws [FileTrouble]: PASSWORD when even the names are locked. */
    fun look(f: File, password: String? = null, stop: Stopper = Stopper()): Contents {
        val parts = parts(f); val out = LinkedHashMap<String, Item>(); var locked = password != null; var links: String? = null
        try {
            reader(parts, password).use { r ->
                while (true) { stop.check(); val e = r.next() ?: break; val p = clean(e.path); if (p.isEmpty()) continue; locked = locked || e.locked; if (links == null && (e.link || e.same != null)) links = p; out[p] = Item(p, e.folder, e.size ?: 0, e.time ?: 0) }
            }
        } catch (e: FileTrouble) {
            // libarchive says "not supported" for a 7z whose names or files are locked: it only needs its password
            if (e.why == Why.LOCKED_KIND && password == null && parts.first().name.contains(".7z", true)) { if (out.isEmpty()) return sevenNames(parts) ; locked = true }
            else throw FileTrouble(e.why, f.path, e)
        }
        if (out.isEmpty() && !reallyEmpty(parts.first())) throw FileTrouble(Why.DAMAGED, f.path)
        return Contents(out.values.toList(), locked, parts.sumOf { it.length() }, parts.size, links)
    }

    /** A zip whose list at the end is gone. libarchive would read on without it and never notice what is missing. */
    private fun cutZip(parts: List<File>): Boolean {
        val zip = parts.first().inputStream().use { i -> i.read() == 'P'.code && i.read() == 'K'.code && i.read() == 3 && i.read() == 4 }
        if (!zip) return false
        val b = java.io.RandomAccessFile(parts.last(), "r").use { r -> val n = minOf(r.length(), 65_557L).toInt(); r.seek(r.length() - n); ByteArray(n).also { r.readFully(it) } }
        return (b.size - 4 downTo 0).none { b[it] == 'P'.code.toByte() && b[it + 1] == 'K'.code.toByte() && b[it + 2] == 5.toByte() && b[it + 3] == 6.toByte() } && b.size > 22
    }

    /** A zip or tar with nothing in it, which is a real archive all the same. */
    private fun reallyEmpty(f: File) = f.length() == 22L && f.readBytes().let { it[0] == 'P'.code.toByte() && it[2] == 5.toByte() } || f.length() in 1024L..10240L && f.readBytes().all { it == 0.toByte() }

    /** The names of a 7z whose files are locked but whose list is not. */
    private fun sevenNames(parts: List<File>): Contents = SevenReader(parts, null).use { r ->
        val l = ArrayList<Item>()
        while (true) { val e = try { r.next() } catch (e: FileTrouble) { if (e.why == Why.PASSWORD && l.isNotEmpty()) break else throw e } ?: break; clean(e.path).let { if (it.isNotEmpty()) l += Item(it, e.folder, e.size ?: 0, e.time ?: 0) } }
        Contents(l, true, parts.sumOf { it.length() }, parts.size)
    }

    /**
     * Unpacks [f] into [to]: into a new folder of its own ([folder] is its name) or right there ([folder] null). [only] picks what:
     * places in the archive, null for everything. It is made complete in a folder of Woodpile's own first. When anything
     * goes wrong, that is cleared away and nothing is left half unpacked.
     */
    fun unpack(f: File, to: File, folder: String?, password: String? = null, only: Set<String>? = null, stop: Stopper = Stopper(), ask: (Clash) -> Answer = { Answer(Choice.KEEP_BOTH) }, report: (Progress) -> Unit = {}): Outcome {
        val note = journal.begin("unpack"); var work: Path? = null
        try {
            if (!disk.there(to.toPath())) throw FileTrouble(Why.GONE, to.path)
            val parts = parts(f); val c = look(f, password, stop); if (c.locked && password == null) throw FileTrouble(Why.PASSWORD, f.path)
            val base = only?.map { it.substringBeforeLast('/', "") }?.distinct()?.singleOrNull() ?: ""
            fun wanted(p: String) = only == null || only.any { p == it || p.startsWith("$it/") }
            val all = c.items.filter { !it.folder && wanted(it.path) }; val total = all.sumOf { it.size }
            if (total > disk.free(to.toPath())) throw FileTrouble(Why.FULL, to.path)
            val w = note.temp(to.toPath()); Files.createDirectory(w); work = w; val stage = w.resolve("0"); Files.createDirectory(stage)
            val places = Places(stage); var n = 0; var bytes = 0L; var last = 0L; val left = ArrayList<Failure>(); val times = ArrayList<Pair<Path, Long>>(); val b = ByteBuffer.allocateDirect(1 shl 18)
            fun tell(name: String, now: Boolean = false) { val t = System.nanoTime(); if (now || t - last > 60_000_000) { last = t; report(Progress(n.coerceAtMost(all.size), all.size, bytes.coerceAtMost(total), total, name)) } }
            reader(parts, password).use { r ->
                while (true) {
                    stop.check(); val e = r.next() ?: break; val p = clean(e.path); if (p.isEmpty() || !wanted(p)) continue
                    val rel = if (base.isEmpty()) p else p.removePrefix("$base/")
                    if (e.folder) { val place = places.folder(rel); e.time?.let { times += place to it }; continue }
                    if (e.link) { left += Failure(p, Why.NOT_ALLOWED); continue }
                    val place = places.file(rel)
                    val same = e.same?.let { s -> clean(s).let { if (base.isEmpty()) it else it.removePrefix("$base/") } }
                    if (same != null) { val o = places.known(same); if (o != null && Files.isRegularFile(o)) Files.copy(o, place, java.nio.file.StandardCopyOption.REPLACE_EXISTING) else left += Failure(p, Why.NOT_ALLOWED); n++; continue }
                    Files.deleteIfExists(place); var got = 0L
                    FileChannel.open(place, CREATE_NEW, WRITE).use { o ->
                        while (true) { stop.check(); b.clear(); val k = r.read(b); if (k < 0) break; b.flip(); while (b.hasRemaining()) o.write(b); got += k; bytes += k; disk.wrote(place, k.toLong()); tell(place.fileName.toString()) }
                        o.force(true)
                    }
                    if (e.size != null && e.size != got) throw FileTrouble(if (e.locked) Why.PASSWORD else Why.DAMAGED, p)
                    e.time?.let { times += place to it }; n++; tell(place.fileName.toString())
                }
            }
            if (n < all.size - left.size) throw FileTrouble(Why.DAMAGED, f.path)
            times.asReversed().forEach { (p, t) -> runCatching { Files.setLastModifiedTime(p, FileTime.fromMillis(t)) } }
            flushFolder(stage); report(Progress(all.size, all.size, total, total, f.name))
            if (folder != null) {
                val target = to.toPath().resolve(Names.free(to.toPath(), folder, true)); disk.rename(stage, target); flushFolder(to.toPath())
                return Outcome(n, 0, left, false, listOf(target.toFile()))
            }
            // right here: each thing at the top is moved in, and a taken name is asked for
            val o = mover.move(stage.toFile().listFiles().orEmpty().sortedBy { it.name }, to, stop, ask)
            return o.copy(done = n, failures = left + o.failures)
        } catch (_: Stopped) { return Outcome(0, 0, emptyList(), true) }
        catch (e: Exception) { return Outcome(0, 0, listOf(Failure((e as? FileTrouble)?.path?.ifEmpty { f.path } ?: f.path, whyOf(e, disk, to.toPath(), f.toPath()))), false) }
        finally { if (work == null || runCatching { deleteTree(work) }.isSuccess) note.done() }
    }

    /**
     * Where the things of an archive go in [stage]. Android's storages and SD cards take "A.txt" and "a.txt" for the same name, so the
     * second one gets " (2)" and neither overwrites the other. Two folders that differ only in capitals become one, as they would there.
     */
    private class Places(private val stage: Path) {
        private val folders = HashMap<String, Path>(); private val files = HashMap<String, Path>()
        /** What stands at a place, by its name without capitals: true for a folder. */
        private val taken = HashMap<String, Pair<Path, Boolean>>()
        private fun key(p: Path) = java.text.Normalizer.normalize(stage.relativize(p).toString(), java.text.Normalizer.Form.NFD).uppercase(java.util.Locale.ROOT).lowercase(java.util.Locale.ROOT)
        private fun parent(rel: String) = rel.substringBeforeLast('/', "").let { if (it.isEmpty()) stage else folder(it) }
        private fun free(dir: Path, name: String, folder: Boolean): Path = dir.resolve(Names.free(dir, name, folder) { key(it) in taken })

        fun folder(rel: String): Path = folders.getOrPut(rel) {
            if (rel in files) throw FileTrouble(Why.DAMAGED, rel)
            val dir = parent(rel); var p = dir.resolve(rel.substringAfterLast('/').take(255)); val t = taken[key(p)]
            if (t?.second == true) return@getOrPut t.first
            if (t != null) p = free(dir, p.fileName.toString(), true)
            Files.createDirectory(p); taken[key(p)] = p to true; p
        }
        /** The same name twice, to the letter: the later one counts, as in every other program. */
        fun file(rel: String): Path = files.getOrPut(rel) {
            if (rel in folders) throw FileTrouble(Why.DAMAGED, rel)
            val dir = parent(rel); var p = dir.resolve(rel.substringAfterLast('/').take(255)); if (key(p) in taken) p = free(dir, p.fileName.toString(), false)
            taken[key(p)] = p to false; p
        }
        fun known(rel: String): Path? = files[rel]
    }

    /**
     * Packs [what] into the new archive [name] in [to]. With [password] only as zip, with AES. With [onto] everything of that
     * archive goes in first, and the new one takes its place while the old one goes into the trash. The archive is read again and
     * compared before it counts.
     */
    fun pack(what: List<File>, to: File, name: String, kind: Pack, password: String? = null, onto: File? = null, inFolder: String = "", stop: Stopper = Stopper(), report: (Progress) -> Unit = {}): Outcome {
        val note = journal.begin("pack"); var work: Path? = null
        try {
            if (!disk.there(to.toPath())) throw FileTrouble(Why.GONE, to.path)
            val size = what.map { sizeOf(it.toPath(), stop) }; val old = onto?.let { look(it, null, stop) }
            if (old?.locked == true) throw FileTrouble(Why.PASSWORD, onto.path)
            // links can't be written anew: better nothing is added than something left out without a word
            if (old?.links != null) throw FileTrouble(Why.LINKS, old.links)
            val filesTotal = size.sumOf { it.files } + (old?.files ?: 0); val total = size.sumOf { it.bytes } + (old?.open ?: 0)
            val w = note.temp(to.toPath()); Files.createDirectory(w); work = w; val out = w.resolve("0" + kind.end)
            var n = 0; var bytes = 0L; var last = 0L; val b = ByteBuffer.allocateDirect(1 shl 18); val sums = HashMap<String, Long>()
            fun tell(x: String) { val t = System.nanoTime(); if (t - last > 60_000_000) { last = t; report(Progress((n / 2).coerceAtMost(filesTotal), filesTotal, (bytes / 2).coerceAtMost(total), total, x)) } }
            val a = Archive.writeNew()
            try {
                Archive.setCharset(a, "UTF-8".toByteArray())
                when (kind) { Pack.ZIP -> Archive.writeSetFormatZip(a); Pack.SEVEN -> Archive.writeSetFormat7zip(a); Pack.TAR_GZ -> { Archive.writeSetFormatPax(a); Archive.writeAddFilterGzip(a) } }
                if (password != null) { require(kind == Pack.ZIP); Archive.writeSetPassphrase(a, password.toByteArray()); Archive.writeSetFormatOption(a, "zip".toByteArray(), "encryption".toByteArray(), "aes256".toByteArray()) }
                Archive.writeOpenFileName(a, out.toString().toByteArray())
                fun entry(p: String, folder: Boolean, bytesOf: Long, time: Long, from: ((ByteBuffer) -> Int)?) {
                    val e = ArchiveEntry.new1()
                    try {
                        ArchiveEntry.setPathname(e, (if (folder) "$p/" else p).toByteArray()); ArchiveEntry.setFiletype(e, if (folder) ArchiveEntry.AE_IFDIR else ArchiveEntry.AE_IFREG)
                        ArchiveEntry.setPerm(e, if (folder) 493 else 420); ArchiveEntry.setSize(e, bytesOf); ArchiveEntry.setMtime(e, time / 1000, time % 1000 * 1_000_000); Archive.writeHeader(a, e)
                    } finally { ArchiveEntry.free(e) }
                    if (from != null) {
                        val s = Sum(); var got = 0L
                        while (true) { stop.check(); b.clear(); val k = from(b); if (k < 0) break; b.flip(); s.add(b); while (b.hasRemaining()) Archive.writeData(a, b); got += k; bytes += k; disk.wrote(out, k.toLong()); tell(p.substringAfterLast('/')) }
                        if (got != bytesOf) throw FileTrouble(Why.CHANGED, p)
                        sums[p] = s.value; n++
                    }
                }
                val taken = HashSet<String>()
                if (onto != null) reader(parts(onto), null).use { r -> while (true) { val e = r.next() ?: break; val p = clean(e.path); if (p.isEmpty()) continue; if (e.link || e.same != null) throw FileTrouble(Why.LINKS, p); taken += p; entry(p, e.folder, e.size ?: throw FileTrouble(Why.LOCKED_KIND, p), e.time ?: 0, if (e.folder) null else r::read) } }
                fun add(f: File, p: String) {
                    stop.check(); val x = f.toPath()
                    if (Files.isSymbolicLink(x)) return
                    if (x.isFolder()) { if (p !in taken) entry(p, true, 0, f.lastModified(), null); Files.newDirectoryStream(x).use { s -> s.toList() }.sortedBy { it.fileName.toString() }.forEach { add(it.toFile(), "$p/${it.fileName}") } }
                    else { val was = f.length(); FileChannel.open(x, READ).use { c -> entry(p, false, was, f.lastModified()) { c.read(it) } } }
                }
                for (f in what) { var nm = f.name; var k = 2; val pre = if (inFolder.isEmpty()) "" else "$inFolder/"; while (pre + nm in taken) nm = Names.base(f.name) + " (${k++})" + Names.ending(f.name); taken += pre + nm; add(f, pre + nm) }
                Archive.writeClose(a)
            } finally { runCatching { Archive.writeFree(a) } }
            disk.flush(out)
            reader(listOf(out.toFile()), password).use { r ->
                var seen = 0
                while (true) {
                    stop.check(); val e = r.next() ?: break; if (e.folder) continue; val s = Sum()
                    while (true) { b.clear(); val k = r.read(b); if (k < 0) break; b.flip(); s.add(b); bytes += k; tell(e.path.substringAfterLast('/')) }
                    if (sums[clean(e.path)] != s.value) throw FileTrouble(Why.NOT_THE_SAME, e.path); seen++; n++
                }
                if (seen != sums.size) throw FileTrouble(Why.NOT_THE_SAME, name)
            }
            report(Progress(filesTotal, filesTotal, total, total, name))
            val target: File
            if (onto != null) {
                val named = w.resolve(onto.name); disk.rename(out, named)
                val o = mover.move(listOf(named.toFile()), onto.parentFile, ask = { Answer(Choice.REPLACE) }); if (!o.ok) return o
                target = onto
            } else { target = File(to, Names.free(to.toPath(), name, false)); disk.rename(out, target.toPath()); flushFolder(to.toPath()) }
            return Outcome(sums.size, 0, emptyList(), false, listOf(target))
        } catch (_: Stopped) { return Outcome(0, 0, emptyList(), true) }
        catch (e: Exception) { return Outcome(0, 0, listOf(Failure((e as? FileTrouble)?.path?.ifEmpty { name } ?: name, whyOf(e, disk, to.toPath(), *what.map { it.toPath() }.toTypedArray()))), false) }
        finally { if (work == null || runCatching { deleteTree(work) }.isSuccess) note.done() }
    }
}
