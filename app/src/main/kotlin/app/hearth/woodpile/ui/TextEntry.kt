package app.hearth.woodpile.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.hearth.woodpile.Kind
import app.hearth.woodpile.Words
import app.hearth.woodpile.files.Finder
import app.hearth.woodpile.files.Names
import app.hearth.woodpile.files.Stopper
import app.hearth.woodpile.firelight.*

/** Woodpile's own keys for a controller: "k:row:column". Shared by the text window and the search. */
@Stable
class Keys(private val app: App, /** The rows without and with Shift: on a low screen the search has one fewer. */ private val rows: (Boolean) -> List<String> = { if (it) FireKeys.SHIFTED else FireKeys.PLAIN }) {
    var shift by mutableStateOf(false)
    val grid get() = rows(shift)
    private val wide = listOf("Shift", "Space", "Delete", "Clear")
    fun exists(id: String): Boolean { val (r, c) = at(id) ?: return false; return r in grid.indices && c in grid[r].indices || r == grid.size && c in wide.indices }
    fun at(id: String): Pair<Int, Int>? = if (!id.startsWith("k:")) null else id.split(":").let { (it[1].toIntOrNull() ?: return null) to (it[2].toIntOrNull() ?: return null) }
    /** What a press on [id] makes of [text]. */
    fun press(id: String, text: String): String { val (r, c) = at(id) ?: return text; return type(if (r == grid.size) wide[c] else grid[r][c].toString(), text) }
    fun type(k: String, text: String): String { app.sounds.key(k); return when (k) { "Shift" -> { shift = !shift; text }; "Space" -> "$text "; "Delete" -> if (text.isEmpty()) text else text.dropLast(if (text.last().isLowSurrogate() && text.length > 1) 2 else 1); "Clear" -> ""; else -> { shift = false; text + k } } }
    @Composable fun Draw(layer: Layer, key: Dp, m: Modifier = Modifier, high: Dp = key) = FireKeyGrid(grid, app.pal, if (app.top === layer) at(layer.focus.at) else null, m, key = key, keyHeight = high, gap = if (key < 34.dp) 3.dp else 5.dp, shift = shift, animate = app.animate, keyModifier = { r, c -> Modifier.item(layer, "k:$r:$c") })
}

private const val SHOW = "Show the password"

/** Asks for a name or a password: with Woodpile's own keys while a controller is in use, else with Android's keyboard. */
class NameQuestion(app: App, private val title: String, start: String, private val hint: String, private val done: String = "Done", private val select: Boolean = false, private val secret: Boolean = false, private val then: (String) -> Unit) : Window(app, if (app.ownKeys) "k:1:0" else "done") {
    var text by mutableStateOf(start)
    private val keys = Keys(app); private val own = app.ownKeys
    /** The page with the keys covers the screen, so it brings its own hints. */
    val page get() = own
    private var seen by mutableStateOf(false)
    override val hints get() = if (own) listOfNotNull(Hint(Btn.A, if (keys.at(focus.at) != null) "Type" else "Select"), if (text.isEmpty()) null else Hint(Btn.X, "Delete"), if (text.isEmpty()) null else Hint(Btn.Y, "Space"), Hint(Btn.L1, "Shift"), Hint(Btn.START, done), Hint(Btn.B, "Cancel")) else listOf(Hint(Btn.A, "Select"), Hint(Btn.B, "Cancel"))
    override fun exists(id: String) = id == "done" || id == "no" || id == "back" && own || id == "see" && secret || own && keys.exists(id)
    override fun home() = if (own) "k:1:0" else "done"
    override fun press(id: String) { when (id) { "done" -> finish(); "no" -> app.close(this); "back" -> { app.sounds.back(); app.close(this) }; "see" -> seen = !seen; else -> text = keys.press(id, text) } }
    private fun finish() { app.close(this); then(text) }
    override fun button(b: Btn): Boolean { if (!own) return false; when (b) { Btn.X -> if (text.isEmpty()) return false else text = keys.type("Delete", text); Btn.Y -> if (text.isEmpty()) return false else text = keys.type("Space", text); Btn.L1 -> keys.type("Shift", text); Btn.START -> finish(); else -> return false }; return true }
    /** A letter from a real keyboard. */
    fun typed(c: String) { text = when (c) { "\b" -> keys.type("Delete", text); "\n" -> { finish(); text }; else -> text + c } }
    /** The title of the page where the whole one doesn't fit, even in small: on a square screen, or beside a running job. */
    private fun brief() = when (title) { "This archive has a password", "Password for the archive" -> "Password"; "That password is not right" -> "Wrong password"; else -> title }
    private fun shown() = if (secret && !seen) "•".repeat(text.length) else text

