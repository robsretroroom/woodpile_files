package app.hearth.woodpile.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hearth.woodpile.Kind
import app.hearth.woodpile.Words
import app.hearth.woodpile.archive.Archives
import app.hearth.woodpile.archive.Contents
import app.hearth.woodpile.archive.Item
import app.hearth.woodpile.archive.Pack
import app.hearth.woodpile.files.FileTrouble
import app.hearth.woodpile.files.Why
import app.hearth.woodpile.firelight.*
import java.io.File

/** Looks into an archive as if it were a folder. Nothing is unpacked until it is asked for. */
@Stable
class ArchiveScreen(app: App, val file: File, /** The tests bring along what is in it. */ known: Contents? = null) : Layer(app, "a:0") {
    var inside by mutableStateOf(known); private set
    private var trouble by mutableStateOf<Why?>(null); private var password: String? = null
    var folder by mutableStateOf(""); private set
    private val before = ArrayList<Int>()
    val marks = mutableStateListOf<String>()
    private val items: List<Item> by derivedStateOf { inside?.inside(folder) ?: emptyList() }
    override val rows = Rows.plain("a") { items.size }
    private val canAdd get() = inside?.locked == false && inside?.parts == 1 && kind() != null
    private fun kind() = when { file.name.endsWith(".zip", true) || file.name.endsWith(".cbz", true) -> Pack.ZIP; file.name.endsWith(".7z", true) -> Pack.SEVEN; file.name.endsWith(".tar.gz", true) || file.name.endsWith(".tgz", true) -> Pack.TAR_GZ; else -> null }
    private var looking by mutableStateOf(false)
    override val reading get() = looking && inside == null
    init { if (known == null) look() }
    private fun look() { trouble = null; looking = true; app.work({ runCatching { app.archives.look(file, password) } }) { r -> looking = false; r.onSuccess { inside = it; settle() }.onFailure { e -> val w = (e as? FileTrouble)?.why ?: Why.OTHER; if (w == Why.PASSWORD) ask() else { trouble = w; settle() } } } }
    private fun ask() = app.show(NameQuestion(app, if (password == null) "This archive has a password" else "That password is not right", "", "Password", done = "Open", secret = true) { password = it; look() }.also { asking = it })
    private var asking: NameQuestion? = null
    private val asksNow get() = app.overlays.any { it === asking }
    override fun exists(id: String) = (rows.index(id) ?: -1) in items.indices || when (id) { "all" -> inside != null; "add" -> canAdd && !unpacksMarked; "back" -> true; "again" -> inside == null && trouble == null && !asksNow; "close" -> trouble != null; else -> id.startsWith("more:") && dots && id.drop(5).toInt() in items.indices }
    /** Without a controller there is no X and no Start: a finger has three dots on every row, and the main button unpacks what is marked. */
    private val dots get() = app.wideRow && marks.isEmpty()
    private val unpacksMarked get() = app.wideRow && marks.isNotEmpty()
    override fun home() = if (items.isNotEmpty()) "a:0" else if (trouble != null) "close" else if (inside != null) "all" else "again"
    override val hints get() = if (inside == null) listOf(Hint(Btn.A, "Select"), Hint(Btn.B, "Back")) else if (marks.isNotEmpty()) listOf(Hint(Btn.A, "Mark"), Hint(Btn.X, "Options"), Hint(Btn.B, "Stop marking"), Hint(Btn.START, "Unpack")) else listOf(Hint(Btn.A, "Open"), Hint(Btn.X, "Options"), Hint(Btn.Y, "Mark"), Hint(Btn.B, "Back"), Hint(Btn.START, "Unpack"))
    override fun press(id: String) { val i = rows.index(id)?.let { items.getOrNull(it) }; when {
        i != null -> if (marks.isNotEmpty()) mark(i) else if (i.folder) { before += rows.index(focus.at)!!; folder = i.path; focus.at = "a:0"; rows.last = 0 } else openOne(i)
        id.startsWith("more:") -> { focus.at = "a:" + id.drop(5); options() }; id == "all" -> unpackAsk(if (unpacksMarked) marks.toSet() else null); id == "add" -> add(); id == "back" || id == "close" -> { app.sounds.back(); back() }; id == "again" -> look() } }
    private fun mark(i: Item) { if (!marks.remove(i.path)) marks += i.path }
    override fun holds(id: String) = rows.index(id) != null
    override fun hold(id: String) { items.getOrNull(rows.index(id) ?: -1)?.let(::mark) }
    private fun unpackAsk(only: Set<String>?) { val c = inside ?: return; app.show(UnpackQuestion(app, file, only, password, if (only == null) c.files else null)) }
    /** One file is unpacked into Woodpile's own folder and opened from there. */
    private fun openOne(i: Item) { val d = File(app.cache, "open").apply { deleteRecursively(); mkdirs() }
        app.run("Opening", 1, i.path.substringAfterLast('/'), { st, ask, rep -> app.archives.unpack(file, d, null, password, setOf(i.path), st, ask, rep) }) { o -> val f = o.made.firstOrNull()
            if (f != null && o.ok) openFile(app, f, listOf(f)) else if (o.failures.singleOrNull()?.why == Why.PASSWORD) { app.show(NameQuestion(app, "This archive has a password", "", "Password", done = "Open", secret = true) { password = it; openOne(i) }) } else app.tell(o, "") } }
    private fun add() { val k = kind() ?: return; app.open(PickFiles(app, file.parentFile!!, "Add to ${file.name}", "Add") { l -> app.run("Packing", l.size, null, { st, _, rep -> app.archives.pack(l, file.parentFile!!, file.name, k, onto = file, inFolder = folder, stop = st, report = rep) }) { o -> app.tell(o, "Added ${app.things(l)}. The archive from before is in the trash"); look() } }) }
    override fun button(b: Btn): Boolean { val i = rows.index(focus.at)?.let { items.getOrNull(it) }; when (b) {
        Btn.Y -> i?.let(::mark) ?: return false; Btn.START -> unpackAsk(marks.toSet().ifEmpty { null })
        Btn.X -> return options()
        else -> return false }; return true }
    private fun options(): Boolean { if (inside == null) return false; val i = rows.index(focus.at)?.let { items.getOrNull(it) }; val l = marks.toList().ifEmpty { listOfNotNull(i?.path) }; val w = ArrayList<Pair<String, () -> Unit>>()
            if (l.isNotEmpty()) w += (if (l.size == 1) "Unpack " + l[0].substringAfterLast('/') else "Unpack ${l.size} marked") to { unpackAsk(l.toSet()) }
            w += "Unpack all" to { unpackAsk(null) }; if (canAdd) w += "Add files" to { add() }
            app.show(Choose(app, file.name, w.map { it.first }, -1) { w[it].second() }); return true }
    override fun back(): Boolean { if (marks.isNotEmpty()) { marks.clear(); return true }; if (folder.isNotEmpty()) { folder = folder.substringBeforeLast('/', ""); focus.at = "a:" + (before.removeLastOrNull() ?: 0); return true }; app.close(this); return true }

