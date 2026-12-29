package app.hearth.woodpile.files

import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.nio.file.Files

class FinderTest {
    @Test fun `search finds names without their dots, hides the hidden, and leaves the trash alone`() = Bench().use { b ->
        val u = b.file(b.inside, "a/Übung Zwei.txt", 1); val h = b.file(b.inside, ".still/übung.txt", 1); val t = b.file(b.card, "Meine Übung.txt", 1); val gone = b.file(b.card, "Übung weg.txt", 1); b.mover.trash(listOf(gone))
        val r = listOf(b.inside.root, b.card.root)
        assertEquals("what begins with it comes first", listOf(u, t), Finder.find(r, "ubung", false)); assertEquals(setOf(u, t, h), Finder.find(r, "ÜBUNG", true).toSet()); assertEquals(listOf(u), Finder.find(r, "zwei üb", false)); assertEquals(emptyList<File>(), Finder.find(r, "  ", false))
    }
    @Test fun `a folder that links to itself does not catch the search`() = Bench().use { b ->
        val f = b.file(b.inside, "x/one.txt", 1); Files.createSymbolicLink(File(b.inside.root, "x/round").toPath(), b.inside.root.toPath()); assertEquals(listOf(f), Finder.find(listOf(b.inside.root), "one", false))
    }
    @Test fun `files that are there twice are the same to the last byte`() = Bench().use { b ->
        val a = b.file(b.inside, "a.bin", 300_000); val c = File(b.inside.root, "copy.bin"); a.copyTo(c); c.setLastModified(a.lastModified() + 60_000)
        val other = File(b.inside.root, "other.bin"); other.writeBytes(a.readBytes().also { it[299_999] = (it[299_999] + 1).toByte() }) // only the last byte differs
        val r = Finder.room(b.inside.root) { "x" }; assertEquals(900_000L, r.kinds["x"]); assertEquals(3, r.same.values.single().size); assertEquals("the older one stays", listOf(listOf(a, c)), Finder.twins(r.same)); assertEquals(3, r.biggest.size)
    }
}
