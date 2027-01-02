package app.hearth.woodpile

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import app.hearth.woodpile.ui.*
import org.junit.Assert.*
import org.junit.Test
import org.robolectric.annotation.Config
import java.io.File

/** Where things stand: the tour's frames, the player's line, and menus that keep still. */
class LookTest : Shots() {
    private val downloads get() = File(pile.card.root, "Download")
    private val u get() = org.robolectric.RuntimeEnvironment.getApplication().resources.displayMetrics.let { unit(it.widthPixels.toFloat(), it.heightPixels.toFloat(), it.density) }
    /** The whole thing, when its picture has the same words. */
    private fun box(label: String) = rule.onAllNodesWithContentDescription(label, useUnmergedTree = true).fetchSemanticsNodes().map { it.boundsInRoot }.maxBy { it.width * it.height }
    private fun same(what: String, want: Rect, got: Rect) = listOf(want.left to got.left, want.top to got.top, want.right to got.right, want.bottom to got.bottom).forEach { (a, b) -> assertEquals("$what: $want, not $got", a, b, 1f) }

    // ---- the tour ----
    /** Measured by Compose itself, once the tile has shrunk back: the frame has to be that, on every step. */
    private fun frames(where: String, hints: Boolean) {
        open(s = { it.copy(animations = true, pins = listOf(File(pile.inner.root, "Pictures").path, File(pile.inner.root, "Movies").path, File(pile.card.root, "Hearth").path)) }) ; settle(800); assertEquals("last", at)
        on { it.startTour() }; val t = app.top as Tour
        for (step in 0..4) { settle(1200); val got = t.items(u).map { it.first }
            val want = when (step) { 0 -> listOf(box("Last opened, Downloads")); 1 -> listOf(box("This device"), box("SD card")); 2 -> listOf(listOf("Pictures", "Videos", "Hearth").map(::box).let { l -> Rect(l.minOf { it.left }, l.minOf { it.top }, l.maxOf { it.right }, l.maxOf { it.bottom }) })
                3 -> if (hints) listOf(box("X, Options").let { Rect(it.left - 3 * u, it.top - 3 * u, it.right + 12 * u, it.bottom + 3 * u) }) else emptyList(); else -> listOf(box("Trash")) }
            assertEquals("$where, step ${step + 1}", want.size, got.size); want.zip(got).forEach { (w, g) -> same("$where, step ${step + 1}", w, g) }
            val screen = rule.onRoot().fetchSemanticsNode().boundsInRoot; got.forEach { assertTrue("$where, step ${step + 1}: $it is on the screen", it.left >= 0 && it.top >= 0 && it.right <= screen.right && it.bottom <= screen.bottom) }
            press(Btn.A) }
    }
    @Test fun theFramesFitHeldSideways() = frames("sideways", true)
    @Test @Config(qualifiers = PHONE) fun theFramesFitHeldUpright() = frames("upright", true)
    @Test @Config(qualifiers = SQUARE) fun theFramesFitOnASquareScreen() { open(); on { it.startTour() }; settle(600); same("square", box("Last opened, Downloads"), (app.top as Tour).items(u).single().first) }
    @Test fun theFocusDoesNotMoveWhereThingsStand() { open(s = { it.copy(animations = true) }); settle(1000); val lit = app.top!!.focus.places["last"]!!; press(Btn.RIGHT); settle(1000); same("the tile with and without the focus", box("Last opened, Downloads"), lit) }
    @Test fun theTourStartsByItselfOnce() { open(s = { it.copy(tourDone = false) }); assertTrue(app.top is Tour); press(Btn.START); assertTrue(app.top is HomeScreen); on { it.back() }; assertTrue("only once", app.top is HomeScreen) }
    @Test fun withoutFileAccessTheTourWaits() { pile.files = false; open(s = { it.copy(tourDone = false) }); assertTrue(app.top is HomeScreen); pile.files = true; on { it.back() }; assertTrue(app.top is Tour) }