    @Composable override fun Draw() {
        val pal = app.pal; val size = LocalSize.current
        if (own) {
            // a page of its own: the keys at the left, the field and the buttons at the right; held upright under each other
            FireBackdrop(pal) {
                Column(Modifier.fillMaxSize().then(if (app.upright) Modifier else Modifier.fireClearOfCamera())) { Strip()
                    var left by remember { mutableStateOf<Int?>(null) }
                    FireHeader(side = app.side, right = { Clock(title = title, less = fireTitle(FireType.SCREEN_TITLE_LONG, pal.text).let { s -> listOf(title to s, brief() to fireTitle(FireType.SCREEN_TITLE, pal.text), brief() to s) }, onRoom = { if (left != it) left = it }) }) {
                        // beside a running job there is less room: what the header really has left
                        val d = LocalDensity.current; val m = rememberTextMeasurer(); val big = fireTitle(FireType.SCREEN_TITLE, pal.text); val less = fireTitle(FireType.SCREEN_TITLE_LONG, pal.text); val real = left
                        fun wide(t: String, s: androidx.compose.ui.text.TextStyle) = m.measure(t, s, softWrap = false, maxLines = 1).size.width
                        val name = if (real != null && wide(title, less) > real) brief() else title
                        val room = real?.takeIf { app.sign != null }?.let { with(d) { (it - 2).toDp() } } ?: (size.width - app.side * 2 - 46.dp - (if (app.upright) 28.dp else 130.dp))
                        FireScreenTitle(name, pal, size = if (with(d) { wide(name, big).toDp() } > room) FireType.SCREEN_TITLE_LONG else FireType.SCREEN_TITLE,
                            onBack = { app.touch { app.sounds.back(); app.close(this@NameQuestion) } }, backFocused = lit("back"), backModifier = Modifier.item(this@NameQuestion, "back", "Back"), animate = app.animate) }
                    val key = if (app.upright) minOf(46.dp, (size.width - app.side * 2 - 45.dp) / 10) else minOf(46.dp, (size.height - 56.dp * 2 - 24.dp - 25.dp) / 6, (size.width * 0.6f - 45.dp) / 10)
                    val field: @Composable (Modifier) -> Unit = { m -> BoxWithConstraints(m) { val room = constraints.maxWidth; val d = LocalDensity.current; val ask = rememberTextMeasurer()
                        fun wide(t: String, s: androidx.compose.ui.text.TextStyle) = ask.measure(t, s, softWrap = false, maxLines = 1).size.width + 1
                        val onButton = fireText(FireType.BUTTON, pal.text, FontWeight.SemiBold); val beside = with(d) { wide("Cancel", onButton) + wide(done, onButton) + 88.dp.roundToPx() + 10.dp.roundToPx() } <= room
                        // a row's edges (18 each), the gap (14) and the switch (44)
                        val whole = with(d) { wide(SHOW, fireText(FireType.ROW, pal.text, FontWeight.SemiBold)) + 94.dp.roundToPx() } <= room
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        // the field's edges (18 each) and the caret (3)
                        val asks = if (wide(hint, fireText(FireType.ROW, pal.sub)) + with(d) { 39.dp.roundToPx() } <= room || hint != "Name of the folder") hint else "Name"
                        FireField(shown(), asks, pal, false, Modifier.fillMaxWidth(), icon = null, animate = app.animate, typing = true)
                        if (secret) FireSettingRow(if (whole) SHOW else "Show it", pal, lit("see"), Modifier.item(this@NameQuestion, "see", SHOW), animate = app.animate) { FireSwitch(seen, pal, onFocusFill = lit("see")) }
                        if (beside) Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { Pill(this@NameQuestion, "no", "Cancel", style = FireButtonStyle.Quiet); Pill(this@NameQuestion, "done", done, style = FireButtonStyle.Accent) }
                        // no room beside each other: under each other, as wide as the field, and what one came for first
                        else { Pill(this@NameQuestion, "done", done, Modifier.fillMaxWidth(), FireButtonStyle.Accent); Pill(this@NameQuestion, "no", "Cancel", Modifier.fillMaxWidth(), FireButtonStyle.Quiet) }
                    } } }
                    if (app.upright) Column(Modifier.weight(1f).padding(horizontal = app.side, vertical = 12.dp), Arrangement.spacedBy(20.dp)) { field(Modifier); keys.Draw(this@NameQuestion, key) }
                    else Row(Modifier.weight(1f).padding(horizontal = app.side, vertical = 12.dp), Arrangement.spacedBy(24.dp)) { keys.Draw(this@NameQuestion, key); field(Modifier.weight(1f)) }
                    FireBottomBar(pal, hintsOf(this@NameQuestion), side = app.side)
                }
            }
        } else Middle { Box(Modifier.imePadding()) {
            val sc = androidx.compose.foundation.rememberScrollState()
            FireDialogCard(title, pal, content = { Giving(sc) {
                val f = remember { FocusRequester() }
                var v by remember { val e = text.length - (if (select) Names.ending(text).length else 0); mutableStateOf(TextFieldValue(text, if (text.isEmpty()) TextRange.Zero else TextRange(0, e))) }
                LaunchedEffect(Unit) { runCatching { f.requestFocus() } }
                BasicTextField(v, { v = it; text = it.text }, Modifier.fillMaxWidth().focusRequester(f), singleLine = true, textStyle = fireText(FireType.ROW, pal.text), cursorBrush = SolidColor(pal.accent),
                    visualTransformation = if (secret && !seen) PasswordVisualTransformation() else VisualTransformation.None,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done, keyboardType = if (secret) KeyboardType.Password else KeyboardType.Text, autoCorrectEnabled = false), keyboardActions = KeyboardActions(onDone = { finish() }),
                    // the kit's field for Android's keyboard (FireTypeField) knows neither a selection nor a hidden password, so its look is drawn here
                    decorationBox = { inner -> Box(Modifier.height(42.dp).fireGlass(pal, RoundedCornerShape(FireSpec.PILL_RADIUS)).padding(horizontal = 18.dp), contentAlignment = Alignment.CenterStart) { if (v.text.isEmpty()) Txt(hint, FireType.ROW, pal.sub); inner() } })
                if (secret) FireSettingRow("Show the password", pal, lit("see"), Modifier.padding(top = 8.dp).item(this@NameQuestion, "see"), animate = app.animate) { FireSwitch(seen, pal, onFocusFill = lit("see")) }
            } }) { Key("no", "Cancel"); Key("done", done, true) }
        } }
    }
}

