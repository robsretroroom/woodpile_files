package app.hearth.woodpile.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hearth.woodpile.Kind
import app.hearth.woodpile.Words
import app.hearth.woodpile.files.*
import app.hearth.woodpile.firelight.*
import java.io.File

/** What was deleted in the last 30 days, on all storages, and the way back. */
@Stable
class TrashScreen(app: App) : Layer(app, "d:0") {
    private var items by mutableStateOf<List<TrashItem>>(emptyList()); private var ready by mutableStateOf(false); private val marks = mutableStateListOf<String>()
    override val rows = Rows.plain("d") { items.size }
    override val reading get() = !ready
    override val busy get() = !ready
    private fun read() = app.work({ app.volumes.flatMap { app.trash.list(it) }.sortedWith(compareByDescending<TrashItem> { it.at }.thenBy { it.name.lowercase() }) }) { items = it; marks.retainAll(it.map { x -> x.id }.toSet()); ready = true; settle() }
    override fun exists(id: String) = (rows.index(id) ?: -1) in items.indices || id == "back" || (id == "empty" || id == "put") && items.isNotEmpty() && app.pageButtons || id == "none" && items.isEmpty()
    override fun home() = if (items.isNotEmpty()) "d:0" else "none"
    override val hints get() = if (items.isEmpty()) listOf(Hint(Btn.A, "Back")) else { val on = rows.index(focus.at)?.let { items.getOrNull(it) }
        if (marks.isNotEmpty()) listOf(Hint(Btn.A, if (on == null) "Select" else if (on.id in marks) "Unmark" else "Mark"), Hint(Btn.X, "Delete for good"), Hint(Btn.Y, if (marks.size == items.size) "None" else "All"), Hint(Btn.B, "Stop marking"))
        else listOfNotNull(Hint(Btn.A, if (on == null) "Select" else "Put back"), if (on == null) null else Hint(Btn.X, "Delete for good"), if (on == null) null else Hint(Btn.Y, "Mark"), Hint(Btn.B, "Back"), Hint(Btn.START, "Empty")) }
    override fun goesBack(id: String) = id == "back" || id == "none"
    private fun chosen() = if (marks.isNotEmpty()) items.filter { it.id in marks } else listOfNotNull(items.getOrNull(rows.index(focus.at) ?: rows.last))
    private fun mark(i: TrashItem) { if (marks.remove(i.id)) app.sounds.back() else marks += i.id }
    private fun all() { if (marks.size == items.size) marks.clear() else { marks.clear(); marks.addAll(items.map { it.id }) } }
    override fun holds(id: String) = rows.index(id) != null
    override fun hold(id: String) { items.getOrNull(rows.index(id) ?: -1)?.let(::mark) }
    override fun press(id: String) { val i = rows.index(id)?.let { items.getOrNull(it) }; when { i != null -> if (marks.isNotEmpty()) mark(i) else ask(i); id == "put" -> putBack(chosen()); id == "empty" -> emptyAsk(if (marks.isNotEmpty()) chosen() else items); id == "back" || id == "none" -> { app.sounds.back(); app.close(this) } } }
    private fun ask(i: TrashItem) = app.show(Question(app, "Put ${inWords(i.name)} back?", if (i.origin.isEmpty()) "Nobody knows any more where it was, so it goes to the top of ${i.volume.name}." else "It goes to ${File(i.origin).parentFile?.let { d -> app.wayTo(d).joinToString(" › ") { it.first } }}.", listOf(Act("Cancel"), Act("Put back", main = true) { putBack(listOf(i)) })))
    private fun putBack(l: List<TrashItem>) { if (l.isEmpty()) return; app.run("Putting back", l.size, null, { st, a, rep -> app.mover.restore(l, st, a, rep) }) { o -> marks.clear(); read(); app.tell(o, if (o.done == 1) "${inWords(o.made.first().name)} is back" else "${o.done} are back") } }
    private fun emptyAsk(l: List<TrashItem>) { if (l.isEmpty()) return; val all = marks.isEmpty() && l.size == items.size && l.size > 1
        app.show(Question(app, if (all) "Empty the trash?" else if (l.size == 1) "Delete ${inWords(l[0].name)} for good?" else "Delete ${l.size} for good?", "This can’t be undone. It frees ${Words.size(l.sumOf { it.bytes })}.", listOf(Act("Cancel"), Act(if (all) "Empty" else "Delete for good", main = true) { app.run("Deleting", l.size, null, { st, _, rep -> app.mover.empty(l, st, rep) }) { o -> marks.clear(); read(); app.tell(o, if (all) "The trash is empty" else if (o.done == 1) "Deleted for good" else "${o.done} deleted for good") } }), 0)) }
    override fun button(b: Btn): Boolean { if (items.isEmpty()) return false; when (b) { Btn.X -> emptyAsk(chosen()); Btn.Y -> if (marks.isNotEmpty()) all() else items.getOrNull(rows.index(focus.at) ?: return false)?.let(::mark)
        // while something is marked only that can go: X asks for it
        Btn.START -> if (marks.isNotEmpty()) return false else emptyAsk(items)
        else -> return false }; return true }
    override fun back(): Boolean { if (marks.isNotEmpty()) marks.clear() else app.close(this); return true }
    @Composable override fun Draw() { LaunchedEffect(app.changes) { read() }; val now = app.device.now()
        val gone = if (marks.isEmpty()) "Empty the trash" else "Delete ${marks.size} for good"
        Frame(this, header = { Head(this, if (marks.isEmpty()) "Trash" else "${marks.size} marked", if (marks.isNotEmpty()) Words.size(chosen().sumOf { it.bytes }) else if (items.isEmpty()) null else "${if (items.size == 1) "1 thing" else "${items.size} things"}, ${Words.size(items.sumOf { it.bytes })}") }, left = if (items.isNotEmpty() && app.pageButtons) ({ Pill(this@TrashScreen, "put", "Put back"); Pill(this@TrashScreen, "empty", gone) }) else null, wide = if (items.isEmpty()) null else ({ Wide(this@TrashScreen, "empty", gone); Wide(this@TrashScreen, "put", "Put back", main = true) })) {
            Follow(this@TrashScreen, rows, app.animate)
            if (ready && items.isEmpty()) State("The trash is empty", "Deleted files stay here for 30 days.", Modifier.weight(1f), FireIcons.trash) { Pill(this@TrashScreen, "none", "Back") }
            else Box(Modifier.weight(1f).padding(horizontal = app.side, vertical = FireSpec.EDGE).fillMaxWidth().card(app).padding(horizontal = 6.dp)) {
                LazyColumn(Modifier.fillMaxSize().fireListFade(rows.state), rows.state, contentPadding = LIST_PAD) { items(items.size, key = { items[it].id }) { i -> val t = items[i]; val left = (Trash.DAYS - (now - t.at) / 86_400_000L).coerceIn(0, 30)
                    FileRow(this@TrashScreen, "d:$i", t.name, if (t.folder) FireIcons.folder else Kind.of(t.name).icon, Modifier.item(this@TrashScreen, "d:$i"), sub = (if (t.origin.isEmpty()) t.volume.name else app.wayTo(File(t.origin).parentFile!!).joinToString(" › ") { it.first }) + (if (app.narrow) " · " + Words.size(t.bytes) else "") + " · " + if (left <= 1L) "goes tomorrow" else "$left days left", right = Words.size(t.bytes), tall = true, picked = if (marks.isNotEmpty()) t.id in marks else null) } }
            }
        } }
}

