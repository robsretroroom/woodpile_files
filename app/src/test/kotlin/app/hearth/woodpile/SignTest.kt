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

/** The sign for running work: one place on every page, and nothing else moves when it comes or goes. */
class SignTest : Everything() {
    private val downloads get() = File(pile.card.root, "Download"); private val lake get() = File(pile.inner.root, "Pictures/Lake.png"); private val film get() = File(pile.inner.root, "Movies/Holiday.mkv")
    private val u get() = org.robolectric.RuntimeEnvironment.getApplication().resources.displayMetrics.let { unit(it.widthPixels.toFloat(), it.heightPixels.toFloat(), it.density) }
    private val screen get() = rule.onRoot().fetchSemanticsNode().boundsInRoot
    private fun tap(at: Offset) { rule.onRoot().performTouchInput { click(at) }; settle(80) }
    private fun nodes(m: SemanticsMatcher) = rule.onAllNodes(m, useUnmergedTree = true).fetchSemanticsNodes().filter { it.layoutInfo.isPlaced && it.boundsInRoot.width > 0 }
    @Suppress("UNCHECKED_CAST") private fun <T> without(f: () -> T): T { val v = FireController::class.java.declaredFields.first { it.name.startsWith("inUse") }.apply { isAccessible = true }.get(FireController) as androidx.compose.runtime.MutableState<Boolean>; val was = v.value; v.value = false; try { return f() } finally { v.value = was } }
    private fun job(p: Int = 45) = on { it.running = Running("Copying", 100, null).apply { seen = true; progress = Progress(p, 100, p * 1_000L, 100_000L, "x") } }
    private val words = "Copying 46 of 100"
    private fun signs() = nodes(hasContentDescription(words)).map { it.boundsInRoot }
    /** Everything that is drawn with words, and where, without the sign. */
    private fun rest(): Set<String> = nodes(SemanticsMatcher("something") { n -> n.config.getOrNull(SemanticsProperties.Text) != null || n.config.getOrNull(SemanticsProperties.ContentDescription) != null })
        .filter { words !in it.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() && it.config.getOrNull(SemanticsProperties.Text)?.any { x -> x.text == "45%" } != true }
        .map { n -> n.boundsInRoot.let { r -> "${n.config.getOrNull(SemanticsProperties.ContentDescription) ?: n.config.getOrNull(SemanticsProperties.Text)} ${Math.round(r.left)} ${Math.round(r.top)} ${Math.round(r.right)} ${Math.round(r.bottom)}" } }.toSet()
    /** What the bar names, for a screen where a hint may give way to the sign: the others stand closer to the right then. */
    private fun named(l: Set<String>) = l.filter { Regex("""^\[(A|B|X|Y|Start|Select|L1|R1|L2|L1 or R1|L2 or R2), """).containsMatchIn(it) }.map { it.substringBefore("] ") + "]" }.toSet()
    private fun below(l: Set<String>) = l.filter { it.substringAfterLast("] ").split(" ")[1].toInt() > screen.bottom - 56 * u }.toSet()
    private fun picture(): android.graphics.Bitmap { settle(); val f = File("build/still/sign.png"); f.parentFile!!.mkdirs(); rule.onRoot().captureRoboImage(f.path); return android.graphics.BitmapFactory.decodeFile(f.path)!! }

