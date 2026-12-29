package app.hearth.woodpile.files

import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

/** The storage is full, the card goes, the app is stopped or killed: the original is always there and complete. */
class TroubleTest {
    @Test fun `too little room is said before anything is written`() = Bench(FullDisk(Long.MAX_VALUE, says = 999)).use { b ->
        val f = b.file(b.inside, "a", 1000); val o = b.mover.move(listOf(f), b.card.root)
        assertEquals(Why.FULL, o.failures.single().why); assertTrue(f.exists()); assertEquals(0, b.card.root.list()!!.size)
    }

    @Test fun `the storage gets full halfway`() {
        for (room in listOf(0L, 1_500_000L, 2_500_000L, 4_000_000L)) for (move in listOf(true, false)) Bench(FullDisk(room)).use { b ->
            b.file(b.inside, "S/a", 1_200_000); b.file(b.inside, "S/b", 1_200_000); b.file(b.inside, "S/c", 1_200_000); val single = b.file(b.inside, "d", 2_000_000)
            val was = tree(b.inside.root); val l = listOf(File(b.inside.root, "S"), single)
            val o = if (move) b.mover.move(l, b.card.root) else b.mover.copy(l, b.card.root)
            assertEquals(Why.FULL, o.failures.single().why)
            assertEquals("everything is somewhere, complete", was, tree(b.inside.root) + tree(b.card.root))
            assertTrue(tree(b.card.root).all { was[it.key] == it.value }); assertEquals(emptyList<File>(), leftovers(b.inside, b.card))
            if (tree(b.card.root).containsKey("S")) assertEquals(3, File(b.card.root, "S").list()!!.size)
        }
    }

    @Test fun `a really full storage`() {
        assumeTrue("needs a small storage", Bench.smallRoot != null)
        Bench(object : Disk() { override fun free(dir: java.nio.file.Path) = Long.MAX_VALUE }, small = true).use { b ->
            val room = b.card.root.usableSpace; repeat(6) { b.file(b.inside, "S/$it", (room / 4).toInt()) }
            val was = tree(b.inside.root); val o = b.mover.move(listOf(File(b.inside.root, "S")), b.card.root)
            assertEquals(Why.FULL, o.failures.single().why); assertEquals(was, tree(b.inside.root)); assertEquals(0, tree(b.card.root).size); assertEquals(emptyList<File>(), leftovers(b.card))
        }
    }

    @Test fun `the card disappears while it is written to, and nothing is deleted`() {
        for (after in listOf(0L, 1_000_000L, 3_000_000L)) for (move in listOf(true, false)) {
            val d = VanishingDisk(after); Bench(d).use { b ->
                d.gone = b.card.root; repeat(4) { b.file(b.inside, "S/$it", 1_000_000) }; val was = tree(b.inside.root)
                val o = if (move) b.mover.move(listOf(File(b.inside.root, "S")), b.card.root) else b.mover.copy(listOf(File(b.inside.root, "S")), b.card.root)
                assertEquals(Why.GONE, o.failures.single().why); assertEquals(was, tree(b.inside.root)); assertFalse(File(b.card.root, "S").exists())
            }
        }
    }

    @Test fun `the card disappears while it is read from`() { val d = VanishingDisk(2_000_000); Bench(d).use { b ->
        d.gone = b.card.root; repeat(4) { b.file(b.card, "S/$it", 1_000_000) }; val was = tree(b.card.root)
        val o = b.mover.move(listOf(File(b.card.root, "S")), b.inside.root)
        assertEquals(Why.GONE, o.failures.single().why); assertEquals(was, tree(b.card.root)); assertEquals(0, tree(b.inside.root).size); assertEquals(emptyList<File>(), leftovers(b.inside))
    } }

    @Test fun `what lay on the card unfinished goes once it is back`() { val d = VanishingDisk(1_000_000); Bench(d).use { b ->
        d.gone = b.card.root; b.file(b.inside, "a", 1_500_000)
        // the card is out: nothing on it can be cleared away
        val work = File(b.card.root, Journal.PRE + "x" + Journal.POST); val n = b.journal.begin("copy"); val t = n.temp(b.card.root.toPath()); Files.createDirectory(t); File(t.toFile(), "1").writeText("half"); work.delete()
        d.out = true; assertEquals(emptyList<String>(), b.journal.recover()); assertTrue(t.toFile().exists())
        d.out = false; assertEquals(listOf("copy"), b.journal.recover()); assertFalse(t.toFile().exists()); assertEquals(emptyList<String>(), b.journal.recover())
    } }

