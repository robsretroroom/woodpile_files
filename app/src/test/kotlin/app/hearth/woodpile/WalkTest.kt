package app.hearth.woodpile

import app.hearth.woodpile.files.Clash
import app.hearth.woodpile.ui.*
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.*
import org.junit.Test
import org.robolectric.annotation.Config
import java.io.File
import java.util.Random

/** The focus above all: everything can be reached with a controller, the focus always stands on something, and it is never lost. */
class WalkTest : Shots() {
    private val downloads get() = File(pile.card.root, "Download"); private val pictures get() = File(pile.inner.root, "Pictures")
    /** The focus stands on something that exists and is drawn. */
    private fun sound(where: String) { val t = app.top!!; val a = t.focus.at; assertTrue("$where: ${t::class.simpleName} has the focus on \"$a\", which is not there", t.exists(a)); if (!t.bare) assertTrue("$where: ${t::class.simpleName}: \"$a\" is not drawn, only ${t.focus.places.keys}", a in t.focus.places) }

    /** Goes to every item from every item: what is drawn has to be reachable from where the focus starts. */
    private fun reach(name: String) {
        settle(); val t = app.top!!; sound(name); val seen = LinkedHashSet<String>(); val todo = ArrayDeque(listOf(t.focus.at)); val dirs = listOf(Btn.UP, Btn.DOWN, Btn.LEFT, Btn.RIGHT)
        val drawn = HashSet<String>()
        while (todo.isNotEmpty() && seen.size < 90) { val a = todo.removeFirst(); if (!seen.add(a)) continue
            for (d in dirs) { rule.runOnUiThread { t.focus.at = a; t.settle() }; settle(20); drawn += t.focus.places.keys; press(d); sound("$name, ${d.name} from $a"); if (app.top !== t) throw AssertionError("$name: $d left the screen"); if (t.focus.at !in seen) todo += t.focus.at } }
        val missed = drawn.filter { it !in seen && t.exists(it) && t.rows?.index(it) == null && !it.startsWith("more:") } // the three dots are for a finger: X does the same
        assertTrue("$name: a controller can't reach $missed (reached $seen)", missed.isEmpty())
    }
    private fun everywhere(phone: Boolean) {
        val set: (Settings) -> Settings = { it.copy(pins = listOf(downloads.path, pictures.path, File(pile.inner.root, "Movies").path, File(pile.inner.root, "Music").path)) }
        pile.file(File(downloads, "Old one.apk"), 1000, 3.0); open(s = set)
        reach("home"); on { it.showFolder(downloads) }; reach("folder"); press(Btn.Y); reach("folder, marking"); on { it.goHome(); it.showFolder(pictures) }; reach("pictures")
        on { it.goHome(); it.open(TwoSides(it, listOf(File(downloads, "Notes.txt")), false)) }; reach("copy"); on { it.press(Btn.A) }; reach("copy, inside")
        on { it.goHome(); it.open(TrashScreen(it)) }; reach("empty trash"); on { it.goHome(); it.trashNow(listOf(File(downloads, "Notes.txt"), File(downloads, "Manual G2.pdf"))) }; on { it.open(TrashScreen(it)) }; reach("trash")
        on { it.goHome(); it.open(SpaceScreen(it, pile.inner)) }; reach("room"); on { it.goHome(); it.open(SettingsHome(it)) }; reach("settings")
        for (i in 0..5) { on { it.goHome(); it.open(SettingsPage(it, i)) }; reach("settings page $i") }
        on { a -> a.goHome(); a.withHearth(); a.change { it.copy(matchHearth = true, hearthButtons = true) } }; for (i in 2..4) { on { it.goHome(); it.open(SettingsPage(it, i)) }; reach("settings page $i, set by Hearth") }; on { a -> a.change { it.copy(matchHearth = false, hearthButtons = false) }; a.link.take(null) }
        on { it.goHome(); it.open(LicencesScreen(it, it.licences())) }; if (phone) { sound("licences"); on { it.press(Btn.A) }; assertTrue(app.top is LicencePage); reach("a licence"); press(Btn.DOWN, Btn.R1, Btn.B); assertTrue(app.top is LicencesScreen); assertEquals("back on its row", "l:0", at) } else reach("licences")
        on { it.goHome(); it.open(VideoScreen(it, File(pile.inner.root, "Movies/Holiday.mkv"), StillVideo())) }; reach("video")
        on { it.goHome(); it.open(SearchScreen(it, null)) }; sound("search")
        // windows
        on { it.goHome(); it.showFolder(downloads) }
        for (w in listOf<(App) -> Layer>({ OptionsMenu(it, listOf(File(downloads, "Campfire.mp3")), null) }, { StartMenu(it, it.screen!!) }, { PackQuestion(it, listOf(File(downloads, "Campfire.mp3"))) {} }, { UnpackQuestion(it, File(downloads, "Super Metroid.zip"), null) }, { TrashQuestion(it, listOf(File(downloads, "Campfire.mp3")), "Cauldron") {} }, { SliderWindow(it, "Volume", 40) {} },
            { ClashQuestion(it, Clash(File(downloads, "Campfire.mp3"), File(downloads, "Speedrun.mp4"), false, true, 3)) {} })) { on { it.show(w(it)) }; reach(app.top!!::class.simpleName!!); on { it.closeAll() } }
        on { it.goHome(); it.crashed("x") }; reach("crash"); press(Btn.B); assertTrue(app.top is HomeScreen)
        on { it.startTour() }; for (i in 1..5) { sound("tour $i"); press(Btn.A) }; assertTrue("the tour is over", app.overlays.isEmpty()); sound("after the tour")
    }
    @Test fun everythingCanBeReached() = everywhere(false)
    @Test @Config(qualifiers = PHONE) fun everythingCanBeReachedOnAPhone() = everywhere(true)
    @Test @Config(qualifiers = SQUARE) fun everythingCanBeReachedOnASquareScreen() = everywhere(true)

