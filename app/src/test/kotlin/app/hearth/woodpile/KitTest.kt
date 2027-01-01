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

/** What kit 43 and Paul's answers to the check against the guide brought: the tour's veil, the slider, the menus, questions before something is lost, the update, and the time everywhere. */
class KitTest : Shots() {
    private val downloads get() = File(pile.card.root, "Download"); private val film get() = File(pile.inner.root, "Movies/Holiday.mkv"); private val lake get() = File(pile.inner.root, "Pictures/Lake.png")
    private val u get() = org.robolectric.RuntimeEnvironment.getApplication().resources.displayMetrics.let { unit(it.widthPixels.toFloat(), it.heightPixels.toFloat(), it.density) }
    private val screen get() = rule.onRoot().fetchSemanticsNode().boundsInRoot
    private fun shows(t: String) = rule.onAllNodesWithText(t, useUnmergedTree = true).fetchSemanticsNodes().count { it.boundsInRoot.width > 0 }
    private fun box(t: String) = rule.onNodeWithText(t, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
    private fun tap(at: Offset) { rule.onRoot().performTouchInput { click(at) }; settle(80) }
    private fun hint(words: String) = rule.onAllNodesWithContentDescription(words, useUnmergedTree = true).fetchSemanticsNodes().first { it.layoutInfo.isPlaced && it.boundsInRoot.width > 0 }.boundsInRoot
    private fun reads(t: String) = rule.onAllNodesWithContentDescription(t, useUnmergedTree = true).fetchSemanticsNodes().count { it.boundsInRoot.width > 0 }
    private fun words() = app.top!!.hints.map { it.btn.name + " " + it.word }
    private val q get() = app.sounds as Quiet
    @Suppress("UNCHECKED_CAST") private fun <T> without(f: () -> T): T { val v = FireController::class.java.declaredFields.first { it.name.startsWith("inUse") }.apply { isAccessible = true }.get(FireController) as androidx.compose.runtime.MutableState<Boolean>; val was = v.value; v.value = false; try { return f() } finally { v.value = was } }

    // ---- the tour ----
    /** Nothing behind the card can be pressed, held or scrolled, not even what is lit; the card's own buttons and the tour's hints work. */
    private fun behind(controller: Int) = without { open(s = { it.copy(controller = controller) }); val h = app.screen as HomeScreen
        for (step in 0..4) { on { a -> a.closeAll(); a.startTour(); repeat(step) { a.press(Btn.A) } }; settle(); val t = app.top as Tour; val scroll = h.scroll.value; fun same(what: String) { assertSame("card ${step + 1}: $what", t, app.top); assertEquals(step, t.step); assertSame(h, app.screen); assertEquals("card ${step + 1}: $what", scroll, h.scroll.value) }
            for (r in t.items(u).map { it.first }) { tap(r.center); if (step != 3) same("a tap on the lit item") else if (app.top !== t) throw AssertionError("X does nothing in the tour") }
            val card = Rect(box("${step + 1} OF 5").left - 22 * u, box("${step + 1} OF 5").top - 22 * u, t.focus.places["next"]!!.right + 22 * u, t.focus.places["next"]!!.bottom + 22 * u)
            for ((id, r) in h.focus.places.toMap()) if (h.exists(id) && !card.contains(r.center) && r.center.y < screen.bottom - (if (app.showsHints) 56 * u else 0f)) { tap(r.center); same("a tap on $id") }
            val free = Offset(screen.width / 2, h.view.top + 6 * u); if (!card.contains(free)) { rule.onRoot().performTouchInput { swipe(free, free.copy(y = free.y + 90 * u), 200) }; settle(); same("a pull") }
            tap(t.focus.places["next"]!!.center); if (step < 4) assertEquals("Next works", step + 1, (app.top as Tour).step) else assertTrue(app.top is HomeScreen || app.top is FolderScreen)
            if (step in 1..3) { tap((app.top as Tour).focus.places["back"]!!.center); assertEquals("Back works", step, (app.top as Tour).step) }
            if (app.showsHints && step in 1..3) { tap(hint("A, Next").center); assertEquals("its hint too", step + 1, (app.top as Tour).step); tap(hint("B, Back").center); assertEquals(step, (app.top as Tour).step); tap(hint("Start, Skip tour").center); assertTrue(app.top is HomeScreen) } } }
    @Test fun nothingBehindTheTour() = behind(1)
    @Test @Config(qualifiers = SQUARE) fun nothingBehindTheTour43() = behind(1)
    @Test @Config(qualifiers = EVEN) fun nothingBehindTheTourEven() = behind(1)
    @Test @Config(qualifiers = PHONE) fun nothingBehindTheTourOnAPhone() = behind(0)

    // ---- the window for a value ----
    private fun slides() { open(); var heard = app.s.soundVolume; fun show() = on { it.closeAll(); it.open(SettingsPage(it, 3)); it.top!!.focus.at = "volume"; it.press(Btn.A) }
        show(); val was = app.s.soundVolume; fun now() = app.s.soundVolume
        assertTrue(app.top is SliderWindow); assertEquals("bar", at); assertTrue(shows("$was%") > 0); assertEquals(listOf("LEFT Change", "A Done", "B Cancel"), words())
        press(Btn.RIGHT); assertEquals("heard at once", was + 5, now()); assertEquals("it stays on the bar", "bar", at); press(Btn.B); assertEquals("B brings the old one back", was, now()); assertTrue(app.top is SettingsPage)
        show(); press(Btn.LEFT, Btn.LEFT, Btn.A); assertEquals("A keeps it", was - 10, now()); assertTrue(app.top is SettingsPage); val kept = now()
        show(); press(Btn.RIGHT, Btn.DOWN); assertEquals("ok", at); assertEquals(listOf("A Select", "B Cancel"), words()); press(Btn.LEFT); assertEquals("no", at); q.played.clear(); press(Btn.A); assertEquals("Cancel", kept, now()); assertEquals(listOf("Back"), q.played)
        // a finger: the value moves with it, and one sound when it lets go
        show(); val r = app.top!!.focus.places["bar"]!!; q.played.clear(); rule.onRoot().performTouchInput { swipe(Offset(r.left + r.width * 0.3f, r.center.y), Offset(r.left + r.width * 0.7f, r.center.y), 300) }; settle(); heard = now(); assertTrue("$heard", heard in 60..95 && heard != kept); assertEquals("one sound", 1, q.played.size)
        tap(Offset(screen.width / 2, 20 * u)); assertEquals("a tap beside it", kept, now()); assertTrue(app.top is SettingsPage)
        show(); repeat(25) { press(Btn.LEFT) }; assertEquals(0, now()); assertTrue(shows("Off") > 0); press(Btn.B); assertEquals(kept, now()) }
    @Test fun theSlider() = slides()
    @Test @Config(qualifiers = PHONE) fun theSliderOnAPhone() = slides()
    @Test @Config(qualifiers = EVEN) fun theSliderEven() = slides()

    // ---- the menu of X ----
    /** Beside its item where there is room, in the middle on a narrow screen, 300 wide and never over the header or the bar. */
    private fun menus() { open(); val zip = File(downloads, "Two.zip").apply { createNewFile() }; val inside = Contents(listOf("one.txt", "two.txt").map { Item(it, false, 1, 0) }, false, 2, 1)
        fun look(what: String, title: String) { val m = app.top!!; assertTrue("$what: ${m::class.simpleName}", m is ItemMenu); val rows = m.focus.places.filterKeys { it.startsWith("o:") }.values; val l = rows.minOf { it.left } - 8 * u; val r = rows.maxOf { it.right } + 8 * u; assertEquals("$what: 300 wide", 300 * u, r - l, 2f); assertTrue("$what has its name", shows(title) > 0)
            val of = app.screen!!.focus.places[app.screen!!.focus.at]!!; if (app.narrow) assertEquals("$what: in the middle", screen.center.x, (l + r) / 2, 2f) else { assertTrue("$what: $l to $r beside $of", l > of.right || r < of.left || l > of.left + of.width / 3); assertTrue("$what: at its height", rows.minOf { it.top } < of.bottom + 90 * u) }
            assertTrue("$what: below the header", rows.minOf { it.top } > 56 * u); assertEquals("the focus on the first row", "o:0", at); press(Btn.B); assertFalse(app.top is ItemMenu) }
        for ((id, n) in listOf("last" to "Downloads", "vol:0" to "This device", "pin:0" to app.places()[0].name)) { on { it.top!!.focus.at = id }; press(Btn.X); look(id, n) }
        on { it.showFolder(downloads) }; press(Btn.DOWN, Btn.X); look("a file", "Harbor at night.png"); on { it.open(ArchiveScreen(it, zip, inside)) }; press(Btn.DOWN, Btn.X); look("in an archive", "two.txt") }
    @Test fun theMenuOfX() = menus()
    @Test @Config(qualifiers = FULL) fun theMenuOfX1080() = menus()
    @Test @Config(qualifiers = SQUARE) fun theMenuOfX43() = menus()
    @Test @Config(qualifiers = EVEN) fun theMenuOfXEven() = menus()
    @Test @Config(qualifiers = PHONE) fun theMenuOfXOnAPhone() = menus()
    @Test fun theStartMenuEndsBelowTheHeader() { open(); on { it.showFolder(downloads) }; press(Btn.START); val menu = rule.onAllNodesWithText("Menu", useUnmergedTree = true).fetchSemanticsNodes().minOf { it.boundsInRoot.top }; assertTrue("$menu", menu > 56 * u); on { it.closeAll(); it.running = Running("Copying", 340, null) }; press(Btn.START, Btn.DOWN, Btn.A); assertTrue("a running job comes second", app.top is JobWindow); on { it.running = null } }
    /** From a folder on the card its own storage opens, and the storages are tabs in every shape. */
    private fun room() { open(); on { it.showFolder(downloads) }; press(Btn.START); repeat(6) { press(Btn.DOWN) }; press(Btn.A); assertTrue(app.top is SpaceScreen); assertEquals(1, shows("Space")); assertEquals(1, reads("Space, SD card")); assertTrue(app.top!!.focus.places.keys.containsAll(listOf("vol:0", "vol:1"))); tap(app.top!!.focus.places["vol:0"]!!.center); assertEquals(1, reads("Space, This device")); press(Btn.R1); assertEquals(1, reads("Space, SD card")) }
    @Test fun theRoomOfThisStorage() = room()
    @Test @Config(qualifiers = SQUARE) fun theRoomOfThisStorage43() = room()
    @Test @Config(qualifiers = PHONE) fun theRoomOfThisStorageOnAPhone() = room()

    // ---- nothing gets lost ----
    /** With real files: what is restored asks first, and only what belongs to the settings changes. */
    @Test fun restoringAsksFirst() { val f = File(pile.card.root, "Hearth/Backups/woodpile-backup-20261220-101010.json"); f.writeText(Backups.text(Settings(theme = "Light", accent = 5, pins = listOf(downloads.path)))); val whole = f.readText(); open(s = { it.copy(accent = 2, pins = listOf(lake.parent!!)) }); val was = app.s
        fun ask() { on { it.closeAll(); it.goHome(); it.open(SettingsPage(it, 5)); it.top!!.focus.at = "restore" }; press(Btn.A, Btn.A) }; ask()
        assertEquals("Restore the backup from 20 December 2026?", (app.top as Question).title); assertEquals("Cancel has the focus", "b:0", at); assertEquals(was.theme, app.s.theme); press(Btn.A); assertTrue(app.top is SettingsPage); assertEquals("nothing happened", was.copy(), app.s)
        ask(); press(Btn.B); assertEquals("nor with B", was, app.s); ask(); press(Btn.RIGHT, Btn.A); settle(200); assertEquals("Light", app.s.theme); assertEquals(5, app.s.accent); assertEquals(listOf(downloads.path), app.s.pins); assertEquals("what belongs to the device stays", was.lastFolder, app.s.lastFolder); assertTrue(app.s.setupDone); assertEquals("the backup is as it was", whole, f.readText()) }
    /** With real files: only what is marked goes, after the question, and the rest can still be put back. */
    private fun deletes(controller: Int) = without { val l = listOf("Notes.txt", "Manual G2.pdf", "Campfire.mp3").map { File(downloads, it) }; val sizes = l.map { it.length() }; open(s = { it.copy(controller = controller) }); on { it.trashNow(l) }; on { it.open(TrashScreen(it)) }; val s = app.screen!!; fun lies() = app.trash.list(pile.card).map { it.name }.toSet()
        assertEquals(3, lies().size); settle(3500)
        val order = app.trash.list(pile.card).sortedWith(compareByDescending<TrashItem> { it.at }.thenBy { it.name.lowercase() }).map { it.name }; on { it.screen!!.hold("d:0"); it.screen!!.press("d:1") }; assertEquals(1, shows("2 marked")); val go = order.take(2).toSet()
        fun ask() { if (controller == 0) { assertEquals("in place of the other one", 0, shows("Empty the trash")); assertEquals(1, shows("Delete 2 for good")); tap(s.focus.places["empty"]!!.center) } else { assertTrue("START does nothing while marking", app.top!!.hints.none { it.btn == Btn.START }); press(Btn.START); assertSame(s, app.top); press(Btn.X) } }
        ask(); val w = app.top as Question; assertEquals("Delete 2 for good?", w.title); assertEquals("b:0", at); press(Btn.A); assertEquals("Cancel", 3, lies().size); ask(); press(Btn.RIGHT, Btn.A); settle(300); assertEquals("only those two", 1, lies().size); assertTrue(go.none { it in lies() })
        val stays = lies().single(); on { it.screen!!.press("d:0") }; press(Btn.RIGHT); on { it.top!!.focus.at = "b:1" }; press(Btn.A); settle(300); val k = l.indexOfFirst { it.name == stays }; assertTrue("$stays is back, whole", l[k].isFile && l[k].length() == sizes[k]); assertTrue("nothing else came or went", l.filter { it.name != stays }.none { it.exists() }) }
    /** Also when every file there is marked, the question says what the button said. */
    @Test fun deletingAllMarked() { open(); on { it.trashNow(listOf("Notes.txt", "Manual G2.pdf").map { n -> File(downloads, n) }) }; on { it.open(TrashScreen(it)) }; settle(300); on { it.screen!!.hold("d:0"); it.screen!!.press("d:1") }; press(Btn.X); assertEquals("Delete 2 for good?", (app.top as Question).title) }
    @Test @Config(qualifiers = PHONE) fun deletingTwoForGoodByFinger() = deletes(0)
    @Test fun deletingTwoForGood() = deletes(1)

    // ---- the update ----
    private class Late : kotlinx.coroutines.CoroutineDispatcher() { var hold = false; private val wait = ArrayList<Runnable>(); override fun dispatch(context: kotlin.coroutines.CoroutineContext, block: Runnable) { if (hold) wait += block else block.run() }; val size get() = wait.size; fun drop() = wait.clear() }
    private val json = """[{"tag_name":"v0.10.10","body":"- x","assets":[{"name":"Woodpile-0.10.10.apk","browser_download_url":"https://x.invalid/a.apk"},{"name":"Woodpile-0.10.10.apk.sha256","browser_download_url":"https://x.invalid/a.apk.sha256"}]}]"""
    private fun row() { on { it.closeAll(); it.goHome(); it.open(SettingsPage(it, 5)) }; assertEquals("update", at) }
    /** The row says so, A opens the window, and while it loads a press only says how far it is. */
    @Test fun anUpdateLoadsOnce() { val late = Late(); open(late); on { it.updates.fetch = { json } }; row(); press(Btn.A); assertTrue("never by itself", app.overlays.isEmpty()); assertTrue(shows("Version 0.10.10 is available") > 0); press(Btn.A); assertTrue(app.top is UpdateQuestion); assertTrue(rule.onAllNodesWithContentDescription("Later", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty())
        late.hold = true; press(Btn.A); assertNotNull(app.updates.state.download); val n = late.size; for (i in 1..3) { press(Btn.A); assertTrue("no window", app.overlays.isEmpty()); assertEquals("Still downloading", app.note?.text) }; on { it.updates.download() }; assertEquals("no second download", n, late.size); late.drop() }
    /** Android's page for "Install apps" lies between: allowed there, the update goes on by itself; not allowed, nothing happens. */
    @Test fun theUpdateGoesOnAfterInstallApps() { val late = Late(); pile.installs = false; open(late); on { it.updates.fetch = { json } }; row(); press(Btn.A, Btn.A, Btn.A); assertTrue(app.top is Question); assertEquals("b:1", at); press(Btn.A); assertEquals(listOf("install"), pile.asked); assertNull(app.updates.state.download)
        on { it.back() }; assertNull("still not allowed", app.updates.state.download); assertEquals(0L, app.s.updateWaits); pile.installs = true; on { it.back() }; assertNull("and later not by itself", app.updates.state.download)
        pile.installs = false; on { it.back() }; press(Btn.A, Btn.A, Btn.A); pile.installs = true; late.hold = true; on { it.back() }; assertNotNull("it goes on", app.updates.state.download); late.drop() }
    /** Android may close Woodpile when that is allowed: it goes on all the same. */
    @Test fun theUpdateGoesOnAfterANewStart() { val late = Late(); open(late, s = { it.copy(updateWaits = Pile.NOW - 60_000) }); on { it.updates.fetch = { json }; it.back() }; settle(); assertEquals(0L, app.s.updateWaits); assertTrue(app.updates.release != null) }

    // ---- the time, and what goes on ----
    /** The sign of a running job stands on every page, and so does the time, with the clock every page has. */
    private fun everywhere() { open(); val whole = box("Woodpile").width; on { it.running = Running("Copying", 340, null).apply { progress = Progress(153, 340, 1_800_000_000, 4_000_000_000, "x") } }
        for ((n, go) in listOf<Pair<String, (App) -> Unit>>("home" to { it.goHome() }, "folder" to { it.showFolder(downloads) }, "pictures" to { it.showFolder(lake.parentFile!!) }, "picture" to { it.open(ViewerScreen(it, listOf(lake), lake)) }, "video" to { it.open(VideoScreen(it, film, StillVideo())) }, "trash" to { it.open(TrashScreen(it)) }, "space" to { it.open(SpaceScreen(it, pile.card)) }, "settings" to { it.open(SettingsHome(it)) }, "search" to { it.open(SearchScreen(it, null)) }, "copy" to { it.open(TwoSides(it, listOf(lake), false)) }, "move" to { it.open(TwoSides(it, listOf(lake, film), true)) }, "space here" to { it.open(SpaceScreen(it, pile.inner)) }, "licences" to { it.open(LicencesScreen(it, it.licences())) }, "biggest" to { it.open(ResultScreen(it, "Biggest files", listOf(lake to "x"), pick = false, icon = FireIcons.biggest)) }, "twice" to { it.open(ResultScreen(it, "Same file twice", listOf(lake to "x"), pick = true, icon = FireIcons.copy)) }, "installers" to { it.open(ResultScreen(it, "Old installers", listOf(lake to "x"), pick = true, icon = FireIcons.app)) }) + (0..5).map { k -> "settings $k" to { a: App -> a.open(SettingsPage(a, k)) } }) {
            on { it.closeAll(); it.goHome(); go(it) }; settle(); assertEquals("$n: the time", 1, shows("16:48")); assertEquals("$n: the sign", 1, shows("Copying 45%")); val s = box("Copying 45%"); if (n == "home") assertEquals("the app's name is as wide as without the sign", whole, box("Woodpile").width, 1f); assertTrue("$n: whole: $s", s.left > 0 && s.right < screen.right && s.top < 90 * u); val name = app.top!!.focus.places["back"]; if (name != null) assertTrue(s.left > name.right) }; on { it.running = null } }
    @Test fun theSignStandsOnEveryPage() = everywhere()
    @Test @Config(qualifiers = SIDE) fun theSignStandsOnEveryPageSideways() = everywhere()
    @Test @Config(qualifiers = SQUARE) fun theSignStandsOnEveryPage43() = everywhere()
    @Test @Config(qualifiers = EVEN) fun theSignStandsOnEveryPageEven() = everywhere()
    @Test @Config(qualifiers = PHONE) fun theSignStandsOnEveryPageOfAPhone() = everywhere()
    /** Only the real clock: no test puts a time in here. */
    @Test fun noPageTakesTheTestsClockAlone() { val code = File("src/main/kotlin").walk().filter { it.extension == "kt" && it.name != "Common.kt" }.joinToString("\n") { it.readText() }; assertFalse("LocalClock" in code) }

    // ---- small things ----
    /** What only leads back sounds like B; a row that is only read takes no press. */
    @Test fun backSoundsLikeBack() { open(); fun one(f: () -> Unit): List<String> { q.played.clear(); f(); return q.played.toList() }
        on { it.show(Details(it, lake)) }; assertEquals(listOf("A Close"), words()); assertEquals(listOf("Back"), one { press(Btn.A) }); on { it.askTrash(listOf(lake)) }; assertEquals(listOf("Back"), one { press(Btn.A) }); on { it.askTrash(listOf(lake)) }; val no = app.top!!.focus.places["b:0"]!!.center; assertEquals(listOf("Back"), one { tap(no) }); assertTrue(lake.exists())
        on { it.startTour() }; assertEquals(listOf("Back"), one { press(Btn.START) }); on { it.showFolder(downloads) }; press(Btn.Y); assertEquals("a mark that goes", listOf("Back"), one { press(Btn.A) }); press(Btn.Y); assertEquals("A Unmark", words().first { it.startsWith("A ") })
        on { it.goHome(); it.open(SettingsPage(it, 1)); it.top!!.focus.at = "decoders" }; assertTrue(words().none { it.startsWith("A ") }); assertEquals(emptyList<String>(), one { press(Btn.A) }); val r = app.top!!.focus.places["decoders"]!!.center; on { it.top!!.focus.at = "resume" }; assertEquals(emptyList<String>(), one { tap(r) }); assertEquals("a finger gives it the focus", "decoders", at); assertNull(app.note) }
    /** A, B and the arrow on a file from another app. */
    @Test fun theArrowLeadsToTheOtherAppToo() { open(); for (f in listOf(lake, film)) { on { it.openFor(f, listOf(f)) }; val n = pile.asked.count { it == "leave" }; tap(Offset(50 * u, 28 * u)); assertEquals(f.name, n + 1, pile.asked.count { it == "leave" }); assertTrue(app.top is HomeScreen) } }
    @Test fun aVideosArrowIsAStop() { open(); on { it.open(VideoScreen(it, film, StillVideo())) }; press(Btn.UP, Btn.UP); assertEquals("back", at); press(Btn.DOWN); assertNotEquals("back", at); press(Btn.UP, Btn.UP, Btn.A); assertTrue(app.top is HomeScreen) }
    @Test fun insideASong() { open(); val m = File(pile.inner.root, "Music"); on { it.showFolder(m) }; press(Btn.A); press(Btn.RIGHT); var k = 0; while (at != "song.at" && k++ < 6) press(if (k % 2 == 1) Btn.UP else Btn.DOWN); if (at != "song.at") on { it.top!!.focus.at = "song.at" }; press(Btn.RIGHT, Btn.RIGHT); assertEquals(20_000L, app.player.at); press(Btn.LEFT); assertEquals(10_000L, app.player.at); assertEquals("song.at", at); press(Btn.A); assertFalse(app.player.playing) }
    /** Three results stand below the keys, whole. */
    @Test @Config(qualifiers = EVEN) fun threeResultsOnASquareScreen() { open(); on { it.open(SearchScreen(it, null)); (it.screen as SearchScreen).ask("a") }; settle(600); val p = app.top!!.focus.places; assertEquals("a row of keys fewer", setOf("0", "1", "2", "3", "4"), p.keys.filter { it.startsWith("k:") }.map { it.split(":")[1] }.toSet()); assertTrue((app.top as SearchScreen).hits.size >= 3)
        for (i in 0..2) { val r = p["s:$i"]!!; assertTrue("result $i: $r", r.height <= 52 * u + 1 && r.bottom <= screen.bottom - 56 * u) }; on { it.top!!.focus.at = "k:3:4" }; press(Btn.DOWN); assertTrue(at, at.startsWith("k:4")); press(Btn.DOWN); assertEquals("s:0", at) }
    /** An empty folder helps itself. */
    @Test fun anEmptyFolder() { val d = File(pile.inner.root, "None").apply { mkdirs() }; open(); on { it.showFolder(d) }; assertEquals("make", at); assertEquals(1, shows("This folder is empty.")); assertTrue("A Select" in words()); press(Btn.A); assertTrue(app.top is NameQuestion); on { (it.top as NameQuestion).text = "Trip" }; press(Btn.START); settle(200); assertTrue(File(d, "Trip").isDirectory); assertEquals("f:0", at) }
    @Test fun aCrashIsAPage() { open(); on { it.crashed("x") }; assertTrue(app.overlays.isEmpty()); assertEquals("go", at); assertEquals(listOf("A Select", "B Continue"), words()); press(Btn.RIGHT); assertEquals("copy", at); press(Btn.A); assertTrue("copy" in pile.asked); press(Btn.B); assertTrue(app.top is HomeScreen) }
    /** Access: why, before Android's page. */
    @Test fun accessSaysWhyFirst() { pile.notes = false; open(); on { it.open(SettingsPage(it, 5)); it.top!!.focus.at = "notes" }; val r = (app.top as SettingsPage).current!!; assertEquals("Not allowed", r.value); assertEquals("Allow in Android settings", r.sub); assertEquals(false, r.ember); press(Btn.A); assertTrue(pile.asked.isEmpty()); assertTrue(app.top is Question); press(Btn.RIGHT); on { it.top!!.focus.at = "b:1" }; press(Btn.A); assertEquals(listOf("notes"), pile.asked) }

    // ---- three points before rc12 went out ----
    /** While a job runs, the open tab stands there whole and clear of the soft ends, with every number from 9% to 100%. */
    private fun tabs(shapeHasThem: Boolean = true) { open()
        fun whole(what: String, id: String) { val r = app.top!!.focus.places[id]; val rows = rule.onAllNodes(androidx.compose.ui.test.SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsProperties.HorizontalScrollAxisRange), useUnmergedTree = true).fetchSemanticsNodes().map { it.boundsInRoot }; assertNotNull("$what: it is there", r)
            val row = rows.single { r!!.center.y in it.top..it.bottom }; val ids = app.top!!.focus.places.keys.filter { it.startsWith(id.substringBefore(':') + ":") }; val k = id.substringAfter(':').toInt(); val n = if (id.startsWith("tab")) app.places().size else app.volumes.size
            val left = (if (k > 0) 33 else 4) * u; val right = (if (k < n - 1) 33 else 4) * u; assertTrue("$what: $r clear in $row, of $ids", r!!.left >= row.left + left && r.right <= row.right - right) }
        val all = app.places()
        fun through(what: String, id: String) { whole("$what, without a job", id); for (p in listOf(null, 9, 10, 45, 99, 100)) { on { it.running = Running("Unpacking", 100, null).apply { if (p != null) progress = Progress(p, 100, p * 1_000L, 100_000L, "x") } }; settle(); if (p != null) assertEquals(1, shows("Unpacking $p%")); whole("$what, $p%", id) }; on { it.running = null }; settle(); whole("$what, afterwards", id) }
        if (shapeHasThem) for (i in all.indices) { on { it.goHome(); it.showFolder(all[i].dir) }; settle(); through(all[i].name, "tab:$i") }
        for ((i, v) in app.volumes.withIndex()) { on { it.goHome(); it.open(SpaceScreen(it, v)) }; settle(); through("Space, ${v.name}", "vol:$i") } }
    @Test fun theOpenTabStaysWhole() = tabs()
    @Test @Config(qualifiers = FULL) fun theOpenTabStaysWhole1080() = tabs()
    @Test @Config(qualifiers = SMALL) fun theOpenTabStaysWholeSmall() = tabs()
    @Test @Config(qualifiers = SIDE) fun theOpenTabStaysWholeSideways() = tabs()
    @Test @Config(qualifiers = SQUARE) fun theOpenTabStaysWhole43() = tabs(false)
    @Test @Config(qualifiers = EVEN) fun theOpenTabStaysWholeEven() = tabs(false)
    @Test @Config(qualifiers = PHONE) fun theOpenTabStaysWholeOnAPhone() = tabs(false)

    /** Waiting for the confirm button nothing has the focus; a finger on "Cancel" and Start cancel, and the page has its focus back. */
    private fun waits() { open(s = { it.copy(setupDone = false, setupStep = 0, confirmLetter = "") })
        for ((page, id) in listOf<Pair<(App) -> Unit, String>>({ _: App -> } to "confirm", { a: App -> a.change { it.copy(setupDone = true, tourDone = true) }; a.goHome(); a.open(SettingsPage(a, 4)) } to "learn")) { on(page); settle(); val was = app.s
            fun ask() { on { it.top!!.focus.at = id }; press(Btn.A); settle(300); assertTrue(app.top is LearnWindow); assertEquals("nothing has the focus", "", at); assertFalse(app.top!!.lit("no")) }
            ask(); q.played.clear(); press(Btn.A); assertTrue("A by another way is no answer", app.top is LearnWindow); assertEquals(emptyList<String>(), q.played); for (d in listOf(Btn.DOWN, Btn.RIGHT, Btn.UP, Btn.LEFT, Btn.X, Btn.Y)) press(d); settle(300); assertEquals("", at); assertTrue(app.top is LearnWindow)
            q.played.clear(); press(Btn.START); assertFalse("Start cancels", app.top is LearnWindow); assertNull(app.learning); assertEquals(listOf("Back"), q.played); assertEquals(id, at)
            ask(); tap(app.top!!.focus.places["no"]!!.center); assertFalse("a finger cancels", app.top is LearnWindow); assertNull(app.learning); assertEquals(id, at); ask(); press(Btn.B); assertNull(app.learning); assertEquals(id, at); assertEquals("nothing was set", was, app.s) } }
    @Test fun waitingForTheButton() = waits()
    @Test @Config(qualifiers = PHONE) fun waitingForTheButtonOnAPhone() = waits()

    /** The words over a video are never cut: with the language where all of them fit, else the short ones. */
    private fun videoWords(): Boolean { open(); on { it.open(VideoScreen(it, film, StillVideo())) }; settle(); fun natural(t: String): Boolean { val l = ArrayList<androidx.compose.ui.text.TextLayoutResult>(); rule.onNodeWithText(t, useUnmergedTree = true).fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult].action!!.invoke(l); return l.single().let { !it.isLineEllipsized(0) && it.size.width >= it.multiParagraph.maxIntrinsicWidth - 1 } }
        val long = shows("Subtitles: English") == 1; assertEquals(if (long) 1 else 0, shows("Sound: Japanese")); for (t in if (long) listOf("Subtitles: English", "Sound: Japanese", "Speed 1×") else listOf("Subtitles", "Sound", "Speed 1×")) assertTrue("$t is whole", natural(t))
        val p = app.top!!.focus.places; assertTrue(listOf("text", "sound", "speed").all { p[it]!!.left >= 15 * u && p[it]!!.right <= screen.right - 15 * u }); return long }
    @Test fun theVideosWords() = assertTrue(videoWords())
    @Test @Config(qualifiers = SIDE) fun theVideosWordsSideways() = assertTrue(videoWords())
    @Test @Config(qualifiers = SQUARE) fun theVideosWords43() = assertTrue("there is room", videoWords())
    @Test @Config(qualifiers = EVEN) fun theVideosWordsEven() { videoWords() }
    @Test @Config(qualifiers = PHONE) fun theVideosWordsOnAPhone() = assertFalse(videoWords())
    @Test @Config(qualifiers = SMALL_PHONE) fun theVideosWordsOnASmallPhone() = assertFalse(videoWords())

