package app.hearth.woodpile

import app.hearth.woodpile.ui.*
import org.junit.Test
import org.robolectric.annotation.Config
import java.io.File

/** The start, folders and their pictures. */
class ShotsFilesTest : Shots() {
    private fun home(n: String, s: (Settings) -> Settings = { it }) { open(s = s); shot(n) }
    private val downloads get() = File(pile.card.root, "Download"); private val pictures get() = File(pile.inner.root, "Pictures"); private val music get() = File(pile.inner.root, "Music")
    @Test fun home() = home("home")
    /** On 1920 x 1080 the page was a few pixels too long: with the focus on a button below the tiles it stands as before. */
    @Test @Config(qualifiers = FULL) fun homePin1080() { open(); on { it.top!!.focus.at = "addpin" }; shot("home_pin_1080") }
    @Test fun homeLight() = home("home_light") { it.copy(theme = "Light") }
    @Test fun homeAmoled() = home("home_amoled") { it.copy(theme = "AMOLED", accent = 1) }
    @Test fun homeFlare() = home("home_flare") { it.copy(accent = 11) }
    @Test @Config(qualifiers = SQUARE) fun homeSquare() = home("home_43")
    @Test @Config(qualifiers = PHONE) fun homePhone() = home("home_phone") { it.copy(controller = 0) }
    @Test @Config(qualifiers = PHONE) fun homePhoneController() = home("home_phone_controller")
    @Test fun homeOneStorage() { pile.out = true; open(s = { it.copy(lastFolder = "") }); shot("home_one_storage") }
    @Test fun homeNoAccess() { pile.files = false; open(); shot("home_no_access") }
    @Test fun homeMessage() { open(); on { it.say("Moved 3 files to SD card") }; shot("home_message") }
    @Test fun homeClosing() { open(); press(Btn.B); shot("home_closing") }
    @Test @Config(qualifiers = PHONE) fun homeClosingPhone() { open(s = { it.copy(controller = 0) }); on { it.goBack(android = true) }; shot("home_closing_phone") }
    @Test fun folder() { open(); on { it.showFolder(downloads) }; shot("folder") }
    @Test fun folderLight() { open(s = { it.copy(theme = "Light", accent = 2) }); on { it.showFolder(downloads) }; press(Btn.DOWN, Btn.DOWN, Btn.DOWN, Btn.DOWN); shot("folder_light") }
    @Test fun folderMarked() { open(); on { it.showFolder(downloads) }; press(Btn.Y, Btn.DOWN, Btn.A, Btn.DOWN, Btn.A); shot("folder_marked") }
    @Test fun folderSong() { open(); on { it.showFolder(music) }; press(Btn.DOWN, Btn.DOWN, Btn.A); shot("folder_song") }
    @Test fun folderSearchFocus() { open(); on { it.showFolder(downloads) }; press(Btn.UP); shot("folder_way") }
    @Test fun folderEmpty() { File(pile.inner.root, "Empty").mkdirs(); open(); on { it.showFolder(File(pile.inner.root, "Empty")) }; shot("folder_empty") }
    @Test fun folderGone() { open(); on { it.showFolder(downloads) }; pile.out = true; on { it.refresh() }; shot("folder_gone") }
    @Test fun pictures() { open(); on { it.showFolder(pictures) }; shot("pictures") }
    @Test @Config(qualifiers = SQUARE) fun folderSquare() { open(); on { it.showFolder(downloads) }; shot("folder_43") }
    @Test @Config(qualifiers = PHONE) fun folderPhone() { open(s = { it.copy(controller = 0) }); on { it.showFolder(downloads); it.touched = true }; shot("folder_phone") }
    @Test @Config(qualifiers = PHONE) fun folderPhoneMarked() { open(s = { it.copy(controller = 0) }); on { it.showFolder(downloads); (it.screen as FolderScreen).let { f -> f.mark(f.list.entries[1]); f.mark(f.list.entries[2]) } }; shot("folder_phone_marked") }
    @Test @Config(qualifiers = PHONE) fun folderPhoneSong() { open(s = { it.copy(controller = 0) }); on { it.showFolder(music) }; press(Btn.A); shot("folder_phone_song") }
    @Test @Config(qualifiers = PHONE) fun picturesPhone() { open(s = { it.copy(controller = 0) }); on { it.showFolder(pictures) }; shot("pictures_phone") }
    @Test @Config(qualifiers = SIDE) fun folderSide() { open(); on { it.showFolder(downloads) }; shot("folder_side") }
}
