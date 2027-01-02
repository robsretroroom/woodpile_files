package app.hearth.woodpile

import android.graphics.BitmapFactory
import androidx.compose.ui.test.onRoot
import app.hearth.woodpile.firelight.*
import app.hearth.woodpile.ui.*
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.*
import org.junit.Test
import org.robolectric.annotation.Config
import java.io.File

/** "See-through menus": which menus and windows are blurred glass and which never. And what kit alpha brought: the accents on Light and the picture of a theme beside its row. */
class ShotsGlassTest : Shots() {
    private val downloads get() = File(pile.card.root, "Download")
    // ---- menus: blurred glass over the page, here from a picture of that page without the menu ----
    private fun glass(theme: String, name: String, b: Btn, keys: Int) { open(s = { it.copy(theme = theme, seeThrough = true) }); on { it.showFolder(downloads) }; repeat(keys) { press(Btn.DOWN) }
        FireStill.test = FireTestStill(now(name)); press(b); assertTrue(app.top is Window); shot(name) }
    private fun now(name: String): android.graphics.Bitmap { settle(); val f = File("build/still/$name.png"); f.parentFile!!.mkdirs(); rule.onRoot().captureRoboImage(f.path); return BitmapFactory.decodeFile(f.path)!! }
    @Test fun startMenuOnDark() = glass("Dark", "glass_start_dark", Btn.START, 0)
    @Test fun startMenuOnLight() = glass("Light", "glass_start_light", Btn.START, 0)
    @Test fun optionsOnDark() = glass("Dark", "glass_x_dark", Btn.X, 2)
    @Test fun optionsOnLight() = glass("Light", "glass_x_light", Btn.X, 2)

    @Test fun startMenuOnAmoled() = glass("AMOLED", "glass_start_amoled", Btn.START, 0)
    @Test @Config(qualifiers = SQUARE) fun optionsOn43() = glass("Dark", "glass_x_43", Btn.X, 2)
    @Test @Config(qualifiers = EVEN) fun optionsOnSquare() = glass("Dark", "glass_x_11", Btn.X, 2)
    @Test @Config(qualifiers = PHONE) fun startMenuOnAPhone() = glass("Dark", "glass_start_phone", Btn.START, 0)
    @Test @Config(qualifiers = SIDE) fun optionsSideways() = glass("Light", "glass_x_side", Btn.X, 2)
    /** The list that opens from the Start menu has the same still, of the page without any menu. */
    private fun sortBy(theme: String, name: String) { glass(theme, name + "_menu", Btn.START, 0); press(Btn.DOWN, Btn.DOWN, Btn.A); assertTrue(app.top is Choose); shot(name) }
    @Test fun sortByOnDark() = sortBy("Dark", "glass_sort_dark")
    @Test fun sortByOnLight() = sortBy("Light", "glass_sort_light")
    @Test fun optionsOverAPicture() { val lake = File(pile.inner.root, "Pictures/Lake.png"); open(s = { it.copy(seeThrough = true) }); on { it.open(ViewerScreen(it, listOf(lake), lake)) }; FireStill.test = FireTestStill(now("viewer")); press(Btn.X); assertTrue(app.top is ItemMenu); shot("glass_x_viewer") }
    @Test fun aQuestionStaysSolid() { open(s = { it.copy(seeThrough = true) }); on { it.showFolder(downloads) }; FireStill.test = FireTestStill(now("question")); on { it.askTrash(listOf(File(downloads, "Harbor at night.png"))) }; shot("glass_question_solid") }
    /** The switch stands right below the themes. */
    private fun row(theme: String, name: String) { open(s = { it.copy(theme = theme, seeThrough = true) }); on { it.open(SettingsPage(it, 3)) }; repeat(4) { press(Btn.DOWN) }; assertEquals("through", at); shot(name) }
    @Test fun theSwitch() = row("Dark", "see_through")
    @Test fun theSwitchOnAmoled() = row("AMOLED", "see_through_amoled")
    @Test fun theSwitchWorks() { open(); on { it.open(SettingsPage(it, 3)) }; repeat(4) { press(Btn.DOWN) }; assertFalse("off at first", app.s.seeThrough); press(Btn.A); assertTrue(app.s.seeThrough); assertEquals("through", at)
        fun sub() = app.settingsPages()[3].rows[4].sub
        assertEquals("The page shows through, blurred", sub()); on { a -> a.change { it.copy(theme = "AMOLED") } }; assertEquals("AMOLED stays solid", sub()); press(Btn.A); assertFalse(app.s.seeThrough)
        // an older Hearth doesn't say: it stays free
        on { a -> a.withHearth(theme = "light"); a.change { it.copy(matchHearth = true) } }; assertFalse(app.settingsPages()[3].rows[4].locked); press(Btn.A); assertTrue(app.s.seeThrough) }

