package app.hearth.woodpile.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.hearth.woodpile.Settings
import app.hearth.woodpile.Words
import app.hearth.woodpile.firelight.*

/** The first start: five steps, four while Woodpile looks like Hearth. */
@Stable
class SetupScreen(app: App) : Layer(app, "") {
    enum class Step(val word: String) { WELCOME("Welcome"), FILES("Files"), EXTRAS("Extras"), LOOK("Look"), DONE("Done") }
    private val again = app.s.setupDone
    var step by mutableStateOf(if (again) Step.WELCOME else Step.entries[app.s.setupStep.coerceIn(0, 4)]); private set
    val steps: List<Step> get() = Step.entries.filter { it != Step.LOOK || !(app.s.matchHearth && app.link.there) }
    private val scroll = ScrollState(0)
    /** A backup that can be offered: only in the Files step, and only until it was used. */
    private var restored by mutableStateOf(false)
    private val backup get() = if (app.grants.files && !restored) app.backups.list().firstOrNull() else null
    private var backupName by mutableStateOf<String?>(null)

    init { look(); focus.at = home() }
    /** After coming back from Android's pages: is a backup there now, and what comes next? */
    fun look() { val b = if (step == Step.FILES) backup else null; val was = backupName; backupName = b?.let(app.backups::day); if (step == Step.FILES && was == null && backupName != null && focus.at == "access") focus.at = "backup" else if (done(focus.at)) focus.at = home() }
    private fun done(id: String) = when (id) { "access" -> app.grants.files; "note" -> app.grants.notes; "install" -> app.grants.install; else -> false }
    private val asksButton get() = app.controller && !app.hearthSetsButtons
    override fun exists(id: String) = when (step) {
        Step.WELCOME -> id == "next" || id == "confirm" && asksButton || (id == "match" || id == "layout") && app.link.there
        Step.FILES -> id == "next" || id == "back" || id == "access" || id == "backup" && backupName != null
        Step.EXTRAS -> id == "next" || id == "back" || id == "note" || id == "install"
        Step.LOOK -> id == "next" || id == "back" || id.startsWith("theme:") && id.drop(6).toInt() in THEMES.indices || id.startsWith("acc:") && id.drop(4).toInt() in Accents.colors.indices
        Step.DONE -> id == "back" || id == "open" || id in tasks
    }
    /** What can still be allowed on the last step, what is missing first. Nothing when all of it is there. */
    private val tasks: List<String> get() { val l = listOf("access", "note", "install"); val open = l.filter { !done(it) }; return if (open.size < 2) open else open + l.filter { done(it) } }
    /** What comes next on this step: the first thing still to do, else the way on. */
    override fun home(): String = when (step) {
        Step.WELCOME -> if (app.link.there) (if (app.s.matchHearth) "next" else "match") else if (asksButton && app.s.confirmLetter.isEmpty()) "confirm" else "next"
        Step.FILES -> if (!app.grants.files) "access" else if (backupName != null) "backup" else "next"
        Step.EXTRAS -> if (!app.grants.notes) "note" else if (!app.grants.install) "install" else "next"
        Step.LOOK -> "acc:${app.accent}"
        Step.DONE -> "open"
    }
    /** A phone held upright: one card per row, and the logo at the top of every step. */
    private val tall get() = app.narrow && app.upright
    private fun go(d: Int) { val l = steps; step = l[(l.indexOf(step) + d).coerceIn(l.indices)]; app.change { it.copy(setupStep = step.ordinal) }; scroll.dispatchRawDelta(-100_000f); look(); focus.at = home() }
    override fun back(): Boolean { if (step != Step.WELCOME) { go(-1); return true }; if (again) { app.close(this); return true }; app.askClose(); return true }

