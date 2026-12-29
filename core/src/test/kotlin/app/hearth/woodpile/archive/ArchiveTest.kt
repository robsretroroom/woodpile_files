package app.hearth.woodpile.archive

import app.hearth.woodpile.files.*
import org.junit.Assert.*
import org.junit.Test
import java.io.File

/** Real archives, made by the programs people use, unpacked with the libarchive of the app. */
class ArchiveTest {
    private val data = File(System.getProperty("woodpile.testdata"))
    private val want = tree(File(data, "in"))
    private val long = "a very long password with ümläut, more than 28"

    private fun on(disk: Disk = Disk(), f: Bench.(Archives) -> Unit) = Bench(disk).use { it.f(Archives(it.mover, it.journal, disk)) }
    /** The archive [name] with all its parts, on the card. */
    private fun Bench.take(name: String): File { data.listFiles()!!.filter { it.name == name || Regex("(part\\d+\\.rar|7z\\.\\d+)$").containsMatchIn(name) && it.name.substringBefore('.') == name.substringBefore('.') }.forEach { it.copyTo(File(card.root, it.name)) }; return File(card.root, name) }
    private fun Bench.clean() { assertEquals(emptyList<File>(), leftovers(inside, card)); assertEquals(0, notes.list()?.size ?: 0) }

    private fun opens(name: String, password: String? = null) = on { a ->
        val f = take(name); val o = a.unpack(f, inside.root, "Out", password)
        assertTrue("$name: ${o.failures}", o.ok); assertEquals(name, want, tree(File(inside.root, "Out"))); assertEquals(5, o.done)
        val c = a.look(f, password); assertEquals(name, 5, c.files); assertEquals(name, password != null, c.locked); clean()
    }
    private fun wrong(name: String, vararg passwords: String?) = on { a ->
        val f = take(name)
        for (p in passwords) { val o = a.unpack(f, inside.root, "Out", p); assertEquals("$name with $p", listOf(Why.PASSWORD), o.failures.map { it.why }); assertEquals("$name with $p", emptyMap<String, String>(), tree(inside.root)) }
        clean()
    }

    @Test fun `opens every common kind`() { for (n in listOf("zip_open.zip", "seven_open.7z", "rar4_open.rar", "rar5_open.rar", "a.tar", "a.tar.gz", "a.tar.xz", "a.tar.zst", "a.iso")) opens(n) }
    @Test fun `opens archives in several parts`() { for (n in listOf("rar4_open_parts.part1.rar", "rar5_open_parts.part1.rar", "seven_open_parts.7z.001", "rar5_open_parts.part2.rar")) opens(n) }
    @Test fun `zip with a password, old and new`() { for (n in listOf("zip_old_lock.zip", "zip_aes.zip")) { opens(n, "test"); wrong(n, null, "wrong") } }
    @Test fun `7z with a password, also with locked names and in parts`() { for (n in listOf("seven_p.7z", "seven_hp.7z", "seven_p_parts.7z.001")) { opens(n, "test"); wrong(n, null, "wrong") } }

    private val kinds = listOf("p", "hp", "p_stored", "p_solid", "hp_solid", "p_comment_rr")
    private val parted = listOf("p_parts.part1", "hp_parts.part1", "p_stored_parts.part1")
    @Test fun `RAR 5 with a password`() { for (k in kinds + "p_blake") { opens("rar5_$k.rar", "test"); wrong("rar5_$k.rar", null, "wrong") } }
    @Test fun `RAR 5 with a password, in parts`() { for (k in parted) { opens("rar5_$k.rar", "test"); wrong("rar5_$k.rar", null, "wrong") } }
    @Test fun `RAR 5 with a long password`() { for (k in listOf("p_long", "hp_long")) { opens("rar5_$k.rar", long); wrong("rar5_$k.rar", long.dropLast(1)) } }
    @Test fun `RAR 4 with a password`() { for (k in kinds - "p_solid" - "hp_solid") { opens("rar4_$k.rar", "test"); wrong("rar4_$k.rar", null, "wrong") } }
    @Test fun `RAR 4 with a password, in parts`() { for (k in parted) { opens("rar4_$k.rar", "test"); wrong("rar4_$k.rar", null, "wrong") } }
    @Test fun `RAR 4 with a long password`() { for (k in listOf("p_long", "hp_long")) { opens("rar4_$k.rar", long); wrong("rar4_$k.rar", long.dropLast(1)) } }

