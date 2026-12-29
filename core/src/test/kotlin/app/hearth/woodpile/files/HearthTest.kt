package app.hearth.woodpile.files

import org.junit.Assert.*
import org.junit.Test
import java.io.File

class HearthTest {
    private fun Bench.make(v: Volume): File { file(v, "Hearth/suite.json", 30, 7); file(v, "Hearth/Roms/snes/a.sfc", 10); file(v, "Hearth/Saves/snes/a.srm", 10); file(v, "Hearth/Saves/Skewer/x", 10); file(v, "Hearth/Backups/hearth-backup-1.json", 5); return File(v.root, "Hearth") }

    @Test fun `the Hearth folder and suite json stay where they are`() = Bench().use { b ->
        val h = b.make(b.card); val s = File(h, "suite.json"); val was = tree(b.card.root)
        for (f in listOf(h, s)) {
            assertEquals(Why.HEARTH, b.mover.trash(listOf(f)).failures.single().why)
            assertEquals(Why.HEARTH, b.mover.move(listOf(f), b.inside.root).failures.single().why)
            assertEquals(Why.HEARTH, b.mover.move(listOf(f), b.dir(b.card, "zz")).failures.single().why); File(b.card.root, "zz").delete()
            try { b.mover.rename(f, "other"); fail() } catch (e: FileTrouble) { assertEquals(Why.HEARTH, e.why) }
        }
        // the name in other capitals is the same folder on Android
        assertTrue(b.hearth.fixed(File(b.card.root, "hearth/SUITE.json")))
        assertEquals(was, tree(b.card.root)); assertTrue(b.mover.copy(listOf(h), b.inside.root).ok)
    }

    @Test fun `suite json is never replaced`() = Bench().use { b ->
        val h = b.make(b.card); val s = sha(File(h, "suite.json")); val other = b.file(b.inside, "suite.json", 40)
        var asked: Clash? = null
        val o = b.mover.copy(listOf(other), h, ask = { asked = it; Answer(Choice.REPLACE) })
        assertFalse(asked!!.mayReplace); assertEquals(Why.HEARTH, o.failures.single().why); assertEquals(s, sha(File(h, "suite.json")))
        // not by an answer that counts for all either
        val x = b.file(b.inside, "In/a", 5, 1); val y = b.file(b.inside, "In/suite.json", 5, 2); b.file(b.card, "Hearth/a", 5, 3); var n = 0
        b.mover.copy(listOf(x, y), h, ask = { n++; Answer(if (it.mayReplace) Choice.REPLACE else Choice.SKIP, true) }); assertEquals(2, n); assertEquals(s, sha(File(h, "suite.json")))
        // nor by putting two Hearth folders together
        val h2 = b.make(b.inside); File(h2, "suite.json").writeText("other"); b.mover.copy(listOf(h2), b.card.root, ask = { Answer(if (it.mayReplace) Choice.REPLACE else Choice.SKIP) }); assertEquals(s, sha(File(h, "suite.json")))
    }

    @Test fun `everything else in it can be deleted when asked for, and says whose it is`() = Bench().use { b ->
        val h = b.make(b.card); val f = File(h, "Saves/snes")
        assertEquals("Cauldron", b.hearth.ownerOf(f)); assertEquals("Skewer", b.hearth.ownerOf(File(h, "Saves/Skewer/x"))); assertEquals("", b.hearth.ownerOf(File(h, "Saves"))); assertEquals("Hearth", b.hearth.ownerOf(File(h, "Backups/hearth-backup-1.json")))
        assertNull(b.hearth.ownerOf(File(h, "Roms/snes"))); assertNull(b.hearth.ownerOf(File(b.card.root, "x"))); assertNotNull(b.hearth.folderOf(f))
        assertTrue(b.mover.trash(listOf(f)).ok); assertFalse(f.exists()); assertFalse("the trash is outside the Hearth folder", b.trash.list(b.card).single().file.path.contains("/Hearth/"))
    }

    @Test fun `a folder that is only called Hearth is a folder like any other`() = Bench().use { b ->
        val f = b.file(b.inside, "Hearth/fireplace.jpg").parentFile; assertFalse(b.hearth.fixed(f)); assertTrue(b.mover.trash(listOf(f)).ok)
    }
}
