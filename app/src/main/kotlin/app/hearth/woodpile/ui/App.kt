package app.hearth.woodpile.ui

import androidx.compose.ui.unit.dp
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import app.hearth.woodpile.BuildConfig
import app.hearth.woodpile.Device
import app.hearth.woodpile.Settings
import app.hearth.woodpile.Store
import app.hearth.woodpile.Words
import app.hearth.woodpile.archive.Archives
import app.hearth.woodpile.files.*
import app.hearth.woodpile.firelight.*
import app.hearth.woodpile.player.Player
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.CompletableFuture

/** What is being copied, moved, unpacked or packed right now. */
@Stable
class Running(val verb: String, val files: Int, /** The name when it is a single file. */ val single: String?, val stop: Stopper = Stopper()) {
    var progress by mutableStateOf<Progress?>(null)
    /** Files are copied, one after the other: the window with the bar. Every other job is only counted. */
    val bar = verb in BAR
    /** Its sign shows: after 0.3 seconds, so quick work shows none. */
    var seen by mutableStateOf(false); internal set
    companion object { private val BAR = setOf("Copying", "Moving", "Unpacking", "Packing") }
    val title: String get() { val p = progress; return if (single != null) "$verb ${inWords(single)}" else if (p != null && p.filesTotal > 0) "$verb ${Words.count(minOf(p.files + 1, p.filesTotal))} of ${Words.count(p.filesTotal)}" else "$verb…" }
    val sub: String get() { val p = progress ?: return "Getting ready"; return if (p.bytesTotal > 0) "${Words.size(p.bytes)} of ${Words.size(p.bytesTotal)}" + (if (single == null && p.name.isNotEmpty()) " · ${p.name}" else "") else p.name }
}

/** File access, notifications, installing apps. */
data class Grants(val files: Boolean, val notes: Boolean, val install: Boolean)

/** The message before Woodpile closes. [letter]: it came from B, else from Android's back. */
class Closing(val letter: Boolean)

/** One message at the bottom. [ok]: a lit ember, a coal, or neither. */
data class Note(val text: String, val ok: Boolean?, val long: Boolean = false, /** Called once it was really on the screen. */ val shown: (() -> Unit)? = null)

val LocalApp = staticCompositionLocalOf<App> { error("no app") }

/** Everything Woodpile knows while it runs: its screens, what it is doing, and its settings. The screens only draw it. */
@Stable
class App(val device: Device, private val store: Store, dir: File, val cache: File, val player: Player, val newVideo: () -> app.hearth.woodpile.player.VideoEngine = { app.hearth.woodpile.player.VideoEngine() }, val io: CoroutineDispatcher = Dispatchers.IO, val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate), val sounds: Sounds = Sounds()) {
    var s by mutableStateOf(store.load())
        private set
    /** The screens, the one that shows last; and what lies over it: dialogs and menus. */
    val stack = mutableStateListOf<Layer>()
    val overlays = mutableStateListOf<Layer>()
    val top: Layer? get() = overlays.lastOrNull() ?: stack.lastOrNull()
    val screen: Layer? get() = stack.lastOrNull()

