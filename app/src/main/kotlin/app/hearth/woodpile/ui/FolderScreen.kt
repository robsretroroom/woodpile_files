package app.hearth.woodpile.ui

import androidx.compose.ui.layout.layout
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hearth.woodpile.Kind
import app.hearth.woodpile.Sort
import app.hearth.woodpile.Words
import app.hearth.woodpile.archive.Archives
import app.hearth.woodpile.firelight.*
import coil.compose.AsyncImage
import coil.request.ImageRequest
import java.io.File

/** The folders along the top: the pinned ones, a line, and the storages. */
data class Place(val name: String, val dir: File, val storage: Boolean)
fun App.places(): List<Place> = (s.pins ?: emptyList()).map(::File).filter { volumeOf(it) != null }.map { Place(PinNames.of(it, this), it, false) } + volumes.map { Place(it.name, it.root, true) }

@Stable
class FolderScreen(app: App, start: File, focusOn: File? = null) : Layer(app, "f:0") {
    var list by mutableStateOf(Listing(app, start)); private set
    val dir get() = list.dir
    /** Where one came from inside this screen, with the item that had the focus there. */
    private val before = ArrayList<Pair<File, String>>()
    val marks = mutableStateListOf<File>()
    val marking get() = marks.isNotEmpty()
    private var wanted: File? = focusOn
    val columns get() = if (app.narrow) 3 else 5

    val grid: Boolean get() = app.s.grids[dir.path] ?: list.entries.let { l -> val p = l.count { it.kind == Kind.PICTURE || it.kind == Kind.VIDEO }; p > 0 && p * 2 > l.size }
    /** The headings of the grid, and which items stand in each line. */
    data class Group(val title: String, val note: String, val lines: List<IntRange>)
    val groups: List<Group> by derivedStateOf {
        val l = list.entries; if (!grid || l.isEmpty()) emptyList() else {
            val byDay = list.sort == Sort.NEWEST || list.sort == Sort.OLDEST; val out = ArrayList<Group>(); var i = 0; val now = app.device.now()
            fun key(e: Entry) = if (e.folder && app.s.foldersFirst) "Folders" else if (byDay) Words.day(e.time, now) else "Files"
            while (i < l.size) { val k = key(l[i]); var j = i; while (j < l.size && key(l[j]) == k) j++; val n = j - i
                val word = if (k == "Folders") Words.folders(n) else if (l.subList(i, j).all { it.kind == Kind.PICTURE }) if (n == 1) "1 picture" else "${Words.count(n)} pictures" else Words.files(n)
                out += Group(k, word, (i until j).chunked(columns).map { it.first()..it.last() }); i = j }
            out
        }
    }
    private val lines: List<IntRange> by derivedStateOf { if (grid) groups.flatMap { it.lines } else List(list.entries.size) { it..it } }
    /** The place of a line in the lazy list, when a heading stands above each group. */
    private fun lazyOf(line: Int): Int { if (!grid) return line; var n = line; groups.forEachIndexed { g, x -> if (n < x.lines.size) return line + g + 1; n -= x.lines.size }; return line }
    override val rows = Rows("f", lazy = ::lazyOf) { lines }

    init { list.read(::placed) }

    private fun placed() { wanted?.let { w -> val i = list.entries.indexOfFirst { it.file == w }; if (i >= 0) focus.at = rows.id(i); wanted = null }; marks.removeAll { m -> list.entries.none { it.file == m } }; if (app.top === this) settle() else settle() }
    fun reread() = list.read(::placed)
    /** After copying or moving: the focus goes to what arrived, when it is in here. */
    fun goTo(f: File?) { if (f != null && f.parentFile == dir) { wanted = f; reread() } }

    fun enter(d: File, on: File? = null) { before += dir to focus.at; go(d, on) }
    private fun go(d: File, on: File?) {
        marks.clear(); wanted = on; list = Listing(app, d); rows.last = 0; focus.at = "f:0"; app.scope.let { }
        list.read(::placed); app.change { it.copy(lastFolder = d.path) }
    }
    fun entry(id: String = focus.at): Entry? = rows.index(id)?.let { list.entries.getOrNull(it) }
    val current: Entry? get() = entry() ?: list.entries.getOrNull(rows.last)

