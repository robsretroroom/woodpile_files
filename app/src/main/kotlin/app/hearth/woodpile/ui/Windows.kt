package app.hearth.woodpile.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hearth.woodpile.BuildConfig
import app.hearth.woodpile.Kind
import app.hearth.woodpile.Sort
import app.hearth.woodpile.Words
import app.hearth.woodpile.archive.Archives
import app.hearth.woodpile.archive.Pack
import app.hearth.woodpile.files.*
import app.hearth.woodpile.firelight.*
import java.io.File

/** A window over the screen. Its buttons are "b:0", "b:1" and so on. */
abstract class Window(app: App, first: String) : Layer(app, first) {
    override val over = true
    /** A small menu beside its item dims only half as much. */
    open val light = false
    override val hints get() = listOf(Hint(Btn.A, "Select"), Hint(Btn.B, "Back"))
    /** What stands above the buttons, when there is more of it than room. */
    private val inner = ScrollState(0)
    /** Up and down go from one item to the next; where there is none, they scroll what stands above the buttons. */
    override fun move(dir: Btn): Boolean = super.move(dir) || (dir == Btn.UP || dir == Btn.DOWN) && inner.by(if (dir == Btn.UP) -120f else 120f)
    /** The buttons always keep their full height. [gives]: the content gives way and scrolls when there isn't room for all of it. */
    @Composable protected fun Card(title: String, text: String? = null, content: (@Composable ColumnScope.() -> Unit)? = null, bare: Boolean = false, gives: Boolean = true, buttons: @Composable RowScope.() -> Unit) =
        Middle { FireDialogCard(title, app.pal, text = text, buttonsTop = if (bare) 0.dp else 24.dp, content = content?.let { c -> if (gives) ({ Giving(inner, c) }) else c }, buttons = buttons) }
}

/** The part of a window that gives way to its buttons. */
@Composable fun ColumnScope.Giving(sc: ScrollState, content: @Composable ColumnScope.() -> Unit) = Column(Modifier.weight(1f, false).wider().fireListFade(sc).verticalScroll(sc).padding(horizontal = FireSpec.EDGE), content = content)

/** A window in the middle. Android's click areas stay outside of it: with one around it Compose would crash. */
@Composable fun Middle(content: @Composable () -> Unit) = Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { content() }

/** An answer to a question. [main]: the one with the accent; [safe]: the focus starts here. */
class Act(val word: String, val main: Boolean = false, val danger: Boolean = false, val run: () -> Unit = {})

open class Question(app: App, private val title: String, val text: String?, private val acts: List<Act>, private val start: Int = acts.lastIndex, private val content: (@Composable ColumnScope.() -> Unit)? = null) : Window(app, "b:$start") {
    override fun exists(id: String) = id.startsWith("b:") && id.drop(2).toInt() in acts.indices
    override fun home() = "b:$start"
    override fun press(id: String) { val a = acts[id.drop(2).toInt()]; app.close(this); a.run() }
    @Composable override fun Draw() = Card(title, text, content) {
        // too many for one row on a narrow screen: the row wraps
        @OptIn(ExperimentalLayoutApi::class)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            acts.forEachIndexed { i, a -> Pill(this@Question, "b:$i", a.word, style = if (a.danger) FireButtonStyle.Danger else if (a.main) FireButtonStyle.Accent else if (acts.any { it.main || it.danger }) FireButtonStyle.Quiet else FireButtonStyle.Glass) }
        }
    }
}

