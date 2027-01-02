package app.hearth.woodpile

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.ui.test.onRoot
import app.hearth.woodpile.files.Progress
import app.hearth.woodpile.firelight.*
import app.hearth.woodpile.ui.*
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.*
import org.junit.Test
import org.robolectric.annotation.Config
import java.io.File

/** Every window of the app with "See-through menus" on and off: with a bright green page behind it the glass is green, and what is solid doesn't change at all. */
class SeeThroughTest : Everything() {
    private val film get() = File(pile.inner.root, "Movies/Holiday.mkv"); private val downloads get() = File(pile.card.root, "Download")
    private fun picture(): IntArray { settle(); val f = File("build/still/see_${Thread.currentThread().id}.png"); f.parentFile!!.mkdirs(); rule.onRoot().captureRoboImage(f.path); val b = BitmapFactory.decodeFile(f.path)!!; return IntArray(b.width * b.height).also { b.getPixels(it, 0, b.width, 0, 0, b.width, b.height) } }
    private fun green() = FireTestStill(Bitmap.createBitmap(320, 180, Bitmap.Config.ARGB_8888).apply { eraseColor(android.graphics.Color.GREEN) })
    /** Whether [show] looks different with the switch on. */
    private fun through(show: () -> Window): Boolean { val p = listOf(false, true).map { on -> on { a -> a.change { it.copy(seeThrough = on) }; a.show(show()) }; val x = picture(); on { it.learning = null; it.closeAll() }; settle(); x }; return p[0].indices.count { p[0][it] != p[1][it] } > 2000 }
    private fun glassy(w: Window) = w is StartMenu || w is ItemMenu || w is Choose && w.glass
    private fun every(theme: String) { open(s = { it.copy(theme = theme) }); on { it.showFolder(downloads) }; FireStill.test = green(); var glass = 0
        for ((n, make) in windows(app)) { var w: Window? = null; val got = through { make().also { w = it } }; assertEquals("$n on $theme", theme != "AMOLED" && glassy(w!!), got); if (got) glass++ }
        assertEquals(if (theme == "AMOLED") 0 else 6, glass) }
    @Test fun onDark() = every("Dark")
    @Test fun onLight() = every("Light")
    @Test fun onAmoled() = every("AMOLED")
    /** The lists that stay solid, opened as a person opens them. */
    @Test fun listsThatStaySolid() { File(pile.card.root, "Hearth/Backups/woodpile-backup-20261220-101010.json").writeText(Backups.text(Settings())); open(s = { it.copy(seeThrough = true) })
        on { a -> a.open(SettingsPage(a, 5)); a.top!!.focus.at = "restore"; a.top!!.press("restore") }; assertFalse("Restore", (app.top as Choose).glass); on { it.closeAll(); it.askLetter() }; assertFalse("the letter", (app.top as Choose).glass)
        on { it.closeAll(); it.show(PackQuestion(it, listOf(File(downloads, "Notes.txt"))) {}); it.top!!.press("kind") }; assertFalse("the kind", (app.top as Choose).glass)
        for ((p, id) in listOf(0 to "sort", 1 to "subs", 4 to "pad", 4 to "buttons")) { on { it.closeAll(); it.goHome(); it.open(SettingsPage(it, p)); it.top!!.focus.at = id; it.top!!.press(id) }; assertTrue(id, (app.top as Choose).glass) } }
    /** Over a video nothing is see-through: in the app itself there is no picture of it. */
    @Test fun overAVideo() { open(); on { it.open(VideoScreen(it, film, StillVideo())) }; assertTrue(app.overVideo); FireStill.test = null; assertFalse(through { on { it.top!!.press("speed") }; (app.top as Window).also { w -> on { it.overlays.remove(w) } } }) }
    /** One still for all windows that follow each other: of the page, never of the window before. */
    @Test @Config(shadows = [NoCopy::class]) fun oneStillForAll() { open(s = { it.copy(seeThrough = true) }); on { it.showFolder(downloads) }; FireStill.test = null; val n = FireStills.taken
        press(Btn.START); assertEquals(n + 1, FireStills.taken); press(Btn.DOWN, Btn.DOWN, Btn.A); assertTrue(app.top is Choose); on { it.show(Question(it, "Sure?", null, listOf(Act("Cancel")))) }; press(Btn.B); assertTrue("back to the list", app.top is Choose); on { it.show(NameQuestion(it, "Rename", "", "New name") {}) }; press(Btn.B); assertTrue(app.top is Choose); assertEquals("still the one of the page", n + 1, FireStills.taken)
        press(Btn.B); settle(600); press(Btn.X); assertEquals("a new one for the next menu", n + 2, FireStills.taken); press(Btn.B); settle(600)
        // off: none is ever taken
        on { a -> a.change { it.copy(seeThrough = false) } }; press(Btn.X); press(Btn.B); assertEquals(n + 2, FireStills.taken) }