    private val tabs get() = app.places()
    val tabOpen: Int get() = tabs.indices.filter { i -> (dir.path + "/").startsWith(tabs[i].dir.path + "/") }.maxByOrNull { tabs[it].dir.path.length } ?: -1

    override val reading get() = !list.ready
    override val busy get() = !list.ready
    /** The folder was read, and nothing is in it. */
    private val nothing get() = list.ready && !list.gone && list.entries.isEmpty()
    private val winds get() = focus.at == "song.at"
    override fun exists(id: String) = when {
        rows.index(id) != null -> rows.index(id)!! < list.entries.size
        id.startsWith("tab:") -> !app.narrow && id.drop(4).toInt() in tabs.indices
        id.startsWith("way:") -> !app.narrow && id.drop(4).toInt() < app.wayTo(dir).size - 1
        id.startsWith("more:") -> app.wideRow && !marking
        id == "search" -> !app.narrow || app.wideRow && !marking; id == "back" -> app.narrow
        id == "all" -> app.narrow && marking; id == "new" || id == "sort" -> app.wideRow && !marking
        id == "view" -> !app.narrow || !marking; id == "dots" -> app.wideRow && marking; id in listOf("copy", "move", "share", "delete") -> app.narrow && marking
        id == "again" || id == "leave" -> list.gone; id == "make" -> nothing
        id == "song.at" || id == "song.prev" || id == "song.play" || id == "song.next" -> showsSong
        else -> false
    }
    override fun home() = if (list.entries.isNotEmpty()) "f:0" else if (list.gone) "again" else if (nothing) "make" else if (app.narrow) "back" else "tab:" + tabOpen.coerceAtLeast(0)
    val showsSong get() = app.player.song != null && !marking

    override val hints: List<Hint> get() = when {
        marking -> listOf(Hint(Btn.A, if (entry() == null) "Select" else if (entry()!!.file in marks) "Unmark" else "Mark"), Hint(Btn.X, "Options"), Hint(Btn.Y, if (marks.size == list.entries.size) "None" else "All"), Hint(Btn.B, "Stop marking"))
        else -> listOfNotNull(
            if (list.entries.isEmpty()) null else if (current?.kind == Kind.MUSIC && app.player.song != null) Hint(Btn.L2, "Song", Btn.R2) else if (list.sort == Sort.NEWEST || list.sort == Sort.OLDEST) Hint(Btn.L2, "Day", Btn.R2) else if (list.sort == Sort.NAME) Hint(Btn.L2, "Letter", Btn.R2) else null,
            // the tabs stand only on a wide screen, with their keys beside them
            if (app.narrow && tabs.size > 1) Hint(Btn.L1, "Folder", Btn.R1) else null,
            Hint(Btn.A, if (focus.at == "song.at" || focus.at == "song.play" || entry() != null && entry()!!.file == app.player.song) (if (app.player.playing) "Pause" else "Play") else if (entry() != null) "Open" else "Select"),
            if (list.gone) null else Hint(Btn.X, "Options"), if (list.entries.isEmpty()) null else Hint(Btn.Y, "Mark"), Hint(Btn.START, "Menu"), Hint(Btn.B, "Back"),
        )
    }

    override fun press(id: String) {
        when {
            id.startsWith("more:") -> { focus.at = "f:" + id.drop(5); options() }
            id.startsWith("tab:") -> tabs.getOrNull(id.drop(4).toInt())?.let { enter(it.dir) }
            id.startsWith("way:") -> app.wayTo(dir).getOrNull(id.drop(4).toInt())?.let { (_, f) -> enter(f, app.wayTo(dir).getOrNull(id.drop(4).toInt() + 1)?.second) }
            id == "search" -> app.open(SearchScreen(app, dir))
            id == "back" -> { app.sounds.back(); back() }
            id == "again" -> { app.refresh(); reread() }; id == "leave" -> { app.sounds.back(); back() }
            id == "new" || id == "make" -> newFolder(); id == "sort" -> app.show(SortMenu(app, list))
            id == "view" -> turnView()
            id == "all" -> all(); id == "dots" -> options()
            id == "copy" || id == "move" -> app.open(TwoSides(app, marks.toList(), id == "move"))
            id == "share" -> share(marks.toList()); id == "delete" -> app.askTrash(marks.toList()) { marks.clear() }
            id == "song.prev" -> app.player.previous(); id == "song.next" -> app.player.next(); id == "song.play" || id == "song.at" -> app.player.toggle()
            else -> entry(id)?.let { e -> if (marking) mark(e) else openEntry(e) }
        }
    }
    /** What the folder shows now, as the Start menu and a screen reader say it. */
    val viewWord get() = if (grid) "Pictures" else "List"
    fun turnView() { val g = !grid; val e = entry()?.file; app.change { it.copy(grids = it.grids + (dir.path to g)) }; e?.let { wanted = it; reread() } }
    fun newFolder() = app.show(NameQuestion(app, "New folder", "", "Name of the folder") { n -> app.work({ runCatching { app.mover.newFolder(dir, n) } }) { r -> r.onSuccess { wanted = it; app.refresh() }.onFailure { app.say(nameTrouble(it, n), false) } } })
    fun share(l: List<File>) { if (l.any { it.isDirectory }) app.say("Folders can’t be shared. Pack them first", null) else if (!app.device.share(l)) app.say("No app takes this", null) }

