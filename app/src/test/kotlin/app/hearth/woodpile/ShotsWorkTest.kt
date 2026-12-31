package app.hearth.woodpile

import app.hearth.woodpile.files.*
import app.hearth.woodpile.firelight.FireIcons
import app.hearth.woodpile.ui.*
import app.hearth.woodpile.archive.Contents
import app.hearth.woodpile.archive.Item
import kotlinx.coroutines.Dispatchers
import org.junit.Test
import org.robolectric.annotation.Config
import java.io.File

/** Everything that is done with files: menus, questions, the two sides, the trash and room. */
class ShotsWorkTest : Shots() {
    private val downloads get() = File(pile.card.root, "Download"); private val song get() = File(downloads, "Campfire.mp3"); private val shotFile get() = File(downloads, "Harbor at night.png")
    private fun folder(s: (Settings) -> Settings = { it }) { open(s = s); on { it.showFolder(downloads) } }
    @Test fun options() { folder(); press(Btn.X); shot("options") }
    @Test fun startMenuHome() { open(); press(Btn.START); shot("menu_home") }
    @Test fun startMenu() { folder(); press(Btn.START); shot("menu_folder") }
    @Test fun startMenuLight() { folder { it.copy(theme = "Light") }; press(Btn.START); shot("menu_folder_light") }
    @Test @Config(qualifiers = SQUARE) fun startMenuSquare() { folder(); press(Btn.START); shot("menu_folder_43") }
    @Test @Config(qualifiers = EVEN) fun startMenuEven() { folder(); press(Btn.START); shot("menu_folder_11") }
    @Test @Config(qualifiers = PHONE) fun startMenuPhone() { folder(); press(Btn.START); shot("menu_folder_phone") }
    @Test fun startMenuAmoled() { folder { it.copy(theme = "AMOLED") }; press(Btn.START); shot("menu_folder_amoled") }
    @Test fun order() { folder(); on { it.show(SortMenu(it, (it.screen as FolderScreen).list)) }; shot("order") }
    @Test fun trashQuestion() { folder(); on { it.askTrash(listOf(shotFile)) }; shot("trash_question") }
    @Test fun savesQuestion() { open(); on { it.askTrash(listOf(File(pile.card.root, "Hearth/Saves/snes/Super Metroid.srm"))) }; shot("trash_question_saves") }
    private fun taken() = Clash(shotFile, File(pile.inner.root, "Pictures/Harbor.png"), false, true, 4)
    @Test fun clash() { folder(); on { it.show(ClashQuestion(it, taken()) {}) }; shot("taken_name") }
    @Test @Config(qualifiers = PHONE) fun clashPhone() { open(s = { it.copy(controller = 0) }); on { it.show(ClashQuestion(it, taken()) {}) }; shot("taken_name_phone") }
    @Test fun job() { folder(); on { it.show(JobWindow(it, Running("Copying", 340, null).apply { progress = Progress(11, 340, 1_200_000_000, 4_000_000_000, "Holiday.mkv") })) }; shot("job") }
    @Test fun jobBehind() { open(Dispatchers.IO); on { it.run("Copying", 340, null, { st, _, rep -> rep(Progress(153, 340, 1_800_000_000, 4_000_000_000, "Holiday.mkv")); while (true) { st.check(); Thread.sleep(20) }; @Suppress("UNREACHABLE_CODE") Outcome(0, 0, emptyList(), false) }, quiet = true) {} }; until("the job") { app.running?.progress != null }; shot("job_behind"); app.running!!.stop.stop() }
    private val inside = Contents(listOf(Item("Super Nintendo/a.sfc", false, 3_000_000, Pile.NOW), Item("Super Nintendo/b.sfc", false, 2_000_000, Pile.NOW), Item("Boxes/a.png", false, 800_000, Pile.NOW), Item("Read me.txt", false, 2_100, Pile.NOW - Pile.DAY), Item("List.json", false, 14_000, Pile.NOW - 9 * Pile.DAY)), false, 4_100_000, 1)
    @Test fun archive() { open(); on { it.open(ArchiveScreen(it, File(downloads, "Saves backup.zip"), inside)) }; shot("archive") }
    @Test fun archiveMarked() { open(); on { it.open(ArchiveScreen(it, File(downloads, "Saves backup.zip"), inside)) }; press(Btn.Y, Btn.DOWN, Btn.A); shot("archive_marked") }
    @Test @Config(qualifiers = PHONE) fun archivePhone() { open(s = { it.copy(controller = 0) }); on { it.open(ArchiveScreen(it, File(downloads, "Saves backup.zip"), inside)) }; shot("archive_phone") }
    @Test @Config(qualifiers = PHONE) fun archivePhoneMarked() { open(s = { it.copy(controller = 0) }); on { it.open(ArchiveScreen(it, File(downloads, "Saves backup.zip"), inside)); val a = it.screen as ArchiveScreen; a.hold("a:0"); a.press("a:1") }; shot("archive_phone_marked") }
    @Test fun archiveBroken() { open(); on { it.open(ArchiveScreen(it, File(downloads, "Saves backup.zip"))) }; settle(500); shot("archive_broken") }
    @Test fun troubles() { folder(); on { it.show(Troubles(it, Outcome(12, 0, listOf(Failure("/a/Holiday.mkv", Why.TOO_BIG), Failure("/a/Old town.png", Why.NOT_ALLOWED)), false))) }; shot("troubles") }
    @Test fun details() { folder(); on { it.show(Details(it, shotFile)) }; shot("details") }
    @Test fun pack() { folder(); on { it.show(PackQuestion(it, listOf(song, shotFile)) {}) }; shot("pack") }
    @Test fun unpackAsk() { folder(); on { it.show(UnpackQuestion(it, File(downloads, "Super Metroid.zip"), null)) }; shot("unpack") }
    @Test fun rename() { folder(); on { rename(it, shotFile) }; shot("rename_keys") }
    @Test fun password() { folder(); on { it.show(NameQuestion(it, "This archive has a password", "secret", "Password", secret = true) {}) }; shot("password_keys") }
    @Test @Config(qualifiers = PHONE) fun renamePhone() { open(s = { it.copy(controller = 0) }); on { it.touched = true; rename(it, shotFile) }; shot("rename_phone") }
    @Test @Config(qualifiers = PHONE) fun renamePhoneKeys() { open(); on { rename(it, shotFile) }; shot("rename_phone_keys") }
    @Test fun copyPlaces() { folder(); on { it.open(TwoSides(it, listOf(song), false)) }; shot("copy_places") }
    @Test fun moveInto() { folder(); on { it.open(TwoSides(it, listOf(song, shotFile), true)) }; press(Btn.A, Btn.DOWN); shot("move_into") }
    /** As in Paul's sketch: only some of many files with long names go along, and the focus is on their side. */
    @Test fun copySome() { val d = File(pile.inner.root, "Pictures/Screenshots"); val l = listOf("112403" to 135L, "112351" to 219L, "112207" to 173L, "112034" to 1200L, "111956" to 240L, "111812" to 215L, "111730" to 180L).mapIndexed { i, (n, s) -> pile.file(File(d, "Screenshot_20261229-$n.png"), s * 1000, 1.0 + i) }
        open(); on { it.showFolder(d); it.open(TwoSides(it, listOf(l[0], l[2], l[3]), false)) }; on { it.top!!.focus.at = "x:3" }; shot("copy_some") }
    @Test @Config(qualifiers = PHONE) fun movePhone() { open(s = { it.copy(controller = 0) }); on { it.showFolder(downloads); it.open(TwoSides(it, listOf(song), true)) }; press(Btn.A); shot("move_phone") }
    private fun rubbish() { on { a -> a.trashNow(listOf(song)) }; pile.clock += 1000; on { a -> a.trashNow(listOf(File(downloads, "Wallpapers"))) }; pile.clock += 1000; pile.file(File(pile.inner.root, "Movies/Holiday.mkv"), 1, 1.0); on { a -> a.trashNow(listOf(File(pile.inner.root, "Movies/Holiday.mkv"))) } }
    @Test fun trash() { open(); rubbish(); on { it.open(TrashScreen(it)) }; settle(3500); shot("trash") }
    @Test @Config(qualifiers = PHONE) fun trashPhone() { open(s = { it.copy(controller = 0) }); rubbish(); on { it.open(TrashScreen(it)) }; settle(3500); shot("trash_phone") }
    @Test fun trashEmpty() { open(); on { it.open(TrashScreen(it)) }; shot("trash_empty") }
    @Test fun space() { pile.file(File(downloads, "Old emulator.apk"), 41_000_000, 20.0); open(); on { it.open(SpaceScreen(it, pile.card)) }; shot("space") }
    @Test @Config(qualifiers = PHONE) fun spacePhone() { open(s = { it.copy(controller = 0) }); on { it.open(SpaceScreen(it, pile.card)) }; shot("space_phone") }
    @Test fun results() { open(); on { it.open(ResultScreen(it, "Old installers", listOf(File(downloads, "Emulator 1.19.apk") to "Already installed"))) }; shot("results") }
    @Test fun resultsEmpty() { open(); on { it.open(ResultScreen(it, "Old installers", emptyList(), icon = FireIcons.app)) }; shot("results_empty") }
    @Test fun copyEmpty() { File(pile.inner.root, "Empty").mkdirs(); open(); on { it.showFolder(downloads); it.open(TwoSides(it, listOf(song), false)) }; press(Btn.A, Btn.DOWN, Btn.A); shot("copy_empty") }
    @Test fun searchEmpty() { open(); on { it.open(SearchScreen(it, null)) }; shot("search_empty") }
    @Test fun searchResult() { open(); on { it.open(SearchScreen(it, null)); (it.screen as SearchScreen).ask("me") }; settle(600); press(Btn.R1); shot("search_result") }
    private fun nothing(n: String, s: (Settings) -> Settings = { it }) { open(s = s); on { it.showFolder(downloads); it.touched = !it.showsHints; it.open(SearchScreen(it, downloads)); (it.screen as SearchScreen).ask("zebra") }; settle(600); shot(n) }
    @Test fun searchNothing() = nothing("search_nothing")
    @Test fun searchNothingLight() = nothing("search_nothing_light") { it.copy(theme = "Light") }
    @Test fun searchNothingAmoled() = nothing("search_nothing_amoled") { it.copy(theme = "AMOLED") }
    @Test @Config(qualifiers = SQUARE) fun searchNothing43() = nothing("search_nothing_43")
    @Test @Config(qualifiers = EVEN) fun searchNothing11() = nothing("search_nothing_11")
    @Test @Config(qualifiers = PHONE) fun searchNothingPhone() = nothing("search_nothing_phone") { it.copy(controller = 0) }
    @Test @Config(qualifiers = PHONE) fun searchNothingPhoneKeys() = nothing("search_nothing_phone_keys")
    @Test @Config(qualifiers = EVEN) fun search11() { open(); on { it.open(SearchScreen(it, null)); (it.screen as SearchScreen).ask("ma") }; settle(600); shot("search_11") }
    @Test @Config(qualifiers = PHONE) fun searchPhoneKeys() { open(); on { it.open(SearchScreen(it, null)); (it.screen as SearchScreen).ask("me") }; settle(600); shot("search_phone_keys") }
    @Test fun search() { open(); on { it.open(SearchScreen(it, null)) }; on { (it.screen as SearchScreen).ask("ma") }; settle(600); shot("search") }
    @Test @Config(qualifiers = PHONE) fun searchPhone() { open(s = { it.copy(controller = 0) }); on { it.touched = true; it.open(SearchScreen(it, null)); (it.screen as SearchScreen).ask("ha") }; settle(600); shot("search_phone") }
    @Test @Config(qualifiers = SQUARE) fun searchSquare() { open(); on { it.open(SearchScreen(it, null)); (it.screen as SearchScreen).ask("ma") }; settle(600); shot("search_43") }
}