    /** libarchive can't unpack these, with or without a password. They are said clearly and leave nothing behind. */
    @Test fun `solid RAR 4 archives are refused with a clear reason`() = on { a ->
        for ((n, p) in listOf("rar4_open_solid.rar" to null, "rar4_p_solid.rar" to "test", "rar4_hp_solid.rar" to "test")) { assertEquals(n, Why.KIND, a.unpack(take(n), inside.root, "Out", p).failures.single().why); assertEquals(0, tree(inside.root).size) }
        clean()
    }

    @Test fun `names show without the password when they are not locked`() = on { a ->
        for (n in listOf("zip_aes.zip", "seven_p.7z", "rar4_p.rar", "rar5_p.rar")) { val c = a.look(take(n)); assertTrue(n, c.locked); assertTrue(n, c.items.any { it.path == "sub/numbers.txt" }) }
        for (n in listOf("seven_hp.7z", "rar4_hp.rar", "rar5_hp.rar")) try { a.look(take(n)); fail(n) } catch (e: FileTrouble) { assertEquals(n, Why.PASSWORD, e.why) }
    }

    @Test fun `a part that is missing is said, and nothing is left`() = on { a ->
        for (n in listOf("rar5_open_parts", "rar4_open_parts", "rar5_p_parts", "rar4_p_parts")) for (gone in 2..3) {
            take("$n.part1.rar"); File(card.root, "$n.part$gone.rar").delete()
            val o = a.unpack(File(card.root, "$n.part1.rar"), inside.root, "Out", if ("_p_" in n) "test" else null)
            assertTrue("$n without $gone: ${o.failures}", o.failures.single().why in setOf(Why.PART, Why.DAMAGED, Why.PASSWORD)); assertEquals(0, tree(inside.root).size); card.root.listFiles()!!.forEach { it.delete() }
        }
        clean()
    }

    @Test fun `damaged and cut off archives end in a clear message, never in half a folder`() {
        for (n in listOf("zip_open.zip", "seven_open.7z", "rar4_open.rar", "rar5_open.rar", "a.tar.gz", "a.tar.xz", "a.tar.zst", "a.tar", "rar5_p.rar", "rar4_p.rar", "seven_p.7z", "zip_aes.zip")) on { a ->
            val f = take(n); val all = f.readBytes(); val pw = if ("_p" in n || "aes" in n) "test" else null
            for (cut in listOf(all.size - 700, all.size / 2, 100, 9, 0)) {
                f.writeBytes(all.copyOf(cut)); val o = a.unpack(f, inside.root, "Out", pw)
                assertTrue("$n cut at $cut gave ${o.failures}", o.failures.singleOrNull()?.why.let { it == Why.DAMAGED || pw != null && it == Why.PASSWORD || n.endsWith("tar") && it == null && cut == all.size - 700 }); if (!o.ok) assertEquals("$n $cut", 0, tree(inside.root).size) else inside.root.listFiles()!!.forEach { it.deleteRecursively() }
            }
            if (n != "a.tar") { // a tar has no checksum for what is in it
                f.writeBytes(all.copyOf().also { b -> for (i in 0 until 40) b[all.size / 2 + i] = (b[all.size / 2 + i].toInt() xor 0x5a).toByte() })
                val o = a.unpack(f, inside.root, "Out", pw); assertFalse("$n with a fault inside", o.ok); assertEquals(n, 0, tree(inside.root).size)
            }
            clean()
        }
    }

    @Test fun `something that is no archive`() = on { a -> val f = file(card, "x.zip", 5000); assertEquals(Why.DAMAGED, a.unpack(f, inside.root, "Out").failures.single().why); f.writeText(""); assertEquals(Why.DAMAGED, a.unpack(f, inside.root, "Out").failures.single().why); clean() }

