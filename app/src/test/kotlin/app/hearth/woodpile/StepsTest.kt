package app.hearth.woodpile

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.click
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import com.github.takahirom.roborazzi.captureRoboImage
import app.hearth.woodpile.archive.Contents
import app.hearth.woodpile.archive.Item
import app.hearth.woodpile.files.Outcome
import app.hearth.woodpile.firelight.FireAboutWords
import app.hearth.woodpile.firelight.FireController
import app.hearth.woodpile.firelight.FireMessageSpec
import app.hearth.woodpile.firelight.FireType
import app.hearth.woodpile.firelight.fireSearchBelow
import app.hearth.woodpile.ui.*
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.*
import org.junit.Test
import org.robolectric.annotation.Config
import java.io.File

/** One step back, and closing; the settings, the search, the tour and the hints of kit 42. */
class StepsTest : Shots() {
    private val downloads get() = File(pile.card.root, "Download"); private val pictures get() = File(pile.inner.root, "Pictures")
    private val u get() = org.robolectric.RuntimeEnvironment.getApplication().resources.displayMetrics.let { unit(it.widthPixels.toFloat(), it.heightPixels.toFloat(), it.density) }
    private val left get() = pile.asked.count { it == "leave" }
    /** Android's back, as the window hands it on. */
    private fun android() { rule.runOnUiThread { app.touch { app.goBack(android = true) } }; settle(60) }
    private fun shows(t: String) = rule.onAllNodesWithText(t, useUnmergedTree = true).fetchSemanticsNodes().size
    private fun sees(t: String) = rule.onAllNodesWithText(t, substring = true, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    private fun tap(at: Offset) { rule.onRoot().performTouchInput { click(at) }; settle(80) }
    private fun hint(words: String) = rule.onAllNodesWithContentDescription(words, useUnmergedTree = true).fetchSemanticsNodes().first().boundsInRoot
    @Suppress("UNCHECKED_CAST") private fun <T> without(f: () -> T): T { val v = FireController::class.java.declaredFields.first { it.name.startsWith("inUse") }.apply { isAccessible = true }.get(FireController) as androidx.compose.runtime.MutableState<Boolean>; val was = v.value; v.value = false; try { return f() } finally { v.value = was } }

    // ---- closing ----
    private fun asks(first: () -> Unit, second: () -> Unit, letter: Boolean) { val n = left; first(); assertEquals("not yet", n, left); assertEquals(if (letter) 1 else 0, shows("again to close Woodpile")); assertEquals(if (letter) 0 else 1, shows("Go back again to close Woodpile")); second(); assertEquals("now", n + 1, left); assertNull(app.closing) }
    private fun closes() { val b = { press(Btn.B) }; val a = { android() }; asks(b, b, true); asks(a, a, false); asks(b, a, true); asks(a, b, false)
        val n = left; press(Btn.B); settle(2800); assertNotNull(app.closing); settle(300); assertNull("3 seconds", app.closing); press(Btn.B); assertEquals("too late, so it asks again", n, left)
        for (x in listOf(Btn.R3, Btn.L2, Btn.DOWN)) { if (app.closing == null) press(Btn.B); assertNotNull(app.closing); press(x); assertNull("${x.name} takes it away", app.closing); on { it.closeAll() } }
        press(Btn.B); on { it.touch { } }; assertNull("and so does a tap", app.closing); assertEquals(n, left)
        press(Btn.B); on { it.say("Something else") }; assertNull("one message at a time", app.closing); press(Btn.B); assertNull(app.note); settle(3200) }
    @Test fun theFirstScreenAsksBeforeItCloses() { open(); closes() }
    @Test fun withoutAccessToTheFilesToo() { pile.files = false; open(); closes() }
    @Test @Config(qualifiers = PHONE) fun onAPhoneToo() = without { open(s = { it.copy(controller = 0) }); closes() }
    @Test fun theVeryFirstStepAsksToo() { open(s = { it.copy(setupDone = false) }); closes(); on { it.top!!.focus.at = "next" }; press(Btn.A); val n = left; press(Btn.B); assertEquals("one step back", SetupScreen.Step.WELCOME, (app.screen as SetupScreen).step); assertNull(app.closing); assertEquals(n, left) }
    @Test fun aSetupRunAgainOnlyGoesBack() { open(); on { it.open(SetupScreen(it)) }; press(Btn.B); assertTrue(app.top is HomeScreen); assertNull(app.closing); assertEquals(0, left) }
    @Test fun theLetterIsTheOneOnTheButton() { open(s = { it.copy(confirmLetter = "B") }); press(Btn.B); assertEquals("A", app.letter(Btn.B)); val r = rule.onNodeWithText("again to close Woodpile", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot; assertTrue(rule.onAllNodesWithText("A", useUnmergedTree = true).fetchSemanticsNodes().any { kotlin.math.abs(it.boundsInRoot.center.y - r.center.y) < 4 * u && it.boundsInRoot.right < r.left }) }
    /** B and Android's back lead to the same place from everywhere. */
    @Test fun bothDoTheSame() { open(); val ways = listOf<(App) -> Unit>({ it.showFolder(downloads) }, { it.showFolder(downloads); (it.screen as FolderScreen).let { f -> f.enter(File(downloads, "Wallpapers")) } }, { it.showFolder(downloads); (it.screen as FolderScreen).marks += File(downloads, "Notes.txt") }, { it.open(SettingsHome(it)); it.open(SettingsPage(it, 2)) }, { it.open(SearchScreen(it, null)) }, { it.open(TrashScreen(it)) }, { it.open(TwoSides(it, listOf(File(downloads, "Notes.txt")), false)) }, { it.show(StartMenu(it, it.screen!!)) }, { it.startTour() }, { it.open(ViewerScreen(it, listOf(File(pictures, "Lake.png")), File(pictures, "Lake.png"))) })
        fun where() = "${app.stack.map { it::class.simpleName }} ${app.overlays.map { it::class.simpleName }} ${app.top!!.focus.at} ${(app.screen as? FolderScreen)?.let { it.dir.path + it.marks.size }}"
        for ((i, w) in ways.withIndex()) { fun go(back: () -> Unit): String { on { it.closeAll(); it.goHome(); w(it) }; settle(100); back(); return where() }; val b = go { press(Btn.B) }; assertEquals("way $i", b, go { android() }); assertNull(app.closing) }; assertEquals(0, left) }
    /** Closing is only leaving: what is being copied goes on, to its end. */
    @Test fun aCopyGoesOnAfterClosing() { open(Dispatchers.IO); val gate = java.util.concurrent.CountDownLatch(1); var done = false; val to = File(pile.inner.root, "To").apply { mkdirs() }; val f = File(downloads, "Notes.txt")
        on { a -> a.run("Copying", 1, "Notes.txt", { st, ask, rep -> gate.await(); a.mover.copy(listOf(f), to, st, ask, rep) }, quiet = true) { o -> done = o.ok } }; assertNotNull(app.running)
        press(Btn.B, Btn.B); assertEquals(1, left); assertNotNull("it still runs", app.running); assertFalse(app.running!!.stop.stopped); gate.countDown(); until("the copy") { app.running == null }; assertTrue(done); assertEquals(f.length(), File(to, "Notes.txt").length()) }

    /** 12 above the hints, and in the setup 12 above the large buttons, wherever they begin. */
    private fun stands(setup: Boolean, controller: Int) = without { open(s = { it.copy(setupDone = !setup, controller = controller) }); val high = rule.onRoot().fetchSemanticsNode().boundsInRoot.height
        fun low(t: String) = rule.onNodeWithText(t, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.center.y + FireMessageSpec.HEIGHT.value * u / 2
        val floor = if (setup) app.top!!.focus.places["next"]!!.top else if (app.showsHints) high - 56 * u else high - 82 * u
        if (setup) assertEquals("one row of buttons", high - 72 * u, floor, 2f)
        android(); assertEquals(floor - 12 * u, low("Go back again to close Woodpile"), 2f); on { it.touch { } }; press(Btn.B); assertEquals(floor - 12 * u, low("again to close Woodpile"), 2f); on { it.say("Something") }; assertEquals("any message", floor - 12 * u, low("Something"), 2f) }
    @Test fun theMessageStandsRight() = stands(false, 1)
    @Test fun theMessageStandsRightInTheSetup() = stands(true, 1)
    @Test @Config(qualifiers = SQUARE) fun theMessageStandsRightInTheSetup43() = stands(true, 1)
    @Test @Config(qualifiers = EVEN) fun theMessageStandsRightInTheSetupEven() = stands(true, 0)
    @Test @Config(qualifiers = PHONE) fun theMessageStandsRightInTheSetupOnAPhone() = stands(true, 0)
    @Test @Config(qualifiers = SMALL_PHONE) fun theMessageStandsRightInTheSetupOnAPhone360Wide() = stands(true, 1)
    @Test @Config(qualifiers = SIDE) fun theMessageStandsRightInTheSetupSideways() = stands(true, 0)

    // ---- a file from another app ----
    @Test fun aFileFromAnotherAppLeadsBackToIt() { open(); val pic = File(pictures, "Lake.png"); val video = File(pile.inner.root, "Movies/Holiday.mkv")
        for (below in listOf<(App) -> Unit>({ it.goHome() }, { it.showFolder(downloads) })) for (f in listOf(pic, video)) for (back in listOf({ press(Btn.B) }, { android() })) { on(below); val was = app.screen; val n = left; on { it.openFor(f, listOf(f)) }; assertNotSame(was, app.screen)
            press(Btn.Y); if (f == pic) { back(); assertEquals("what was hidden comes back first", n, left) }; back(); assertEquals("${f.name}: at the first press", n + 1, left); assertNull("without a message", app.closing); assertSame(was, app.screen); back(); assertEquals("only once", n + 1, left); on { it.touch { } } }
        // a window over it is a step of its own
        on { it.goHome(); it.openFor(pic, listOf(pic)) }; press(Btn.X); assertTrue(app.top is OptionsMenu); val n = left; press(Btn.B); assertTrue(app.top is ViewerScreen); assertEquals(n, left); press(Btn.B); assertEquals(n + 1, left) }
    @Test fun aStartByItselfDoesNotCount() { open(); val pic = File(pictures, "Lake.png"); on { it.openFor(pic, listOf(pic)); it.startedAlone() }; press(Btn.B); assertTrue(app.top is HomeScreen); assertEquals(0, left); assertNull(app.closing); press(Btn.B); assertNotNull(app.closing) }
    /** A picture opened inside Woodpile never leaves it. */
    @Test fun whatIsOpenedHereStaysHere() { open(); on { it.showFolder(pictures) }; press(Btn.A); assertTrue(app.top is ViewerScreen); press(Btn.B); assertTrue(app.top is FolderScreen); assertEquals(0, left) }
    @Test fun aSongFromAnotherApp() { open(); val song = File(downloads, "Campfire.mp3"); on { it.openFor(song, listOf(song)) }; assertEquals(song, app.player.song); assertTrue(app.top is HomeScreen); press(Btn.B); assertEquals("no step is left", 1, left); assertNull(app.closing); assertEquals("the music goes on", song, app.player.song); press(Btn.B); assertEquals(1, left); assertNotNull(app.closing) }

    // ---- the settings ----
    @Test fun theSettingsOpenOnThePageOpenLast() { open(); fun cards() { on { it.closeAll(); it.goHome(); it.open(SettingsHome(it)) } }; cards(); assertEquals("a new start: the first card", "card:0", at)
        for (b in listOf(Btn.L1, Btn.R1)) { press(b); assertEquals(0, (app.top as SettingsPage).page); press(Btn.B); assertEquals("card:0", at) }
        press(Btn.RIGHT, Btn.A); assertEquals(1, (app.top as SettingsPage).page); press(Btn.R1, Btn.R1); assertEquals(3, (app.top as SettingsPage).page); assertEquals("a page opens on its first row", "theme:0", at); press(Btn.B); assertEquals("card:3", at); for (b in listOf(Btn.L1, Btn.R1)) { press(b); assertEquals(3, (app.top as SettingsPage).page); press(Btn.B); assertEquals("card:3", at) }
        press(Btn.LEFT, Btn.LEFT, Btn.UP); cards(); assertEquals("also after they were closed", "card:3", at)
        press(Btn.A); press(Btn.L1, Btn.L1, Btn.L1, Btn.L1); assertEquals("round and round", 5, (app.top as SettingsPage).page); press(Btn.B); assertEquals("card:5", at)
        on { it.goHome(); it.open(SettingsPage(it, 4)) }; cards(); assertEquals("opened from somewhere else", "card:4", at); press(Btn.A); android(); assertEquals("card:4", at)
        // a tap on a tab
        press(Btn.A); tap(rule.onAllNodesWithText("Player", useUnmergedTree = true).fetchSemanticsNodes().first().boundsInRoot.center); assertEquals(1, (app.top as SettingsPage).page); press(Btn.B); assertEquals("card:1", at) }
    @Test fun backStandsOnTheRowThatWasLeft() { open(); fun row(p: Int, id: String, back: Int = 1) { on { it.closeAll(); it.goHome(); it.open(SettingsPage(it, p)); it.top!!.focus.at = id }; press(Btn.A); assertFalse("$id opens something", app.top is SettingsPage); repeat(back) { press(Btn.B) }; assertTrue(app.top is SettingsPage); assertEquals(id, at) }
        row(0, "sort"); row(0, "trash"); row(1, "subs"); row(3, "volume"); row(4, "pad"); row(4, "learn"); row(5, "changes"); row(5, "about"); row(5, "licences") }
    @Test fun theThemesHaveASecondLine() { open(); assertEquals(listOf("Light" to "Light background", "Dark" to "The default", "AMOLED" to "True black", "Follow system" to "Switches with Android"), app.settingsPages()[3].rows.take(4).map { it.title to it.sub }); on { it.open(SettingsPage(it, 3)) }; for (t in listOf("Light background", "The default", "True black", "Switches with Android")) assertEquals(1, shows(t)) }
    @Test fun thePanelIs244Wide() { open(); on { it.open(SettingsPage(it, 0)) }; assertEquals(244 * u, rule.onAllNodesWithText("ABOUT THIS SETTING", useUnmergedTree = true).fetchSemanticsNodes().let { app.screen!!; rule.onAllNodes(androidx.compose.ui.test.hasTestTag("about"), useUnmergedTree = true).fetchSemanticsNodes().single().boundsInRoot.width }, 1.5f) }
    @Test fun sortBy() { open(); val r = app.settingsPages()[0].rows[0]; assertEquals("Sort by", r.title); assertEquals("Sorting, hidden files, trash", app.settingsPages()[0].card!!.sub); assertEquals(listOf("Newest first", "Oldest first", "By name", "Biggest first"), Sort.entries.map { it.words }) }

    // ---- the Start menu ----
    @Test fun theStartMenuInAFolder() { open(); on { it.showFolder(downloads) }; press(Btn.START)
        val y = listOf("Settings", "View", "Sort by", "Home", "New folder", "Search here", "Free up space", "Trash").map { w -> rule.onAllNodesWithContentDescription(w, useUnmergedTree = true).fetchSemanticsNodes().maxOf { it.positionInRoot.y } }; assertEquals(y.sorted(), y); assertEquals(8, y.toSet().size); assertTrue(sees("List")); assertTrue(sees("Newest first"))
        press(Btn.DOWN, Btn.A); assertTrue("at once, without a window", app.top is FolderScreen); assertTrue((app.screen as FolderScreen).grid); assertTrue(rule.onAllNodesWithContentDescription("View: Pictures", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty())
        press(Btn.START, Btn.DOWN); assertTrue(sees("Pictures")); press(Btn.A); assertFalse((app.screen as FolderScreen).grid); assertTrue(rule.onAllNodesWithContentDescription("View: List", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty())
        press(Btn.START, Btn.DOWN, Btn.DOWN, Btn.A); assertEquals(1, shows("Sort Downloads by")); press(Btn.DOWN, Btn.DOWN, Btn.A); assertEquals(Sort.NAME, (app.screen as FolderScreen).list.sort); assertEquals("saved as before", mapOf(downloads.path to Sort.NAME), app.s.sorts) }

    // ---- the search ----
    private fun nothing() { on { it.goHome(); it.showFolder(downloads); it.touched = false; it.open(SearchScreen(it, downloads)) }; settle(200) }
    private fun type(q: String) { on { (it.screen as SearchScreen).ask(q) }; settle(600) }
    private fun words() = app.top!!.hints.map { it.btn.name + " " + it.word }
    private fun wider(below: Boolean) { open(); nothing(); val s = app.screen as SearchScreen; assertFalse(s.exists("wider")); type("zebra"); assertEquals(1, shows("Nothing found")); assertEquals(1, shows("Not in Downloads.")); assertFalse(sees("Try everywhere")); assertTrue(s.exists("wider")); assertTrue("R1 Everywhere" in words())
        val b = s.focus.places["wider"]!!; val root = rule.onRoot().fetchSemanticsNode().boundsInRoot; assertTrue("whole: $b", b.height > 43 * u && b.left > 0 && b.right < root.right && b.bottom < root.bottom); val keys = s.focus.places.filterKeys { it.startsWith("k:") }; assertTrue("$keys, $b", keys.size > 30); if (below) assertTrue("below the keys", keys.values.all { it.bottom < b.top }) else assertTrue("beside them", keys.values.all { it.right < b.left })
        // from every key at that side
        val rows = keys.keys.groupBy { it.split(":")[1].toInt() }; for ((r, l) in rows) { val id = if (below) (if (r == rows.keys.max()) l.first() else continue) else l.maxBy { it.split(":")[2].toInt() }; on { s.focus.at = id }; press(if (below) Btn.DOWN else Btn.RIGHT); assertEquals("from $id", "wider", at); assertEquals(listOf("L1 Keys", "A Select", "B Back"), words()); press(Btn.L1); assertEquals(id, at) }
        press(Btn.R1); assertEquals("wider", at); press(if (below) Btn.UP else Btn.LEFT); assertTrue("back to the keys: $at", at.startsWith("k:"))
        // nothing anywhere: back to the letter
        on { s.focus.at = "k:3:2" }; press(Btn.R1, Btn.A); settle(400); assertEquals("k:3:2", at); assertFalse("it was everywhere already", s.exists("wider")); assertFalse("R1 Everywhere" in words()); assertEquals(1, shows("Everywhere")); assertTrue(sees("No file or folder has"))
        // found: the first result
        nothing(); val t = app.screen as SearchScreen; type("kindling"); assertTrue(t.hits.isEmpty()); press(Btn.R1, Btn.A); settle(400); assertEquals(listOf("03 Kindling.mp3"), t.hits.map { it.name }); assertEquals("s:0", at); assertEquals("the small button says so", 1, shows("Everywhere")); press(Btn.L1); assertEquals("k:1:0", at)
        // a finger
        nothing(); type("kindling"); tap(app.top!!.focus.places["wider"]!!.center); settle(400); assertEquals("s:0", at) }
    @Test fun searchEverywhere() = wider(false)
    @Test @Config(qualifiers = SQUARE) fun searchEverywhere43() = wider(false)
    @Test @Config(qualifiers = EVEN) fun searchEverywhereOnAnEvenScreen() = wider(true)
    @Test @Config(qualifiers = PHONE) fun searchEverywhereUpright() = wider(true)
    @Test @Config(qualifiers = SMALL) fun searchEverywhereSmall() = wider(false)
    @Test @Config(qualifiers = PHONE) fun searchEverywhereWithAndroidsKeys() = without { open(s = { it.copy(controller = 0) }); on { it.showFolder(downloads); it.touched = true; it.open(SearchScreen(it, downloads)) }; type("kindling"); assertEquals(1, shows("Not in Downloads.")); tap(app.top!!.focus.places["wider"]!!.center); settle(400); assertEquals("s:0", at); nothing(); on { it.touched = true }; type("zebra"); tap(app.top!!.focus.places["wider"]!!.center); settle(400); assertTrue(app.top!!.exists(at)) }
    @Test @Config(qualifiers = EVEN) fun onASquareScreenTheResultsStandBelow() { open(); on { it.open(SearchScreen(it, null)) }; assertEquals(1, shows("Pick letters above. Results show up here.")); type("me"); press(Btn.R1); val p = app.top!!.focus.places; assertEquals("s:0", at); assertTrue(p.filterKeys { it.startsWith("k:") }.values.all { it.bottom < p["s:0"]!!.top }); press(Btn.UP); assertTrue("one row of keys fewer", at.startsWith("k:4")); press(Btn.DOWN); assertEquals("s:0", at); assertTrue(fireSearchBelow(androidx.compose.ui.unit.Dp(467f), androidx.compose.ui.unit.Dp(467f))) }

    // ---- the tour ----
    /** Start ends it on every card, also after going back one, and the page behind never gets that press. */
    private fun tour(controller: Int) = without { open(s = { it.copy(controller = controller) }); val q = app.sounds as Quiet
        for (card in 0..4) for (back in listOf(false, true)) { if (back && card == 4) continue; on { it.startTour() }; repeat(card + if (back) 1 else 0) { press(Btn.A) }; if (back) press(Btn.B); val t = app.top as Tour; assertEquals(card, t.step); settle()
            val says = rule.onAllNodesWithContentDescription("Start, Skip tour", useUnmergedTree = true).fetchSemanticsNodes().count { it.layoutInfo.isPlaced && it.boundsInRoot.width > 0 }.coerceAtMost(1); val button = "skip" in t.focus.places && t.exists("skip"); assertEquals("card $card: the hint", if (controller == 1 && card < 4) 1 else 0, says); assertEquals("card $card: the button", controller == 0 && card < 4, button)
            q.played.clear(); press(Btn.START); assertTrue("card $card: over", app.overlays.isEmpty()); assertTrue(app.top is HomeScreen); assertEquals(1, app.stack.size) } }
    @Test fun startOnlyEndsTheTour() = tour(1)
    @Test @Config(qualifiers = SQUARE) fun startOnlyEndsTheTour43() = tour(1)
    @Test @Config(qualifiers = PHONE) fun startOnlyEndsTheTourUpright() = tour(1)
    @Test @Config(qualifiers = PHONE) fun theTourByTouch() = tour(0)

    // ---- the setup ----
    @Test fun theConfirmButton() { for (hearth in listOf(false, true)) { if (!hearth) open(s = { it.copy(setupDone = false) }) else on { a -> a.withHearth(); a.change { it.copy(confirmLetter = "", confirmIsB = false) }; a.top!!.focus.at = "confirm" }
            assertEquals(1, shows("Press here, then press the button you use to confirm")); on { it.top!!.focus.at = "confirm" }; press(Btn.A); assertEquals(1, shows("Press the button you use to confirm")); assertEquals(1, shows("Then choose the letter on it.")); assertEquals(1, shows("Cancel")); on { it.learning!!.invoke(true) }; assertEquals("the one Android calls B", "c:1", at); press(Btn.A); assertEquals(1, shows("B confirms. Press to change")); assertEquals("no value at the right", 0, shows("B confirms")) } }
    @Test fun theLastStepWithoutFiles() { pile.files = false; open(s = { it.copy(setupDone = false, setupStep = 4) }); assertEquals(1, shows("Almost ready")) }

    // ---- windows, licences, hints ----
    /** Whatever stands beside the main button, and a "Close" alone. */
    @Test fun buttonsBesideTheMainOneAreQuiet() { val src = File(generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "NOTICE.md").exists() }, "app/src/main/kotlin/app/hearth/woodpile/ui"); val pills = src.listFiles()!!.flatMap { f -> Regex("""Pill\(this@(\w+), "(\w+)", "([^"]+)"([^;}]*)""").findAll(f.readText()).map { it.groupValues }.toList() }
        val bad = pills.filter { (_, who, _, word, rest) -> (word in setOf("Cancel", "Close", "Not now", "Later", "Copy details") && who != "CrashScreen" || who == "Tour" && word in setOf("Back", "Skip tour")) && "FireButtonStyle.Quiet" !in rest }.map { "${it[1]}: ${it[3]}" }; assertEquals("also alone", emptyList<String>(), bad) }
    @Test fun woodpilesOwnerIsNamedAsInAbout() { open(); assertEquals(FireAboutWords.COPYRIGHT, app.licences().first { it.name == "Woodpile" }.owner) }
    /** The first of two keys does what the first button does, the second one and the word what the second does. */
    @Test fun aTapOnEachOfTwoKeys() { open()
        // the first key at the left end of the hint, its word at the right end
        fun one(words: String) = hint(words).let { Offset(it.left + 8 * u, it.center.y) }
        fun two(words: String) = hint(words).let { Offset(it.right - 8 * u, it.center.y) }
        fun page() = (app.top as SettingsPage).page
        on { it.open(SettingsPage(it, 2)) }; tap(one("L1 or R1, Page")); assertEquals(1, page()); tap(two("L1 or R1, Page")); assertEquals(2, page())
        val h = hint("L1 or R1, Page"); val ways = generateSequence(3 * u) { it + 4 * u }.takeWhile { it < h.width }.map { x -> val was = page(); tap(hint("L1 or R1, Page").let { Offset(it.left + x, it.center.y) }); (page() - was).mod(6) }.toList(); val turn = ways.indexOf(1); assertTrue("$ways", turn in 5..13 && ways.take(turn).all { it == 5 } && ways.drop(turn).all { it == 1 })
        on { it.goHome(); it.showFolder(pictures) }; press(Btn.RIGHT, Btn.RIGHT, Btn.A); val v = app.top as ViewerScreen; val i = v.i; tap(two("L1 or R1, Previous, next")); assertEquals(i + 1, v.i); tap(one("L1 or R1, Previous, next")); assertEquals(i, v.i)
        on { it.goHome(); it.open(TwoSides(it, listOf(File(downloads, "Notes.txt")), false)) }; tap(one("L1 or R1, Side")); assertTrue(at, at.startsWith("x:")); tap(two("L1 or R1, Side")); assertTrue(at, at.startsWith("t:"))
        val q = app.sounds as Quiet; on { it.goHome(); it.open(LicencesScreen(it, it.licences())) }; q.played.clear(); tap(one("L1 or R1, Scroll")); assertTrue("nothing above the beginning: ${q.played}", q.played.isEmpty()); tap(two("L1 or R1, Scroll")); assertEquals("down", 1, q.played.size); tap(one("L1 or R1, Scroll")); assertEquals("and up again", 2, q.played.size) }
    /** A tap on "A" in the bar while a window is open presses something in that window, never the page behind it. */
    private fun tapsA() { open(); val f = File(downloads, "Notes.txt"); val q = { app.top!! }
        on { it.showFolder(downloads); it.show(Question(it, "Sure?", "A text", listOf(Act("Cancel"), Act("Go", main = true) { it.say("Went") }))) }; tap(hint("A, Select").center); assertTrue(q() is FolderScreen); assertEquals("Went", app.note?.text); assertTrue(pile.asked.isEmpty()); assertEquals(downloads, (app.screen as FolderScreen).dir)
        on { it.showFolder(downloads, f) }; tap(hint("X, Options").center); assertTrue(q() is OptionsMenu); tap(hint("A, Open").center); assertTrue("beside the menu a tap only closes it: ${q()}", q() is FolderScreen); tap(hint("X, Options").center); press(Btn.A); assertTrue(q() is ShareWindow); tap(hint("A, Select").center); assertEquals("the first app", listOf("open Notes.txt with Gallery"), pile.asked); assertTrue(q() is FolderScreen)
        tap(hint("Start, Menu").center); assertTrue(q() is StartMenu); tap(hint("A, Open").center); assertTrue("beside the menu a tap only closes it: ${q()}", q() is FolderScreen); assertEquals("the file behind is left alone", 1, pile.asked.size)
        on { it.goHome(); it.askTrash(listOf(f)) }; tap(hint("A, Select").center); assertTrue("Cancel", f.exists()); assertTrue(q() is HomeScreen); on { it.show(Details(it, f)) }; tap(hint("A, Close").center); assertTrue(q() is HomeScreen) }
    @Test fun aTapOnAStaysInTheWindow() = tapsA()
    @Test @Config(qualifiers = SQUARE) fun aTapOnAStaysInTheWindow43() = tapsA()
    @Test @Config(qualifiers = PHONE) fun aTapOnAStaysInTheWindowUpright() = tapsA()
    /** Woodpile sizes its text by the screen: Android's large letters change nothing, so nothing can be cut off by them. */
    @Test fun largeLettersChangeNothing() { org.robolectric.RuntimeEnvironment.setFontScale(1.5f); open(); on { it.showFolder(downloads) }; press(Btn.START); assertEquals(1.5f, org.robolectric.RuntimeEnvironment.getApplication().resources.configuration.fontScale)
        val l = ArrayList<androidx.compose.ui.text.TextLayoutResult>(); rule.onAllNodes(androidx.compose.ui.test.SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult), useUnmergedTree = true).fetchSemanticsNodes().forEach { it.config[androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult].action!!.invoke(l) }; assertTrue(l.size > 20); assertEquals(setOf(1f), l.map { it.layoutInput.density.fontScale }.toSet()) }

    // ---- by finger alone ----
    private val inside = Contents(listOf("one.txt", "two.txt", "three.txt").map { Item(it, false, 1, 0) }, false, 3, 1)
    private fun hold(id: String) { val r = app.top!!.focus.places[id]!!; rule.onRoot().performTouchInput { longClick(r.center) }; settle(80) }
    private fun there(id: String) = app.top!!.exists(id) && id in app.top!!.focus.places
    /** The new buttons: only on a narrow screen without a controller, and each at its time. */
    private fun fingers(alone: Boolean) = without { open(s = { it.copy(controller = if (alone) 0 else 1) }); val f = File(downloads, "Notes.txt"); on { it.showFolder(downloads) }; val s = app.screen as FolderScreen
        assertTrue("View", there("view")); if (app.narrow && !alone) for (id in listOf("new", "sort", "search", "more:0", "more:1")) assertFalse("$id is for a finger", s.exists(id) || id in s.focus.places); assertFalse(there("dots")); if (alone) { val r = s.focus.places["view"]!!; val root = rule.onRoot().fetchSemanticsNode().boundsInRoot; val time = rule.onNodeWithText("16:48", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot; if (app.upright) assertEquals("at the right end", root.right - 16 * u, r.right, 2f) else assertTrue("right before the time: $r, $time", time.left - r.right in 8 * u..20 * u); tap(r.center); assertTrue(s.grid); assertTrue(rule.onAllNodesWithContentDescription("View: Pictures", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()); tap(s.focus.places["view"]!!.center); assertFalse(s.grid) }
        on { s.marks += f; s.marks += File(downloads, "Manual G2.pdf") }; if (app.narrow) assertFalse("not while marking", there("view")); assertEquals("dots", alone, there("dots")); for (id in listOf("copy", "move", "share", "delete")) if (app.narrow) assertTrue(there(id))
        if (alone) { assertTrue("at the right of All", s.focus.places["all"]!!.right < s.focus.places["dots"]!!.left); tap(s.focus.places["dots"]!!.center); assertTrue(app.top is OptionsMenu); assertEquals(1, shows("Pack")); on { it.closeAll() }; assertEquals("they stay marked", 2, s.marks.size) }
        on { it.goHome(); it.open(ArchiveScreen(it, File(downloads, "Saves backup.zip"), inside)) }; val a = app.screen as ArchiveScreen; assertEquals("on every row", if (alone) 3 else 0, (0..2).count { there("more:$it") })
        if (alone) { tap(a.focus.places["more:1"]!!.center); assertEquals(listOf(1, 1, 1), listOf("Unpack", "Unpack all", "Add files").map(::shows).map { minOf(it, 1) }); tap(rule.onNodeWithText("Unpack", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.center); assertTrue(app.top is UnpackQuestion); assertEquals("that one", 1, shows("Unpack three.txt")); on { it.closeAll() }
            hold("a:0"); assertEquals(listOf("one.txt"), a.marks.toList()); assertFalse("no dots while marking", there("more:1")); assertFalse(there("add")); assertEquals(1, shows("Unpack 1 marked")); tap(a.focus.places["a:2"]!!.center); assertEquals(1, shows("Unpack 2 marked")); assertEquals(0, shows("Unpack all")); tap(a.focus.places["all"]!!.center); assertTrue(app.top is UnpackQuestion); assertEquals("only those", 1, shows("Unpack 2 things")); on { it.closeAll(); a.marks.clear() }; assertEquals(1, shows("Unpack all")); assertTrue(there("add")) }
        else { on { a.marks += "one.txt" }; for (id in listOf("all", "add")) assertEquals("$id: only where the page has it", !app.narrow, app.top!!.exists(id)) } }
    @Test @Config(qualifiers = PHONE) fun byFingerAlone() = fingers(true)
    @Test @Config(qualifiers = SQUARE) fun byFingerAlone43() = fingers(true)
    @Test @Config(qualifiers = EVEN) fun byFingerAloneEven() = fingers(true)
    @Test @Config(qualifiers = PHONE) fun withAControllerNothingIsNew() = fingers(false)
    @Test @Config(qualifiers = SQUARE) fun withAControllerNothingIsNew43() = fingers(false)
    @Test fun sidewaysNothingIsNew() = fingers(false)
    /** The new buttons show the focus, and do the same with A. */
    @Test @Config(qualifiers = PHONE) fun theNewButtonsHaveAFocus() = without { open(s = { it.copy(controller = 0) }); fun looks(id: String) { settle(); val r = app.top!!.focus.places[id]!!; val back = app.top!!.focus.at
            fun px(): Int { val f = File("build/tmp/focus.png"); rule.onRoot().captureRoboImage(f.path); return android.graphics.BitmapFactory.decodeFile(f.path).getPixel(r.center.x.toInt(), (r.top + 5 * u).toInt()) }
            on { it.top!!.focus.at = id }; assertEquals("$id is filled", app.pal.focusFill.toArgb(), px()); on { it.top!!.focus.at = back }; assertNotEquals(app.pal.focusFill.toArgb(), px()) }
        on { it.showFolder(downloads) }; looks("view"); on { (it.screen as FolderScreen).marks += File(downloads, "Notes.txt") }; looks("dots"); on { it.goHome(); it.open(ArchiveScreen(it, File(downloads, "Saves backup.zip"), inside)) }; on { it.top!!.focus.at = "a:0" }; looks("more:1") }
    /** Holding the folder opened last, a storage or a pinned folder opens the menu of X, with a finger and with A; a short press opens it. */
    private fun holds() { open(); for (id in listOf("last", "vol:0", "vol:1", "pin:0")) { on { it.goHome() }; hold(id); assertTrue("$id: a menu", app.top is ItemMenu); assertEquals("$id", 1, shows("Details")); press(Btn.B); assertTrue(app.top is HomeScreen)
            on { it.top!!.focus.at = id }; assertTrue(app.canHold()); on { it.hold() }; assertTrue(app.top is ItemMenu); press(Btn.B); on { it.top!!.focus.at = id }; press(Btn.X); assertTrue(app.top is ItemMenu); press(Btn.B); tap(app.top!!.focus.places[id]!!.center); assertTrue("$id opens", app.top is FolderScreen) } }
    @Test fun holdingOnTheFirstScreen() = holds()
    @Test @Config(qualifiers = PHONE) fun holdingOnTheFirstScreenOfAPhone() = holds()
    /** The title gets shorter, the buttons stay whole. */
    private fun fullHeader() = without { val long = File(pile.inner.root, "A folder with a name so long that no phone in the world could ever show the whole of it").apply { mkdirs() }; val files = (1..100).map { pile.file(File(long, "File $it.txt"), 10, 1.0) }; open(s = { it.copy(controller = 0) }); on { it.showFolder(long) }; settle(); val s = app.screen as FolderScreen; val right = rule.onRoot().fetchSemanticsNode().boundsInRoot.right
        fun whole(id: String) { val r = s.focus.places[id]!!; assertTrue("$id: $r", r.width > 43 * u && r.height > 43 * u && r.right <= right - 15 * u && r.left > s.focus.places["back"]!!.right) }
        whole("view"); on { s.marks.addAll(files) }; assertEquals(1, shows("100 marked")); whole("all"); whole("dots"); assertTrue(s.focus.places["all"]!!.right < s.focus.places["dots"]!!.left) }
    @Test @Config(qualifiers = PHONE) fun aFullHeader() = fullHeader()
    @Test @Config(qualifiers = SMALL_PHONE) fun aFullHeader360() = fullHeader()
    @Test @Config(qualifiers = SQUARE) fun aFullHeader43() = fullHeader()
    @Test @Config(qualifiers = EVEN) fun aFullHeaderEven() = fullHeader()

    // ---- the line beside a folder's name ----
    private fun laidOut(): List<androidx.compose.ui.text.TextLayoutResult> { val l = ArrayList<androidx.compose.ui.text.TextLayoutResult>(); rule.onAllNodes(androidx.compose.ui.test.SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult), useUnmergedTree = true).fetchSemanticsNodes().forEach { it.config[androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult].action!!.invoke(l) }; return l }
    /** What stands beside [name] in the header, and where; and where the name ends. */
    private fun beside(name: String): Triple<String, Rect?, Float> { val b = app.top!!.focus.places["back"]!!; val l = rule.onAllNodes(androidx.compose.ui.test.SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsProperties.Text), useUnmergedTree = true).fetchSemanticsNodes().filter { it.boundsInRoot.width > 0 && it.boundsInRoot.center.y in b.top..b.bottom && it.boundsInRoot.left > b.right && it.boundsInRoot.right <= (app.top!!.focus.places["all"]?.left ?: Float.MAX_VALUE) && it.config[androidx.compose.ui.semantics.SemanticsProperties.Text].joinToString("") !in listOf("16:48", "82%") }.map { it.config[androidx.compose.ui.semantics.SemanticsProperties.Text].joinToString("") to it.boundsInRoot }
        fun its(t: String) = t == name || "…" in t && name.startsWith(t.substringBefore("…")) && name.endsWith(t.substringAfter("…"))
        val n = l.single { its(it.first) }.second; val rest = l.filter { !its(it.first) && it.second.left > n.left }; assertTrue("$rest", rest.size <= 1); return Triple(rest.firstOrNull()?.first ?: "", rest.firstOrNull()?.second, n.right) }
    /** The first of [lines] that fits whole is there, and nothing else. Gives it back. */
    private fun fits(name: String, vararg lines: String): String { val (t, r, end) = beside(name); val view = app.top!!.focus.places["view"]!!; val sans = laidOut().first { it.layoutInput.text.text == "New folder" }.layoutInput
        val ask = androidx.compose.ui.text.TextMeasurer(sans.fontFamilyResolver, sans.density, sans.layoutDirection); val style = androidx.compose.ui.text.TextStyle(fontFamily = sans.style.fontFamily, fontSize = FireType.BODY, fontWeight = androidx.compose.ui.text.font.FontWeight.Medium)
        val room = view.left - 12 * u - end - 14 * u; val wide = lines.map { ask.measure(it, style, softWrap = false).size.width }; val i = wide.indexOfFirst { it <= room - 3 }.let { if (it < 0) lines.size else it }; val may = wide.indexOfFirst { it <= room + 3 }.let { if (it < 0) lines.size else it }
        println("BESIDE $name: '$t', room $room, $wide"); assertTrue("$name: '$t' in $room for ${lines.toList()} $wide", t == lines.getOrElse(i) { "" } || t == lines.getOrElse(may) { "" }); if (r != null) assertTrue("$r whole before $view", r.right <= view.left - 11 * u && r.left >= end + 13 * u); return t }
    /** Reads files at once, or only when it is told to. */
    private class Late : kotlinx.coroutines.CoroutineDispatcher() { var hold = false; private val wait = ArrayList<Runnable>(); override fun dispatch(context: kotlin.coroutines.CoroutineContext, block: Runnable) { if (hold) wait += block else block.run() }; fun go() { hold = false; while (wait.isNotEmpty()) wait.removeAt(0).run() } }
    /** On a narrow screen without a controller the line gets shorter instead of going away, and never says the order. */
    private fun shorter(downloadsSay: String?) = without { val late = Late()
        val short = File(pile.inner.root, "Ab"); for (i in 1..3) pile.file(File(short, "$i.txt"), 10, 1.0); val long = File(pile.inner.root, "A folder with a name so long that no phone in the world could ever show the whole of it"); pile.file(File(long, "Inside/1.txt"), 10, 1.0); val empty = File(pile.inner.root, "None").apply { mkdirs() }
        open(late, s = { it.copy(controller = 0) }); fun go(d: File) { on { it.showFolder(d) }; settle() }
        go(downloads); val d = fits("Downloads", "SD card, 23 files", "SD card"); if (downloadsSay != null) assertEquals(downloadsSay, d)
        on { (it.screen as FolderScreen).press("view") }; assertEquals("the same with pictures", d, fits("Downloads", "SD card, 23 files", "SD card")); on { (it.screen as FolderScreen).press("view") }
        go(short); assertEquals("This device, 3 files", fits("Ab", "This device, 3 files", "This device")); go(empty); assertEquals("This device", fits("None", "This device"))
        go(long); assertEquals("", beside(long.name).first)
        go(File(downloads, "Wallpapers")); fits("Wallpapers", "Download, 12 files", "Download"); go(File(long, "Inside")); assertEquals("its place is too long", "", fits("Inside", "${long.name}, 1 file", long.name))
        go(pile.card.root); fits("SD card", "2 folders")
        // the first moment: the place alone, without a comma, then the number too
        for ((f, n, all) in listOf(Triple(short, "Ab", "This device, 3 files"), Triple(downloads, "Downloads", "SD card, 23 files"))) { on { it.goHome() }; late.hold = true; go(f); assertFalse((app.screen as FolderScreen).list.ready); fits(n, all.substringBefore(',')); rule.runOnUiThread { late.go() }; settle(); assertTrue((app.screen as FolderScreen).list.ready); fits(n, all, all.substringBefore(',')) }
        // while marking it is the size, as before
        on { (it.screen as FolderScreen).marks += File(downloads, "Notes.txt") }; assertEquals(if (downloadsSay == "SD card") "" else "2 KB", beside("1 marked").first) }
    @Test @Config(qualifiers = PHONE) fun theLineGetsShorter() = shorter("SD card, 23 files")
    @Test @Config(qualifiers = SMALL_PHONE) fun theLineGetsShorter360() = shorter(null)
    @Test @Config(qualifiers = EVEN) fun theLineGetsShorterEven() = shorter("SD card")
    @Test @Config(qualifiers = SQUARE) fun theLineGetsShorter43() = shorter("SD card, 23 files")
    @Test @Config(qualifiers = PHONE) fun withAControllerTheLineStays() { open(); on { it.showFolder(downloads) }; assertEquals("SD card, 23 files, newest first", beside("Downloads").first) }
    @Test @Config(qualifiers = SQUARE) fun withAControllerTheLineMakesRoomForTheTime43() { open(); on { it.showFolder(downloads) }; val (t, r, _) = beside("Downloads"); assertTrue(t, t in listOf("SD card, 23 files, newest first", "SD card, 23 files", "SD card")); assertTrue("whole, and clear of the time", r!!.right < rule.onNodeWithText("16:48", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.left - 8 * u) }
    /** With a controller too: before the files are counted, and in an empty folder, the place stands there without a comma. */
    private fun noLooseComma() { val late = Late(); val empty = File(pile.inner.root, "None").apply { mkdirs() }; open(late); late.hold = true; on { it.showFolder(downloads) }; assertFalse((app.screen as FolderScreen).list.ready); assertEquals("SD card", beside("Downloads").first)
        rule.runOnUiThread { late.go() }; settle(); beside("Downloads").first.let { assertTrue(it, it.startsWith("SD card, 23 files")) }; on { it.showFolder(empty) }; assertEquals("This device", beside("None").first) }
    @Test @Config(qualifiers = PHONE) fun noLooseCommaOnAPhone() = noLooseComma()
    @Test @Config(qualifiers = SQUARE) fun noLooseComma43() = noLooseComma()

    // ---- the first screen keeps still ----
    /** Where the page is too long by only a little, the tiles are lower by that, and no step moves it. [less]: by how much, in units. */
    private fun still(less: Float) { val many = (1..11).map { File(pile.inner.root, "Pinned $it").apply { mkdirs() }.path }; open(); val h = app.screen as HomeScreen
        for (cards in listOf(2, 1)) for (pins in listOf(0, 1, 3)) { pile.out = cards == 1; on { a -> a.change { it.copy(pins = many.take(pins)) }; a.refresh() }; on { h.focus.at = "last" }; val where = "$cards storages, $pins pinned"
            assertEquals("$where: nothing to scroll", 0, h.scroll.maxValue); val tile = h.focus.places["last"]!!; val pill = h.focus.places["addpin"]!!
            // every part of the page is rounded to whole pixels: together that is less than 1. What is given up is no more than needed: the page ends exactly where its place does
            assertEquals("$where: how high the tiles are", 272 - less, tile.height / u, if (less > 0) 1f else 0.5f); if (less > 0) assertEquals("$where: no more than needed", h.view.bottom, pill.bottom + 12 * u, 1.5f)
             assertTrue("$where: $pill whole in ${h.view}", pill.bottom <= h.view.bottom - 11 * u && pill.height > 43 * u)
            val seen = HashSet<String>(); for (b in List(6) { Btn.DOWN } + Btn.UP + Btn.RIGHT + List(6) { Btn.UP } + List(6) { Btn.DOWN }) { press(b); seen += at; assertEquals("$where: at $at", 0, h.scroll.value); assertEquals("$where: at $at", tile.top, h.focus.places["last"]!!.top, 0.01f) }
            for (id in listOf("addpin", "space")) { on { h.focus.at = id }; assertEquals("$where: $id", tile.top, h.focus.places["last"]!!.top, 0.01f) }; assertTrue("$seen", "addpin" in seen) }
        // with many pinned folders the page is really longer: there it scrolls, and the buttons are whole
        pile.out = false; on { a -> a.change { it.copy(pins = many) }; a.refresh() }; on { h.focus.at = "last" }; on { h.focus.at = "space" }; assertTrue("${h.scroll.value} of ${h.scroll.maxValue}", h.scroll.value > 0); assertEquals(272f, h.focus.places["last"]!!.height / u, 0.6f); assertTrue(h.focus.places["space"]!!.bottom <= h.view.bottom - 11 * u) }
    @Test @Config(qualifiers = FULL) fun theFirstScreenKeepsStill1080() = still(0f)
    @Test @Config(qualifiers = SIDE) fun theFirstScreenKeepsStillSideways() = still(0f)
    @Test fun theFirstScreenKeepsStill() = still(0f)
}
