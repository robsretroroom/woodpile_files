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

/** The Start menu and the menu of X: the same bar under both, the same line, and the button that opened one closes it. */
class MenuTest : Shots() {
    private val downloads get() = File(pile.card.root, "Download"); private val lake get() = File(pile.inner.root, "Pictures/Lake.png"); private val film get() = File(pile.inner.root, "Movies/Holiday.mkv")
    private val u get() = org.robolectric.RuntimeEnvironment.getApplication().resources.displayMetrics.let { unit(it.widthPixels.toFloat(), it.heightPixels.toFloat(), it.density) }
    private val screen get() = rule.onRoot().fetchSemanticsNode().boundsInRoot
    private fun tap(at: Offset) { rule.onRoot().performTouchInput { click(at) }; settle(80) }
    private fun nodes(m: SemanticsMatcher) = rule.onAllNodes(m, useUnmergedTree = true).fetchSemanticsNodes().filter { it.layoutInfo.isPlaced && it.boundsInRoot.width > 0 }
    @Suppress("UNCHECKED_CAST") private fun <T> without(f: () -> T): T { val v = FireController::class.java.declaredFields.first { it.name.startsWith("inUse") }.apply { isAccessible = true }.get(FireController) as androidx.compose.runtime.MutableState<Boolean>; val was = v.value; v.value = false; try { return f() } finally { v.value = was } }
    private val q get() = app.sounds as Quiet
    private val isHint = SemanticsMatcher("a hint") { n -> n.boundsInRoot.center.y > screen.bottom - 56 * u && n.config.getOrNull(SemanticsProperties.ContentDescription)?.any { Regex("(A|B|X|Y|Start|L1|L2|L1 or R1|L2 or R2), .*").matches(it) } == true }
    private fun hints() = nodes(isHint).map { it.config[SemanticsProperties.ContentDescription].toString() to it.boundsInRoot }.distinct()
    private fun hint(w: String) = nodes(hasContentDescription(w)).first().boundsInRoot
    /** Where the card of the menu ends: its rows, and what the card has below them. */
    private fun end() = nodes(hasTestTag("entries")).single().boundsInRoot.bottom + (if (app.top is StartMenu) 18 else 8) * u
    private fun line(): Float { val w = app.screen!!.low; return if (app.showsHints) screen.bottom - 60 * u else if (w != null && w < screen.bottom - 13 * u) w - 12 * u else screen.bottom - 12 * u }
    private fun few(n: Int) = List(n) { Opt("Entry $it", FireIcons.folder) {} }

    private fun both(c: Int) = without { open(s = { it.copy(controller = c) }); for ((name, go, id) in listOf<Triple<String, (App) -> Unit, String>>(Triple("home", { it.goHome() }, "last"), Triple("a folder", { it.showFolder(downloads) }, "f:2"), Triple("the search", { it.open(SearchScreen(it, null)); (it.screen as SearchScreen).ask("me") }, "s:0"), Triple("a picture", { it.open(ViewerScreen(it, listOf(lake), lake)) }, "pic"))) {
            on { it.closeAll(); it.goHome(); go(it); it.top!!.focus.at = id }; settle(600); on { it.top!!.focus.at = id }; val page = app.top!!; val was = hints(); if (app.showsHints) assertTrue("$name: $was", was.any { "X, Options" in it.first })
            for (b in if (page is FolderScreen || page is HomeScreen) listOf(Btn.X, Btn.START) else listOf(Btn.X)) { q.played.clear(); press(b); assertTrue("$name: ${app.top}", app.top.isMenu); assertEquals("$name: the bar stays as it is", was, hints()); assertEquals("$name, $b: on the line", line(), end(), 2f); assertTrue("below the header", nodes(hasTestTag("entries")).single().boundsInRoot.top > 56 * u)
                q.played.clear(); press(b); assertSame("$name: $b closes it", page, app.top); assertEquals("as going back sounds", listOf("Back"), q.played); assertEquals("the focus is where it was", id, at) }
            // as few and as many rows as there can be
            for (n in listOf(2, 30)) { on { a -> a.show(ItemMenu(a, "A menu", null, few(n))) }; settle(); assertEquals("$name, $n rows", line(), end(), 2f); val r = nodes(hasTestTag("entries")).single().boundsInRoot; assertTrue("below the header: $r", r.top > 56 * u); if (n == 30) { repeat(29) { press(Btn.DOWN) }; val p = app.top!!.focus.places["o:29"]!!; assertTrue("the last one: $p in $r", p.top >= r.top && p.bottom <= r.bottom + 1) }; press(Btn.B) }
            // a tap on a hint or beside it only closes
            if (app.showsHints) for (w in was.map { it.first.removePrefix("[").removeSuffix("]") }) { press(Btn.X); tap(hint(w).center); assertSame("$name: a tap on $w", page, app.top) }; press(Btn.X); tap(Offset(4 * u, screen.height / 2)); assertSame("$name: a tap beside it", page, app.top) } }
    @Test fun wide() = both(1)
    @Test @Config(qualifiers = SMALL) fun small() = both(1)
    @Test @Config(qualifiers = SIDE) fun sideways() = both(0)
    @Test @Config(qualifiers = SQUARE) fun on43() = both(1)
    @Test @Config(qualifiers = SQUARE) fun on43ByFinger() = both(0)
    @Test @Config(qualifiers = EVEN) fun even() = both(1)
    @Test @Config(qualifiers = EVEN) fun evenByFinger() = both(0)
    @Test @Config(qualifiers = PHONE) fun onAPhone() = both(0)
    @Test @Config(qualifiers = PHONE) fun onAPhoneWithAController() = both(1)

