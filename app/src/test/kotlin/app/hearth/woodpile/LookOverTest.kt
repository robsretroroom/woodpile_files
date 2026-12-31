package app.hearth.woodpile

import app.hearth.woodpile.archive.Contents
import app.hearth.woodpile.archive.Item
import app.hearth.woodpile.ui.*
import org.junit.Test
import org.robolectric.annotation.Config
import java.io.File

/** Only to look at once: the changed screens of rc10 on every shape of screen, with Android's large letters. It goes out again. */
class LookOverTest : Shots() {
    private val downloads get() = File(pile.card.root, "Download")
    private val inside = Contents((1..14).map { Item(if (it == 2) "A save with a name so long that no phone could ever show the whole of it.srm" else "Save $it.srm", false, 32_000, Pile.NOW) } + Item("Boxes/a.png", false, 800_000, Pile.NOW), false, 4_100_000, 1)
    private fun look(n: String, controller: Int) { org.robolectric.RuntimeEnvironment.setFontScale(1.5f)
        val long = File(pile.inner.root, "A folder with a name so long that no phone in the world could ever show the whole of it").apply { mkdirs() }; val files = (1..100).map { pile.file(File(long, "File $it.txt"), 10, 1.0) }
        val many = (1..11).map { File(pile.inner.root, "Pinned $it").apply { mkdirs() }.path }
        open(s = { it.copy(controller = controller) }); val c = if (controller == 0) "touch" else "keys"; fun shoot(w: String) = shot("look_${n}_${c}_$w")
        shoot("a_home"); on { it.top!!.focus.at = "last"; it.press(Btn.X) }; shoot("b_home_menu"); on { it.closeAll() }
        on { it.showFolder(downloads) }; shoot("c_folder"); on { it.press("view") }; shoot("d_pictures"); on { it.press("view") }
        on { (it.screen as FolderScreen).marks += File(downloads, "Notes.txt") }; shoot("e_marked"); on { it.goHome() }
        on { it.showFolder(long) }; shoot("f_long"); on { (it.screen as FolderScreen).marks.addAll(files) }; shoot("g_long_100"); on { it.goHome() }
        on { it.open(ArchiveScreen(it, File(downloads, "Saves backup.zip"), inside)) }; shoot("h_archive"); on { val a = it.screen as ArchiveScreen; a.hold("a:0"); a.hold("a:1") }; shoot("i_archive_marked"); on { it.goHome() }
        on { it.startTour() }; for (i in 1..5) { shoot("t$i"); if (i < 5) press(Btn.A) }; press(Btn.START)
        on { a -> a.change { it.copy(pins = many) } }; on { it.startTour() }; press(Btn.A, Btn.A); shoot("t3_11_pins"); press(Btn.START) }
    private fun App.press(id: String) { (screen as FolderScreen).press(id) }
    @Test fun wide() = look("wide", 1)
    @Test fun wideTouch() = look("wide", 0)
    @Test @Config(qualifiers = SMALL) fun small() = look("small", 1)
    @Test @Config(qualifiers = SMALL) fun smallTouch() = look("small", 0)
    @Test @Config(qualifiers = SQUARE) fun s43() = look("43", 1)
    @Test @Config(qualifiers = SQUARE) fun s43Touch() = look("43", 0)
    @Test @Config(qualifiers = EVEN) fun s11() = look("11", 1)
    @Test @Config(qualifiers = EVEN) fun s11Touch() = look("11", 0)
    @Test @Config(qualifiers = PHONE) fun phone() = look("phone", 1)
    @Test @Config(qualifiers = PHONE) fun phoneTouch() = look("phone", 0)
    @Test @Config(qualifiers = SMALL_PHONE) fun phone360() = look("phone360", 1)
    @Test @Config(qualifiers = SMALL_PHONE) fun phone360Touch() = look("phone360", 0)
    @Test @Config(qualifiers = SIDE) fun side() = look("side", 1)
    @Test @Config(qualifiers = SIDE) fun sideTouch() = look("side", 0)
}