    // ---- the button at the left of the bar ----
    private fun button(c: Int) { open(s = { it.copy(controller = c) }); on { it.showFolder(downloads) }; fun there() = "view" in app.screen!!.focus.places
        assertTrue(there()); press(Btn.X); assertFalse("behind the menu of X", there()); press(Btn.B); assertTrue(there()); press(Btn.START); assertTrue("the Start menu leaves it", there()); press(Btn.B)
        on { it.askTrash(listOf(File(downloads, "Notes.txt"))) }; assertFalse("behind a window", there()); press(Btn.B); assertTrue(there()); on { it.goHome(); it.top!!.focus.at = "trash" }; settle(); val t = app.screen!!; on { it.show(Question(it, "Sure?", null, listOf(Act("Cancel")))) }; settle(400); assertFalse("trash" in t.focus.places); press(Btn.B); settle(400); assertEquals("the focus is where it was", "trash", at); assertTrue("trash" in t.focus.places) }
    @Test fun theBarsButtonGoes() = button(1)
    @Test @Config(qualifiers = SQUARE) fun theBarsButtonGoesOn43() = button(1)

    // ---- work that is only counted ----
    private fun shows(words: String) = rule.onAllNodes(androidx.compose.ui.test.hasText(words), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    @Test fun countedWorkWaitsAMoment() { open(); on { it.showFolder(downloads) }; rule.mainClock.autoAdvance = false
        fun go(ms: Long) { org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(ms)); rule.mainClock.advanceTimeBy(ms); rule.waitForIdle() }
        fun job(verb: String) { rule.runOnUiThread { app.running = Running(verb, 100, null).apply { progress = Progress(45, 100, 0, 0, "x") } }; go(100) }
        job("Copying"); assertTrue("copying at once", shows("Copying 45%")); job("Deleting"); assertFalse("not yet", shows("Deleting 45%")); rule.runOnUiThread { app.running = null }; go(1000); assertFalse("quick work shows none", shows("Deleting 45%"))
        job("Deleting"); go(350); assertTrue(shows("Deleting 45%")); rule.runOnUiThread { app.open(TrashScreen(app)) }; go(60); assertTrue("on the next page it is there at once", shows("Deleting 45%")); rule.mainClock.autoAdvance = true; on { it.running = null } }

    // ---- B closes only when it is let go ----
    private val left get() = pile.asked.count { it == "leave" }
    @Test fun bClosesWhenItIsLetGo() { open(); fun down() = on { it.bDown() }
        fun up(cancelled: Boolean = false) = on { it.bUp(cancelled) }
        up(); assertEquals("B went down in another app", 0, left); assertNull(app.closing); down(); assertNotNull("the first press asks at once", app.closing); up(); assertEquals(0, left); assertNotNull(app.closing)
        down(); assertEquals("not while it goes down", 0, left); up(); assertEquals(1, left); up(); assertEquals("once", 1, left)
        down(); up(); down(); up(cancelled = true); assertEquals("Android took the press away", 1, left); up(); assertEquals(1, left)
        down(); up(); down(); on { it.forgetB() }; up(); assertEquals("let go elsewhere", 1, left)
        // the hint under a finger and Android's own button leave at once
        press(Btn.B); press(Btn.B); assertEquals(2, left); on { it.goBack(android = true) }; on { it.goBack(android = true) }; assertEquals(3, left) }
    @Test fun aFileFromAnotherAppToo() { open(); for (f in listOf(File(pile.inner.root, "Pictures/Lake.png"), film)) { val n = left; on { it.openFor(f, listOf(f)) }; val page = app.top!!
        on { it.bDown() }; assertSame("nothing yet", page, app.top); on { it.bUp(true) }; assertSame("a cancelled press closes nothing", page, app.top); assertEquals(n, left); on { it.bDown() }; on { it.forgetB() }; on { it.bUp(false) }; assertSame(page, app.top)
        on { it.bDown() }; on { it.bUp(false) }; assertNotSame(page, app.top); assertEquals(n + 1, left) } }

    /** A name that is typed is taken back by B, also in the window with Android's keyboard; every other window goes back. */
    @Test @Config(qualifiers = PHONE) fun bCancelsATypedName() { open(s = { it.copy(controller = 1) }); on { it.touched = true; it.show(NameQuestion(it, "Rename", "a", "New name") {}) }; val q = app.top as NameQuestion; assertFalse(q.page); assertEquals("Cancel", q.hints.first { it.btn == Btn.B }.word); on { it.closeAll(); it.show(Question(it, "Sure?", null, listOf(Act("Cancel"), Act("Go")))) }; assertEquals("Back", app.top!!.hints.first { it.btn == Btn.B }.word) }
}

/** Robolectric copies the window at once, while it is still being put together, which a real Android never does: here the copy only fails, as it may there. */
@org.robolectric.annotation.Implements(android.view.PixelCopy::class)
class NoCopy {
    companion object {
        @JvmStatic @org.robolectric.annotation.Implementation
        fun request(window: android.view.Window, to: Bitmap, done: android.view.PixelCopy.OnPixelCopyFinishedListener, h: android.os.Handler) { h.post { done.onPixelCopyFinished(android.view.PixelCopy.ERROR_UNKNOWN) } }
    }
}