    // ---- the player ----
    private fun player(where: String) { open(); on { it.open(VideoScreen(it, File(pile.inner.root, "Movies/Holiday.mkv"), StillVideo())) }; val p = app.top!!.focus.places; val play = p["play"]!!; val line = p["at"]!!; val speed = p["speed"]!!
        assertEquals("$where: 46 wide", 46f, play.width / u, 0.6f); assertEquals("$where: button and line in one row", play.center.y, line.center.y, 1f); assertTrue(play.right < line.left); assertTrue("$where: the words stand above the line", speed.bottom <= play.top); assertEquals("$where: at the right", line.right, speed.right, 80 * u)
        val now = rule.onNodeWithText("12:34", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot; val all = rule.onNodeWithText("42:10", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot; assertTrue("$where: button, time, line, length", play.right <= now.left && now.right <= line.left && line.right <= all.left)
        // from the button to the line, and by every way back
        assertEquals("play", at); press(Btn.RIGHT); assertEquals("at", at); press(Btn.DOWN); assertEquals("play", at); press(Btn.UP); val word = at; assertTrue(word in listOf("text", "sound", "speed")); press(Btn.LEFT, Btn.LEFT, Btn.LEFT); assertEquals("play", at); if (app.showsHints) assertTrue(app.top!!.hints.any { it.word == "1 minute" }) }
    @Test fun thePlayersLine() = player("sideways")
    @Test @Config(qualifiers = PHONE) fun thePlayersLineOnAPhone() = player("upright")

    // ---- menus ----
    /** Goes down and up again: the list moves only when the entry with the focus wasn't fully there, clear of the fade. */
    private fun still(name: String, n: Int, fits: Boolean) {
        fun list() = rule.onNodeWithTag("entries", useUnmergedTree = true).fetchSemanticsNode()
        fun range() = rule.onNode(androidx.compose.ui.test.SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange).and(androidx.compose.ui.test.hasAnyAncestor(androidx.compose.ui.test.hasTestTag("entries"))), useUnmergedTree = true).fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange]
        fun now() = app.top!!.focus.at.substringAfter(':').toInt()
        val p = app.top!!.focus.places; val word = app.top!!.focus.at.substringBefore(':')
        settle(); val view = list().boundsInRoot; assertEquals("$name fits (${range().maxValue()} too much)", fits, range().maxValue() == 0f); var moved = 0; val air = 26 * u; val seen = (0 until n).count { p["$word:$it"]!!.bottom <= view.bottom - air + 2 }
        for (k in (1 until n).toList() + (n - 2 downTo 0)) { val was = range().value(); val max = range().maxValue(); val r = p["$word:$k"]!!; val clear = r.top >= view.top + (if (was > 0f) air else 0f) - 2 && r.bottom <= view.bottom - (if (was < max) air else 0f) + 2
            press(if (k > now()) Btn.DOWN else Btn.UP); assertEquals(k, now()); val v = range().value(); if (v != was) moved++
            if (clear && k != 0 && k != n - 1) assertEquals("$name: entry $k was there already", was, v, 0f)
            val to = p["$word:$k"]!!; assertTrue("$name: entry $k is fully there: $to in $view", to.top >= view.top - 2 && to.bottom <= view.bottom + 2) }
        if (fits) assertEquals(0, moved) else assertTrue("$name: it moved $moved times, with $seen of $n there at first", moved <= 2 * (n - seen)) }
    @Test fun theStartMenuKeepsStill() { open(); on { it.showFolder(downloads) }; press(Btn.START); still("Start menu", 8, false) }
    @Test fun theOptionsOfAnArchiveAllFit() { open(); on { it.show(OptionsMenu(it, listOf(File(downloads, "Super Metroid.zip")), null)) }; still("Options", 9, false); assertEquals(9, app.top!!.focus.places.size) }
    @Test @Config(qualifiers = PHONE) fun theOptionsOnAPhone() { open(); on { it.show(OptionsMenu(it, listOf(File(downloads, "Super Metroid.zip")), null)) }; still("Options", 9, true) }