/** What stands before the words in the search field: the round arrow with its gap, the field's edge, its icon and the caret, and its edge at the right. */
private val FIELD_BEFORE = BEFORE_TITLE + 18.dp + 18.dp + 10.dp + 3.dp + 18.dp

/** Search by name, in a folder or everywhere. */
class SearchScreen(app: App, private val dir: java.io.File?) : Layer(app, if (app.ownKeys) "k:1:0" else "field") {
    var query by mutableStateOf(""); private set
    var hits by mutableStateOf<List<Entry>>(emptyList()); private set
    var looking by mutableStateOf(false); private set
    private var everywhere by mutableStateOf(dir == null)
    private val keys = Keys(app) { shift -> fireSearchRows(app.size.width, app.size.height, shift) }; private val own = app.ownKeys
    override val busy get() = looking
    override val rows = Rows.plain("s") { hits.size }
    /** The hints of every Firelight search, from the kit. */
    override val hints get() = if (!own) listOfNotNull(if (rows.index(focus.at) != null) Hint(Btn.A, "Open") else if (focus.at == "field") null else Hint(Btn.A, "Select"), if (rows.index(focus.at) != null) Hint(Btn.X, "Options") else null, Hint(Btn.B, "Back")) else if (focus.at == "wider") listOf(Hint(Btn.L1, "Keys"), Hint(Btn.A, "Select"), Hint(Btn.B, "Back"))
        else fireSearchHints(query.isNotEmpty(), hits.isNotEmpty() || wider, rows.index(focus.at) != null).map { Hint(Btn.valueOf(it.key.uppercase()), if (it.key == "R1" && wider) "Everywhere" else it.label) }
    /** Nothing found in this folder: the button that searches everywhere stands in the box. */
    private val wider get() = dir != null && !everywhere && !looking && hits.isEmpty() && query.isNotBlank()
    /** That button was just pressed: the first result gets the focus, unless something else is pressed meanwhile. */
    private var goThere = false
    override fun exists(id: String) = id == "where" && dir != null || id == "wider" && wider || id == "field" && !own || id == "back" || own && keys.exists(id) || (rows.index(id) ?: -1) in hits.indices
    override fun home() = if (own) "k:1:0" else "back"
    private var stop = Stopper(); private var job: kotlinx.coroutines.Job? = null
    fun ask(q: String) {
        query = q; stop.stop(); val st = Stopper(); stop = st; job?.cancel()
        if (q.isBlank()) { hits = emptyList(); looking = false; settle(); return }
        looking = true; val roots = if (everywhere || dir == null) app.volumes.map { it.root } else listOf(dir); val hidden = app.s.hidden
        job = app.later(if (app.animate) 250 else 0) { app.work({ runCatching { Finder.find(roots, q, hidden, st) }.getOrNull() }) { l -> if (st === stop && l != null) { hits = fireSearchOrder(l.sortedBy { it.path }, q) { it.name }.map { Entry(it, it.name, it.isDirectory, if (it.isDirectory) 0 else it.length(), it.lastModified()) }; looking = false; if (goThere) { goThere = false; if (hits.isNotEmpty() && focus.at == back) focus.at = rows.id(0) }; settle() } } }
    }
    override fun press(id: String) { val i = rows.index(id); when {
        i != null -> { val e = hits[i]; app.close(this); if (e.folder) app.showFolder(e.file) else { app.showFolder(e.file.parentFile!!, e.file); if (e.kind != Kind.ARCHIVE) openFile(app, e.file, listOf(e.file)) else openFile(app, e.file, emptyList()) } }
        id == "wider" -> { everywhere = true; focus.at = back; goThere = true; ask(query) }
        id == "where" -> { everywhere = !everywhere; ask(query) }; id == "back" -> { app.sounds.back(); back() }; id == "field" -> Unit
        else -> { key = id; put(keys.press(id, query)) } } }
    /** What was typed now. A space only counts after a letter. */
    private fun put(q: String) { if (q == query || q == "$query " && (query.isEmpty() || query.endsWith(' '))) return; goThere = false; ask(q) }
    /** The key that had the focus last: L1 goes back to it from a result. */
    private var key = "k:1:0"
    private val back get() = if (own) key else home()
    /** The results stand below the keys, not beside them. */
    private var below = false
    /** The button stands in the middle of the box: from every key at that side the way leads to it, as to a result, and back. */
    override fun move(dir: Btn): Boolean { val from = focus.at; val onKey = keys.at(from) != null; if (onKey) key = from; if (super.move(dir)) return true
        if (from == "wider" && own && dir == Btn.LEFT && !below) { focus.at = key; return true }
        if (!onKey || !wider || dir != if (below) Btn.DOWN else Btn.RIGHT) return false; focus.at = "wider"; return true }
    override fun button(b: Btn): Boolean { val i = rows.index(focus.at)
        if (i != null) when (b) { Btn.X -> app.show(OptionsMenu(app, listOf(hits[i].file), null)); Btn.L1 -> { if (!own) return false; focus.at = key }; else -> return false }
        else if (focus.at == "wider") { if (b != Btn.L1 || !own) return false; focus.at = key }
        else if (b == Btn.R1) { if (hits.isEmpty() && !wider) return false; if (keys.at(focus.at) != null) key = focus.at; focus.at = if (wider) "wider" else rows.id(rows.last.coerceIn(hits.indices)) }
        else if (!own) return false
        else when (b) { Btn.L1 -> keys.type("Shift", query); Btn.X, Btn.Y, Btn.SELECT -> { if (query.isEmpty()) return false; put(keys.type(when (b) { Btn.X -> "Delete"; Btn.Y -> "Space"; else -> "Clear" }, query)) }; else -> return false }
        return true }
    val page get() = own
    /** A letter from a real keyboard. Enter stays with the item that has the focus. */
    fun typed(c: String): Boolean { if (c == "\n") return false; put(if (c == "\b") keys.type("Delete", query) else query + c); return true }
    override fun back(): Boolean { stop.stop(); app.close(this); return true }

