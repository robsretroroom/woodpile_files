package app.hearth.woodpile.ui

import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.hearth.woodpile.BuildConfig
import app.hearth.woodpile.Sort
import app.hearth.woodpile.firelight.*

/** One row of a settings page. [about] is the text of the panel "About this setting": it never scrolls, so a test measures each one. */
class SetRow(val id: String, val title: String, val about: String, val sub: String? = null, val value: String? = null, val on: Boolean? = null, val locked: Boolean = false, val head: String? = null, val opens: Boolean = true, /** One of several: lit when it is the chosen one. */ val ember: Boolean? = null, /** It only says something: no hint, and nothing to press. */ val read: Boolean = false, val press: () -> Unit)
class SetPage(val name: String, val card: FireCardSpec?, val rows: List<SetRow>)

/** Every page with its rows, as they stand right now. */
fun App.settingsPages(): List<SetPage> {
    val s = s; val byHearth = following; val volume = link.volume
    fun flip(id: String, title: String, sub: String?, about: String, on: Boolean, head: String? = null, locked: Boolean = false, set: (Boolean) -> Unit) = SetRow(id, title, about, sub, on = on, head = head, locked = locked) { set(!on) }
    /** Why a row is locked, and where to change it. */
    fun fromHearth(switch: String, what: String) = "Set in Hearth: $switch is on, so $what from Hearth. Turn ${if (switch == "Match Hearth") switch else "it"} off on the Hearth page to choose here."
    val files = SetPage("Files", FireCardSpec(FireIcons.folder, "Files", "Sorting, hidden files, trash"), listOf(
        SetRow("sort", "Sort by", "The order of every folder that has none of its own. Folders full of music start by name.", value = s.sort.words, head = "Folders") { show(Choose(this, "Sort by", Sort.entries.map { it.words }, s.sort.ordinal) { i -> change { it.copy(sort = Sort.entries[i]) } }) },
        flip("first", "Folders first", null, "Folders stand above the files, whatever the order.", s.foldersFirst) { v -> change { it.copy(foldersFirst = v) } },
        flip("hidden", "Show hidden files", "Names that begin with a dot", "Files and folders that begin with a dot are usually kept by apps for themselves. Only change them when you know what they are.", s.hidden) { v -> change { it.copy(hidden = v) }; refresh() },
        SetRow("trash", "Trash", "Deleted files stay for 30 days on the storage they were on, and take up room there until then.", "Deleted files stay for 30 days", head = "Trash") { open(TrashScreen(this)) },
    ))
    val player = SetPage("Player", FireCardSpec(FireIcons.play, "Player", "Music and videos"), listOf(
        flip("background", "Music goes on when you leave", null, "The music keeps playing in other apps and with the screen off. Android shows its buttons in the notifications.", s.background, "Music") { v -> change { it.copy(background = v) } },
        flip("resume", "Go on where you stopped", "Videos", "Woodpile remembers where you stopped a video, for the last 200 of them.", s.resume, "Videos") { v -> change { it.copy(resume = v) } },
        SetRow("subs", "Subtitle size", "How large subtitles are drawn over a video. Subtitles made of pictures keep their own size.", value = "${s.subtitleSize}%") { val l = listOf(75, 100, 125, 150, 200); show(Choose(this, "Subtitle size", l.map { "$it%" }, l.indexOf(s.subtitleSize)) { i -> change { it.copy(subtitleSize = l[i]) } }) },
        SetRow("decoders", "What plays the files", "This device’s own decoders come first, because they spare the battery. For what it can’t play Woodpile brings its own.", "This device first, then Woodpile’s own", opens = false, read = true) {},
    ))
    val hearthRows = if (!link.there) listOf(SetRow("none", "Hearth is not on this device", "Hearth is the launcher of the Firelight family. With it on the device, Woodpile can take over its look, its buttons and its volume.", "Woodpile works without it", head = "Hearth", opens = false, read = true) {}) else listOf(
        flip("match", "Match Hearth", "Look and volume from Hearth", "While this is on, theme, ${if (s.hearthSeeThrough >= 0) "see-through menus, " else ""}accent colour and sound volume are set in Hearth. Woodpile’s own choices stay saved.", s.matchHearth, "Hearth") { v -> change { it.copy(matchHearth = v) }; link.applySound() },
        flip("layout", "Use Hearth’s button layout", "The same button confirms in both", "The button that confirms in Hearth confirms here too, with the letter that is printed on it.", s.hearthButtons) { v -> change { it.copy(hearthButtons = v) } },
    )
    val folder = hearth.folders().firstOrNull()
    val hearthPage = SetPage("Hearth", FireCardSpec(FireIcons.home, "Hearth", "Look, buttons, its folder", mark = FireApp.Hearth), hearthRows + SetRow("folder", "Hearth folder", "The folder all Firelight apps share: games, saves and backups. Woodpile changes something in it only when you ask for it.", folder?.let { f -> wayTo(f).joinToString(" › ") { it.first } } ?: "Not found", opens = folder != null, read = folder == null) { if (folder != null) showFolder(folder) })
    val look = SetPage("Look and sound", null, THEMES.mapIndexed { i, t -> SetRow("theme:$i", t, if (byHearth) fromHearth("Match Hearth", "the theme comes") else FireTheme.entries[i].about, FireTheme.entries[i].sub, locked = byHearth, head = if (i > 0) null else if (byHearth) "Theme · Set in Hearth" else "Theme", opens = false, ember = t == themeNow, press = { change { it.copy(theme = t) } }) } + listOf(
        flip("through", FireSettingWords.SEE_THROUGH, if (pal.mode == FireMode.Amoled) FireSettingWords.SEE_THROUGH_AMOLED else FireSettingWords.SEE_THROUGH_SUB, FireSettingWords.SEE_THROUGH_ABOUT, s.seeThrough) { v -> change { it.copy(seeThrough = v) } }.let { row -> hearthSeesThrough?.let { on -> SetRow(row.id, row.title, fromHearth("Match Hearth", "this comes"), row.sub, value = if (on) "On · Set in Hearth" else "Off · Set in Hearth", locked = true) {} } ?: row },
        SetRow("accent", "Accent colour", if (byHearth) fromHearth("Match Hearth", "the colour comes") else "The colour of embers, bars and main buttons. Flare comes with grey surfaces.", locked = byHearth) {},
        flip("sounds", FireSettingWords.SOUNDS, FireSettingWords.SOUNDS_SUB, "The small sounds of the focus, buttons and messages. Music and videos are not touched by this.", s.sounds, "Sound and feel") { v -> change { it.copy(sounds = v) }; link.applySound() },
        SetRow("volume", FireSettingWords.VOLUME, if (volume != null) fromHearth("Match Hearth", "the volume comes") else "How loud the interface sounds are, on top of Android’s media volume.", FireSettingWords.VOLUME_SUB, value = if (volume != null) "Set in Hearth" else "${s.soundVolume}%", locked = volume != null) { show(SliderWindow(this, FireSettingWords.VOLUME, s.soundVolume) { v -> change { it.copy(soundVolume = v) }; link.applySound() }) },
        flip("vibration", FireSettingWords.VIBRATION, FireSettingWords.VIBRATION_SUB, "A tiny tap when the focus moves with a controller, on devices that can do it.", s.vibration) { v -> change { it.copy(vibration = v) } },
        flip("anim", FireSettingWords.ANIMATIONS, FireSettingWords.ANIMATIONS_SUB, "Without them everything changes at once and nothing glides. Android’s own “Remove animations” does the same.", s.animations) { v -> change { it.copy(animations = v) } },
    ))
    val controls = SetPage("Controls", null, listOf(
        SetRow("pad", "Controller", "Shows button hints or touch buttons on a narrow screen. On a wide screen the hints always stay.", "Shows button hints or touch buttons", value = listOf("Auto", "On", "Off")[s.controller.coerceIn(0, 2)], head = "Buttons") { show(Choose(this, "Controller", listOf("Auto", "On", "Off"), s.controller) { i -> change { it.copy(controller = i) } }) },
        SetRow("buttons", FireSettingWords.LAYOUT, if (hearthSetsButtons) fromHearth("Use Hearth’s button layout", "the buttons come") else "Which button confirms. The other one goes back. The letters are those printed on your buttons.", FireSettingWords.LAYOUT_SUB, value = if (hearthSetsButtons) "Set in Hearth" else letters.value, locked = hearthSetsButtons) { val a = letters; val both = listOf(a.printed("A") to false, a.printed("B") to true).sortedBy { it.first }; show(Choose(this, FireSettingWords.LAYOUT, both.map { "${it.first} confirms" }, both.indexOfFirst { it.second == s.confirmIsB }) { i -> val b = both[i]; change { it.copy(confirmIsB = b.second, confirmLetter = if (it.confirmLetter.isEmpty()) "" else b.first) } }) },
        SetRow("learn", FireSettingWords.LEARN, if (hearthSetsButtons) fromHearth("Use Hearth’s button layout", "the buttons come") else "Press the button you want to confirm with, then say which letter is printed on it.", if (hearthSetsButtons) null else FireSettingWords.LEARN_SUB, locked = hearthSetsButtons) { show(LearnWindow(this)) },
        SetRow("letter", FireSettingWords.LETTER, if (hearthSetsButtons && s.hearthLetter.isNotEmpty()) fromHearth("Use Hearth’s button layout", "the letter comes") else "The letter printed on the button that confirms. Every hint then shows what you see on your controller.", FireSettingWords.LETTER_SUB, value = if (hearthSetsButtons && s.hearthLetter.isNotEmpty()) "Set in Hearth" else letters.confirm, locked = hearthSetsButtons && s.hearthLetter.isNotEmpty()) { askLetter() },
    ))
    val list = if (s.setupDone) backups.list() else emptyList()
    val system = SetPage("System", null, listOf(
        SetRow("update", "", "Woodpile looks on GitHub for a newer version. Nothing is installed without asking you.", head = "Updates") { updates.press() },
        flip("auto", FireUpdateWords.AUTOMATIC, FireUpdateWords.AUTOMATIC_SUB, "When Woodpile starts and has not looked for a day. A message says when there is something new.", s.autoUpdate) { v -> change { it.copy(autoUpdate = v) } },
        flip("tests", FireUpdateWords.TEST_VERSIONS, FireUpdateWords.TEST_VERSIONS_SUB, "Test versions come earlier and may still have faults. Make a backup before you use one.", testVersions) { v -> change { it.copy(prerelease = v, prereleaseSet = true) } },
        SetRow("changes", FireSettingWords.CHANGED, "What is new in the version that is installed.", FireSettingWords.CHANGED_SUB) { changesText()?.let { show(ChangesWindow(this, it)) } },
        SetRow("save", "Back up now", "Woodpile’s settings and pinned folders as a file in the Hearth folder, under Backups. Your files themselves are not in it.", if (hearth.folders().isEmpty()) "Needs a Hearth folder" else "Into the Hearth folder", head = "Backup", opens = false) { backups.now() },
        flip("weekly", "Weekly backup", "Keeps the newest ten", "Once a week when something changed, and only with a Hearth folder. While its SD card is out nothing is written.", s.weeklyBackup) { v -> change { it.copy(weeklyBackup = v) } },
        SetRow("restore", "Restore", "Takes your settings and pinned folders from a backup. What belongs to this device stays as it is.", if (list.isEmpty()) "None found" else "Newest: ${backups.day(list[0])}") { if (list.isEmpty()) say("No backup found in the Hearth folder", false) else show(Choose(this, "Restore", list.map(backups::day), -1, glass = false) { i -> backups.askRestore(list[i]) }) },
        SetRow("access", "File access", "Without it Woodpile can’t show anything. Android asks on its own page, and nothing is uploaded.", if (grants.files) null else ASK_ANDROID, value = if (grants.files) "Allowed" else "Not allowed", head = "Access", ember = grants.files) { askAccess(grants.files, "Let Woodpile see your files?", "Without it Woodpile can’t show anything. Android asks on its own page, and nothing is uploaded.", device::askFiles) },
        SetRow("notes", "Notifications", "Shows how far long copies are while you are in another app, and buttons for your music.", if (grants.notes) null else ASK_ANDROID, value = if (grants.notes) "Allowed" else "Not allowed", ember = grants.notes) { askAccess(grants.notes, "Let Woodpile show notifications?", "They show how far a long copy is while you are in another app, and the buttons for your music.", device::askNotifications) },
        SetRow("install", "Install apps", "For APK files and new versions of Woodpile. Android still asks before each one.", if (grants.install) null else ASK_ANDROID, value = if (grants.install) "Allowed" else "Not allowed", ember = grants.install) { askAccess(grants.install, "Let Woodpile install apps?", "It is for APK files and new versions of Woodpile. Android still asks before each one.", device::askInstall) },
        SetRow("tour", "Show the tour", "Five short steps through the start screen.", head = "Help") { goHome(); startTour() },
        SetRow("setup", FireSettingWords.SETUP, "Nothing gets lost: everything you set stays until you change it.", FireSettingWords.SETUP_SUB) { goHome(); open(SetupScreen(this)) },
        SetRow("about", FireAboutWords.about(FireApp.Woodpile), "What Woodpile is, who made it and what it is based on.", FireAboutWords.version(version), head = "About") { show(AboutWindow(this)) },
        SetRow("source", FireAboutWords.SOURCE, "Everything Woodpile is made of is open for everyone to read and to change. The page opens in your browser.", "github.com/" + BuildConfig.GITHUB_REPO) { device.openPage("https://github.com/${BuildConfig.GITHUB_REPO}") },
        SetRow("licences", FireAboutWords.LICENCES, "Woodpile is free software under the GPL 3.0. Here are its text and the names of everything it is built with.", FireAboutWords.LICENCES_SUB) { val l = licences(); if (l.isNotEmpty()) open(LicencesScreen(this, l)) },
    ))
    return listOf(files, player, hearthPage, look, controls, system)
}
private const val ASK_ANDROID = "Allow in Android settings"
/** Why, before Android's own page. What is allowed already leads there at once. */
private fun App.askAccess(has: Boolean, title: String, text: String, go: () -> Unit) { if (has) go() else show(Question(this, title, text, listOf(Act("Not now"), Act("Continue", main = true, run = go)))) }
/** The four themes with the kit's words, in the order of their rows; a name is also what is saved. */
val THEMES = FireTheme.entries.map { it.word }

