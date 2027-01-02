package app.hearth.woodpile.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.hearth.woodpile.Sort
import app.hearth.woodpile.Words
import app.hearth.woodpile.firelight.*
import java.io.File

/**
 * Where something goes: what is marked at the left, the folder to choose at the right. With [then] it only asks for a folder, for
 * unpacking or pinning. On a phone the right side is the whole screen.
 */
@Stable
class TwoSides(app: App, what: List<File>, private val move: Boolean, private val ask: String? = null, private val word: String? = null, private val then: ((File) -> Unit)? = null) : Layer(app, "t:0") {
    private val from = what.firstOrNull()?.parentFile?.takeIf { then == null }?.let { Listing(app, it) }
    private val picked = mutableStateListOf<File>().apply { addAll(what) }
    /** Null is the list of all places. */
    private var to by mutableStateOf<Listing?>(null)
    private val places get() = app.places().sortedBy { !it.storage }
    private val inTo get() = to?.entries?.filter { it.folder } ?: emptyList()
    private val fromState = LazyListState()
    private val fromRows = Rows("x", fromState) { List(from?.entries?.size ?: 0) { it..it } }
    private val toRows = Rows("t") { List(if (to == null) places.size else inTo.size) { it..it } }
    override val rows: Rows get() = if (focus.at.startsWith("x:")) fromRows else toRows
    private val two get() = from != null && !app.narrow
    private val verb = word ?: if (move) "Move" else "Copy"
    init { from?.read { if (what.size > 0) from.entries.indexOfFirst { it.file == what[0] }.takeIf { it > 3 }?.let { fromRows.last = it } } }

    private val buttons get() = app.pageButtons
    private val none get() = to?.ready == true && inTo.isEmpty()
    override val busy get() = to?.ready == false
    override fun exists(id: String) = fromRows.index(id)?.let { two && it < fromRows.size } ?: toRows.index(id)?.let { it < toRows.size } ?: when (id) { "go" -> to != null && (buttons || none); "back" -> true; "new" -> to != null && buttons; "up" -> to != null && app.narrow; else -> false }
    override val reading get() = to?.ready == false && !focus.at.startsWith("x:")
    override fun home() = if (toRows.size > 0) "t:0" else if (exists("go")) "go" else "back"
    override val hints get() = if (fromRows.index(focus.at) != null) listOfNotNull(Hint(Btn.L1, "Side", Btn.R1), Hint(Btn.A, if (from?.entries?.getOrNull(fromRows.index(focus.at)!!)?.file in picked) "Unmark" else "Mark"), Hint(Btn.B, "Back"), if (to != null) Hint(Btn.START, "$verb here") else null)
        else listOfNotNull(if (two) Hint(Btn.L1, "Side", Btn.R1) else null, Hint(Btn.A, if (toRows.index(focus.at) != null) "Open" else "Select"), if (to != null) Hint(Btn.X, "New folder") else null, Hint(Btn.B, "Back"), if (to != null) Hint(Btn.START, "$verb here") else null)
    private fun open(d: File?, on: File? = null) { focus.at = "t:0"; toRows.last = 0; if (d == null) { to = null; places.indexOfFirst { it.dir == on }.takeIf { it >= 0 }?.let { focus.at = "t:$it" }; return }
        val l = Listing(app, d, Sort.NAME); to = l; l.read { if (to === l) { inTo.indexOfFirst { it.file == on }.takeIf { it >= 0 }?.let { focus.at = "t:$it" }; settle() } } }
    override fun press(id: String) { val x = fromRows.index(id); val t = toRows.index(id); when {
        x != null -> from!!.entries[x].file.let { if (picked.remove(it)) app.sounds.back() else picked += it }
        t != null -> open(if (to == null) places[t].dir else inTo[t].file)
        id == "up" -> up(); id == "back" -> { app.sounds.back(); app.close(this) }; id == "new" -> make(); id == "go" -> go() } }
    private fun up() { val d = to?.dir ?: return; if (app.volumes.any { it.root == d }) open(null, d) else open(d.parentFile, d) }
    private fun make() { val d = to?.dir ?: return; app.show(NameQuestion(app, "New folder", "", "Name of the folder") { n -> app.work({ runCatching { app.mover.newFolder(d, n) } }) { r -> r.onSuccess { open(it); app.refresh() }.onFailure { app.say(nameTrouble(it, n), false) } } }) }
    private fun go() { val d = to?.dir ?: return
        if (then != null) { app.close(this); then.invoke(d); return }
        if (picked.isEmpty()) { app.say("Mark something first", null); return }
        val l = picked.toList(); val f = app.screenBelow(this) as? FolderScreen
        fun start() { app.close(this); app.copyOrMove(l, d, move) { f?.marks?.clear() } }
        val fixed = move && l.any { app.hearth.fixed(it) }; val h = move && l.any { app.hearth.folderOf(it) != null }; val owner = l.mapNotNull { app.hearth.ownerOf(it) }.firstOrNull()
        if (fixed) app.say("The Hearth folder and its ${HearthFolder.MARKER} have to stay", false, true)
        else if (h) app.show(Question(app, "Move ${app.things(l)} out of the Hearth folder?", (if (!owner.isNullOrEmpty()) "$owner uses it and won’t find it any more. " else "Other Firelight apps use this folder and won’t find it any more. ") + "A copy leaves everything where it is.", listOf(Act("Cancel"), Act("Move", main = true) { start() }), 0))
        else start() }
    override fun button(b: Btn): Boolean { when (b) { Btn.L1 -> if (two && fromRows.size > 0) focus.at = fromRows.id(fromRows.last.coerceIn(0, fromRows.size - 1)) else return false; Btn.R1 -> if (two && !focus.at.startsWith("t:")) { focus.at = toRows.id(toRows.last); settle() } else return false
        Btn.X -> if (to != null) make() else return false; Btn.START -> if (to != null) go() else return false; else -> return false }; return true }
    override fun back(): Boolean { if (to != null) up() else app.close(this); return true }

