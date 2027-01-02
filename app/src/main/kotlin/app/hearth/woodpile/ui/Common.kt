package app.hearth.woodpile.ui

import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.flow.collectLatest
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hearth.woodpile.Words
import app.hearth.woodpile.firelight.*

/** The size of the screen in the app's own units, clear of the camera. */
val LocalSize = compositionLocalOf { DpSize(830.dp, 467.dp) }
/** What a picture test shows instead of the time and the battery. */
val LocalClock = compositionLocalOf<Pair<String, Int?>?> { null }

val App.side: Dp get() = if (narrow) 16.dp else 28.dp
/** The actions at the bottom of a page are one large row: on a narrow screen without a controller. */
val App.wideRow: Boolean get() = narrow && !showsHints
/** A square screen: in its bar the app's own button shows only its icon, always, so no hint has to go for its word. */
val App.square: Boolean get() = narrow && !upright && size.width < 560.dp
/** The page shows buttons for what the hints say too: for a finger. With a controller on a narrow screen the hints and the Start menu have it all. */
val App.pageButtons: Boolean get() = if (narrow) !showsHints else touched

@Composable
fun Txt(text: String, size: TextUnit = FireType.BODY, color: Color = LocalApp.current.pal.text, modifier: Modifier = Modifier, weight: FontWeight = FontWeight.Medium, lines: Int = 1) =
    BasicText(text, modifier, style = fireText(size, color, weight), maxLines = lines, overflow = TextOverflow.Ellipsis)
@Composable
fun Title(text: String, size: TextUnit = FireType.CARD_TITLE, color: Color = LocalApp.current.pal.text, modifier: Modifier = Modifier, lines: Int = 1) =
    BasicText(text, modifier, style = fireTitle(size, color), maxLines = lines, overflow = TextOverflow.Ellipsis)
@Composable
fun Caps(text: String, color: Color = LocalApp.current.pal.sub, modifier: Modifier = Modifier) = BasicText(text.uppercase(), modifier, style = fireCaps(color), maxLines = 1, overflow = TextOverflow.Ellipsis)

/** What stands before a title in a header: the round arrow and its gap. */
val BEFORE_TITLE = 56.dp
/** The time and the battery at the right of a header. Held upright the strip beside the camera has them. [onRoom] gets the room that is left for what stands at the left behind [before], in pixels. */
@Composable
fun Clock(pal: FirePal = LocalApp.current.pal, before: Dp = BEFORE_TITLE, onRoom: ((Int) -> Unit)? = null) {
    if (LocalApp.current.upright) { if (onRoom != null) SideEffect { onRoom(Int.MAX_VALUE) }; return }
    val c = LocalClock.current ?: now(); if (onRoom == null) { FireStatus(c.first, c.second, pal); return }
    Layout({ FireStatus(c.first, c.second, pal) }) { parts, room -> val p = parts.first().measure(room.copy(minWidth = 0, minHeight = 0)); onRoom(room.maxWidth - p.width - HEADER_GAP.roundToPx() - before.roundToPx()); layout(p.width, p.height) { p.place(0, 0) } }
}
/** The gap between the parts of the kit's header. */
private val HEADER_GAP = 12.dp

// ---- the sign for running work ----