/** After learning the button, or by itself: the letter printed on it. */
fun App.askLetter(then: () -> Unit = {}) = show(Choose(this, "Which letter is on that button?", listOf("A", "B"), if (letters.confirm == "B") 1 else 0, glass = false) { i -> change { it.copy(confirmLetter = if (i == 0) "A" else "B") }; say("Confirm button set"); then() })

/** Waits for the button that confirms. A and B are both the answer, so nothing has the focus: "Cancel" is for a finger, and Start cancels with a controller. */
class LearnWindow(app: App, private val then: () -> Unit = {}) : Window(app, "") {
    override val hints get() = emptyList<Hint>()
    init { app.learning = { b -> app.learning = null; app.close(this); app.change { it.copy(confirmIsB = b, confirmLetter = "", hearthButtons = false) }; app.askLetter(then) } }
    override val noFocus get() = true
    override fun exists(id: String) = id == "no"; override fun home() = ""
    override fun dead(id: String) = id != "no"
    override fun move(dir: Btn) = false
    override fun press(id: String) { if (id == "no") back() }
    override fun button(b: Btn): Boolean { if (b != Btn.START) return false; app.sounds.back(); return back() }
    override fun back(): Boolean { app.learning = null; app.close(this); return true }
    @Composable override fun Draw() = Card("Press the button you use to confirm", "Then choose the letter on it.") { Key("no", "Cancel") }
}