/** Moving to the trash. The focus starts on Cancel. For saves and backups it says whose they are and offers a copy first. */
fun TrashQuestion(app: App, what: List<File>, owner: String?, then: () -> Unit): Question {
    val names = app.things(what); val where = app.hearth.folderOf(what.first()) != null; val saves = what.any { app.hearth.inSaves(it) }
    val text = when {
        owner == null -> "${if (what.size == 1) "It stays" else "They stay"} there for 30 days, and you can put ${if (what.size == 1) "it" else "them"} back." + if (where) " Other Firelight apps use this folder." else ""
        else -> { val who = owner.ifEmpty { if (saves) "Your emulators" else "Your Firelight apps" }; val use = if (owner.isEmpty()) "use" else "uses"
            "$who $use ${if (what.size == 1) "this" else "these"}. Without ${if (what.size == 1) "it" else "them"}, " + (if (saves) "games can lose their progress" else "you can’t restore from ${if (what.size == 1) "it" else "them"}") + ". ${if (what.size == 1) "It stays" else "They stay"} in the trash for 30 days." }
    }
    val del = Act("Move to trash", main = true) { app.trashNow(what, then) }
    val acts = if (owner != null) listOf(Act("Cancel"), Act("Make a copy first") { app.open(TwoSides(app, what, false)) }, del) else listOf(Act("Cancel"), del)
    return Question(app, if (owner != null) (if (saves) "These are saves" else "These are backups") else "Move $names to the trash?", text, acts, 0)
}

/** A name that is taken. */
class ClashQuestion(app: App, private val c: Clash, private val answer: (Answer) -> Unit) : Window(app, "keep") {
    private var all by mutableStateOf(false)
    override val hints get() = listOf(Hint(Btn.A, "Select"), Hint(Btn.B, "Stop"))
    override fun exists(id: String) = id == "keep" || id == "skip" || id == "replace" && c.mayReplace || id == "all" && c.others > 0
    override fun home() = "keep"
    override fun press(id: String) { if (id == "all") { all = !all; return }; app.close(this); answer(Answer(when (id) { "keep" -> Choice.KEEP_BOTH; "skip" -> Choice.SKIP; else -> Choice.REPLACE }, all)) }
    override fun back(): Boolean { app.close(this); answer(Answer(Choice.STOP)); return true }
    @Composable override fun Draw() {
        val pal = app.pal; val a = c.there; val b = c.coming; val h = app.device.h24()
        val days = Words.daysAgo(a.lastModified(), b.lastModified())
        Card(if (c.folders) "The folder ${a.name} is already there" else "${a.name} is already there", if (c.folders) "Together puts everything into the one that is there, and asks again for files with the same name." else if (!c.mayReplace) (if (app.hearth.fixed(a)) "It marks the Hearth folder, so it can’t be replaced." else null) else null, content = {
            if (!c.folders) Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max), Arrangement.spacedBy(12.dp)) {
                Side("There now", a, false, h, Modifier.weight(1f)); Side("New" + if (days > 0) ", ${if (days == 1) "1 day" else "$days days"} later" else if (days < 0) ", ${if (days == -1) "1 day" else "${-days} days"} older" else "", b, true, h, Modifier.weight(1f))
            }
            if (c.others > 0) FireSettingRow(if (c.others == 1) "Same for the other one" else "Same for the other ${c.others}", pal, lit("all"), Modifier.padding(top = 10.dp).follow(this@ClashQuestion, "all").item(this@ClashQuestion, "all"), animate = app.animate) { FireSwitch(all, pal, onFocusFill = lit("all")) }
        }) { Pill(this@ClashQuestion, "skip", "Skip"); if (c.mayReplace) Pill(this@ClashQuestion, "replace", if (c.folders) "Together" else "Replace"); Pill(this@ClashQuestion, "keep", "Keep both") }
    }
    @Composable private fun Side(cap: String, f: File, new: Boolean, h: Boolean, m: Modifier) {
        val pal = app.pal; val shape = RoundedCornerShape(FireSpec.ROW_RADIUS)
        Column(m.fillMaxHeight().background(pal.bg.copy(alpha = 0.5f), shape).border(1.dp, pal.line, shape).padding(14.dp), Arrangement.spacedBy(3.dp)) { Caps(cap, if (new) pal.accent else pal.text); Txt(Words.moment(f.lastModified(), h)); Txt(if (f.isDirectory) "Folder" else Words.size(f.length()), FireType.SMALL, pal.sub) }
    }
}

