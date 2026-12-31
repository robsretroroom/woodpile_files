package app.hearth.woodpile.ui

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.Layout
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
    override val hints get() = listOfNotNull(Hint(Btn.A, if (step < 4) "Next" else "Open my files"), if (step > 0) Hint(Btn.B, "Back") else null, if (step == 3) Hint(Btn.X, "Options") else null, if (step < 4) Hint(Btn.START, "Skip tour") else null)
    private fun end() { app.close(this); (app.screen as? HomeScreen)?.let { it.focus.at = it.home() } }
    override fun press(id: String) { when (id) { "back" -> { app.sounds.back(); step-- }; "skip" -> end(); else -> if (step < 4) step++ else end() }; focus.at = "next" }
    override fun back(): Boolean { if (step > 0) { step--; focus.at = "next" } else end(); return true }
    override fun button(b: Btn): Boolean { if (b != Btn.START) return false; end(); return true }

    /** What this step explains, where it stands on the screen: one item, or several side by side. */
    internal fun items(density: Float): List<Pair<Rect, Float>> { val h = app.screen as? HomeScreen ?: return emptyList(); val p = h.focus.places; val tile = FireSpec.TILE_RADIUS.value * density
        fun all(start: String) = p.filterKeys { it.startsWith(start) }.values.toList()
        return when (step) { 0 -> listOfNotNull(p["last"]).map { it to tile }; 1 -> all("vol:").map { it to tile }
            // the pinned folders are one element: the hole goes round all of them
            // (held sideways those beside the storages; more of them stand in rows of their own below)
            2 -> (if (app.narrow) all("pin:") else (0..2).mapNotNull { p["pin:$it"] }).takeIf { it.isNotEmpty() }?.let { l -> listOf(Rect(l.minOf { it.left }, l.minOf { it.top }, l.maxOf { it.right }, l.maxOf { it.bottom }) to tile) } ?: listOfNotNull(p["addpin"]).map { it to it.height / 2 }
            3 -> listOfNotNull(app.hintPlaces["X"]?.let { Rect(it.left - 3 * density, it.top - 3 * density, it.right + 12 * density, it.bottom + 3 * density) }).map { it to it.height / 2 }
            else -> listOfNotNull(p["trash"]).map { it to it.height / 2 } } }

    @Composable override fun Draw() { val pal = app.pal; val d = LocalDensity.current.density; val m = with(LocalDensity.current) { FireTourSpec.HOLE.toPx() }
        // whenever something on the start screen moves, the frame goes along
        val stamp = (app.screen?.focus?.stamp ?: 0) + app.hintStamp; val l = remember(step, stamp) { items(d) }
        val holes = l.map { (r, _) -> Rect(r.left - m, r.top - m, r.right + m, r.bottom + m) }
        FireTourVeil(pal, l.map { it.first }, holes, l.map { it.second })
        val around = if (holes.isEmpty()) null else Rect(holes.minOf { it.left }, holes.minOf { it.top }, holes.maxOf { it.right }, holes.maxOf { it.bottom })
        Layout({ FireTourCard(names[step], text(step), step, 5, pal, Modifier.widthIn(max = FireTourSpec.CARD_WIDTH)) {
            if (step > 0) Pill(this@Tour, "back", "Back", style = FireButtonStyle.Quiet); if (exists("skip")) Pill(this@Tour, "skip", "Skip tour", style = FireButtonStyle.Quiet); Spacer(Modifier.weight(1f)); Pill(this@Tour, "next", if (step < 4) "Next" else "Open my files", style = FireButtonStyle.Accent) } }, Modifier.fillMaxSize()) { ms, c ->
            val edge = 12.dp.roundToPx(); val low = c.maxHeight - (if (app.showsHints) FireSpec.BAR.roundToPx() else 0) - edge
            val p = ms.first().measure(androidx.compose.ui.unit.Constraints(maxWidth = c.maxWidth - 2 * edge, maxHeight = low - edge)); val w = p.width; val h = p.height
            layout(c.maxWidth, c.maxHeight) { val a = around; var x = (c.maxWidth - w) / 2; var y = (low - h) / 2
                if (a != null) { val midY = ((a.top + a.bottom) / 2 - h / 2f).toInt(); val midX = ((a.left + a.right) / 2 - w / 2f).toInt()
                    if (a.bottom > low) { x = midX; y = low - h } else if (c.maxWidth - a.right + m >= w + edge) { x = a.right.toInt(); y = midY } else if (a.left + m >= w + edge) { x = a.left.toInt() - w; y = midY }
                    else if (a.top >= h + 2 * edge) { x = midX; y = a.top.toInt() - h - edge / 2 } else { x = midX; y = a.bottom.toInt() + edge / 2 } }
                p.place(x.coerceIn(edge, maxOf(edge, c.maxWidth - w - edge)), y.coerceIn(edge, maxOf(edge, low - h))) } }
    }
}
