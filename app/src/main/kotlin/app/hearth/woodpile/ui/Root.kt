package app.hearth.woodpile.ui

import android.content.res.Configuration
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.geometry.Offset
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

/** Everything on the screen: the page, what lies over it, the message at the bottom, and the splash. */
@Composable
fun Root(app: App, splashAt: Float? = null) = BoxWithConstraints(Modifier.fillMaxSize()) {
    val base = LocalDensity.current; val w = constraints.maxWidth.toFloat(); val h = constraints.maxHeight.toFloat()
    val per = unit(w, h, base.density)
    val uw = w / per; val uh = h / per
    app.narrow = uw < Scale.NARROW; app.upright = uh > uw * Scale.UPRIGHT
    val conf = LocalConfiguration.current; val scaled = remember(conf, uw, uh) { Configuration(conf).apply { screenWidthDp = uw.toInt(); screenHeightDp = uh.toInt() } }
    app.systemDark = conf.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
    CompositionLocalProvider(LocalDensity provides Density(per, 1f), LocalConfiguration provides scaled, LocalFireBand provides false, LocalFireSerif provides Serif, LocalApp provides app, LocalSize provides DpSize(uw.dp, uh.dp)) {
        val pal = app.pal
        FireBackdrop(pal) {
            val s = app.screen
            if (app.animate) Crossfade(s, animationSpec = tween(160), label = "screen") { it?.Draw() } else key(s) { s?.Draw() }
            // the newest thing over the page; those under it wait
            val t = app.overlays.lastOrNull()
            if (t != null) key(t) { Over(app, t) }
            app.note?.let { n -> Box(Modifier.fillMaxSize().padding(horizontal = 16.dp).padding(bottom = 12.dp + if (app.showsHints) FireSpec.BAR else if (app.narrow) 60.dp else 0.dp), contentAlignment = Alignment.BottomCenter) { FireMessage(n.text, pal, ok = n.ok) } }
            if (app.splash || splashAt != null) Splash(app, splashAt)
        }
        // whatever a screen does: the focus never stands on something that isn't drawn
        val top = app.top; val at = top?.focus?.at
        LaunchedEffect(top, at, app.changes, app.narrow, app.upright) { if (top != null) { repeat(4) { withFrameNanos { } }; top.rescue() } }
    }
}

/** A window or a menu over the page: the page behind is dimmed, and the bar shows the window's own hints. */
@Composable
private fun Over(app: App, t: Layer) {
    if (t is NameQuestion && t.page) { t.Draw(); return }
    if (t is Tour) { t.Draw(); if (app.showsHints) Bar(app, t); return }
    val pal = app.pal
    val close = Modifier.focusProperties { canFocus = false }.clickable(remember { MutableInteractionSource() }, indication = null) { app.touch { app.sounds.back(); t.back() } }
    // the panels stand beside the dimmed layer, never inside it: Compose would crash
    if (t is StartMenu) { val r = app.hintPlaces["START"]?.let { androidx.compose.ui.geometry.Rect(it.left - 6 * 3f, it.top - 6f, it.right + 6 * 3f, it.bottom + 6f) }; FireMenuScrim(pal, r, app.hintPlaces["START"], close) }
    else FireScrim(pal, close, light = (t as? Window)?.light == true)
    Box(Modifier.fillMaxSize().padding(bottom = if (app.showsHints) FireSpec.BAR else 0.dp).then(if (app.upright) Modifier.padding(top = 32.dp) else Modifier.fireClearOfCamera())) { t.Draw() }
    if (app.showsHints && t !is StartMenu) Bar(app, t)
}
@Composable
private fun Bar(app: App, t: Layer) = Column(Modifier.fillMaxSize().then(if (app.upright) Modifier else Modifier.fireClearOfCamera())) { Spacer(Modifier.weight(1f)); HintBar(t, hintsOf(t)) }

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
            // falls faster and faster, and gives a little where it lands
            val after = fireSeg(t, LANDS[i], LANDS[i] + 3f); val give = if (after in 0.001f..0.999f) kotlin.math.sin(after * Math.PI).toFloat() * 0.5f else 0f
            drawCircle(pal.mark, FIRE_LOG, Offset(to.x, to.y - 16f * (1f - p * p) - give), alpha = (p * 2f).coerceAtMost(1f), style = Stroke(FIRE_LOG_LINE)) } }
        val up = fireSeg(t, 32f, 44f); val e = 1f - (1f - up) * (1f - up) * (1f - up)
        if (up > 0f) { val move = if (up >= 1f && t < 84f) kotlin.math.sin(t * 0.9f) * 0.035f else 0f; fireLogFlame(pal, e * (1f - move * 0.5f), e * (1f + move) * (1f + 0.12f * kotlin.math.sin(up * Math.PI).toFloat())) }
    }
}