/** What is going on, with its bar and Stop. It can go on behind the screen. */
class JobWindow(app: App, private val r: Running) : Window(app, "hide") {
    override val hints get() = listOf(Hint(Btn.A, "Select"), Hint(Btn.B, "Hide"))
    override fun exists(id: String) = id == "hide" || id == "stop"
    override fun home() = "hide"
    override fun press(id: String) { if (id == "stop") r.stop.stop() else app.close(this) }
    @Composable override fun Draw() = Card(r.title, null, gives = false, content = { FireDownloading(r.progress?.share, app.pal, false, animate = app.animate) { Txt(r.sub, FireType.BODY, app.pal.sub) } }) { Pill(this@JobWindow, "stop", "Stop"); Pill(this@JobWindow, "hide", "Hide") }
}

/** What didn't work, with the reasons. */
class Troubles(app: App, private val o: Outcome) : Window(app, "ok") {
    override val hints get() = listOf(Hint(Btn.A, "OK"))
    override fun exists(id: String) = id == "ok"
    override fun home() = "ok"
    override fun press(id: String) = app.close(this)
    @Composable override fun Draw() {
        val l = o.failures; val same = l.map { it.why }.toSet().singleOrNull()
        Card(if (o.done > 0) "Not everything worked" else "That didn’t work", (if (o.done > 0) "${if (o.done == 1) "1 is" else "${o.done} are"} done. " else "") + (if (same != null) why(same) + "." else ""), content = if (l.all { it.path.isEmpty() }) null else ({
            l.take(4).forEach { f -> Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) { FireEmberDot(false, app.pal); Column { FileName(File(f.path).name.ifEmpty { f.path }, fireText(FireType.BODY, androidx.compose.ui.graphics.Color.Unspecified), app.pal.text); if (same == null) Txt(why(f.why), FireType.SMALL, app.pal.sub, lines = 2) } } }
            if (l.size > 4) Txt("and ${l.size - 4} more", FireType.SMALL, app.pal.sub)
        })) { Pill(this@Troubles, "ok", "OK") }
    }
}

/** A list to choose from: "c:0", "c:1" and so on. */
class Choose(app: App, private val title: String, private val words: List<String>, private val now: Int, private val subs: List<String>? = null, private val pick: (Int) -> Unit) : Window(app, "c:" + now.coerceAtLeast(0)) {
    override fun exists(id: String) = id.startsWith("c:") && id.drop(2).toInt() in words.indices
    override fun home() = "c:0"
    override fun press(id: String) { app.close(this); pick(id.drop(2).toInt()) }
    override fun move(dir: Btn): Boolean { settle(); val i = focus.at.drop(2).toInt() + (if (dir == Btn.UP) -1 else if (dir == Btn.DOWN) 1 else return false); if (i !in words.indices) return false; focus.at = "c:$i"; return true }
    @Composable override fun Draw() {
        val sc = rememberScrollState()
        Middle { FireDialogCard(title, app.pal, buttonsTop = 0.dp, content = {
            Giving(sc) { Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                words.forEachIndexed { i, w ->
                    Box(Modifier.follow(this@Choose, "c:$i")) { FireRow(w, app.pal, lit("c:$i"), Modifier.item(this@Choose, "c:$i", w), sub = subs?.getOrNull(i), ember = if (now >= 0) i == now else null, animate = app.animate) } }
            } }
        }) {} }
    }
}
fun SortMenu(app: App, l: Listing) = Choose(app, "Sort ${app.nameOf(l.dir)} by", Sort.entries.map { it.words }, l.sort.ordinal) { i -> app.change { it.copy(sorts = it.sorts + (l.dir.path to Sort.entries[i])) }; l.resort() }

/**
 * The entries of a menu, each [high] with [gap] between them. When only a little room is missing, the gaps go and the entries get as low
 * as [low], so that all of them fit. Else the list scrolls, and only when the entry with the focus isn't fully there, clear of the fade.
 */
