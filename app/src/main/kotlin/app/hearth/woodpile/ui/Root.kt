package app.hearth.woodpile.ui

import android.content.res.Configuration
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import app.hearth.woodpile.R
import app.hearth.woodpile.firelight.*

/** The same numbers as Hearth's ScaleSpec: one unit is a fixed share of the screen's short side, so everything looks equally big in every app. */
object Scale { const val SHORT = 420f; const val FACTOR = 0.9f; const val MIN = 0.9f; const val MAX = 1.7f; const val NARROW = 640f; const val UPRIGHT = 1.1f }

/** How many pixels one unit has on a screen of [w] by [h] pixels. */
fun unit(w: Float, h: Float, density: Float) = density * (minOf(w, h) / density / Scale.SHORT).coerceIn(Scale.MIN, Scale.MAX) * Scale.FACTOR

val Serif = FontFamily(Font(R.font.fraunces_medium, FontWeight.Medium), Font(R.font.fraunces_semibold, FontWeight.SemiBold))

/** What scrolls to the item with the focus leaves the same room around it as the kit's lists. */
@OptIn(ExperimentalFoundationApi::class)
private class Air(private val air: Float) : BringIntoViewSpec { override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float) = fireAirScroll(offset, size, containerSize, air) }

/** Everything on the screen: the page, what lies over it, the message at the bottom, and the splash. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Root(app: App, splashAt: Float? = null) = BoxWithConstraints(Modifier.fillMaxSize()) {
    val base = LocalDensity.current; val w = constraints.maxWidth.toFloat(); val h = constraints.maxHeight.toFloat()
    val per = unit(w, h, base.density)
    val uw = w / per; val uh = h / per
    app.narrow = uw < Scale.NARROW; app.upright = uh > uw * Scale.UPRIGHT; app.licencesNarrow = uw < FIRE_LICENCES_WIDE.value; DpSize(uw.dp, uh.dp).let { if (app.size != it) app.size = it }
    val conf = LocalConfiguration.current; val scaled = remember(conf, uw, uh) { Configuration(conf).apply { screenWidthDp = uw.toInt(); screenHeightDp = uh.toInt() } }
    app.systemDark = conf.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
    CompositionLocalProvider(LocalDensity provides Density(per, 1f), LocalConfiguration provides scaled, LocalFireBand provides false, LocalFireSeeThrough provides app.seeThrough, LocalFireSerif provides Serif, LocalApp provides app, LocalFireWidth provides uw.dp, LocalSize provides DpSize(uw.dp, uh.dp), LocalBringIntoViewSpec provides remember(per) { Air(FireSpec.LIST_AIR.value * per) }) {
        val pal = app.pal
        LaunchedEffect(app) { snapshotFlow { app.newsCanCome }.collect { if (it) app.tellNews() } }
        app.running?.let { r -> if (!r.seen) LaunchedEffect(r) { kotlinx.coroutines.delay(300); r.seen = true } }
        app.note?.let { n -> if (app.closing == null && n.shown != null) LaunchedEffect(n) { withFrameNanos { }; if (!app.away) n.shown.invoke() } }
        FireBackdrop(pal) {
            val s = app.screen
            // a page for a name covers the screen, and shows the sign itself
            Working(app, (app.top as? NameQuestion)?.page != true) { if (app.animate) Crossfade(s, animationSpec = tween(160), label = "screen") { it?.Draw() } else key(s) { s?.Draw() } }
            Line(app)
            // the newest thing over the page; those under it wait
            val t = app.overlays.lastOrNull()
            // one still of the page for all windows that follow each other
            if (app.overlays.any { it is Window }) FireStillKeep(pal, app.overVideo)
            if (t != null) key(t) { Over(app, t) }
            val c = app.closing; val n = app.note
            if (c != null || n != null) Box(Modifier.fillMaxSize().padding(horizontal = 16.dp).padding(bottom = 12.dp + under(app, uh.dp, per)), contentAlignment = Alignment.BottomCenter) {
                if (c == null) FireMessage(n!!.text, pal, ok = n.ok) else if (c.letter) FireKeyMessage("Press", pal, key = app.letter(Btn.B), after = "again to close Woodpile") else FireKeyMessage("Go back again to close Woodpile", pal) }
            if (app.splash || splashAt != null) Splash(app, splashAt)
        }
        // whatever a screen does: the focus never stands on something that isn't drawn
        val top = app.top; val at = top?.focus?.at
        LaunchedEffect(top, at, app.changes, app.narrow, app.upright) { if (top != null) { repeat(4) { withFrameNanos { } }; top.rescue() } }
    }
}

/** What goes on behind the screen, for every strip and bar in [content]. Not in the setup. */
@Composable
private fun Working(app: App, shows: Boolean = true, content: @Composable () -> Unit) { val r = app.sign?.takeIf { shows && app.screen !is SetupScreen }
    val tap = remember(r) { { if (app.overlays.none { it is JobWindow } && r != null) app.touch { app.show(JobWindow(app, r)) } } }
    CompositionLocalProvider(LocalFireWork provides r?.let { FireWorkNow(it.title, app.pal, it.progress?.share, app.animate, tap) }, content = content) }

