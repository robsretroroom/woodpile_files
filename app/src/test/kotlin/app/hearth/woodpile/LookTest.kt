package app.hearth.woodpile

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.onNodeWithContentDescription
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
    private fun box(label: String) = rule.onNodeWithContentDescription(label, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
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
    private fun still(name: String, n: Int, high: Float, gap: Float, fits: Boolean) { fun range() = rule.onNodeWithTag("entries", useUnmergedTree = true).fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange]
        settle(); val room = rule.onNodeWithTag("entries", useUnmergedTree = true).fetchSemanticsNode().let { it.layoutInfo.coordinates.parentLayoutCoordinates!!.size.height.toFloat() }
        assertEquals("$name fits", fits, range().maxValue() == 0f); var moved = 0
        for (k in (1 until n).toList() + (n - 2 downTo 0)) { val was = range().value(); val down = k > app.top!!.focus.at.substringAfter(':').toInt(); press(if (down) Btn.DOWN else Btn.UP); assertEquals(k, app.top!!.focus.at.substringAfter(':').toInt()); val v = range().value(); val max = range().maxValue(); val y = k * (high + gap) * u
            if (fits) assertEquals(0f, v, 0f) else { val clearBefore = y - was >= (if (was > 0) 26 * u else 0f) - 1 && y + high * u - was <= room - (if (was < max) 26 * u else 0f) + 1; if (clearBefore && k != 0 && k != n - 1) assertEquals("$name: entry $k was there already", was, v, 0f); if (v != was) moved++
                assertTrue("$name: entry $k is fully there", y >= v - 1 && y + high * u <= v + room + 1) } }
        if (!fits) assertTrue("$name: it moved $moved times for ${2 * n - 2} steps", moved < n) }
    @Test fun theStartMenuKeepsStill() { open(); on { it.showFolder(downloads) }; press(Btn.START); still("Start menu", 8, 48f, 2f, false) }
    @Test fun theOptionsOfAnArchiveAllFit() { open(); on { it.show(OptionsMenu(it, listOf(File(downloads, "Super Metroid.zip")), null)) }; still("Options", 9, 41f, 0f, true); assertEquals(9, app.top!!.focus.places.size) }
    @Test @Config(qualifiers = PHONE) fun theOptionsOnAPhone() { open(); on { it.show(OptionsMenu(it, listOf(File(downloads, "Super Metroid.zip")), null)) }; still("Options", 9, 41f, 0f, true) }

    // ---- the setup ----
    @Test fun nothingOfTheFocusIsCutOffInTheSetup() { open(s = { it.copy(setupDone = false, confirmLetter = "") }) { it.withHearth() }; val p = app.top!!.focus.places; val title = rule.onNodeWithText("Welcome to Woodpile", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertEquals("the cards begin where the words do", title.left, p["match"]!!.left, 1f); press(Btn.DOWN, Btn.DOWN); assertEquals("confirm", at); same("as wide as the rows above", Rect(p["match"]!!.left, 0f, p["match"]!!.right, 1f), Rect(p["confirm"]!!.left, 0f, p["confirm"]!!.right, 1f))
        val t = rule.onNodeWithText("Press here, then press the button you use to confirm", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot; assertTrue("on one line", t.height < 26 * u) }
}