    // ---- lists that take a moment ----
    /** On a device a folder is read beside the screen, so for a moment there is no row yet. The focus waits for the first one. */
    @Test fun theFocusWaitsForTheList() = waits()
    @Test @Config(qualifiers = PHONE) fun theFocusWaitsForTheListOnAPhone() = waits()
    private fun waits() { val jobs = java.util.concurrent.ConcurrentLinkedQueue<Runnable>(); val slow = object : kotlinx.coroutines.CoroutineDispatcher() { override fun dispatch(context: kotlin.coroutines.CoroutineContext, block: Runnable) { jobs += block } }
        fun arrive() { for (i in 1..20) { while (true) (jobs.poll() ?: break).run(); settle(20); if (jobs.isEmpty()) return } }
        open(slow); arrive(); assertEquals("last", at); on { it.trashNow(listOf(File(downloads, "Manual G2.pdf"))) }; arrive(); settle(500); arrive()
        on { it.showFolder(downloads) }; settle(500); assertEquals("f:0", at); press(Btn.A); assertTrue("nothing to open yet", app.top is FolderScreen); arrive(); assertEquals("f:0", at); assertNotNull((app.screen as FolderScreen).entry())
        on { it.open(TrashScreen(it)) }; settle(500); assertEquals("d:0", at); press(Btn.A); arrive(); assertEquals("d:0", at); on { it.close(it.top!!) }
        on { it.open(TwoSides(it, listOf(File(downloads, "Notes.txt")), false)) }; settle(300); arrive(); assertEquals("t:0", at); press(Btn.A); settle(500); assertEquals("t:0", at); press(Btn.A); arrive(); assertEquals("t:0", at); assertTrue(app.top!!.exists("t:0")); on { it.close(it.top!!) }
        on { it.open(ArchiveScreen(it, File(downloads, "Super Metroid.zip"))) }; settle(500); assertEquals("a:0", at); arrive(); assertTrue(app.top!!.exists(at)) }

