package app.hearth.woodpile

import app.hearth.woodpile.archive.Contents
import app.hearth.woodpile.archive.Item
import app.hearth.woodpile.files.*
import app.hearth.woodpile.firelight.FireIcons
import app.hearth.woodpile.ui.*
import org.junit.Test
import org.robolectric.annotation.Config
import java.io.File

/** The same pages, menus and questions in every shape: what kit 43 changed. [controller]: the hints show. */
abstract class Shapes(private val shape: String, private val controller: Int) : Shots() {
    private val downloads get() = File(pile.card.root, "Download"); private val lake get() = File(pile.inner.root, "Pictures/Lake.png"); private val film get() = File(pile.inner.root, "Movies/Holiday.mkv"); private val zip get() = File(downloads, "Saves backup.zip")
    private val inside = Contents(listOf(Item("Super Nintendo/a.sfc", false, 3_000_000, Pile.NOW), Item("Boxes/a.png", false, 800_000, Pile.NOW), Item("Read me.txt", false, 2_100, Pile.NOW - Pile.DAY), Item("List.json", false, 14_000, Pile.NOW - 9 * Pile.DAY)), false, 4_100_000, 1)
    private fun begin(s: (Settings) -> Settings = { it }, before: (App) -> Unit = {}) = open(s = { s(it.copy(controller = controller)) }, before = before)
    private fun pic(n: String) = shot("$n$shape")
    private fun works(title: String = "Copying") = on { it.running = Running(title, 340, null).apply { seen = true; progress = Progress(153, 340, 1_800_000_000, 4_000_000_000, "Holiday.mkv") } }
    private fun setup(step: Int, n: String, s: (Settings) -> Settings = { it }, before: (App) -> Unit = {}) { begin({ s(it.copy(setupDone = false, setupStep = step, confirmLetter = "")) }, before); pic(n) }
    private fun menu(page: (App) -> Unit, id: String) { on(page); on { it.top!!.focus.at = id }; press(Btn.X) }