    var volumes by mutableStateOf(device.volumes()); private set
    var note by mutableStateOf<Note?>(null); private set
    /** The tests put another version in here. It stands before the updates, which read it at once. */
    var version: String = BuildConfig.VERSION_NAME.removeSuffix("-debug")
    /** The first of the two presses that close Woodpile was just made. */
    var closing by mutableStateOf<Closing?>(null); private set
    private var byAndroid = false
    /** The page of the settings that was open last. It lives as long as Woodpile runs. */
    var settingsPage = 0
    /** The page of a file that another app opened, and its song: B leads back to that app. */
    var handed: Layer? = null; private set
    private var handedSong: File? = null
    var running by mutableStateOf<Running?>(null); internal set
    /** The job whose sign shows. */
    val sign: Running? get() = running?.takeIf { it.seen }
    /** Goes up when files changed: open folders read themselves again. */
    var changes by mutableIntStateOf(0); private set
    var splash by mutableStateOf(false)
    var afterSplash: (() -> Unit)? = null
    fun endSplash() { if (!splash) return; splash = false; sounds.stopSplash(); val f = afterSplash; afterSplash = null; f?.invoke() }
    /** What Android allows Woodpile right now. */
    var grants by mutableStateOf(Grants(device.hasFiles(), device.hasNotifications(), device.hasInstall())); private set
    /** Where the hints of the bar stand right now, by their button: the tour and the menus point at them. */
    val hintPlaces = HashMap<String, androidx.compose.ui.geometry.Rect>()
    /** Which hint said so last: one that goes takes only its own place away, never that of the bar that came after it. */
    private val hintOwners = HashMap<String, Any>()
    fun hintAt(b: String, by: Any, r: androidx.compose.ui.geometry.Rect) { hintOwners[b] = by; if (hintPlaces.put(b, r) != r) hintStamp++ }
    fun noHint(b: String, by: Any) { if (hintOwners[b] === by) { hintOwners.remove(b); hintPlaces.remove(b); hintKeys.remove(b); hintStamp++ } }
    /** How wide the key of such a hint is, without its word. */
    val hintKeys = HashMap<String, Float>()
    /** Where the next hint at the right of [r] begins. */
    fun nextHint(r: androidx.compose.ui.geometry.Rect): Float = hintPlaces.values.filter { it.left >= r.right - 1 }.minOfOrNull { it.left } ?: Float.MAX_VALUE
    var hintStamp by mutableIntStateOf(0)
    /** The screen in the app's own units. */
    var size by mutableStateOf(androidx.compose.ui.unit.DpSize(830.dp, 467.dp))
    /** Woodpile is on screen again: something may have changed while it was away. */
    fun back() { val had = grants.files; grants = Grants(device.hasFiles(), device.hasNotifications(), device.hasInstall()); if (!had && grants.files) firstPins(); refresh(); (screen as? SetupScreen)?.look(); updates.clear(); updates.goOn(); if (s.setupDone) { if (!had) tourWhenNew(); daily() }; top?.settle() }
    var narrow by mutableStateOf(false); var upright by mutableStateOf(false)
    /** No room for a licence's text beside the list. */
    var licencesNarrow by mutableStateOf(false)
    /** The last thing used was a finger. */
    var touched by mutableStateOf(false)
    /** While the confirm button is learned, the next press goes here: true for the button Android calls B. */
    var learning by mutableStateOf<((Boolean) -> Unit)?>(null)
    var systemDark by mutableStateOf(true)
    var stillAndroid by mutableStateOf(false)
    val animate get() = s.animations && !stillAndroid
    val controller get() = fireControllerInUse(FireControllerMode.entries[s.controller.coerceIn(0, 2)])
    /** Which keyboard a text gets: held upright a finger gets Android's; held sideways the app's own stand there, but not on a phone without a controller. */
    val ownKeys get() = if (upright) controller && !touched else controller || !narrow
    val showsHints get() = !narrow || controller
    /** A narrow screen with a controller: one button of the app at the left of the bar, and no buttons that the hints have too. */
    val small get() = narrow && showsHints

    val disk = object : Disk() { override fun there(path: java.nio.file.Path) = device.there(path.toFile()) }
    val hearth = HearthRules(HearthFolder.NAME, HearthFolder.MARKER, HearthFolder.ROMS, HearthFolder.SAVES, HearthFolder.BACKUPS, HearthFolder.SAVES_SKEWER) { volumes.map { it.root } + listOfNotNull(s.hearthFolder.takeIf { it.isNotEmpty() }?.let(::File)?.takeIf { device.there(it) }) }
    val trash = Trash(disk) { device.now() }
    val journal = Journal(File(dir, "jobs"), disk)
    val mover = Mover({ volumes }, trash, journal, hearth, disk)
    val archives = Archives(mover, journal, disk)
    val link = HearthLink(this)
    val updates = Updates(this, File(dir, "updates"))
    val backups = Backups(this)