@Composable
private fun ColumnScope.Entries(app: App, n: Int, at: Int, high: Dp, low: Dp, gap: Dp, row: @Composable (Int, Dp) -> Unit) = BoxWithConstraints(Modifier.weight(1f, false)) {
    val fits = high * n + gap * (n - 1) <= maxHeight; val tight = !fits && low * n <= maxHeight
    val d = LocalDensity.current
    // in whole pixels, or the rounded entries together would be one pixel too high
    val h = if (tight) minOf(high, with(d) { kotlin.math.floor((maxHeight / n).toPx()).toDp() }) else high; val g = if (tight) (maxHeight - h * n).coerceAtLeast(0.dp) / maxOf(1, n - 1) else gap
    val sc = rememberScrollState()
    LaunchedEffect(at, sc.maxValue, h) { with(d) {
        if (sc.maxValue == 0) return@LaunchedEffect
        val to = if (at == 0) 0 else if (at == n - 1) sc.maxValue else sc.value + Math.round(fireAirScroll(((h.roundToPx() + g.roundToPx()) * at).toFloat() - sc.value, h.toPx(), sc.viewportSize.toFloat(), FireSpec.LIST_AIR.toPx()))
        if (to != sc.value) { if (app.animate) sc.animateScrollTo(to) else sc.scrollTo(to) }
    } }
    Column(Modifier.fireListFade(sc).verticalScroll(sc).semantics { testTag = "entries" }, Arrangement.spacedBy(g)) { repeat(n) { row(it, h) } }
}