/**
 * The twelve colours, two rows of six, 38 with 7 round them: with the focus that is a cream ring with the accent's thin edge. Their names are
 * "acc:0" to "acc:11". [locked]: Hearth sets the colour, so only the one with the focus is at full strength.
 */
@Composable
fun Swatches(layer: Layer, gap: Dp = 3.dp, locked: Boolean = false) { val app = layer.app; Dots(app, app.accent, gap) { i -> val lit = layer.lit("acc:$i"); Modifier.alpha(if (locked && !lit) FireSpec.LOCKED_ALPHA else 1f).item(layer, "acc:$i", Accents.names[i]).fireFocus(lit, FireFocusKind.Grow, 26.dp, app.pal, app.animate).fireFocusFill(lit, app.pal, CircleShape, app.animate) } }
@Composable
private fun Dots(app: App, on: Int, gap: Dp, m: @Composable (Int) -> Modifier) = Column(verticalArrangement = Arrangement.spacedBy(1.dp)) { Accents.colors.chunked(6).forEachIndexed { r, l -> Row(horizontalArrangement = Arrangement.spacedBy(gap)) { l.forEachIndexed { c, col -> val i = r * 6 + c
    Box(m(i).size(52.dp).padding(7.dp).background(col, CircleShape), contentAlignment = Alignment.Center) { if (i == on) FireIcon(FireIcons.check, androidx.compose.ui.graphics.Color(0xFF2A1B06), size = 18.dp, stroke = 3f) } } } } }
