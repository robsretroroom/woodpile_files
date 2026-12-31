package app.hearth.woodpile

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import app.hearth.woodpile.firelight.FireController
import app.hearth.woodpile.ui.*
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
}
