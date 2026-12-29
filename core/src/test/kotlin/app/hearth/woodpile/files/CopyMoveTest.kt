package app.hearth.woodpile.files

import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.nio.file.Files

class CopyMoveTest {
    private fun both(f: Bench.(Volume, Volume) -> Unit) { Bench().use { it.f(it.inside, it.card) }; Bench().use { it.f(it.card, it.inside) } }

    @Test fun `the two storages of these tests really are two`() = Bench().use { b ->
        assertNotEquals(Files.getFileStore(b.inside.root.toPath()), Files.getFileStore(b.card.root.toPath()))
    }

    @Test fun `copies files and folders between storages, with times and empty folders`() = both { from, to ->
        val a = file(from, "Games/Super Metroid.sfc", 3_500_000); file(from, "Games/more/deep/notes.txt", 12); dir(from, "Games/empty"); file(from, "Games/zero", 0)
        a.setLastModified(1_700_000_000_000)
        val was = tree(from.root)
        val steps = mutableListOf<Progress>()
        val o = mover.copy(listOf(File(from.root, "Games")), to.root) { steps += it }
        assertTrue(o.ok); assertEquals(1, o.done); assertEquals(listOf(File(to.root, "Games")), o.made)
        assertEquals(was, tree(from.root)); assertEquals(was, tree(to.root))
        assertEquals(1_700_000_000_000, File(to.root, "Games/Super Metroid.sfc").lastModified())
        assertEquals(emptyList<File>(), leftovers(from, to)); assertEquals(0, notes.list()!!.size)
        val end = steps.last(); assertEquals(1f, end.share!!, 0f); assertEquals(3, end.filesTotal); assertEquals(3_500_012L, end.bytesTotal)
        assertTrue("only full at the end", steps.dropLast(1).none { it.bytes >= it.bytesTotal && it.files < it.filesTotal })
        assertTrue(steps.zipWithNext().all { (x, y) -> y.bytes >= x.bytes })
    }

    @Test fun `moves between storages, and the original is gone only then`() = both { from, to ->
        file(from, "A/one.bin", 2_000_000); file(from, "A/b/two.bin", 5); val single = file(from, "three.bin", 900_000)
        val was = tree(from.root)
        val o = mover.move(listOf(File(from.root, "A"), single), to.root)
        assertTrue(o.failures.toString(), o.ok); assertEquals(was, tree(to.root)); assertEquals(emptyMap<String, String>(), tree(from.root)); assertEquals(emptyList<File>(), leftovers(from, to))
    }

    @Test fun `moves on the same storage without copying`() = Bench().use { b ->
        val f = b.big(b.inside, "A/huge.iso", 6L shl 30); val d = b.dir(b.inside, "B"); val key = Files.getAttribute(f.toPath(), "unix:ino")
        val t = System.nanoTime(); assertTrue(b.mover.move(listOf(f), d).ok); assertTrue(System.nanoTime() - t < 2_000_000_000)
        assertFalse(f.exists()); assertEquals(key, Files.getAttribute(File(d, "huge.iso").toPath(), "unix:ino"))
    }

    @Test fun `killed while a note was being written, nothing of it stays`() { val d = java.nio.file.Files.createTempDirectory("notes").toFile()
        val j = Journal(d); j.begin("copy"); File(d, ".job-1-1.json.new").writeText("{\"wh"); File(d, "another file").writeText("x")
        org.junit.Assert.assertEquals(listOf("copy"), j.recover()); org.junit.Assert.assertEquals(listOf("another file"), d.list()!!.toList()); d.deleteRecursively() }
    @Test fun `killed between the two steps of changing capitals, the old name comes back`() = Bench().use { b ->
        val f = b.file(b.inside, "readme.txt"); val was = sha(f); val between = File(b.inside.root, "readme.txt (renaming)"); f.renameTo(between)
        b.journal.begin("rename").aside(Journal.Aside(between.path, f.path)); assertEquals(listOf("rename"), b.journal.recover()); assertEquals(was, sha(f)); assertFalse(between.exists()); assertEquals(0, b.notes.list()!!.size)
    }

    @Test fun `copies a file over 4 GB`() = Bench().use { b ->
        val size = (4L shl 30) + 12_345; val f = b.big(b.inside, "Speedrun.mkv", size); val d = b.dir(b.inside, "Copy")
        val o = b.mover.copy(listOf(f), d); assertTrue(o.failures.toString(), o.ok)
        val c = File(d, "Speedrun.mkv"); assertEquals(size, c.length())
        java.io.RandomAccessFile(c, "r").use { r ->
            fun at(p: Long, n: Int) = ByteArray(n).also { r.seek(p); r.readFully(it) }.decodeToString()
            assertEquals("start", at(0, 5)); assertEquals("middle", at(size / 2, 6)); assertEquals("end", at(size - 3, 3))
        }
    }