    // ---- the setup ----
    @Test fun nothingOfTheFocusIsCutOffInTheSetup() { open(s = { it.copy(setupDone = false, confirmLetter = "") }) { it.withHearth() }; val p = app.top!!.focus.places; val title = rule.onNodeWithText("Welcome to Woodpile", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertEquals("the box begins where the words do, and its rows 6 further in, with its line", title.left + 6.5f * u, p["match"]!!.left, 1f * u); press(Btn.DOWN, Btn.DOWN); assertEquals("confirm", at); same("as wide as the rows above", Rect(p["match"]!!.left, 0f, p["match"]!!.right, 1f), Rect(p["confirm"]!!.left, 0f, p["confirm"]!!.right, 1f))
        val t = rule.onNodeWithText("Press here, then press the button you use to confirm", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot; assertTrue("on one line", t.height < 26 * u) }

    // ---- the bar ----
    private val order = listOf("L", "A", "X", "Y", "B", "Select", "Start")
    @Test fun theHintsStandInOneOrder() = bars("A", "B", "X", "Y") { it }
    /** Letters swapped, as on Nintendo's controllers: the order goes by what a button does. */
    @Test fun theHintsStandInOneOrderWithSwappedLetters() = bars("B", "A", "Y", "X") { it.copy(confirmLetter = "B") }
    private fun bars(ok: String, back: String, x: String, y: String, s: (app.hearth.woodpile.Settings) -> app.hearth.woodpile.Settings) { open(s = s); var n = 0; var got = emptyList<app.hearth.woodpile.firelight.FireHint>()
        fun look(what: String) { settle(); val l = app.top!!.hints; if (l.isEmpty()) return; val seen = rule.onAllNodes(androidx.compose.ui.test.hasContentDescription(", ", substring = true), useUnmergedTree = true).fetchSemanticsNodes().mapNotNull { e -> val d = e.config[SemanticsProperties.ContentDescription].first(); l.firstOrNull { d.endsWith(", " + it.word) }?.let { h -> Triple(e.boundsInRoot.left, h, d.substringBefore(", ")) } }.filter { it.first > 0 }.distinctBy { it.second }.sortedBy { it.first }
            assertTrue("$what: no hints seen", seen.isNotEmpty()); val at = seen.map { order.indexOf(when (val b = it.second.btn) { Btn.START -> "Start"; Btn.SELECT -> "Select"; else -> if (b.name.length == 2) "L" else b.name }) }; assertEquals("$what: ${seen.map { it.third }}", at.sorted(), at); n++
            seen.forEach { (_, h, k) -> val want = when (h.btn) { Btn.A -> ok; Btn.B -> back; Btn.X -> x; Btn.Y -> y; else -> return@forEach }; assertEquals("$what: ${h.word}", want, k) } }
        look("home"); on { it.showFolder(downloads) }; look("folder"); press(Btn.Y); look("marking"); on { it.goHome(); it.open(TwoSides(it, listOf(File(downloads, "Notes.txt")), false)) }; look("copy"); press(Btn.L1); look("copy, left")
        on { it.goHome(); it.open(ArchiveScreen(it, File(downloads, "Saves backup.zip"))) }; look("archive"); on { it.goHome(); it.open(SettingsHome(it)) }; look("settings"); press(Btn.R1); look("a page"); on { it.goHome(); it.open(SpaceScreen(it, pile.card)) }; look("space"); on { it.goHome(); it.show(NameQuestion(it, "Rename", "Notes.txt", "Name") {}) }; look("a name")
        on { it.goHome(); it.open(SearchScreen(it, null)) }; look("search"); on { (it.screen as SearchScreen).ask("me") }; settle(600); look("search, typed"); press(Btn.R1); look("search, a result"); assertTrue("$n bars", n >= 12) }
    @Test @Config(qualifiers = SQUARE) fun trashStandsInTheBarOnASquareScreen() { open(); val r = app.top!!.focus.places["trash"]!!; assertTrue("at the left: $r", r.left < 40 * u); val h = rule.onRoot().fetchSemanticsNode().boundsInRoot.height; assertEquals("in the line of the hints", h - 28 * u, r.center.y, 2f)
        assertFalse(app.top!!.exists("settings")); assertTrue(app.top!!.exists("addpin")); press(Btn.DOWN); var i = 0; while (at != "trash" && i++ < 12) press(Btn.DOWN); assertEquals("trash", at); press(Btn.UP); assertNotEquals("trash", at) }

    // ---- the search ----
    @Test fun theSearchIsTheSameAsInTheOtherApps() { open(); press(Btn.Y); val s = app.screen as SearchScreen; fun words() = s.hints.map { (if (it.btn == Btn.SELECT) "Select" else it.btn.name) + " " + it.word }
        assertEquals("k:1:0", at); assertEquals(listOf("L1 Shift", "A Type", "B Back"), words()); rule.onNodeWithText("Search your files", useUnmergedTree = true).assertExists()
        press(Btn.Y, Btn.X, Btn.SELECT, Btn.R1); assertEquals("nothing to do yet", "", s.query); assertEquals("k:1:0", at); on { s.press("k:5:1") }; assertEquals("no space before a letter", "", s.query)
        press(Btn.L1); press(Btn.A); assertEquals("L1 is Shift", "Q", s.query); press(Btn.L2, Btn.A); assertEquals("L2 isn't", "Qq", s.query); press(Btn.Y, Btn.Y); assertEquals("one space after a letter", "Qq ", s.query); press(Btn.X); assertEquals("Qq", s.query); press(Btn.SELECT); assertEquals("", s.query)
        on { s.ask("me") }; settle(600); assertTrue(s.hits.isNotEmpty()); assertEquals(listOf("L1 Shift", "R1 Results", "A Type", "X Delete", "Y Space", "B Back", "Select Clear"), words())
        val names = s.hits.map { it.name }; assertEquals("what begins with it comes first, then A to Z", names.sortedWith(compareBy({ !it.startsWith("me", true) }, { it.lowercase() })), names)
        val same = s.hits.filter { it.name == "Game.sfc" }.map { it.file.path }; assertTrue(same.size > 1); assertEquals("the same name in several folders: by their place", same.sorted(), same)
        press(Btn.RIGHT); val key = at; press(Btn.R1); assertEquals("s:0", at); assertEquals(listOf("L1 Keys", "A Open", "X Options", "B Back"), words()); press(Btn.L1); assertEquals("back to the key", key, at); press(Btn.R1, Btn.X); assertTrue(app.top is OptionsMenu); press(Btn.B); assertEquals("s:0", at); press(Btn.B); assertTrue("B closes the search", app.top is HomeScreen)
        press(Btn.Y); on { (it.screen as SearchScreen).ask("zebra") }; settle(600); rule.onNodeWithText("Nothing found", useUnmergedTree = true).assertExists(); press(Btn.UP, Btn.UP); assertEquals("back", at); press(Btn.A); assertTrue(app.top is HomeScreen) }
    @Test fun shiftIsL1OnThePageForAName() { open(); on { it.show(NameQuestion(it, "Rename", "", "Name") {}) }; val n = app.top as NameQuestion; press(Btn.L1, Btn.A, Btn.A); assertEquals("Qq", n.text); press(Btn.L2, Btn.A); assertEquals("Qqq", n.text) }
}