    /** While Hearth is matched its value counts, and the own one stays saved. */
    @Test fun theSwitchFollowsHearth() { open(s = { it.copy(seeThrough = true) }); on { it.withHearth(through = 0); it.open(SettingsPage(it, 3)) }; repeat(4) { press(Btn.DOWN) }; fun row() = app.settingsPages()[3].rows[4]
        val q = app.sounds as Quiet
        assertFalse("not matched: free", row().locked); assertTrue(app.seeThrough); on { a -> a.change { it.copy(matchHearth = true) } }; assertFalse("Hearth's value counts", app.seeThrough); assertTrue(row().locked); assertEquals("Off · Set in Hearth", row().value); q.played.clear(); press(Btn.A); assertTrue("A does nothing", q.played.isEmpty()); assertTrue("the own one stays", app.s.seeThrough)
        on { it.withHearth(through = 1) }; assertTrue("changed in Hearth while this is open", app.seeThrough); assertEquals("On · Set in Hearth", row().value); shot("see_through_hearth"); on { it.withHearth(theme = "amoled", through = 1) }; assertEquals("AMOLED stays solid", row().sub)
        on { a -> a.change { it.copy(seeThrough = false) }; a.withHearth(through = 1) }; assertTrue(app.seeThrough); assertTrue("the backup has the own one", "\"seeThrough\":false" in Backups.text(app.s)); assertFalse("and nothing of Hearth's", "hearthSeeThrough" in Backups.text(app.s))
        on { it.withHearth() }; assertFalse("an older Hearth doesn't say: the own one", app.seeThrough); assertFalse(row().locked); on { a -> a.withHearth(through = 1); a.change { it.copy(matchHearth = false) } }; assertFalse("no longer matched", app.seeThrough); assertFalse(row().locked)
        on { a -> a.change { it.copy(matchHearth = true) }; a.link.take(null) }; assertFalse("no Hearth any more", app.seeThrough); assertFalse(row().locked) }
    /** What Hearth's answer looks like, also from one that is older. */
    @Test fun whatHearthSays() { fun said(vararg x: Pair<String, Any>) = HearthLink.read(android.database.MatrixCursor((listOf("format", "mode", "accentName") + x.map { it.first }).toTypedArray()).apply { addRow((listOf("1", "dark", "Blue") + x.map { it.second }).toTypedArray()); moveToFirst() })!!.through
        assertEquals(-1, said()); assertEquals(0, said("seeThrough" to 0)); assertEquals(1, said("seeThrough" to 1)); assertEquals(1, said("seeThrough" to "1")); assertEquals(-1, said("seeThrough" to "x")) }

    // ---- the accent ----
    private val light = mapOf("Amber" to 0xB7803A, "Mint" to 0x57A08B, "Blue" to 0x4A78B7, "Violet" to 0x7562B7, "Pink" to 0xB75982, "Red" to 0xB74B4B, "Orange" to 0xB77335, "Yellow" to 0xAE9533, "Lime" to 0x76A03E, "Cyan" to 0x3599A6, "Grey" to 0x8F9299, "Flare" to 0xB4510A)
    private fun argb(c: androidx.compose.ui.graphics.Color) = android.graphics.Color.rgb(Math.round(c.red * 255), Math.round(c.green * 255), Math.round(c.blue * 255))
    private fun near(what: String, want: Int, c: androidx.compose.ui.graphics.Color) { val got = argb(c); for (k in listOf(16, 8, 0)) assertTrue("$what: ${"%06X".format(want and 0xFFFFFF)}, not ${"%06X".format(got and 0xFFFFFF)}", Math.abs((want shr k and 255) - (got shr k and 255)) <= 1) }
    @Test fun theAccentsOnLight() { open(s = { it.copy(theme = "Light") }); assertEquals(Accents.names.toSet(), light.keys)
        Accents.names.forEachIndexed { i, n -> on { a -> a.change { it.copy(accent = i) } }; near("$n on Light", light[n]!!, app.pal.accent); on { a -> a.change { it.copy(theme = "Dark") } }; near("$n on Dark", argb(Accents.colors[i]), app.pal.accent); on { a -> a.change { it.copy(theme = "Light") } } } }
    /** Hearth only says the name: the colour is from Woodpile's list, so it gets darker here, once. */
    @Test fun theAccentFromHearthOnLight() { open(before = { a -> a.withHearth(theme = "light", accent = "Mint"); a.change { it.copy(matchHearth = true) } }); assertEquals(FireMode.Light, app.pal.mode); near("Mint from Hearth", light["Mint"]!!, app.pal.accent)
        on { it.withHearth(theme = "dark", accent = "Mint") }; near("on Dark as it is", argb(Accents.colors[1]), app.pal.accent) }