    /** Presses buttons without any sense, as a child would. Whatever happens, the focus stands on something. */
    private fun monkey(seed: Long, n: Int) { open(); val r = Random(seed); val b = Btn.entries.filter { it != Btn.L3 && it != Btn.R3 }; val way = ArrayList<String>()
        for (i in 1..n) { val x = if (r.nextInt(3) > 0) b[Btn.UP.ordinal - 2 + r.nextInt(4)] else b[r.nextInt(b.size)]; way += "${app.top!!::class.simpleName}:${app.top!!.focus.at} ${x.name}"; try { press(x); sound("press $i") } catch (e: Throwable) { throw AssertionError("seed $seed, after\n" + way.takeLast(12).joinToString("\n") + "\n" + e.message, e) } } }
    @Test fun anyButtons1() = monkey(1, 450)
    @Test fun anyButtons2() = monkey(2, 450)
    @Test @Config(qualifiers = PHONE) fun anyButtonsOnAPhone() = monkey(3, 450)

    @Test fun theFocusAfterDeletingAndComingBack() {
        open(); on { it.showFolder(downloads) }; press(Btn.DOWN, Btn.DOWN); val f = app.screen as FolderScreen; val gone = f.entry()!!; press(Btn.X); on { a -> a.top!!.focus.at = "o:0" }
        on { it.closeAll(); it.askTrash(listOf(gone.file)) }; assertEquals("the focus starts on Cancel", "b:0", at); press(Btn.RIGHT, Btn.A); settle(200)
        assertFalse(gone.file.exists()); sound("after deleting"); assertTrue(at.startsWith("f:")); assertTrue(f.list.entries.none { it.file == gone.file })
        press(Btn.UP, Btn.UP); on { it.open(TrashScreen(it)) }; press(Btn.A); press(Btn.A); settle(200); assertTrue("it is back", gone.file.exists()); sound("trash is empty again"); press(Btn.B); sound("back in the folder")
    }
    @Test fun backFromAPictureStandsOnThatPicture() { open(); on { it.showFolder(pictures) }; press(Btn.RIGHT, Btn.A); assertTrue(app.screen is ViewerScreen); press(Btn.R1, Btn.R1); val i = (app.screen as ViewerScreen).i; press(Btn.B); assertEquals("f:$i", at); sound("back from the picture") }
    @Test fun backFromAFolderStandsOnThatFolder() { open(); on { it.showFolder(downloads) }; assertEquals("f:0", at); press(Btn.A); assertEquals("Wallpapers", (app.screen as FolderScreen).dir.name); press(Btn.DOWN, Btn.B); assertEquals("Download", (app.screen as FolderScreen).dir.name); assertEquals("f:0", at) }
    @Test fun aCardThatIsPulledOutLeavesTheFocusOnSomething() { open(); on { it.showFolder(downloads) }; press(Btn.DOWN); pile.out = true; on { it.refresh() }; sound("the card is out"); press(Btn.B); sound("home without the card") }
    @Test fun theStartStandsOnTheFolderOpenedLast() { open(); assertEquals("last", at); press(Btn.A); assertEquals(downloads, (app.screen as FolderScreen).dir) }
    @Test fun oneSoundForOnePress() { open(); val q = app.sounds as Quiet; for (b in listOf(Btn.A, Btn.DOWN, Btn.X, Btn.B, Btn.Y, Btn.B, Btn.START, Btn.B, Btn.R1, Btn.B)) { q.played.clear(); press(b); assertTrue("${b.name}: ${q.played}", q.played.size <= 1) }; q.played.clear(); press(*Array(9) { Btn.UP }); assertEquals("Edge", q.played.last()) }