/** The window for a value, the same in every Firelight app: what changes is heard at once, and only "Done" keeps it. */
class SliderWindow(app: App, private val title: String, private val start: Int, private val set: (Int) -> Unit) : Window(app, "bar") {
    private var v by mutableIntStateOf(start)
    override val hints get() = fireSliderHints(focus.at == "bar").map { Hint(when (it.key) { "A" -> Btn.A; "B" -> Btn.B; else -> Btn.LEFT }, it.label) }
    override fun exists(id: String) = id == "bar" || id == "no" || id == "ok"; override fun home() = "bar"
    override fun goesBack(id: String) = id == "no"
    private fun to(n: Int): Boolean { if (n == v) return false; v = n; set(n); return true }
    override fun press(id: String) { if (id == "no") back() else app.close(this) }
    override fun back(): Boolean { to(start); app.close(this); return true }
    override fun move(dir: Btn): Boolean { settle(); if (focus.at == "bar" && (dir == Btn.LEFT || dir == Btn.RIGHT)) return to((v + if (dir == Btn.LEFT) -5 else 5).coerceIn(0, 100)); if (focus.at == "bar" && dir == Btn.DOWN) { focus.at = "ok"; return true }; return super.move(dir) }
    @Composable override fun Draw() = Middle { FireSliderDialog(title, v, 0, 100, 5, fireSliderWord(v, "%"), app.pal, barFocused = lit("bar"), cancelFocused = lit("no"), doneFocused = lit("ok"), barModifier = Modifier.onGloballyPositioned { focus.places["bar"] = placeOf(it) }, cancelModifier = Modifier.item(this, "no", "Cancel"), doneModifier = Modifier.item(this, "ok", "Done"), animate = app.animate,
        onSlide = { app.touched = true; focus.at = "bar"; to(it) }, onLetGo = { app.sounds.move() }) }
}
/** "About Woodpile": what it is, whose it is and what it is based on. On a screen too low for all of it up and down scroll. */
class AboutWindow(app: App) : Window(app, "ok") {
    private val scroll = ScrollState(0); override val hints get() = listOf(Hint(Btn.A, "Close"))
    override fun exists(id: String) = id == "ok"; override fun home() = "ok"; override fun press(id: String) = app.close(this)
    override fun move(dir: Btn) = when (dir) { Btn.UP -> scroll.by(-120f); Btn.DOWN -> scroll.by(120f); else -> false }
    @Composable override fun Draw() = Middle { FireAboutDialog(FireApp.Woodpile, app.version, "Files, archives, pictures, music and videos in one app.", app.pal, basedOn = listOf("Its video player follows Next Player by Anil Kumar Beesetti and contributors."), scroll = scroll) { Key("ok", "Close") } }
}

