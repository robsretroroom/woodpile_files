package app.hearth.woodpile

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.text.TextLayoutResult
import app.hearth.woodpile.files.*
import app.hearth.woodpile.firelight.FireController
import app.hearth.woodpile.ui.*
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.*
import org.junit.Test
import org.robolectric.annotation.Config
import java.io.File

const val SMALL_PHONE = "w360dp-h640dp-port-xhdpi"
const val PHONE_411 = "w411dp-h891dp-port-420dpi"

/** The guide's two tests (every window with its buttons, every list with its fade), the setup's buttons, and the large row of a page. */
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
            "ItemMenu, a file" to { OptionsMenu(a, listOf(zip), null) }, "ItemMenu, a long name" to { OptionsMenu(a, listOf(named), null) }, "StartMenu" to { StartMenu(a, a.top!!) }, "Details" to { Details(a, named) }, "PackQuestion" to { PackQuestion(a, listOf(named, picture)) {} },
            "UnpackQuestion" to { UnpackQuestion(a, zip, null, files = 1200) }, "UpdateQuestion" to { UpdateQuestion(a) }, "ChangesWindow" to { ChangesWindow(a, a.changesText()!!) },
            "NameQuestion, a name" to { NameQuestion(a, "Name of the archive", long, "Name") {} }, "NameQuestion, a password" to { NameQuestion(a, "That password is not right", "secret", "Password", secret = true) {} },
            "LearnWindow" to { LearnWindow(a) }, "SliderWindow" to { SliderWindow(a, "Sound volume", 60) {} }, "AboutWindow" to { AboutWindow(a) }, q("Question, no backup") { noBackup(a, Backups.Before.OUT) {} }, q("Question, a failed backup") { noBackup(a, Backups.Before.FAILED) {} }, q("Question, no folder") { noBackup(a, Backups.Before.NONE) {} }, "JobWindow, counted" to { JobWindow(a, Running("Deleting", 340, null).apply { progress = Progress(11, 340, 0, 0, long) }) }) }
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
                if (w is LearnWindow) { if (w.focus.at != "") bad += "$n: ${w.focus.at} has the focus"; return }; if (lit == null) { bad += "$n, $at: the focus is on ${w.focus.at}, which isn't there"; return }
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

    /** On a window every button is quiet or has the accent: never glass, and never red. Looked at as it is drawn, in every window, and in the tour. */
    @Test fun noButtonOfAWindowIsGlass() { open(); on { it.updates.fetch = { json }; it.updates.check(true) }; val f = File("build/tmp/glass.png"); val bad = ArrayList<String>(); var n = 0
        fun near(a: Int, b: Int) = listOf(16, 8, 0).all { kotlin.math.abs((a shr it and 255) - (b shr it and 255)) <= 5 }
        fun look(name: String, w: Layer, buttons: (String) -> Boolean) { val ids = w.focus.places.keys.filter { buttons(it) && w.exists(it) }
            for (id in ids) { val other = w.focus.places.keys.firstOrNull { it != id && w.exists(it) }; if (other != null) on { w.focus.at = other }; settle(); rule.onRoot().captureRoboImage(f.path); val p = android.graphics.BitmapFactory.decodeFile(f.path); val r = w.focus.places[id]!!; val c = p.getPixel((r.left + 9 * u).toInt(), r.center.y.toInt()); n++
                // the quiet look is the text's colour, thinly, on the solid window: read beside the button
                val ground = p.getPixel((r.left - 5 * u).toInt(), r.center.y.toInt()); val ok = other == null && near(c, app.pal.focusFill.toArgb()) || near(c, app.pal.accent.toArgb()) || listOf(16, 8, 0).all { (c shr it and 255) - (ground shr it and 255) in 8..60 }
                if (!ok) bad += "$name: $id is ${Integer.toHexString(c)} on ${Integer.toHexString(ground)}" } }
        for ((name, make) in windows(app)) { lateinit var w: Window; on { w = make(); it.show(w) }; settle(); if (!(w is NameQuestion && (w as NameQuestion).page)) look(name, w, ::button); on { it.learning = null; it.closeAll() } }
        on { it.startTour() }; for (i in 0..4) { look("the tour's card ${i + 1}", app.top!!) { it in setOf("next", "back", "skip") }; on { it.top!!.focus.at = "next" }; if (i < 4) press(Btn.A) }
        assertEquals("", bad.joinToString("\n")); assertTrue("$n buttons", n > 40)
        // and by its name in the code: no other look can come in
        val code = sources.filter { "/firelight/" !in it.path.replace('\\', '/') }.joinToString("\n") { it.readText() }; val names = Regex("""class (\w+)\(.*: Window\(app""").findAll(code).map { it.groupValues[1] }.toList() + listOf("Question", "Window"); for (w in names) for (b in Regex("""Pill\(this@$w\b.*?FireButtonStyle\.(\w+)|(Pill|Round|Wide)\(this@$w\b""").findAll(code)) assertTrue("$w: ${b.value}", b.groupValues[1] in setOf("Quiet", "Accent")); assertFalse("FireButtonStyle.Danger" in code) }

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
    /** Down from the step leads to the buttons, up from them back to the step; the buttons stand at the same place in every step, 16 above the edge and 56 high. */
    private fun ways() { pile.files = false; pile.notes = false; pile.installs = false; open(s = { it.copy(setupDone = false, confirmLetter = "") }) { it.withHearth() }; val s = app.screen as SetupScreen; val ends = ArrayList<Float>(); val backs = ArrayList<Float>(); val lines = ArrayList<Float>(); fun low() = at == "next" || at == "back" || at == "open"
        for (step in SetupScreen.Step.entries) { assertEquals(step, s.step); val p = s.focus.places; settle()
            if (step != SetupScreen.Step.DONE) { on { s.focus.at = if (step == SetupScreen.Step.LOOK) "theme:0" else p.keys.first { it != "next" && it != "back" } }; var n = 0; while (!low()) { press(Btn.DOWN); assertTrue("$step: down never comes to the buttons, but to $at", n++ < 8) }
                val here = at; press(Btn.UP); assertFalse("$step: up leads back to the step", low()); press(Btn.DOWN); assertTrue("$step: and down again", low())
                for (b in listOf("next", "back").filter(s::exists)) { on { s.focus.at = b }; press(Btn.UP); assertFalse("$step: up from $b (first $here)", low()) } }
            whole(step)
            val main = p[if (step == SetupScreen.Step.DONE) "open" else "next"]!!; ends += main.right; lines += main.bottom; assertEquals("$step: 56 high", 56 * u, main.height, 1.5f); if (step != SetupScreen.Step.WELCOME) { backs += p["back"]!!.left; assertEquals(main.top, p["back"]!!.top, 1f); assertTrue("$step: the main one at the right", p["back"]!!.right < main.left) }
            assertTrue("$step has no hints", s.hints.isEmpty()); if (step != SetupScreen.Step.DONE) { on { s.focus.at = "next" }; press(Btn.A) } }
        val screen = rule.onRoot().fetchSemanticsNode().boundsInRoot; for ((n, l) in listOf("Next ends" to ends, "Back begins" to backs, "in one line" to lines)) assertTrue("$n at one place: $l", l.max() - l.min() < 1.5f)
        assertEquals("16 above the edge", screen.bottom - 16 * u, lines[0], 2f) }
    /** The buttons of a step are whole and on the screen, their words aren't cut, and nothing of the step comes near them. */
    private fun whole(step: Any) { val screen = rule.onRoot().fetchSemanticsNode().boundsInRoot; val s = app.screen!!; val p = s.focus.places.filterKeys { it in setOf("next", "back", "open") }; val top = p.values.minOf { it.top }
        p.forEach { (id, b) -> assertTrue("$step: $id is on the screen: $b", b.left >= 0 && b.right <= screen.right && b.bottom <= screen.bottom) }; p.values.sortedBy { it.left }.zipWithNext().forEach { (a, b) -> assertTrue("$step: beside each other", a.right < b.left) }; var words = 0
        texts().forEach { n -> val l = ArrayList<androidx.compose.ui.text.TextLayoutResult>(); n.config[SemanticsActions.GetTextLayoutResult].action!!.invoke(l); val b = n.boundsInRoot; val t = l[0].layoutInput.text.text
            if (p.values.any { it.contains(b.center) }) { if (t.length > 1) words++ /* not the key in "Back" */; assertFalse("$step: \"$t\" is cut", l[0].lineCount != 1 || l[0].isLineEllipsized(0) || l[0].multiParagraph.maxIntrinsicWidth > l[0].size.width + 1 || b.width + 1 < l[0].size.width) }
            else if (b.height > 0 && b.center.y < top) assertTrue("$step: \"$t\" ends above the buttons", b.bottom <= top) }
        assertEquals("$step: every button has its word", p.size, words) }
    @Test fun theWaysThroughTheSetup() = ways()
    @Test @Config(qualifiers = SMALL) fun theWaysThroughTheSetupOnASmallScreen() = ways()
    @Test @Config(qualifiers = PHONE) fun theWaysThroughTheSetupOnAPhone() = ways()
    @Test @Config(qualifiers = SMALL_PHONE) fun theWaysThroughTheSetupOnAPhone360Wide() = ways()
    @Test @Config(qualifiers = PHONE_411) fun theWaysThroughTheSetupOnAPhone411Wide() = ways()
    @Test @Config(qualifiers = SQUARE) fun theWaysThroughTheSetupOnASquareScreen() = ways()

    @Test @Config(qualifiers = EVEN) fun theWaysThroughTheSetupOnAnEvenScreen() = ways()
    @Test @Config(qualifiers = SIDE) fun theWaysThroughTheSetupOnAPhoneHeldSideways() = ways()

    /** A controller's first press only brings the key into "Back": nothing moves, and the focus stays. */
    @Test fun theFirstPressMovesNothing() = firstPress()
    @Test @Config(qualifiers = SQUARE) fun theFirstPressOnASquareScreen() = firstPress()
    @Test @Config(qualifiers = SMALL_PHONE) fun theFirstPressOnAPhone360Wide() = firstPress()
    @Test @Config(qualifiers = PHONE_411) fun theFirstPressOnAPhone411Wide() = firstPress()
    private fun firstPress() { val was = noticed(false); try { open(s = { it.copy(setupDone = false, controller = 0) }) { it.withHearth() }; val s = app.screen as SetupScreen
        for (step in SetupScreen.Step.entries) { noticed(false); settle(); assertEquals(step, s.step); val b = if (step == SetupScreen.Step.DONE) "open" else "next"; on { s.focus.at = b }; settle(); assertFalse(app.controller); val before = listOf(b, "back").map { s.focus.places[it].takeIf { _ -> s.exists(it) } }
            noticed(true); press(Btn.R1); settle(); assertTrue(app.controller); assertTrue("$step: no hints", rule.onAllNodes(androidx.compose.ui.test.hasContentDescription(", Select", substring = true), useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
            assertEquals("$step: keeps the focus", b, at); assertEquals("$step: stays in place", before, listOf(b, "back").map { s.focus.places[it].takeIf { _ -> s.exists(it) } }); whole(step); if (b == "next") press(Btn.A) } } finally { noticed(was) } }

    /** A window in the setup shows no hints, which would lie on "Next"; the same window over a page does. */
    private fun setupWindows() { open(s = { it.copy(setupDone = false, controller = 1) }) { it.withHearth() }
        fun hints() = rule.onAllNodes(androidx.compose.ui.test.hasContentDescription("B, ", substring = true), useUnmergedTree = true).fetchSemanticsNodes().size
        for (w in listOf<(App) -> Layer>({ LearnWindow(it) }, { Choose(it, "Kind", List(3) { n -> "Entry $n" }, 0) {} }, { Question(it, "Sure?", "A text", listOf(Act("No"), Act("Yes", main = true) {}), 0) })) { on { it.show(w(it)) }; settle(); assertTrue("it is open", app.top !is SetupScreen); assertEquals("${app.top!!::class.simpleName}: no hints", 0, hints()); on { it.overlays.clear(); it.learning = null } }
        on { it.change { s -> s.copy(setupDone = true, tourDone = true) }; it.goHome(); it.show(Question(it, "Sure?", "A text", listOf(Act("No"), Act("Yes", main = true) {}), 0)) }; settle(); assertTrue("over a page there are hints", hints() > 0) }
    @Test fun windowsInTheSetupHaveNoHints() = setupWindows()
    @Test @Config(qualifiers = SQUARE) fun windowsInTheSetupHaveNoHintsOnASquareScreen() = setupWindows()

    /** "Next" at the right edge of the tour's card, "Back" at the left, and "Skip tour", where it shows, after it. */
    private fun tourButtons(controller: Int) { open(s = { it.copy(controller = controller) }); on { it.startTour() }
        for (i in 0..4) { settle(); val p = app.top!!.focus.places; val card = rule.onNodeWithText("${i + 1} OF 5", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.left; val dots = minOf(400 * u, rule.onRoot().fetchSemanticsNode().boundsInRoot.width - 24 * u) - 44 * u
            assertEquals("$i: at the right edge", card + dots, p["next"]!!.right, 2f); val left = listOf("back", "skip").filter { app.top!!.exists(it) }.map { p[it]!! }; assertEquals("$i: Back", i > 0, app.top!!.exists("back")); if (left.isNotEmpty()) assertEquals("$i: at the left", card, left[0].left, 2f)
            (left + p["next"]!!).zipWithNext().forEach { (a, b) -> assertTrue("$i: in this order, with room between", b.left - a.right >= 9 * u) }; if (i < 4) press(Btn.A) } }
    @Test fun theToursButtons() = tourButtons(1)
    @Test @Config(qualifiers = PHONE) fun theToursButtonsOnAPhone() = tourButtons(0)
    @Test @Config(qualifiers = SMALL_PHONE) fun theToursButtonsOnAPhone360Wide() = tourButtons(0)

    // ---- the actions of a page ----
    /** On a narrow screen without a controller they are one large row: 56 high, 16 from the edges, 8 between them, the main one at the right. */
    private fun row() { open(s = { it.copy(controller = 0) }); val screen = rule.onRoot().fetchSemanticsNode().boundsInRoot
        fun look(what: String, end: Boolean, vararg ids: String) { settle(); val l = ids.map { app.top!!.focus.places[it] ?: throw AssertionError("$what: no $it") } + if (end) listOf(app.top!!.focus.places["search"]!!) else emptyList(); val w = (if (end) l.dropLast(1) else l).map { it.width }
            l.forEach { assertEquals("$what: 56 high", 56 * u, it.height, 1.5f); assertEquals("$what: 16 above the edge", screen.bottom - 16 * u, it.bottom, 2f) }; assertEquals("$what: 16 from the left", 16 * u, l.first().left, 2f); assertEquals("$what: 16 from the right", screen.right - 16 * u, l.last().right, 4f)
            l.zipWithNext().forEach { (a, b) -> assertEquals("$what: 8 between them", 8 * u, b.left - a.right, 2f) }; assertTrue("$what: equally wide: $w", w.max() - w.min() < 2.5f); if (end) assertEquals("$what: search is round", 56 * u, l.last().width, 1.5f)
            texts().forEach { n -> val r = ArrayList<TextLayoutResult>(); n.config[SemanticsActions.GetTextLayoutResult].action!!(r); if (l.any { it.contains(n.boundsInRoot.center) }) assertFalse("$what: “${r[0].layoutInput.text}” is cut", r[0].isLineEllipsized(0)) } }
        look("start", true, "addpin", "space"); on { it.showFolder(downloads) }; look("folder", true, "new", "sort"); on { (it.screen as FolderScreen).run { mark(list.entries.last()) } }; look("marked", false, "copy", "move", "share", "delete")
        on { it.goHome(); it.trashNow(listOf(File(downloads, "Manual G2.pdf"))) }; on { it.open(TrashScreen(it)) }; look("trash", false, "empty", "put"); on { it.goHome(); it.open(ResultScreen(it, "Old installers", listOf(picture to "x"))) }; look("results", false, "go")
        on { it.goHome(); it.open(TwoSides(it, listOf(picture), false)) }; press(Btn.A); on { it.touched = true }; look("copy", false, "new", "go"); on { it.goHome(); it.open(PickFiles(it, downloads, "Add", "Add") {}) }; look("pick", false, "go") }
    @Test @Config(qualifiers = PHONE) fun theActionsOfAPageAreOneLargeRow() = row()
    @Test @Config(qualifiers = SMALL_PHONE) fun theActionsOfAPageAreOneLargeRow360Wide() = row()
    /** Whether the kit has noticed a controller; only a real press sets it otherwise. */
    @Suppress("UNCHECKED_CAST") private fun noticed(on: Boolean): Boolean { val f = FireController::class.java.declaredFields.first { it.name.startsWith("inUse") }.apply { isAccessible = true }; val m = f.get(FireController) as androidx.compose.runtime.MutableState<Boolean>; val was = m.value; rule.runOnUiThread { m.value = on }; return was }

    // ---- the sizes of text ----
    /** Sizes the kit has no name for: the file, how many, and why. */
    private val ownSizes = mapOf<String, Pair<Int, String>>()
    @Test fun textSizesComeFromTheKit() { val bad = sources.filter { "/firelight/" !in it.path.replace('\\', '/') }.mapNotNull { f -> val n = Regex("""\b[0-9.]+f?\.sp\b""").findAll(f.readText()).count(); if (n > (ownSizes[f.name]?.first ?: 0)) "${f.name}: $n sizes of its own" else null }
        assertTrue(bad.joinToString("\n"), bad.isEmpty()) }
    private fun sweep(what: String, bad: ArrayList<String>) { rule.onAllNodes(androidx.compose.ui.test.SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult), useUnmergedTree = true).fetchSemanticsNodes().filter { it.layoutInfo.isPlaced && it.boundsInRoot.width > 0 && it.boundsInRoot.height > 0 }.forEach { n -> val l = ArrayList<androidx.compose.ui.text.TextLayoutResult>(); n.config[androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult].action!!.invoke(l); l.firstOrNull()?.let { r -> if (r.isLineEllipsized(r.lineCount - 1) || r.lineCount == 1 && r.size.width < r.multiParagraph.maxIntrinsicWidth - 1 && r.layoutInput.maxLines == 1) bad += "$what: ${r.layoutInput.text}" } } }
    private fun everyWindow() { open(); val bad = ArrayList<String>(); for ((name, make) in windows(app)) { on { it.closeAll(); it.show(make()) }; settle(); val b = ArrayList<String>(); sweep(name, b); bad += b; on { it.learning = null; it.closeAll() } }; settle(); val page = ArrayList<String>(); sweep("", page); assertEquals(emptyList<String>(), bad.distinct().filter { x -> page.none { x.endsWith(it) } }) }
    @Test fun sweep169() = everyWindow()
    @Test @Config(qualifiers = SQUARE) fun sweep43() = everyWindow()
    @Test @Config(qualifiers = EVEN) fun sweep11() = everyWindow()
    @Test @Config(qualifiers = PHONE) fun sweepPhone() = everyWindow()
    @Test @Config(qualifiers = SIDE) fun sweepSide() = everyWindow()
}
