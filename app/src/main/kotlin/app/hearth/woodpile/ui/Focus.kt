package app.hearth.woodpile.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.hearth.woodpile.firelight.FireSpec
import app.hearth.woodpile.firelight.fireAirScroll
import kotlin.math.abs

/** The buttons of a controller, by what they do: [A] confirms and [B] goes back, whatever is printed on them. */
enum class Btn { A, B, X, Y, L1, R1, L2, R2, L3, R3, START, SELECT, UP, DOWN, LEFT, RIGHT }
val Btn.isDir get() = this >= Btn.UP

/**
 * The focus of one screen or dialog: the name of the item that has it. It is Woodpile's own, not Android's, so it is never on
 * something that isn't there and never gets lost: every screen says which names exist ([Layer.exists]) and where to go otherwise.
 */
@Stable
class Focus(first: String) {
    var at by mutableStateOf(first)
    /** Where the items are drawn. Only what is on screen is in here. */
    internal val places = LinkedHashMap<String, Rect>()
    /** Goes up whenever one of [places] changes. Only the tour looks at it: its frames follow. */
    var stamp by mutableIntStateOf(0); internal set

    /** The nearest item in that direction, among those [ok]. */
    fun near(dir: Btn, from: Rect? = places[at], ok: (String) -> Boolean): String? {
        val f = from ?: return places.keys.firstOrNull(ok)
        var best: String? = null; var bestScore = Float.MAX_VALUE
        for ((id, r) in places) {
            if (id == at || !ok(id) || r.width <= 0f) continue
            val ahead = when (dir) { Btn.UP -> f.top - r.bottom; Btn.DOWN -> r.top - f.bottom; Btn.LEFT -> f.left - r.right; else -> r.left - f.right }
            val centre = when (dir) { Btn.UP -> f.center.y - r.center.y; Btn.DOWN -> r.center.y - f.center.y; Btn.LEFT -> f.center.x - r.center.x; else -> r.center.x - f.center.x }
            if (centre <= 1f || ahead < -minOf(f.height, f.width, r.height, r.width) / 2) continue
            val upDown = dir == Btn.UP || dir == Btn.DOWN
            // how far it lies beside the way, 0 when the two overlap
            val beside = if (upDown) maxOf(0f, maxOf(f.left, r.left) - minOf(f.right, r.right)) else maxOf(0f, maxOf(f.top, r.top) - minOf(f.bottom, r.bottom))
            val off = if (upDown) abs(f.center.x - r.center.x) else abs(f.center.y - r.center.y)
            if (!upDown && beside > 0f) continue // left and right never jump to another row
            // what lies straight above or below comes first, line by line; only then what is nearer to the middle
            val score = maxOf(0f, ahead) + beside * 3f + off * if (upDown && beside == 0f) 0.05f else 0.2f
            if (score < bestScore) { bestScore = score; best = id }
        }
        return best
    }
}

/**
 * A list or grid inside a screen, too long to be drawn whole. Its items are called "[name]:0", "[name]:1" and so on. [lines] says
 * which of them stand beside each other; a plain list has one in each line.
 */
@Stable
class Rows(val name: String, val state: LazyListState = LazyListState(), /** The place of a line in the lazy list, when headings stand between them. */ val lazy: (Int) -> Int = { it }, val lines: () -> List<IntRange>) {
    var last = 0
    fun id(i: Int) = "$name:$i"
    fun index(id: String): Int? = if (id.startsWith("$name:")) id.substring(name.length + 1).toIntOrNull() else null
    val size get() = lines().lastOrNull()?.let { it.last + 1 } ?: 0
    fun lineOf(i: Int) = lines().indexOfFirst { i in it }

    /** The item [dir] of [i], or null at the edge. */
    fun step(i: Int, dir: Btn): Int? {
        val l = lines(); val n = lineOf(i); if (n < 0) return null; val col = i - l[n].first
        return when (dir) {
            Btn.UP -> l.getOrNull(n - 1)?.let { minOf(it.first + col, it.last) }
            Btn.DOWN -> l.getOrNull(n + 1)?.let { minOf(it.first + col, it.last) }
            Btn.LEFT -> if (i > l[n].first) i - 1 else null
            else -> if (i < l[n].last) i + 1 else null
        }
    }
    companion object { fun plain(name: String, count: () -> Int): Rows = Rows(name) { List(count()) { it..it } } }
}