    fun change(f: (Settings) -> Settings) { val n = f(s); if (n != s) { s = n; scope.launch { withContext(io) { store.save(n) } } } }
    fun <T> work(block: () -> T, then: (T) -> Unit): Job = scope.launch { val r = withContext(io) { block() }; then(r) }
    fun later(ms: Long, f: () -> Unit) = scope.launch { delay(ms); f() }

    // ---- look ----

    /** The apps for "Share" or "Open with" are being looked for: a second press waits for the first. */
    internal var looksForApps = false

    val following get() = s.matchHearth && s.hearthTheme.isNotEmpty() && link.there
    val pal: FirePal by derivedStateOf {
        val mode = if (following) fireModeOf(s.hearthTheme, systemDark) else when (s.theme) { "Light" -> FireMode.Light; "AMOLED" -> FireMode.Amoled; "Follow system" -> if (systemDark) FireMode.Dark else FireMode.Light; else -> FireMode.Dark }
        // on Light the kit makes it darker, also when only its name came from Hearth
        firePal(mode, fireAccent(mode, Accents.colors[accent]))
    }
    val accent: Int get() = if (following) Accents.names.indexOf(s.hearthAccent).coerceAtLeast(0) else s.accent.coerceIn(0, Accents.colors.lastIndex)
    /** "See-through menus" as Hearth has it, while this app matches it. Null: no Hearth, or one that doesn't say. */
    val hearthSeesThrough: Boolean? get() = if (following && s.hearthSeeThrough >= 0) s.hearthSeeThrough == 1 else null
    /** What counts: Hearth's while it is matched, else what was chosen here. */
    val seeThrough: Boolean get() = hearthSeesThrough ?: s.seeThrough
    val hearthSetsButtons get() = s.hearthButtons && s.hearthConfirm.isNotEmpty() && link.there
    /** Which of [THEMES] is in use: the one chosen here, or what Hearth's looks like right now. */
    val themeNow: String get() = if (following) when (fireModeOf(s.hearthTheme, systemDark)) { FireMode.Light -> "Light"; FireMode.Amoled -> "AMOLED"; else -> "Dark" } else s.theme
    val letters: FireLetters get() {
        val b = if (hearthSetsButtons) s.hearthConfirm == "right" else s.confirmIsB
        val l = if (hearthSetsButtons && s.hearthLetter.isNotEmpty()) s.hearthLetter else s.confirmLetter
        return if (l.isEmpty()) FireLetters(b) else FireLetters.from(b, l)
    }
    /** The letter to show for a button. */
    fun letter(b: Btn): String { val l = letters; return when (b) { Btn.A -> l.confirm; Btn.B -> l.back; Btn.X -> l.printed(if (l.confirmIsB) "Y" else "X"); Btn.Y -> l.printed(if (l.confirmIsB) "X" else "Y"); Btn.START -> "Start"; Btn.SELECT -> "Select"; else -> b.name } }

    // ---- screens ----

    fun open(l: Layer) { stack += l; l.settle() }
    fun show(l: Layer) { overlays += l; l.settle() }
    fun close(l: Layer) { overlays.remove(l); if (stack.size > 1 || l !is HomeScreen) stack.remove(l); top?.settle() }
    fun closeAll() { overlays.clear(); top?.settle() }
    fun goHome() { overlays.clear(); while (stack.size > 1) stack.removeAt(stack.lastIndex); top?.settle() }

    /** One message. With an ember or a coal it chimes, in place of the sound of the press; without one it is silent right after a press, and chimes when it comes later. */
    fun say(text: String, ok: Boolean? = true, long: Boolean = false, shown: (() -> Unit)? = null) {
        val n = Note(text, ok, long, shown)
        if (away) { waits = n; rings = true; return }
        put(n); if (ok != null || !sounds.pressing) sounds.message()
    }
    private fun put(n: Note) { closing = null; note = n; later(if (n.long) 5000 else 3000) { if (note === n) note = null } }