    @Composable override fun Draw() { val pal = app.pal; val c = inside; val size = LocalSize.current; val panel = size.width >= 760.dp
        val way = app.wayTo(file).map { it.first } + folder.split('/').filter { it.isNotEmpty() }
        val buttons: @Composable RowScope.() -> Unit = { if (c != null) { Pill(this@ArchiveScreen, "all", "Unpack all", style = FireButtonStyle.Accent); if (canAdd) Pill(this@ArchiveScreen, "add", "Add files") } }
        Frame(this, header = { Head(this, if (folder.isEmpty()) file.name else folder.substringAfterLast('/'), if (c != null) "Looking inside, nothing is unpacked yet" else null, fileName = folder.isEmpty()) }, left = if (panel || c == null) null else buttons, wide = { if (canAdd && !unpacksMarked) Wide(this@ArchiveScreen, "add", "Add files"); Wide(this@ArchiveScreen, "all", if (unpacksMarked) "Unpack ${marks.size} marked" else "Unpack all", main = true) }) {
            if (!app.narrow) Txt(way.takeLast(4).joinToString(" › "), FireType.SMALL, pal.sub, Modifier.padding(start = app.side + 6.dp, bottom = 6.dp))
            Row(Modifier.weight(1f).padding(horizontal = if (app.narrow) 12.dp else app.side).padding(bottom = 6.dp), Arrangement.spacedBy(20.dp)) {
                Box(Modifier.weight(1f).fillMaxHeight().card(app).padding(6.dp)) {
                    val t = trouble
                    if (t != null) Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) { Nothing("This archive can’t be opened", why(t) + ".", Modifier.weight(1f), FireIcons.archive); Pill(this@ArchiveScreen, "close", "Back", Modifier.padding(bottom = 16.dp)) }
                    else if (c == null) Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) { if (asksNow) Nothing("It has a password", "", icon = FireIcons.lock) else if (password == null && asking != null) Nothing("It has a password", "Without it Woodpile can’t look inside.", Modifier.weight(1f), FireIcons.lock) else Nothing("Looking inside…", "", Modifier.weight(1f)); if (!asksNow) Pill(this@ArchiveScreen, "again", "Try again", Modifier.padding(bottom = 16.dp)) }
                    else { Follow(this@ArchiveScreen, rows, app.animate); val now = app.device.now(); LazyColumn(Modifier.fillMaxSize().fireListFade(rows.state), rows.state) { items(items.size, key = { items[it].path }) { i -> val e = items[i]; val n = if (e.folder) Words.files(c.count(e.path)) else Words.size(e.size); val d = if (e.time > 0) Words.date(e.time, now, app.device.h24()) else null
                        FileRow(this@ArchiveScreen, "a:$i", e.path.substringAfterLast('/'), if (e.folder) FireIcons.folder else Kind.of(e.path).icon, Modifier.item(this@ArchiveScreen, "a:$i"), sub = listOfNotNull(n, d.takeIf { !e.folder }).joinToString(" · "), middle = if (e.folder) null else d, right = n, picked = if (marks.isNotEmpty()) e.path in marks else null,
                            trailing = if (dots) ({ RowDots(this@ArchiveScreen, "more:$i", "Options of ${e.path.substringAfterLast('/')}", lit("a:$i")) }) else null) } } }
                }
                if (panel) Column(Modifier.width(244.dp).fillMaxHeight().card(app).padding(18.dp), Arrangement.spacedBy(8.dp)) { Title(file.name, FireType.CARD_TITLE_NARROW, lines = 2); Spacer(Modifier.height(2.dp))
                    if (c != null) { listOfNotNull("Files" to Words.count(c.files), "Archive" to Words.size(c.packed), if (c.open > 0) "Unpacked" to Words.size(c.open) else null, "Password" to if (c.locked) "Yes" else "None", if (c.parts > 1) "Parts" to "${c.parts}" else null).forEach { (k, v) -> Row(Modifier.fillMaxWidth()) { Txt(k, FireType.BODY, pal.sub, Modifier.weight(1f)); Txt(v) } }
                        Spacer(Modifier.weight(1f)); Pill(this@ArchiveScreen, "all", "Unpack all", Modifier.fillMaxWidth()); if (canAdd) Pill(this@ArchiveScreen, "add", "Add files", Modifier.fillMaxWidth()) } }
            }
        }
    }
}