    @Test fun theStartMenuIsCalledMenu() { for (folder in listOf(false, true)) { if (!folder) open() else { press(Btn.B); on { it.showFolder(downloads) } }; press(Btn.START); assertTrue(app.top is StartMenu); assertTrue("the title, above the bar with its hint", rule.onAllNodesWithText("Menu", useUnmergedTree = true).fetchSemanticsNodes().any { it.boundsInRoot.bottom < 600f }) } }
    /** Between the colour and the thin edge the circle with the focus shows the cream of the focus, all around; the others don't. */
    @Test fun theColourWithTheFocusHasACreamRing() { open(); on { it.open(SettingsPage(it, 3)) }; press(Btn.DOWN, Btn.DOWN, Btn.DOWN, Btn.DOWN, Btn.DOWN, Btn.RIGHT); assertEquals("acc:1", at)
        val b = File("build/tmp/ring.png").let { f -> rule.onRoot().captureRoboImage(f.path); android.graphics.BitmapFactory.decodeFile(f.path) }; val cream = app.pal.focusFill.toArgb()
        fun ring(i: Int): List<Int> { val r = app.top!!.focus.places["acc:$i"]!!; val far = r.width / 2 * (19f + 3.5f) / 26f; return (0 until 8).map { k -> val w = Math.PI * k / 4; b.getPixel((r.center.x + far * kotlin.math.cos(w)).toInt(), (r.center.y + far * kotlin.math.sin(w)).toInt()) } }
        assertEquals(List(8) { cream }, ring(1)); assertTrue(ring(3).none { it == cream }); assertEquals("the colour itself stays", Accents.colors[1].toArgb(), app.top!!.focus.places["acc:1"]!!.center.let { b.getPixel(it.x.toInt(), it.y.toInt()) }) }

    // ---- the hints ----
    /** The touch area of a hint is as high as the bar, not only its key and its word. */
    @Test fun aTapAboveAHintCounts() { open(); val u = org.robolectric.RuntimeEnvironment.getApplication().resources.displayMetrics.let { unit(it.widthPixels.toFloat(), it.heightPixels.toFloat(), it.density) }; val screen = rule.onRoot().fetchSemanticsNode().boundsInRoot
        for (y in listOf(54f, 2f)) { val key = app.hintPlaces["START"]!!; rule.onRoot().performTouchInput { click(androidx.compose.ui.geometry.Offset(key.center.x, screen.bottom - y * u)) }; settle(); assertTrue("$y above the edge", app.top is StartMenu); press(Btn.B); assertTrue(app.top is HomeScreen) } }
    /** On the tour A goes on, whatever has the focus; only the last card names what A does. */
    @Test fun theToursNext() { open(); on { it.startTour() }; for (i in 0..4) { assertEquals(if (i < 4) "Next" else "Open my files", app.top!!.hints.first { it.btn == Btn.A }.word); press(Btn.A) }; assertTrue(app.top is HomeScreen) }

