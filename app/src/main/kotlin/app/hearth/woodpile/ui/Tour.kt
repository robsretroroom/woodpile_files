package app.hearth.woodpile.ui

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import app.hearth.woodpile.firelight.*

/** After the setup, by itself and once. Without access to the files there is nothing to show yet: then it waits for that. */
fun App.tourWhenNew() { if (s.setupDone && !s.tourDone && grants.files && !splash) startTour() }
fun App.startTour() { goHome(); change { it.copy(tourDone = true) }; show(Tour(this)) }

/** Five short steps through the start screen. */
@Stable
class Tour(app: App) : Layer(app, "next") {
    var step by mutableIntStateOf(0); private set
    override val over = true
    private val names = listOf("Pick up where you left off", "Your storage", "Pinned folders", "Copy, move and more", "The trash")
    private val keys get() = app.showsHints
    private fun text(i: Int) = when (i) { 0 -> "The folder you opened last, with its newest files."; 1 -> if (app.volumes.size > 1) "This device and the SD card, with the free space on each." else "This device, with its free space. An SD card shows up here too."
        2 -> if (keys) "Pin the folders you use often. Inside a folder, L1 and R1 switch between them." else "Pin the folders you use often."
        3 -> if (keys) "Press ${app.letter(Btn.X)} on a file to see what you can do with it. Hold ${app.letter(Btn.A)} to mark several." else "Tap the three dots on a file to see what you can do with it. Hold a file to mark several."
        else -> "Deleted files stay here for 30 days. Until then you can put them back." }
    override fun exists(id: String) = id == "next" || id == "back" && step > 0 || id == "skip" && step < 4 && !keys
    override fun home() = "next"
    override fun goesBack(id: String) = id == "back" || id == "skip"
    override val hints get() = listOfNotNull(Hint(Btn.A, if (step < 4) "Next" else "Open my files"), if (step > 0) Hint(Btn.B, "Back") else null, if (step == 3) Hint(Btn.X, "Options") else null, if (step < 4) Hint(Btn.START, "Skip tour") else null)
    private fun end() { app.close(this); (app.screen as? HomeScreen)?.let { it.focus.at = it.home() } }
    override fun press(id: String) { when (id) { "back" -> { app.sounds.back(); step-- }; "skip" -> { app.sounds.back(); end() }; else -> if (step < 4) step++ else end() }; focus.at = "next" }
    override fun back(): Boolean { if (step > 0) { step--; focus.at = "next" } else end(); return true }
    override fun button(b: Btn): Boolean { if (b != Btn.START) return false; app.sounds.back(); end(); return true }

    /** Where the page stood before the tour, and what the frame goes round now. */
    private val was = (app.screen as? HomeScreen)?.scroll?.value ?: 0
    /** The tile of the folder opened last with all its files, while it shows fewer, and how far the page can be scrolled with them. */
    private var whole: Rect? = null; private var wholeMost = 0
    private var framed: List<Pair<Rect, Float>> = emptyList()
    internal fun items(@Suppress("UNUSED_PARAMETER") density: Float): List<Pair<Rect, Float>> = framed
    /** The light around each of them. */
    internal var holes: List<Rect> = emptyList(); private set

    /** One way to show a step: what the frame goes round, with its corners. [moves]: it scrolls with the page. */
    private class Way(val items: List<Pair<Rect, Float>>, val moves: Boolean, val newest: Int = NEWEST, /** How far the page can be scrolled then, when that isn't what it is now. */ val most: Int? = null)
    /** Where everything goes: how far the page is scrolled, the frames, and the card's corner and width. */
    private class Plan(val scroll: Int, val items: List<Pair<Rect, Float>>, val x: Int, val y: Int, val wide: Int, val newest: Int = NEWEST, /** The light ends here: nothing of the header shines. */ val top: Float = 0f)