    // ---- while Woodpile isn't on the screen ----

    /** Another app or a game is on the screen. What comes now waits: the newest message, and every window and question, because nothing closes them. */
    var away by mutableStateOf(false); private set
    private var waits: Note? = null; private var rings = false
    /** The chime, for a window or an answer that came by itself. Never over another app. */
    fun ring() { if (away) rings = true else sounds.message() }
    fun left() { away = true }
    fun arrived() { if (!away) return; away = false; val n = waits; waits = null; val r = rings; rings = false; n?.let(::put); if (r) sounds.message() }
    /** A new version was found, and nothing is in the way of saying so: no window, video, setup or tour, and no other message. */
    val newsCanCome get() = updates.untold != null && !away && !splash && note == null && closing == null && overlays.isEmpty() && s.setupDone && s.tourDone && screen !is VideoScreen && screen !is SetupScreen && screen !is CrashScreen
    fun tellNews() { val v = updates.untold ?: return; say("Woodpile $v is available. See Settings, System", true, true) { updates.told(v) } }

    // ---- buttons ----

    /** One press of [b]: what it does, and the one sound for it. */
    private var atEdge = false
    fun press(b: Btn, again: Boolean = false) = other {
        touched = false
        if (splash) { if (!again) endSplash(); return@other }
        val t = top ?: return@other
        if (b.isDir) { if (t.move(b)) { sounds.move(); if (s.vibration) device.vibrate(); atEdge = false } else { if (!again || !atEdge) sounds.edge(); atEdge = true }; return@other }
        sounds.once {
            when (b) {
                Btn.A -> { t.settle(); if ((!t.reading || t.exists(t.focus.at)) && !t.dead(t.focus.at)) { sounds.select(); if (t.goesBack(t.focus.at)) sounds.back(); t.press(t.focus.at) } }
                Btn.B -> { sounds.back(); goBack() }
                else -> if (t.button(b)) { if (b == Btn.L1 || b == Btn.R1) sounds.tab() else sounds.select() }
            }
            top?.settle()
        }
    }
    fun canHold(): Boolean { val t = top ?: return false; if (splash) return false; t.settle(); return t.holds(t.focus.at) && (!t.reading || t.exists(t.focus.at)) }
    fun hold() = other { val t = top ?: return@other; t.settle(); if (t.holds(t.focus.at)) sounds.once { sounds.select(); t.hold(t.focus.at) } }
    /** A finger did something: the same answer as from the controller. */
    fun touch(f: () -> Unit) = other { touched = true; sounds.once { sounds.select(); f(); top?.settle() } }
    /** One step back, from B or from Android ([android]). From the page of a file that another app opened, the last step leads to that app. */
    fun goBack(android: Boolean = false): Boolean { val t = top ?: return false; byAndroid = android; val r = t.back()
        if (t === handed && t !in stack) { handed = null; leave() }; return r }

    // ---- closing ----

    /** B went down on the controller and is still held. */
    private var held = false
    /** That press closes Woodpile, as soon as B is let go. */
    var goes = false; private set
    /** That press belongs to the page of a file from another app, whose last step leads there: the whole step waits until B is let go, so a cancelled press closes nothing. */
    private var waitsForB = false
    /** Leaves only when B is let go: the app in front then would take that for a press of its own. A tap, the gesture and Android's own button leave at once. */
    private fun leave() { if (held) goes = true else device.leave() }
    /** B goes down. */
    fun bDown() { held = true; goes = false; waitsForB = top != null && top === handed && !splash; if (!waitsForB) press(Btn.B) }
    /** B is let go; [cancelled]: Android took the press away. Without a [bDown] before it nothing happens: that press began in another app. */
    fun bUp(cancelled: Boolean) { if (!held) return; val go = goes; val step = waitsForB; forgetB(); if (cancelled) return; if (step) press(Btn.B) else if (go) device.leave() }
    /** Woodpile goes to the back, or another button is pressed meanwhile: this press of B closes nothing any more. */
    fun forgetB() { held = false; goes = false; waitsForB = false }

