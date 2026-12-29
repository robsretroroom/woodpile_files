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
    private fun key(c: Int) { ins.sendKeyDownUpSync(c); ins.waitForIdleSync(); Thread.sleep(250) }

    @Test fun fromTheSetupToACopy() {
        val dir = File(android.os.Environment.getExternalStorageDirectory(), "Download/Woodpile app test"); dir.deleteRecursively(); val to = File(dir, "To").apply { mkdirs() }; val f = File(dir, "Notes.txt").apply { writeText("ä 🔥") }
        ActivityScenario.launch(MainActivity::class.java).use {
            var held: MainActivity? = null; it.onActivity { w -> held = w }
            until("the setup") { app.screen is SetupScreen }; assertTrue("access is allowed", main { app.grants.files })
            main { app.change { it.copy(setupStep = 4, animations = false) }; app.goHome(); app.stack.removeAll { it is SetupScreen }; app.change { it.copy(setupDone = true, tourDone = true) }; app.firstPins(); app.showFolder(dir) }
            until("the window") { DeviceTest.shell("dumpsys window").let { w -> Regex("mCurrentFocus=.*MainActivity").containsMatchIn(w) } }
            until("the folder") { (app.screen as? FolderScreen)?.list?.entries?.size == 2 }
            // down to the file, X, "Copy" is the third after "Open with": the menu, then the two sides
            // after a touch Android keeps the first press of the arrows for itself, to leave its touch mode
            ins.setInTouchMode(false); until("the first entry") { app.top!!.focus.at == "f:0" }; 
            val act = held!!; val wf = act.hasWindowFocus(); val touch = act.window.decorView.isInTouchMode; app.touched = true; val sp = app.splash; val ch = app.changes
            val trail = java.util.Collections.synchronizedList(ArrayList<String>()); val look = Thread { val t0 = System.nanoTime(); var was = ""; while (System.nanoTime() - t0 < 1_500_000_000L) { val n = app.top?.focus?.at + "/touched=" + app.touched + "/" + app.changes + "/focus=" + act.hasWindowFocus(); if (n != was) { trail += "${(System.nanoTime() - t0) / 1_000_000}ms $n"; was = n }; Thread.sleep(2) } }; look.start()
            key(KeyEvent.KEYCODE_DPAD_DOWN); look.join()
            assertEquals("DIAGNOSIS windowFocus=$wf touchMode=$touch splash=$sp changes=$ch trail=$trail", "Notes.txt", main { (app.screen as FolderScreen).entry()?.name }); key(KeyEvent.KEYCODE_BUTTON_X); until("the menu") { app.top is OptionsMenu }; key(KeyEvent.KEYCODE_DPAD_DOWN); key(KeyEvent.KEYCODE_BUTTON_A); until("the two sides") { app.top is TwoSides }
            main { app.close(app.top!!); app.copyOrMove(listOf(f), to, false) }; until("the copy") { app.running == null && app.overlays.isEmpty() && File(to, "Notes.txt").exists() }
            assertEquals("ä 🔥", File(to, "Notes.txt").readText()); assertEquals("Copied Notes.txt to To", main { app.note?.text })
            // a long one gets its notification and goes on while Woodpile is away
            main { app.run("Copying", 3, null, { _, _, rep -> repeat(40) { rep(Progress(1, 3, it * 10L, 400, "x")); Thread.sleep(100) }; Outcome(3, 0, emptyList(), false) }) {} }; Thread.sleep(2500)
            assertTrue("the service runs", DeviceTest.shell("dumpsys activity services ${ins.targetContext.packageName}").contains("JobService")); it.moveToState(androidx.lifecycle.Lifecycle.State.CREATED); until("the long job") { app.running == null }; it.moveToState(androidx.lifecycle.Lifecycle.State.RESUMED); until("the window is back") { app.overlays.isEmpty() }
            main { app.askTrash(listOf(f)) }; until("the question") { app.top is Question }; key(KeyEvent.KEYCODE_DPAD_RIGHT); key(KeyEvent.KEYCODE_BUTTON_A); until("the trash") { !f.exists() && app.running == null }
            key(KeyEvent.KEYCODE_BUTTON_START); until("the Start menu") { app.top is StartMenu }; key(KeyEvent.KEYCODE_BUTTON_B); until("back") { app.top is FolderScreen }
        }
        dir.deleteRecursively()
    }
}
