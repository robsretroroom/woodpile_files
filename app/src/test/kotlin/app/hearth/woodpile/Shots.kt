package app.hearth.woodpile

import android.content.ComponentName
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import app.hearth.woodpile.firelight.FireStill
import app.hearth.woodpile.firelight.FireTestStill
import app.hearth.woodpile.ui.App
import app.hearth.woodpile.ui.Btn
import app.hearth.woodpile.ui.LocalClock
import app.hearth.woodpile.ui.Root
import coil.Coil
import coil.ImageLoader
import coil.decode.DataSource
import coil.fetch.DrawableResult
import coil.fetch.Fetcher
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.rules.TestWatcher
import org.junit.runner.Description
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.Duration

const val WIDE = "w1280dp-h720dp-land-mdpi"      // a handheld, 16:9
const val FULL = "w960dp-h540dp-land-xhdpi"      // 1920 x 1080
const val SQUARE = "w960dp-h720dp-land-mdpi"     // a handheld, 4:3
const val PHONE = "w412dp-h916dp-port-hdpi"      // a phone, held upright
const val SIDE = "w916dp-h412dp-land-hdpi"       // the same, held sideways
const val EVEN = "w720dp-h720dp-mdpi"              // a handheld, 1:1
const val SMALL = "w640dp-h360dp-land-hdpi"      // the smallest screen that shows the panel in the settings

/** The real app on a device that isn't there. What it shows is drawn as a picture into build/screens. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = WIDE, application = android.app.Application::class)
abstract class Shots {
    @get:Rule(order = -1) val quick = QuickClock()
    @get:Rule(order = -1) val fresh = FreshFrames()
    @get:Rule(order = 0) val register = object : TestWatcher() { override fun starting(d: Description) { val a = RuntimeEnvironment.getApplication(); shadowOf(a.packageManager).addActivityIfNotPresent(ComponentName(a, ComponentActivity::class.java)) } }
    @get:Rule(order = 1) val rule = createComposeRule()
    lateinit var pile: Pile; lateinit var app: App

    /** Menus are solid in the pictures, or they would depend on when they are taken. ShotsGlassTest shows the glass. */
    @Before fun solid() { FireStill.test = FireTestStill(null) }
    @After fun real() { FireStill.test = null }
    @Before fun images() { pile = Pile().fill()
        Coil.setImageLoader(ImageLoader.Builder(RuntimeEnvironment.getApplication()).dispatcher(Dispatchers.Unconfined).interceptorDispatcher(Dispatchers.Unconfined).allowHardware(false).crossfade(false).components {
            // no video decoder here: a drawn picture stands for the frame
            add(Fetcher.Factory<File> { f, o, _ -> if (Kind.of(f.name) == Kind.VIDEO) Fetcher { DrawableResult(android.graphics.drawable.BitmapDrawable(o.context.resources, scene(f.name.length, 480, 270)), false, DataSource.DISK) } else null })
        }.build()) }
    @After fun away() = pile.gone()

    fun open(io: CoroutineDispatcher = Dispatchers.Unconfined, s: (Settings) -> Settings = { it }, splash: Float? = null, before: (App) -> Unit = {}) {
        app = pile.app(io, s = s); before(app); app.start()
        rule.setContent { CompositionLocalProvider(LocalClock provides ("16:48" to 82)) { Root(app, splash) } }; settle()
    }
    fun settle(ms: Long = 300) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms)); rule.mainClock.advanceTimeBy(ms); rule.waitForIdle() }
    fun on(f: (App) -> Unit) { rule.runOnUiThread { f(app) }; settle() }
    fun press(vararg b: Btn) { b.forEach { x -> rule.runOnUiThread { app.press(x) }; settle(60) } }
    /** Something else is still working: wait until it is done. */
    fun until(what: String, f: () -> Boolean) { for (i in 1..400) { settle(20); if (f()) return; Thread.sleep(15) }; throw AssertionError("still waiting: $what") }
    fun shot(name: String) { settle(); rule.onRoot().captureRoboImage("build/screens/$name.png") }
    val at get() = app.top!!.focus.at
}