    @Test fun `a copy that differs never counts, and the original stays`() { val d = LyingDisk(); Bench(d).use { b ->
        b.file(b.inside, "S/a", 5000); val f = b.file(b.inside, "f", 5000); val was = tree(b.inside.root)
        val o = b.mover.move(listOf(File(b.inside.root, "S"), f), b.card.root)
        assertEquals(setOf(Why.NOT_THE_SAME), o.failures.map { it.why }.toSet()); assertEquals(was, tree(b.inside.root)); assertFalse(File(b.card.root, "f").exists()); assertFalse(File(b.card.root, "S/a").exists())
    } }

    @Test fun `a file that changes while it is copied is not taken over`() {
        lateinit var f: File; var once = true
        Bench(object : Disk() { override fun wrote(path: java.nio.file.Path, bytes: Long) { if (once) { once = false; f.appendText("more") } } }).use { b ->
            f = b.file(b.inside, "growing", 3_000_000); val o = b.mover.move(listOf(f), b.card.root)
            assertEquals(Why.CHANGED, o.failures.single().why); assertEquals(3_000_004L, f.length()); assertEquals(0, tree(b.card.root).size)
        }
    }

    @Test fun `stopping leaves no half file and keeps the originals`() {
        for (at in 1..12) { val stop = Stopper(); var n = 0
            Bench(object : Disk() { override fun wrote(path: java.nio.file.Path, bytes: Long) { if (++n == at) stop.stop() } }).use { b ->
                repeat(5) { b.file(b.inside, "S/$it", 1_500_000) }; val x = b.file(b.inside, "x", 10); val was = tree(b.inside.root)
                val o = b.mover.move(listOf(x, File(b.inside.root, "S")), b.card.root, stop)
                val both = tree(b.inside.root) + tree(b.card.root); assertEquals(was, both); assertEquals(emptyList<File>(), leftovers(b.inside, b.card))
                if (at <= 11) assertTrue(o.stopped)
            } }
    }

    @Test fun `what can't be read is named, the rest is copied`() = Bench().use { b ->
        val bad = b.file(b.inside, "S/bad", 10); b.file(b.inside, "S/good", 10)
        val p = ProcessBuilder("mkfifo", File(b.inside.root, "S/pipe").path).start().waitFor(); assertEquals(0, p)
        val o = b.mover.move(listOf(File(b.inside.root, "S")), b.card.root)
        assertTrue(o.failures.any { it.path.endsWith("pipe") }); assertTrue(File(b.card.root, "S/good").exists()); assertTrue(File(b.inside.root, "S/pipe").exists()); assertFalse(bad.exists())
    }

    /** The app is killed for real: another process does the job and gets the hardest signal there is, at many different moments. */
    @Test fun `killed at any moment, nothing is lost`() {
        var caught = 0
        for (ms in (0..13).map { it * 45L + 5 }) Bench().use { b ->
            repeat(6) { b.file(b.inside, "S/d$it/f", 700_000, it) }; b.file(b.inside, "one", 900_000); b.file(b.card, "one", 800_000, 5); val old = sha(File(b.card.root, "one"))
            val was = tree(b.inside.root)
            val java = File(System.getProperty("java.home"), "bin/java").path
            val p = ProcessBuilder(java, "-Xshare:auto", "-cp", System.getProperty("java.class.path"), "app.hearth.woodpile.files.KilledKt", b.inside.root.path, b.card.root.path, b.notes.path).redirectError(ProcessBuilder.Redirect.INHERIT).start()
            assertEquals("ready", p.inputStream.bufferedReader().readLine()); Thread.sleep(ms); p.destroyForcibly().waitFor()
            val before = tree(b.card.root).filterKeys { !it.contains(Journal.PRE) }
            assertTrue("no half file under a real name", before.all { (k, v) -> was[k] == v || k == "one" && v == old })
            if (b.notes.list().orEmpty().any { it.startsWith("job-") }) { caught++; assertEquals(listOf("move"), b.journal.recover()) }
            assertEquals(emptyList<File>(), leftovers(b.inside, b.card))
            val now = tree(b.inside.root); val there = tree(b.card.root)
            for ((k, v) in was) assertTrue("$k is somewhere", now[k] == v || there[k] == v)
            // the file that was to be replaced is there or in the trash
            assertTrue(there["one"] == old || b.trash.list(b.card).any { sha(it.file) == old })
            assertTrue("one is never missing on the card", there.containsKey("one"))
        }
        assertTrue("some of them must have hit the middle of the work, not $caught", caught >= 3)
    }
}