    @Test fun `nothing is ever written outside the folder`() = on { a ->
        val evil = listOf(File(inside.root.parentFile, "evil.txt"), File(inside.root.parentFile.parentFile, "evil.txt"), File("/tmp/evil_abs.txt"), File("/tmp/woodpile_evil"))
        for (n in listOf("slip.zip", "slip_back.zip", "slip_mid.zip")) for (folder in listOf("Out", null)) { assertEquals(n, Why.OUTSIDE, a.unpack(take(n), inside.root, folder).failures.single().why); assertEquals(0, tree(inside.root).size); File(card.root, n).delete() }
        // a slash in front is only left out
        assertTrue(a.unpack(take("abs.zip"), inside.root, "Out").ok); assertEquals("evil", File(inside.root, "Out/tmp/evil_abs.txt").readText()); File(inside.root, "Out").deleteRecursively()
        // a link leading away is never made, so nothing can go through it
        val o = a.unpack(take("link.tar"), inside.root, "Out"); assertEquals("way", o.failures.first().path); assertEquals("evil", File(inside.root, "Out/way/evil.txt").readText()); File(inside.root, "Out").deleteRecursively()
        val h = a.unpack(take("hard.tar"), inside.root, "Out"); assertTrue(h.failures.toString(), h.failures.any { it.why == Why.OUTSIDE }); assertEquals(0, tree(inside.root).size)
        evil.forEach { assertFalse(it.path, it.exists()) }; clean()
    }

    @Test fun `a taken name is asked for when unpacking right here`() = on { a ->
        val old = file(inside, "sub/numbers.txt", 5); val f = take("zip_open.zip"); val was = sha(old); val asked = mutableListOf<Boolean>()
        assertTrue(a.unpack(f, inside.root, null, ask = { asked += it.folders; Answer(if (it.folders) Choice.REPLACE else Choice.KEEP_BOTH) }).ok)
        assertEquals(listOf(true, false), asked); assertEquals(was, sha(old)); assertEquals(want["sub/numbers.txt"], sha(File(inside.root, "sub/numbers (2).txt"))); assertEquals(want["random.bin"], sha(File(inside.root, "random.bin")))
        assertTrue(a.unpack(f, inside.root, "sub").ok); assertTrue(File(inside.root, "sub (2)/random.bin").exists())
    }

    @Test fun `unpacks only what is marked`() = on { a ->
        val o = a.unpack(take("rar5_p_solid.rar"), inside.root, null, "test", only = setOf("sub/deep", "sub/numbers.txt")); assertTrue(o.failures.toString(), o.ok)
        assertEquals(setOf("deep", "deep/tiny", "numbers.txt"), tree(inside.root).keys)
    }

    @Test fun `a single packed file`() = on { a -> val f = take("numbers.txt.gz"); assertEquals("numbers.txt", a.look(f).items.single().path); assertTrue(a.unpack(f, inside.root, null).ok); assertEquals(want["sub/numbers.txt"], sha(File(inside.root, "numbers.txt")))
        val all = f.readBytes(); f.writeBytes(all.copyOf(all.size - 5)); assertEquals(Why.DAMAGED, a.unpack(f, inside.root, "Out").failures.single().why); clean() }

    @Test fun `names in old Japanese archives can be read`() = on { a -> assertEquals("ゲーム/セーブ.txt", a.look(take("japan.zip")).items.single().path) }

    @Test fun `looks into folders the archive only names in passing`() {
        val c = Contents(listOf(Item("a/b/c.txt", false, 3, 0), Item("z.txt", false, 1, 0), Item("a/x.txt", false, 1, 0)), false, 5, 1)
        assertEquals(listOf("a", "z.txt"), c.inside("").map { it.path }); assertEquals(listOf("a/b", "a/x.txt"), c.inside("a").map { it.path }); assertEquals(2, c.count("a"))
    }

