package app.hearth.woodpile

import app.hearth.woodpile.firelight.FireUpdateAnswer
import app.hearth.woodpile.files.*
import app.hearth.woodpile.ui.*
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.io.IOException

/** When the chime plays, when it doesn't, and what waits while Woodpile isn't on the screen. */
class ChimeTest : Shots() {
    private val downloads get() = File(pile.card.root, "Download"); private val music get() = File(pile.inner.root, "Music"); private val film get() = File(pile.inner.root, "Movies/Holiday.mkv")
    private fun release(v: String) = """[{"tag_name":"v$v","body":"x","assets":[{"name":"a.apk","browser_download_url":"https://x.invalid/a.apk"},{"name":"a.apk.sha256","browser_download_url":"https://x.invalid/a.apk.sha256"}]}]"""
    private val news = "Woodpile 9.0.0 is available. See Settings, System"
    /** What played since the last look. */
    private fun heard(): List<String> { val q = (app.sounds as Quiet).played; return q.toList().also { q.clear() } }
    private val chime = listOf("Notify"); private val silent = emptyList<String>()
    private fun finds(v: String = "9.0.0") { app.updates.fetch = { release(v) } }
    private fun updateRow() { on { it.open(SettingsPage(it, 5)); it.top!!.focus.at = "update" }; heard() }
    /** Work beside the screen that only goes on when the test says so. */
    private class Slow : CoroutineDispatcher() { val jobs = java.util.concurrent.ConcurrentLinkedQueue<Runnable>(); override fun dispatch(context: kotlin.coroutines.CoroutineContext, block: Runnable) { jobs += block } }
    private fun Slow.arrive() { for (i in 1..20) { while (true) (jobs.poll() ?: break).run(); settle(20); if (jobs.isEmpty()) return } }

    // ---- updates ----
    @Test fun aNewVersionFoundByItself() { open(); heard(); on { finds(); it.updates.check(false) }; assertEquals(news, app.note?.text); assertEquals(chime, heard()); assertEquals("9.0.0", app.s.toldVersion)
        settle(6000); assertNull(app.note); on { it.updates.check(false) }; assertNull("told once", app.note); assertEquals(silent, heard()) }
    @Test fun theAnswerToCheckForUpdates() { val slow = Slow(); open(slow); slow.arrive(); updateRow()
        on { finds("0.0.1") }; press(Btn.A); assertEquals("looking is no answer yet", listOf("Select"), heard()); slow.arrive(); assertEquals(FireUpdateAnswer.UpToDate, app.updates.state.answer); assertEquals("up to date", chime, heard())
        on { a -> a.updates.fetch = { throw IOException("no connection") } }; press(Btn.A); heard(); slow.arrive(); assertEquals(FireUpdateAnswer.Unreachable, app.updates.state.answer); assertEquals("no connection", chime, heard())
        on { finds() }; press(Btn.A); heard(); slow.arrive(); assertEquals("9.0.0", app.updates.state.available); assertEquals("found", chime, heard()); assertNull("the row says it, no message", app.note); assertNull(app.updates.untold) }
    @Test fun aLookByItselfThatFindsNothingIsSilent() { open(); heard(); on { finds("0.0.1"); it.updates.check(false) }; on { a -> a.updates.fetch = { throw IOException("no connection") }; a.updates.check(false) }; assertEquals(silent, heard()); assertNull(app.note) }
    @Test fun aDownload() { val slow = Slow(); open(slow); slow.arrive(); on { finds(); it.updates.check(true) }; slow.arrive(); updateRow()
        on { it.updates.download() }; assertNotNull(app.updates.state.download); assertEquals("it starts", silent, heard())
        press(Btn.A); assertTrue(app.note!!.text.startsWith("Still downloading")); assertEquals("only the press", listOf("Select"), heard())
        slow.arrive(); assertNull(app.updates.state.download); assertEquals("The download didn’t work. Try again", app.note!!.text); assertEquals("it didn't work", chime, heard()) }
    @Test fun aFinishedDownloadChimesOnce() { open(); heard(); on { it.updates.ready(File(pile.top, "Woodpile.apk")) }; assertTrue(pile.asked.toString(), "install Woodpile.apk" in pile.asked); assertEquals(chime, heard()) }
    @Test fun updateWithoutABackup() { open(); pile.out = true; on { it.refresh() }; heard(); on { it.updates.ready(File(pile.top, "Woodpile.apk")) }; assertEquals("Update without a backup?", (app.top as Question).title); assertEquals("the question opens by itself", chime, heard())
        press(Btn.DOWN, Btn.RIGHT); heard(); on { it.top!!.press("b:1") }; assertTrue("install Woodpile.apk" in pile.asked); assertEquals("not a second time", silent, heard()) }