    /** [less]: where the bar has no room for all of it with the sign, and a hint gives way while work runs. */
    private fun everywhere(c: Int, less: Set<String> = emptySet()) = without { open(s = { it.copy(controller = c) }); on { a -> a.trashNow(listOf(File(downloads, "Notes.txt"), File(downloads, "Manual G2.pdf"))) }; settle(3500); val bad = ArrayList<String>(); var n = 0; val gives = ArrayList<String>()
        for ((name, go) in pages() + states().filter { it.first in setOf("an empty folder", "a song", "found", "a broken video", "a broken archive", "a licence", "no access") }) { on { it.running = null; it.closeAll(); it.goHome(); go(it) }; settle(400); if (app.top is Window && (app.top as? NameQuestion)?.page != true) continue
            val before = rest(); assertEquals("$name: nothing runs", 0, signs().size); job(); settle(); val s = signs(); n++; if (s.size != 1) { bad += "$name: ${s.size} signs"; on { it.running = null }; continue }; val r = s[0]
            val over = app.screen is ViewerScreen || app.screen is VideoScreen && name != "a broken video"; val strip = app.upright && name != "a broken video"
            val right = if (strip) r.center.y < 24 * u && r.left > 28 * u && r.right < screen.center.x else if (over) r.top > 50 * u && r.bottom < 110 * u && r.left < 60 * u else if (app.showsHints) r.center.y > screen.bottom - 56 * u && r.right < screen.center.x + 20 * u else r.bottom > screen.height / 2 && r.left < 60 * u && r.bottom < screen.bottom - 8 * u
            if (!right) bad += "$name: the sign stands at $r of $screen"
            val after = rest(); val gone = before - after; val new = after - before; if (gone.isNotEmpty() || new.isNotEmpty()) { if (c == 1 && !app.upright && (gone - below(gone)).isEmpty() && (new - below(new)).isEmpty() && (named(new) - named(before)).isEmpty() && (named(before) - named(after)).isNotEmpty()) gives += "$name: ${named(before) - named(after)}" else bad += "$name: gone $gone, new $new" }
            on { it.running = null } }
        println("SIGN on $n pages, ${screen.width} x ${screen.height}, controller $c; hints that give way: $gives"); assertTrue(n > 30); assertEquals("", bad.distinct().joinToString("\n")); assertEquals("no hint goes", less, gives.map { it.substringBefore(":") }.toSet()) }
    @Test fun everyPage() = everywhere(1)
    @Test @Config(qualifiers = SMALL) fun everyPageSmall() = everywhere(1, setOf("a song", "found"))
    @Test @Config(qualifiers = SIDE) fun everyPageSideways() = everywhere(0)
    @Test @Config(qualifiers = SQUARE) fun everyPage43() = everywhere(1, setOf("an empty folder", "found"))
    @Test @Config(qualifiers = SQUARE) fun everyPage43ByFinger() = everywhere(0)
    @Test @Config(qualifiers = EVEN) fun everyPageEven() = everywhere(1, setOf("folder", "pictures", "the card", "marked", "archive", "archive, marked", "an empty folder"))
    @Test @Config(qualifiers = EVEN) fun everyPageEvenByFinger() = everywhere(0)
    @Test @Config(qualifiers = PHONE) fun everyPageOfAPhone() = everywhere(0)
    @Test @Config(qualifiers = PHONE) fun everyPageOfAPhoneWithAController() = everywhere(1)
    @Test @Config(qualifiers = SMALL_PHONE) fun everyPageOfASmallPhone() = everywhere(0)

    /** With the ember alone, with "42%" and with "100%" the sign takes the same room: no hint moves while it counts. [full]: bars too full to keep that room. There the ember alone may still fit beside a hint that goes when the number comes; after that nothing moves either. */
    private fun steady(c: Int, full: Set<String> = emptySet()) = without { open(s = { it.copy(controller = c) }); val bad = ArrayList<String>(); var n = 0
        fun hints() = nodes(SemanticsMatcher("a hint") { x -> x.config.getOrNull(SemanticsProperties.ContentDescription)?.any { Regex("(A|B|X|Y|Start|Select|L1|R1|L2|L1 or R1|L2 or R2), .*").matches(it) } == true }).map { "${it.config[SemanticsProperties.ContentDescription]} ${it.boundsInRoot}" }.toSet()
        for ((name, go) in pages() + states().filter { it.first in setOf("an empty folder", "a song", "found") }) { on { it.running = null; it.closeAll(); it.goHome(); go(it) }; settle(400); if (app.top is Window && (app.top as? NameQuestion)?.page != true) continue
            val l = listOf(null, 1, 42, 100).map { p -> on { it.running = Running("Copying", 100, null).apply { seen = true; if (p != null) progress = Progress(p, 100, p * 1_000L, 100_000L, "x") } }; settle(); hints() }; n++; if ((if (name in full) l.drop(1) else l).toSet().size > 1) bad += "$name: $l" }
        on { it.running = null }; assertTrue(n > 30); assertEquals("", bad.joinToString("\n")) }
    @Test fun theHintsKeepStill() = steady(1)
    @Test @Config(qualifiers = SMALL) fun theHintsKeepStillSmall() = steady(1, setOf("a song", "found"))
    @Test @Config(qualifiers = SIDE) fun theHintsKeepStillSideways() = steady(0)
    @Test @Config(qualifiers = SQUARE) fun theHintsKeepStill43() = steady(1, setOf("found"))
    @Test @Config(qualifiers = EVEN) fun theHintsKeepStillEven() = steady(1, setOf("marked", "archive", "archive, marked"))