    @Composable private fun Results() {
        val now = app.device.now(); val h = app.device.h24(); Follow(this, rows, app.animate)
        androidx.compose.foundation.lazy.LazyColumn(Modifier.fillMaxSize().fireListFade(rows.state), rows.state) { items(hits.size, key = { hits[it].file.path }) { i -> val e = hits[i]; val id = rows.id(i); val where = app.wayTo(e.file.parentFile!!).joinToString(" › ") { it.first }
            FileRow(this@SearchScreen, id, e.name, e.kind.icon, Modifier.item(this@SearchScreen, id), sub = where + if (e.folder) "" else " · " + Words.size(e.size), short = where, tall = true, plain = true, high = if (flat) 52.dp else 60.dp) } }
    }
    /** The keys are lower and have a row fewer, so that three results stand below them. */
    private val flat get() = fireSearchLow(app.size.width, app.size.height)
    private fun count() = if (query.isBlank()) "Type a name" else if (looking) "Looking…" else if (hits.size >= Finder.MOST) "The first ${Finder.MOST}" else if (hits.size == 1) "1 found" else "${hits.size} found"
    private val place get() = if (everywhere || dir == null) "Search everywhere" else "Search in ${app.nameOf(dir)}"
    @Composable private fun Where() { if (dir != null) Pill(this, "where", if (everywhere) "Everywhere" else app.nameOf(dir)) }
    /** What stands in the box while there are no results. */
    @Composable private fun empty(under: Boolean) = if (hits.isNotEmpty() || looking) null else if (query.isBlank()) FireSearchEmpty("Search your files", (if (!own) "Type a name." else if (under) "Pick letters above." else "Pick letters on the left.") + " Results show up here.")
        else FireSearchEmpty("Nothing found", if (everywhere || dir == null) "No file or folder has “${query.trim()}” in its name." else "Not in ${app.nameOf(dir)}.", if (wider) FireSearchButton("Search everywhere", "Everywhere", lit("wider"), Modifier.item(this, "wider", "Search everywhere")) else null)
    @Composable override fun Draw() {
        val pal = app.pal; val size = LocalSize.current; val hints = hintsOf(this); val under = fireSearchBelow(size.width, size.height); below = under
        val key = minOf(fireSearchKey(size.width), (size.width - app.side * 2 - 27.dp) / 10, if (under) 46.dp else (size.height - 56.dp * 2 - 24.dp - 25.dp) / 6); val high = if (flat) minOf(key, fireSearchKeyHeight(size.width, size.height)) else key
        // the words in the empty field: whole, or only "Search"; never cut, so beside a long folder's name its icon says it alone
        val fieldText = fireText(FireType.ROW, pal.sub); var left by remember { mutableStateOf<Int?>(null) }; val m = rememberTextMeasurer(); val asks = left.let { r -> if (r == null) place else listOf(place, "Search").firstOrNull { m.measure(it, fieldText, softWrap = false, maxLines = 1).size.width <= r } ?: "" }
        Column(Modifier.fillMaxSize().then(if (app.upright) Modifier else Modifier.fireClearOfCamera())) { Strip()
            FireSearchScreen(FireApp.Woodpile, query, asks, count(), pal, Modifier.weight(1f), keys = own, upright = under, headerRight = { Where(); Clock(title = place, before = FIELD_BEFORE, style = fieldText, less = listOf("Search" to fieldText, "" to fieldText), onRoom = { if (left != it) left = it }) }, low = flat, keyGrid = { keys.Draw(this@SearchScreen, key, high = high) },
                onBack = { app.touch { app.sounds.back(); back() } }, backFocused = lit("back"), backModifier = Modifier.item(this@SearchScreen, "back", "Back"), typing = keys.at(focus.at) != null, field = if (own) null else ({ m -> Field(m, asks) }),
                empty = empty(under), side = app.side, animate = app.animate, bar = { if (hints.isNotEmpty()) HintBar(this@SearchScreen, hints) else if (!app.showsHints) Spacer(Modifier.height(FireSpec.EDGE)) else Spacer(Modifier.height(FireSpec.BAR)) }, results = { Results() }) }
    }
    /** The field for Android's keyboard. */
    @Composable private fun Field(m: Modifier, asks: String) { val f = remember { FocusRequester() }; LaunchedEffect(Unit) { runCatching { f.requestFocus() } }
        FireTypeField(query, asks, app.pal, { put(it) }, m.focusRequester(f), keyboard = KeyboardOptions(imeAction = ImeAction.Search, autoCorrectEnabled = false)) }
}