/** What can be done with a file, a folder, or everything that is marked. */
class OptionsMenu(app: App, private val what: List<File>, private val from: FolderScreen?) : Window(app, "o:0") {
    override val light = true
    private class Opt(val word: String, val icon: List<String>, val run: () -> Unit)
    private val one = what.singleOrNull(); private val dir = one?.isDirectory == true
    private val opts: List<Opt> = buildList {
        val clear = { from?.marks?.clear(); Unit }
        if (what.isNotEmpty()) {
            if (one != null && !dir) { add(Opt("Open with", FireIcons.openWith) { if (!app.device.openWith(one)) app.say("No app opens this kind of file", null) }); if (Archives.isArchive(one.name)) add(Opt("Unpack", FireIcons.archive) { app.show(UnpackQuestion(app, one, null)) }) }
            add(Opt("Copy", FireIcons.copy) { app.open(TwoSides(app, what, false)) }); add(Opt("Move", FireIcons.move) { app.open(TwoSides(app, what, true)) })
            if (one != null) add(Opt("Rename", FireIcons.rename) { rename(app, one) { n -> from?.goTo(n) } })
            if (what.none { it.isDirectory }) add(Opt("Share", FireIcons.share) { if (!app.device.share(what)) app.say("No app takes this", null) })
            add(Opt("Pack", FireIcons.archive) { app.show(PackQuestion(app, what) { clear() }) })
            if (dir) { val p = one!!.path in (app.s.pins ?: emptyList()); add(Opt(if (p) "Unpin" else "Pin", FireIcons.bookmark) { app.pin(one, !p) }) }
            if (one != null) add(Opt("Details", FireIcons.system) { app.show(Details(app, one)) })
            add(Opt("Delete", FireIcons.trash) { app.askTrash(what) { clear() } })
        } else if (from != null) { add(Opt("New folder", FireIcons.folder) { from.newFolder() }); val d = from.dir; val p = d.path in (app.s.pins ?: emptyList()); if (app.volumes.none { it.root == d }) add(Opt(if (p) "Unpin this folder" else "Pin this folder", FireIcons.bookmark) { app.pin(d, !p) }) }
    }
    override fun exists(id: String) = id.startsWith("o:") && id.drop(2).toInt() in opts.indices
    override fun home() = "o:0"
    override fun press(id: String) { val o = opts[id.drop(2).toInt()]; app.close(this); o.run() }
    override fun move(dir: Btn): Boolean { settle(); val i = focus.at.drop(2).toInt() + (if (dir == Btn.UP) -1 else if (dir == Btn.DOWN) 1 else return false); if (i !in opts.indices) return false; focus.at = "o:$i"; return true }
    @Composable override fun Draw() {
        val pal = app.pal
        run {
            Box(Modifier.fillMaxSize().padding(horizontal = app.side, vertical = 8.dp), contentAlignment = Alignment.BottomEnd) {
                FirePopupMenu(pal) {
                    val name = one?.let { app.nameOf(it) } ?: if (what.isEmpty()) from?.dir?.let(app::nameOf).orEmpty() else "${what.size} marked"
                    Column(Modifier.padding(start = 16.dp, end = 12.dp, top = 8.dp, bottom = 8.dp)) { Title(name, FireType.MENU_TITLE); if (one != null) Txt((if (dir) "Folder" else Words.size(one.length())) + ", in " + app.nameOf(one.parentFile!!), FireType.SMALL, pal.sub) }
                    Entries(app, opts.size, focus.at.drop(2).toIntOrNull() ?: 0, 41.dp, 35.dp, 0.dp) { k, h -> val o = opts[k]; val lit = lit("o:$k")
                        Row(Modifier.fillMaxWidth().fireFocus(lit, FireFocusKind.Dense, 14.dp, pal, app.animate).height(h).fireFocusFill(lit, pal, RoundedCornerShape(14.dp), app.animate).item(this@OptionsMenu, "o:$k", o.word).padding(horizontal = 16.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
                            FireIcon(o.icon, fireInk(lit, pal.onFocusAccent, pal.text, app.animate), size = 19.dp); Txt(o.word, FireType.ROW, fireInk(lit, pal.onFocus, pal.text, app.animate)) } }
                }
            }
        }
    }
}
fun rename(app: App, f: File, then: (File) -> Unit = {}) {
    if (app.hearth.fixed(f)) { app.say(why(Why.HEARTH), false, true); return }
    fun ask() = app.show(NameQuestion(app, "Rename", f.name, "New name", select = !f.isDirectory) { n -> app.work({ runCatching { app.mover.rename(f, n) } }) { r -> r.onSuccess { app.player.gone(listOf(f)); app.repin(f, it); app.touchedFiles(listOf(f, it)); then(it) }.onFailure { app.say(nameTrouble(it, n), false, true) } } })
    // in the Hearth folder every change is asked for first
    if (app.hearth.folderOf(f) != null) app.show(Question(app, "Rename it in the Hearth folder?", (app.hearth.ownerOf(f)?.ifEmpty { null }?.let { "$it uses it and may not find it under another name." } ?: "Other Firelight apps use this folder and may not find it under another name."), listOf(Act("Cancel"), Act("Rename", main = true) { ask() }), 0)) else ask()
}
fun nameTrouble(e: Throwable, name: String): String = when (val w = whyOf(e)) { Why.SAME_PLACE -> "$name is already there"; Why.NAME -> when (Names.wrong(name)) { Names.Bad.SIGNS -> "A name can’t have / \\ : * ? \" < > |"; Names.Bad.LONG -> "This name is too long"; Names.Bad.EMPTY -> "Type a name first"; Names.Bad.DOTS -> "A name can’t begin with a space or end with a space or a dot"; else -> why(w) }; else -> why(w) }

/** The menu of the app itself, on Start. */
class StartMenu(app: App, private val from: Layer) : Window(app, "m:0") {
    override val light = true
    private class Opt(val word: String, val icon: List<String>, val value: String? = null, val run: () -> Unit)
    private val opts: List<Opt> = buildList {
        add(Opt("Settings", FireIcons.settings) { app.open(SettingsHome(app)) }) // the first row in every Firelight app
        app.running?.let { r -> add(Opt(r.title, FireIcons.activity) { app.show(JobWindow(app, r)) }) }
        val f = from as? FolderScreen
        if (f != null) {
            add(Opt("Home", FireIcons.home) { app.goHome() }); add(Opt("Search here", FireIcons.search) { app.open(SearchScreen(app, f.dir)) }); add(Opt("New folder", FireIcons.folder) { f.newFolder() })
            add(Opt("View", if (f.grid) FireIcons.grid else FireIcons.list, f.viewWord) { f.turnView() }); add(Opt("Sort by", FireIcons.sortBy, f.list.sort.words) { app.show(SortMenu(app, f.list)) })
        } else add(Opt("Search", FireIcons.search) { app.open(SearchScreen(app, null)) })
        add(Opt("Free up space", FireIcons.biggest) { app.volumes.firstOrNull()?.let { app.open(SpaceScreen(app, it)) } }); add(Opt("Trash", FireIcons.trash) { app.open(TrashScreen(app)) })
    }
    override fun exists(id: String) = id.startsWith("m:") && id.drop(2).toInt() in opts.indices
    override fun home() = "m:0"
    override fun press(id: String) { val o = opts[id.drop(2).toInt()]; app.close(this); o.run() }
    override fun button(b: Btn) = if (b == Btn.START) { app.sounds.back(); app.close(this); true } else false
    override fun move(dir: Btn): Boolean { settle(); val i = focus.at.drop(2).toInt() + (if (dir == Btn.UP) -1 else if (dir == Btn.DOWN) 1 else return false); if (i !in opts.indices) return false; focus.at = "m:$i"; return true }
    @Composable override fun Draw() {
        run { Box(Modifier.fillMaxSize().padding(horizontal = 16.dp), contentAlignment = Alignment.BottomEnd) {
            FireMenuPanel("Menu", app.pal) { Entries(app, opts.size, focus.at.drop(2).toIntOrNull() ?: 0, 48.dp, 48.dp, 2.dp) { k, _ -> val o = opts[k]; MenuRow(this@StartMenu, "m:$k", o.word, o.icon, trailing = o.value?.let { v -> { Txt(v, FireType.SMALL, if (lit("m:$k")) app.pal.onFocusSub else app.pal.sub) } }) } }
        } }
    }
}

/** Everything about one file or folder. */
class Details(app: App, private val f: File) : Window(app, "ok") {
    override fun exists(id: String) = id == "ok"; override fun home() = "ok"; override fun press(id: String) = app.close(this)
    @Composable override fun Draw() {
        val s by produceState<Size?>(null) { value = kotlinx.coroutines.withContext(app.io) { runCatching { sizeOf(f.toPath()) }.getOrNull() } }
        val facts by produceState<Pair<String, String>?>(null) { value = kotlinx.coroutines.withContext(app.io) { Facts.of(app, Entry(f, f.name, f.isDirectory, 0, 0)) } }
        Card(f.name, null, content = {
            val l = listOfNotNull("Kind" to if (f.isDirectory) "Folder" else Kind.words(f.name), "Size" to (s?.let { Words.size(it.bytes) + if (f.isDirectory) ", ${Words.files(it.files)}" else "" } ?: "Counting…"), facts, "Changed" to Words.moment(f.lastModified(), app.device.h24()), "Where" to app.wayTo(f.parentFile ?: f).joinToString(" › ") { it.first })
            l.forEach { (k, v) -> Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), Arrangement.spacedBy(16.dp)) { Txt(k, FireType.BODY, app.pal.sub, Modifier.width(110.dp)); Txt(v, FireType.BODY, modifier = Modifier.weight(1f), lines = 3) } }
        }) { Pill(this@Details, "ok", "Close", style = FireButtonStyle.Quiet) }
    }
}