    fun openEntry(e: Entry) {
        if (e.folder) { enter(e.file); return }
        openFile(app, e.file, list.entries.filter { !it.folder }.map { it.file })
    }
    fun mark(e: Entry) { if (marks.remove(e.file)) app.sounds.back() else marks += e.file }
    /** On the line of a song left and right wind it. */
    override fun move(dir: Btn): Boolean = if (winds && app.player.wind(dir)) true else super.move(dir)
    override fun goesBack(id: String) = id == "back" || id == "leave"
    fun all() { if (marks.size == list.entries.size) marks.clear() else { marks.clear(); marks.addAll(list.entries.map { it.file }) } }
    override fun holds(id: String) = entry(id) != null
    override fun hold(id: String) { entry(id)?.let(::mark) }
    fun options() { if (marking) app.show(OptionsMenu(app, marks.toList(), this)) else current?.let { app.show(OptionsMenu(app, listOf(it.file), this)) } ?: app.show(OptionsMenu(app, emptyList(), this)) }

    override fun button(b: Btn): Boolean {
        when (b) {
            Btn.X -> if (list.gone) return false else options()
            Btn.Y -> if (marking) all() else current?.let { if (rows.index(focus.at) == null) focus.at = rows.id(rows.last); mark(it) } ?: return false
            Btn.L1, Btn.R1 -> { val t = tabs; if (t.isEmpty()) return false; val n = tabOpen; val i = if (n < 0) 0 else (n + (if (b == Btn.L1) -1 else 1)).mod(t.size); before.clear(); before += dir to focus.at; go(t[i].dir, null); if (before.size > 1) before.removeAt(0) }
            Btn.L2, Btn.R2 -> { if (current?.kind == Kind.MUSIC && app.player.song != null) { if (b == Btn.L2) app.player.previous() else app.player.next() } else return leap(b == Btn.R2) }
            Btn.START -> app.show(StartMenu(app, this))
            else -> return false
        }
        return true
    }
    /** To the next day, letter or size. */
    private fun leap(on: Boolean): Boolean {
        val l = list.entries; if (l.isEmpty()) return false; val now = app.device.now()
        fun key(e: Entry) = if (e.folder && app.s.foldersFirst) "" else when (list.sort) { Sort.NAME -> e.name.first().uppercase(); Sort.BIGGEST -> (e.size.toString().length).toString(); else -> Words.day(e.time, now) }
        val at = rows.index(focus.at) ?: rows.last; val k = key(l[at.coerceIn(l.indices)])
        var i = at
        if (on) { while (i < l.size && key(l[i]) == k) i++; if (i >= l.size) i = l.lastIndex } else { while (i > 0 && key(l[i - 1]) == k) i--; if (i == at && i > 0) { i--; val p = key(l[i]); while (i > 0 && key(l[i - 1]) == p) i-- } }
        if (i == at && focus.at == rows.id(i)) return false
        focus.at = rows.id(i); return true
    }
    override fun back(): Boolean {
        if (marking) { marks.clear(); return true }
        if (before.isNotEmpty()) { val (d, id) = before.removeAt(before.lastIndex); val from = dir; go(d, null); rows.index(id)?.let { rows.last = it }; focus.at = id; wanted = from.takeIf { it.parentFile == d }; return true }
        app.goHome(); return true
    }

