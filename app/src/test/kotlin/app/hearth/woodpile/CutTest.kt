package app.hearth.woodpile

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import app.hearth.woodpile.archive.Contents
import app.hearth.woodpile.archive.Item
import app.hearth.woodpile.files.Progress
import app.hearth.woodpile.files.TrashItem
import app.hearth.woodpile.firelight.FireController
import app.hearth.woodpile.firelight.FireIcons
import app.hearth.woodpile.ui.*
import org.junit.Assert.*
import org.junit.Test
import org.robolectric.annotation.Config
import java.io.File

/** No word is cut, nothing lies over something else, and nothing leaves the screen: every page, every state, every menu and every window, in every shape, by finger and with a controller. */
class CutTest : Everything() {
    private val u get() = org.robolectric.RuntimeEnvironment.getApplication().resources.displayMetrics.let { unit(it.widthPixels.toFloat(), it.heightPixels.toFloat(), it.density) }
    private val screen get() = rule.onRoot().fetchSemanticsNode().boundsInRoot
    @Suppress("UNCHECKED_CAST") private fun <T> without(f: () -> T): T { val v = FireController::class.java.declaredFields.first { it.name.startsWith("inUse") }.apply { isAccessible = true }.get(FireController) as androidx.compose.runtime.MutableState<Boolean>; val was = v.value; v.value = false; try { return f() } finally { v.value = was } }