/** How to pack: the kind, and a password for zip. */
class PackQuestion(app: App, private val what: List<File>, private val then: () -> Unit) : Window(app, "go") {
    private var kind by mutableStateOf(Packs.ZIP)
    private var password by mutableStateOf<String?>(null)
    private val dir = what.first().parentFile!!
    override fun exists(id: String) = id in listOf("kind", "go", "no") || id == "lock" && kind == Packs.ZIP
    override fun home() = "go"
    override fun press(id: String) { when (id) {
        "kind" -> app.show(Choose(app, "Kind of archive", Packs.words, Packs.all.indexOf(kind), Packs.subs) { kind = Packs.all[it] })
        "lock" -> if (password != null) password = null else app.show(NameQuestion(app, "Password for the archive", "", "Password", done = "Set", secret = true) { password = it.ifEmpty { null } })
        "no" -> app.close(this)
        else -> { app.close(this); val name = if (what.size == 1) (if (what[0].isDirectory) what[0].name else Names.base(what[0].name)) else dir.name.ifEmpty { "Files" }
            app.show(NameQuestion(app, "Name of the archive", name, "Name", done = "Pack") { n -> if (Names.wrong(n + kind.end) != null) app.say(nameTrouble(FileTrouble(Why.NAME, n), n), false) else app.run("Packing", what.size, n + kind.end, { st, _, rep -> app.archives.pack(what, dir, n + kind.end, kind, password.takeIf { kind == Packs.ZIP }, stop = st, report = rep) }) { o -> then(); app.tell(o, "Packed into ${o.made.firstOrNull()?.name}"); (app.screen as? FolderScreen)?.goTo(o.made.firstOrNull()) } }) }
    } }
    @Composable override fun Draw() = Card("Pack ${app.things(what)}", null, content = {
        FireSettingRow("Kind", app.pal, lit("kind"), Modifier.follow(this@PackQuestion, "kind").item(this@PackQuestion, "kind"), animate = app.animate) { FireSettingValue(Packs.words[Packs.all.indexOf(kind)], app.pal, lit("kind"), animate = app.animate) }
        if (kind == Packs.ZIP) FireSettingRow("Password", app.pal, lit("lock"), Modifier.follow(this@PackQuestion, "lock").item(this@PackQuestion, "lock"), sub = "Without it nobody can open the archive, not even you", animate = app.animate) { FireSwitch(password != null, app.pal, onFocusFill = lit("lock")) }
    }) { Pill(this@PackQuestion, "no", "Cancel", style = FireButtonStyle.Quiet); Pill(this@PackQuestion, "go", "Next", style = FireButtonStyle.Accent) }
}