/** The line under the header: the page itself is being read, or something is looked for. What is over in a moment shows none. */
@Composable
private fun Line(app: App) { val s = app.screen ?: return
    val works = s !is SetupScreen && s !is ViewerScreen && s !is VideoScreen && s !is CrashScreen && s.busy; var late by remember { mutableStateOf(!app.animate) }
    LaunchedEffect(works) { if (app.animate) { late = false; if (works) { kotlinx.coroutines.delay(300); late = true } } }
    if (works && late) Column(Modifier.fillMaxSize().then(if (app.upright) Modifier else Modifier.fireClearOfCamera())) { if (app.upright) Spacer(Modifier.height(stripHeight())); Spacer(Modifier.height(FireSpec.HEADER)); FireLoadingLine(app.pal, Modifier.fillMaxWidth(), animate = app.animate) } }

/** What a message at the bottom stands over: the bar with the hints, or the large buttons, in the setup wherever they begin. */
private fun under(app: App, high: androidx.compose.ui.unit.Dp, per: Float): androidx.compose.ui.unit.Dp {
    (app.screen as? SetupScreen)?.let { s -> s.focus.stamp; val top = s.focus.places.filterKeys { it == "next" || it == "open" || it == "back" }.values.minOfOrNull { it.top }; return if (top == null) FireTouchSpec.HEIGHT else high - (top / per).dp }
    app.screen?.low?.let { return high - (it / per).dp }
    return if (app.narrow && !app.showsHints) FireTouchSpec.HEIGHT else if (app.showsHints) FireSpec.BAR else 0.dp
}

