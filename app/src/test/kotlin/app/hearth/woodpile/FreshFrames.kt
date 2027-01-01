package app.hearth.woodpile

import android.view.Choreographer
import org.junit.rules.ExternalResource
import org.robolectric.util.ReflectionHelpers

/**
 * Robolectric 4.13 sets its clock back for every test, but not when Android drew its last frame: that stays with the thread. So after a
 * long test every frame of the next one seems too early and is asked for again, one millisecond further each time, for up to
 * 20 seconds. Before a test this takes the old time away. Nothing of it is in the app.
 */
class FreshFrames : ExternalResource() {
    override fun before() { ReflectionHelpers.setField(Choreographer.getInstance(), "mLastFrameTimeNanos", 0L) }
}
