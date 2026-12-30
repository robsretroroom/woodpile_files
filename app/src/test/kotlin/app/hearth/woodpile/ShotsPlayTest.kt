package app.hearth.woodpile

import app.hearth.woodpile.ui.*
import org.junit.Test
import org.robolectric.annotation.Config
import java.io.File

/** Pictures, videos, and all pages of the settings. */
class ShotsPlayTest : Shots() {
    private val pictures get() = File(pile.inner.root, "Pictures").listFiles()!!.sortedBy { it.name }; private val film get() = File(pile.inner.root, "Movies/Holiday.mkv")
    @Test fun viewer() { open(); on { it.open(ViewerScreen(it, pictures, pictures[4])) }; shot("viewer") }
    @Test fun viewerPlain() { open(); on { it.open(ViewerScreen(it, pictures, pictures[4])) }; press(Btn.Y); shot("viewer_plain") }
    @Test @Config(qualifiers = PHONE) fun viewerPhone() { open(s = { it.copy(controller = 0) }); on { it.touched = true; it.open(ViewerScreen(it, pictures, pictures[2])) }; shot("viewer_phone") }
    @Test fun video() { open(); on { it.open(VideoScreen(it, film, StillVideo())) }; shot("video") }
    @Test fun videoLight() { open(s = { it.copy(theme = "Light") }); on { it.open(VideoScreen(it, film, StillVideo())) }; press(Btn.RIGHT); shot("video_light") }
    @Test @Config(qualifiers = SIDE) fun videoSide() { open(s = { it.copy(controller = 0) }); on { it.open(VideoScreen(it, film, StillVideo())) }; shot("video_side") }
    @Test @Config(qualifiers = PHONE) fun videoPhone() { open(s = { it.copy(controller = 0) }); on { it.open(VideoScreen(it, film, StillVideo())) }; shot("video_phone") }
    @Test fun videoTrouble() { open(); on { it.open(VideoScreen(it, film, StillVideo(true))) }; shot("video_trouble") }
    @Test fun videoSubtitles() { open(); on { it.open(VideoScreen(it, film, StillVideo())) }; on { it.screen!!.press("text") }; shot("video_subtitles") }

    @Test fun settings() { open(); on { it.open(SettingsHome(it)) }; shot("settings") }
    @Test fun settingsLight() { open(s = { it.copy(theme = "Light") }); on { it.open(SettingsHome(it)) }; press(Btn.RIGHT); shot("settings_light") }
    @Test @Config(qualifiers = PHONE) fun settingsPhone() { open(s = { it.copy(controller = 0) }); on { it.open(SettingsHome(it)) }; shot("settings_phone") }
    private fun page(i: Int, n: String, before: (App) -> Unit = {}, vararg keys: Btn) { open(before = before); on { it.open(SettingsPage(it, i)) }; press(*keys); shot(n) }
    @Test fun pageFiles() = page(0, "settings_files")
    @Test fun pagePlayer() = page(1, "settings_player")
    @Test fun pageHearth() = page(2, "settings_hearth", { it.withHearth() })
    @Test fun pageHearthNone() = page(2, "settings_hearth_none")
    @Test fun pageLook() = page(3, "settings_look", {}, *Array(4) { Btn.DOWN }, Btn.RIGHT)
    @Test fun pageLookSet() = page(3, "settings_look_hearth", { it.withHearth(); it.change { s -> s.copy(matchHearth = true, hearthButtons = true) } })
    private fun hearthSets(a: App) { a.withHearth(); a.change { s -> s.copy(matchHearth = true, hearthButtons = true) } }
    @Test fun pageLookSetColour() = page(3, "settings_look_hearth_colour", ::hearthSets, *Array(4) { Btn.DOWN }, Btn.RIGHT)
    @Test fun pageLookEnd() = page(3, "settings_look_end", {}, *Array(12) { Btn.DOWN })
    @Test fun pageControlsSet() = page(4, "settings_controls_hearth", ::hearthSets, Btn.DOWN)
    @Test fun pageControls() = page(4, "settings_controls")
    @Test fun pageSystem() = page(5, "settings_system")
    @Test fun pageSystemEnd() = page(5, "settings_system_end", {}, *Array(16) { Btn.DOWN })
    @Test @Config(qualifiers = PHONE) fun pagePhone() { open(s = { it.copy(controller = 0) }); on { it.open(SettingsPage(it, 3)) }; shot("settings_look_phone") }
    @Test @Config(qualifiers = SQUARE) fun pageSquare() { open(); on { it.open(SettingsPage(it, 5)) }; shot("settings_system_43") }
    @Test fun slider() { open(); on { it.show(SliderWindow(it, "Sound volume", 60) {}) }; shot("slider") }
    @Test fun about() { open(); on { it.open(SettingsPage(it, 5)) }; on { it.show(AboutWindow(it)) }; shot("about") }
    @Test @Config(qualifiers = PHONE) fun aboutPhone() { open(s = { it.copy(controller = 0) }); on { it.open(SettingsPage(it, 5)) }; on { it.show(AboutWindow(it)) }; shot("about_phone") }
    private val long get() = pile.picture(File(pile.inner.root, "Pictures/Screenshot_2026-12-30_the_whole_long_evening_at_the_lantern_waterfall-112403.png"), 3, 1_000_000, 0.01)
    @Test fun viewerLong() { val f = long; open(); on { it.open(ViewerScreen(it, listOf(f), f)) }; shot("viewer_long") }
    @Test @Config(qualifiers = PHONE) fun videoPhoneLong() { val f = pile.file(File(pile.inner.root, "Movies/The_long_way_home_from_the_summer_holidays_2026.mkv"), 5000, 1.0); open(s = { it.copy(controller = 0) }); on { it.open(VideoScreen(it, f, StillVideo())) }; shot("video_phone_long") }
    @Test fun licences() { open(); on { it.open(LicencesScreen(it, it.licences())) }; press(Btn.DOWN, Btn.DOWN, Btn.DOWN, Btn.DOWN); shot("licences") }
    @Test @Config(qualifiers = PHONE) fun licencesPhone() { open(); on { it.open(LicencesScreen(it, it.licences())) }; press(Btn.A); shot("licences_phone") }
    @Test @Config(qualifiers = SQUARE) fun licencesSquare() { open(); on { it.open(LicencesScreen(it, it.licences())) }; press(Btn.DOWN); shot("licences_43") }
    @Test fun updateNoBackup() { open(); on { it.open(SettingsPage(it, 5)); it.show(noBackup(it, Backups.Before.OUT) {}) }; shot("update_no_backup") }
    private val json = """[{"tag_name":"v0.3.1","body":"**Small things.** Make a backup first.\n\n- Copies are faster.\n- The trash shows the way back.\n- Two small fixes.","assets":[{"name":"Woodpile-0.3.1.apk","browser_download_url":"https://x/a.apk"},{"name":"Woodpile-0.3.1.apk.sha256","browser_download_url":"https://x/a.apk.sha256"}]}]"""
    @Test fun update() { open(); on { it.updates.fetch = { json }; it.open(SettingsPage(it, 5)); it.updates.check(true) }; shot("update") }
    @Test fun updateLater() { open(); on { it.updates.fetch = { json }; it.open(SettingsPage(it, 5)); it.updates.check(true) }; press(Btn.B); shot("update_row") }
    @Test fun changes() { open(); on { it.show(ChangesWindow(it, it.changesText()!!)) }; shot("changes") }
    @Test fun crash() { open(); on { it.show(CrashScreen(it, "x")) }; shot("crash") }
}