    /** Everything that is marked has the same menu, and the four buttons above the hints change nothing. */
    @Test @Config(qualifiers = PHONE) fun whatIsMarked() { open(); on { it.showFolder(downloads) }; press(Btn.Y, Btn.DOWN, Btn.A); val was = hints(); press(Btn.X); assertTrue(app.top is OptionsMenu); assertEquals(was, hints()); assertEquals(screen.bottom - 60 * u, end(), 2f); press(Btn.X); assertEquals(2, (app.top as FolderScreen).marks.size) }

    /** "X Options" stays as bright as before, every other hint is dimmed; opened by a finger on something else nothing is lit. */
    @Test fun theLitHint() { open(); on { it.showFolder(downloads) }
        fun bright(w: String): Int { settle(); val f = File("build/still/menu.png"); f.parentFile!!.mkdirs(); rule.onRoot().captureRoboImage(f.path); val b = android.graphics.BitmapFactory.decodeFile(f.path)!!; val r = hint(w); return (0 until 40).maxOf { k -> b.getPixel((r.left + 4 * u + k * u / 2).toInt(), r.center.y.toInt()).let { (it shr 16 and 255) + (it shr 8 and 255) + (it and 255) } } }
        val x = bright("X, Options"); val a = bright("A, Open"); press(Btn.X); assertEquals("lit", x, bright("X, Options")); assertTrue("dimmed", bright("A, Open") < a - 60); press(Btn.X); tap(hint("X, Options").center); assertTrue(app.top is ItemMenu); assertEquals("a tap on the hint is the hint", x, bright("X, Options")); press(Btn.B)
        on { it.touch { (it.screen as FolderScreen).options() } }; assertTrue(app.top is ItemMenu); assertTrue("nothing is lit", bright("X, Options") < x - 60); press(Btn.B); press(Btn.START); assertEquals(bright("X, Options") < x - 60, true) }

    /** The ring is round the key alone, the lit ground reaches 10 past the word, and neither touches the next hint. The tour's ring round "X Options" doesn't either. */
    private fun rings() { open(); val bad = ArrayList<String>(); for ((n, go) in listOf<Pair<String, (App) -> Unit>>("home" to { it.goHome() }, "a folder" to { it.showFolder(downloads) }, "a picture" to { it.open(ViewerScreen(it, listOf(lake), lake)) })) for ((b, w) in listOf("X" to "X, Options", "START" to "Start, Menu")) { on { it.closeAll(); it.goHome(); go(it) }; settle(400); if (b !in app.hintPlaces) continue
            val h = hint(w); val (lit, key) = litHint(app, b, u)!!; val next = app.nextHint(h); println("RING $n $b: $key in $lit, next $next"); assertEquals(h.left, key.left, 1f); assertEquals(h.left, lit.left, 1f); assertEquals("as high as the key", 40 * u, key.height, 1.5f); assertTrue("the key alone: $key of $h", key.width >= 40 * u - 1 && key.width < h.width - 20 * u); val word = nodes(SemanticsMatcher("its word") { x -> x.config.getOrNull(SemanticsProperties.Text)?.any { it.text == w.substringAfter(", ") } == true && h.contains(x.boundsInRoot.center) }).single().boundsInRoot; assertEquals("8 before the word", word.left - 8 * u, key.right, 2f); assertEquals("10 past the word", h.right + 10 * u, lit.right, 1f); if (lit.right > next - u) bad += "$n, $b: $lit touches $next" }
        on { it.closeAll(); it.goHome(); it.startTour() }; press(Btn.A, Btn.A, Btn.A); settle(400); val t = app.top as Tour; assertEquals(3, t.step); val r = t.items(u).single().first; println("RING tour: $r, next ${app.nextHint(hint("X, Options"))}"); if (r.right > app.nextHint(hint("X, Options")) - u) bad += "the tour: $r"; assertEquals("", bad.joinToString("\n")) }
    @Test fun theRing() = rings()
    @Test @Config(qualifiers = SMALL) fun theRingSmall() = rings()
    @Test @Config(qualifiers = SIDE) fun theRingSideways() = rings()
    @Test @Config(qualifiers = SQUARE) fun theRing43() = rings()
    @Test @Config(qualifiers = EVEN) fun theRingEven() = rings()
    @Test @Config(qualifiers = PHONE) fun theRingOnAPhone() = rings()

    /** From the first picture on it stands where it stays. */
    private fun first() { open(s = { it.copy(animations = true) }); on { it.showFolder(downloads) }; settle(600); for (b in listOf(Btn.X, Btn.START)) { rule.mainClock.autoAdvance = false; rule.runOnUiThread { app.press(b) }; rule.waitForIdle(); for (i in 1..10) { if (nodes(hasTestTag("entries")).isNotEmpty()) break; rule.mainClock.advanceTimeByFrame(); rule.waitForIdle() }; fun now() = nodes(hasTestTag("entries")).single().boundsInRoot
            val was = now(); rule.mainClock.advanceTimeBy(700); rule.waitForIdle(); assertEquals("$b", was, now()); rule.mainClock.autoAdvance = true; press(Btn.B); settle(600) } }
    @Test fun inPlaceAtOnce() = first()
    @Test @Config(qualifiers = EVEN) fun inPlaceAtOnceEven() = first()
    @Test @Config(qualifiers = PHONE) fun inPlaceAtOnceOnAPhone() = first()

    /** A hint that has gone has no place any more. */
    @Test fun aHintThatIsGone() { open(); on { it.showFolder(downloads) }; assertTrue("X" in app.hintPlaces && "START" in app.hintPlaces); on { it.goHome(); it.open(SettingsPage(it, 0)) }; settle(400); assertFalse("X" in app.hintPlaces); assertFalse("START" in app.hintPlaces); assertTrue("B" in app.hintPlaces); press(Btn.B); settle(400); assertTrue("X" in app.hintPlaces) }
}