    @Test fun folderWhileCopying() { begin(); on { it.showFolder(downloads) }; works(); pic("folder_job") }
    @Test fun folderWhileDeleting() { begin(); on { it.showFolder(downloads) }; works("Deleting"); settle(600); pic("folder_line") }
    @Test fun marked() { begin(); on { it.showFolder(downloads) }; press(Btn.Y, Btn.DOWN, Btn.A); pic("marked") }
    @Test fun emptyFolder() { File(pile.inner.root, "Empty").mkdirs(); begin(); on { it.showFolder(File(pile.inner.root, "Empty")) }; pic("empty") }
    @Test fun goneFolder() { begin(); on { it.showFolder(downloads) }; pile.out = true; on { it.refresh() }; pic("gone") }
    @Test fun aSong() { begin(); on { it.showFolder(File(pile.inner.root, "Music")) }; press(Btn.DOWN, Btn.A); pic("song") }
    @Test fun optionsOfAFile() { begin(); menu({ it.showFolder(downloads) }, "f:2"); pic("x_file") }
    @Test fun optionsOnTheFirstScreen() { begin(); menu({ it.goHome() }, "last"); pic("x_home") }
    @Test fun optionsInAnArchive() { begin(); menu({ it.open(ArchiveScreen(it, zip, inside)) }, "a:2"); pic("x_archive") }
    @Test fun startMenu() { begin(); works(); press(Btn.START); pic("start_home") }
    /** The menu of X while a job runs: the bar stays, with the sign. */
    @Test fun optionsWhileCopying() { begin(); works(); menu({ it.showFolder(downloads) }, "f:0"); pic("x_job") }
    @Test fun share() { pile.apps = MANY.take(12).map(::taker); begin(); on { it.showFolder(downloads); it.handOver(listOf(File(downloads, "Harbor at night.png")), false) }; settle(); pic("share") }
    @Test fun openWithMany() { pile.apps = MANY.map(::taker); begin(); on { it.showFolder(downloads); it.handOver(listOf(pile.file(File(downloads, "Screenshot_2026-12-31-23-59-58_what-a-long-name-nobody-reads-it-any-more-112403.pdf"), 3_100_000, 1.0)), true) }; press(Btn.DOWN, Btn.RIGHT); pic("open_with") }
    @Test fun archive() { begin(); on { it.open(ArchiveScreen(it, zip, inside)) }; pic("inside") }
    @Test fun pictureWhileCopying() { begin(); on { it.open(ViewerScreen(it, listOf(lake), lake)) }; works(); pic("viewer_job") }
    @Test fun videoWhileCopying() { begin(); on { it.open(VideoScreen(it, film, StillVideo())) }; works(); pic("video_job") }
    @Test fun spaceWhileCopying() { begin(); on { it.open(SpaceScreen(it, pile.card)) }; works(); pic("space_job") }
    @Test fun settingsWhileCopying() { begin(); on { it.open(SettingsPage(it, 3)) }; works(); pic("settings_job") }
    @Test fun searchWhileCopying() { begin(); on { it.open(SearchScreen(it, null)) }; works(); pic("search_job") }
    @Test fun sameFileTwiceWhileCopying() { begin(); on { it.open(ResultScreen(it, "Same file twice", listOf(lake to "This device › Pictures"), icon = FireIcons.copy)) }; works(); pic("twice_job") }
    @Test fun trashMarked() { begin(); on { a -> a.trashNow(listOf("Notes.txt", "Manual G2.pdf", "Campfire.mp3").map { File(downloads, it) }) }; on { it.open(TrashScreen(it)) }; settle(3500); on { it.screen!!.hold("d:0"); it.screen!!.press("d:1") }; pic("trash_marked") }
    @Test fun trashForGood() { begin(); on { a -> a.trashNow(listOf("Notes.txt", "Manual G2.pdf").map { File(downloads, it) }) }; on { it.open(TrashScreen(it)) }; settle(3500); on { it.screen!!.hold("d:0"); it.screen!!.press("d:1") }; if (controller == 0) on { it.screen!!.press("empty") } else press(Btn.X); pic("trash_for_good") }
    @Test fun restoreQuestion() { File(pile.card.root, "Hearth/Backups/woodpile-backup-20261220-101010.json").writeText(Backups.text(Settings(accent = 3))); begin(); on { it.open(SettingsPage(it, 5)); it.backups.askRestore(it.backups.list().first()) {} }; pic("restore_question") }
    @Test fun updateWithoutAFolder() { begin(); on { it.open(SettingsPage(it, 5)); it.show(noBackup(it, Backups.Before.NONE) {}) }; pic("update_no_folder") }
    @Test fun slider() { begin(); on { it.open(SettingsPage(it, 3)); it.show(SliderWindow(it, "Sound volume", 60) {}) }; pic("value") }
    @Test fun access() { pile.notes = false; begin(); on { it.open(SettingsPage(it, 5)); it.top!!.focus.at = "notes" }; settle(); pic("access") }
    @Test fun crash() { begin(); on { it.crashed("x") }; pic("stopped") }
    @Test fun aLongMessage() { begin(); on { it.say("Screenshot_2026-12-30_the_whole_long_evening.png is in the trash for 30 days", false) }; pic("message") }
    @Test fun setupWithHearth() = setup(0, "start_hearth", before = { it.withHearth() })
    @Test fun setupAtTheEnd() { pile.files = false; pile.notes = false; pile.installs = false; setup(4, "end_tasks") }
    @Test fun setupOneTask() { pile.notes = false; setup(4, "end_task") }
    @Test fun setupLearning() { begin({ it.copy(setupDone = false, setupStep = 0, confirmLetter = "", controller = 1) }); press(Btn.A); pic("learning") }
    @Test fun searchOfAll() { begin(); on { it.open(SearchScreen(it, null)); (it.screen as SearchScreen).ask("a") }; settle(600); pic("found") }
    @Test fun tourCard() { begin(); on { it.startTour() }; press(Btn.A, Btn.A); pic("card") }
}
class ShapesWideTest : Shapes("_wide", 1)
@Config(qualifiers = SQUARE) class Shapes43Test : Shapes("_43", 1)
@Config(qualifiers = EVEN) class Shapes11Test : Shapes("_11", 1)
@Config(qualifiers = PHONE) class ShapesPhoneTest : Shapes("_phone", 0)
@Config(qualifiers = SIDE) class ShapesSideTest : Shapes("_side", 0)
