package app.hearth.woodpile.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.toSize
import app.hearth.woodpile.Words
import app.hearth.woodpile.firelight.*

/** The size of the screen in the app's own units, clear of the camera. */
val LocalSize = compositionLocalOf { DpSize(830.dp, 467.dp) }
/** What a picture test shows instead of the time and the battery. */
val LocalClock = compositionLocalOf<Pair<String, Int?>?> { null }

val App.side: Dp get() = if (narrow) 16.dp else 28.dp

@Composable
fun Txt(text: String, size: TextUnit = FireType.BODY, color: Color = LocalApp.current.pal.text, modifier: Modifier = Modifier, weight: FontWeight = FontWeight.Medium, lines: Int = 1) =
    BasicText(text, modifier, style = fireText(size, color, weight), maxLines = lines, overflow = TextOverflow.Ellipsis)
@Composable
fun Title(text: String, size: TextUnit = FireType.CARD_TITLE, color: Color = LocalApp.current.pal.text, modifier: Modifier = Modifier, lines: Int = 1) =
    BasicText(text, modifier, style = fireTitle(size, color), maxLines = lines, overflow = TextOverflow.Ellipsis)
@Composable
fun Caps(text: String, color: Color = LocalApp.current.pal.sub, modifier: Modifier = Modifier) = BasicText(text.uppercase(), modifier, style = fireCaps(color), maxLines = 1, overflow = TextOverflow.Ellipsis)