/** One licence on a page of its own, where there is no room for its text beside the list. Up and down, L1 and R1 scroll it. */
@Stable
class LicencePage(app: App, private val l: FireLicence) : Layer(app, "back") {
    private val scroll = ScrollState(0); override val hints get() = listOf(Hint(Btn.L1, "Scroll", Btn.R1), Hint(Btn.B, "Back"))
    override fun exists(id: String) = id == "back"; override fun home() = "back"
    override fun press(id: String) { app.sounds.back(); app.close(this) }
    override fun move(dir: Btn) = when (dir) { Btn.UP -> scroll.by(-160f); Btn.DOWN -> scroll.by(160f); else -> false }
    override fun button(b: Btn) = when (b) { Btn.L1 -> scroll.by(-500f); Btn.R1 -> scroll.by(500f); else -> false }
    /** An empty line more at the end, where the sign for running work can stand in the corner. */
    private val whole get() = if (app.cornerRoom > 0.dp) l.copy(text = l.text + "\n\n\u200B") else l
    @Composable override fun Draw() = KitPage(this) { m ->
        FireLicencePage(whole, app.pal, m, app.side, app.animate, { Clock() }, emptyList(), scroll, { app.touch { app.sounds.back(); app.close(this@LicencePage) } }, lit("back"), Modifier.item(this@LicencePage, "back"), bar = false) }
}

