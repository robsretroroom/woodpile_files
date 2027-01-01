package app.hearth.woodpile.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hearth.woodpile.Sort
import app.hearth.woodpile.Words
import app.hearth.woodpile.files.Volume
import app.hearth.woodpile.firelight.*
import java.io.File

fun App.showFolder(d: File, on: File? = null) { overlays.clear(); while (stack.size > 1) stack.removeAt(stack.lastIndex); change { it.copy(lastFolder = d.path) }; open(FolderScreen(this, d, on)) }
fun App.pin(d: File, on: Boolean) { val l = s.pins ?: emptyList(); change { it.copy(pins = if (on) (l - d.path) + d.path else l - d.path) }; say(if (on) "${nameOf(d)} is pinned" else "${nameOf(d)} is no longer pinned") }
/** A pinned folder that got another name stays pinned. */
fun App.repin(from: File, to: File) { val l = s.pins ?: return; if (l.any { it == from.path || it.startsWith(from.path + "/") }) change { it.copy(pins = l.map { p -> if (p == from.path) to.path else if (p.startsWith(from.path + "/")) to.path + p.drop(from.path.length) else p }) } }
/** What is pinned on the first start: the folders most people have, and Hearth's. */
fun App.firstPins() { if (s.pins != null) return; val r = volumes.firstOrNull()?.root ?: return; val l = (listOf("Pictures", "Movies").map { File(r, it) }.filter { it.isDirectory } + hearth.folders().take(1)).let { l -> if (l.size < 3) listOf(File(r, "Download")).filter { it.isDirectory } + l else l }; change { it.copy(pins = l.map { f -> f.path }) } }

/** The files in the tile of the folder opened last, and how high each one is on a narrow screen. */
internal const val NEWEST = 3; internal val NEWEST_HIGH = 38.dp
/** Between the tiles of the first screen, in both directions: they grow only a little. */
internal val SMALL_GAP = 14.dp