    /** As it is drawn: outside of the sign no pixel differs. */
    private fun pixels(c: Int) = without { open(s = { it.copy(controller = c) }); for ((name, go) in listOf<Pair<String, (App) -> Unit>>("home" to { it.goHome() }, "a folder" to { it.showFolder(downloads) }, "settings" to { it.open(SettingsPage(it, 3)) }, "the search" to { it.open(SearchScreen(it, null)) }, "a picture" to { it.open(ViewerScreen(it, listOf(lake), lake)) })) {
            on { it.running = null; it.closeAll(); it.goHome(); go(it) }; settle(400); val a = picture(); job(); val b = picture(); val s = signs().single().inflate(16 * u); var bad = 0; for (y in 0 until a.height step 2) for (x in 0 until a.width step 2) if (a.getPixel(x, y) != b.getPixel(x, y) && !s.contains(Offset(x.toFloat(), y.toFloat()))) bad++
            assertEquals("$name: pixels beside the sign $s", 0, bad) }; on { it.running = null } }
    @Test fun nothingElseChanges() = pixels(1)
    @Test @Config(qualifiers = SQUARE) fun nothingElseChanges43() = pixels(1)
    @Test @Config(qualifiers = SQUARE) fun nothingElseChanges43ByFinger() = pixels(0)
    @Test @Config(qualifiers = EVEN) fun nothingElseChangesEvenByFinger() = pixels(0)
    @Test @Config(qualifiers = PHONE) fun nothingElseChangesOnAPhone() = pixels(0)
    @Test @Config(qualifiers = SIDE) fun nothingElseChangesSideways() = pixels(0)

    /** With a window open it leaves the bar with the page's button, under a menu both stay; in the strip it always stays. A tap opens what goes on, with "Stop", then "Close" with the focus. */
    private fun windows(c: Int) = without { open(s = { it.copy(controller = c) }); on { it.showFolder(downloads) }; job(); val always = app.upright; assertEquals(1, signs().size)
        on { it.askTrash(listOf(File(downloads, "Notes.txt"))) }; assertEquals("behind a window", if (always) 1 else 0, signs().size); press(Btn.B); assertEquals(1, signs().size); for (b in listOf(Btn.X, Btn.START)) { press(b); assertTrue(app.top.isMenu); assertEquals("under a menu, and once more as its second row", if (b == Btn.X) 1 else 2, signs().size); press(Btn.B) }
        tap(signs().single().center); val w = app.top as JobWindow; assertEquals("close", at); assertTrue(w.focus.places["stop"]!!.right < w.focus.places["close"]!!.left); assertEquals(listOf("A Select", "B Back"), w.hints.map { it.btn.name + " " + it.word }); assertEquals(1, nodes(hasContentDescription("Close")).size); assertEquals(0, nodes(hasContentDescription("Hide")).size)
        val q = app.sounds as Quiet; q.played.clear(); press(Btn.A); assertTrue("it goes on", app.top is FolderScreen && app.running != null); assertEquals(listOf("Back"), q.played); tap(signs().single().center); press(Btn.B); assertTrue(app.top is FolderScreen)
        on { a -> a.change { it.copy(setupStep = 0) }; a.open(SetupScreen(a)) }; assertEquals("not in the setup", 0, signs().size); on { it.goHome(); it.open(VideoScreen(it, film, StillVideo())) }; settle(); assertEquals(1, signs().size); press(Btn.Y); assertEquals("it goes with the bars", 0, signs().size); press(Btn.Y); assertEquals(1, signs().size); on { it.running = null } }
    @Test fun withWindows() = windows(1)
    @Test @Config(qualifiers = SQUARE) fun withWindows43ByFinger() = windows(0)
    @Test @Config(qualifiers = EVEN) fun withWindowsEven() = windows(1)
    @Test @Config(qualifiers = PHONE) fun withWindowsOnAPhone() = windows(0)

