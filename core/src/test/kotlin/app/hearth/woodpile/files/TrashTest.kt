package app.hearth.woodpile.files

import org.junit.Assert.*
import org.junit.Test
import java.io.File

class TrashTest {
    private val day = 24 * 3600_000L

    @Test fun `deleting and restoring, files and folders, on both storages`() = Bench().use { b ->
        for (v in listOf(b.inside, b.card)) {
            b.file(v, "D/x/a.bin", 5000); val f = b.file(v, "D/ä 🔥.txt", 7); val was = tree(v.root)
            val o = b.mover.trash(listOf(f, File(v.root, "D/x"))); assertTrue(o.ok); assertEquals(2, o.done); assertFalse(f.exists())
            assertTrue(File(v.root, ".woodpile-trash/.nomedia").exists())
            val l = b.trash.list(v); assertEquals(setOf(f.path, File(v.root, "D/x").path), l.map { it.origin }.toSet()); assertEquals(setOf(7L, 5000L), l.map { it.bytes }.toSet()); assertEquals(setOf(true, false), l.map { it.folder }.toSet())
            val r = b.mover.restore(l); assertTrue(r.ok); assertEquals(was, tree(v.root)); assertEquals(emptyList<TrashItem>(), b.trash.list(v)); assertEquals(listOf(".nomedia"), b.trash.folder(v).list()!!.toList())
        }
    }

    @Test fun `a very long name fits into the trash and back`() = Bench().use { b ->
        val f = b.file(b.inside, "ä".repeat(127) + "x", 5); b.mover.trash(listOf(f)).also { assertTrue(it.failures.toString(), it.ok) }; assertTrue(b.mover.restore(b.trash.list(b.inside)).ok); assertTrue(f.exists())
    }

    @Test fun `the old folder is gone, so it is made again`() = Bench().use { b ->
        val f = b.file(b.card, "Far/away/a.txt", 9); val s = sha(f); b.mover.trash(listOf(f)); File(b.card.root, "Far").deleteRecursively()
        assertTrue(b.mover.restore(b.trash.list(b.card)).ok); assertEquals(s, sha(f))
    }

    @Test fun `a file stands where the old folder was`() = Bench().use { b ->
        val f = b.file(b.card, "Far/a.txt", 9); val s = sha(f); b.mover.trash(listOf(f)); File(b.card.root, "Far").delete(); b.file(b.card, "Far", 3)
        val o = b.mover.restore(b.trash.list(b.card)); assertTrue(o.ok); assertEquals(s, sha(File(b.card.root, "a.txt")))
    }

    @Test fun `the old name is taken`() {
        for (c in listOf(Choice.KEEP_BOTH, Choice.REPLACE, Choice.SKIP)) Bench().use { b ->
            val f = b.file(b.inside, "a.txt", 9, 1); val old = sha(f); b.mover.trash(listOf(f)); b.file(b.inside, "a.txt", 9, 2); val new = sha(f)
            val o = b.mover.restore(b.trash.list(b.inside), ask = { assertEquals(f, it.there); Answer(c) }); assertTrue(o.ok)
            when (c) {
                Choice.KEEP_BOTH -> { assertEquals(new, sha(f)); assertEquals(old, sha(File(b.inside.root, "a (2).txt"))) }
                Choice.REPLACE -> { assertEquals(old, sha(f)); assertEquals(new, sha(b.trash.list(b.inside).single().file)) }
                else -> { assertEquals(new, sha(f)); assertEquals(old, sha(b.trash.list(b.inside).single().file)); assertEquals(1, o.skipped) }
            }
        }
    }

    @Test fun `after 30 days it goes, not a moment before`() = Bench().use { b ->
        val t = b.time; b.mover.trash(listOf(b.file(b.inside, "a"))); b.time = t + day; b.mover.trash(listOf(b.file(b.card, "b")))
        b.time = t + 30 * day - 1; assertEquals(0, b.trash.sweep(listOf(b.inside, b.card), t + 29 * day).gone)
        b.time = t + 30 * day; assertEquals(1, b.trash.sweep(listOf(b.inside, b.card), t + 29 * day).gone); assertEquals(0, b.trash.list(b.inside).size); assertEquals(1, b.trash.list(b.card).size)
        b.time = t + 31 * day; assertEquals(1, b.trash.sweep(listOf(b.inside, b.card), t + 30 * day).gone)
    }