    // ---- the picture of a theme ----
    private fun theme(i: Int, name: String) { open(); on { it.open(SettingsPage(it, 3)) }; repeat(i) { press(Btn.DOWN) }; assertEquals("theme:$i", at); shot(name) }
    @Test fun previewOfLight() = theme(0, "theme_light")
    @Test fun previewOfDark() = theme(1, "theme_dark")
    @Test fun previewOfAmoled() = theme(2, "theme_amoled")
    @Test fun previewOfTheSystem() = theme(3, "theme_system")
    @Test @Config(qualifiers = SQUARE) fun previewOnASquareScreen() = theme(0, "theme_light_43")
    @Test @Config(qualifiers = SIDE) fun previewHeldSideways() = theme(0, "theme_light_side")
    @Test fun thePreviewGoesWithTheFocus() { open(); on { it.open(SettingsPage(it, 3)) }; fun about() = rule.onAllNodes(androidx.compose.ui.test.hasText("About this setting", ignoreCase = true), useUnmergedTree = true).fetchSemanticsNodes().size
        for (i in 0..3) { assertEquals("theme:$i", at); assertEquals("a picture", 0, about()); press(Btn.DOWN) }; assertEquals("the switch", "through", at); assertEquals(1, about()); press(Btn.DOWN); assertEquals("the accent", 1, about()); press(Btn.UP, Btn.UP); assertEquals(0, about())
        on { a -> a.withHearth(); a.change { it.copy(matchHearth = true) } }; assertEquals("Hearth sets it: no picture", 1, about()) }
}

/** The settings and one page of the app on Light and on AMOLED. */
abstract class Looks(private val shape: String, private val controller: Int) : Shots() {
    private fun pic(theme: String, i: Int) { open(s = { it.copy(theme = theme, controller = controller) }); val n = if (theme == "Light") "light" else "amoled"
        if (i < 0) on { it.showFolder(File(pile.card.root, "Download")) } else on { it.open(SettingsPage(it, i)) }
        shot("look_" + (if (i < 0) "folder" else listOf("files", "player", "hearth", "look", "controls", "system")[i]) + "_$n$shape") }
    @Test fun folderLight() = pic("Light", -1)
    @Test fun folderAmoled() = pic("AMOLED", -1)
    @Test fun filesLight() = pic("Light", 0)
    @Test fun filesAmoled() = pic("AMOLED", 0)
    @Test fun playerLight() = pic("Light", 1)
    @Test fun playerAmoled() = pic("AMOLED", 1)
    @Test fun hearthLight() = pic("Light", 2)
    @Test fun hearthAmoled() = pic("AMOLED", 2)
    @Test fun lookLight() = pic("Light", 3)
    @Test fun lookAmoled() = pic("AMOLED", 3)
    @Test fun controlsLight() = pic("Light", 4)
    @Test fun controlsAmoled() = pic("AMOLED", 4)
    @Test fun systemLight() = pic("Light", 5)
    @Test fun systemAmoled() = pic("AMOLED", 5)
}
@Config(qualifiers = SQUARE) class Looks43Test : Looks("_43", 1)
@Config(qualifiers = EVEN) class Looks11Test : Looks("_11", 1)
@Config(qualifiers = PHONE) class LooksPhoneTest : Looks("_phone", 0)