/** Marks files in one folder and its neighbours, for adding them to an archive. */
@Stable
class PickFiles(app: App, start: File, private val title: String, private val word: String, private val then: (List<File>) -> Unit) : Layer(app, "p:0") {
    private var list by mutableStateOf(Listing(app, start)); private val picked = mutableStateListOf<File>()
    override val rows = Rows.plain("p") { list.entries.size }
    override val reading get() = !list.ready
    init { list.read { settle() } }
    override fun exists(id: String) = (rows.index(id) ?: -1) in list.entries.indices || id == "go" || id == "back"
    override fun home() = if (list.entries.isNotEmpty()) "p:0" else "go"
    override val hints get() = listOf(Hint(Btn.A, if (rows.index(focus.at)?.let { list.entries.getOrNull(it)?.folder } == true) "Open" else "Mark"), Hint(Btn.Y, "Mark"), Hint(Btn.B, "Back"), Hint(Btn.START, word))
    private fun open(d: File, on: File? = null) { val l = Listing(app, d); list = l; focus.at = "p:0"; l.read { on?.let { o -> l.entries.indexOfFirst { it.file == o }.takeIf { it >= 0 }?.let { focus.at = "p:$it" } }; settle() } }
    private fun mark(e: Entry) { if (!picked.remove(e.file)) picked += e.file }
    override fun press(id: String) { val e = rows.index(id)?.let { list.entries.getOrNull(it) }; when { e != null -> if (e.folder) open(e.file) else mark(e); id == "go" -> if (picked.isEmpty()) app.say("Mark something first", null) else { app.close(this); then(picked.toList()) }; id == "back" -> { app.sounds.back(); app.close(this) } } }
    override fun button(b: Btn): Boolean { when (b) { Btn.Y -> rows.index(focus.at)?.let { list.entries.getOrNull(it) }?.let(::mark) ?: return false; Btn.START -> press("go"); else -> return false }; return true }
    override fun back(): Boolean { val d = list.dir; if (app.volumes.any { it.root == d } || d.parentFile == null) app.close(this) else open(d.parentFile!!, d); return true }
    @Composable override fun Draw() = Frame(this, header = { Head(this, title, app.wayTo(list.dir).takeLast(3).joinToString(" › ") { it.first }) }, left = { Pill(this@PickFiles, "go", if (picked.isEmpty()) word else "$word ${picked.size}", style = FireButtonStyle.Accent) }, wide = { Wide(this@PickFiles, "go", if (picked.isEmpty()) word else "$word ${picked.size}", main = true) }) {
        Follow(this@PickFiles, rows, app.animate); Box(Modifier.weight(1f).padding(horizontal = if (app.narrow) 12.dp else app.side).padding(bottom = 6.dp).fillMaxWidth().card(app).padding(6.dp)) { val l = list
            if (l.ready && l.entries.isEmpty()) Nothing("Nothing in here", "Go back to look in another folder.", icon = FireIcons.folder) else LazyColumn(Modifier.fillMaxSize().fireListFade(rows.state), rows.state) { items(l.entries.size, key = { l.entries[it].file.path }) { i -> val e = l.entries[i]; if (e.folder) LaunchedEffect(e.file) { l.count(e) }; val n = if (e.folder) l.counts[e.file.path] else Words.size(e.size); FileRow(this@PickFiles, "p:$i", e.name, e.kind.icon, Modifier.item(this@PickFiles, "p:$i"), sub = n, right = n, picked = if (e.file in picked) true else if (e.folder) null else false) } } } }
}