/** What takes up the room of a storage, and how to get some back. */
@Stable
class SpaceScreen(app: App, first: Volume) : Layer(app, "u:0") {
    private var v by mutableStateOf(first); private var room by mutableStateOf<Finder.Room?>(null); private var trashed by mutableStateOf<List<TrashItem>>(emptyList()); private var twins by mutableStateOf<List<List<File>>?>(null); private var old by mutableStateOf<List<Finder.Found>?>(null)
    private var stop = Stopper()
    private val names = listOf("Games", "Videos", "Pictures", "Music", "Archives", "Other")
    private val opts = listOf("trash", "twins", "apps", "big")
    override fun exists(id: String) = id == "back" || id.startsWith("vol:") && app.volumes.size > 1 && id.drop(4).toInt() in app.volumes.indices || id.startsWith("u:") && id.drop(2).toInt() in opts.indices
    override fun home() = "u:0"
    override val busy get() = room == null || twins == null
    override val hints get() = listOfNotNull(if (app.volumes.size > 1) Hint(Btn.L1, "Storage", Btn.R1) else null, Hint(Btn.A, if (focus.at.startsWith("u:")) "Open" else "Select"), Hint(Btn.B, "Back"))
    init { read() }
    private fun read() { stop.stop(); val s = Stopper(); stop = s; room = null; twins = null; old = null; val x = v
        app.work({ app.trash.list(x) }) { if (s === stop) trashed = it }
        val hearth = app.hearth.folders().map { File(it, HearthFolder.ROMS).path + "/" }
        app.work({ runCatching { Finder.room(x.root, s) { f -> if (hearth.any { f.path.startsWith(it) }) "Games" else when (Kind.of(f.name)) { Kind.GAME -> "Games"; Kind.VIDEO -> "Videos"; Kind.PICTURE -> "Pictures"; Kind.MUSIC -> "Music"; Kind.ARCHIVE -> "Archives"; else -> "Other" } } }.getOrNull() }) { r -> if (r != null && s === stop) { room = r
            app.work({ r.apps.filter { app.device.installed(it.file) == true } }) { if (s === stop) old = it }
            // the games of the Hearth folder may well be there twice on purpose: only looked for outside of it
            app.work({ runCatching { Finder.twins(r.same.mapValues { (_, l) -> l.filter { app.hearth.folderOf(it) == null } }.filterValues { it.size > 1 }, s) }.getOrNull() }) { if (it != null && s === stop) twins = it } } } }
    override fun press(id: String) { when { id == "back" -> { app.sounds.back(); back() }; id.startsWith("vol:") -> { v = app.volumes[id.drop(4).toInt()]; read() }; else -> when (opts[id.drop(2).toInt()]) { "trash" -> app.open(TrashScreen(app))
        "twins" -> twins?.let { t -> if (t.isEmpty()) app.say("No file is there twice", null) else app.open(ResultScreen(app, "Same file twice", t.flatMap { g -> g.drop(1).map { it to "Same as ${inWords(g[0].name)} in ${app.nameOf(g[0].parentFile!!)}" } }, icon = FireIcons.copy)) } ?: app.say("Still looking", null)
        "apps" -> old?.let { l -> if (l.isEmpty()) app.say("No old installers", null) else app.open(ResultScreen(app, "Old installers", l.map { it.file to "Already installed" }, icon = FireIcons.app)) } ?: app.say("Still looking", null)
        else -> room?.let { r -> app.open(ResultScreen(app, "Biggest files", r.biggest.map { it.file to app.wayTo(it.file.parentFile!!).joinToString(" › ") { p -> p.first } }, pick = false, icon = FireIcons.biggest)) } ?: app.say("Still looking", null) } } }
    override fun button(b: Btn): Boolean { if (b != Btn.L1 && b != Btn.R1 || app.volumes.size < 2) return false; val i = app.volumes.indexOfFirst { it.id == v.id }; v = app.volumes[(i + (if (b == Btn.L1) -1 else 1)).mod(app.volumes.size)]; read(); return true }
    override fun back(): Boolean { stop.stop(); app.close(this); return true }
    @Composable private fun colors(): List<Color> { val p = app.pal; val a = p.accent; return listOf(a, androidx.compose.ui.graphics.lerp(a, p.bg, 0.28f), androidx.compose.ui.graphics.lerp(a, p.text, 0.6f), androidx.compose.ui.graphics.lerp(a, p.text, 0.3f), androidx.compose.ui.graphics.lerp(a, p.bg, 0.5f), p.coal) }
    @Composable private fun Left(m: Modifier) { val pal = app.pal; val total = app.device.total(v); val free = app.device.free(v); val used = total - free; val r = room; val c = colors()
        // what no folder shows (apps, Android itself) counts as other
        val l = names.map { n -> n to (r?.kinds?.get(n) ?: 0L) }.let { x -> val rest = (used - x.sumOf { it.second }).coerceAtLeast(0); x.dropLast(1) + (names.last() to x.last().second + if (r != null) rest else 0) }
        Column(m.card(app).padding(20.dp), Arrangement.spacedBy(0.dp)) { Title(Words.size(free) + " free"); Txt("${Words.size(used)} of ${Words.size(total)} used", FireType.SMALL, pal.sub, Modifier.padding(bottom = 14.dp))
            Row(Modifier.fillMaxWidth().height(18.dp).clip(RoundedCornerShape(50)).background(pal.text.copy(alpha = 0.14f)), Arrangement.spacedBy(2.dp)) { if (total > 0) { l.forEachIndexed { i, (_, n) -> val w = n.toFloat() / total; if (w > 0.004f) Box(Modifier.weight(w).fillMaxHeight().background(c[i])) }; if (free > 0) Spacer(Modifier.weight((free.toFloat() / total).coerceAtLeast(0.001f))) } }
            Spacer(Modifier.height(8.dp)); if (r == null) Txt("Looking through your files…", FireType.BODY, pal.sub, Modifier.padding(top = 8.dp)) else l.forEachIndexed { i, (n, b) -> Row(Modifier.fillMaxWidth().padding(vertical = 5.5.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) { Box(Modifier.size(11.dp).background(c[i], CircleShape)); Txt(n, modifier = Modifier.weight(1f)); Txt(Words.size(b), color = pal.sub) } } } }
    @Composable private fun Right(m: Modifier) { val pal = app.pal; Column(m.card(app).padding(10.dp), Arrangement.spacedBy(6.dp)) { Title("Free up space", modifier = Modifier.padding(start = 14.dp, top = 8.dp, bottom = 4.dp)); val t = twins; val o = old
        @Composable fun R(i: Int, w: String, s: String, ic: List<String>, n: Long?) = MenuRow(this@SpaceScreen, "u:$i", w, ic, s, Modifier.follow(this@SpaceScreen, "u:$i"), trailing = { if (n != null && n > 0) Txt(Words.size(n), color = if (lit("u:$i")) pal.onFocus else pal.text) })
        R(0, "Empty the trash", if (trashed.isEmpty()) "It is empty" else Words.files(trashed.sumOf { it.files }), FireIcons.trash, trashed.sumOf { it.bytes }); R(1, "Same file twice", if (t == null) "Looking…" else if (t.isEmpty()) "None found" else Words.files(t.sumOf { it.size - 1 }) + " more than needed", FireIcons.copy, t?.sumOf { it[0].length() * (it.size - 1) })
        R(2, "Old installers", if (o == null) "Looking…" else if (o.isEmpty()) "None found" else "Already installed", FireIcons.app, o?.sumOf { it.size }); R(3, "Biggest files", "See the top 20", FireIcons.biggest, null) } }
    /** The storages, as the tabs of this page. */
    @Composable private fun Stores() = Tabs(this, "vol", app.volumes.map { it.name }, app.volumes.indexOfFirst { it.id == v.id })
    @Composable override fun Draw() { LaunchedEffect(app.changes) { app.work({ app.trash.list(v) }) { trashed = it } }
        Frame(this, header = { Head(this, "Space on ${if (v.card) "the ${v.name}" else v.name.replaceFirstChar { it.lowercase() }}") { if (!app.narrow && app.volumes.size > 1) Stores() } }) {
            val all = rememberScrollState()
            if (app.narrow && app.volumes.size > 1) Row(Modifier.fillMaxWidth().padding(horizontal = app.side).padding(top = 6.dp)) { Stores() }
            if (app.narrow) Column(Modifier.weight(1f).fireListFade(all).verticalScroll(all).padding(horizontal = app.side, vertical = FireSpec.EDGE), Arrangement.spacedBy(14.dp)) { Right(Modifier.fillMaxWidth()); Left(Modifier.fillMaxWidth()) }
            else Row(Modifier.weight(1f).padding(horizontal = app.side, vertical = FireSpec.EDGE), Arrangement.spacedBy(FireSpec.GAP)) { Left(Modifier.weight(0.94f).fillMaxHeight()); Right(Modifier.weight(1f).fillMaxHeight()) }
        } }
}

/** Files that were found, to look at and to throw away. With [pick] they are all marked at first. */
@Stable
class ResultScreen(app: App, private val title: String, found: List<Pair<File, String>>, pick: Boolean = true, /** The icon of the row it was opened from. */ private val icon: List<String>? = null) : Layer(app, "r:0") {
    private var items by mutableStateOf(found); private val marks = mutableStateListOf<File>().apply { if (pick) addAll(found.map { it.first }) }
    override val rows = Rows.plain("r") { items.size }
    override fun exists(id: String) = (rows.index(id) ?: -1) in items.indices || id == "go" && items.isNotEmpty() && app.pageButtons || id == "none" && items.isEmpty() || id == "back"
    override fun home() = if (items.isEmpty()) "none" else "r:0"
    override val hints get() = if (items.isEmpty()) listOf(Hint(Btn.A, "Back")) else { val on = rows.index(focus.at)?.let { items.getOrNull(it)?.first }
        listOfNotNull(Hint(Btn.A, if (on == null) "Select" else if (on in marks) "Unmark" else "Mark"), if (on == null) null else Hint(Btn.X, "Options"), Hint(Btn.B, "Back"), if (marks.isEmpty()) null else Hint(Btn.START, "Move to trash")) }
    override fun goesBack(id: String) = id == "back" || id == "none"
    override fun press(id: String) { val i = rows.index(id); when { i != null -> items[i].first.let { if (marks.remove(it)) app.sounds.back() else marks += it }; id == "go" -> go(); else -> { app.sounds.back(); app.close(this) } } }
    private fun go() { if (marks.isEmpty()) app.say("Mark something first", null) else app.askTrash(marks.toList()) }
    override fun button(b: Btn): Boolean { when (b) { Btn.X -> app.show(OptionsMenu(app, listOf(items.getOrNull(rows.index(focus.at) ?: return false)?.first ?: return false), null)); Btn.START -> if (items.isNotEmpty()) go() else return false; else -> return false }; return true }
    @Composable override fun Draw() { LaunchedEffect(app.changes) { app.work({ items.filter { it.first.exists() } }) { items = it; marks.removeAll { m -> it.none { x -> x.first == m } }; settle() } }
        Frame(this, header = { Head(this, title, if (items.isEmpty()) null else "${marks.size} marked, ${Words.size(marks.sumOf { it.length() })}") }, left = if (items.isEmpty() || !app.pageButtons) null else ({ Pill(this@ResultScreen, "go", "Move to trash", style = FireButtonStyle.Accent) }), wide = if (items.isEmpty()) null else ({ Wide(this@ResultScreen, "go", "Move to trash", main = true) })) { Follow(this@ResultScreen, rows, app.animate)
            if (items.isEmpty()) State("Nothing left here", "You have gone through all of them.", Modifier.weight(1f), icon) { Pill(this@ResultScreen, "none", "Back") }
            else Box(Modifier.weight(1f).padding(horizontal = app.side, vertical = FireSpec.EDGE).fillMaxWidth().card(app).padding(horizontal = 6.dp)) { LazyColumn(Modifier.fillMaxSize().fireListFade(rows.state), rows.state, contentPadding = LIST_PAD) { items(items.size, key = { items[it].first.path }) { i -> val (f, s) = items[i]; FileRow(this@ResultScreen, "r:$i", f.name, Kind.of(f.name).icon, Modifier.item(this@ResultScreen, "r:$i"), sub = s, right = Words.size(f.length()), tall = true, picked = f in marks) } } } } }
}
