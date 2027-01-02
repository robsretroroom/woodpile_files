package app.hearth.woodpile

import androidx.compose.ui.test.onNodeWithTag
import app.hearth.woodpile.firelight.*
import app.hearth.woodpile.ui.*
import org.junit.Assert.*
import org.junit.Test
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** "About this setting" doesn't scroll and can't have the focus: every text it can show has to fit, on the smallest screens that show it, also with Android's largest letters. The kit says which doesn't. */
class AboutTest : Shots() {
    private val json = """[{"tag_name":"v0.10.10-rc10","body":"x","prerelease":true,"assets":[{"name":"a.apk","browser_download_url":"https://x/a.apk"},{"name":"a.apk.sha256","browser_download_url":"https://x/a.apk.sha256"}]}]"""
    private fun everyTextFits(letters: Float) { RuntimeEnvironment.setFontScale(letters); val bad = LinkedHashSet<String>(); val seen = LinkedHashSet<String>()
        try { FireAboutFit.cut = { t, x -> bad += "$t: ${x.length} characters" }; open(); on { it.updates.fetch = { json } }
            fun walk(what: String) { for (k in app.settingsPages().indices) { on { it.closeAll(); it.goHome(); it.open(SettingsPage(it, k)) }; val page = app.top as SettingsPage
                rule.onNodeWithTag("about", useUnmergedTree = true).assertExists("the panel shows on this screen")
                for (r in app.settingsPages()[k].rows) { on { page.focus.at = if (r.id == "accent") "acc:2" else r.id }; settle(40); assertEquals(r.id, page.current!!.id); if (r.about.length > 140) bad += "$what, ${r.id}: ${r.about.length} characters"; seen += r.id + r.about } } }
            walk("plain"); on { it.updates.check(true) }; assertEquals("0.10.10-rc10", app.updates.state.available); walk("a new version")
            on { it.withHearth(through = 1) }; walk("Hearth is there"); on { a -> a.change { it.copy(matchHearth = true, hearthButtons = true) } }; walk("set in Hearth")
            assertTrue("${seen.size} texts", seen.size > 35); assertEquals("", bad.joinToString("\n"))
        } finally { FireAboutFit.cut = null; RuntimeEnvironment.setFontScale(1f) } }
    @Test @Config(qualifiers = SMALL) fun onTheSmallestScreen() = everyTextFits(1f)
    @Test @Config(qualifiers = SMALL) fun onTheSmallestScreenWithTheLargestLetters() = everyTextFits(2f)
    @Test @Config(qualifiers = "w800dp-h400dp-land-mdpi") fun on800x400() = everyTextFits(1f)
    @Test @Config(qualifiers = "w760dp-h400dp-land-hdpi") fun on760x400() = everyTextFits(1f)
    @Test @Config(qualifiers = "w760dp-h400dp-land-hdpi") fun on760x400WithTheLargestLetters() = everyTextFits(2f)
}