    @Composable
    override fun Draw() {
        val pal = app.pal
        LaunchedEffect(app.changes, list) { if (app.changes > 0) { if (list.ready) wanted = wanted ?: entry()?.file; reread() } }
        LaunchedEffect(app.s.hidden, app.s.foldersFirst, list.sort) { if (list.ready) { val e = entry()?.file; list.read { e?.let { x -> list.entries.indexOfFirst { it.file == x }.takeIf { it >= 0 }?.let { focus.at = rows.id(it) } }; settle() } } }
        LaunchedEffect(columns, grid) { settle() }
        val size = LocalSize.current; val panel = size.width >= 760.dp
        if (app.narrow) Phone() else Frame(this, header = {
            FireHeader(side = app.side, right = { Round(this@FolderScreen, "search", FireIcons.search, "Search"); Clock() }) {
                FireMark(FireApp.Woodpile, pal, 34.dp, label = null)
                val t = tabs; val keys = app.showsHints
                FireScrollTabs(t.mapIndexed { i, p -> FireScrollTab("$i", p.name, lineBefore = p.storage && i > 0 && !t[i - 1].storage) }, "$tabOpen", pal, Modifier.weight(1f, false), state = tabsPlace(tabOpen), maxWidth = null, keys = keys, animate = app.animate,
                    onL1 = { app.press(Btn.L1) }, onR1 = { app.press(Btn.R1) }) { i, tab, on -> FireScrollTabLabel(tab, on, lit("tab:$i"), pal, app.animate, Modifier.item(this@FolderScreen, "tab:$i", tab.label)) }
            }
        }, left = { ViewButton() }) {
            if (!grid || panel.not() || nothing) Row(Modifier.fillMaxWidth().padding(horizontal = app.side + 6.dp).height(32.dp), verticalAlignment = Alignment.CenterVertically) { Way(Modifier.weight(1f)); Txt(summary(), FireType.SMALL, pal.sub) }
            if (list.gone || nothing) Bare(Modifier.weight(1f)) else if (grid) Grid(Modifier.weight(1f)) else Row(Modifier.weight(1f).padding(horizontal = app.side).padding(bottom = FireSpec.EDGE), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                Rowss(Modifier.weight(1f).fillMaxHeight())
                if (panel) Column(Modifier.width(244.dp).fillMaxHeight()) { if (showsSong && current?.kind != Kind.PICTURE && current?.kind != Kind.VIDEO) SongPanel(this@FolderScreen) else current?.takeIf { !marking }?.let { Preview(it) } ?: if (marking) MarkedPanel() else Unit }
            }
        }
    }

    @Composable private fun ViewButton() = Round(this, "view", if (grid) FireIcons.list else FireIcons.grid, "View: $viewWord")

    /** Nothing in here, or the storage is out. */
    @Composable private fun Bare(m: Modifier) = if (list.gone) State("This storage is not there", "The SD card may be out. Nothing was deleted.", m, FireIcons.save) { Pill(this@FolderScreen, "again", "Try again"); Pill(this@FolderScreen, "leave", "Back") }
        else State("Nothing in here", "This folder is empty.", m, FireIcons.folder) { Pill(this@FolderScreen, "make", "New folder") }

    /** Beside the folder's [name], in a header [wide] pixels wide: the longest that fits whole. With a controller the place, the number of files and the order; without one the order stands on its button. */
    @Composable private fun longest(name: String, wide: Int): String? { val place = app.wayTo(dir).dropLast(1).lastOrNull()?.first; val ask = androidx.compose.ui.text.rememberTextMeasurer(); val serif = fireTitle(FireType.SCREEN_TITLE, app.pal.text); val sans = fireText(FireType.BODY, app.pal.sub)
        fun long(t: String, s: androidx.compose.ui.text.TextStyle) = ask.measure(t, s, softWrap = false, maxLines = 1).size.width
        // as FireScreenTitle stands: the arrow (44), 12, the name, 14, and this; 2 pixels for what is rounded
        val room = wide - with(androidx.compose.ui.platform.LocalDensity.current) { (44.dp + 12.dp + 14.dp).toPx() } - 2 - long(name, serif)
        return listOfNotNull(if (app.wideRow) null else listOfNotNull(place, summary().ifEmpty { null }).joinToString(", "), listOfNotNull(place, amount()).joinToString(", "), place ?: "").firstOrNull { it.isNotEmpty() && long(it, sans) <= room } }