    @Test fun `copies and moves a folder with 10,000 files`() = Bench().use { b ->
        val d = b.dir(b.inside, "Many"); repeat(10_000) { File(d, "file $it.txt").writeText("$it") }
        assertTrue(b.mover.copy(listOf(d), b.card.root).ok); val c = File(b.card.root, "Many")
        assertEquals(10_000, c.list()!!.size); assertEquals("9876", File(c, "file 9876.txt").readText())
        val back = b.dir(b.inside, "Back"); assertTrue(b.mover.move(listOf(c), back).ok)
        assertFalse(c.exists()); assertEquals(tree(d), tree(File(back, "Many")))
    }

    @Test fun `keeps very long names, umlauts, emoji and hidden files`() = both { from, to ->
        val names = listOf("ä".repeat(125) + ".txt", "Grüße aus Wien.txt", "🔥🪵👨‍👩‍👧 party.png", ".hidden", ".nomedia", "a'b \$(rm -rf) `x`.txt", "no ending", " leading", "x".repeat(255), "日本語のゲーム.zip")
        names.forEach { file(from, "In/$it", 10) }; val was = tree(from.root)
        assertTrue(mover.copy(listOf(File(from.root, "In")), to.root).ok); assertEquals(was, tree(to.root))
        val single = mover.copy(names.map { File(from.root, "In/$it") }, dir(to, "Single")); assertTrue(single.failures.toString(), single.ok); assertEquals(names.toSet(), File(to.root, "Single").list()!!.toSet())
        // the same names again: each gets a free one that still fits
        assertTrue(mover.copy(names.map { File(from.root, "In/$it") }, File(to.root, "Single")).ok)
        val now = File(to.root, "Single").list()!!; assertEquals(names.size * 2, now.size); assertTrue(now.all { it.toByteArray().size <= 255 })
    }

    @Test fun `a taken name is asked for, and keep both keeps both`() = both { from, to ->
        val n = file(from, "save.zip", 50, 1); val old = file(to, "save.zip", 60, 2); val was = sha(old)
        var asked: Clash? = null
        val o = mover.copy(listOf(n), to.root, ask = { asked = it; Answer(Choice.KEEP_BOTH) })
        assertTrue(o.ok); assertEquals(old, asked!!.there); assertEquals(n, asked!!.coming); assertTrue(asked!!.mayReplace)
        assertEquals(was, sha(old)); assertEquals(sha(n), sha(File(to.root, "save (2).zip"))); assertEquals(listOf(File(to.root, "save (2).zip")), o.made)
    }

    @Test fun `replacing puts the old one into the trash`() = both { from, to ->
        for (move in listOf(false, true)) {
            val n = file(from, "save.zip", 50, 1); val sum = sha(n); val old = file(to, "save.zip", 60, 2); val was = sha(old)
            val o = if (move) mover.move(listOf(n), to.root, ask = { Answer(Choice.REPLACE) }) else mover.copy(listOf(n), to.root, ask = { Answer(Choice.REPLACE) })
            assertTrue(o.failures.toString(), o.ok); assertEquals(sum, sha(old)); assertEquals(!move, n.exists())
            val t = trash.list(to).first(); assertEquals(was, sha(t.file)); assertEquals(old.path, t.origin); trash.remove(t)
        }
    }

    @Test fun `skipping leaves both where they are, also when moving`() = both { from, to ->
        val n = file(from, "save.zip", 50, 1); val old = file(to, "save.zip", 60, 2); val x = sha(n); val y = sha(old)
        val o = mover.move(listOf(n), to.root, ask = { Answer(Choice.SKIP) })
        assertEquals(1, o.skipped); assertEquals(0, o.done); assertEquals(x, sha(n)); assertEquals(y, sha(old))
    }

    @Test fun `one answer can count for all the others`() = both { from, to ->
        val l = (1..5).map { file(from, "f$it", 10, it) }; l.forEach { file(to, it.name, 10, 99) }
        var asked = 0; val left = mutableListOf<Int>()
        assertTrue(mover.copy(l, to.root, ask = { asked++; left += it.others; Answer(Choice.SKIP, forAll = asked == 2) }).ok)
        assertEquals(2, asked); assertEquals(listOf(4, 3), left)
    }