/** The sign in the colours [pal]: over a picture it is always the dark ones. */
private fun FireWorkNow.on(pal: FirePal) = if (this.pal === pal) this else FireWorkNow(words, pal, share, animate, onTap)
/** The work whose sign [layer] shows outside the strip: none while a window is open over it, for the sign leaves together with the app's own button. Under a menu it stays. */
@Composable
private fun workOf(layer: Layer): FireWorkNow? = LocalFireWork.current.takeIf { layer.app.top.let { it === layer || it.isMenu } }
/** Neither strip nor bar: a square, a 4:3 or another narrow screen that is only touched. The sign stands in the corner at the bottom left then. */
private val App.corner: Boolean get() = !upright && !showsHints
/** So much more room has whatever scrolls at its end there, whether work runs or not: the last row can always be scrolled clear of that corner. */
val App.cornerRoom: Dp get() = if (corner) 48.dp else 0.dp
/** The room above the first and below the last row of a list, inside its box. */
val App.listPad: PaddingValues get() = PaddingValues(top = FireSpec.EDGE, bottom = FireSpec.EDGE + cornerRoom)
/** That corner of a page, above its buttons. */
@Composable
fun BoxScope.CornerSign(layer: Layer, /** It counts also where the page has no strip. */ here: Boolean = layer.app.corner) { if (here) workOf(layer)?.let { FireWorkPill(it, Modifier.align(Alignment.BottomStart).padding(start = layer.app.side + 8.dp, bottom = 14.dp)) } }
/** Over a picture or a video: under the header at the left, in the colours of what stands there. Held upright the strip has it. */
@Composable
fun OverSign(layer: Layer, pal: FirePal) { if (!layer.app.upright) workOf(layer)?.let { FireWorkPill(it.on(pal), Modifier.padding(start = layer.app.side)) } }
/** The strip beside the camera, held upright, with the time, the sign for running work and the battery. It holds the camera's room, so nothing around it leaves that room again. */
@Composable
fun Strip(pal: FirePal = LocalApp.current.pal) { val app = LocalApp.current; if (app.upright) { val c = LocalClock.current ?: now(); FireCameraStrip(c.first, c.second, pal, work = LocalFireWork.current?.on(pal)) } }
/** How high the [Strip] is, for what lies over the page: as high as the camera, and never less than 24, as in the kit. */
@Composable
fun stripHeight(): Dp { val d = LocalDensity.current; return maxOf(24.dp, with(d) { WindowInsets.displayCutout.union(WindowInsets.statusBars).getTop(d).toDp() }) }
/**
 * The bar with the hints of [layer]. Where each hint stands is kept for the tour and the menus, as long as it stands there. [page]: the bar of a page, with the sign for running work and always with room for it, unless
 * the page has a [strip], which shows it then. Never for a window.
 */
@Composable
fun HintBar(layer: Layer, hints: List<FireHint>, pal: FirePal = layer.app.pal, page: Boolean = true, strip: Boolean = layer.app.upright, left: (@Composable RowScope.() -> Unit)? = null) { val app = layer.app
    // another set of hints or another screen: every hint is placed anew, and one that gives way has no place any more
    val these = Triple(hints.map { it.key + it.label }, app.size, left != null)
    FireBottomBar(pal, hints, side = app.side, work = if (page && !strip) workOf(layer) else null, workRoom = page && !strip, item = { h -> key(these) { val b = layer.hints.firstOrNull { it.word == h.label }?.btn?.name
        if (b == null) FireHintItem(h, pal) else { val me = remember { Any() }; DisposableEffect(b) { onDispose { app.noHint(b, me) } }; val k = keyWide(h.key)
            FireHintItem(h, pal, Modifier.onGloballyPositioned { app.hintKeys[b] = k; app.hintAt(b, me, placeOf(it)) }) } } }, left = { left?.invoke(this) }) }
/** How wide the kit draws the one key [key] of a hint, in pixels ([FireHintKey]): 40, or its letters with 10 at each side. */
@Composable
private fun keyWide(key: String): Float { val w = rememberTextMeasurer().measure(key, fireText(if (key.length > 2) FireType.CAPS else FireType.HINT, Color.Unspecified, FontWeight.Bold), softWrap = false, maxLines = 1).size.width; return with(LocalDensity.current) { maxOf(FireSpec.HINT_KEY.roundToPx(), w + 2 * 10.dp.roundToPx()).toFloat() } }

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
    // under a window only the window's hints show; under a menu the page's stay
    if (app.top !== layer && !app.top.isMenu) return emptyList()
    // the order of every bar goes by the button's role, not by the letter printed on it
    val roles = java.util.IdentityHashMap<FireHint, String>()
    return fireInOrder(layer.hints.map { h -> if (h.btn.isDir) FireHint("\u25C0\u25B6", h.word) else FireHint(app.letter(h.btn) + (h.with?.let { "/" + app.letter(it) } ?: ""), h.word, priority = firePriority(h.with?.let { h.btn.name + "/" + it.name } ?: role(h.btn)), onFirst = h.with?.let { { app.press(h.btn); app.touched = true } }, onClick = { app.press(h.with ?: h.btn); app.touched = true }).also { roles[it] = role(h.btn) } }) { roles[it].orEmpty() }
}
private fun role(b: Btn) = when (b) { Btn.START -> "Start"; Btn.SELECT -> "Select"; else -> b.name }