/** Every licence of what Woodpile is built with: the list, and beside it the text of the one with the focus. Where there is no room, a row opens it. */
@Stable
class LicencesScreen(app: App, private val l: List<FireLicence>) : Layer(app, "l:0") {
    private var text by mutableStateOf(ScrollState(0)); private var shown by mutableIntStateOf(0)
    override fun exists(id: String) = id == "back" || id.startsWith("l:") && id.drop(2).toInt() in l.indices; override fun home() = "l:0"
    override val hints get() = if (app.licencesNarrow) listOf(Hint(Btn.A, "Open"), Hint(Btn.B, "Back")) else listOf(Hint(Btn.L1, "Scroll", Btn.R1), Hint(Btn.B, "Back"))
    override fun press(id: String) { if (id == "back") { app.sounds.back(); app.close(this) } else { sync(); if (app.licencesNarrow) app.open(LicencePage(app, l[shown])) } }
    private fun sync() { val i = focus.at.removePrefix("l:").toIntOrNull() ?: return; if (i != shown) { shown = i; text = ScrollState(0) } }
    override fun move(dir: Btn): Boolean { settle(); val i = focus.at.removePrefix("l:").toIntOrNull(); if (dir != Btn.UP && dir != Btn.DOWN) return false
        if (i == null) { if (dir != Btn.DOWN) return false; focus.at = "l:0" } else { val n = i + if (dir == Btn.UP) -1 else 1; if (n > l.lastIndex) return false; focus.at = if (n < 0) "back" else "l:$n" }; sync(); return true }
    override fun button(b: Btn) = if (app.licencesNarrow) false else when (b) { Btn.L1 -> text.by(-500f); Btn.R1 -> text.by(500f); else -> false }
    private fun row(i: Int): Modifier = Modifier.padding(bottom = if (i == l.lastIndex) app.cornerRoom else 0.dp).follow(this, "l:$i").item(this, "l:$i", l[i].name)
    @Composable override fun Draw() = KitPage(this) { m ->
        FireLicences(FireApp.Woodpile, l, shown, app.pal, m, app.side, app.animate, { Clock() }, { row(it) }, emptyList(), "Settings", text, { app.touch { app.sounds.back(); app.close(this@LicencesScreen) } }, lit("back"), Modifier.item(this@LicencesScreen, "back"), bar = false, narrow = app.licencesNarrow) }
}

@Stable
class SettingsHome(app: App) : Layer(app, "card:${app.settingsPage}") {
    private val grid = ScrollState(0)
    override fun exists(id: String) = id.startsWith("card:") && id.drop(5).toInt() in 0..5 || id == "back"; override fun home() = "card:${app.settingsPage}"
    override val hints get() = listOf(Hint(Btn.A, "Open"), Hint(Btn.L1, "Page", Btn.R1), Hint(Btn.B, "Back"))
    override fun press(id: String) { if (id == "back") { app.sounds.back(); app.close(this) } else app.open(SettingsPage(app, id.drop(5).toInt())) }
    override fun button(b: Btn): Boolean { if (b != Btn.L1 && b != Btn.R1) return false; app.open(SettingsPage(app, app.settingsPage)); return true }
    @Composable override fun Draw() { val pal = app.pal; val pages = app.settingsPages()
        LaunchedEffect(focus.at, grid.maxValue) { val i = focus.at.drop(5).toIntOrNull() ?: return@LaunchedEffect; val col = if (app.narrow) 2 else 3; val r = i / col; val last = 5 / col; val to = if (r == 0) 0 else if (r == last) grid.maxValue else grid.maxValue / 2; if (app.animate) grid.animateScrollTo(to) else grid.scrollTo(to) }
        val on = if (app.top === this@SettingsHome) focus.at.removePrefix("card:").toIntOrNull() ?: -1 else -1; val shared = FireSettingsBottomRow.map { if (it.title == "System" && app.updates.state.available != null) it.copy(badge = "Update") else it }; val leave = { app.touch { app.sounds.back(); app.close(this@SettingsHome) } }
        KitPage(this) { m -> if (app.cornerRoom > 0.dp) Cards(pages.take(3).map { it.card!! } + shared, on, m, leave) else
            FireSettingsHome(FireApp.Woodpile, "Woodpile", pages.take(3).map { it.card!! }, pal, on, m, app.animate, headerRight = { Clock() }, hints = emptyList(), cardModifier = { Modifier.item(this@SettingsHome, "card:$it") }, onBack = leave, backFocused = lit("back"), backModifier = Modifier.item(this@SettingsHome, "back"), gridState = grid, shared = shared, bar = false) } }
    /** The same page with more room at its end, where the sign for running work can stand in the corner: the kit's own has no place for that. */
    @Composable private fun Cards(cards: List<FireCardSpec>, on: Int, m: Modifier, leave: () -> Unit) = Column(m) { val pal = app.pal
        FireHeader(side = app.side, right = { Clock() }) { FireScreenTitle("Settings", pal, onBack = leave, backFocused = lit("back"), backModifier = Modifier.item(this@SettingsHome, "back"), animate = app.animate) }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) { val high = fireCardHeight(cards, (maxWidth - app.side * 2 - FireSpec.GAP) / 2)
            Column(Modifier.fillMaxSize().fireBarFade().verticalScroll(grid).padding(horizontal = app.side).padding(app.listPad), Arrangement.spacedBy(FireSpec.GAP)) { cards.chunked(2).forEachIndexed { r, l -> Row(Modifier.fillMaxWidth().height(high), Arrangement.spacedBy(FireSpec.GAP)) {
                l.forEachIndexed { c, x -> val i = r * 2 + c; FireCard(x, pal, on == i, Modifier.item(this@SettingsHome, "card:$i").weight(1f).fillMaxSize(), app.animate) } } } } } }
}