    /** "23 files", or null before they are counted. */
    private fun amount(): String? { val l = list; return if (!l.ready || l.gone) null else if (l.files > 0) Words.files(l.files) else if (l.folders > 0) Words.folders(l.folders) else null }

    private fun summary(): String { val l = list; if (marking) return "${marks.size} marked, ${Words.size(l.entries.filter { it.file in marks }.sumOf { it.size })}"; val n = amount() ?: return ""; return n + if (l.entries.size > 1) ", " + l.sort.words.replaceFirstChar { it.lowercase() } else "" }

    @Composable
    private fun Way(m: Modifier) {
        val w = app.wayTo(dir); val pal = app.pal
        Row(m.padding(end = 12.dp), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
            w.takeLast(4).forEachIndexed { k, (n, _) -> val i = k + w.size - minOf(4, w.size); val last = i == w.lastIndex; val lit = lit("way:$i"); val shape = RoundedCornerShape(50)
                if (k > 0) FireIcon(FireIcons.forward, pal.sub, size = 12.dp)
                // as high as a finger needs, and drawn as small as before
                Txt(n, FireType.SMALL, if (lit) pal.onFocus else if (last) pal.text else pal.sub, (if (last) Modifier else Modifier.reach(40.dp).item(this@FolderScreen, "way:$i", n).height(40.dp).wrapContentHeight()).fireFocus(lit, FireFocusKind.Dense, 12.dp, pal, app.animate).clip(shape).fireFocusFill(lit, pal, shape, app.animate).padding(horizontal = 6.dp, vertical = 2.dp).weight(1f, false))
            }
        }
    }

    @Composable
    fun Rowss(m: Modifier) {
        val l = list; val now = app.device.now(); val h24 = app.device.h24()
        Follow(this, rows, app.animate)
        Box(m.card(app).padding(horizontal = 6.dp)) {
            LazyColumn(Modifier.fillMaxSize().fireListFade(rows.state), rows.state, contentPadding = LIST_PAD) {
                items(l.entries.size, key = { l.entries[it].file.path }) { i -> val e = l.entries[i]; val id = rows.id(i)
                    if (e.folder) LaunchedEffect(e.file) { l.count(e) }
                    val n = if (e.folder) l.counts[e.file.path].orEmpty() else Words.size(e.size); val d = Words.date(e.time, now, h24)
                    FileRow(this@FolderScreen, id, e.name, e.kind.icon, Modifier.item(this@FolderScreen, id), sub = listOf(n, d).filter { it.isNotEmpty() }.joinToString(" · "), middle = d, right = n, picked = if (marking) e.file in marks else null, playing = e.file == app.player.song,
                        trailing = if (app.wideRow && !marking) ({ RowDots(this@FolderScreen, "more:$i", "Options of ${e.name}", lit(id)) }) else null)
                }
            }
        }
    }