    // ---- the settings ----
    /** What Hearth sets: a stop for the focus, on which A does nothing, without a sound, and without its hint. Only a tap says who sets it. */
    @Test fun rowsThatHearthSets() { open(before = { a -> a.withHearth(accent = "Blue"); a.change { it.copy(matchHearth = true, hearthButtons = true) } }); val q = app.sounds as Quiet; fun hint() = app.top!!.hints.any { it.btn == Btn.A }
        fun still(id: String) { assertEquals(id, at); assertFalse("$id: no Select", hint()); val was = app.s; q.played.clear(); press(Btn.A); assertTrue("$id: ${q.played}", q.played.isEmpty()); assertSame(was, app.s); assertNull("$id says nothing", app.note); assertTrue("$id opens nothing", app.overlays.isEmpty())
            val r = (app.top as SettingsPage).current!!; assertTrue("$id: ${r.about}", r.about.startsWith("Set in Hearth: ") && r.about.endsWith(" off on the Hearth page to choose here.")) }
        on { it.open(SettingsPage(it, 3)) }; for (i in 0..3) { still("theme:$i"); press(Btn.DOWN) }; assertEquals("Hearth doesn't set this one", "through", at); assertTrue(hint()); press(Btn.DOWN); still("acc:2"); press(Btn.RIGHT); still("acc:3"); press(Btn.DOWN); still("acc:9"); press(Btn.DOWN); assertEquals("sounds", at); assertTrue("it is back", hint()); press(Btn.DOWN); still("volume"); press(Btn.DOWN); assertTrue(hint())
        assertEquals("Set in Hearth: Match Hearth is on, so the theme comes from Hearth. Turn Match Hearth off on the Hearth page to choose here.", app.settingsPages()[3].rows[0].about)
        on { it.top!!.focus.at = "theme:0" }; rule.onNodeWithText("Dark", useUnmergedTree = true).performTouchInput { click() }; settle(); assertEquals("theme:1", at); assertEquals("Hearth sets this. See Settings, Hearth", app.note?.text); assertEquals("Dark", app.s.theme); settle(4000)
        press(Btn.R1); assertEquals("pad", at); assertTrue(hint()); for (id in listOf("buttons", "learn", "letter")) { press(Btn.DOWN); still(id) } }
    /** Rows only moved or got another name: the guide's order, and every theme is a row of its own. */
    @Test fun theSettingsStandInTheGuidesOrder() { open(before = { it.withHearth() }); val p = app.settingsPages().associateBy { it.name }
        fun ids(n: String) = p[n]!!.rows.map { it.id }
        fun heads(n: String) = p[n]!!.rows.mapNotNull { it.head }
        assertEquals(listOf("Hearth"), heads("Hearth")); assertEquals(listOf("match", "layout", "folder"), ids("Hearth"))
        assertEquals(listOf("Theme", "Sound and feel"), heads("Look and sound")); assertEquals(listOf("theme:0", "theme:1", "theme:2", "theme:3", "through", "accent", "sounds", "volume", "vibration", "anim"), ids("Look and sound")); assertEquals(THEMES, p["Look and sound"]!!.rows.take(4).map { it.title })
        assertEquals(listOf("Buttons"), heads("Controls")); assertEquals(listOf("pad", "buttons", "learn", "letter"), ids("Controls"))
        assertEquals(listOf("Updates", "Backup", "Access", "Help", "About"), heads("System")); assertEquals(listOf("update", "auto", "tests", "changes", "save", "weekly", "restore", "access", "notes", "install", "tour", "setup", "about", "source", "licences"), ids("System")); assertEquals("Restore", p["System"]!!.rows.first { it.id == "restore" }.title)
        on { it.open(SettingsPage(it, 3)) }; press(Btn.A); assertEquals("Light", app.s.theme); press(Btn.DOWN, Btn.DOWN, Btn.A); assertEquals("AMOLED", app.s.theme); assertEquals(listOf(false, false, true, false), app.settingsPages()[3].rows.take(4).map { it.ember }) }

