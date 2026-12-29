package app.hearth.woodpile

import android.content.Intent
import android.net.Uri
import android.os.Looper
import android.view.InputDevice
import android.view.KeyEvent
import app.hearth.woodpile.ui.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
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
    private fun idle() = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(120))
    private fun MainActivity.key(c: Int, held: Long = 0) { dispatchKeyEvent(KeyEvent(0, 0, KeyEvent.ACTION_DOWN, c, 0, 0, 3, 0, 0, InputDevice.SOURCE_GAMEPAD)); if (held > 0) shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(held)); dispatchKeyEvent(KeyEvent(0, 0, KeyEvent.ACTION_UP, c, 0, 0, 3, 0, 0, InputDevice.SOURCE_GAMEPAD)); idle() }
    @Test fun itOpensTakesButtonsAndComesBack() {
        val c = Robolectric.buildActivity(MainActivity::class.java).setup(); val w = c.get(); idle(); val app = WoodpileApp.app!!
        val s = app.screen as SetupScreen; assertEquals(SetupScreen.Step.WELCOME, s.step)
        app.show(LearnWindow(app)); w.key(KeyEvent.KEYCODE_BUTTON_B); assertTrue("the learned button confirms", app.s.confirmIsB); assertTrue(app.top is Choose); w.key(KeyEvent.KEYCODE_BUTTON_B); assertTrue(app.overlays.isEmpty())
        s.focus.at = "next"; w.key(KeyEvent.KEYCODE_BUTTON_B); assertEquals("B goes on now", SetupScreen.Step.FILES, s.step); w.key(KeyEvent.KEYCODE_BUTTON_A); assertEquals("and A goes back", SetupScreen.Step.WELCOME, s.step)
        app.change { it.copy(setupDone = true) }; app.goHome(); app.stack.removeAll { it is SetupScreen }; idle()
        // without access to the files the start says so; from there the arrows lead to the settings
        assertEquals("allow", app.top!!.focus.at); w.key(KeyEvent.KEYCODE_DPAD_LEFT); assertEquals("set", app.top!!.focus.at); w.key(KeyEvent.KEYCODE_BUTTON_B); assertTrue(app.top is SettingsHome)
        w.onBackPressedDispatcher.onBackPressed(); idle(); assertTrue(app.top is HomeScreen)
        c.pause().stop().destroy(); val again = Robolectric.buildActivity(MainActivity::class.java).setup(); idle(); assertSame("it goes on where it was", app, WoodpileApp.app); assertTrue(app.top is HomeScreen)
        // another app hands over something that is not there
        again.newIntent(Intent(Intent.ACTION_VIEW).setDataAndType(Uri.parse("content://nobody/1"), "image/png")); for (i in 1..100) { idle(); if (app.note != null) break; Thread.sleep(20) }; assertNotNull("it says so instead of falling over", app.note); again.pause().stop().destroy()
    }
}