    @Test fun `two folders with one name are put together, file by file`() = both { from, to ->
        file(from, "S/a", 10, 1); file(from, "S/new/b", 10, 2); file(to, "S/a", 10, 3); file(to, "S/old", 10, 4)
        val asked = mutableListOf<Clash>()
        val o = mover.move(listOf(File(from.root, "S")), to.root, ask = { asked += it; Answer(if (it.folders) Choice.REPLACE else Choice.KEEP_BOTH) })
        assertTrue(o.failures.toString(), o.ok); assertEquals(listOf(true, false), asked.map { it.folders })
        assertEquals(setOf("a", "a (2)", "new", "new/b", "old"), tree(File(to.root, "S")).keys); assertFalse(File(from.root, "S").exists())
    }

    @Test fun `a folder with one name can be kept beside the other`() = both { from, to ->
        file(from, "S/a", 10, 1); file(to, "S/a", 10, 3)
        assertTrue(mover.copy(listOf(File(from.root, "S")), to.root).ok); assertEquals(tree(File(from.root, "S")), tree(File(to.root, "S (2)")))
    }

    @Test fun `two marked files with one name, from two folders`() = both { from, to ->
        val a = file(from, "1/x.txt", 10, 1); val b = file(from, "2/x.txt", 10, 2)
        assertTrue(mover.move(listOf(a, b), to.root).ok); assertEquals(setOf("x.txt", "x (2).txt"), to.root.list()!!.toSet())
    }

    @Test fun `copying into its own folder makes a second one, moving there is refused`() = Bench().use { b ->
        val f = b.file(b.inside, "a.tar.gz", 20)
        assertTrue(b.mover.copy(listOf(f), b.inside.root, ask = { error("no question") }).ok); assertEquals(sha(f), sha(File(b.inside.root, "a (2).tar.gz")))
        assertEquals(Why.SAME_PLACE, b.mover.move(listOf(f), b.inside.root).failures.single().why); assertTrue(f.exists())
    }

    @Test fun `a folder never goes into itself`() = Bench().use { b ->
        b.file(b.inside, "A/b/c.txt"); val a = File(b.inside.root, "A"); val was = tree(b.inside.root)
        Files.createSymbolicLink(File(b.inside.root, "way").toPath(), File(a, "b").toPath())
        for (to in listOf(a, File(a, "b"), File(b.inside.root, "way"))) for (move in listOf(false, true)) {
            val o = if (move) b.mover.move(listOf(a), to) else b.mover.copy(listOf(a), to)
            assertEquals(Why.INTO_ITSELF, o.failures.single().why)
        }
        File(b.inside.root, "way").delete(); assertEquals(was, tree(b.inside.root))
    }

    @Test fun `links are copied as links and never followed`() = Bench().use { b ->
        val f = b.file(b.inside, "real/x"); val d = b.dir(b.inside, "L"); Files.createSymbolicLink(File(d, "up").toPath(), b.inside.root.toPath())
        assertTrue(b.mover.move(listOf(d), b.card.root).ok); assertTrue(Files.isSymbolicLink(File(b.card.root, "L/up").toPath())); assertTrue(f.exists())
    }

    @Test fun `renames, also only the capitals, and refuses what can't be`() = Bench().use { b ->
        val f = b.file(b.inside, "old.txt"); val s = sha(f); val g = b.mover.rename(f, "Neu 🔥.txt"); assertEquals(s, sha(g)); assertFalse(f.exists())
        assertEquals("NEU 🔥.txt", b.mover.rename(g, "NEU 🔥.txt").name)
        b.file(b.inside, "taken"); val h = b.file(b.inside, "mine")
        for ((n, w) in listOf("taken" to Why.SAME_PLACE, "a/b" to Why.NAME, "" to Why.NAME, ".." to Why.NAME, "x?" to Why.NAME, "ä".repeat(128) to Why.NAME))
            try { b.mover.rename(h, n); fail(n) } catch (e: FileTrouble) { assertEquals(n, w, e.why) }
        assertTrue(h.exists())
        try { b.mover.rename(File(b.inside.root, "nothing"), "x"); fail() } catch (e: FileTrouble) { assertEquals(Why.MISSING, e.why) }
    }

    @Test fun `random trees arrive the same, copied and moved`() {
        for (seed in 1..12) Bench().use { b ->
            val r = kotlin.random.Random(seed)
            repeat(60) { b.file(b.inside, (0..r.nextInt(4)).joinToString("/") { "d${r.nextInt(3)}x" } + "/f${it}", if (r.nextInt(8) == 0) r.nextInt(3_000_000) else r.nextInt(5000), it * seed) }
            val was = tree(b.inside.root); val top = b.inside.root.listFiles()!!.toList()
            assertTrue(b.mover.copy(top, b.card.root).ok); assertEquals(was, tree(b.card.root))
            val d = b.dir(b.card, "zz"); assertTrue(b.mover.move(top, d).ok); assertEquals(was, tree(d)); assertEquals(0, b.inside.root.listFiles()!!.size)
        }
    }
}