    @Composable private fun Side(cap: String, way: List<String>, accent: Boolean, m: Modifier, list: @Composable ColumnScope.() -> Unit) { val pal = app.pal
        Column(m.card(app).then(if (accent) Modifier.border(1.5.dp, pal.accent, RoundedCornerShape(FireSpec.TILE_RADIUS)) else Modifier).padding(8.dp)) {
            Caps(cap, if (accent) pal.accentText else pal.text, Modifier.padding(start = 12.dp, top = 6.dp)); Txt(way.takeLast(3).joinToString(" › "), modifier = Modifier.padding(start = 12.dp, top = 4.dp, bottom = 8.dp)); list() } }
    @Composable override fun Draw() { val pal = app.pal; LaunchedEffect(app.changes) { if (app.changes > 0) { from?.read(); to?.read { settle() } } }
        val title = ask ?: "$verb ${if (picked.size == 1) picked[0].name else Words.count(picked.size) + if (picked.none { it.isDirectory }) " files" else " things"}"
        val toList: @Composable ColumnScope.() -> Unit = { Follow(this@TwoSides, toRows, app.animate); val l = to
            if (l != null && none) State("No folders in here", if (then != null) "It can still be this one." else "Files can go right here.", Modifier.weight(1f), FireIcons.folder) { if (!buttons) Pill(this@TwoSides, "go", "$verb here", style = FireButtonStyle.Accent) }
            else LazyColumn(Modifier.weight(1f).fireListFade(toRows.state), toRows.state, contentPadding = PaddingValues(bottom = app.cornerRoom)) { val pl = places; items(if (l == null) pl.size else inTo.size) { i -> val id = "t:$i"
                if (l == null) FileRow(this@TwoSides, id, pl[i].name, if (pl[i].storage) FireIcons.save else FireIcons.folder, Modifier.item(this@TwoSides, id), sub = app.wayTo(pl[i].dir).joinToString(" › ") { it.first }, right = if (pl[i].storage) Words.size(app.volumes.first { v -> v.root == pl[i].dir }.let(app.device::free)) + " free" else null)
                else { val e = inTo[i]; LaunchedEffect(e.file) { l.count(e) }; FileRow(this@TwoSides, id, e.name, e.kind.icon, Modifier.item(this@TwoSides, id), sub = l.counts[e.file.path], right = l.counts[e.file.path]) } } } }
        val toWay = to?.let { app.wayTo(it.dir).map { p -> p.first } } ?: listOf("Choose a place")
        Frame(this, header = { Head(this, title, fileName = ask == null && picked.size == 1) }, left = if (!buttons) null else ({ if (to != null) { Pill(this@TwoSides, "new", "New folder"); Pill(this@TwoSides, "go", "$verb here", style = FireButtonStyle.Accent) } }), wide = if (to == null) null else ({ Wide(this@TwoSides, "new", "New folder"); Wide(this@TwoSides, "go", "$verb here", main = true) })) {
            if (two) Row(Modifier.weight(1f).padding(horizontal = app.side, vertical = FireSpec.EDGE), verticalAlignment = Alignment.CenterVertically) {
                val l = from!!
                Side("From", app.wayTo(l.dir).map { it.first }, focus.at.startsWith("x:"), Modifier.weight(1f).fillMaxHeight()) { Follow(this@TwoSides, fromRows, app.animate); LaunchedEffect(l.ready) { if (fromRows.last > 0) fromState.scrollToItem((fromRows.last - 2).coerceAtLeast(0)) }
                    LazyColumn(Modifier.weight(1f).fireListFade(fromState), fromState, contentPadding = PaddingValues(bottom = app.cornerRoom)) { items(l.entries.size) { i -> val e = l.entries[i]; if (e.folder) LaunchedEffect(e.file) { l.count(e) }; FileRow(this@TwoSides, "x:$i", e.name, e.kind.icon, Modifier.item(this@TwoSides, "x:$i"), right = if (e.folder) l.counts[e.file.path] else Words.size(e.size), picked = e.file in picked) } } }
                Box(Modifier.width(44.dp), contentAlignment = Alignment.Center) { Box(Modifier.requiredSize(40.dp).background(pal.accent, CircleShape), contentAlignment = Alignment.Center) { FireIcon(FireIcons.move, pal.onAccent, size = 20.dp) } }
                Side("To", toWay, !focus.at.startsWith("x:"), Modifier.weight(1f).fillMaxHeight(), toList)
            } else Side(if (then != null) "Folder" else "To", toWay, true, Modifier.weight(1f).fillMaxWidth().padding(horizontal = app.side, vertical = FireSpec.EDGE)) { if (app.narrow && to != null) FileRow(this@TwoSides, "up", "One up", FireIcons.up, Modifier.item(this@TwoSides, "up")); toList() }
        }
    }
}
fun App.screenBelow(l: Layer): Layer? = stack.getOrNull(stack.indexOf(l) - 1)