    // ---- the setup ----
    @Test fun afterARestoredBackupTheSetupGoesOn() {
        pile.notes = false; File(pile.card.root, "Hearth/Backups/woodpile-backup-20261220-101010.json").writeText(Backups.text(Settings(theme = "Light", accent = 3, matchHearth = true, confirmIsB = false)))
        open(s = { it.copy(setupDone = false) }) { it.withHearth() }
        val s = app.screen as SetupScreen; press(Btn.UP); on { a -> a.top!!.focus.at = "match" }; press(Btn.A, Btn.A); assertFalse(app.s.matchHearth) // set by hand, and off again
        on { a -> a.top!!.focus.at = "next" }; press(Btn.A); assertEquals(SetupScreen.Step.FILES, s.step); assertEquals("the backup is offered first", "backup", at); press(Btn.A); assertEquals("it asks, with the focus on Cancel", "b:0", at); press(Btn.A); assertEquals("nothing happened", "Dark", app.s.theme); press(Btn.A, Btn.RIGHT, Btn.A); settle(100)
        assertEquals("the setup goes on", SetupScreen.Step.EXTRAS, s.step); assertEquals("and stands on what comes next", "note", at); assertEquals("Light", app.s.theme); assertFalse("set by hand, so it stays", app.s.matchHearth); assertFalse(app.s.setupDone); sound("after the backup")
        press(Btn.B); assertEquals(SetupScreen.Step.FILES, s.step); assertNotEquals("backup", at); sound("one step back")
    }
    @Test fun theSetupFromStartToEnd() {
        pile.files = false; pile.notes = false; pile.installs = false; open(s = { it.copy(setupDone = false, tourDone = false, pins = null, lastFolder = "") })
        assertEquals("confirm", at); reach("setup 1"); on { a -> a.top!!.focus.at = "confirm" }; press(Btn.A); assertTrue(app.top is LearnWindow); on { it.learning!!.invoke(true) }; press(Btn.A); assertTrue(app.s.confirmIsB); assertEquals("the letter the button has on most controllers is offered first", "B", app.s.confirmLetter); assertEquals("next", at)
        press(Btn.A); assertEquals("access", at); press(Btn.A); assertEquals(listOf("files"), pile.asked); pile.files = true; on { it.back() }; assertEquals("the way on, once it is allowed", "next", at); reach("setup 2"); on { a -> a.top!!.focus.at = "next" }
        press(Btn.A); assertEquals("note", at); reach("setup 3"); on { a -> a.top!!.focus.at = "next" }; press(Btn.A); assertEquals("acc:0", at); reach("setup 4"); on { a -> a.top!!.focus.at = "next" }; press(Btn.A); assertEquals("open", at); reach("setup 5"); assertFalse("only Back and Open my files", app.top!!.exists("tour")); on { a -> a.top!!.focus.at = "open" }; press(Btn.A)
        assertTrue(app.s.setupDone); assertTrue("the tour starts by itself", app.top is Tour); press(Btn.START); assertTrue(app.top is HomeScreen); sound("home after the setup"); assertTrue(app.s.pins!!.isNotEmpty())
    }
    @Test fun anyButtonSkipsTheSplash() { open(s = { it.copy(setupDone = false, setupStep = 4, animations = true) }); rule.mainClock.autoAdvance = false; rule.runOnUiThread { app.press(Btn.A) }; assertTrue(app.splash); rule.runOnUiThread { app.press(Btn.B) }; assertFalse(app.splash); assertTrue(app.top is HomeScreen) // the tour was seen before
        rule.runOnUiThread { app.open(SetupScreen(app)); (app.screen as SetupScreen).let { s -> repeat(4) { s.press("next") }; s.press("open") } }; assertTrue("after every finished setup", app.splash); rule.runOnUiThread { app.press(Btn.A) }; assertFalse(app.splash); assertTrue("no tour by itself", app.top is HomeScreen) }