    /** In the corner it covers nothing for good: whatever scrolls has room at its end, whether work runs or not. */
    private fun corner() = without { open(s = { it.copy(controller = 0) }); on { a -> a.trashNow((1..14).map { File(downloads, "Page ${"%02d".format(it)}.pdf") }) }; settle(3500); val bad = ArrayList<String>(); fun ends() = nodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange))
        fun down() { for (i in 1..4) { val l = ends(); on { it.top!!.rows?.state?.dispatchRawDelta(9999f) }; rule.runOnUiThread { l.forEach { it.config.getOrNull(SemanticsActions.ScrollBy)?.action?.invoke(0f, 9999f) } }; settle(1200) } }
        for ((name, go) in pages() + states().filter { it.first in setOf("found", "a song", "a licence") }) { on { it.running = null; it.closeAll(); it.goHome(); go(it) }; settle(400); if (app.top is Window || app.screen is ViewerScreen || app.screen is VideoScreen) continue
            down(); val n = ends().map { it.config[SemanticsProperties.VerticalScrollAxisRange].maxValue() }; job(); settle(); assertEquals("$name: the same room with and without work", n, ends().map { it.config[SemanticsProperties.VerticalScrollAxisRange].maxValue() }); val s = signs().single().let { Rect(it.left - 6 * u, it.center.y - 16 * u, it.right + 6 * u, it.center.y + 16 * u) }
            // the rows of a list are looked at by their words below: one that was scrolled away can still have an old place here
            for ((id, r) in app.top!!.focus.places) if (app.top!!.rows?.index(id) == null && app.top!!.exists(id) && r.overlaps(s)) bad += "$name: $id lies under it: $r, $s"
            for (t in nodes(SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult))) if (t.boundsInRoot.overlaps(s) && t.boundsInRoot.height < 200 * u && t.config.getOrNull(SemanticsProperties.Text)?.any { it.text == "45%" } != true) bad += "$name: a text lies under it: ${t.config.getOrNull(SemanticsProperties.Text)}" }
        on { it.running = null }; assertEquals("", bad.distinct().joinToString("\n")) }
    @Test @Config(qualifiers = SQUARE) fun theCorner43() = corner()
    @Test @Config(qualifiers = EVEN) fun theCornerEven() = corner()

    /** On a square screen "Trash" is only its icon, with and without work, and is still read out; elsewhere its word stays. */
    private fun trash(word: Boolean) { open(); for (busy in listOf(false, true)) { if (busy) job(); settle(); assertEquals(1, nodes(hasContentDescription("Trash")).size); val r = app.screen!!.focus.places["trash"]!!; if (word) assertTrue("$r", r.width > 80 * u) else assertEquals("only the icon", 42 * u, r.width, 1.5f); for (h in listOf("A, Open", "X, Options", "Start, Menu")) assertEquals(h, 1, nodes(hasContentDescription(h)).size) }; if (!word) shot("home_job_11"); on { it.running = null } }
    @Test @Config(qualifiers = EVEN) fun theTrashOnASquareScreen() = trash(false)
    @Test @Config(qualifiers = SQUARE) fun theTrashOn43() = trash(true)
    @Test fun theTrashWide() = trash(true)
    @Test @Config(qualifiers = PHONE) fun theTrashUpright() = trash(true)

    // ---- pictures ----
    private fun pic(name: String, page: (App) -> Unit) = without { open(s = { it.copy(controller = 0) }); on(page); job(); settle(); shot(name); on { it.running = null } }
    @Test @Config(qualifiers = EVEN) fun homeByFinger() = pic("home_job_11_touch") { it.goHome() }
    @Test @Config(qualifiers = EVEN) fun folderByFinger() = pic("folder_job_11_touch") { it.showFolder(downloads) }
    @Test @Config(qualifiers = EVEN) fun markedByFinger() = pic("marked_job_11_touch") { it.showFolder(downloads); it.screen!!.hold("f:1") }
    @Test @Config(qualifiers = EVEN) fun searchHereByFinger() = pic("search_job_11_touch") { it.open(SearchScreen(it, downloads)) }
    @Test @Config(qualifiers = EVEN) fun settingsByFinger() = pic("settings_home_job_11_touch") { it.open(SettingsHome(it)); it.top!!.focus.at = "card:5" }
    @Test @Config(qualifiers = SQUARE) fun folderByFinger43() = pic("folder_job_43_touch") { it.showFolder(downloads) }
    @Test @Config(qualifiers = SQUARE) fun songByFinger43() = pic("song_job_43_touch") { it.showFolder(File(pile.inner.root, "Music")); it.press(Btn.A) }
    @Test @Config(qualifiers = SQUARE) fun aLicenceByFinger43() = pic("licence_job_43_touch") { it.open(LicencePage(it, it.licences().first())) }
    @Test @Config(qualifiers = EVEN) fun thePasswordsPage() { open(); on { it.show(NameQuestion(it, "This archive has a password", "", "Password", secret = true) {}) }; shot("password_keys_11"); job(); settle(); shot("password_job_11"); on { it.running = null } }
    @Test @Config(qualifiers = PHONE) fun aPhoneWithAController() { open(); on { it.showFolder(downloads) }; job(); settle(); shot("folder_job_phone_controller"); on { it.running = null } }
}
