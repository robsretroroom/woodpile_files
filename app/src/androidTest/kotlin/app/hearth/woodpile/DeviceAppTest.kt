package app.hearth.woodpile

import android.view.KeyEvent
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.hearth.woodpile.files.Outcome
import app.hearth.woodpile.files.Progress
import app.hearth.woodpile.ui.*
import org.junit.Assert.*
import org.junit.BeforeClass
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** The real app on a real Android: from the setup to a copy, with the buttons a controller sends. */
@RunWith(AndroidJUnit4::class)
class DeviceAppTest {
    companion object { @JvmStatic @BeforeClass fun allow() = DeviceTest.allow() }
    /** A test that hangs fails, and says where it stood. */
    @get:org.junit.Rule val timeout: org.junit.rules.Timeout = org.junit.rules.Timeout.builder().withTimeout(200, java.util.concurrent.TimeUnit.SECONDS).withLookingForStuckThread(true).build()
    private val ins = InstrumentationRegistry.getInstrumentation(); private val app get() = WoodpileApp.app!!
    private fun <T> main(f: () -> T): T { if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) return f(); var x: Result<T>? = null; ins.runOnMainSync { x = runCatching(f) }; return x!!.getOrThrow() }
    private fun until(what: String, s: Int = 20, f: () -> Boolean) { for (i in 1..s * 10) { if (main(f)) return; Thread.sleep(100) }; throw AssertionError("still waiting: $what. On top: ${main { app.top?.let { it::class.simpleName + ":" + it.focus.at } }}, ${main { app.note }}") }
    private var window: MainActivity? = null
    /** One press, as a person does it: when Woodpile's window has the focus. It has to arrive; what isn't in front gets no presses from Android. */
    private fun key(c: Int) { val w = window!!; val had = w.hasWindowFocus(); for (i in 1..200) { if (w.hasWindowFocus()) break; Thread.sleep(50) }
        val before = "focus at first $had, now ${w.hasWindowFocus()}, touch mode ${w.window.decorView.isInTouchMode}, view ${w.currentFocus?.javaClass?.simpleName}"; if (!had) android.util.Log.i("TestRunner", "PRESS waited for the window: $before")
        app.touched = true; ins.sendKeyDownUpSync(c); ins.waitForIdleSync(); Thread.sleep(250); assertFalse("the press ${KeyEvent.keyCodeToString(c)} never arrived: $before", app.touched) }

    private fun back() { val w = window!!; for (i in 1..200) { if (w.hasWindowFocus()) break; Thread.sleep(50) }; ins.sendKeyDownUpSync(KeyEvent.KEYCODE_BACK); ins.waitForIdleSync() }
    private var left: Outcome? = null

    @Test fun fromTheSetupToACopy() {
        val dir = File(android.os.Environment.getExternalStorageDirectory(), "Download/Woodpile app test"); dir.deleteRecursively(); val to = File(dir, "To").apply { mkdirs() }; val f = File(dir, "Notes.txt").apply { writeText("ä 🔥") }
        ActivityScenario.launch(MainActivity::class.java).use {
            it.onActivity { w -> window = w }
            until("the setup") { app.screen is SetupScreen }; assertTrue("access is allowed", main { app.grants.files })
            main { app.change { it.copy(setupStep = 4, animations = false) }; app.goHome(); app.stack.removeAll { it is SetupScreen }; app.change { it.copy(setupDone = true, tourDone = true) }; app.firstPins(); app.showFolder(dir) }
            until("the window") { DeviceTest.shell("dumpsys window").let { w -> Regex("mCurrentFocus=.*MainActivity").containsMatchIn(w) } }
            // the setup's last line, and every bar, stand at the bottom of the screen: Android's own bar has to be away
            until("Android's bars are away") { androidx.core.view.ViewCompat.getRootWindowInsets(window!!.window.decorView)?.isVisible(androidx.core.view.WindowInsetsCompat.Type.systemBars()) == false }
            until("the folder") { (app.screen as? FolderScreen)?.list?.entries?.size == 2 }
            // down to the file, X, "Copy" is the third after "Open with": the menu, then the two sides
            until("the first entry") { app.top!!.focus.at == "f:0" };  key(KeyEvent.KEYCODE_DPAD_DOWN); assertEquals("Notes.txt", main { (app.screen as FolderScreen).entry()?.name }); key(KeyEvent.KEYCODE_BUTTON_X); until("the menu") { app.top is OptionsMenu }; key(KeyEvent.KEYCODE_DPAD_DOWN); key(KeyEvent.KEYCODE_BUTTON_A); until("the two sides") { app.top is TwoSides }
            main { app.close(app.top!!); app.copyOrMove(listOf(f), to, false) }; until("the copy") { app.running == null && app.overlays.isEmpty() && File(to, "Notes.txt").exists() }
            assertEquals("ä 🔥", File(to, "Notes.txt").readText()); assertEquals("Copied Notes.txt to To", main { app.note?.text })
            // a long one gets its notification and goes on while Woodpile is away
            main { app.run("Copying", 3, null, { _, _, rep -> repeat(40) { rep(Progress(1, 3, it * 10L, 400, "x")); Thread.sleep(100) }; Outcome(3, 0, emptyList(), false) }) {} }; Thread.sleep(2500)
            assertTrue("the service runs", DeviceTest.shell("dumpsys activity services ${ins.targetContext.packageName}").contains("JobService")); it.moveToState(androidx.lifecycle.Lifecycle.State.CREATED); until("the long job") { app.running == null }; it.moveToState(androidx.lifecycle.Lifecycle.State.RESUMED); until("the window is back") { app.overlays.isEmpty() }
            main { app.askTrash(listOf(f)) }; until("the question, with its buttons") { (app.top as? Question)?.focus?.places?.containsKey("b:1") == true }; key(KeyEvent.KEYCODE_DPAD_RIGHT); assertEquals("b:1", main { app.top!!.focus.at }); key(KeyEvent.KEYCODE_BUTTON_A); until("the trash") { !f.exists() && app.running == null }
            key(KeyEvent.KEYCODE_BUTTON_START); until("the Start menu") { app.top is StartMenu }; key(KeyEvent.KEYCODE_BUTTON_B); until("back") { app.top is FolderScreen }
            // Android's back, pressed and released, asks before it closes; then it only leaves, and what is being copied goes on to its end
            main { app.goHome(); app.run("Copying", 1, null, { st, _, rep -> repeat(60) { st.check(); rep(Progress(0, 1, it * 10L, 600, "x")); Thread.sleep(100) }; Outcome(1, 0, emptyList(), false) }, quiet = true) { o -> left = o } }; val w = window!!
            back(); assertNotNull("it asks first", main { app.closing }); assertFalse(main { w.isFinishing }); back(); until("Woodpile is away") { !w.hasWindowFocus() && w.lifecycle.currentState == androidx.lifecycle.Lifecycle.State.CREATED }
            assertFalse("left, not ended", main { w.isFinishing || w.isDestroyed }); assertNotNull("it still runs", main { app.running }); until("the copy, while Woodpile is away") { app.running == null }; assertEquals("to its end", 1, main { left?.done }); assertFalse(main { left!!.stopped })
        }
        dir.deleteRecursively()
    }
}