    // ---- real work, beside the screen ----
    @Test fun copyingAsksForATakenNameAndFinishes() {
        val a = File(downloads, "Notes.txt").apply { writeText("new") }; val b = File(pile.inner.root, "Music/Notes.txt").apply { writeText("old") }
        open(Dispatchers.IO); on { it.showFolder(downloads) }; until("the folder") { (app.screen as FolderScreen).list.ready }
        on { it.copyOrMove(listOf(a), b.parentFile!!, false) }; until("the question") { app.top is ClashQuestion }; sound("the question"); assertEquals("keep", at); press(Btn.A); until("the copy") { app.running == null && app.top is FolderScreen }
        assertEquals("old", b.readText()); assertEquals(1, b.parentFile!!.listFiles()!!.count { it.name.startsWith("Notes (") && it.readText() == "new" }); sound("after copying")
    }
    /** The splash plays after every finished setup, but not when it is left early and not without animations. The tour comes by itself only once. */
    @Test fun theSplashAfterEveryFinishedSetup() { open(s = { it.copy(animations = true, controller = 1) }); fun again() { on { a -> a.goHome(); a.open(SetupScreen(a)) }; settle(300) }
        again(); press(Btn.B); assertTrue("left early", app.top is HomeScreen); assertFalse(app.splash)
        again(); on { it.top!!.focus.at = "next" }; press(Btn.A); on { it.goHome() }; assertFalse(app.splash)
        fun through(splash: Boolean) { rule.mainClock.autoAdvance = true; again(); val s = app.screen as SetupScreen; while (s.step != SetupScreen.Step.DONE) { on { it.top!!.focus.at = "next" }; press(Btn.A) }; on { it.top!!.focus.at = "open" }; rule.mainClock.autoAdvance = false; rule.runOnUiThread { app.press(Btn.A) }; assertEquals("after a finished setup", splash, app.splash) }
        through(true); rule.runOnUiThread { app.press(Btn.A) }; assertFalse(app.splash); assertTrue("no tour by itself", app.top is HomeScreen)
        on { a -> a.change { it.copy(animations = false) } }; through(false); assertTrue(app.top is HomeScreen) }
    /** Settings is the first row, with the focus on it; a copy that runs comes second. */
    @Test fun settingsIsTheFirstRowOfTheMenu() { open(); for (page in listOf<(App) -> Unit>({ it.goHome() }, { it.showFolder(downloads) })) for (busy in listOf(false, true)) { on { a -> a.closeAll(); page(a); a.running = if (busy) Running("Copying", 340, null) else null }; press(Btn.START); assertEquals("m:0", at)
        val y = listOf("Settings", "Copying…", if (app.screen is FolderScreen) "View" else "Free up space").map { w -> rule.onAllNodesWithText(w, useUnmergedTree = true).fetchSemanticsNodes().maxOfOrNull { it.boundsInRoot.top } }; if (busy) assertTrue("$y", y[0]!! < y[1]!! && y[1]!! < y[2]!!)
        press(Btn.DOWN); if (busy) { press(Btn.A); assertTrue(app.top is JobWindow); on { it.closeAll() }; press(Btn.START) } else press(Btn.UP); press(Btn.A); assertTrue(app.top is SettingsHome) }; on { it.running = null } }
    /** Every page behind another one has the round arrow at the top left, also with a controller. */
    @Test fun theArrowStandsOnEveryPageBehindAnother() { open(); val zip = File(downloads, "Super Metroid.zip")
        for ((n, make) in listOf<Pair<String, (App) -> Layer>>("trash" to { TrashScreen(it) }, "space" to { SpaceScreen(it, pile.card) }, "results" to { ResultScreen(it, "Old installers", listOf(zip to "x")) }, "archive" to { ArchiveScreen(it, zip) }, "files to add" to { PickFiles(it, downloads, "Add files", "Add") {} }, "copy" to { TwoSides(it, listOf(zip), false) }, "settings" to { SettingsHome(it) }, "search" to { SearchScreen(it, null) }, "a name" to { NameQuestion(it, "Rename", "x", "Name") {} })) {
            on { a -> a.closeAll(); a.goHome(); val l = make(a); if (l is Window) a.show(l) else a.open(l) }; settle(); val l = app.top!!; assertTrue("$n has no arrow", l.exists("back")); val r = l.focus.places["back"]!!; assertTrue("$n: $r", r.left < 60 * (r.width / 42) && r.top < r.height)
            var k = 0; while (at != "back" && k++ < 14) press(if (k % 7 == 6) Btn.LEFT else Btn.UP); assertEquals("$n: the arrow can be reached", "back", at); press(Btn.A); assertTrue("$n: and leads back, not to ${app.top}", app.top is HomeScreen) } }
}
