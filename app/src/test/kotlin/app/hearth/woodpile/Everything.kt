package app.hearth.woodpile

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import app.hearth.woodpile.archive.Contents
import app.hearth.woodpile.archive.Item
import app.hearth.woodpile.files.*
import app.hearth.woodpile.firelight.FireController
import app.hearth.woodpile.firelight.FireIcons
import app.hearth.woodpile.ui.*
import org.junit.Assert.*
import org.junit.Test
import org.robolectric.annotation.Config
import java.io.File

/** Forty apps, some with long names. */
val MANY = listOf("Bluetooth", "Calendar", "Copy to clipboard", "Drive", "Files of the other storage", "Gallery", "Gmail", "K-9 Mail", "Maps", "Messages", "Nearby Share", "Notes", "Save to Drive", "Syncthing") + (1..26).map { "App $it" }

/** Every page and every window of the app, for the tests that go through all of them. */
abstract class Everything : Shots() {
    private val downloads get() = File(pile.card.root, "Download"); private val film get() = File(pile.inner.root, "Movies/Holiday.mkv"); private val lake get() = File(pile.inner.root, "Pictures/Lake.png"); private val picture get() = File(downloads, "Harbor at night.png"); private val zip get() = File(downloads, "Super Metroid.zip")

    protected val json = """[{"tag_name":"v0.10.10","body":"**Small things.** Make a backup first, because this version keeps its settings in another way.\n\n- Copies are faster.\n- The trash shows the way back to every folder it knows.\n- Two small fixes.\n- And more.","assets":[{"name":"Woodpile-0.10.10.apk","browser_download_url":"https://x/a.apk"},{"name":"Woodpile-0.10.10.apk.sha256","browser_download_url":"https://x/a.apk.sha256"}]}]"""
    protected val long = "A picture from the last evening of the summer holidays, with a rather long name (2).png"
    /** Every window with as much in it as it can have. The names before the comma are the classes. */
    protected fun windows(a: App): List<Pair<String, () -> Window>> { val saves = File(pile.card.root, "Hearth/Saves/snes/Super Metroid.srm"); val named = pile.file(File(downloads, long), 5000, 2.0); fun q(n: String, f: () -> Question) = n to f
        return listOf(
            q("Question, trash") { TrashQuestion(a, listOf(named), null) {} }, q("Question, saves") { TrashQuestion(a, listOf(saves), "Cauldron") {} }, q("Question, backups") { TrashQuestion(a, listOf(File(pile.card.root, "Hearth/Backups"), named), "") {} },
            q("Question, out of Hearth") { Question(a, "Move 340 things out of the Hearth folder?", "Other Firelight apps use this folder and won’t find it any more. A copy leaves everything where it is.", listOf(Act("Cancel"), Act("Move", main = true)), 0) },
            "ClashQuestion, files" to { ClashQuestion(a, Clash(named, picture, false, true, 4)) {} }, "ClashQuestion, folders" to { ClashQuestion(a, Clash(File(downloads, "Wallpapers"), File(pile.inner.root, "Pictures"), true, true, 12)) {} },
            "JobWindow" to { JobWindow(a, Running("Copying", 340, null).apply { progress = Progress(11, 340, 1_200_000_000, 4_000_000_000, long) }) },
            "Troubles, few" to { Troubles(a, Outcome(12, 0, listOf(Failure("/a/$long", Why.TOO_BIG)), false)) }, "Troubles, many" to { Troubles(a, Outcome(12, 0, Why.entries.map { Failure("/a/$long", it) }, false)) },
            "Choose, order" to { SortMenu(a, Listing(a, downloads)) }, "Choose, with lines" to { Choose(a, "Kind of archive", Packs.words, 0, Packs.subs) {} }, "Choose, long" to { Choose(a, long, List(14) { "Entry $it" }, -1) {} },
            "ItemMenu, a file" to { OptionsMenu(a, listOf(zip), null) }, "ItemMenu, a long name" to { OptionsMenu(a, listOf(named), null) }, "StartMenu" to { StartMenu(a, a.top!!) }, "ShareWindow, twelve" to { ShareWindow(a, Handed(listOf(named)), false, MANY.take(12).map(::taker), "") {} }, "ShareWindow, none of them short" to { ShareWindow(a, Handed(listOf(picture, zip)), true, MANY.map(::taker), "") {} }, "Details" to { Details(a, named) }, "PackQuestion" to { PackQuestion(a, listOf(named, picture)) {} },
            "UnpackQuestion" to { UnpackQuestion(a, zip, null, files = 1200) }, "UpdateQuestion" to { UpdateQuestion(a) }, "ChangesWindow" to { ChangesWindow(a, a.changesText()!!) },
            "NameQuestion, a name" to { NameQuestion(a, "Name of the archive", long, "Name") {} }, "NameQuestion, a password" to { NameQuestion(a, "That password is not right", "secret", "Password", secret = true) {} },
            "LearnWindow" to { LearnWindow(a) }, "SliderWindow" to { SliderWindow(a, "Sound volume", 60) {} }, "AboutWindow" to { AboutWindow(a) }, q("Question, no backup") { noBackup(a, Backups.Before.OUT) {} }, q("Question, a failed backup") { noBackup(a, Backups.Before.FAILED) {} }, q("Question, no folder") { noBackup(a, Backups.Before.NONE) {} }, "JobWindow, counted" to { JobWindow(a, Running("Deleting", 340, null).apply { progress = Progress(11, 340, 0, 0, long) }) }) }
    protected fun pages(): List<Pair<String, (App) -> Unit>> { val zip = File(downloads, "Saves backup.zip"); val inside = Contents(listOf(Item("one.txt", false, 1, 0), Item("two.txt", false, 1, 0)), false, 2, 1); fun result(t: String): (App) -> Unit = { it.open(ResultScreen(it, t, listOf(lake to "x"), pick = true)) }
        fun asks(t: String): (App) -> Unit = { it.show(NameQuestion(it, t, "", "x") {}) }
        return listOf<Pair<String, (App) -> Unit>>("home" to { it.goHome() }, "folder" to { it.showFolder(downloads) }, "pictures" to { it.showFolder(lake.parentFile!!) }, "the card" to { it.showFolder(pile.card.root) }, "marked" to { it.showFolder(downloads); it.screen!!.hold("f:1") }, "picture" to { it.open(ViewerScreen(it, listOf(lake), lake)) }, "video" to { it.open(VideoScreen(it, film, StillVideo())) },
            "trash" to { it.open(TrashScreen(it)) }, "trash, marked" to { it.open(TrashScreen(it)); it.screen!!.hold("d:0") }, "space" to { it.open(SpaceScreen(it, pile.card)) }, "space here" to { it.open(SpaceScreen(it, pile.inner)) }, "biggest" to result("Biggest files"), "twice" to result("Same file twice"), "installers" to result("Old installers"), "settings" to { it.open(SettingsHome(it)) }, "licences" to { it.open(LicencesScreen(it, it.licences())) },
            "search" to { it.open(SearchScreen(it, null)) }, "search here" to { it.open(SearchScreen(it, downloads)) }, "archive" to { it.open(ArchiveScreen(it, zip, inside)) }, "archive, marked" to { it.open(ArchiveScreen(it, zip, inside)); it.screen!!.hold("a:0") }, "add" to { it.open(PickFiles(it, downloads, "Add to Two.zip", "Add") {}) },
            "copy" to { it.open(TwoSides(it, listOf(lake), false)) }, "move" to { it.open(TwoSides(it, listOf(lake, film), true)) }, "pin" to { it.open(TwoSides(it, emptyList(), false, "Pin a folder", "Pin") {}) }, "unpack" to { it.open(TwoSides(it, listOf(zip), false, "Unpack here", "Unpack") {}) }) +
            (0..5).map { k -> "settings $k" to { a: App -> a.open(SettingsPage(a, k)) } } + listOf("New folder", "Rename", "Password for the archive", "Name of the archive", "This archive has a password", "That password is not right").map { it to asks(it) } }
    /** The pages in other states, and the menus over them. */
    protected fun states(): List<Pair<String, (App) -> Unit>> { val empty = File(pile.inner.root, "Empty").apply { mkdirs() }
        fun menu(id: String, go: (App) -> Unit): (App) -> Unit = { go(it); it.top!!.focus.at = id; it.press(Btn.X) }
        fun search(d: File?, q: String): (App) -> Unit = { it.open(SearchScreen(it, d)); (it.screen as SearchScreen).ask(q) }
        return listOf<Pair<String, (App) -> Unit>>("an empty folder" to { it.showFolder(empty) }, "a folder's pictures" to { it.showFolder(downloads); (it.screen as FolderScreen).press("view") }, "a song" to { it.showFolder(File(pile.inner.root, "Music")); it.press(Btn.A) }, "found" to search(null, "a"), "found in a folder" to search(downloads, "a"), "nothing found" to search(downloads, "zebra"), "nothing found anywhere" to search(null, "zebra"),
            "a broken video" to { it.open(VideoScreen(it, film, StillVideo(true))) }, "a broken archive" to { it.open(ArchiveScreen(it, File(downloads, "Saves backup.zip"))) }, "stopped" to { it.crashed("x") }, "a licence" to { it.open(LicencePage(it, it.licences().first())) }, "a letter" to { it.askLetter() },
            "X, first screen" to menu("last") { it.goHome() }, "X, a storage" to menu("vol:0") { it.goHome() }, "X, a folder" to menu("f:0") { it.showFolder(downloads) }, "X, a file" to menu("f:2") { it.showFolder(downloads) }, "Start, first screen" to { it.goHome(); it.press(Btn.START) }, "Start, a folder" to { it.showFolder(downloads); it.press(Btn.START) },
            "restore" to { it.open(SettingsPage(it, 5)); it.show(Question(it, "Restore the backup from 20 September 2026?", "Your settings and pinned folders of today are replaced by the ones in the backup. What belongs to this device stays.", listOf(Act("Cancel"), Act("Restore", main = true)), 0)) }) +
            (0..4).map { k -> "tour ${k + 1}" to { a: App -> a.goHome(); a.startTour(); repeat(k) { a.press(Btn.A) } } } + (0..4).map { k -> "setup ${k + 1}" to { a: App -> a.change { it.copy(setupStep = k, confirmLetter = "") }; a.open(SetupScreen(a)) } } }
    /** Every use of the page for a name or a password. */
    protected fun names(): List<Pair<String, (App) -> NameQuestion>> { fun n(title: String, text: String, hint: String, done: String = "Done", secret: Boolean = false) = "$title, $done" to { a: App -> NameQuestion(a, title, text, hint, done, secret = secret) {} }
        return listOf(n("New folder", "", "Name of the folder"), n("Rename", "Harbor at night.png", "New name"), n("Rename", long, "New name", "Rename"), n("Name of the archive", "Downloads", "Name", "Pack"), n("Name of the archive", "", "Name", "Save"), n("Password for the archive", "", "Password", "Set", true),
            n("This archive has a password", "", "Password", "Open", true), n("This archive has a password", "secret", "Password", "Unpack", true), n("That password is not right", "", "Password", "Unpack", true), n("That password is not right", "secret", "Password", "Open", true)) }
}