    @Test fun `full, stopped, or the card is gone while unpacking`() {
        on(FullDisk(20_000)) { a -> assertEquals(Why.FULL, a.unpack(take("zip_open.zip"), inside.root, "Out").failures.single().why); assertEquals(0, tree(inside.root).size); clean() }
        val s = Stopper(); on(object : Disk() { override fun wrote(path: java.nio.file.Path, bytes: Long) = s.stop() }) { a -> assertTrue(a.unpack(take("zip_open.zip"), inside.root, "Out", stop = s).stopped); assertEquals(0, tree(inside.root).size); clean() }
        val d = VanishingDisk(20_000); on(d) { a -> d.gone = inside.root; assertEquals(Why.GONE, a.unpack(take("zip_open.zip"), inside.root, "Out").failures.single().why) }
    }

    @Test fun `packs, and what comes out again is the same`() = on { a ->
        File(data, "in").copyRecursively(File(card.root, "My Games")); file(card, "🔥 save.bin", 70_000)
        val l = listOf(File(card.root, "My Games"), File(card.root, "🔥 save.bin")); val was = tree(card.root)
        for ((k, pw) in listOf(Pack.ZIP to null, Pack.ZIP to "geheim ü", Pack.SEVEN to null, Pack.TAR_GZ to null)) {
            val o = a.pack(l, inside.root, "Out" + k.end, k, pw); assertTrue("$k: ${o.failures}", o.ok); val f = o.made.single(); assertEquals("Out" + k.end, f.name)
            if (pw != null) assertEquals(Why.PASSWORD, a.unpack(f, inside.root, "No", "wrong").failures.single().why)
            assertTrue(a.unpack(f, inside.root, "Back", pw).ok); assertEquals("$k", was, tree(File(inside.root, "Back"))); inside.root.listFiles()!!.forEach { it.deleteRecursively() }
        }
        assertEquals(was, tree(card.root)); clean()
    }

    @Test fun `adds files to an archive, and the old one lies in the trash`() = on { a ->
        for (n in listOf("zip_open.zip", "seven_open.7z")) {
            val f = take(n); val was = sha(f); val x = file(inside, "sub.txt", 100); val y = file(inside, "random.bin", 100)
            val o = a.pack(listOf(x, y), card.root, n, if (n.endsWith("7z")) Pack.SEVEN else Pack.ZIP, onto = f); assertTrue(o.failures.toString(), o.ok); assertEquals(f, o.made.single())
            assertTrue(a.unpack(f, inside.root, "Out").ok); assertEquals(want + mapOf("sub.txt" to sha(x), "random (2).bin" to sha(y)), tree(File(inside.root, "Out"))); File(inside.root, "Out").deleteRecursively()
            assertEquals(was, sha(trash.list(card).first().file)); trash.list(card).forEach { trash.remove(it) }
        }
        clean()
    }

    private fun tarGz(f: File, vararg l: Triple<String, Byte, String>) = f.also { org.apache.commons.compress.archivers.tar.TarArchiveOutputStream(java.util.zip.GZIPOutputStream(f.outputStream())).use { o -> for ((n, kind, what) in l) {
        val e = org.apache.commons.compress.archivers.tar.TarArchiveEntry(n, kind); if (kind == '0'.code.toByte()) e.size = what.length.toLong() else e.linkName = what
        o.putArchiveEntry(e); if (kind == '0'.code.toByte()) o.write(what.toByteArray()); o.closeArchiveEntry() } } }
    @Test fun `an archive with links in it is left as it is`() = on { a ->
        val x = file(inside, "new.txt", 100); val plain = '0'.code.toByte()
        val soft = tarGz(File(card.root, "soft.tar.gz"), Triple("a.txt", plain, "one"), Triple("way", '2'.code.toByte(), "a.txt")); val hard = tarGz(File(card.root, "hard.tar.gz"), Triple("a.txt", plain, "one"), Triple("same.txt", '1'.code.toByte(), "a.txt"))
        val zip = File(card.root, "soft.zip"); org.apache.commons.compress.archivers.zip.ZipArchiveOutputStream(zip).use { o -> val e = org.apache.commons.compress.archivers.zip.ZipArchiveEntry("way"); e.unixMode = 41471; o.putArchiveEntry(e); o.write("a.txt".toByteArray()); o.closeArchiveEntry() }
        for ((f, k) in listOf(soft to Pack.TAR_GZ, hard to Pack.TAR_GZ, zip to Pack.ZIP)) { val was = sha(f); val o = a.pack(listOf(x), card.root, f.name, k, onto = f); assertEquals(f.name, Why.LINKS, o.failures.single().why); assertEquals(was, sha(f)); assertEquals(0, trash.list(card).size) }
        // without a link the same goes through
        val ok = tarGz(File(card.root, "ok.tar.gz"), Triple("a.txt", plain, "one")); assertTrue(a.pack(listOf(x), card.root, ok.name, Pack.TAR_GZ, onto = ok).ok); clean()
    }