/** A hint of the bar: the button and what it does here. */
data class Hint(val btn: Btn, val word: String, val with: Btn? = null)

/** A screen, a dialog or a menu: what has the focus in it, and what the buttons do. The newest one on top gets them. */
@Stable
abstract class Layer(val app: App, first: String = "") {
    val focus = Focus(first)
    /** Where the bar or the buttons at the bottom of the page begin, in pixels from the top: a message stands above them. */
    var low by mutableStateOf<Float?>(null)
    /** The list that takes up and down, when there is one. */
    open val rows: Rows? = null
    open val hints: List<Hint> get() = emptyList()
    /** Its list is still being read. Until then the focus waits on the row it wants, instead of going to a button that happens to be there already. */
    open val reading: Boolean get() = false
    /** Whether an item with this name can have the focus now. */
    abstract fun exists(id: String): Boolean
    /** Where the focus goes when its item is gone. */
    abstract fun home(): String
    /** A, or a tap. */
    abstract fun press(id: String)
    /** This item can't be changed: A does nothing on it, without a sound. A finger still gets an answer from [press]. */
    open fun dead(id: String) = false
    /** This only leads back, closes or hides something: it sounds like B. */
    open fun goesBack(id: String) = id == "back"
    /** Something that is only read: a finger gives it the focus, and nothing else happens. */
    open fun still(id: String) = false
    /** Something is being read or looked for: the line under the header shows it. */
    open val busy: Boolean get() = false
    /** A held, or a long tap. */
    open fun holds(id: String) = false
    open fun hold(id: String) {}
    /** Every other button. True when it did something. */
    open fun button(b: Btn): Boolean = false
    /** B and Android's back. False: nothing to go back to here. */
    open fun back(): Boolean { app.close(this); return true }
    /** Called when something changed: brings the focus back to something that exists. */
    fun settle() {
        val r = rows; val i = r?.index(focus.at)
        if (i != null && reading) return
        if (i != null) { if (i >= r.size) focus.at = if (r.size > 0) r.id(r.size - 1) else home() }
        if (!exists(focus.at)) focus.at = home()
        r?.index(focus.at)?.let { r.last = it }
    }
    /** Moves the focus. False at the edge. */
    open fun move(dir: Btn): Boolean {
        settle(); val r = rows; val i = r?.index(focus.at)
        if (i != null) r.step(i, dir)?.let { focus.at = r.id(it); r.last = it; return true }
        val to = focus.near(dir) { id -> exists(id) && (i == null || r.index(id) == null) } ?: return false
        // coming back to a list goes to the item it was left on
        val ri = r?.index(to)
        focus.at = if (ri != null && r.last < r.size) r.id(r.last) else to
        return true
    }
    /** Called a moment after drawing: an item that was not drawn after all loses the focus to one that was. */
    fun rescue() {
        settle(); if (noFocus || rows?.index(focus.at) != null || focus.at in focus.places || focus.places.isEmpty()) return
        val h = home(); focus.at = if (h in focus.places || rows?.index(h) != null) h else focus.places.keys.firstOrNull(::exists) ?: h
    }
    /** Nothing in here has the focus, on purpose: every button is an answer already. */
    open val noFocus = false
    /** Shows nothing but a picture or a video right now: no item is drawn on purpose, and any button brings them back. */
    open val bare = false
    /** Whether it lies over the screen below, which then still shows. */
    open val over = false
    @Composable abstract fun Draw()
}

/**
 * Where something stands, without the enlargement of the focus: that grows it round its middle, so the middle and the real size say it
 * all. (The place of a corner alone moves while it grows, and the size doesn't.)
 */
