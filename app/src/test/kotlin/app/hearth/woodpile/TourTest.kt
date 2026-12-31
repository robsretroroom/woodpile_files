package app.hearth.woodpile

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import app.hearth.woodpile.firelight.FireController
import app.hearth.woodpile.ui.*
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.*
import org.junit.Test
import org.robolectric.annotation.Config
import java.io.File

/** The tour's card never covers what it explains, whatever the screen and however much stands on it. */
class TourTest : Shots() {
    private val u get() = org.robolectric.RuntimeEnvironment.getApplication().resources.displayMetrics.let { unit(it.widthPixels.toFloat(), it.heightPixels.toFloat(), it.density) }
    @Suppress("UNCHECKED_CAST") private fun <T> without(f: () -> T): T { val v = FireController::class.java.declaredFields.first { it.name.startsWith("inUse") }.apply { isAccessible = true }.get(FireController) as androidx.compose.runtime.MutableState<Boolean>; val was = v.value; v.value = false; try { return f() } finally { v.value = was } }

    /** One card: the frame is whole and on what it means, the card is whole and beside it, and its buttons are there. Gives back what is wrong. */
    private fun look(where: String): List<String> { settle(); val t = app.top as Tour; val h = app.screen as HomeScreen; val bad = ArrayList<String>(); val s = rule.onRoot().fetchSemanticsNode().boundsInRoot; val line = rule.onNodeWithText("${t.step + 1} OF 5", useUnmergedTree = true).fetchSemanticsNode(); val b = t.focus.places
        // the card: 22 round its words and buttons
        val next = b["next"]!!; val first = line.positionInRoot; val card = Rect(first.x - 22 * u, first.y - 22 * u, next.right + 22 * u, next.bottom + 22 * u); val bar = s.bottom - if (app.showsHints) 56 * u else 0f
        if (card.left < 0 || card.top < 0 || card.right > s.right || card.bottom > bar) bad += "$where: the card isn't whole: $card in $s"
        for ((id, r) in b) if (t.exists(id) && (r.height < 44 * u - 1.5f || r.left < card.left || r.right > card.right || r.bottom > card.bottom)) bad += "$where: the button $id: $r"
        val l = t.items(u).map { it.first }; if (l.isEmpty() && !(t.step == 3 && !app.showsHints)) bad += "$where: no frame. The card is ${card.width / u} x ${card.height / u}, last ${h.focus.places["last"]!!.let { "${it.top / u} to ${it.bottom / u}" }}, page ${h.view.top / u} to ${h.view.bottom / u}"
        println("TOURCARD $where: ${l.size} frames, ${minOf(h.newest, h.newestAll)} files, ${card.width / u} wide")
        val inBar = t.step >= 3 || t.step == 2 && h.pins.isEmpty() && app.narrow && !app.square
        for (r in l) { if (r.inflate(12 * u - 1).overlaps(card)) bad += "$where: the card $card lies on $r"; if (r.left < 0 || r.top < 0 || r.right > s.right || r.bottom > s.bottom) bad += "$where: the frame $r leaves the screen"
            if (!inBar && (r.bottom + 12 * u > h.view.bottom + 1.5f || r.top < h.view.top - 1.5f)) bad += "$where: $r isn't clear of the bar: ${h.view}" }
        // the frame stands where the thing itself is drawn
        val real = h.focus.places.filterKeys { it.startsWith(listOf("last", "vol:", if (h.pins.isEmpty()) "addpin" else "pin:", "-", "trash")[t.step]) }.values
        if (t.step != 3) for (r in l) if (real.none { kotlin.math.abs(it.top - r.top) < 1.5f && kotlin.math.abs(it.left - r.left) < 1.5f }) bad += "$where: nothing stands at $r, only $real"
        return bad }
    private fun all(controller: Int) = without { val many = (1..11).map { File(pile.inner.root, "Pinned $it").apply { mkdirs() }.path }; for (i in 1..4) pile.file(File(pile.inner.root, "Download/Letter $i.pdf"), 1000, i + 0.5); open(s = { it.copy(controller = controller) }); val bad = ArrayList<String>()
        for (cards in listOf(2, 1)) for (pins in listOf(0, 1, 3, 11)) { pile.out = cards == 1; on { a -> a.change { it.copy(pins = many.take(pins)) }; a.refresh() }; val h = app.screen as HomeScreen; val page = h.scroll.value; on { it.startTour() }
            for (i in 0..4) { bad += look("$cards storages, $pins pinned, card ${i + 1}"); if (i < 4) press(Btn.A) }; for (i in 3 downTo 0) { press(Btn.B); bad += look("$cards storages, $pins pinned, back to card ${i + 1}") }
            // two storages stay two where there is room
            press(Btn.START); settle(); assertTrue(app.top is HomeScreen); assertEquals("the page is where it was", page, h.scroll.value); assertEquals("and so is the focus", "last", at) }
        println("TOUR ${bad.size}"); assertEquals("", bad.distinct().joinToString("\n")) }
    @Test fun sideways() = all(1)
    @Test @Config(qualifiers = SMALL) fun small() = all(1)
    @Test @Config(qualifiers = SQUARE) fun on43() = all(1)
    @Test @Config(qualifiers = SQUARE) fun on43ByTouch() = all(0)
    @Test @Config(qualifiers = EVEN) fun even() = all(1)
    @Test @Config(qualifiers = EVEN) fun evenByTouch() = all(0)
    @Test @Config(qualifiers = PHONE) fun upright() = all(1)
    @Test @Config(qualifiers = PHONE) fun uprightByTouch() = all(0)
    @Test @Config(qualifiers = SMALL_PHONE) fun upright360() = all(1)
    @Test @Config(qualifiers = SMALL_PHONE) fun upright360ByTouch() = all(0)
    @Test @Config(qualifiers = SIDE) fun phoneSideways() = all(1)
    @Test @Config(qualifiers = SIDE) fun phoneSidewaysByTouch() = all(0)