@Composable
fun Clock() {
    val app = LocalApp.current; JobSign(app); if (app.upright) return // the strip beside the camera has it
    val c = LocalClock.current ?: now()
    FireStatus(c.first, c.second, app.pal)
}
/** What goes on behind the screen, small beside the clock. A tap opens its window; with a controller it is the first entry of the Start menu. */
@Composable
private fun JobSign(app: App) { val r = app.running ?: return; if (app.overlays.any { it is JobWindow }) return
    Row(Modifier.tapOnly(app) { app.show(JobWindow(app, r)) }.padding(8.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) { FireEmberDot(true, app.pal); Txt(r.verb + (r.progress?.share?.let { " ${(it * 100).toInt()}%" } ?: ""), FireType.SMALL) } }
/** The strip beside the camera, held upright, with the time and the battery. */
@Composable
fun Strip() { val app = LocalApp.current; if (app.upright) { val c = LocalClock.current ?: now(); FireCameraStrip(c.first, c.second, app.pal) } }
/** The bar with the hints of [layer]. Where each hint stands is kept for the tour and the Start menu. */
@Composable
fun HintBar(layer: Layer, hints: List<FireHint>, left: (@Composable RowScope.() -> Unit)? = null) { val app = layer.app
    FireBottomBar(app.pal, hints, side = app.side, item = { h -> val b = layer.hints.firstOrNull { it.word == h.label }?.btn?.name; FireHintItem(h, app.pal, if (b == null) Modifier else Modifier.onGloballyPositioned { app.hintPlaces[b] = Rect(it.positionInRoot(), it.size.toSize()) }) }, left = { left?.invoke(this) }) }

@Composable
private fun now(): Pair<String, Int?> {
    val app = LocalApp.current
    val s = androidx.compose.runtime.produceState(Words.clock(app.device.now(), app.device.h24()) to app.device.battery()) {
        while (true) { value = Words.clock(app.device.now(), app.device.h24()) to app.device.battery(); kotlinx.coroutines.delay(10_000) }
    }
    return s.value
}

/** The hints of [layer] for the kit's bar: with the letters printed on this controller, and as buttons for a finger. */
@Composable
fun hintsOf(layer: Layer): List<FireHint> {
    val app = layer.app
    if (!app.showsHints) return emptyList()
    // under a window only the window's hints show; the Start menu leaves its own lit
    if (app.top !== layer && app.top !is StartMenu) return emptyList()
    return layer.hints.map { h -> FireHint(app.letter(h.btn) + (h.with?.let { "/" + app.letter(it) } ?: ""), h.word, priority = firePriority(h.with?.let { h.btn.name + "/" + it.name } ?: if (h.btn == Btn.START) "Start" else h.btn.name), onClick = { app.press(h.btn); app.touched = true }) }
}

/** A whole screen: the strip beside the camera when held upright, the header, the content, and the bar with [left] and the hints. */
@Composable
fun Frame(layer: Layer, header: @Composable () -> Unit, left: (@Composable RowScope.() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val app = layer.app; val pal = app.pal
    Column(Modifier.fillMaxSize().then(if (app.upright) Modifier else Modifier.fireClearOfCamera())) {
        Strip()
        header()
        Column(Modifier.weight(1f).fillMaxWidth(), content = content)
        val hints = hintsOf(layer)
        val bar = app.showsHints && layer.hints.isNotEmpty()
        if (left != null && app.narrow && bar) {
            // too narrow for both beside each other: the buttons get a row of their own
            Row(Modifier.fillMaxWidth().padding(horizontal = app.side, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically, content = left)
            HintBar(layer, hints)
        } else if (left != null && app.narrow) {
            Row(Modifier.fillMaxWidth().padding(horizontal = app.side, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically, content = left)
        } else if (left != null || bar) HintBar(layer, hints, left)
        else Spacer(Modifier.height(FireSpec.EDGE))
    }
}

/** The logo and the name of a screen, or a back button for a finger on a phone. */
@Composable
fun Head(layer: Layer, title: String, sub: String? = null, logo: Boolean = !layer.app.narrow, right: @Composable RowScope.() -> Unit = {}) {
    val app = layer.app; val pal = app.pal
    FireHeader(side = app.side, right = { right(); Clock() }) {
        if (logo) { FireMark(FireApp.Woodpile, pal, 34.dp, label = null) }
        FireScreenTitle(title, pal, Modifier.weight(1f, false), sub = sub, onBack = if (logo) null else ({ app.touch { app.sounds.back(); layer.back() } }), backFocused = layer.lit("back"), backModifier = Modifier.item(layer, "back"), animate = app.animate)
    }
}

@Composable
fun Pill(layer: Layer, id: String, label: String, modifier: Modifier = Modifier, style: FireButtonStyle = FireButtonStyle.Glass, icon: List<String>? = null) =
    FireButton(label, layer.app.pal, layer.lit(id), modifier.item(layer, id, label), style, icon, layer.app.animate)
@Composable
fun Round(layer: Layer, id: String, icon: List<String>, label: String, modifier: Modifier = Modifier, style: FireButtonStyle = FireButtonStyle.Glass) =
    FireIconButton(icon, label, layer.app.pal, layer.lit(id), modifier.item(layer, id, label), style, layer.app.animate)

fun Modifier.card(app: App, radius: Dp = FireSpec.TILE_RADIUS) = this.fireGlass(app.pal, RoundedCornerShape(radius))

/** The mark of something that is picked. */
@Composable
fun Tick(on: Boolean, focused: Boolean = false, size: Dp = 24.dp) {
    val pal = LocalApp.current.pal
    if (on) Box(Modifier.size(size).background(pal.accent, CircleShape), contentAlignment = Alignment.Center) { FireIcon(FireIcons.check, pal.onAccent, size = size * 0.62f, stroke = 2.6f) }
    else Box(Modifier.size(size).border(2.dp, if (focused) pal.onFocusSub else pal.coal, CircleShape))
}

/** One file or folder in a list. The one with the focus stands in the serif. */
@Composable
fun FileRow(layer: Layer, id: String, name: String, icon: List<String>, modifier: Modifier = Modifier, sub: String? = null, middle: String? = null, right: String? = null, picked: Boolean? = null, tall: Boolean = layer.app.narrow, playing: Boolean = false, lit: Boolean = layer.lit(id), trailing: (@Composable () -> Unit)? = null) {
    val app = layer.app; val pal = app.pal; val shape = RoundedCornerShape(FireSpec.ROW_RADIUS); val a = app.animate
    val fg = fireInk(lit, pal.onFocus, pal.text, a); val fgSub = fireInk(lit, pal.onFocusSub, pal.sub, a)
    Row(
        modifier.fillMaxWidth().fireFocus(lit, FireFocusKind.Dense, FireSpec.ROW_RADIUS, pal, a).height(if (tall) 60.dp else 44.dp).clip(shape)
            .fireFocusFill(lit, pal, shape, a, if (picked == true) Modifier.background(pal.accent.copy(alpha = 0.16f), shape) else Modifier).padding(start = 16.dp, end = if (trailing != null) 6.dp else 16.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        if (picked != null) Tick(picked, lit) else if (playing) Box(Modifier.width(20.dp), contentAlignment = Alignment.Center) { FireEmberDot(true, pal) } else FireIcon(icon, fireInk(lit, pal.onFocusAccent, pal.text, a), size = 20.dp)
        Column(Modifier.weight(1f)) {
            BasicText(name, Modifier.fireLongName(lit, a), style = if (lit && !tall) fireTitle(18.sp, fg) else fireText(FireType.ROW, fg), maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (tall && sub != null) Txt(sub, FireType.SMALL, fgSub)
        }
        if (!tall && middle != null) Txt(middle, FireType.SMALL, fgSub)
        if ((!tall || !app.narrow) && right != null) Box(Modifier.widthIn(min = 62.dp), contentAlignment = Alignment.CenterEnd) { Txt(right, FireType.SMALL, fgSub) }
        trailing?.invoke()
    }
}

/** Something to choose in a dialog or a menu. */
@Composable
fun MenuRow(layer: Layer, id: String, label: String, icon: List<String>? = null, sub: String? = null, trailing: (@Composable RowScope.() -> Unit)? = null) =
    FireRow(label, layer.app.pal, layer.lit(id), Modifier.item(layer, id, label), sub, icon, animate = layer.app.animate, trailing = trailing)

/** Nothing here: what it means and what can be done. */
@Composable
fun Nothing(title: String, text: String, modifier: Modifier = Modifier) {
    val pal = LocalApp.current.pal
    Column(modifier.fillMaxSize().padding(24.dp), Arrangement.spacedBy(6.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
        FireMark(FireApp.Woodpile, pal, 56.dp, label = null, flame = 0f)
        Title(title, 22.sp)
        BasicText(text, style = fireText(FireType.BODY, pal.sub).copy(textAlign = androidx.compose.ui.text.style.TextAlign.Center))
    }
}