/** A window or a menu over the page: the page behind is dimmed, and the bar shows the window's own hints. The setup has none, and neither have the windows in it. */
@Composable
private fun Over(app: App, t: Layer) {
    if (t is NameQuestion && t.page) { Working(app) { t.Draw() }; return }
    if (t is Tour) { t.Draw(); if (app.showsHints) Bar(app, t); return }
    val pal = app.pal; val bar = app.showsHints && app.screen !is SetupScreen
    val close = Modifier.focusProperties { canFocus = false }.clickable(remember { MutableInteractionSource() }, indication = null) { app.touch { app.sounds.back(); t.back() } }
    // the panels stand beside the dimmed layer, never inside it: Compose would crash
    // a menu leaves the page's bar where it is, dimmed, and the hint that opened it lit
    if (t.isMenu) { val u = LocalDensity.current.density; val by = if (t is StartMenu) "START" else if ((t as ItemMenu).byFinger) null else "X"
        val lit = if (bar) by?.let { litHint(app, it, u) } else null; FireMenuScrim(pal, lit?.first, lit?.second, close)
        Box(Modifier.fillMaxSize().then(if (app.upright) Modifier.padding(top = stripHeight()) else Modifier.fireClearOfCamera())) { t.Draw() }; return }
    FireScrim(pal, close, light = (t as? Window)?.light == true)
    Box(Modifier.fillMaxSize().padding(bottom = if (bar) FireSpec.BAR else 0.dp).then(if (app.upright) Modifier.padding(top = stripHeight()) else Modifier.fireClearOfCamera())) { t.Draw() }
    if (bar) Bar(app, t)
}
/** The hint that opened a menu: what stays lit of it, the key with its word and 10 of air behind that, and the key alone, which gets the ring. The bar has to show it. */
internal fun litHint(app: App, b: String, u: Float): Pair<Rect, Rect>? { val r = app.hintPlaces[b] ?: return null; val w = app.hintKeys[b] ?: return null; return r.copy(right = r.right + 10 * u) to r.copy(right = r.left + w) }
@Composable
private fun Bar(app: App, t: Layer) = Column(Modifier.fillMaxSize().then(if (app.upright) Modifier else Modifier.fireClearOfCamera())) { Spacer(Modifier.weight(1f)); HintBar(t, hintsOf(t), page = false) }

/** The splash after the setup: the logs land one after the other, then the fire lights. The clock runs from 0 to 100. */
@Composable
private fun Splash(app: App, still: Float?) {
    var t by remember { mutableFloatStateOf(still ?: 0f) }
    if (still == null) LaunchedEffect(Unit) { animate(0f, 100f, animationSpec = tween(FireSplashSpec.TOTAL_MS, easing = LinearEasing)) { v, _ -> t = v }; app.endSplash() }
    Box(Modifier.fillMaxSize().focusProperties { canFocus = false }.clickable(remember { MutableInteractionSource() }, indication = null) { app.endSplash() }) {
        FireSplashFrame("Woodpile", app.pal, still ?: t) { SplashLogo(app.pal, still ?: t) }
    }
}
/** When each log has landed, in the order of [fireLogs]; it starts to fall 5.25 earlier. The knocks of the sound follow the same times. */
internal val LANDS = floatArrayOf(7.25f, 12.25f, 17.25f, 23.25f, 28.25f)
@Composable
private fun SplashLogo(pal: FirePal, t: Float) = Canvas(Modifier.size(FireSplashSpec.LOGO)) {
    withTransform({ scale(size.width / 48f, size.width / 48f, pivot = Offset.Zero) }) {
        fireLogs.forEachIndexed { i, to -> val p = fireSeg(t, LANDS[i] - 5.25f, LANDS[i]); if (p > 0f) {
            // the two at the ends of the lower row roll in from their side, the others fall from above and give a little as they land
            val at = if (i == 0) Offset(to.x - 11.5f * (1f - p) * (1f - p), to.y) else if (i == 2) Offset(to.x + 11.5f * (1f - p) * (1f - p), to.y) else { val after = fireSeg(t, LANDS[i], LANDS[i] + 3f); Offset(to.x, to.y - 13.4f * (1f - p * p) - kotlin.math.sin(after * Math.PI).toFloat() * 0.5f) }
            drawCircle(pal.mark, FIRE_LOG, at, alpha = (0.15f + p * 3.6f).coerceAtMost(1f), style = Stroke(FIRE_LOG_LINE)) } }
        val up = fireSeg(t, 32f, 44f); val e = 1f - (1f - up) * (1f - up) * (1f - up)
        if (up > 0f) { val move = if (up >= 1f && t < 84f) kotlin.math.sin(t * 0.9f) * 0.035f else 0f; fireLogFlame(pal, e * (1f - move * 0.5f), e * (1f + move) * (1f + 0.12f * kotlin.math.sin(up * Math.PI).toFloat())) }
    }
}