    private class Word(val text: String, val at: Rect, val cut: Boolean)
    private fun words(): List<Word> = rule.onAllNodes(androidx.compose.ui.test.SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult), useUnmergedTree = true).fetchSemanticsNodes().filter { it.layoutInfo.isPlaced && it.boundsInRoot.width > 0 && it.boundsInRoot.height > 0 }.mapNotNull { n ->
        val l = ArrayList<androidx.compose.ui.text.TextLayoutResult>(); n.config[androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult].action!!.invoke(l); l.firstOrNull()?.let { r -> val t = r.layoutInput.text.text
            val cut = t.isNotBlank() && (r.isLineEllipsized(r.lineCount - 1) || r.lineCount == 1 && r.layoutInput.maxLines == 1 && r.size.width < r.multiParagraph.maxIntrinsicWidth - 1 || r.size.height < r.multiParagraph.height - 1.5f || "…" in t && !t.endsWith("…")); Word(t, n.boundsInRoot, cut) } }
    /** What is wrong on what is open now. [behind]: what stood there before a window opened. */
    private fun look(what: String, behind: List<Word>, bad: MutableList<String>): List<Word> { val all = words(); val new = all.filter { w -> behind.none { it.text == w.text && it.at == w.at } }
        for (w in new) if (w.cut && invented.none { it in w.text }) bad += "$what: cut: ${w.text}"
        // the tour's card lies over the page on purpose, which may have scrolled for it
        val page = if (app.top is Tour) start else emptySet(); val seen = new.filter { it.text.isNotBlank() && it.text !in page }; for (i in seen.indices) for (j in 0 until i) { val a = seen[i]; val b = seen[j]; val x = a.at.intersect(b.at); if (x.width > 2 * u && x.height > 4 * u) bad += "$what: over each other: ${a.text} and ${b.text}" }
        val p = app.top!!.focus.places.filter { (id, r) -> app.top!!.exists(id) && r.width > 0 && !id.startsWith("tab:") && !id.startsWith("vol:") }
        // a row of a list reaches on behind the edge of its list, but nothing of it is drawn there
        val lists = rule.onAllNodes(androidx.compose.ui.test.SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsProperties.VerticalScrollAxisRange), useUnmergedTree = true).fetchSemanticsNodes().map { it.boundsInRoot }
        fun drawn(r: Rect) = lists.firstOrNull { r.left >= it.left - 1 && r.right <= it.right + 1 && r.overlaps(it) }?.let { r.intersect(it) } ?: r
        for ((id, r) in p) if (r.left < screen.left - 1 || r.right > screen.right + 1) bad += "$what: $id leaves the screen: $r"
        val l = p.toList().filter { (id, _) -> !id.startsWith("more:") && id != "song.at" && id != "at" }; for (i in l.indices) for (j in 0 until i) { val x = drawn(l[i].second).intersect(drawn(l[j].second)); if (x.width > 2 * u && x.height > 2 * u) bad += "$what: ${l[i].first} lies over ${l[j].first}" }
        return all }
    /** Names nobody gives a file, only for the tests: those are cut in the middle on purpose. */
    private val invented get() = listOf("rather long name", "A picture from")
    /** Every word of the first screen, also those further down. */
    private var start = emptySet<String>()
    private fun everything(c: Int, big: Boolean = false) = without { if (big) org.robolectric.RuntimeEnvironment.setFontScale(1.5f); open(s = { it.copy(controller = c) }); val bad = ArrayList<String>(); on { it.trashNow(listOf(File(pile.card.root, "Download/Notes.txt"), File(pile.card.root, "Download/Manual G2.pdf"))) }; settle(3500); val h = app.screen as HomeScreen; start = words().map { it.text }.toSet(); rule.runOnUiThread { h.scroll.dispatchRawDelta(9999f) }; settle(); start = start + words().map { it.text }; rule.runOnUiThread { h.scroll.dispatchRawDelta(-9999f) }; settle()
        for ((n, go) in pages() + states()) { on { it.closeAll(); it.goHome() }; settle(); val b = words(); on { go(it) }; settle(400); look(n, if (app.overlays.isEmpty()) emptyList() else { if (app.stack.size > 1) { val o = app.overlays.toList(); on { it.overlays.clear() }; val w = words(); on { it.overlays.addAll(o) }; w } else b }, bad); on { it.learning = null } }
        for (job in listOf(false, true)) for ((n, make) in names()) { on { it.closeAll(); it.goHome(); it.running = if (job) Running("Unpacking", 100, null).apply { seen = true; progress = Progress(45, 100, 45_000L, 100_000L, "x") } else null }; settle(); val b = words(); on { it.show(make(it)) }; settle(); look("$n${if (job) ", with a job" else ""}", if ((app.top as NameQuestion).page) b else b, bad) }
        on { it.running = null; it.closeAll(); it.goHome() }; settle(); val b = words(); for ((n, make) in windows(app)) { on { it.show(make()) }; settle(); look(n, b, bad); on { it.learning = null; it.closeAll() } }
        // access taken away, and everything that Hearth sets
        pile.files = false; pile.notes = false; on { it.goHome(); it.back() }; settle(); look("no access", emptyList(), bad); for (k in 0..4) { on { a -> a.goHome(); a.change { it.copy(setupStep = k) }; a.open(SetupScreen(a)) }; settle(); look("setup ${k + 1}, no access", emptyList(), bad) }; on { it.goHome(); it.open(SettingsPage(it, 5)) }; settle(); look("System, no access", emptyList(), bad); pile.files = true; pile.notes = true
        on { a -> a.withHearth(through = 1); a.change { it.copy(matchHearth = true, hearthButtons = true) } }; for (k in 0..5) { on { it.goHome(); it.open(SettingsPage(it, k)) }; settle(); look("settings ${k + 1} with Hearth", emptyList(), bad) }; for (k in listOf(0, 3)) { on { a -> a.goHome(); a.change { it.copy(setupStep = k) }; a.open(SetupScreen(a)) }; settle(); look("setup ${k + 1} with Hearth", emptyList(), bad) }
        if (big) org.robolectric.RuntimeEnvironment.setFontScale(1f); assertEquals("", bad.distinct().joinToString("\n")) }
    @Test fun nothingIsCutWide() = everything(1)
    @Test fun nothingIsCutWideByFinger() = everything(0)
    @Test fun nothingIsCutWideBig() = everything(1, true)
    @Test @Config(qualifiers = FULL) fun nothingIsCut1080() = everything(1)
    @Test @Config(qualifiers = SMALL) fun nothingIsCutSmall() = everything(1)
    @Test @Config(qualifiers = SQUARE) fun nothingIsCut43() = everything(1)
    @Test @Config(qualifiers = SQUARE) fun nothingIsCut43ByFinger() = everything(0)
    @Test @Config(qualifiers = SQUARE) fun nothingIsCut43Big() = everything(1, true)
    @Test @Config(qualifiers = EVEN) fun nothingIsCutEven() = everything(1)
    @Test @Config(qualifiers = EVEN) fun nothingIsCutEvenByFinger() = everything(0)
    @Test @Config(qualifiers = EVEN) fun nothingIsCutEvenBig() = everything(1, true)
    @Test @Config(qualifiers = PHONE) fun nothingIsCutPhone() = everything(0)
    @Test @Config(qualifiers = PHONE) fun nothingIsCutPhoneWithAController() = everything(1)
    @Test @Config(qualifiers = PHONE) fun nothingIsCutPhoneBig() = everything(0, true)
    @Test @Config(qualifiers = SMALL_PHONE) fun nothingIsCutSmallPhone() = everything(0)
    @Test @Config(qualifiers = SIDE) fun nothingIsCutSideways() = everything(0)
    @Test @Config(qualifiers = SIDE) fun nothingIsCutSidewaysWithAController() = everything(1)
    @Test @Config(qualifiers = SIDE) fun nothingIsCutSidewaysBig() = everything(0, true)

    /** On the page for a name or a password: the buttons beside each other where both fit, else under each other and as wide as the field; the D-pad reaches all of them, and nothing scrolls. */
    private fun page(c: Int, under: Boolean?) = without { open(s = { it.copy(controller = c) }); for ((n, make) in names()) { on { it.closeAll(); it.show(make(it)) }; settle(); val q = app.top as NameQuestion; assertEquals("$n: its own keys", app.ownKeys, q.page); if (!q.page) continue; val p = q.focus.places; val done = p["done"]!!; val no = p["no"]!!; val see = p["see"]
            for ((id, r) in p) assertTrue("$n: $id: $r", r.left >= 15 * u && r.right <= screen.right - 15 * u && r.bottom <= screen.bottom - 56 * u); val stacked = done.bottom <= no.top; if (under != null) assertEquals(n, under, stacked); if (!stacked) assertEquals(no.top, done.top, 1f)
            if (stacked) { assertEquals(n, done.left, no.left, 1f); assertEquals(n, done.right, no.right, 1f); assertTrue("as wide as the field", done.width >= screen.width * 0.25f) }; if (see != null) { assertTrue(see.bottom <= minOf(done.top, no.top)); assertEquals("read out whole", 1, rule.onAllNodesWithContentDescription("Show the password", useUnmergedTree = true).fetchSemanticsNodes().count { it.boundsInRoot.width > 0 }) }
            // what the D-pad reaches from the keys
            val seen = LinkedHashSet<String>(); val todo = ArrayDeque(listOf(q.focus.at)); while (todo.isNotEmpty()) { val at = todo.removeFirst(); if (!seen.add(at)) continue; for (d in listOf(Btn.UP, Btn.DOWN, Btn.LEFT, Btn.RIGHT)) { rule.runOnUiThread { q.focus.at = at; app.press(d) }; if (q.focus.at !in seen) todo += q.focus.at } }; for (id in p.keys) assertTrue("$n: $id is reached, of $seen", id in seen)
            if (stacked) { on { it.top!!.focus.at = see?.let { "see" } ?: "done" }; val way = if (see != null) listOf("see", "done", "no") else listOf("done", "no"); for (w in way.drop(1)) { press(Btn.DOWN); assertEquals(n, w, at) }; for (w in way.dropLast(1).reversed()) { press(Btn.UP); assertEquals(n, w, at) } } } }
    @Test fun theNamesPage() = page(1, false)
    @Test @Config(qualifiers = SMALL) fun theNamesPageSmall() = page(1, null)
    @Test @Config(qualifiers = SQUARE) fun theNamesPage43() = page(1, null)
    @Test @Config(qualifiers = EVEN) fun theNamesPageEven() = page(1, true)
    @Test @Config(qualifiers = PHONE) fun theNamesPageOnAPhone() = page(1, false)
    @Test @Config(qualifiers = SMALL_PHONE) fun theNamesPageOnASmallPhone() = page(1, false)
    @Test @Config(qualifiers = SIDE) fun theNamesPageSideways() = page(0, false)
    @Test @Config(qualifiers = EVEN) fun theNamesPageByFinger() = page(0, null)

    private fun pic(name: String, k: Int, job: Boolean = false) { open(); on { it.show(names()[k].second(it)) }; if (job) { on { it.running = Running("Unpacking", 100, null).apply { seen = true; progress = Progress(45, 100, 45_000L, 100_000L, "x") } } }; shot(name); on { it.running = null } }
    @Test @Config(qualifiers = EVEN) fun nameEven() = pic("name_keys_11", 0)
    @Test @Config(qualifiers = EVEN) fun renameEven() = pic("rename_keys_11", 1)
    @Test @Config(qualifiers = EVEN) fun wrongPasswordEven() = pic("wrong_password_keys_11", 9, true)
    @Test @Config(qualifiers = SQUARE) fun password43() = pic("password_keys_43", 7)
}