    /** No step is left: the first press says so for 3 seconds, the second one leaves. Everything that runs goes on, as with Home. */
    fun askClose() {
        val s = handedSong; handedSong = null
        if (closing != null || s != null && player.song == s) { closing = null; leave(); return }
        note = null; val c = Closing(!byAndroid); closing = c; later(3000) { if (closing === c) closing = null }
    }
    /** Any press or tap takes that message away, unless it brought it. */
    fun <T> other(f: () -> T): T { val c = closing; return f().also { if (closing === c) closing = null } }
    /** Opens [f] for another app. */
    fun openFor(f: File, around: List<File>) { val was = screen; openFile(this, f, around); handed = screen.takeIf { it !== was }; handedSong = f.takeIf { app.hearth.woodpile.Kind.of(it.name) == app.hearth.woodpile.Kind.MUSIC } }
    /** Woodpile was started by itself, from Hearth or the home screen. */
    fun startedAlone() { handed = null; handedSong = null }

    // ---- files ----

    fun volumeOf(f: File) = mover.volumeOf(f)
    /** "SD card › Downloads", in parts. */
    fun wayTo(f: File): List<Pair<String, File>> {
        val v = volumeOf(f) ?: return listOf(f.name to f)
        val out = ArrayList<Pair<String, File>>(); var x: File? = f
        while (x != null && x.path.length > v.root.path.length) { out += x.name to x; x = x.parentFile }
        out += v.name to v.root; return out.asReversed()
    }
    fun nameOf(f: File): String = volumes.firstOrNull { it.root == f }?.name ?: PinNames.of(f, this)

    fun refresh() { volumes = device.volumes(); changes++ }
    fun touchedFiles(l: List<File>) { device.changed(l); changes++ }

    /** Runs [job] beside the screen, with its progress, its questions and one message at the end. */
    fun run(verb: String, n: Int, single: String?, job: (Stopper, (Clash) -> Answer, (Progress) -> Unit) -> Outcome, quiet: Boolean = false, then: (Outcome) -> Unit) {
        if (running != null) { say("Woodpile is still ${running!!.verb.lowercase()} something", null); return }
        val r = Running(verb, n, single); running = r
        // short ones need no window
        if (!quiet && r.bar) later(500) { if (running === r && overlays.none { it is JobWindow || it is ClashQuestion }) show(JobWindow(this, r)) }
        scope.launch {
            val o = withContext(io) {
                try { job(r.stop, { c -> ask(r, c) }, { p -> r.progress = p }) } catch (e: Throwable) { log(e); Outcome(0, 0, listOf(Failure("", whyOf(e, disk))), false) }
            }
            running = null
            overlays.removeAll { it is JobWindow || it is ClashQuestion }; top?.settle()
            volumes = device.volumes(); touchedFiles(o.made); then(o)
        }
    }

    /** What Android really said goes here, never on the screen. */
    fun log(e: Throwable) { android.util.Log.w("Woodpile", e) }

    private fun ask(r: Running, c: Clash): Answer {
        val f = CompletableFuture<Answer>()
        scope.launch { overlays.removeAll { it is JobWindow }; show(ClashQuestion(this@App, c) { a -> f.complete(a); if (a.choice != Choice.STOP && r.bar) later(500) { if (running === r && overlays.none { it is JobWindow || it is ClashQuestion }) show(JobWindow(this@App, r)) } }); ring() }
        while (true) { r.stop.check(); try { return f.get(200, java.util.concurrent.TimeUnit.MILLISECONDS) } catch (_: java.util.concurrent.TimeoutException) {} }
    }

