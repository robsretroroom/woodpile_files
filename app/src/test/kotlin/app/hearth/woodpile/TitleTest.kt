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

/** Every title of the app, whole beside the sign of a running job, in every shape. */
class TitleTest : Shots() {
    private val downloads get() = File(pile.card.root, "Download"); private val film get() = File(pile.inner.root, "Movies/Holiday.mkv"); private val lake get() = File(pile.inner.root, "Pictures/Lake.png")
    private val u get() = org.robolectric.RuntimeEnvironment.getApplication().resources.displayMetrics.let { unit(it.widthPixels.toFloat(), it.heightPixels.toFloat(), it.density) }
    private val screen get() = rule.onRoot().fetchSemanticsNode().boundsInRoot
    private fun tap(at: Offset) { rule.onRoot().performTouchInput { click(at) }; settle(80) }
    @Suppress("UNCHECKED_CAST") private fun <T> without(f: () -> T): T { val v = FireController::class.java.declaredFields.first { it.name.startsWith("inUse") }.apply { isAccessible = true }.get(FireController) as androidx.compose.runtime.MutableState<Boolean>; val was = v.value; v.value = false; try { return f() } finally { v.value = was } }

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
        .mapNotNull { n -> val l = ArrayList<androidx.compose.ui.text.TextLayoutResult>(); n.config[androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult].action!!.invoke(l); l.firstOrNull()?.takeIf { it.lineCount == 1 && (it.isLineEllipsized(0) || it.size.width < it.multiParagraph.maxIntrinsicWidth - 1 || "…" in it.layoutInput.text.text) }?.let { "${it.layoutInput.text.text} (${((it.multiParagraph.maxIntrinsicWidth - it.size.width) / u * 10).toInt() / 10f} too wide)" } }
    /** The sign as it is drawn: read out it is always the long one. */
    private fun sign(words: String) = rule.onAllNodesWithText(words, useUnmergedTree = true).fetchSemanticsNodes().last { it.boundsInRoot.width > 0 }.boundsInRoot
    private fun job(verb: String, p: Int) = on { it.running = Running(verb, 100, null).apply { progress = Progress(p, 100, p * 1_000L, 100_000L, "x") } }
    /** On these every width of the number is tried; the sign measures itself the same way on all pages. */
    private val steady = setOf("settings 3", "space", "video", "search")
    private fun titles(controller: Int) = without { open(s = { it.copy(controller = controller) }); on { it.trashNow(listOf(File(downloads, "Notes.txt"))) }; settle(3500); val bad = ArrayList<String>(); var short = 0; var long = 0
        for ((n, go) in pages()) { on { it.running = null; it.closeAll(); it.goHome(); go(it) }; settle(); cuts().forEach { bad += "$n, without a job: $it" }; if (app.top is NameQuestion && !(app.top as NameQuestion).page) continue
            for (verb in listOf("Copying", "Putting back")) { var was: Boolean? = null
                for (p in if (n in steady) listOf(0, 9, 10, 45, 99, 100) else listOf(9, 100)) { job(verb, p); settle(); cuts().forEach { bad += "$n, $verb $p%: $it" }; val s = sign("$verb $p%"); val whole = s.width > 52 * u; if (was != null && was != whole) bad += "$n, $verb: the sign changes at $p%"; was = whole; if (whole) long++ else short++; if (s.left < 0 || s.right > screen.right) bad += "$n: the sign isn't on the screen" } } }
        on { it.running = null }; println("SIGNS $long long, $short short"); assertEquals(emptyList<String>(), bad.distinct()) }
    @Test fun noTitleIsCut() = titles(1)
    @Test @Config(qualifiers = SMALL) fun noTitleIsCutSmall() = titles(1)
    @Test @Config(qualifiers = SIDE) fun noTitleIsCutSideways() = titles(0)
    @Test @Config(qualifiers = SQUARE) fun noTitleIsCut43() = titles(1)
    @Test @Config(qualifiers = EVEN) fun noTitleIsCutEven() = titles(1)
    @Test @Config(qualifiers = EVEN) fun noTitleIsCutEvenByFinger() = titles(0)
    @Test @Config(qualifiers = PHONE) fun noTitleIsCutOnAPhone() = titles(0)
    @Test @Config(qualifiers = PHONE) fun noTitleIsCutOnAPhoneWithAController() = titles(1)
    @Test @Config(qualifiers = SMALL_PHONE) fun noTitleIsCutOnASmallPhone() = titles(0)
    /** Short or long, a tap on it opens the job's window, and it is read out whole. */
    @Test @Config(qualifiers = EVEN) fun theShortSign() { open(); for ((page, whole) in listOf<Pair<(App) -> Unit, Boolean>>({ a: App -> a.open(SettingsPage(a, 3)) } to false, { a: App -> a.open(SpaceScreen(a, pile.card)) } to true)) { on { it.closeAll(); it.goHome(); page(it) }; job("Copying", 45); settle(); val s = sign("Copying 45%"); assertEquals(whole, s.width > 52 * u); tap(s.center); assertTrue(app.top is JobWindow) }
        on { it.closeAll(); it.goHome(); it.open(SettingsPage(it, 3)); it.running = Running("Copying", 100, null) }; settle(); tap(app.top!!.let { rule.onNodeWithText("Copying", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.center }); on { it.running = null } }

    /** Where not even the short sign leaves room, the title is the kit's smaller one. By finger on a square screen. */
    private fun small(name: String, page: (App) -> Unit) = without { open(s = { it.copy(controller = 0) }); on(page); job("Copying", 45); settle(); shot(name); on { it.running = null } }
    @Test @Config(qualifiers = EVEN) fun homeByFinger() = small("home_job_11_touch") { it.goHome() }
    @Test @Config(qualifiers = EVEN) fun folderByFinger() = small("folder_job_11_touch") { it.showFolder(downloads) }
    @Test @Config(qualifiers = EVEN) fun markedByFinger() = small("marked_job_11_touch") { it.showFolder(downloads); it.screen!!.hold("f:1") }
    @Test @Config(qualifiers = EVEN) fun searchHereByFinger() = small("search_job_11_touch") { it.open(SearchScreen(it, downloads)) }
    @Test @Config(qualifiers = EVEN) fun thePasswordsPage() { open(); on { it.show(NameQuestion(it, "This archive has a password", "", "Password", secret = true) {}) }; shot("password_keys_11"); job("Unpacking", 45); settle(); shot("password_job_11"); on { it.running = null } }
    private fun sweep(what: String, bad: ArrayList<String>) { rule.onAllNodes(androidx.compose.ui.test.SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult), useUnmergedTree = true).fetchSemanticsNodes().filter { it.layoutInfo.isPlaced && it.boundsInRoot.width > 0 && it.boundsInRoot.height > 0 }.forEach { n -> val l = ArrayList<androidx.compose.ui.text.TextLayoutResult>(); n.config[androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult].action!!.invoke(l); l.firstOrNull()?.let { r -> if (r.isLineEllipsized(r.lineCount - 1) || r.lineCount == 1 && r.size.width < r.multiParagraph.maxIntrinsicWidth - 1 && r.layoutInput.maxLines == 1) bad += "$what: ${r.layoutInput.text}" } } }
    private fun all(c: Int) = without { open(s = { it.copy(controller = c) }); on { it.trashNow(listOf(File(downloads, "Notes.txt"))) }; settle(3500); val bad = ArrayList<String>(); for ((n, go) in pages()) { on { it.closeAll(); it.goHome(); go(it) }; settle(); sweep(n, bad) }
        for (st in 0..4) { on { it.closeAll(); it.goHome(); it.change { s -> s.copy(setupStep = st) }; it.open(SetupScreen(it)) }; settle(); sweep("setup $st", bad) }; assertEquals(emptyList<String>(), bad.distinct()) }
    @Test fun sweep169() = all(1)
    @Test @Config(qualifiers = SMALL) fun sweepSmall() = all(1)
    @Test @Config(qualifiers = SQUARE) fun sweep43() = all(1)
    @Test @Config(qualifiers = EVEN) fun sweep11() = all(1)
    @Test @Config(qualifiers = EVEN) fun sweep11touch() = all(0)
    @Test @Config(qualifiers = PHONE) fun sweepPhone() = all(0)
    @Test @Config(qualifiers = PHONE) fun sweepPhoneController() = all(1)
    @Test @Config(qualifiers = SIDE) fun sweepSide() = all(0)
}