/** A whole screen: the strip beside the camera when held upright, the header, the content, and the bar with [left] and the hints.
 *  [left] goes while a window is open, not with a menu.
 *  [wide]: the buttons of the page as [FireWideButton]s, the main one last, for a narrow screen without a controller, with [end] (Search) at the right. With a
 *  controller they aren't there: the hints and the Start menu do the same. Only with [keep] they stay, above the hints. */
@Composable
fun Frame(layer: Layer, header: @Composable () -> Unit, left: (@Composable RowScope.() -> Unit)? = null, wide: (@Composable () -> Unit)? = null, end: (@Composable () -> Unit)? = null, keep: Boolean = false, /** Between the content and the buttons: the song that plays. */ under: (@Composable () -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val app = layer.app
    Column(Modifier.fillMaxSize().then(if (app.upright) Modifier else Modifier.fireClearOfCamera())) {
        Strip()
        header()
        Box(Modifier.weight(1f).fillMaxWidth()) { Column(Modifier.fillMaxSize(), content = content); CornerSign(layer) }
        under?.invoke()
        val hints = hintsOf(layer)
        val bar = app.showsHints && layer.hints.isNotEmpty()
        Column(Modifier.fillMaxWidth().onGloballyPositioned { layer.low = placeOf(it).top }) {
            if (wide != null && (app.wideRow || keep && app.narrow)) FireWideRow(Modifier.padding(start = FireWideSpec.EDGE, end = FireWideSpec.EDGE, top = if (app.wideRow) FireWideSpec.TOP else 0.dp, bottom = if (app.wideRow) FireWideSpec.EDGE else 6.dp), end = end, buttons = wide)
            if (!app.wideRow && (left != null || bar)) HintBar(layer, hints, left = left.takeIf { app.overlays.lastOrNull().let { it !is Window || it.isMenu } })
            else if (!app.wideRow || wide == null) Spacer(Modifier.height(FireSpec.EDGE))
        }
    }
}

/** A page that the kit draws whole: the strip above it, and our own bar below, because only that shows the sign for running work. */
@Composable
fun KitPage(layer: Layer, page: @Composable (Modifier) -> Unit) { val app = layer.app
    Column(Modifier.fillMaxSize().then(if (app.upright) Modifier else Modifier.fireClearOfCamera())) { Strip()
        Box(Modifier.weight(1f).fillMaxWidth()) { page(Modifier.fillMaxSize()); CornerSign(layer) }
        if (app.showsHints) HintBar(layer, hintsOf(layer)) } }

/** The round back arrow and the name of a page behind another one. The logo stands only on the start page and in a folder with its tabs. */
@Composable
fun Head(layer: Layer, title: String, sub: String? = null, /** The title is the name of a file: too long, it is cut in the middle. */ fileName: Boolean = false, /** What is read out in place of [title]. */ spoken: String? = null, right: @Composable RowScope.() -> Unit = {}) {
    val app = layer.app; val pal = app.pal
    FireHeader(side = app.side, right = { right(); Clock() }) {
        if (spoken != null) { FireIconButton(FireIcons.back, "Back", pal, layer.lit("back"), Modifier.item(layer, "back"), animate = app.animate, onTap = { app.touch { app.sounds.back(); app.goBack() } })
            Title(title, FireType.SCREEN_TITLE, pal.text, Modifier.semantics { contentDescription = spoken }) }
        else
        FireScreenTitle(title, pal, Modifier.weight(1f, false), sub = sub, onBack = { app.touch { app.sounds.back(); app.goBack() } }, backFocused = layer.lit("back"), backModifier = Modifier.item(layer, "back"), animate = app.animate, fileName = fileName)
    }
}

@Composable
fun Pill(layer: Layer, id: String, label: String, modifier: Modifier = Modifier, style: FireButtonStyle = FireButtonStyle.Glass, icon: List<String>? = null) =
    FireButton(label, layer.app.pal, layer.lit(id), modifier.item(layer, id, label), style, icon, layer.app.animate)
@Composable
fun Round(layer: Layer, id: String, icon: List<String>, label: String, modifier: Modifier = Modifier, style: FireButtonStyle = FireButtonStyle.Glass, size: Dp = 44.dp) =
    FireIconButton(icon, label, layer.app.pal, layer.lit(id), modifier.item(layer, id, label), style, layer.app.animate, size = size)
/** A button of the large row at the bottom: in the setup, and for the actions of a page on a narrow screen without a controller. */
@Composable
fun Wide(layer: Layer, id: String, label: String, main: Boolean = false, icon: List<String>? = null, key: String? = null) =
    FireWideButton(label, layer.app.pal, layer.lit(id), Modifier.item(layer, id, label), main, icon, key, layer.app.animate)
/** The round search button at the end of that row, as high as the row. */
@Composable
fun WideSearch(layer: Layer) = Round(layer, "search", FireIcons.search, "Search", size = FireWideSpec.BUTTON)

fun Modifier.card(app: App, radius: Dp = FireSpec.TILE_RADIUS) = this.fireGlass(app.pal, RoundedCornerShape(radius))

/**
 * The name of a file on one line. When it is too long it is cut in the middle, so its end and its type stay visible. The text underneath
 * is always the whole name.
 */
@Composable
fun FileName(name: String, style: TextStyle, color: Color, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer(12); val kept = remember(name, style) { arrayOfNulls<TextLayoutResult>(1) }
    fun line(t: String, wide: Int = Constraints.Infinity) = measurer.measure(t, style, TextOverflow.Ellipsis, softWrap = false, maxLines = 1, constraints = Constraints(maxWidth = wide))
    Spacer(modifier.semantics { text = AnnotatedString(name) }.layout { m, c ->
        val r = kept[0]?.takeIf { it.layoutInput.constraints.maxWidth == c.maxWidth } ?: line(Words.short(name) { line(it).size.width <= c.maxWidth }, c.maxWidth); kept[0] = r
        val w = c.constrainWidth(r.size.width); val h = c.constrainHeight(r.size.height); val p = m.measure(Constraints.fixed(w, h)); layout(w, h) { p.place(0, 0) }
    }.drawBehind { kept[0]?.let { drawText(it, color) } })
}

/** One file or folder in a list. The one with the focus stands in the serif. [picked]: while something can be marked, an ember stands in place of the icon, lit when this is marked; the names of the others step back. */
@Composable
fun FileRow(layer: Layer, id: String, name: String, icon: List<String>, modifier: Modifier = Modifier, sub: String? = null, middle: String? = null, right: String? = null, picked: Boolean? = null, tall: Boolean = layer.app.narrow, playing: Boolean = false, lit: Boolean = layer.lit(id), /** A result of a search: its name keeps the plain font. */ plain: Boolean = false, /** In place of [sub] where that doesn't fit whole. */ short: String? = null, high: Dp = if (tall) 60.dp else 44.dp, trailing: (@Composable () -> Unit)? = null) {
    val app = layer.app; val pal = app.pal; val shape = RoundedCornerShape(FireSpec.ROW_RADIUS); val a = app.animate
    val fg = fireInk(lit, pal.onFocus, pal.text, a); val fgSub = fireInk(lit, pal.onFocusSub, pal.sub, a)
    Row(
        modifier.fillMaxWidth().fireFocus(lit, FireFocusKind.Dense, FireSpec.ROW_RADIUS, pal, a).height(high).clip(shape)
            .fireFocusFill(lit, pal, shape, a).padding(start = 16.dp, end = if (trailing != null) 6.dp else 16.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        if (picked != null || playing) Box(Modifier.width(20.dp), contentAlignment = Alignment.Center) { FireEmberDot(picked ?: true, pal) } else FireIcon(icon, fireInk(lit, pal.onFocusAccent, pal.text, a), size = 20.dp)
        Column(Modifier.weight(1f)) {
            val ink = if (picked == false) fireInk(lit, pal.onFocus, pal.sub, a) else fg; val serif = lit && !plain
            // with the focus the whole name scrolls by; standing still it is cut in the middle
            if (lit && a) BasicText(name, Modifier.fireLongName(true, true), style = if (serif) fireTitle(FireType.FILE_NAME_FOCUSED, ink) else fireText(FireType.ROW, ink), maxLines = 1, overflow = TextOverflow.Ellipsis)
            else FileName(name, if (serif) fireTitle(FireType.FILE_NAME_FOCUSED, Color.Unspecified) else fireText(FireType.ROW, Color.Unspecified), ink)
            if (tall && sub != null) { if (short == null) Txt(sub, FireType.SMALL, fgSub) else BoxWithConstraints { val m = rememberTextMeasurer(4); Txt(if (m.measure(sub, fireText(FireType.SMALL, fgSub), softWrap = false, maxLines = 1).size.width <= constraints.maxWidth) sub else short, FireType.SMALL, fgSub) } }
        }
        if (!tall && middle != null) Txt(middle, FireType.SMALL, fgSub)
        if ((!tall || !app.narrow) && right != null) Box(Modifier.widthIn(min = 62.dp), contentAlignment = Alignment.CenterEnd) { Txt(right, FireType.SMALL, fgSub) }
        trailing?.invoke()
    }
}

/** The three dots at the end of a row, as large as a finger needs, with a focus of their own. [row]: the row itself has it. */
@Composable
fun RowDots(layer: Layer, id: String, label: String, row: Boolean) { val app = layer.app; val pal = app.pal; val lit = layer.lit(id)
    Box(Modifier.size(44.dp).fireFocus(lit, FireFocusKind.Dense, 22.dp, pal, app.animate).clip(CircleShape).fireFocusFill(lit, pal, CircleShape, app.animate).item(layer, id, label), contentAlignment = Alignment.Center) { FireIcon(FireIcons.more, fireInk(lit || row, pal.onFocusSub, pal.sub, app.animate), size = 22.dp) } }

/** Something to choose in a dialog or a menu. */
@Composable
fun MenuRow(layer: Layer, id: String, label: String, icon: List<String>? = null, sub: String? = null, modifier: Modifier = Modifier, trailing: (@Composable RowScope.() -> Unit)? = null) =
    FireRow(label, layer.app.pal, layer.lit(id), modifier.item(layer, id, label), sub, icon, animate = layer.app.animate, trailing = trailing)

/** Nothing here, or something went wrong: an icon that fits the page, else the logo; what it means, and one or two buttons that help, the first with the focus. */
@Composable
fun State(title: String, text: String, modifier: Modifier = Modifier, icon: List<String>? = null, buttons: @Composable RowScope.() -> Unit = {}) { val pal = LocalApp.current.pal
    FireStateScreen(title, text, pal, modifier, mark = { if (icon != null) FireDimIcon(icon, pal) else FireDimMark(FireApp.Woodpile, pal) }, buttons = buttons) }

/** A file's name inside a sentence or a title of a window: a long one is cut in the middle, so its end stays. */
fun inWords(name: String, most: Int = 32): String = Words.short(name) { it.length <= most }

/** The tabs of a page below its header or in it, with L1 and R1 beside them while the hints show. [first]: the name of the first item, "[name]:0". */
@Composable
fun Tabs(layer: Layer, name: String, words: List<String>, now: Int, modifier: Modifier = Modifier) { val app = layer.app
    FireScrollTabs(words.mapIndexed { i, w -> FireScrollTab("$i", w) }, "$now", app.pal, modifier, maxWidth = null, keys = app.showsHints, animate = app.animate, onL1 = { app.press(Btn.L1); app.touched = true }, onR1 = { app.press(Btn.R1); app.touched = true }) { i, tab, on ->
        FireScrollTabLabel(tab, on, layer.lit("$name:$i"), app.pal, app.animate, Modifier.item(layer, "$name:$i", tab.label)) } }
