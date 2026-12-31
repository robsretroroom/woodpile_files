package app.hearth.woodpile

import android.graphics.Insets
import android.graphics.Rect
import android.view.DisplayCutout
import android.view.WindowInsets
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import app.hearth.woodpile.ui.*
import org.junit.Assert.*
import org.junit.Test
import org.robolectric.annotation.Config
import org.robolectric.util.ReflectionHelpers
import java.io.File

/** A phone held upright with a camera in its display, reported by Android as a cutout: its room is left once, by the strip, and windows keep clear of it. */
@Config(qualifiers = PHONE)
class ShotsCameraTest : Shots() {
    private val high = 60
    private val u get() = org.robolectric.RuntimeEnvironment.getApplication().resources.displayMetrics.let { unit(it.widthPixels.toFloat(), it.heightPixels.toFloat(), it.density) }
    /** What Android tells every view of such a phone. */
    private fun camera() { rule.runOnUiThread { val v = ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED).single().window.decorView; val mid = v.width / 2
        val i = WindowInsets.Builder().setInsets(WindowInsets.Type.displayCutout(), Insets.of(0, high, 0, 0)).setDisplayCutout(DisplayCutout(Insets.of(0, high, 0, 0), null, Rect(mid - 20, 12, mid + 20, 52).apply { top = 0 }, null, null)).build()
        ReflectionHelpers.setField(ReflectionHelpers.callInstanceMethod<Any>(v, "getViewRootImpl"), "mLastWindowInsets", i); v.findViewById<android.view.ViewGroup>(android.R.id.content).getChildAt(0).dispatchApplyWindowInsets(i) }; settle() }
    private fun top(t: String) = rule.onNodeWithText(t, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
    private fun page() { open(s = { it.copy(controller = 0) }); on { it.showFolder(File(pile.card.root, "Download")) }; val before = app.top!!.focus.places["back"]!!.center.y; assertEquals("without a camera: 24, then half the header", (24 + 28) * u, before, 2f); camera() }
    @Test fun thePage() { page(); assertEquals("the header follows directly", high + 28 * u, app.top!!.focus.places["back"]!!.center.y, 2f); assertEquals("28 from the side", 28 * u, top("16:48").left, 2f); assertEquals("in the middle of the strip", high / 2f, top("16:48").center.y, 2f)
        assertEquals("28 from the other side", rule.onRoot().fetchSemanticsNode().boundsInRoot.right - 28 * u, top("82%").right, 2f); shot("camera_folder_phone") }
    @Test fun aWindow() { page(); on { it.show(OptionsMenu(it, listOf(File(pile.card.root, "Download/Super Metroid.zip")), null)) }; app.top!!.focus.places.forEach { (id, r) -> assertTrue("$id is clear of the camera: $r", r.top >= high) }; shot("camera_window_phone") }
    /** One that takes all the room there is begins below the camera too. */
    @Test fun aTallWindow() { page(); on { it.show(Choose(it, "A tall window", List(40) { n -> "Entry $n" }, 0) {}) }; val t = top("A tall window").top; assertTrue("clear of the camera: $t", t >= high); assertTrue("it does use the room: $t", t < high + 60 * u) }
}