    @Test fun `names that differ only in capitals are both kept`() = on { a ->
        val f = File(card.root, "case.zip"); java.util.zip.ZipOutputStream(f.outputStream()).use { o -> for (n in listOf("A.txt", "a.txt", "a (2).txt", "Data/x.txt", "data/X.txt", "data/y.txt", "Über.txt", "ÜBER.txt", "thing", "Thing/in.txt")) { o.putNextEntry(java.util.zip.ZipEntry(n)); o.write(n.toByteArray()); o.closeEntry() } }
        val want = mapOf("A.txt" to "A.txt", "a (2).txt" to "a.txt", "a (3).txt" to "a (2).txt", "Data/x.txt" to "Data/x.txt", "Data/X (2).txt" to "data/X.txt", "Data/y.txt" to "data/y.txt", "Über.txt" to "Über.txt", "ÜBER (2).txt" to "ÜBER.txt", "thing" to "thing", "Thing (2)/in.txt" to "Thing/in.txt")
        fun got(d: File) = d.walkTopDown().filter { it.isFile }.associate { it.relativeTo(d).path to it.readText() }
        val o = a.unpack(f, inside.root, "Out"); assertTrue(o.failures.toString(), o.ok); assertEquals(10, o.done); assertEquals(want, got(File(inside.root, "Out"))); File(inside.root, "Out").deleteRecursively()
        assertTrue(a.unpack(f, inside.root, null).ok); assertEquals(want, got(inside.root))
        // on such a storage no two of them are the same
        assertEquals(want.size, want.keys.map { java.text.Normalizer.normalize(it, java.text.Normalizer.Form.NFC).lowercase() }.toSet().size)
        // a hard link finds the file that got another name
        val t = tarGz(File(card.root, "h.tar.gz"), Triple("B.txt", '0'.code.toByte(), "big"), Triple("b.txt", '0'.code.toByte(), "small"), Triple("c.txt", '1'.code.toByte(), "b.txt")); assertTrue(a.unpack(t, inside.root, "H").ok); assertEquals(mapOf("B.txt" to "big", "b (2).txt" to "small", "c.txt" to "small"), got(File(inside.root, "H"))); clean()
    }

    @Test fun `packing stops cleanly when the storage is full`() = on(FullDisk(40_000)) { a -> file(inside, "a", 30_000); file(inside, "b", 30_000); assertEquals(Why.FULL, a.pack(listOf(File(inside.root, "a"), File(inside.root, "b")), card.root, "x.zip", Pack.ZIP).failures.single().why); assertEquals(0, tree(card.root).size); clean() }

    @Test fun `finds the parts and the name for the folder`() {
        assertEquals("Covers", Archives.title("Covers.part01.rar")); assertEquals("Covers", Archives.title("Covers.7z.001")); assertEquals("Covers pack", Archives.title("Covers pack.tar.gz")); assertEquals("x", Archives.title("x.r00")); assertTrue(Archives.isArchive("a.7z.001")); assertFalse(Archives.isArchive("a.001")); assertFalse(Archives.isArchive("rar"))
        assertEquals(2, Archives.part("a.part2.rar")); assertNull(Archives.part("a.rar"))
    }
}