/** The start: the folder opened last, the storages, and the pinned folders. */
@Stable
class HomeScreen(app: App) : Layer(app, "last") {
    /** Nothing was pressed here yet: the folder opened last gets the focus as soon as it has been read. */
    private var fresh = true
    private var last by mutableStateOf<Listing?>(null)
    private val counts = mutableStateMapOf<String, String>()
    /** The page, and where on the screen it can be seen: the tour scrolls it to what a card explains. */
    internal val scroll = androidx.compose.foundation.ScrollState(0); internal var view by mutableStateOf(androidx.compose.ui.geometry.Rect.Zero)
    /** Where the page begins right now, measured together with what stands on it. */
    internal var begins = 0f
    /** How many of the newest files the folder opened last shows. Fewer only while the tour explains it on a low screen. */
    internal var newest by mutableIntStateOf(NEWEST); internal val newestAll get() = minOf(NEWEST, last?.entries?.count { !it.folder } ?: 0)
    /** Whether "Trash" in the bar makes room: only under a card of the tour whose hints need its place, never under the last one, which explains it. */
    internal fun trashGives(density: Float): Boolean { val t = app.overlays.lastOrNull() as? Tour ?: return false; app.hintStamp; focus.stamp; if (t.step == 4 || !app.showsHints) return false; val r = focus.places["trash"] ?: return false
        // 20 is the least between the app's button and the hints in the kit's bar
        return t.hints.any { h -> app.hintPlaces[h.btn.name]?.let { it.left < r.right + 20 * density && it.right > r.left && it.top < r.bottom && it.bottom > r.top } == true } }
    val pins get() = app.places().filter { !it.storage }
    fun read() {
        val d = app.s.lastFolder.takeIf { it.isNotEmpty() }?.let(::File)?.takeIf { app.device.there(it) && it.isDirectory } ?: app.volumes.map { File(it.root, "Download") }.firstOrNull { it.isDirectory } ?: pins.firstOrNull()?.dir ?: app.volumes.firstOrNull()?.root ?: return
        val l = Listing(app, d, Sort.NEWEST); last = l; l.read { if (fresh) { fresh = false; focus.at = home() }; settle() }
        val hearths = app.hearth.folders()
        pins.forEach { p -> app.work({ if (p.dir in hearths) "Its folder" else p.dir.list()?.let { l -> val n = l.count { app.s.hidden || !it.startsWith(".") }; if (n == 0) "Empty" else Words.files(n) } ?: "Not there" }) { counts[p.dir.path] = it } }
    }
    /** Without Android's permission there is nothing to show: one sentence and the button that changes it. */
    private val closed get() = !app.grants.files
    /** On a square screen the name, the search button, a running job and the time don't fit in one line: while a job runs the button goes, for Y and the Start menu search too. */
    private val crowded get() = app.running != null && !app.upright && app.size.width < 560.dp
    override fun exists(id: String) = if (closed) id == "allow" || id == "set" else when { id == "search" && crowded -> app.wideRow; id == "last" -> last != null; id.startsWith("vol:") -> id.drop(4).toInt() in app.volumes.indices; id.startsWith("pin:") -> id.drop(4).toInt() in pins.indices; id == "job" -> app.running != null; id == "song.at" || id == "song.play" || id == "song.prev" || id == "song.next" -> app.narrow && app.player.song != null; id == "settings" -> app.wideRow; else -> id in setOf("search", "addpin", "space", "trash") }
    override fun move(dir: Btn): Boolean { fresh = false; return focus.at == "song.at" && app.player.wind(dir) || super.move(dir) }
    override fun home() = if (closed) "allow" else if (last != null) "last" else "vol:0"
    override fun back(): Boolean { app.askClose(); return true }
    override val hints get() = if (closed) listOf(Hint(Btn.A, "Select")) else listOfNotNull(Hint(Btn.A, if (at(focus.at) != null) "Open" else if (focus.at == "song.at" || focus.at == "song.play") (if (app.player.playing) "Pause" else "Play") else "Select"), if (focus.at == "last" || focus.at.startsWith("pin:") || focus.at.startsWith("vol:")) Hint(Btn.X, "Options") else null, Hint(Btn.Y, "Search"), Hint(Btn.START, "Menu"))
    private fun at(id: String): File? = when { id == "last" -> last?.dir; id.startsWith("vol:") -> app.volumes.getOrNull(id.drop(4).toInt())?.root; id.startsWith("pin:") -> pins.getOrNull(id.drop(4).toInt())?.dir; else -> null }
    override fun press(id: String) { if (!closed) at(id)?.let { app.showFolder(it); return }; when (id) {
        "allow" -> app.device.askFiles(); "set" -> app.open(SettingsHome(app))
        "search" -> app.open(SearchScreen(app, null)); "space" -> app.volumes.firstOrNull()?.let { app.open(SpaceScreen(app, it)) }; "trash" -> app.open(TrashScreen(app)); "settings" -> app.open(SettingsHome(app)); "job" -> app.running?.let { app.show(JobWindow(app, it)) }
        "song.play", "song.at" -> app.player.toggle(); "song.prev" -> app.player.previous(); "song.next" -> app.player.next()
        "addpin" -> app.open(TwoSides(app, emptyList(), false, "Pin a folder", "Pin") { app.pin(it, true) }) } }
    override fun button(b: Btn): Boolean { if (closed) return false; when (b) { Btn.X -> return options(focus.at)
        Btn.Y -> app.open(SearchScreen(app, null)); Btn.START -> app.show(StartMenu(app, this)); else -> return false }; return true }
    /** Holding a folder or a storage does the same as X. */
    override fun holds(id: String) = !closed && at(id) != null
    override fun hold(id: String) { options(id) }
    private fun options(id: String): Boolean { val d = at(id) ?: return false; val v = app.volumes.firstOrNull { it.root == d }; val p = d.path in (app.s.pins ?: emptyList())
            app.show(ItemMenu(app, app.nameOf(d), if (v != null) null else app.volumeOf(d)?.let { "Folder, on " + (if (it.card) "the ${it.name}" else it.name.replaceFirstChar { c -> c.lowercase() }) }, listOf(Opt("Open", FireIcons.folder) { app.showFolder(d) },
                if (v != null) Opt("Free up space", FireIcons.biggest) { app.open(SpaceScreen(app, v)) } else Opt(if (p) "Unpin" else "Pin", FireIcons.bookmark) { app.pin(d, !p) }, Opt("Details", FireIcons.system) { app.show(Details(app, d)) }), id)); return true }