/** Where to unpack to. [only]: what is marked in the archive, null for everything. */
class UnpackQuestion(app: App, private val f: File, private val only: Set<String>?, private val password: String? = null, private val files: Int? = null) : Window(app, "new") {
    private var after by mutableStateOf(false); private val dir = f.parentFile!!
    private val ids = listOf("new", "here", "else", "trash")
    override val hints get() = listOf(Hint(Btn.A, if (focus.at == "trash") "Switch" else "Unpack"), Hint(Btn.B, "Back"))
    override fun exists(id: String) = id in ids && (id != "trash" || only == null)
    override fun home() = "new"
    override fun move(dir: Btn): Boolean { settle(); val i = ids.indexOf(focus.at) + (if (dir == Btn.UP) -1 else if (dir == Btn.DOWN) 1 else return false); val n = ids.getOrNull(i)?.takeIf(::exists) ?: return false; focus.at = n; return true }
    override fun press(id: String) { when (id) {
        "trash" -> after = !after
        "else" -> { app.close(this); app.open(TwoSides(app, listOf(f), false, "Unpack here", "Unpack") { to -> unpack(app, f, to, Archives.title(f.name), only, password, after) }) }
        else -> { app.close(this); unpack(app, f, dir, if (id == "new") Archives.title(f.name) else null, only, password, after) }
    } }
    @Composable override fun Draw() = Card("Unpack " + if (only == null) f.name else if (only.size == 1) only.first().substringAfterLast('/') else "${only.size} things", null, bare = true, content = {
        MenuRow(this@UnpackQuestion, "new", "Into a new folder", FireIcons.folder, app.nameOf(dir) + ", " + Archives.title(f.name), Modifier.follow(this@UnpackQuestion, "new"))
        MenuRow(this@UnpackQuestion, "here", "Right here", FireIcons.archive, (if (files != null) "${Words.files(files)} go" else "Everything goes") + " straight into " + app.nameOf(dir), Modifier.follow(this@UnpackQuestion, "here"))
        MenuRow(this@UnpackQuestion, "else", "Somewhere else", FireIcons.openWith, "Choose the folder", Modifier.follow(this@UnpackQuestion, "else"))
        if (only == null) { Box(Modifier.padding(vertical = 8.dp).fillMaxWidth().height(1.dp).background(app.pal.line)); FireSettingRow("Trash the archive afterwards", app.pal, lit("trash"), Modifier.follow(this@UnpackQuestion, "trash").item(this@UnpackQuestion, "trash"), animate = app.animate) { FireSwitch(after, app.pal, onFocusFill = lit("trash")) } }
    }) {}
}
fun unpack(app: App, f: File, to: File, folder: String?, only: Set<String>?, password: String?, trash: Boolean) {
    app.run("Unpacking", 0, null, { st, ask, rep -> app.archives.unpack(f, to, folder, password, only, st, ask, rep) }) { o ->
        if (o.failures.singleOrNull()?.why == Why.PASSWORD) { app.show(NameQuestion(app, if (password == null) "This archive has a password" else "That password is not right", "", "Password", done = "Unpack", secret = true) { unpack(app, f, to, folder, only, it, trash) }); return@run }
        app.tell(o, "Unpacked ${Words.files(o.done)}"); (app.screen as? FolderScreen)?.goTo(o.made.firstOrNull())
        if (trash && o.ok) app.askTrash(Archives.parts(f))
    }
}