    /** Says what came of it: a short message when all went well, a window with the reasons when not. */
    fun tell(o: Outcome, done: String) {
        when {
            o.failures.isNotEmpty() -> { show(Troubles(this, o)); ring() }
            o.stopped -> say("Stopped" + if (o.done > 0) ". ${Words.files(o.done)} were done before" else "", null)
            o.done == 0 && o.skipped > 0 -> say("Nothing changed", null)
            else -> say(done + if (o.skipped > 0) ", ${o.skipped} skipped" else "")
        }
    }

    fun copyOrMove(what: List<File>, to: File, move: Boolean, then: () -> Unit = {}) {
        val one = what.singleOrNull()?.takeIf { !it.isDirectory }?.name
        run(if (move) "Moving" else "Copying", what.size, one, { st, ask, rep -> if (move) mover.move(what, to, st, ask, rep) else mover.copy(what, to, st, ask, rep) }) { o ->
            then(); tell(o, (if (move) "Moved " else "Copied ") + things(what, o.done) + " to ${nameOf(to)}"); (screen as? FolderScreen)?.goTo(o.made.firstOrNull())
        }
    }

    /** Into the trash, after the question. [saves] says which app needs them. */
    fun askTrash(what: List<File>, then: () -> Unit = {}) {
        if (what.isEmpty()) return
        val fixed = what.filter { hearth.fixed(it) }
        if (fixed.isNotEmpty()) { say(if (fixed.any { it.name == HearthFolder.MARKER }) "${HearthFolder.MARKER} has to stay: it marks the Hearth folder" else "The Hearth folder itself has to stay", false, true); return }
        val owner = what.mapNotNull { hearth.ownerOf(it) }.firstOrNull()
        show(TrashQuestion(this, what, owner, then))
    }
    fun trashNow(what: List<File>, then: () -> Unit = {}) {
        run("Deleting", what.size, null, { st, _, rep -> mover.trash(what, st, rep) }) { o -> then(); device.changed(what); tell(o, if (o.done == 1) "${inWords(o.trashed.first().name)} is in the trash" else "${Words.count(o.done)} are in the trash") }
    }

    fun things(l: List<File>, n: Int = l.size): String { val d = l.count { it.isDirectory }; return when { l.size == 1 && n == 1 -> inWords(l[0].name); d == 0 -> Words.files(n); d == l.size -> Words.folders(n); else -> "$n things" } }

    fun start() {
        if (stack.isEmpty()) { stack += HomeScreen(this); if (!s.setupDone) open(SetupScreen(this)) else firstPins() }
        work({ journal.recover() }) { l -> if (l.isNotEmpty()) say(if (l.size == 1) when (l[0]) { "copy" -> "The last copy was not finished. Nothing was lost"; "move" -> "The last move was not finished. Nothing was lost"; "unpack" -> "Unpacking was not finished"; "pack" -> "Packing was not finished"; else -> "The last job was not finished. Nothing was lost" } else "Some jobs were not finished. Nothing was lost", null, true); changes++ }
        if (s.setupDone) { tourWhenNew(); daily() }
    }
    /** The last run ended in a crash: its page stands over everything, and what else would begin by itself waits until it is closed. */
    fun crashed(report: String) { if (overlays.removeAll { it is Tour }) change { it.copy(tourDone = false) }; open(CrashScreen(this, report)) }
    /** Once a day: what is 30 days old leaves the trash, a backup when one is due, a look for updates. */
    fun daily() {
        val now = device.now()
        if (now - s.lastSweep > 20 * 3600_000L || now < s.lastSweep) work({ trash.sweep(volumes, s.lastSweep, s.trashHold) }) { r -> change { it.copy(lastSweep = now, trashHold = r.hold) } }
        backups.weekly(); updates.automatic()
    }

    fun reallyOpen(url: String) = device.openPage(url)
    /** "Include pre-releases": on at first while this is a test version itself, afterwards what was chosen. */
    val testVersions: Boolean get() = s.prerelease || !s.prereleaseSet && '-' in version
}

