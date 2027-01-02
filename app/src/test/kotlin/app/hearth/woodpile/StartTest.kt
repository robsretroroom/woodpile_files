package app.hearth.woodpile

import android.content.Intent
import android.net.Uri
import android.os.Looper
import android.view.InputDevice
import android.view.KeyEvent
import app.hearth.woodpile.ui.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Duration

/** The real window with everything around it: it opens, takes the buttons of a controller, and survives being closed and opened again. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = WIDE, application = WoodpileApp::class)
class StartTest {
    @get:Rule(order = -1) val quick = QuickClock()
    @get:Rule(order = -1) val fresh = FreshFrames()
    /** Every test begins with an app of its own. */
    @get:Rule(order = -1) val clean = object : org.junit.rules.ExternalResource() { override fun before() { WoodpileApp::class.java.getDeclaredField("app").apply { isAccessible = true }.set(null, null) } }
    @get:Rule(order = 0) val rule = createAndroidComposeRule<MainActivity>()
    private val app get() = WoodpileApp.app!!; private val at get() = app.top!!.focus.at
    private fun idle() { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(200)); rule.mainClock.advanceTimeBy(200); rule.waitForIdle() }
    private fun key(c: Int) { rule.runOnUiThread { for (a in listOf(KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP)) rule.activity.dispatchKeyEvent(KeyEvent(0, 0, a, c, 0, 0, 3, 0, 0, InputDevice.SOURCE_GAMEPAD)) }; idle() }
    @Test fun itOpensTakesButtonsAndComesBack() {
        idle(); val s = app.screen as SetupScreen; assertEquals(SetupScreen.Step.WELCOME, s.step)
        rule.runOnUiThread { app.show(LearnWindow(app)) }; key(KeyEvent.KEYCODE_BUTTON_B); assertTrue("the learned button confirms", app.s.confirmIsB); assertTrue(app.top is Choose); key(KeyEvent.KEYCODE_BUTTON_B); assertTrue(app.overlays.isEmpty())
        s.focus.at = "next"; key(KeyEvent.KEYCODE_BUTTON_B); assertEquals("B goes on now", SetupScreen.Step.FILES, s.step); key(KeyEvent.KEYCODE_BUTTON_A); assertEquals("and A goes back", SetupScreen.Step.WELCOME, s.step)
        rule.runOnUiThread { app.change { it.copy(setupDone = true) }; app.goHome(); app.stack.removeAll { it is SetupScreen } }; idle()
        // without access to the files the start says so; from there the arrows lead to the settings
        assertEquals("allow", at); key(KeyEvent.KEYCODE_DPAD_LEFT); assertEquals("set", at); key(KeyEvent.KEYCODE_BUTTON_B); assertTrue(app.top is SettingsHome)
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }; idle(); assertTrue(app.top is HomeScreen)
        val was = app; rule.activityRule.scenario.recreate(); idle(); assertSame("it goes on where it was", was, app); assertTrue(app.top is HomeScreen)
        // another app hands over something that is not there
        rule.activityRule.scenario.onActivity { it.onNewIntent(Intent(Intent.ACTION_VIEW).setDataAndType(Uri.parse("content://nobody/1"), "image/png")) }
        for (i in 1..100) { idle(); if (app.note != null) break; Thread.sleep(20) }; assertNotNull("it says so instead of falling over", app.note)
    }
    /** Android's back as it really comes: the key pressed and released, through the window. */
    private fun back() { rule.runOnUiThread { for (a in listOf(KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP)) rule.activity.dispatchKeyEvent(KeyEvent(0, 0, a, KeyEvent.KEYCODE_BACK, 0)) }; idle() }
    private fun finger(vararg what: Int) { rule.runOnUiThread { val t = android.os.SystemClock.uptimeMillis(); for (a in what) android.view.MotionEvent.obtain(t, t, a, 300f, 200f, 0).let { rule.activity.dispatchTouchEvent(it); it.recycle() } }; idle() }
    @Test fun androidsBackAsksBeforeItCloses() { idle(); val down = android.view.MotionEvent.ACTION_DOWN
        // the setup's first step
        back(); assertEquals(false, app.closing?.letter); assertFalse(rule.activity.isFinishing)
        // the gesture begins as a touch that Android takes away again: the message stays for the second one
        finger(down, android.view.MotionEvent.ACTION_CANCEL); assertNotNull(app.closing); finger(down, android.view.MotionEvent.ACTION_UP); assertNull("a tap takes it away", app.closing)
        rule.runOnUiThread { app.change { it.copy(setupDone = true, tourDone = true, confirmIsB = false, confirmLetter = "") }; app.goHome(); app.stack.removeAll { it is SetupScreen } }; idle()
        key(KeyEvent.KEYCODE_BUTTON_B); assertEquals(true, app.closing?.letter); back(); assertNull("the second press leaves", app.closing); assertFalse("and never ends anything", rule.activity.isFinishing); back(); assertNotNull(app.closing); key(KeyEvent.KEYCODE_BUTTON_B); assertNull(app.closing); assertFalse(rule.activity.isFinishing)
        rule.runOnUiThread { app.open(SettingsHome(app)) }; back(); assertTrue(app.top is HomeScreen); assertNull(app.closing) }
    /** The real button: Woodpile leaves when it is let go, and only when it went down here. */
    @Test fun bLeavesWhenItIsLetGo() { idle(); rule.runOnUiThread { app.change { it.copy(setupDone = true, tourDone = true, confirmIsB = false, confirmLetter = "") }; app.goHome(); app.stack.removeAll { it is SetupScreen } }; idle()
        fun b(a: Int, flags: Int = 0, again: Int = 0) { rule.runOnUiThread { rule.activity.dispatchKeyEvent(KeyEvent(0, 0, a, KeyEvent.KEYCODE_BUTTON_B, again, 0, 3, 0, flags, InputDevice.SOURCE_GAMEPAD)) }; idle() }
        val down = KeyEvent.ACTION_DOWN; val up = KeyEvent.ACTION_UP
        b(up); assertNull("it went down in another app", app.closing); b(down, again = 3); b(up); assertNull("held since another app", app.closing)
        b(down); b(up); assertNotNull(app.closing); b(down); assertTrue("it waits", app.goes); b(up); assertFalse(app.goes); assertNull(app.closing)
        b(down); b(up); b(down); assertTrue(app.goes); b(up, KeyEvent.FLAG_CANCELED); assertFalse(app.goes)
        b(down); b(up); b(down); key(KeyEvent.KEYCODE_DPAD_DOWN); assertFalse("another button was pressed meanwhile", app.goes); b(up)
        b(down); b(up); b(down); assertTrue(app.goes); rule.activityRule.scenario.moveToState(androidx.lifecycle.Lifecycle.State.STARTED); assertFalse("forgotten in the background", app.goes); rule.activityRule.scenario.moveToState(androidx.lifecycle.Lifecycle.State.RESUMED); idle(); b(up); assertFalse(app.goes); assertFalse(rule.activity.isFinishing) }
}