@Stable
class SettingsPage(app: App, start: Int) : Layer(app, "") {
    var page by mutableIntStateOf(start); private set
    private var scroll by mutableStateOf(ScrollState(0)); private val now get() = app.settingsPages()[page]
    init { focus.at = home(); kept() }
    /** Its card has the focus when the settings open again, and when B leads back to the cards. */
    private fun kept() { app.settingsPage = page; app.stack.forEach { if (it is SettingsHome) it.focus.at = "card:$page" } }
    override fun exists(id: String) = id == "back" || id.startsWith("acc:") && stops.contains("accent") && id.drop(4).toInt() in Accents.colors.indices || id in stops; override fun home() = now.rows.first().id
    /** The rows the focus stops at. The colours are no row of their own: they stand open on the page, each with the focus for itself. */
    private val stops get() = now.rows.map { it.id }
    private val spot get() = if (focus.at.startsWith("acc:")) "accent" else focus.at
    val current: SetRow? get() = now.rows.firstOrNull { it.id == spot }
    override val hints get() = listOfNotNull(if (dead(focus.at)) null else Hint(Btn.A, "Select"), Hint(Btn.L1, "Page", Btn.R1), Hint(Btn.B, "Back"))
    /** What Hearth sets: A does nothing there, and has no hint. Only a tap says who sets it. */
    override fun dead(id: String) = id != "back" && now.rows.firstOrNull { it.id == if (id.startsWith("acc:")) "accent" else id }?.let { it.locked || it.read } == true
    override fun still(id: String) = now.rows.firstOrNull { it.id == id }?.read == true
    override fun press(id: String) { if (id == "back") { app.sounds.back(); app.close(this) } else if (id.startsWith("acc:") && !dead(id)) app.change { it.copy(accent = id.drop(4).toInt()) } else if (dead(id)) { if (current?.locked == true) hearthSets() } else current?.press?.invoke() }
    /** What a tap on something says that Hearth sets. */
    private fun hearthSets() = app.say("Hearth sets this. See Settings, Hearth", null)
    private fun turn(p: Int) { page = p; scroll = ScrollState(0); focus.at = home(); kept() }
    override fun button(b: Btn): Boolean { if (b != Btn.L1 && b != Btn.R1) return false; turn((page + if (b == Btn.L1) -1 else 1).mod(6)); return true }
    override fun move(dir: Btn): Boolean { settle(); val l = stops; val up = dir == Btn.UP
        if (focus.at.startsWith("acc:")) { val c = focus.at.drop(4).toInt(); val n = when (dir) { Btn.LEFT -> if (c % 6 == 0) return false else c - 1; Btn.RIGHT -> if (c % 6 == 5) return false else c + 1; Btn.UP -> c - 6; else -> c + 6 }; if (n in Accents.colors.indices) { focus.at = "acc:$n"; return true } }
        if (dir != Btn.UP && dir != Btn.DOWN) return false
        val i = l.indexOf(spot); if (up && i == 0) { focus.at = "back"; return true }; val n = i + if (up) -1 else 1; if (n !in l.indices) return false
        focus.at = if (l[n] == "accent") "acc:" + (app.accent.let { a -> if (up) a % 6 + 6 else a % 6 }) else l[n]; return true }