/** The twelve accents every app of the family has, in the family's order. */
object Accents {
    val names = listOf("Amber", "Mint", "Blue", "Violet", "Pink", "Red", "Orange", "Yellow", "Lime", "Cyan", "Grey", "Flare")
    val colors = listOf(0xFFFFB454, 0xFF7CE0C3, 0xFF6AA9FF, 0xFFA58BFF, 0xFFFF7EB6, 0xFFFF6B6B, 0xFFFFA24D, 0xFFF2D14B, 0xFFA6E05A, 0xFF4DD6E8, 0xFFC8CDD6, 0xFFFF7A1F).map { androidx.compose.ui.graphics.Color(it) }
    /** What the heading over the colours says about colour [i]. */
    fun words(i: Int) = if (i == names.lastIndex) "Flare, with grey surfaces" else names[i]
}

/** Folders with a name people know better than the one on the disk. */
object PinNames {
    fun of(f: File, app: App): String = if (f.parentFile in app.volumes.map { it.root }) when (f.name) { "Download" -> "Downloads"; "Movies" -> "Videos"; "DCIM" -> "Camera"; else -> f.name } else f.name
}

fun why(w: Why): String = when (w) {
    Why.FULL -> "There is not enough room"; Why.GONE -> "The storage is not there any more. Nothing was deleted"
    Why.NOT_ALLOWED -> "Android doesn’t allow it here"; Why.INTO_ITSELF -> "A folder can’t go into itself"; Why.SAME_PLACE -> "It is there already"
    Why.TOO_BIG -> "This storage can’t hold files over 4 GB"; Why.NAME -> "The storage doesn’t take this name"
    Why.CHANGED -> "It changed while it was copied. The original is untouched"; Why.NOT_THE_SAME -> "The copy was not the same, so it was thrown away. The original is untouched"
    Why.HEARTH -> "It marks the Hearth folder and has to stay"; Why.MISSING -> "It is not there any more"
    Why.DAMAGED -> "The archive is damaged or not complete"; Why.PASSWORD -> "The password is not right"; Why.LOCKED_KIND -> "Woodpile can’t open older RAR files with a password"
    Why.KIND -> "Woodpile can’t unpack this kind of archive"; Why.OUTSIDE -> "The archive wants to write outside the folder, so nothing was unpacked"; Why.PART -> "A part of the archive is missing"
    Why.LINKS -> "There are links in this archive, and adding files would lose them. The archive stays as it is"
    Why.OTHER -> "It didn’t work. Try it again, or start the device anew"
}

/** One press, one sound: the one that says most. */
open class Sounds {
    private var best: FireSound? = null; private var inside = false
    /** A press or a tap is being answered right now. */
    val pressing get() = inside
    protected open fun out(x: FireSound) = FireSounds.play(x)
    private fun weight(x: FireSound) = when (x) { FireSound.Select -> 1; FireSound.Back -> 2; FireSound.Tab -> 3; else -> 5 }
    private fun ask(x: FireSound) { val b = best; if (!inside) out(x) else if (b == null || weight(x) >= weight(b)) best = x }
    fun once(f: () -> Unit) { if (inside) { f(); return }; inside = true; best = null; try { f() } finally { inside = false; best?.let(::out); best = null } }
    fun move() = out(FireSound.Move)
    fun edge() = out(FireSound.Edge)
    fun select() = ask(FireSound.Select)
    fun back() = ask(FireSound.Back)
    fun tab() = ask(FireSound.Tab)
    fun message() { if (inside) ask(FireSound.Notify) else out(FireSound.Notify) }
    fun key(k: String) = ask(when (k) { "Delete", "Clear" -> FireSound.KeyDelete; "Space" -> FireSound.KeySpace; "Enter" -> FireSound.KeyEnter; else -> FireSound.Key })
    fun splash() = out(FireSound.SplashWoodpile)
    fun stopSplash() = FireSounds.stop(FireSound.SplashWoodpile)
}