    /** What this step explains: one item, or several side by side. When not all of it fits beside the card, the next way has less. What scrolls stands where it is with the page at its beginning. */
    private fun ways(density: Float): List<Way> { val h = app.screen as? HomeScreen ?: return emptyList(); val p = h.focus.places; val tile = FireSpec.TILE_RADIUS.value * density; val at = h.view.top - h.begins
        fun page(r: Rect) = r.translate(0f, at)
        fun all(start: String) = p.filterKeys { it.startsWith(start) }.toList().sortedBy { it.first.substringAfter(':').toInt() }.map { page(it.second) }
        fun round(l: List<Rect>) = Rect(l.minOf { it.left }, l.minOf { it.top }, l.maxOf { it.right }, l.maxOf { it.bottom })
        return when (step) {
            // on a low screen the tile and the card don't fit under each other: then the tile shows fewer of the newest files
            0 -> { val r = p["last"]?.let(::page) ?: return emptyList(); if (h.newest == NEWEST || whole?.width != r.width) { whole = r; wholeMost = h.scroll.maxValue }; val all = whole!!; val row = (NEWEST_HIGH.value + 1) * density; val now = h.newestAll
                (if (app.narrow) (now downTo minOf(1, now)).toList() else listOf(now)).map { n -> Way(listOf(all.copy(bottom = all.bottom - (now - n) * row) to tile), true, if (n == now) NEWEST else n, (wholeMost - (now - n) * row).toInt().coerceAtLeast(0)) } }
            1 -> { val l = all("vol:"); listOf(l, l.take(1)).distinct().map { Way(it.map { r -> r to tile }, true) } }
            // the pinned folders are one element: the hole goes round all of them, or round as many rows as fit
            // (held sideways those beside the storages; more of them stand in rows of their own below)
            2 -> { val l = if (app.narrow) all("pin:") else (0..2).mapNotNull { p["pin:$it"]?.let(::page) }; val rows = l.map { it.top }.distinct()
                if (l.isNotEmpty()) rows.indices.reversed().map { n -> Way(listOf(round(l.filter { it.top <= rows[n] }) to tile), true) }
                else p["addpin"]?.let { val moves = !app.narrow || app.small; listOf(Way(listOf((if (moves) page(it) else it) to it.height / 2), moves)) }.orEmpty() }
            3 -> listOf(Way(listOfNotNull(app.hintPlaces["X"]?.takeIf { keys }?.let { Rect(it.left - 3 * density, it.top - 3 * density, /* never on the next key, where that is close */ minOf(it.right + 12 * density, app.nextHint(it) - 2 * density), it.bottom + 3 * density) }).map { it to it.height / 2 }, false))
            else -> listOf(Way(listOfNotNull(p["trash"]).map { it to it.height / 2 }, false)) } }