    @Composable override fun Draw() { val pal = app.pal; val pages = app.settingsPages(); val p = pages[page]; val size = LocalSize.current; val places = remember(page) { HashMap<String, Pair<Float, Float>>() }; val air = with(LocalDensity.current) { FireSpec.LIST_AIR.toPx() }; val sc = scroll
        val i = p.rows.indexOfFirst { it.id == spot }
        LaunchedEffect(i, page, sc.maxValue) { if (i < 0) return@LaunchedEffect; if (i == 0) { if (app.animate) sc.animateScrollTo(0) else sc.scrollTo(0) } else if (i == p.rows.lastIndex) { if (app.animate) sc.animateScrollTo(sc.maxValue) else sc.scrollTo(sc.maxValue) } else { val (y, h) = places[spot] ?: return@LaunchedEffect; val d = fireAirScroll(y - sc.value, h, sc.viewportSize.toFloat(), air); if (app.animate) sc.animateScrollBy(d) else sc.scrollBy(d) } }
        KitPage(this) { m ->
            FireSettingsPage(FireApp.Woodpile, "Woodpile", p.name, pages.take(3).map { FireTab(it.name) } + FireTab("", separator = true) + pages.drop(3).map { FireTab(it.name) }, fireSettingsTabIndex(page), pal, m, side = app.side, animate = app.animate, headerRight = { Clock() }, hints = emptyList(), tabModifier = { k -> if (k == 3) Modifier else Modifier.tapOnly(app) { app.sounds.tab(); turn(if (k > 3) k - 1 else k) } }, onBack = { app.touch { app.sounds.back(); app.close(this@SettingsPage) } }, backFocused = lit("back"), backModifier = Modifier.item(this@SettingsPage, "back"), listState = sc,
                keys = app.showsHints, onL1 = { app.press(Btn.L1); app.touched = true }, onR1 = { app.press(Btn.R1); app.touched = true }, bar = false, about = if (size.width >= ABOUT_FROM) ({ val on = p.rows.getOrNull(i); val m = Modifier.testTag("about"); val theme = on?.takeIf { !it.locked && it.id.startsWith("theme:") }?.let { FireTheme.entries[it.id.drop(6).toInt()] }
                    if (theme != null) FireThemePanel(FireApp.Woodpile, theme, Accents.colors[app.accent], pal, m) else About(on ?: p.rows[0], app, m) }) else null) {
                p.rows.forEach { r -> if (r.id == "accent") { Column(Modifier.placed("accent", places)) { FireSettingGroup("Accent colour · " + if (r.locked) "Set in Hearth" else Accents.words(focus.at.removePrefix("acc:").toIntOrNull() ?: app.accent), pal, lock = r.locked)
                        Box(Modifier.padding(start = 10.dp, top = 3.dp, bottom = 6.dp)) { Swatches(this@SettingsPage, 2.dp, r.locked) } }; return@forEach }
                    if (r.head != null) FireSettingGroup(r.head, pal); val lit = lit(r.id); val m = Modifier.placed(r.id, places).item(this@SettingsPage, r.id)
                    if (r.id == "update") FireUpdateRow(app.updates.state, pal, lit, m, app.animate) else FireSettingRow(r.title, pal, lit, m, sub = r.sub, ember = r.ember, animate = app.animate, locked = r.locked, onLockedTap = { app.touch { focus.at = r.id; hearthSets() } }) { if (r.on != null) FireSwitch(r.on, pal, onFocusFill = lit) else FireSettingValue(r.value.orEmpty(), pal, lit, opens = r.opens && !r.locked, animate = app.animate) } }
                if (app.cornerRoom > 0.dp) Spacer(Modifier.height(app.cornerRoom)) }
        } }
}
private fun Modifier.placed(id: String, into: HashMap<String, Pair<Float, Float>>) = this.onPlaced { into[id] = it.positionInParent().y to it.size.height.toFloat() }
/** For a finger only: the controller never comes here. */
fun Modifier.tapOnly(app: App, f: () -> Unit): Modifier = this.focusProperties { canFocus = false }.clickable(null, indication = null) { app.touch(f) }
/** From this width on a settings page shows the panel at its right. */
val ABOUT_FROM = 760.dp
@Composable fun About(r: SetRow, app: App, m: Modifier = Modifier) = FireAboutPanel(r.title.ifEmpty { app.updates.state.title }, r.about, app.pal, m)