/** Woodpile's kinds of archive, with their words. */
object Packs {
    val ZIP = Pack.ZIP
    val all = Pack.entries
    val words = listOf("Zip", "7z", "Tar, gzipped"); val subs = listOf("Opens everywhere, can have a password", "Smaller, takes longer", "For Linux and servers")
}

class UpdateQuestion(app: App) : Window(app, "yes") {
    override fun exists(id: String) = id == "yes" || id == "no"; override fun home() = "yes"
    override fun press(id: String) { app.close(this); if (id == "yes") app.updates.download() }
    @Composable override fun Draw() = Middle { FireUpdateDialog(app.updates.state, fireUpdateNotes(app.updates.release?.notes.orEmpty()), app.pal, laterFocused = lit("no"), updateFocused = lit("yes"), laterModifier = Modifier.item(this@UpdateQuestion, "no", "Not now"), updateModifier = Modifier.item(this@UpdateQuestion, "yes", "Update"), animate = app.animate) }
}
class ChangesWindow(app: App, private val log: String) : Window(app, "ok") {
    private val scroll = androidx.compose.foundation.ScrollState(0)
    override val hints get() = listOf(Hint(Btn.A, "Close"))
    override fun exists(id: String) = id == "ok"; override fun home() = "ok"; override fun press(id: String) = app.close(this)
    override fun move(dir: Btn): Boolean { if (dir != Btn.UP && dir != Btn.DOWN) return false; if (if (dir == Btn.UP) !scroll.canScrollBackward else !scroll.canScrollForward) return false; scroll.dispatchRawDelta(if (dir == Btn.UP) -120f else 120f); return true }
    @Composable override fun Draw() = Middle { FireChangesDialog("Woodpile", app.version, Updates.changes(log, app.version)?.let { fireUpdateNotes(it, 12) }, app.pal, name = BuildConfig.UPDATE_NAME, closeFocused = lit("ok"), closeModifier = Modifier.item(this@ChangesWindow, "ok", "Close"), animate = app.animate, scroll = scroll) }
}