    private fun byHand(what: String) = app.change { it.copy(setupByHand = (it.setupByHand - what) + what) }
    override fun goesBack(id: String) = id == "back"
    override fun press(id: String) { when {
        id == "next" -> go(1); id == "back" -> { app.sounds.back(); go(-1) }
        id == "match" -> { byHand("match"); app.change { it.copy(matchHearth = !it.matchHearth) }; app.link.applySound() }
        id == "layout" -> { byHand("layout"); app.change { it.copy(hearthButtons = !it.hearthButtons) } }
        id == "confirm" -> app.show(LearnWindow(app) { byHand("confirm"); focus.at = "next" })
        id == "access" -> if (app.grants.files) focus.at = home() else app.device.askFiles()
        id == "note" -> if (app.grants.notes) focus.at = home() else app.device.askNotifications()
        id == "install" -> if (app.grants.install) focus.at = home() else app.device.askInstall()
        id == "backup" -> backup?.let { f -> app.backups.askRestore(f, { n -> keep(app.s, n) }) { restored = true; look(); go(1) } }
        id.startsWith("theme:") -> app.change { it.copy(theme = THEMES[id.drop(6).toInt()]) }
        id.startsWith("acc:") -> app.change { it.copy(accent = id.drop(4).toInt()) }
        id == "open" -> finish()
    } }
    /** The splash after every finished setup, also after "Run the setup again"; the tour by itself only the first time. */
    private fun finish() {
        app.change { it.copy(setupDone = true, setupStep = 0, setupByHand = emptyList()) }
        app.refresh(); app.firstPins(); app.goHome(); app.stack.removeAll { it is SetupScreen }; (app.screen as? HomeScreen)?.let { it.read(); it.focus.at = it.home() }
        val after = { app.tourWhenNew(); app.daily() }
        if (app.animate) { app.afterSplash = after; app.splash = true; app.sounds.splash() } else after()
    }
    companion object {
        /** A restored backup [n], with what the player set by hand in this setup as it is in [now]. */
        fun keep(now: Settings, n: Settings): Settings { var r = n; val by = now.setupByHand
            if ("match" in by) r = r.copy(matchHearth = now.matchHearth)
            if ("layout" in by) r = r.copy(hearthButtons = now.hearthButtons)
            // the button learned by pressing it is the one that counts: Hearth's layout must not take it back
            if ("confirm" in by) r = r.copy(confirmIsB = now.confirmIsB, confirmLetter = now.confirmLetter, hearthButtons = if ("layout" in by) now.hearthButtons else false)
            return r }
    }

    private fun title() = when (step) { Step.WELCOME -> "Welcome to Woodpile"; Step.FILES -> "Access to your files"; Step.EXTRAS -> "A few extras"; Step.LOOK -> "Make it yours"; Step.DONE -> if (app.grants.files) "The fire is lit" else "Almost ready" }
    private fun text() = when (step) {
        Step.WELCOME -> "Copy, move and unpack files, look at pictures, play music and videos."; Step.FILES -> "Woodpile needs it to show your files. Nothing is uploaded."
        Step.EXTRAS -> "All optional. You find them in Settings too."; Step.LOOK -> "You find both in Settings too."
        Step.DONE -> if (!app.grants.files) "Woodpile can’t see your files yet. Allow it in the step Files, or later in Settings, System." else room()
    }
    /** "41 GB free on this device, 212 GB on the SD card." */
    private fun room(): String { val l = app.volumes; if (l.isEmpty()) return "Your files are ready."; val first = "${Words.size(app.device.free(l[0]))} free on this device"; return first + l.drop(1).joinToString("") { ", ${Words.size(app.device.free(it))} on ${if (it.name == "SD card") "the SD card" else it.name}" } + "." }

