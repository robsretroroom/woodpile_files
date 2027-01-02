package app.hearth.woodpile

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import app.hearth.woodpile.files.Progress
import app.hearth.woodpile.firelight.*
import app.hearth.woodpile.ui.*
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.*
import org.junit.Test
import org.robolectric.annotation.Config
import java.io.File

/** "Share" and "Open with" in a window of our own. */
class ShareTest : Shots() {
    private val downloads get() = File(pile.card.root, "Download"); private val lake get() = File(pile.inner.root, "Pictures/Lake.png"); private val film get() = File(pile.inner.root, "Movies/Holiday.mkv")
    private val u get() = org.robolectric.RuntimeEnvironment.getApplication().resources.displayMetrics.let { unit(it.widthPixels.toFloat(), it.heightPixels.toFloat(), it.density) }
    private val screen get() = rule.onRoot().fetchSemanticsNode().boundsInRoot
    private fun tap(at: Offset) { rule.onRoot().performTouchInput { click(at) }; settle(80) }
    private fun nodes(m: SemanticsMatcher) = rule.onAllNodes(m, useUnmergedTree = true).fetchSemanticsNodes().filter { it.layoutInfo.isPlaced && it.boundsInRoot.width > 0 }
    @Suppress("UNCHECKED_CAST") private fun <T> without(f: () -> T): T { val v = FireController::class.java.declaredFields.first { it.name.startsWith("inUse") }.apply { isAccessible = true }.get(FireController) as androidx.compose.runtime.MutableState<Boolean>; val was = v.value; v.value = false; try { return f() } finally { v.value = was } }
    private val notes get() = File(downloads, "Notes.txt"); private fun apps(vararg n: String) { pile.apps = n.map(::taker) }
    private fun ask(l: List<File>, open: Boolean) { on { it.handOver(l, open) }; settle() }
    private val w get() = app.top as ShareWindow
    private fun names() = w.focus.places.filterKeys { it.startsWith("s:") }.toList().sortedBy { it.first.drop(2).toInt() }.map { (_, r) -> nodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Text)).first { r.contains(it.boundsInRoot.center) }.config[SemanticsProperties.Text].single().text }

    @Test fun theOneUsedLastComesFirst() { apps("zebra", "Apple", "mango"); open(); on { it.showFolder(downloads, notes) }; press(Btn.X, Btn.A); assertEquals("s:0", at); assertEquals(listOf("Apple", "mango", "zebra", "Android’s menu"), names()); assertEquals(1, nodes(SemanticsMatcher("its name") { n -> n.config.getOrNull(SemanticsProperties.Text)?.any { it.text == "Notes.txt" } == true && n.boundsInRoot.center.y < w.focus.places["s:0"]!!.top }).size)
        assertEquals(listOf("A Select", "B Back"), w.hints.map { it.btn.name + " " + it.word }); press(Btn.RIGHT, Btn.RIGHT, Btn.A); assertEquals(listOf("open Notes.txt with zebra"), pile.asked); assertTrue("the focus is where it was", app.top is FolderScreen && (app.screen as FolderScreen).entry()!!.file == notes)
        ask(listOf(notes), true); assertEquals(listOf("zebra", "Apple", "mango", "Android’s menu"), names()); press(Btn.B); ask(listOf(File(downloads, "Manual G2.pdf")), true); assertEquals("another kind of file", "Apple", names()[0]); press(Btn.B); ask(listOf(notes), false); assertEquals("sharing is another thing", "Apple", names()[0]); press(Btn.RIGHT, Btn.A); ask(listOf(File(downloads, "Manual G2.pdf"), notes), false); assertEquals("the same for whatever is shared", "mango", names()[0]); press(Btn.B)
        assertEquals(mapOf(Kind.mime("a.txt") to "x/zebra"), app.s.lastOpen); assertEquals("x/mango", app.s.lastShare); assertFalse("never in the backup", "x/" in Backups.text(app.s)) }
    /** No app: the words of until now, and no window. */
    @Test fun none() { pile.apps = emptyList(); open(); on { it.showFolder(downloads, notes) }; press(Btn.X, Btn.A); assertTrue(app.top is FolderScreen); assertEquals("No app opens this kind of file", app.note?.text); ask(listOf(notes), false); assertEquals("No app takes this", app.note?.text); assertTrue(app.overlays.isEmpty()); assertTrue(pile.asked.isEmpty()) }
    @Test fun androidsMenuIsTheLast() { apps("One"); open(); ask(listOf(notes), false); press(Btn.RIGHT, Btn.A); assertEquals(listOf("share 1"), pile.asked); assertTrue(app.overlays.isEmpty()); assertEquals("it is no app", "", app.s.lastShare); ask(listOf(notes), true); press(Btn.RIGHT); assertEquals("s:1", at); press(Btn.RIGHT); assertEquals("s:1", at); press(Btn.A); assertEquals("open Notes.txt", pile.asked.last()) }
    @Test fun anAppThatIsGone() { apps("One", "Two"); open(); on { it.showFolder(downloads, notes) }; ask(listOf(notes), true); pile.gone += "x/One"; press(Btn.A); assertEquals("One didn’t open", app.note?.text); assertTrue(app.top is FolderScreen); assertTrue(app.s.lastOpen.isEmpty()); ask(listOf(notes), true); press(Btn.RIGHT, Btn.A); assertEquals(listOf("open Notes.txt with Two"), pile.asked) }
    @Test fun marksStay() { open(); on { it.showFolder(downloads, notes) }; val s = app.screen as FolderScreen; on { s.marks += notes; s.marks += File(downloads, "Manual G2.pdf") }; on { s.press("share") }; settle(); assertTrue(app.top is ShareWindow); assertEquals(1, rule.onAllNodesWithText("2 files", useUnmergedTree = true).fetchSemanticsNodes().size); press(Btn.A); assertEquals("share 2 with Gallery", pile.asked.last()); assertEquals(2, s.marks.size) }
    @Test fun whatItSays() { fun d(vararg n: String) = Handed(n.map { File(downloads, it) }).let { it.name to it.detail }
        assertEquals("Harbor at night.png" to "Picture, PNG · 3.1 MB", d("Harbor at night.png")); assertEquals("2 files" to "Pictures, music · 11 MB", d("Harbor at night.png", "Campfire.mp3")); assertEquals("2 files" to "4.6 MB", d("Notes.txt", "Manual G2.pdf")) }
    /** Two presses in a row open one window. */
    @Test fun twice() { open(); on { it.handOver(listOf(notes), false); it.handOver(listOf(notes), false) }; settle(); assertEquals(1, app.overlays.size) }
    /** The page of a video that can't be played stays until an app was chosen. */
    @Test fun aBrokenVideo() { open(); on { it.open(VideoScreen(it, film, StillVideo(true))) }; settle(600); val v = app.screen!!; fun other() { on { it.top!!.focus.at = "other" }; press(Btn.A); settle(); assertTrue(app.top is ShareWindow) }; other(); press(Btn.B); assertSame(v, app.top); assertEquals("other", at); pile.gone += "x/Gallery"; other(); press(Btn.A); assertSame("it didn't open", v, app.top); other(); press(Btn.RIGHT, Btn.A); assertEquals(listOf("open Holiday.mkv with Notes"), pile.asked); assertTrue(app.top is HomeScreen)
        pile.apps = emptyList(); on { it.open(VideoScreen(it, film, StillVideo(true))) }; settle(600); on { it.top!!.focus.at = "other" }; press(Btn.A); assertEquals("No other app plays this", app.note?.text); assertTrue(app.top is VideoScreen) }

    /** Every tile can be reached, is seen then, and is nowhere but inside the window; the line and the name stay. */
    private fun ways(c: Int, columns: Int) { open(s = { it.copy(controller = c) }); val long = pile.file(File(downloads, "Screenshot_2026-12-31-23-59-58_what-a-long-name-that-nobody-ever-reads-112403.png"), 3_100_000, 1.0)
        for (n in listOf(1, 12, 40)) for (l in listOf(listOf(notes), listOf(long))) { pile.apps = MANY.take(n).map(::taker); ask(l, n == 12); val last = n; assertEquals(columns, w.columns); val lit = ArrayList<String>()
            fun look() { val r = w.focus.places[at]!!; assertTrue("$n, $at: $r", r.top > 56 * u && r.bottom < screen.bottom - (if (app.showsHints) 56 else 0) * u && r.left > 12 * u && r.right < screen.right - 12 * u); lit += at }
            look(); while (at != "s:$last") { val i = at.drop(2).toInt(); press(if (i % columns == columns - 1) Btn.DOWN else Btn.RIGHT); if (at == "s:$i") break; if (i % columns == columns - 1) repeat(columns - 1) { press(Btn.LEFT) }; settle(40); look() }
            assertEquals("$n: the last one", "s:$last", at); assertEquals("$n: every one", (0..last).map { "s:$it" }.toSet() - lit.toSet(), emptySet<String>()); press(Btn.DOWN); assertEquals("s:$last", at); repeat(20) { press(Btn.UP) }; assertTrue(at.drop(2).toInt() < columns); look(); if (n > columns) { on { it.top!!.focus.at = "s:${(last / columns) * columns - 1}" }; press(Btn.DOWN); assertEquals("down from above an empty place", last, at.drop(2).toInt()) }; press(Btn.B); assertTrue(app.overlays.isEmpty()) } }
    @Test fun everyTile() = ways(1, 5)
    @Test @Config(qualifiers = SMALL) fun everyTileSmall() = ways(1, 5)
    @Test @Config(qualifiers = SIDE) fun everyTileSideways() = ways(1, 5)
    @Test @Config(qualifiers = SQUARE) fun everyTile43() = ways(1, 4)
    @Test @Config(qualifiers = EVEN) fun everyTileEven() = ways(1, 4)
    @Test @Config(qualifiers = PHONE) fun everyTileOnAPhone() = ways(0, 3)
}