    @Test fun `a wrong clock never empties the trash`() = Bench().use { b ->
        val t = b.time
        // the clock was wrong when it was deleted, and is right now
        b.time = 1000; b.mover.trash(listOf(b.file(b.inside, "early"))); b.time = t; assertEquals(0, b.trash.sweep(listOf(b.inside), t - day).gone); assertEquals(1, b.trash.list(b.inside).size)
        b.time = t + 29 * day; assertEquals(0, b.trash.sweep(listOf(b.inside), t + 28 * day).gone)
        // the clock leaps ahead by years
        b.time = t + 4000 * day; assertEquals(0, b.trash.sweep(listOf(b.inside), t + 29 * day).gone); assertEquals(1, b.trash.list(b.inside).size)
        // and is back at 1970
        b.time = 5; assertEquals(0, b.trash.sweep(listOf(b.inside), t).gone); assertEquals(1, b.trash.list(b.inside).size)
    }

    @Test fun `after a leap of the clock everything stays at least seven more days`() = Bench().use { b ->
        val v = listOf(b.inside); var last = b.time; var hold = 0L; var gone = 0
        fun look(at: Long) { b.time = at; val r = b.trash.sweep(v, last, hold); last = at; hold = r.hold; gone = r.gone }
        val t = b.time; b.mover.trash(listOf(b.file(b.inside, "just now")))
        // the clock leaps by 40 days, and Woodpile looks every day from then on
        val leap = t + 40 * day; for (d in 0..6) { look(leap + d * day); assertEquals("day $d after the leap", 0, gone) }
        look(leap + 7 * day - 1); assertEquals(0, gone); assertEquals(1, b.trash.list(b.inside).size)
        look(leap + 7 * day); assertEquals(1, gone)
        // a second leap while it waits starts the seven days again
        last = b.time; hold = 0; val u = b.time; b.mover.trash(listOf(b.file(b.inside, "again")))
        look(u + 31 * day); look(u + 70 * day); look(u + 76 * day); assertEquals(1, b.trash.list(b.inside).size); look(u + 77 * day); assertEquals(1, gone)
        // the clock ran years ahead and is right again: also a leap, and the wait is counted from today, not from then
        val w = b.time; b.mover.trash(listOf(b.file(b.inside, "back"))); look(w + 2000 * day); look(w + 29 * day); assertEquals(0, gone); look(w + 31 * day); assertEquals(0, gone); look(w + 36 * day); assertEquals(1, gone)
        // nobody knows when it was looked at last: it waits too
        val x = b.time; b.mover.trash(listOf(b.file(b.inside, "old"))); b.time = x + 60 * day; assertEquals(Swept(0, x + 67 * day), b.trash.sweep(v, 0))
    }

    @Test fun `a broken note loses nothing`() = Bench().use { b ->
        val f = b.file(b.inside, "D/a.txt", 9); val s = sha(f); b.mover.trash(listOf(f)); val i = b.trash.list(b.inside).single(); File(b.trash.folder(b.inside), i.id + ".json").writeText("{")
        val j = b.trash.list(b.inside).single(); assertEquals("", j.origin); assertTrue(b.mover.restore(listOf(j)).ok); assertEquals(s, sha(File(b.inside.root, "a.txt")))
    }

    @Test fun `emptying deletes for good, and only what is in the trash`() = Bench().use { b ->
        val keep = b.file(b.inside, "keep"); b.mover.trash(listOf(b.file(b.inside, "x/a"), b.file(b.card, "b"))); val l = b.trash.list(b.inside) + b.trash.list(b.card)
        assertEquals(2, b.mover.empty(l).done); assertTrue(keep.exists()); assertEquals(0, b.trash.list(b.inside).size + b.trash.list(b.card).size)
        // the trash itself and what is in it can't be thrown away again
        b.mover.trash(listOf(b.file(b.inside, "y"))); assertEquals(Why.NOT_ALLOWED, b.mover.trash(listOf(b.trash.list(b.inside).single().file)).failures.single().why)
        assertEquals(Why.NOT_ALLOWED, b.mover.trash(listOf(b.inside.root)).failures.single().why)
    }

    @Test fun `the card is out`() { val d = VanishingDisk(Long.MAX_VALUE); Bench(d).use { b ->
        d.gone = b.card.root; val f = b.file(b.card, "a"); val g = b.file(b.card, "g"); b.mover.trash(listOf(g)); val i = b.trash.list(b.card).single(); d.out = true
        assertEquals(Why.GONE, b.mover.trash(listOf(f)).failures.single().why); assertEquals(Why.GONE, b.mover.restore(listOf(i)).failures.single().why); assertTrue(f.exists()); assertTrue(i.file.exists())
    } }
}
