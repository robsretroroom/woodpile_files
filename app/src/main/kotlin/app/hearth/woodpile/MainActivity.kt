package app.hearth.woodpile

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.storage.StorageManager
import android.os.storage.StorageVolume
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import app.hearth.woodpile.firelight.FireController
import app.hearth.woodpile.firelight.FireMode
import app.hearth.woodpile.firelight.FireSounds
import app.hearth.woodpile.ui.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

/** The one window: turns keys, sticks and what Android says into Woodpile's own words. */
class MainActivity : ComponentActivity() {
    private lateinit var app: App
    private val device get() = (application as WoodpileApp).device
    private val h = Handler(Looper.getMainLooper())
    private val notes = registerForActivityResult(ActivityResultContracts.RequestPermission()) { app.back() }
    private val cards = object : StorageManager.StorageVolumeCallback() { override fun onStateChanged(v: StorageVolume) = app.refresh() }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        app = (application as WoodpileApp).app(); device.window = this; device.askNotes = { notes.launch(android.Manifest.permission.POST_NOTIFICATIONS) }
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).let { it.hide(WindowInsetsCompat.Type.systemBars()); it.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE }
        FireController.start(this); FireSounds.init(applicationContext)
        getSystemService(StorageManager::class.java).registerStorageVolumeCallback(mainExecutor, cards)
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) { override fun handleOnBackPressed() { if (app.splash) app.endSplash() else app.touch { app.sounds.back(); app.goBack(android = true) } } })
        if (app.stack.isEmpty()) { app.start(); Crash.take(application)?.let(app::crashed) }
        app.link.applySound()
        if (b == null) received(intent)
        setContent {
            Root(app)
            LaunchedEffect(Unit) { snapshotFlow { app.running }.collectLatest { r -> if (r != null) { delay(1500); JobService.start(this@MainActivity) } } }
            LaunchedEffect(Unit) { snapshotFlow { app.player.playing }.collectLatest { on -> while (on) { app.player.tick(); delay(500) } } }
            LaunchedEffect(Unit) { snapshotFlow { app.player.trouble }.collectLatest { t -> if (t != null) { app.say("Neither this device nor Woodpile can play $t", false, true); app.player.trouble = null } } }
            // Android's start screen follows the theme for the next start
            LaunchedEffect(Unit) { snapshotFlow { if (!app.following && app.s.theme == "Follow system") null else app.pal.mode }.collectLatest { m -> runCatching { splashScreen.setSplashScreenTheme(when (m) { null -> R.style.Theme_Woodpile_StartFollow; FireMode.Light -> R.style.Theme_Woodpile_StartLight; FireMode.Amoled -> R.style.Theme_Woodpile_StartAmoled; else -> R.style.Theme_Woodpile }) } } }
        }
    }
    public override fun onNewIntent(i: Intent) { super.onNewIntent(i); received(i) }
    private fun received(i: Intent?) { if (i?.action != Intent.ACTION_VIEW) { app.startedAlone(); return }; val u: Uri = i.data ?: return; val t = i.type
        app.work({ device.received(u, t) }) { f -> if (f == null) app.say("The file can’t be read", false) else app.openFor(f, if (Kind.of(f.name) == Kind.PICTURE) f.parentFile?.listFiles()?.filter { it.isFile && Kind.of(it.name) == Kind.PICTURE }?.sortedBy { it.name.lowercase() }.orEmpty() else listOf(f)) } }

    override fun onResume() { super.onResume(); app.stillAndroid = android.provider.Settings.Global.getFloat(contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f; app.link.ask(applicationContext); app.arrived(); app.back() }
    override fun onPause() { super.onPause(); let(); bKey = null; app.forgetB(); (app.screen as? VideoScreen)?.let { it.engine.pause(); it.keepPlace() } }
    override fun onStop() { super.onStop(); app.left(); if (!app.s.background && app.player.playing) app.player.toggle() }
    override fun onDestroy() { getSystemService(StorageManager::class.java).unregisterStorageVolumeCallback(cards); app.link.quiet(applicationContext); if (device.window === this) { device.window = null; device.askNotes = null }; super.onDestroy() }

    override fun dispatchTouchEvent(e: MotionEvent): Boolean { if (e.actionMasked == MotionEvent.ACTION_DOWN) app.touched = true
        // a tap anywhere takes the message for closing away. The gesture for "back" begins as a touch too, but Android cancels that: it is no tap
        return if (e.actionMasked == MotionEvent.ACTION_UP) app.other { super.dispatchTouchEvent(e) } else super.dispatchTouchEvent(e) }

    // ---- keys ----

    private var holding = false; private val held = Runnable { if (holding) { holding = false; app.hold() } }
    /** A text field of Android's has the keyboard: letters and arrows belong to it. */
    private val typing get() = app.top.let { it is NameQuestion && !it.page || it is SearchScreen && !it.page }

    override fun dispatchKeyEvent(e: KeyEvent): Boolean {
        FireController.onKey(e)
        val c = e.keyCode; val down = e.action == KeyEvent.ACTION_DOWN; val first = e.repeatCount == 0
        val learn = app.learning
        if (learn != null && (c == KeyEvent.KEYCODE_BUTTON_A || c == KeyEvent.KEYCODE_BUTTON_B)) { if (down && first) { app.touched = false; learn(c == KeyEvent.KEYCODE_BUTTON_B) }; return true }
        val pad = KeyEvent.isGamepadButton(c) || e.source and InputDevice.SOURCE_GAMEPAD == InputDevice.SOURCE_GAMEPAD
        if (typing && !pad) return super.dispatchKeyEvent(e)
        val flip = app.letters.confirmIsB
        if (!down && c == bKey) { bKey = null; app.bUp(e.isCanceled); return true }
        val b = when (c) {
            KeyEvent.KEYCODE_BUTTON_A -> if (flip) Btn.B else Btn.A; KeyEvent.KEYCODE_BUTTON_B -> if (flip) Btn.A else Btn.B
            KeyEvent.KEYCODE_BUTTON_X -> if (flip) Btn.Y else Btn.X; KeyEvent.KEYCODE_BUTTON_Y -> if (flip) Btn.X else Btn.Y
            KeyEvent.KEYCODE_BUTTON_L1 -> Btn.L1; KeyEvent.KEYCODE_BUTTON_R1 -> Btn.R1; KeyEvent.KEYCODE_BUTTON_L2 -> Btn.L2; KeyEvent.KEYCODE_BUTTON_R2 -> Btn.R2
            KeyEvent.KEYCODE_BUTTON_THUMBL -> Btn.L3; KeyEvent.KEYCODE_BUTTON_THUMBR -> Btn.R3; KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_MENU -> Btn.START; KeyEvent.KEYCODE_BUTTON_SELECT -> Btn.SELECT
            KeyEvent.KEYCODE_DPAD_UP -> Btn.UP; KeyEvent.KEYCODE_DPAD_DOWN -> Btn.DOWN; KeyEvent.KEYCODE_DPAD_LEFT -> Btn.LEFT; KeyEvent.KEYCODE_DPAD_RIGHT -> Btn.RIGHT
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> Btn.A; KeyEvent.KEYCODE_ESCAPE -> Btn.B
            else -> null
        }
        // a real keyboard types into Woodpile's own fields too
        if (!pad && down) { val t = when (c) { KeyEvent.KEYCODE_DEL -> "\b"; KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> "\n"; else -> e.unicodeChar.takeIf { it >= 32 }?.let { String(Character.toChars(it)) } }
            if (t != null) when (val l = app.top) { is NameQuestion -> { l.typed(t); return true }; is SearchScreen -> if (l.typed(t)) return true; else -> {} } }
        if (b == null) return super.dispatchKeyEvent(e)
        if (down && first && bKey != null && b != Btn.B) { bKey = null; app.forgetB() }
        when {
            b == Btn.B -> if (down && first) { let(); bKey = c; app.bDown() }
            b == Btn.A -> if (down) { if (first) { app.touched = false; if (app.canHold()) { holding = true; h.postDelayed(held, 450) } else app.press(b) } } else if (holding) { let(); app.press(b) }
            b.isDir -> if (down) { let(); app.press(b, !first) }
            down && first -> { let(); if (b != Btn.L2 && b != Btn.R2 || !pulled) app.press(b) }
        }
        return true
    }
    /** The button that went down as B here. */
    private var bKey: Int? = null
    private fun let() { holding = false; h.removeCallbacks(held) }

    // the sticks and the arrows of controllers that send them as a stick; L2 and R2 as triggers
    private var way: Btn? = null; private var pulled = false
    private val again = object : Runnable { override fun run() { val w = way ?: return; app.press(w, true); h.postDelayed(this, 95) } }
    override fun dispatchGenericMotionEvent(e: MotionEvent): Boolean {
        if (e.source and InputDevice.SOURCE_JOYSTICK != InputDevice.SOURCE_JOYSTICK || e.action != MotionEvent.ACTION_MOVE) return super.dispatchGenericMotionEvent(e)
        fun a(x: Int) = e.getAxisValue(x)
        val hx = a(MotionEvent.AXIS_HAT_X); val hy = a(MotionEvent.AXIS_HAT_Y); val x = if (hx != 0f || hy != 0f) hx else a(MotionEvent.AXIS_X); val y = if (hx != 0f || hy != 0f) hy else a(MotionEvent.AXIS_Y)
        val far = maxOf(kotlin.math.abs(x), kotlin.math.abs(y)); val on = far > if (way == null) 0.6f else 0.4f
        val w = if (!on) null else if (kotlin.math.abs(x) > kotlin.math.abs(y)) (if (x < 0) Btn.LEFT else Btn.RIGHT) else if (y < 0) Btn.UP else Btn.DOWN
        if (w != way) { way = w; h.removeCallbacks(again); if (w != null) { let(); FireControllerSeen(e); app.press(w); h.postDelayed(again, 400) } }
        val l = maxOf(a(MotionEvent.AXIS_LTRIGGER), a(MotionEvent.AXIS_BRAKE)); val r = maxOf(a(MotionEvent.AXIS_RTRIGGER), a(MotionEvent.AXIS_GAS)); val p = maxOf(l, r) > if (pulled) 0.3f else 0.6f
        if (p != pulled) { pulled = p; if (p) app.press(if (l >= r) Btn.L2 else Btn.R2) }
        return true
    }
    /** A stick tells the kit too that a controller is in use. */
    private fun FireControllerSeen(e: MotionEvent) = FireController.onKey(KeyEvent(e.eventTime, e.eventTime, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BUTTON_THUMBL, 0, 0, e.deviceId, 0, 0, InputDevice.SOURCE_GAMEPAD))
}