    @Composable override fun Draw() {
        val pal = app.pal; LaunchedEffect(app.changes, app.s.pins, app.s.lastFolder) { read() }
        if (closed) { Frame(this, header = { FireHeader(side = app.side, right = { Clock(title = "Woodpile", before = 46.dp) }) { FireMark(FireApp.Woodpile, pal, 34.dp, label = null); FireScreenTitle("Woodpile", pal) } }) {
            FireStateScreen("Woodpile can’t see your files yet", "Android asks for it on its own page. Nothing is uploaded.", pal, Modifier.weight(1f), mark = { FireDimMark(FireApp.Woodpile, pal) }) { Pill(this@HomeScreen, "set", "Settings"); Pill(this@HomeScreen, "allow", "Allow access", style = FireButtonStyle.Accent) } }; return }
        var room by remember { mutableStateOf<Int?>(null) }
        Frame(this, header = { FireHeader(side = app.side, right = { if (app.wideRow) { Round(this@HomeScreen, "settings", FireIcons.settings, "Settings"); Round(this@HomeScreen, "trash", FireIcons.trash, "Trash") } else if (!crowded) Round(this@HomeScreen, "search", FireIcons.search, "Search"); Clock(title = "Woodpile", before = 46.dp, onRoom = { if (room != it) room = it }) }) { FireMark(FireApp.Woodpile, pal, 34.dp, label = null); FireScreenTitle("Woodpile", pal, size = titleSize("Woodpile", room)) } },
            left = { FireBarButton("Trash", FireIcons.trash, pal, lit("trash"), Modifier.drawWithContent { if (!trashGives(density)) drawContent() }.item(this@HomeScreen, "trash", "Trash"), animate = app.animate) },
            wide = { Wide(this@HomeScreen, "addpin", "Pin a folder"); Wide(this@HomeScreen, "space", "Free up space") }, end = { WideSearch(this@HomeScreen) }) {
            val gap = FireSpec.GAP; val p = pins
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) { val row = tiles(constraints.maxHeight, app.volumes.size, p.size)
            Column(Modifier.fillMaxSize().onGloballyPositioned { view = placeOf(it) }.fireListFade(scroll).verticalScroll(scroll).onGloballyPositioned { begins = placeOf(it).top }.padding(horizontal = app.side).padding(vertical = FireSpec.EDGE), Arrangement.spacedBy(SMALL_GAP)) {
                if (!app.narrow) {
                    Row(Modifier.fillMaxWidth().height(row), Arrangement.spacedBy(gap)) {
                        Last(Modifier.weight(0.94f).fillMaxHeight())
                        Column(Modifier.weight(1f).fillMaxHeight(), Arrangement.spacedBy(SMALL_GAP)) {
                            app.volumes.take(2).forEachIndexed { i, v -> Vol(i, v, Modifier.weight(0.8f)) }
                            if (p.isNotEmpty()) Row(Modifier.weight(1f), Arrangement.spacedBy(SMALL_GAP)) { p.take(3).forEachIndexed { i, x -> Pinned(i, x, Modifier.weight(1f).fillMaxHeight()) }; repeat(3 - p.size.coerceAtMost(3)) { Spacer(Modifier.weight(1f)) } }
                        }
                    }
                    app.volumes.drop(2).forEachIndexed { i, v -> Vol(i + 2, v, Modifier.height(76.dp)) }
                    p.drop(3).chunked(6).forEachIndexed { r, l -> Row(Modifier.fillMaxWidth().height(96.dp), Arrangement.spacedBy(SMALL_GAP)) { l.forEachIndexed { i, x -> Pinned(3 + r * 6 + i, x, Modifier.weight(1f).fillMaxHeight()) }; repeat(6 - l.size) { Spacer(Modifier.weight(1f)) } } }
                    Actions()
                } else {
                    Last(Modifier.fillMaxWidth()); app.volumes.forEachIndexed { i, v -> Vol(i, v, Modifier.height(78.dp)) }
                    p.chunked(2).forEachIndexed { r, l -> Row(Modifier.fillMaxWidth().height(92.dp), Arrangement.spacedBy(SMALL_GAP)) { l.forEachIndexed { i, x -> Pinned(r * 2 + i, x, Modifier.weight(1f).fillMaxHeight()) }; if (l.size == 1) Spacer(Modifier.weight(1f)) } }
                    if (app.small) Actions()
                }
            } }
            if (app.narrow && app.player.song != null) Box(Modifier.padding(horizontal = app.side).padding(bottom = FireSpec.EDGE)) { SongStrip(this@HomeScreen) }
        }
    }

    /** How high the row of tiles is on a wide screen: 272. Where the whole page would be too long by no more than 12, it gives that up, so nothing scrolls by a few pixels. [room]: the height there is, in pixels. */
    @Composable private fun tiles(room: Int, storages: Int, pinned: Int): Dp = with(LocalDensity.current) { val gap = SMALL_GAP.roundToPx(); val most = 272.dp.roundToPx()
        val more = (storages - 2).coerceAtLeast(0) * (76.dp.roundToPx() + gap) + (pinned - 3).coerceAtLeast(0).let { (it + 5) / 6 } * (96.dp.roundToPx() + gap)
        val over = FireSpec.EDGE.roundToPx() + most + more + gap + 44.dp.roundToPx() + FireSpec.EDGE.roundToPx() - room
        (if (over in 1..12.dp.roundToPx()) most - over else most).toDp() }

    @Composable private fun ColumnScope.Actions() = Row(Modifier.align(Alignment.CenterHorizontally), Arrangement.spacedBy(12.dp)) { Pill(this@HomeScreen, "addpin", "Pin a folder", Modifier.follow(this@HomeScreen, "addpin")); Pill(this@HomeScreen, "space", "Free up space", Modifier.follow(this@HomeScreen, "space")) }

    /** A tile: glass that grows a little and turns cream with the focus. */
    @OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
    @Composable private fun Tile(id: String, name: String, m: Modifier, content: @Composable ColumnScope.(Boolean) -> Unit) {
        val pal = app.pal; val lit = lit(id); val shape = RoundedCornerShape(FireSpec.TILE_RADIUS); val into = remember { BringIntoViewRequester() }
        if (lit) LaunchedEffect(Unit) { into.bringIntoView() }
        Column(m.bringIntoViewRequester(into).fireFocus(lit, FireFocusKind.Grow, FireSpec.TILE_RADIUS, pal, app.animate).clip(shape).fireFocusFill(lit, pal, shape, app.animate, Modifier.fireGlass(pal, shape)).item(this, id, name).padding(horizontal = if (id.startsWith("pin:")) 12.dp else 18.dp, vertical = 14.dp)) { content(lit) }
    }
    @Composable private fun Last(m: Modifier) { val l = last; val pal = app.pal; val v = l?.dir?.let { app.volumeOf(it) }
        Tile("last", l?.dir?.let { "Last opened, " + app.nameOf(it) } ?: "", m) { lit -> if (l == null) return@Tile
            val fg = fireInk(lit, pal.onFocus, pal.text, app.animate); val sub = fireInk(lit, pal.onFocusSub, pal.sub, app.animate); val now = app.device.now()
            Caps("Last opened" + if (v != null && v.root != l.dir) " · ${v.name}" else "", fireInk(lit, pal.onFocusAccent, pal.accentText, app.animate)); Spacer(Modifier.height(6.dp)); Title(app.nameOf(l.dir), color = fg, modifier = Modifier.fireLongName(lit, app.animate))
            val new = l.entries.count { !it.folder && Words.daysAgo(it.time, now) == 0 }
            Txt((if (l.files > 0) Words.files(l.files) else if (l.folders > 0) Words.folders(l.folders) else if (l.ready) "Empty" else "") + if (new > 0) " · $new new today" else "", FireType.SMALL, sub)
            if (!app.narrow) Spacer(Modifier.weight(1f)) else Spacer(Modifier.height(10.dp))
            l.entries.filter { !it.folder }.take(newest).forEach { e -> Box(Modifier.fillMaxWidth().height(1.dp).background(if (lit) pal.onFocusSub.copy(alpha = 0.3f) else pal.line))
                Row(Modifier.fillMaxWidth().height(if (app.narrow) NEWEST_HIGH else 34.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) { FireEmberDot(true, if (lit) pal.copy(ember = pal.onFocusAccent, emberGlow = androidx.compose.ui.graphics.Color.Transparent) else pal); Box(Modifier.weight(1f)) { FileName(e.name, fireText(FireType.BODY, androidx.compose.ui.graphics.Color.Unspecified), fg) }; Txt(Words.size(e.size), FireType.SMALL, sub) } }
        } }
    @Composable private fun Vol(i: Int, v: Volume, m: Modifier) { val pal = app.pal; val total = app.device.total(v); val free = app.device.free(v)
        Tile("vol:$i", v.name, m.fillMaxWidth()) { lit -> val sub = fireInk(lit, pal.onFocusSub, pal.sub, app.animate)
            Row(Modifier.fillMaxWidth().weight(1f), verticalAlignment = Alignment.CenterVertically) { Title(v.name, FireType.CARD_TITLE_NARROW, fireInk(lit, pal.onFocus, pal.text, app.animate), Modifier.weight(1f)); Txt(free(free, total), FireType.SMALL, sub) }
            FireBarTrack(if (total > 0) 1f - free.toFloat() / total else 0f, if (lit) pal.copy(accent = pal.onFocusAccent) else pal, (if (lit) pal.onFocus else pal.text).copy(alpha = 0.16f)) } }
    /** "41 GB free of 128", with the size the storage was sold with. */
    private fun free(f: Long, t: Long): String { val g = t / 1e9; val sold = listOf(16, 32, 64, 128, 256, 512, 1024, 2048).firstOrNull { it >= g * 0.98 && it <= g * 1.25 }; return "${Words.size(f)} free of ${sold ?: Math.round(g)}" + if (f < 1_000_000_000) " GB" else "" }
    @Composable private fun Pinned(i: Int, p: Place, m: Modifier) { val pal = app.pal; Tile("pin:$i", p.name, m) { lit -> Title(p.name, FireType.CARD_TITLE_NARROW, fireInk(lit, pal.onFocus, pal.text, app.animate), Modifier.fireLongName(lit, app.animate)); Spacer(Modifier.weight(1f)); Txt(counts[p.dir.path].orEmpty(), FireType.SMALL, fireInk(lit, pal.onFocusSub, pal.sub, app.animate)) } }
}
