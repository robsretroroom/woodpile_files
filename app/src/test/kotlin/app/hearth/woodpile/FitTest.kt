package app.hearth.woodpile

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.text.TextLayoutResult
import app.hearth.woodpile.files.*
import app.hearth.woodpile.firelight.FireController
import app.hearth.woodpile.ui.*
import org.junit.Assert.*
import org.junit.Test
import org.robolectric.annotation.Config
import java.io.File

const val SMALL_PHONE = "w360dp-h640dp-port-xhdpi"
const val PHONE_411 = "w411dp-h891dp-port-420dpi"

/** The guide's two tests (every window with its buttons, every list with its fade), and the setup's buttons in the line of the hints. */
class FitTest : Shots() {
    private val downloads get() = File(pile.card.root, "Download"); private val picture get() = File(downloads, "Harbor at night.png"); private val zip get() = File(downloads, "Super Metroid.zip")
    private val u get() = org.robolectric.RuntimeEnvironment.getApplication().resources.displayMetrics.let { unit(it.widthPixels.toFloat(), it.heightPixels.toFloat(), it.density) }
    private val sources = File("src/main/kotlin").walk().filter { it.extension == "kt" }.toList()

    // ---- every window ----
    private val json = """[{"tag_name":"v0.10.10","body":"**Small things.** Make a backup first, because this version keeps its settings in another way.\n\n- Copies are faster.\n- The trash shows the way back to every folder it knows.\n- Two small fixes.\n- And more.","assets":[{"name":"Woodpile-0.10.10.apk","browser_download_url":"https://x/a.apk"},{"name":"Woodpile-0.10.10.apk.sha256","browser_download_url":"https://x/a.apk.sha256"}]}]"""
    private val long = "A picture from the last evening of the summer holidays, with a rather long name (2).png"
    /** Every window with as much in it as it can have. The names before the comma are the classes. */
    private fun windows(a: App): List<Pair<String, () -> Window>> { val saves = File(pile.card.root, "Hearth/Saves/snes/Super Metroid.srm"); val named = pile.file(File(downloads, long), 5000, 2.0); fun q(n: String, f: () -> Question) = n to f
        return listOf(
            q("Question, trash") { TrashQuestion(a, listOf(named), null) {} }, q("Question, saves") { TrashQuestion(a, listOf(saves), "Cauldron") {} }, q("Question, backups") { TrashQuestion(a, listOf(File(pile.card.root, "Hearth/Backups"), named), "") {} },
            q("Question, out of Hearth") { Question(a, "Move 340 things out of the Hearth folder?", "Other Firelight apps use this folder and won’t find it any more. A copy leaves everything where it is.", listOf(Act("Cancel"), Act("Move", main = true)), 0) },
            "ClashQuestion, files" to { ClashQuestion(a, Clash(named, picture, false, true, 4)) {} }, "ClashQuestion, folders" to { ClashQuestion(a, Clash(File(downloads, "Wallpapers"), File(pile.inner.root, "Pictures"), true, true, 12)) {} },
            "JobWindow" to { JobWindow(a, Running("Copying", 340, null).apply { progress = Progress(11, 340, 1_200_000_000, 4_000_000_000, long) }) },
            "Troubles, few" to { Troubles(a, Outcome(12, 0, listOf(Failure("/a/$long", Why.TOO_BIG)), false)) }, "Troubles, many" to { Troubles(a, Outcome(12, 0, Why.entries.map { Failure("/a/$long", it) }, false)) },
            "Choose, order" to { SortMenu(a, Listing(a, downloads)) }, "Choose, with lines" to { Choose(a, "Kind of archive", Packs.words, 0, Packs.subs) {} }, "Choose, long" to { Choose(a, long, List(14) { "Entry $it" }, -1) {} },
            "OptionsMenu" to { OptionsMenu(a, listOf(zip), null) }, "StartMenu" to { StartMenu(a, a.top!!) }, "Details" to { Details(a, named) }, "PackQuestion" to { PackQuestion(a, listOf(named, picture)) {} },
            "UnpackQuestion" to { UnpackQuestion(a, zip, null, files = 1200) }, "UpdateQuestion" to { UpdateQuestion(a) }, "ChangesWindow" to { ChangesWindow(a, a.changesText()!!) }, "CrashScreen" to { CrashScreen(a, "x") },
            "NameQuestion, a name" to { NameQuestion(a, "Name of the archive", long, "Name") {} }, "NameQuestion, a password" to { NameQuestion(a, "That password is not right", "secret", "Password", secret = true) {} },
            "LearnWindow" to { LearnWindow(a) }, "SliderWindow" to { SliderWindow(a, "Sound volume", 60) {} }, "AboutWindow" to { AboutWindow(a) }, q("Question, no backup") { noBackup(a, Backups.Before.OUT) {} }, q("Question, a failed backup") { noBackup(a, Backups.Before.FAILED) {} }) }
    /** The items that are buttons; everything else is a row of a list. */
    private fun button(id: String) = id.startsWith("b:") || id in setOf("keep", "skip", "replace", "stop", "hide", "ok", "no", "yes", "go", "done", "copy")
    private fun texts() = rule.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult), useUnmergedTree = true).fetchSemanticsNodes()
    private fun scrolls() = rule.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange), useUnmergedTree = true).fetchSemanticsNodes().map { it.config[SemanticsProperties.VerticalScrollAxisRange] }.filter { it.maxValue() > 0f }
    private fun fit(controller: Int, keys: Boolean) {
        open(s = { it.copy(controller = controller) }); on { it.updates.fetch = { json }; it.updates.check(true) }; on { it.closeAll() }; if (!keys) on { it.touched = true }
        val under = scrolls().size; val bad = ArrayList<String>(); val all = windows(app); val screen = rule.onRoot().fetchSemanticsNode().boundsInRoot
        for ((n, make) in all) { lateinit var w: Window; on { w = make(); it.show(w) }; settle(); assertSame(n, w, app.top)
            val p = w.focus.places; val floor = screen.bottom - (if (app.showsHints) 56 * u else 0f)
            fun look(at: String) { val lit = p[w.focus.at]; val b = p.filterKeys(::button)
                b.forEach { (id, r) -> if (r.height < 44 * u - 1.5f) bad += "$n, $at: the button $id is ${r.height / u} high, not 44"; if (r.top < screen.top || r.bottom > floor + 1 || r.left < screen.left || r.right > screen.right) bad += "$n, $at: the button $id isn't on the screen: $r" }
                if (lit == null) { bad += "$n, $at: the focus is on ${w.focus.at}, which isn't there"; return }
                if (lit.top < screen.top - 1 || lit.bottom > floor + 1) bad += "$n, $at: ${w.focus.at} has the focus and isn't on the screen: $lit"
                if (!button(w.focus.at)) b.forEach { (id, r) -> if (r.overlaps(lit.deflate(2f))) bad += "$n, $at: ${w.focus.at} lies under the button $id" } }
            look("opened")
            // a text that got less room than it needs would be cut off without a word
            texts().forEach { t -> val r = ArrayList<TextLayoutResult>(); t.config[SemanticsActions.GetTextLayoutResult].action!!(r); r.firstOrNull()?.let { if (it.size.height < it.multiParagraph.height - 1.5f) bad += "$n: “${it.layoutInput.text}” is cut off" } }
            // every item can be reached and is seen then; what is too long for the window can be read to its end
            repeat(24) { press(Btn.DOWN); look("down $it") }; scrolls().drop(under).forEach { if (it.value() < it.maxValue() - 1 && w !is StartMenu) bad += "$n: its end can't be reached (${it.value()} of ${it.maxValue()})" }
            repeat(24) { press(Btn.UP); look("up $it") }; scrolls().drop(under).forEach { if (it.value() > 1) bad += "$n: its beginning can't be reached" }
            on { it.learning = null; it.closeAll() } }
        assertTrue(bad.distinct().take(40).joinToString("\n"), bad.isEmpty()); println("WINDOWS ${all.size} opened")
        // a new window has to be added above
        val known = all.map { it.first.substringBefore(',') }.toSet(); val there = sources.flatMap { f -> Regex("""class (\w+)\(.*\) : Window\(app""").findAll(f.readText()).map { it.groupValues[1] } }.toSet(); assertTrue(there.size > 14); assertEquals(there, known) }
    @Test @Config(qualifiers = SMALL) fun everyWindowFitsOnTheSmallestScreen() = fit(1, true)
    @Test @Config(qualifiers = SMALL_PHONE) fun everyWindowFitsOnASmallPhone() = fit(0, false)

    // ---- every list ----
    /** Lists that scroll without a fade: the file, and why. There is none at the moment. */
    private val without = mapOf<String, String>()
    @Test fun everyListHasItsFade() { val scroll = Regex("""\.(verticalScroll|horizontalScroll|scrollable)\(|\b(LazyColumn|LazyRow|LazyVerticalGrid|LazyHorizontalGrid|LazyVerticalStaggeredGrid|HorizontalPager|VerticalPager)\("""); val fade = Regex("""\.(fireListFade|fireSideFade|fireEdgeFade)\("""); var n = 0
        val bad = sources.flatMap { f -> f.readLines().mapIndexedNotNull { i, l -> val s = scroll.findAll(l).count(); n += s; if (s > fade.findAll(l).count() && f.name !in without) "${f.name}:${i + 1} scrolls without a fade" else null } }
        assertTrue(bad.joinToString("\n"), bad.isEmpty()); assertTrue("only $n lists found", n > 12); println("LISTS $n with a fade, ${without.size} without")
        assertTrue("the kit's fade, not one of our own", sources.none { Regex("""fun Modifier\.fireListFade""").containsMatchIn(it.readText()) }) }

    // ---- the setup ----
    @Test fun allThreeCardsAreInView() { open(s = { it.copy(setupDone = false, confirmLetter = "") }) { it.withHearth() }; val p = app.top!!.focus.places; assertTrue("nothing to scroll", scrolls().isEmpty())
        val l = listOf("match", "layout", "confirm").map { p[it]!! }; l.zipWithNext().forEach { (a, b) -> assertTrue(a.bottom < b.top) }; assertTrue("above the buttons", l.last().bottom + 8 * u < p["next"]!!.top) }
    /** Down from the step leads to the buttons, up from them back to the step; the buttons stand at the same place in every step. */
    private fun ways() { pile.files = false; pile.notes = false; pile.installs = false; open(s = { it.copy(setupDone = false, confirmLetter = "") }) { it.withHearth() }; val s = app.screen as SetupScreen; val starts = ArrayList<Float>(); val lines = ArrayList<Float>(); fun low() = at == "next" || at == "back" || at == "open"
        for (step in SetupScreen.Step.entries) { assertEquals(step, s.step); val p = s.focus.places; settle()
            if (step != SetupScreen.Step.DONE) { on { s.focus.at = if (step == SetupScreen.Step.LOOK) "theme:0" else p.keys.first { it != "next" && it != "back" } }; var n = 0; while (!low()) { press(Btn.DOWN); assertTrue("$step: down never comes to the buttons, but to $at", n++ < 8) }
                val here = at; press(Btn.UP); assertFalse("$step: up leads back to the step", low()); press(Btn.DOWN); assertTrue("$step: and down again", low())
                for (b in listOf("next", "back").filter(s::exists)) { on { s.focus.at = b }; press(Btn.UP); assertFalse("$step: up from $b (first $here)", low()) } }
            whole(step)
            val first = if (step == SetupScreen.Step.WELCOME) "next" else "back"; starts += p[first]!!.left; lines += p[first]!!.center.y; if (step != SetupScreen.Step.DONE) { on { s.focus.at = "next" }; press(Btn.A) } }
        assertEquals("they begin at one place: $starts", 1, starts.map { Math.round(it) }.toSet().size); assertEquals("in one line: $lines", 1, lines.map { Math.round(it) }.toSet().size)
        val screen = rule.onRoot().fetchSemanticsNode().boundsInRoot; assertEquals("the line of the hints", screen.bottom - 28 * u, lines[0], 2f) }
    /** The buttons of a step are whole and on the screen, their words aren't cut, and nothing of the step comes near them. */
    private fun whole(step: Any) { val screen = rule.onRoot().fetchSemanticsNode().boundsInRoot; val s = app.screen!!; val p = s.focus.places.filterKeys { it in setOf("next", "back", "open") }; val top = p.values.minOf { it.top }
        p.forEach { (id, b) -> assertTrue("$step: $id is on the screen: $b", b.left >= 0 && b.right <= screen.right && b.bottom <= screen.bottom) }; p.values.sortedBy { it.left }.zipWithNext().forEach { (a, b) -> assertTrue("$step: beside each other", a.right < b.left) }; var words = 0
        texts().forEach { n -> val l = ArrayList<androidx.compose.ui.text.TextLayoutResult>(); n.config[SemanticsActions.GetTextLayoutResult].action!!.invoke(l); val b = n.boundsInRoot; val t = l[0].layoutInput.text.text
            if (p.values.any { it.contains(b.center) }) { words++; assertFalse("$step: \"$t\" is cut", l[0].lineCount != 1 || l[0].isLineEllipsized(0) || l[0].multiParagraph.maxIntrinsicWidth > l[0].size.width + 1 || b.width + 1 < l[0].size.width) }
            else if (b.height > 0 && b.center.y < top) assertTrue("$step: \"$t\" ends above the buttons", b.bottom <= top) }
        assertEquals("$step: every button has its word", p.size, words) }
    @Test fun theWaysThroughTheSetup() = ways()
    @Test @Config(qualifiers = SMALL) fun theWaysThroughTheSetupOnASmallScreen() = ways()
    @Test @Config(qualifiers = PHONE) fun theWaysThroughTheSetupOnAPhone() = ways()
    @Test @Config(qualifiers = SMALL_PHONE) fun theWaysThroughTheSetupOnAPhone360Wide() = ways()
    @Test @Config(qualifiers = PHONE_411) fun theWaysThroughTheSetupOnAPhone411Wide() = ways()
    @Test @Config(qualifiers = SQUARE) fun theWaysThroughTheSetupOnASquareScreen() = ways()

    /** On 4:3 and on a phone held upright the buttons stand in the last line without hints too, so the first press on a controller moves nothing and takes no focus away. */
    @Test @Config(qualifiers = SQUARE) fun theFirstPressBringsTheHintsAndNextStays() = firstPress()
    @Test @Config(qualifiers = SMALL_PHONE) fun theFirstPressOnAPhone360Wide() = firstPress()
    @Test @Config(qualifiers = PHONE_411) fun theFirstPressOnAPhone411Wide() = firstPress()
    private fun firstPress() { val was = noticed(false); try { open(s = { it.copy(setupDone = false, controller = 0) }) { it.withHearth() }; val s = app.screen as SetupScreen; val screen = rule.onRoot().fetchSemanticsNode().boundsInRoot
        for (step in SetupScreen.Step.entries) { noticed(false); settle(); assertEquals(step, s.step); val b = if (step == SetupScreen.Step.DONE) "open" else "next"; on { s.focus.at = b }; settle(); assertFalse(app.showsHints); val before = s.focus.places[b]!!; assertEquals("$step: in the last line without hints", screen.bottom - 28 * u, before.center.y, 2f)
            noticed(true); press(Btn.R1); settle(); assertTrue("$step: the hints are there", app.showsHints); assertTrue(rule.onAllNodes(androidx.compose.ui.test.hasContentDescription(", Select", substring = true), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty())
            assertEquals("$step: keeps the focus", b, at); assertEquals("$step: stays in place", before, s.focus.places[b]!!); whole(step); if (b == "next") press(Btn.A) } } finally { noticed(was) } }
    /** Whether the kit has noticed a controller; only a real press sets it otherwise. */
    @Suppress("UNCHECKED_CAST") private fun noticed(on: Boolean): Boolean { val f = FireController::class.java.declaredFields.first { it.name.startsWith("inUse") }.apply { isAccessible = true }; val m = f.get(FireController) as androidx.compose.runtime.MutableState<Boolean>; val was = m.value; rule.runOnUiThread { m.value = on }; return was }

    // ---- the sizes of text ----
    /** Sizes the kit has no name for: the file, how many, and why. */
    private val ownSizes = mapOf<String, Pair<Int, String>>()
    @Test fun textSizesComeFromTheKit() { val bad = sources.filter { "/firelight/" !in it.path.replace('\\', '/') }.mapNotNull { f -> val n = Regex("""\b[0-9.]+f?\.sp\b""").findAll(f.readText()).count(); if (n > (ownSizes[f.name]?.first ?: 0)) "${f.name}: $n sizes of its own" else null }
        assertTrue(bad.joinToString("\n"), bad.isEmpty()) }
}