    // ---- the header and "Trash" beside the card ----
    /** Nothing in the header shines beside the light: its title is as dark on every card as the rest behind the veil. */
    private fun dark(controller: Int) = without { val many = (1..11).map { File(pile.inner.root, "Pinned $it").apply { mkdirs() }.path }; open(s = { it.copy(controller = controller) }); val bad = ArrayList<String>(); var seen = 0; var scrolled = 0
        fun blue(): Int { val f = File("build/tmp/header.png"); rule.onRoot().captureRoboImage(f.path); val p = android.graphics.BitmapFactory.decodeFile(f.path); val r = rule.onNodeWithText("Woodpile", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
            return (r.top.toInt() until r.bottom.toInt()).maxOf { y -> (r.left.toInt() until r.right.toInt()).maxOf { x -> android.graphics.Color.blue(p.getPixel(x, y)) } } }
        val bright = blue(); assertTrue("without the tour it is bright: $bright", bright > 200)
        for (pins in listOf(3, 11)) { on { a -> a.change { it.copy(pins = many.take(pins)) } }; on { it.startTour() }; for (i in 0..4) { settle(); val t = app.top as Tour; val h = app.screen as HomeScreen; val title = rule.onNodeWithText("Woodpile", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
            if (i < 3 && h.scroll.value > 0) { scrolled++; for (o in t.holes) if (o.top < h.view.top - 0.5f) bad += "$pins pinned, card ${i + 1}: the light begins at ${o.top}, the page at ${h.view.top}" }
            for ((o, r) in t.holes.zip(t.items(u).map { it.first })) if (o.top > r.top + 1.5f || o.left > r.left || o.right < r.right || o.bottom < r.bottom) bad += "card ${i + 1}: $r isn't whole in $o"
            // a card that lies over the title has bright words of its own
            val card = rule.onNodeWithText("${i + 1} OF 5", useUnmergedTree = true).fetchSemanticsNode().positionInRoot; if (card.y - 22 * u > title.bottom || card.x - 22 * u > title.right) { seen++; val b = blue(); if (b > 150) bad += "$pins pinned, card ${i + 1}: the title shines, $b" }
            if (i < 4) press(Btn.A) }; press(Btn.START) }
        assertEquals("", bad.joinToString("\n")); assertTrue("$seen seen", seen >= 4); println("TOURDARK $seen seen, $scrolled scrolled") }
    @Test @Config(qualifiers = SQUARE) fun theHeaderStaysDark43() = dark(1)
    @Test @Config(qualifiers = SQUARE) fun theHeaderStaysDark43ByTouch() = dark(0)
    @Test @Config(qualifiers = EVEN) fun theHeaderStaysDarkEven() = dark(1)
    @Test @Config(qualifiers = EVEN) fun theHeaderStaysDarkEvenByTouch() = dark(0)
    @Test fun theHeaderStaysDark() = dark(1)

    /** The hints that lie on "Trash". A and Start always stand there. */
    private fun onTrash(): List<String> { val r = app.screen!!.focus.places["trash"]!!; val l = app.top!!.hints.mapNotNull { h -> val w = "${app.letter(h.btn)}, ${h.word}"; rule.onAllNodesWithContentDescription(w, useUnmergedTree = true).fetchSemanticsNodes().firstOrNull()?.let { w to it.boundsInRoot } }
        assertTrue("$l", l.any { it.first.startsWith("${app.letter(Btn.A)}, ") }); return l.filter { it.second.overlaps(r) }.map { "${it.first} ${it.second} on $r" } }
    /** "Trash" is left out only under a card whose hints need its place. */
    private fun trash(gives: Set<Int>) { val many = (1..11).map { File(pile.inner.root, "Pinned $it").apply { mkdirs() }.path }; open(); val h = app.screen as HomeScreen
        for (pins in listOf(0, 3, 11)) { on { a -> a.change { it.copy(pins = many.take(pins)) } }; val ids = h.focus.places.keys.filter { h.exists(it) }; assertTrue("$ids", ids.containsAll(listOf("last", "vol:0", "vol:1", "addpin", "space", "trash")) && ids.count { it.startsWith("pin:") } == pins)
            for (id in ids) { on { h.focus.at = id }; assertEquals("the focus on $id", emptyList<String>(), onTrash()); assertFalse("it always stays", h.trashGives(u)) }; on { h.focus.at = "last" }
            on { it.startTour() }; for (i in listOf(0, 1, 2, 3, 4, 3, 4)) { while ((app.top as Tour).step != i) press(if ((app.top as Tour).step < i) Btn.A else Btn.B); settle(); assertEquals("card ${i + 1}", i in gives, h.trashGives(u)); assertEquals("card ${i + 1}", i in gives, onTrash().isNotEmpty()) }
            on { it.closeAll() }; assertFalse(h.trashGives(u)); assertEquals(emptyList<String>(), onTrash()) } }
    @Test @Config(qualifiers = SQUARE) fun trashOn43() = trash(emptySet())
    @Test @Config(qualifiers = EVEN) fun trashOnEven() = trash(setOf(3))
    @Test @Config(qualifiers = SMALL) fun trashSmall() = trash(emptySet())
    /** Its left edge is drawn on card 3 and not on card 4, and on the last card its words are bright. */
    @Test @Config(qualifiers = EVEN) fun trashIsDrawnOrNot() { open(); on { it.startTour() }
        fun shown(): android.graphics.Bitmap { val f = File("build/tmp/trash.png"); rule.onRoot().captureRoboImage(f.path); return android.graphics.BitmapFactory.decodeFile(f.path) }
        val r = app.screen!!.focus.places["trash"]!!; fun edge(): Int { val p = shown(); val l = ((r.left - 4 * u).toInt()..(r.left + 6 * u).toInt()).map { android.graphics.Color.red(p.getPixel(it, r.center.y.toInt())) }; return l.max() - l.min() }
        press(Btn.A, Btn.A); val there = edge(); press(Btn.A); val gone = edge(); assertTrue("$there with it, $gone without", there > gone + 3)
        press(Btn.A); val p = shown(); assertTrue("it is lit", (r.left.toInt() until r.right.toInt()).maxOf { android.graphics.Color.blue(p.getPixel(it, r.center.y.toInt())) } > 180) }
}