    // ---- every other message ----
    @Test fun anEmberOrACoalInPlaceOfThePress() { open(); heard()
        on { a -> a.touch { a.say("Copied") } }; assertEquals("an ember", chime, heard()); on { a -> a.touch { a.say("It didn't work", false) } }; assertEquals("a coal", chime, heard())
        on { it.say("Copied") }; assertEquals("by itself", chime, heard()) }
    @Test fun withoutOneItIsSilentRightAfterAPress() { open(); on { it.withHearth() }; on { a -> a.change { it.copy(matchHearth = true) }; a.open(SettingsPage(a, 3)) }; heard()
        press(Btn.A); assertNull("A does nothing there", app.note); assertEquals(silent, heard()); on { a -> a.touch { a.top!!.press("theme:0") } }; assertEquals("Hearth sets this. See Settings, Hearth", app.note?.text); assertEquals("only the tap", listOf("Select"), heard())
        on { it.goHome(); it.showFolder(downloads) }; heard(); on { a -> a.touch { a.say("Mark something first", null) } }; assertEquals("only the press", listOf("Select"), heard()) }
    @Test fun withoutOneItChimesWhenItComesLater() { val slow = Slow(); open(slow); slow.arrive(); heard(); on { it.say("The last copy was not finished. Nothing was lost", null, true) }; assertEquals(chime, heard())
        on { a -> a.touch { a.work({ 1 }) { a.say("No old installers", null) } } }; assertEquals(listOf("Select"), heard()); slow.arrive(); assertEquals("No old installers", app.note?.text); assertEquals("after a search", chime, heard()) }
    @Test fun pressBAgainIsSilent() { open(); heard(); press(Btn.B); assertNotNull(app.closing); assertEquals(listOf("Back"), heard()) }

    // ---- a new version behind something ----
    private fun waitsFor(what: String, over: (App) -> Unit, done: (App) -> Unit) { on(over); heard(); on { finds(); it.updates.check(false) }; settle(6000); assertNull("$what: not yet", app.note); assertNull("$what: not told", app.s.toldVersion.ifEmpty { null }); assertFalse("$what: silent", "Notify" in heard())
        on(done); assertEquals("$what is over", news, app.note?.text); assertEquals(1, heard().count { it == "Notify" }); assertEquals("9.0.0", app.s.toldVersion); settle(6000); assertNull(app.note); assertEquals("once", silent, heard()) }
    @Test fun behindAWindow() { open(); waitsFor("a window", { it.show(AboutWindow(it)) }) { it.close(it.top!!) } }
    @Test fun behindAVideo() { open(); waitsFor("a video", { it.open(VideoScreen(it, film, StillVideo())) }) { it.close(it.top!!) } }
    @Test fun behindTheTour() { open(s = { it.copy(tourDone = false) }); assertTrue(app.top is Tour); waitsFor("the tour", {}) { it.press(Btn.START) } }
    @Test fun behindTheSetup() { open(s = { it.copy(setupDone = false, tourDone = true) }); assertTrue(app.screen is SetupScreen); waitsFor("the setup", {}) { a -> a.goHome(); a.change { it.copy(setupDone = true) } } }
    @Test fun behindAnotherMessage() { open(); on { it.say("Copied") }; on { finds(); it.updates.check(false) }; assertEquals("Copied", app.note?.text); assertEquals("", app.s.toldVersion); settle(3200); assertEquals(news, app.note?.text); assertEquals("9.0.0", app.s.toldVersion) }
    @Test fun aNewVersionWhileAway() { open(); waitsFor("away", { it.left() }) { it.arrived() } }

    // ---- while Woodpile isn't on the screen ----
    private fun copying(a: File, then: () -> Unit = {}) { open(Dispatchers.IO); on { it.showFolder(downloads) }; until("the folder") { (app.screen as FolderScreen).list.ready }; heard(); on { it.left(); it.copyOrMove(listOf(a), music, false); then() } }
    @Test fun aCopyFinishesWhileAway() { copying(File(downloads, "Notes.txt")); until("the copy") { app.running == null }; settle(6000); assertTrue(File(music, "Notes.txt").exists()); assertNull("it waits", app.note); assertEquals("no sound over a game", silent, heard())
        on { it.arrived() }; assertEquals("Copied Notes.txt to Music", app.note?.text); assertEquals(chime, heard()); settle(2000); assertNotNull("3 seconds from when it is seen", app.note); settle(1500); assertNull(app.note); on { it.left(); it.arrived() }; assertNull(app.note); assertEquals(silent, heard()) }
    @Test fun aCopyFailsWhileAway() { copying(File(downloads, "Not there.txt")); until("the copy") { app.running == null }; settle(6000); assertEquals(silent, heard()); assertTrue(app.overlays.single() is Troubles)
        on { it.arrived() }; assertTrue(app.top is Troubles); assertEquals(chime, heard()) }
    @Test fun aCopyAsksWhileAway() { val b = File(music, "Notes.txt").apply { writeText("old") }; File(downloads, "Notes.txt").writeText("new"); copying(File(downloads, "Notes.txt")); until("the question") { app.top is ClashQuestion }
        on { it.say("Something else happened") }; settle(6000); assertEquals(silent, heard()); assertTrue("it waits for its answer", app.top is ClashQuestion); assertNotNull(app.running); assertEquals("old", b.readText())
        on { it.arrived() }; assertTrue(app.top is ClashQuestion); assertEquals("Something else happened", app.note?.text); assertEquals("one chime for both", chime, heard()); press(Btn.A); until("the copy") { app.running == null }; assertEquals("old", b.readText()); assertEquals(1, music.listFiles()!!.count { it.name.startsWith("Notes (") }) }
    @Test fun onlyTheNewestMessageWaits() { open(); heard(); on { it.left(); it.say("First"); it.say("Second", false); it.say("Third", null) }; on { it.arrived() }; assertEquals("Third", app.note?.text); assertEquals(chime, heard()) }
    @Test fun nothingHappenedWhileAway() { open(); heard(); on { it.left(); it.arrived() }; assertNull(app.note); assertEquals(silent, heard()) }
}