    @Composable override fun Draw() { val pal = app.pal; val l = steps; val i = l.indexOf(step).coerceAtLeast(0)
        LaunchedEffect(app.grants) { look() }
        Column(Modifier.fillMaxSize().then(if (app.upright) Modifier else Modifier.fireClearOfCamera())) {
            Strip()
            FireSetupFrame(FireApp.Woodpile, pal, l.map { it.word }, i, title(), modifier = Modifier.weight(1f), text = text(), compact = app.narrow, upright = tall, animate = app.animate, content = {
                if (step == Step.WELCOME && app.link.there) FireSetupRows(pal, Modifier.weight(1f, false), scroll) {
                    Row("match", FireHearthWords.MATCH, FireHearthWords.matchSub(), app.s.matchHearth); Row("layout", FireHearthWords.LAYOUT, FireHearthWords.LAYOUT_SUB, app.s.hearthButtons); if (asksButton) Row("confirm", FireHearthWords.CONFIRM, confirmSub(), null) }
                else if (step == Step.DONE) { val t = tasks; if (t.size == 1) Column(Modifier.weight(1f, false).wider().fireListFade(scroll).verticalScroll(scroll).padding(vertical = 8.dp, horizontal = FireSpec.EDGE)) { Cards { m -> Task(t[0], m) } }
                    else if (t.size > 1) FireSetupRows(pal, Modifier.weight(1f, false), scroll) { t.forEach { id -> val (n, sub) = task(id); val ok = done(id); FireSettingRow(n, pal, lit(id), Modifier.follow(this@SetupScreen, id).item(this@SetupScreen, id, n), sub = if (ok) "Allowed" else sub, ember = ok, animate = app.animate) } } }
                else Column(Modifier.weight(1f, false).wider().fireListFade(scroll).verticalScroll(scroll).padding(vertical = 8.dp, horizontal = FireSpec.EDGE), Arrangement.spacedBy(12.dp)) { when (step) {
                    // below Hearth's two rows it is a row like them, else a card as in the other steps
                    Step.WELCOME -> if (asksButton) Cards { m -> Opt("confirm", FireHearthWords.CONFIRM, confirmSub(), m, null) }
                    Step.FILES -> { val a = app.grants.files; Cards { m -> Task("access", m, !a); val b = backupName; if (b != null) Opt("backup", "Restore a backup", "Found in the Hearth folder, from $b", m, null) else if (restored) Opt("backup.done", "Backup restored", "Your settings and pinned folders are back", m, FireSetupTask(true)) } }
                    Step.EXTRAS -> { val n = app.grants.notes; val k = app.grants.install; Cards { m -> Task("note", m, !n); Task("install", m, n && !k) } }
                    else -> { Themes(this@SetupScreen, app.s.theme); FireSettingGroupPlain("Accent colour · " + Accents.words(focus.at.removePrefix("acc:").toIntOrNull() ?: app.accent)); Swatches(this@SetupScreen, if (app.narrow) 3.dp else 9.dp) }
                } }
            }) {
                if (step != Step.WELCOME) Wide(this@SetupScreen, "back", "Back", key = if (app.controller) app.letter(Btn.B) else null)
                when (step) { Step.DONE -> Wide(this@SetupScreen, "open", if (app.grants.files) "Open my files" else "Open Woodpile", main = true)
                    // "Skip" is no main action: it stays glass
                    else -> { val word = fireSetupNext(step == Step.FILES || step == Step.EXTRAS, if (step == Step.FILES) app.grants.files else app.grants.notes && app.grants.install); Wide(this@SetupScreen, "next", word, main = word == "Next") } }
            }
        }
    }
    /** A task of the setup: its name, and what it is for. */
    private fun task(id: String) = when (id) { "access" -> "File access" to "Android asks on its own page"; "note" -> "Notifications" to "Long copies, and buttons for your music"; else -> "Install apps" to "For APK files and new versions of Woodpile" }
    @Composable private fun Task(id: String, m: Modifier, next: Boolean = true) { val (n, sub) = task(id); val ok = done(id); Opt(id, n, if (ok) "Allowed" else sub, m, FireSetupTask(ok, next)) }
    private fun confirmSub() = if (app.s.confirmLetter.isNotEmpty()) FireHearthWords.confirmSet(app.letters.confirm) else FireHearthWords.CONFIRM_SUB
    /** One of Hearth's rows on the first step. */
    @Composable private fun Row(id: String, title: String, sub: String, on: Boolean?) = FireSettingRow(title, app.pal, lit(id), Modifier.follow(this, id).item(this, id, title), sub = sub, animate = app.animate) { if (on != null) FireSwitch(on, app.pal, onFocusFill = lit(id)) }
    /** Two cards beside each other and equally high; under each other on a phone held upright. One alone is as wide as half the row. */
    @Composable private fun Cards(content: @Composable (Modifier) -> Unit) {
        if (tall) Column(verticalArrangement = Arrangement.spacedBy(12.dp)) { content(Modifier.fillMaxWidth()) }
        else Row2(content) }
    @Composable private fun Row2(content: @Composable (Modifier) -> Unit) = androidx.compose.ui.layout.Layout({ content(Modifier) }) { m, c -> val gap = FireSpec.GAP.roundToPx(); val w = (c.maxWidth - gap) / 2; val h = m.maxOfOrNull { it.minIntrinsicHeight(w) } ?: 0
        val p = m.map { it.measure(androidx.compose.ui.unit.Constraints.fixed(w, h)) }; layout(c.maxWidth, h) { p.forEachIndexed { i, x -> x.place(i * (w + gap), 0) } } }
    @Composable private fun Opt(id: String, title: String, sub: String, m: Modifier, task: FireSetupTask?) = FireOptionCard(title, sub, app.pal, lit(id), m.follow(this, id).item(this, id, title), app.animate, task)
}

/** A heading as in the settings, without their space at the left. */
@Composable fun FireSettingGroupPlain(t: String) = Caps(t, modifier = Modifier.padding(start = 4.dp))

/** The themes beside each other in one pill, as in the setups of the other apps: "theme:0" to "theme:3". */
@Composable
fun Themes(l: Layer, now: String) { val app = l.app; val pal = app.pal; val shape = RoundedCornerShape(50)
    Row(Modifier.fireGlass(pal, shape).padding(3.dp)) { THEMES.forEachIndexed { i, t -> val lit = l.lit("theme:$i"); val on = t == now
        Box(Modifier.fireFocus(lit, FireFocusKind.Dense, 17.dp, pal, app.animate).height(34.dp).clip(shape).fireFocusFill(lit, pal, shape, app.animate, if (on) Modifier.background(pal.text.copy(alpha = 0.14f), shape) else Modifier).item(l, "theme:$i", t).padding(horizontal = if (app.narrow) 11.dp else 16.dp), contentAlignment = Alignment.Center) { Txt(t, FireType.SMALL, fireInk(lit, pal.onFocus, pal.text, app.animate)) } } } }