    /** The first way that shows all of it, clear of the bar, with the card beside it and never on it: 12 from the edges, else 4, and only then a narrower card. [high]: how high the card is at a width. */
    private fun plan(ways: List<Way>, widths: List<Int>, tall: (Int) -> Int, wide: Int, high: Int, density: Float): Plan { for (cw in widths) { val ch = tall(cw); for (w in ways) for (e in listOf(12, 4)) place(w, cw, ch, wide, high, e * density, density)?.let { return it } }
        val cw = widths[0]; return Plan((app.screen as? HomeScreen)?.scroll?.value ?: 0, emptyList(), (wide - cw) / 2, (high - tall(cw)) / 2, cw) }
    private fun place(w: Way, cw: Int, ch: Int, wide: Int, high: Int, edge: Float, density: Float): Plan? { val h = app.screen as? HomeScreen; val air = FireTourSpec.HOLE.value * density
        val low = high - (if (keys) FireSpec.BAR.value * density else 0f) - edge; val gap = 6 * density
        fun hole(l: List<Pair<Rect, Float>>) = Rect(l.minOf { it.first.left }, l.minOf { it.first.top }, l.maxOf { it.first.right }, l.maxOf { it.first.bottom }).inflate(air)
        /** Beside it, above it or below it, or null when there is no room. */
        fun card(o: Rect): Pair<Float, Float>? { val midX = (o.center.x - cw / 2f).coerceIn(edge, maxOf(edge, wide - cw - edge)); val midY = (o.center.y - ch / 2f).coerceIn(edge, maxOf(edge, low - ch))
            return if (wide - edge - cw >= o.right) maxOf(o.right, 0f) to midY else if (o.left - cw >= edge) o.left - cw to midY else if (o.top - ch >= edge) midX to maxOf(edge, o.top - gap - ch) else if (o.bottom + ch <= low) midX to minOf(low - ch, o.bottom + gap) else null }
        if (w.items.isEmpty()) return null; val o = hole(w.items)
            val stands = if (!w.moves || h == null) listOf(0) else { val v = h.view; val most = w.most ?: h.scroll.maxValue
                // as little as possible, then everything as far down as it goes, then as far up
                val from = kotlin.math.ceil(o.bottom - v.bottom - 1f).toInt().coerceAtLeast(0); val to = kotlin.math.floor(o.top + air - v.top + 1f).toInt().coerceAtMost(most); if (from > to) return null
                listOf(was.coerceIn(from, to), from, to) }
            for (s in stands) { val m = o.translate(0f, -s.toFloat()); val (x, y) = card(m) ?: continue; return Plan(if (w.moves) s else h?.scroll?.value ?: 0, w.items.map { it.first.translate(0f, if (w.moves) -s.toFloat() else 0f) to it.second }, Math.round(x), Math.round(y), cw, w.newest,
                // at its beginning the page has 12 of air above the first tile; scrolled, a tile stands right below the header
                if (w.moves && h != null && s > 0) h.view.top else 0f) }
        return null }

    @Composable override fun Draw() { val pal = app.pal; val h = app.screen as? HomeScreen; val d = LocalDensity.current.density
        // the page goes back to where it was, however the tour ends
        DisposableEffect(Unit) { onDispose { h?.let { it.newest = NEWEST; it.scroll.dispatchRawDelta((was - it.scroll.value).toFloat()) } } }
        androidx.compose.ui.layout.SubcomposeLayout(Modifier.fillMaxSize()) { c ->
            val card = subcompose("card") { FireTourCard(names[step], text(step), step, 5, pal, Modifier.widthIn(max = FireTourSpec.CARD_WIDTH)) {
                if (step > 0) Pill(this@Tour, "back", "Back", style = FireButtonStyle.Quiet); if (exists("skip")) Pill(this@Tour, "skip", "Skip tour", style = FireButtonStyle.Quiet); Spacer(Modifier.weight(1f)); Pill(this@Tour, "next", if (step < 4) "Next" else "Open my files", style = FireButtonStyle.Accent) } }
.first()
            // whenever something on the start screen moves, the frame goes along
            h?.focus?.stamp; app.hintStamp; val full = minOf(FireTourSpec.CARD_WIDTH.roundToPx(), c.maxWidth - 24.dp.roundToPx())
            val plan = plan(ways(d), listOf(full, minOf(full, 360.dp.roundToPx())).distinct(), card::maxIntrinsicHeight, c.maxWidth, c.maxHeight, d); framed = plan.items; val shown = card.measure(androidx.compose.ui.unit.Constraints(minWidth = plan.wide, maxWidth = plan.wide))
            val veil = subcompose("veil") { LaunchedEffect(plan.scroll, h?.scroll?.value, plan.newest) { h?.newest = plan.newest; h?.scroll?.scrollTo(plan.scroll) }; val m = FireTourSpec.HOLE.value * d; holes = plan.items.map { (r, _) -> r.inflate(m).let { it.copy(top = maxOf(it.top, plan.top)) } }
                FireTourVeil(pal, plan.items.map { it.first }, holes, plan.items.map { it.second }) }.map { it.measure(androidx.compose.ui.unit.Constraints.fixed(c.maxWidth, c.maxHeight)) }
            layout(c.maxWidth, c.maxHeight) { veil.forEach { it.place(0, 0) }; shown.place(plan.x, plan.y) } }
    }
}
