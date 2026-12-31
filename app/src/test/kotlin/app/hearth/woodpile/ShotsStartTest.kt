package app.hearth.woodpile

import app.hearth.woodpile.ui.*
import org.junit.Test
import org.robolectric.annotation.Config
import java.io.File

/** The setup, the tour and the splash; and looking into archives. */
class ShotsStartTest : Shots() {
    private fun setup(step: Int, n: String, s: (Settings) -> Settings = { it }, before: (App) -> Unit = {}, vararg keys: Btn) { open(s = { s(it.copy(setupDone = false, setupStep = step, confirmLetter = "")) }, before = before); press(*keys); shot(n) }
    private fun bare() { pile.files = false; pile.notes = false; pile.installs = false }
    @Test fun setup1() = setup(0, "setup_1")
    @Test fun setup1Hearth() = setup(0, "setup_1_hearth", { it.copy(matchHearth = true, hearthButtons = true) }, { it.withHearth(accent = "Amber") })
    @Test fun setup1HearthOff() = setup(0, "setup_1_hearth_off", before = { it.withHearth() })
    @Test fun setupLearn() = setup(0, "setup_learn", {it}, {}, Btn.A)
    @Test fun setupLetter() { setup(0, "setup_1b", { it }, {}, Btn.A); rule.runOnUiThread { app.learning!!.invoke(true) }; shot("setup_letter") }
    @Test fun setupClosing() = setup(0, "setup_closing", { it }, {}, Btn.B)
    @Test @Config(qualifiers = PHONE) fun setupClosingPhone() = setup(0, "setup_closing_phone", { it.copy(controller = 0) }, {}, Btn.B)
    @Test fun setup2() { bare(); setup(1, "setup_2") }
    @Test fun setup2Backup() { File(pile.card.root, "Hearth/Backups/woodpile-backup-20261220-101010.json").writeText(Backups.text(Settings(accent = 3))); setup(1, "setup_2_backup") }
    @Test fun setup3() { bare(); pile.files = true; setup(2, "setup_3") }
    @Test fun setup4() = setup(3, "setup_4")
    @Test fun setup5() = setup(4, "setup_5")
    @Test fun setup5Light() = setup(4, "setup_5_light", { it.copy(theme = "Light") })
    @Test fun setup5NoFiles() { bare(); setup(4, "setup_5_no_access") }
    @Test @Config(qualifiers = PHONE) fun setupPhone1() = setup(0, "setup_1_phone", { it.copy(controller = 0) })
    @Test @Config(qualifiers = PHONE) fun setupPhone3() { bare(); setup(2, "setup_3_phone", { it.copy(controller = 0) }) }
    @Test @Config(qualifiers = PHONE) fun setupPhone4() = setup(3, "setup_4_phone", { it.copy(controller = 0) })
    @Test @Config(qualifiers = SMALL_PHONE) fun setupPhone360() { bare(); pile.files = true; setup(2, "setup_3_phone_360") }
    @Test @Config(qualifiers = SQUARE) fun setupSquare() = setup(0, "setup_1_43", before = { it.withHearth() })
    @Test @Config(qualifiers = SMALL) fun setupSmall() = setup(0, "setup_1_small", before = { it.withHearth() })
    /** Without a controller, and the step with cards on every kind of screen. */
    private fun touch(step: Int, n: String) = setup(step, n, { it.copy(controller = 0) })
    @Test fun setup1Touch() = touch(0, "setup_1_touch")
    @Test fun setup2Touch() { bare(); touch(1, "setup_2_touch") }
    @Test fun setup3Touch() { bare(); pile.files = true; touch(2, "setup_3_touch") }
    @Test fun setup4Touch() = touch(3, "setup_4_touch")
    @Test fun setup5Touch() = touch(4, "setup_5_touch")
    private fun cards(n: String, controller: Boolean) { bare(); pile.files = true; if (controller) setup(2, n) else touch(2, n + "_touch") }
    @Test @Config(qualifiers = SQUARE) fun cards43() = cards("setup_3_43", true)
    @Test @Config(qualifiers = SQUARE) fun cards43Touch() = cards("setup_3_43", false)
    @Test @Config(qualifiers = EVEN) fun cardsEven() = cards("setup_3_11", true)
    @Test @Config(qualifiers = EVEN) fun cardsEvenTouch() = cards("setup_3_11", false)
    @Test @Config(qualifiers = SIDE) fun cardsSide() = cards("setup_3_side", true)
    @Test @Config(qualifiers = SIDE) fun cardsSideTouch() = cards("setup_3_side", false)
    @Test @Config(qualifiers = PHONE) fun cardsPhone() = cards("setup_3_phone_controller", true)
    private fun tour(n: Int, name: String, s: (Settings) -> Settings = { it }) { open(s = s); on { it.startTour() }; repeat(n - 1) { press(Btn.A) }; shot(name) }
    @Test fun tour1() = tour(1, "tour_1")
    @Test fun tour2() = tour(2, "tour_2")
    @Test fun tour3() = tour(3, "tour_3")
    @Test fun tour4() = tour(4, "tour_4")
    @Test fun tour5() = tour(5, "tour_5")
    @Test @Config(qualifiers = SQUARE) fun tour1On43() = tour(1, "tour_1_43")
    @Test @Config(qualifiers = SQUARE) fun tour2On43() = tour(2, "tour_2_43")
    @Test @Config(qualifiers = EVEN) fun tour2On11() = tour(2, "tour_2_11")
    @Test @Config(qualifiers = EVEN) fun tour4On11() = tour(4, "tour_4_11")
    @Test @Config(qualifiers = EVEN) fun tour5On11() = tour(5, "tour_5_11")
    @Test @Config(qualifiers = PHONE) fun tourPhone2() = tour(2, "tour_2_phone") { it.copy(controller = 0) }
    @Test @Config(qualifiers = PHONE) fun tourPhone5() = tour(5, "tour_5_phone") { it.copy(controller = 0) }
    @Test fun splashLogs() { open(splash = 15.4f); shot("splash_logs") }
    @Test fun splashFire() { open(splash = 69f); shot("splash_fire") }
    @Test fun splashLight() { open(s = { it.copy(theme = "Light") }, splash = 69f); shot("splash_fire_light") }
}
