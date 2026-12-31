package app.hearth.woodpile

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.click
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import app.hearth.woodpile.archive.Contents
import app.hearth.woodpile.archive.Item
import app.hearth.woodpile.firelight.FireController
import app.hearth.woodpile.ui.*
import org.junit.Assert.*
import org.junit.Test
import org.robolectric.annotation.Config
import java.io.File

/**
 * Every action of every menu, by name, and what it does. Each one can be reached: sideways, held upright and on 4:3, with a controller and with a
 * finger. Rows may get another place or another word; none may get lost.
 */
class ReachTest : Shots() {
    private val downloads get() = File(pile.card.root, "Download"); private val zip get() = File(downloads, "Super Metroid.zip"); private val folder get() = File(downloads, "Wallpapers"); private val empty get() = File(downloads, "Nothing")
    private enum class By { CONTROLLER, FINGER, FINGER_ALONE }

    /** [words] is what it says on it, now or before; [did]: what it leads to. */
    private class Act(val name: String, vararg val words: String, val did: (App) -> Boolean)
    private class Spot(val name: String, val go: (App) -> Unit, val marked: Boolean = false, val acts: List<Act>)

    private fun says(t: String) = rule.onAllNodesWithText(t, substring = true, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    private var grid = false; private var pins = 0
    private fun at(a: App, f: File) { a.showFolder(f.parentFile!!, f) }
    private fun shared(): List<Act> = listOf(Act("Settings", "Settings") { it.top is SettingsHome }, Act("Free up space", "Free up space") { it.top is SpaceScreen }, Act("Trash", "Trash") { it.top is TrashScreen })
    private fun file(): List<Act> = listOf(Act("Copy", "Copy") { it.top is TwoSides && says("Copy ") }, Act("Move", "Move") { it.top is TwoSides && says("Move ") }, Act("Pack", "Pack") { it.top is PackQuestion }, Act("Delete", "Delete") { it.top is Question && says("to the trash?") })
    private fun one(): List<Act> = file() + listOf(Act("Rename", "Rename") { it.top is NameQuestion }, Act("Details", "Details") { it.top is Details })
    private val share = Act("Share", "Share") { pile.asked.any { x -> x.startsWith("share") } }
    private val pin = Act("Pin or unpin", "Pin", "Unpin", "Pin this folder", "Unpin this folder") { (it.s.pins ?: emptyList()).size != pins }
    private val new = Act("New folder", "New folder") { it.top is NameQuestion }
    private fun spots() = listOf(
        Spot("the first screen", { it.goHome() }, acts = shared() + Act("Search", "Search") { it.top is SearchScreen }),
        Spot("the first screen, on a storage", { it.goHome(); it.screen!!.focus.at = "vol:0" }, acts = listOf(Act("Open", "Open", "This device") { it.screen is FolderScreen }, Act("Free up space", "Free up space") { it.top is SpaceScreen }, Act("Details", "Details") { it.top is Details })),
        Spot("the first screen, on a pinned folder", { it.goHome(); it.screen!!.focus.at = "pin:0" }, acts = listOf(Act("Open", "Open", "Pictures") { it.screen is FolderScreen }, pin, Act("Details", "Details") { it.top is Details })),
        Spot("a folder", { it.showFolder(downloads) }, acts = shared() + new + listOf(Act("Home", "Home", "Back") { it.top is HomeScreen }, Act("Search here", "Search here", "Search") { it.top is SearchScreen },
            Act("How it is sorted", "Order", "Sort by", "Newest first") { it.top is Choose && says("Biggest first") }, Act("List or pictures", "Show as pictures", "View", "View: List") { (it.screen as? FolderScreen)?.grid != grid && it.overlays.isEmpty() })),
        Spot("an archive in a folder", { at(it, zip) }, acts = one() + share + listOf(Act("Open with", "Open with") { pile.asked.any { x -> x.startsWith("open ") } }, Act("Unpack", "Unpack") { it.top is UnpackQuestion })),
        Spot("a folder in a folder", { at(it, folder) }, acts = one() + pin),
        Spot("two marked files", { at(it, zip); val f = it.screen as FolderScreen; f.marks += zip; f.marks += File(downloads, "Notes.txt") }, true, file() + share),
        Spot("an empty folder", { it.showFolder(empty) }, acts = listOf(new, pin)),
        Spot("inside an archive", { it.goHome(); it.open(ArchiveScreen(it, real, inside)) }, acts = listOf(Act("Unpack this one", "Unpack one.txt") { it.top is UnpackQuestion && says("Unpack one.txt") }, Act("Unpack all", "Unpack all") { it.top is UnpackQuestion && says("Unpack Two.zip") }, Act("Add files", "Add files") { it.top is PickFiles })),
        Spot("inside an archive, two marked", { it.goHome(); it.open(ArchiveScreen(it, real, inside)); val s = it.screen as ArchiveScreen; s.marks += "one.txt"; s.marks += "two.txt" }, true, listOf(Act("Unpack the marked ones", "Unpack 2 marked") { it.top is UnpackQuestion && says("Unpack 2 things") })),
    )
    private val real get() = File(pile.inner.root, "Two.zip")
    private val inside = Contents(listOf("one.txt", "two.txt", "three.txt").map { Item(it, false, 1, 0) }, false, 3, 1)

    /** Where [w] stands on what is on top, by the name of its item. */
    private fun find(words: Array<out String>): Pair<String, Rect>? { val p = app.top!!.focus.places
        for (w in words) for (n in rule.onAllNodesWithContentDescription(w, useUnmergedTree = true).fetchSemanticsNodes()) { val c = Offset(n.positionInRoot.x + n.size.width / 2f, n.positionInRoot.y + n.size.height / 2f); p.entries.firstOrNull { (id, r) -> app.top!!.exists(id) && (r.center - c).getDistance() < 3f }?.let { return it.key to it.value } }
        return null }
    private fun tap(r: Rect) { rule.onRoot().performTouchInput { click(r.center) }; settle(80) }
    /** A list in a menu that is longer than its place is pulled up until [r] is in it. */
    private fun pull(words: Array<out String>): Rect? { for (i in 0..8) { val r = find(words)?.second ?: return null; val l = rule.onAllNodesWithTag("entries", useUnmergedTree = true).fetchSemanticsNodes().firstOrNull()?.boundsInRoot ?: return r
        if (r.center.y > l.top + 4 && r.center.y < l.bottom - 4) return r; val up = r.center.y > l.bottom - 4; rule.onRoot().performTouchInput { swipe(Offset(l.center.x, l.center.y), Offset(l.center.x, l.center.y + if (up) -120f else 120f), 400) }; settle(400) }; return null }
    /** Goes there with the arrows alone. */
    private fun walk(id: String): Boolean { val t = app.top!!; val seen = HashSet<String>(); val todo = ArrayDeque(listOf(t.focus.at)); while (todo.isNotEmpty() && seen.size < 60) { val a = todo.removeFirst(); if (a == id) { rule.runOnUiThread { t.focus.at = a }; settle(20); return true }; if (!seen.add(a)) continue
        for (d in listOf(Btn.DOWN, Btn.UP, Btn.LEFT, Btn.RIGHT)) { rule.runOnUiThread { t.focus.at = a; t.settle() }; settle(20); press(d); if (t.focus.at !in seen) todo += t.focus.at } }; return false }

    /** Presses it where it stands. False: it isn't on what is on top, or can't be reached there. */
    private fun use(a: Act, by: By): Boolean { if (by == By.CONTROLLER) { val id = find(a.words)?.first ?: return false; if (!walk(id)) return false; press(Btn.A) } else tap(pull(a.words) ?: return false); return a.did(app) }
    private fun hint(b: Btn, by: By): Boolean { val h = app.top!!.hints.firstOrNull { it.btn == b } ?: return false; if (by == By.CONTROLLER) press(b) else tap(rule.onAllNodesWithContentDescription("${app.letter(b)}, ${h.word}", useUnmergedTree = true).fetchSemanticsNodes().firstOrNull()?.boundsInRoot ?: return false); return app.overlays.isNotEmpty() }
    private fun reached(s: Spot, a: Act, by: By): String? {
        fun begin() { on { it.closeAll(); it.change { x -> x.copy(pins = listOf(File(pile.inner.root, "Pictures").path, downloads.path), sorts = emptyMap(), grids = emptyMap()) }; pile.asked.clear(); s.go(it) }; settle(100); pins = app.s.pins!!.size; grid = (app.screen as? FolderScreen)?.grid ?: false }
        for (b in listOf(Btn.START, Btn.X)) { if (by == By.FINGER_ALONE) break; begin(); if (hint(b, by) && use(a, by)) return "the menu on ${if (b == Btn.X) "X" else "Start"}" }
        begin(); if (use(a, by)) return "a button of the page"
        if (by == By.CONTROLLER) return null
        // the three dots at the end of a row, or in the header while something is marked
        begin(); val dots = app.top!!.focus.at.takeIf { ":" in it && !s.marked }?.let { app.top!!.focus.places["more:" + it.substringAfter(':')] } ?: app.top!!.focus.places["dots"]; if (dots != null) { tap(dots); if (use(a, by)) return "the three dots" }
        if (s.marked) return null
        // a long press
        begin(); val i = app.top!!.focus.at; app.top!!.focus.places[i]?.takeIf { app.screen is HomeScreen }?.let { r -> rule.onRoot().performTouchInput { longClick(r.center) }; settle(80); if (app.overlays.isNotEmpty() && use(a, by)) return "holding it" }
        // one step back: what the first screen has
        if (app.stack.size > 1 && a.name in listOf("Settings", "Free up space", "Trash")) { begin(); on { it.goBack() }; if (app.screen is HomeScreen && use(a, by)) return "the first screen" }
        // the folder around it has the three dots too
        val up = when (s.name) { "an empty folder" -> empty; "the first screen, on a pinned folder" -> File(pile.inner.root, "Pictures"); else -> null }
        if (up != null) { begin(); on { it.closeAll(); at(it, up) }; app.top!!.focus.places["more:" + app.top!!.focus.at.drop(2)]?.let { tap(it); if (use(a, by)) return "the three dots, one folder up" } }
        return null }

    /** Every action that can't be reached. */
    private fun missing(by: By): List<String> {
        empty.mkdirs(); real.createNewFile()
        val was = noticed(false); try { open(s = { it.copy(controller = if (by == By.FINGER_ALONE) 0 else 1) }); val out = ArrayList<String>(); var n = 0
            for (s in spots()) for (a in s.acts) { n++; val w = reached(s, a, by); println("REACH ${by.name}: ${s.name}: ${a.name}: $w"); if (w == null) out += "${s.name}: ${a.name}" }
            // what is going on, while it is
            on { it.closeAll(); it.goHome(); it.running = Running("Copying", 340, null) }; val job = Act("What is going on", "Copying…") { it.top is JobWindow }
            if (by == By.FINGER_ALONE) { tap(rule.onAllNodesWithText("Copying", useUnmergedTree = true).fetchSemanticsNodes().first().boundsInRoot); if (!job.did(app)) out += job.name } else { hint(Btn.START, by); if (!use(job, by)) out += job.name }; on { it.running = null }
            assertEquals("every action is on the list", 45, n); return out } finally { noticed(was) } }
    @Suppress("UNCHECKED_CAST") private fun noticed(on: Boolean): Boolean { val f = FireController::class.java.declaredFields.first { it.name.startsWith("inUse") }.apply { isAccessible = true }; val v = f.get(FireController) as androidx.compose.runtime.MutableState<Boolean>; val was = v.value; v.value = on; return was }

    private fun all(by: By) = assertEquals("can't be reached", emptyList<String>(), missing(by))
    @Test fun sidewaysWithAController() = all(By.CONTROLLER)
    @Test fun sidewaysWithAFinger() = all(By.FINGER)
    @Test @Config(qualifiers = PHONE) fun uprightWithAController() = all(By.CONTROLLER)
    @Test @Config(qualifiers = PHONE) fun uprightWithAFinger() = all(By.FINGER)
    @Test @Config(qualifiers = SQUARE) fun on43WithAController() = all(By.CONTROLLER)
    @Test @Config(qualifiers = SQUARE) fun on43WithAFinger() = all(By.FINGER)
    @Test @Config(qualifiers = PHONE) fun uprightWithoutAnyController() = all(By.FINGER_ALONE)
    @Test @Config(qualifiers = SQUARE) fun on43WithoutAnyController() = all(By.FINGER_ALONE)
}