    @Composable
    private fun Grid(m: Modifier) {
        val pal = app.pal; val l = list; val gap = 14.dp
        Follow(this, rows, app.animate)
        LazyColumn(m.fillMaxWidth().fireListFade(rows.state), rows.state, contentPadding = PaddingValues(start = app.side, end = app.side, top = FireSpec.EDGE, bottom = FireSpec.EDGE)) {
            groups.forEach { g ->
                item(key = "h" + g.title) { Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp).padding(bottom = 8.dp)) { Caps(g.title, pal.text, Modifier.weight(1f)); val c = current; val here = c != null && rows.index(focus.at)?.let { i -> g.lines.any { i in it } } == true
                    FileName(if (here) "${c!!.name}, ${if (c.folder) "folder" else Words.size(c.size)}" else g.note, fireText(FireType.SMALL, androidx.compose.ui.graphics.Color.Unspecified), pal.sub) } }
                items(g.lines.size, key = { l.entries.getOrNull(g.lines[it].first)?.file?.path ?: "x$it" }) { n -> val r = g.lines[n]
                    Row(Modifier.fillMaxWidth().padding(bottom = gap), Arrangement.spacedBy(gap)) {
                        for (i in r) { val e = l.entries.getOrNull(i) ?: continue; val id = rows.id(i)
                            FirePictureTile(pal, lit(id), e.file in marks, Modifier.weight(1f).aspectRatio(1.44f).item(this@FolderScreen, id, e.name), radius = 14.dp, animate = app.animate) { Thumb(e, lit = lit(id) && app.animate) } }
                        repeat(columns - r.count()) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }

    @Composable
    private fun Preview(e: Entry) {
        val pal = app.pal; val now = app.device.now(); val pic = e.kind == Kind.PICTURE || e.kind == Kind.VIDEO
        var late by remember { mutableStateOf(e) }
        LaunchedEffect(e) { if (app.animate) kotlinx.coroutines.delay(120); late = e }
        Box(Modifier.fillMaxWidth().aspectRatio(1.5f).clip(RoundedCornerShape(FireSpec.CARD_RADIUS)).then(if (pic) Modifier else Modifier.card(app, FireSpec.CARD_RADIUS)), contentAlignment = Alignment.Center) {
            if (pic) Thumb(late, 480) else FireIcon(e.kind.icon, pal.sub, size = 56.dp, stroke = 1.4f)
        }
        val facts by produceState<Pair<String, String>?>(null, e.file) { value = null; value = kotlinx.coroutines.withContext(app.io) { Facts.of(app, e) } }
        Column(Modifier.padding(start = 4.dp, top = 14.dp), Arrangement.spacedBy(10.dp)) {
            Row { Fact("Kind", Kind.words(e.name).takeIf { !e.folder } ?: "Folder", Modifier.weight(1f)); Fact("Size", if (e.folder) list.counts[e.file.path].orEmpty() else Words.size(e.size), Modifier.weight(1f)) }
            Row { facts?.let { Fact(it.first, it.second, Modifier.weight(1f)) }; Fact("Changed", Words.date(e.time, now, app.device.h24()), Modifier.weight(1f)); if (facts == null) Spacer(Modifier.weight(1f)) }
        }
    }
    @Composable
    private fun Fact(k: String, v: String, m: Modifier) = Column(m) { Txt(k, FireType.SMALL, app.pal.sub); Txt(v, FireType.BODY) }
    @Composable
    private fun MarkedPanel() = Column(Modifier.fillMaxWidth().card(app).padding(20.dp), Arrangement.spacedBy(6.dp)) { Title("${marks.size} marked"); Txt(Words.size(list.entries.filter { it.file in marks }.sumOf { it.size }), FireType.BODY, app.pal.sub); marks.takeLast(6).forEach { FileName(it.name, fireText(FireType.SMALL, androidx.compose.ui.graphics.Color.Unspecified), app.pal.sub) } }

    @Composable
    private fun Phone() {
        val pal = app.pal
        val name = if (marking) "${marks.size} marked" else app.nameOf(dir); var left by remember { mutableStateOf<Int?>(null) }; val size = titleSize(name, left)
        Frame(this, header = {
            FireHeader(side = app.side, right = { if (marking) Pill(this@FolderScreen, "all", if (marks.size == list.entries.size) "None" else "All")
                // without a controller there is no X and no Start: a finger finds here what only they lead to
                if (app.wideRow) { if (marking) Round(this@FolderScreen, "dots", FireIcons.more, "Options of ${marks.size} marked") else ViewButton() }; Clock(title = name, onRoom = { if (left != it) left = it }) }) {
                val title: @Composable (String?) -> Unit = { sub -> FireScreenTitle(name, pal, sub = sub, onBack = { app.touch { app.sounds.back(); back() } }, backFocused = lit("back"), backModifier = Modifier.item(this@FolderScreen, "back"), animate = app.animate, size = size, fileName = !marking) }
                val much = if (marking) Words.size(list.entries.filter { it.file in marks }.sumOf { it.size }) else null
                // beside the time or "View" there is less room: the longest that fits whole
                BoxWithConstraints { title(much ?: longest(name, constraints.maxWidth)) }
            }
        }, left = if (marking) null else ({ ViewButton() }), keep = marking, wide = {
            if (marking) { Wide(this@FolderScreen, "copy", "Copy", icon = FireIcons.copy); Wide(this@FolderScreen, "move", "Move", icon = FireIcons.move); Wide(this@FolderScreen, "share", "Share", icon = FireIcons.share); Wide(this@FolderScreen, "delete", "Delete", icon = FireIcons.trash) }
            else { Wide(this@FolderScreen, "new", "New folder"); Wide(this@FolderScreen, "sort", list.sort.words) }
        }, end = if (marking) null else ({ WideSearch(this@FolderScreen) })) {
            Column(Modifier.weight(1f).padding(horizontal = if (grid) 0.dp else app.side).padding(top = if (grid) 0.dp else FireSpec.EDGE, bottom = if (grid && !showsSong) 0.dp else FireSpec.EDGE)) {
                if (list.gone || nothing) Bare(Modifier.weight(1f)) else if (grid) Grid(Modifier.weight(1f)) else Rowss(Modifier.weight(1f).fillMaxWidth())
                if (showsSong) Box(Modifier.padding(horizontal = if (grid) app.side else 0.dp)) { SongStrip(this@FolderScreen) }
            }
        }
    }
}

/** The room above the first and below the last row of a list, inside its box. */
val LIST_PAD = PaddingValues(vertical = FireSpec.EDGE)
/** A finger reaches it in this height, while it takes only the room it is drawn in. */
fun Modifier.reach(high: androidx.compose.ui.unit.Dp) = layout { m, c -> val p = m.measure(c.copy(minHeight = 0, maxHeight = androidx.compose.ui.unit.Constraints.Infinity)); val h = high.roundToPx(); val room = minOf(h, c.maxHeight); layout(p.width, room) { p.place(0, (room - h) / 2) } }

/** A small picture of a file: the picture itself, a moment of a video, or its icon. */
@Composable
fun Thumb(e: Entry, px: Int = 320, /** It has the focus: a long name scrolls by. */ lit: Boolean = false) {
    val pal = LocalApp.current.pal
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        if (e.kind == Kind.PICTURE || e.kind == Kind.VIDEO) {
            FireIcon(e.kind.icon, pal.sub, size = 26.dp)
            AsyncImage(ImageRequest.Builder(LocalContext.current).data(e.file).memoryCacheKey(e.file.path + e.time).size(px).build(), e.name, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) { FireIcon(e.kind.icon, pal.text, size = 26.dp); if (lit) Txt(e.name, FireType.SMALL, pal.sub, Modifier.padding(horizontal = 8.dp).fireLongName(true, true)) else FileName(e.name, fireText(FireType.SMALL, androidx.compose.ui.graphics.Color.Unspecified), pal.sub, Modifier.padding(horizontal = 8.dp)) }
    }
}

/** What only the file itself knows: the size of a picture, the length of a video or a song. */
object Facts {
    fun of(app: App, e: Entry): Pair<String, String>? = runCatching {
        when (e.kind) {
            Kind.PICTURE -> android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }.let { o -> android.graphics.BitmapFactory.decodeFile(e.file.path, o); if (o.outWidth > 0) "Picture" to "${o.outWidth} × ${o.outHeight}" else null }
            Kind.VIDEO, Kind.MUSIC -> android.media.MediaMetadataRetriever().let { r -> try { r.setDataSource(e.file.path); r.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()?.let { "Length" to Words.long(it) } } finally { r.release() } }
            Kind.APP -> app.device.installed(e.file)?.let { "On this device" to if (it) "Installed" else "Not installed" }
            else -> null
        }
    }.getOrNull()
}

/** Opens a file the way its kind asks for. [around] are the files beside it: the other pictures and songs. */
fun openFile(app: App, f: File, around: List<File>) {
    when (Kind.of(f.name)) {
        Kind.PICTURE -> app.open(ViewerScreen(app, around.filter { Kind.of(it.name) == Kind.PICTURE }.ifEmpty { listOf(f) }, f))
        Kind.VIDEO -> app.open(VideoScreen(app, f))
        Kind.MUSIC -> if (app.player.song == f) app.player.toggle() else app.player.play(around.filter { Kind.of(it.name) == Kind.MUSIC }.ifEmpty { listOf(f) }, f)
        Kind.APP -> installAsk(app, f)
        else -> if (Archives.isArchive(f.name) && !f.name.endsWith(".iso", true)) app.open(ArchiveScreen(app, f)) else if (!app.device.openWith(f)) app.say("No app opens this kind of file", null)
    }
}
fun installAsk(app: App, f: File) {
    if (app.device.hasInstall()) { if (!app.device.install(f)) app.say("Android didn’t open the installer", false) }
    else app.show(Question(app, "Let Woodpile install apps?", "Android asks for it once, for APK files and for new versions of Woodpile.", listOf(Act("Not now"), Act("Continue", main = true) { app.device.askInstall() })))
}