internal fun placeOf(c: androidx.compose.ui.layout.LayoutCoordinates): Rect { val w = c.size.width.toFloat(); val h = c.size.height.toFloat(); val m = c.localToRoot(Offset(w / 2, h / 2)); return Rect(m.x - w / 2, m.y - h / 2, m.x + w / 2, m.y + h / 2) }

/** Makes something an item of [layer]: it can have the focus, be tapped and held. Drawing the focus is the caller's. */
@OptIn(ExperimentalFoundationApi::class)
fun Modifier.item(layer: Layer, id: String, label: String? = null): Modifier = composed {
    DisposableEffect(layer, id) { onDispose { layer.focus.places.remove(id) } }
    Modifier
        .onGloballyPositioned { val r = placeOf(it); if (layer.focus.places.put(id, r) != r) layer.focus.stamp++ }
        .then(if (label != null) Modifier.semantics { contentDescription = label } else Modifier)
        // the controller's focus is Woodpile's own: Android's must not wander about beside it
        .focusProperties { canFocus = false }
        .combinedClickable(remember { MutableInteractionSource() }, indication = null,
            onLongClick = if (layer.holds(id)) ({ layer.app.touch { layer.focus.at = id; layer.hold(id) } }) else null,
            onClick = { if (layer.still(id)) { layer.app.touched = true; if (layer.exists(id)) layer.focus.at = id } else layer.app.touch { if (layer.exists(id)) { layer.focus.at = id; layer.settle(); if (layer.goesBack(id)) layer.app.sounds.back(); layer.press(id) } } })
}

/** Only the topmost layer shows its focus: two things never look focused at once. */
fun Layer.lit(id: String): Boolean = focus.at == id && app.top === this

/** Scrolls whatever it lies in to this item while it has the focus, and only when it wouldn't be fully there, clear of the fade ([Air]). */
@OptIn(ExperimentalFoundationApi::class)
fun Modifier.follow(layer: Layer, id: String): Modifier = composed { val into = remember { BringIntoViewRequester() }; if (layer.lit(id)) LaunchedEffect(Unit) { into.bringIntoView() }; Modifier.bringIntoViewRequester(into) }

/** A list that reaches a little past its place at both sides, so what has the focus can grow and glow there without being cut off. Its padding (the same [FireSpec.EDGE]) puts the rows back where they were. */
fun Modifier.wider(): Modifier = layout { m, c -> val more = FireSpec.EDGE.roundToPx(); val p = m.measure(c.copy(minWidth = 0, maxWidth = c.maxWidth + 2 * more)); layout(c.maxWidth, p.height) { p.place(-more, 0) } }

/** Scrolls by [d] pixels. False when it stands at that end already. */
internal fun ScrollState.by(d: Float): Boolean { if (if (d < 0) !canScrollBackward else !canScrollForward) return false; dispatchRawDelta(d); return true }

/** Keeps the item with the focus in view, with [FireSpec.LIST_AIR] of room to where the list fades. */
@Composable
fun Follow(layer: Layer, r: Rows, animate: Boolean) {
    val air = with(LocalDensity.current) { FireSpec.LIST_AIR.toPx() }
    val i = r.index(layer.focus.at); val n = r.size
    LaunchedEffect(i, n) {
        if (i == null || n == 0) return@LaunchedEffect
        val line = r.lineOf(i); if (line < 0) return@LaunchedEffect
        val at = r.lazy(line); val l = r.state.layoutInfo
        val v = l.visibleItemsInfo.firstOrNull { it.index == at }
        val room = (l.viewportEndOffset - l.viewportStartOffset).toFloat()
        if (v == null) { r.state.scrollToItem(at, if (at == 0) 0 else -(room / 2).toInt().coerceAtLeast(0)); return@LaunchedEffect }
        // the first and the last stop show the very ends
        if (line == 0) { if (animate) r.state.animateScrollToItem(0) else r.state.scrollToItem(0); return@LaunchedEffect }
        val d = fireAirScroll((v.offset - l.viewportStartOffset).toFloat(), v.size.toFloat(), room, air)
        if (abs(d) >= 1f) { if (animate) r.state.animateScrollBy(d) else r.state.scrollBy(d) }
    }
}