    // ---- titles beside a running job ----
    private fun pages(): List<Pair<String, (App) -> Unit>> { val zip = File(downloads, "Saves backup.zip"); val inside = Contents(listOf(Item("one.txt", false, 1, 0), Item("two.txt", false, 1, 0)), false, 2, 1); fun result(t: String): (App) -> Unit = { it.open(ResultScreen(it, t, listOf(lake to "x"), pick = true)) }
        fun asks(t: String): (App) -> Unit = { it.show(NameQuestion(it, t, "", "x") {}) }
        return listOf<Pair<String, (App) -> Unit>>("home" to { it.goHome() }, "folder" to { it.showFolder(downloads) }, "pictures" to { it.showFolder(lake.parentFile!!) }, "the card" to { it.showFolder(pile.card.root) }, "marked" to { it.showFolder(downloads); it.screen!!.hold("f:1") }, "picture" to { it.open(ViewerScreen(it, listOf(lake), lake)) }, "video" to { it.open(VideoScreen(it, film, StillVideo())) },
            "trash" to { it.open(TrashScreen(it)) }, "trash, marked" to { it.open(TrashScreen(it)); it.screen!!.hold("d:0") }, "space" to { it.open(SpaceScreen(it, pile.card)) }, "space here" to { it.open(SpaceScreen(it, pile.inner)) }, "biggest" to result("Biggest files"), "twice" to result("Same file twice"), "installers" to result("Old installers"), "settings" to { it.open(SettingsHome(it)) }, "licences" to { it.open(LicencesScreen(it, it.licences())) },
            "search" to { it.open(SearchScreen(it, null)) }, "search here" to { it.open(SearchScreen(it, downloads)) }, "archive" to { it.open(ArchiveScreen(it, zip, inside)) }, "archive, marked" to { it.open(ArchiveScreen(it, zip, inside)); it.screen!!.hold("a:0") }, "add" to { it.open(PickFiles(it, downloads, "Add to Two.zip", "Add") {}) },
            "copy" to { it.open(TwoSides(it, listOf(lake), false)) }, "move" to { it.open(TwoSides(it, listOf(lake, film), true)) }, "pin" to { it.open(TwoSides(it, emptyList(), false, "Pin a folder", "Pin") {}) }, "unpack" to { it.open(TwoSides(it, listOf(zip), false, "Unpack here", "Unpack") {}) }) +
            (0..5).map { k -> "settings $k" to { a: App -> a.open(SettingsPage(a, k)) } } + listOf("New folder", "Rename", "Password for the archive", "Name of the archive", "This archive has a password", "That password is not right").map { it to asks(it) } }
    /** Everything in the header that is cut: a text wider than its room, or a name with "…" in it. Tabs scroll, they are never cut. */
    private fun cuts(): List<String> = rule.onAllNodes(androidx.compose.ui.test.SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult), useUnmergedTree = true).fetchSemanticsNodes().filter { it.layoutInfo.isPlaced && it.boundsInRoot.width > 0 && it.boundsInRoot.center.y < (if (app.upright) 84 else 56) * u }
        .mapNotNull { n -> val l = ArrayList<androidx.compose.ui.text.TextLayoutResult>(); n.config[androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult].action!!.invoke(l); l.firstOrNull()?.takeIf { it.lineCount == 1 && (it.isLineEllipsized(0) || it.size.width < it.multiParagraph.maxIntrinsicWidth - 1 || "…" in it.layoutInput.text.text) }?.layoutInput?.text?.text }
    /** The sign as it is drawn: read out it is always the long one. */
    private fun sign(words: String) = rule.onNodeWithText(words, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
    private fun job(verb: String, p: Int) = on { it.running = Running(verb, 100, null).apply { progress = Progress(p, 100, p * 1_000L, 100_000L, "x") } }
    private fun titles(controller: Int) = without { open(s = { it.copy(controller = controller) }); on { it.trashNow(listOf(File(downloads, "Notes.txt"))) }; settle(3500); val bad = ArrayList<String>(); var short = 0; var long = 0
        for ((n, go) in pages()) { on { it.running = null; it.closeAll(); it.goHome(); go(it) }; settle(); cuts().forEach { bad += "$n, without a job: $it" }; if (app.top is NameQuestion && !(app.top as NameQuestion).page) continue
            for (verb in listOf("Copying", "Unpacking", "Putting back")) { var was: Boolean? = null
                for (p in listOf(0, 9, 10, 45, 99, 100)) { job(verb, p); settle(); cuts().forEach { bad += "$n, $verb $p%: $it" }; val s = sign("$verb $p%"); val whole = s.width > 52 * u; if (was != null && was != whole) bad += "$n, $verb: the sign changes at $p%"; was = whole; if (whole) long++ else short++; if (s.left < 0 || s.right > screen.right) bad += "$n: the sign isn't on the screen" } } }
        on { it.running = null }; println("SIGNS $long long, $short short"); assertEquals(emptyList<String>(), bad.distinct()) }
    @Test fun noTitleIsCut() = titles(1)
    @Test @Config(qualifiers = SMALL) fun noTitleIsCutSmall() = titles(1)
    @Test @Config(qualifiers = SIDE) fun noTitleIsCutSideways() = titles(0)
    @Test @Config(qualifiers = SQUARE) fun noTitleIsCut43() = titles(1)
    @Test @Config(qualifiers = SQUARE) fun noTitleIsCut43ByFinger() = titles(0)
    @Test @Config(qualifiers = EVEN) fun noTitleIsCutEven() = titles(1)
    @Test @Config(qualifiers = EVEN) fun noTitleIsCutEvenByFinger() = titles(0)
    @Test @Config(qualifiers = PHONE) fun noTitleIsCutOnAPhone() = titles(0)
    @Test @Config(qualifiers = PHONE) fun noTitleIsCutOnAPhoneWithAController() = titles(1)
    @Test @Config(qualifiers = SMALL_PHONE) fun noTitleIsCutOnASmallPhone() = titles(0)
    /** Short or long, a tap on it opens the job's window, and it is read out whole. */
    @Test @Config(qualifiers = EVEN) fun theShortSign() { open(); for ((page, whole) in listOf<Pair<(App) -> Unit, Boolean>>({ a: App -> a.open(SettingsPage(a, 3)) } to false, { a: App -> a.open(SpaceScreen(a, pile.card)) } to true)) { on { it.closeAll(); it.goHome(); page(it) }; job("Copying", 45); settle(); val s = sign("Copying 45%"); assertEquals(whole, s.width > 52 * u); tap(s.center); assertTrue(app.top is JobWindow) }
        on { it.closeAll(); it.goHome(); it.open(SettingsPage(it, 3)); it.running = Running("Copying", 100, null) }; settle(); tap(app.top!!.let { rule.onNodeWithText("Copying", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.center }); on { it.running = null } }
}
