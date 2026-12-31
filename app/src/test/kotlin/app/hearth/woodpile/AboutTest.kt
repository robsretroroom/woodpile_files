package app.hearth.woodpile

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.Density
import app.hearth.woodpile.firelight.*
import app.hearth.woodpile.ui.*
import org.junit.Assert.*
import org.junit.Test
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** "About this setting" doesn't scroll and can't have the focus: every text it can show has to fit, on the smallest screen that shows it. */
class AboutTest : Shots() {
    private fun all(): List<Pair<String, SetRow>> { val out = ArrayList<Pair<String, SetRow>>()
        fun take(w: String) = app.settingsPages().forEach { p -> p.rows.forEach { out += "$w, ${p.name}, ${it.id}" to it } }
        take("plain"); rule.runOnUiThread { app.withHearth(); app.change { it.copy(matchHearth = true, hearthButtons = true) } }; take("with Hearth"); return out.distinctBy { it.second.id + it.second.title + it.second.about } }
    @Test @Config(qualifiers = SMALL) fun everyTextFits() {
        var rows by mutableStateOf<List<Pair<String, SetRow>>?>(null); val high = HashMap<Int, Int>()
        val m = RuntimeEnvironment.getApplication().resources.displayMetrics; val per = unit(m.widthPixels.toFloat(), m.heightPixels.toFloat(), m.density)
        app = pile.app(); app.start(); app.open(SettingsPage(app, 0))
        rule.setContent { val l = rows; if (l == null) Root(app) else CompositionLocalProvider(LocalDensity provides Density(per, 1f), LocalFireSerif provides Serif, LocalApp provides app) {
            // in a list without an end the panel is just as high as its text needs
            Column(Modifier.verticalScroll(rememberScrollState())) { l.forEachIndexed { i, (_, r) -> Box(Modifier.onSizeChanged { high[i] = it.height }) { About(r, app) } } } } }
        settle(); val room = rule.onNodeWithTag("about", useUnmergedTree = true).fetchSemanticsNode().size.height; assertTrue("the panel shows on this screen", room > 100)
        // the longest title the update row can have, too: it comes from elsewhere
        val l = all().map { (w, r) -> w to if (r.title.isEmpty()) SetRow(r.id, FireUpdate("Woodpile", "0.3.0-rc10", available = "0.10.10-rc10").title, r.about) {} else r }; assertTrue(l.size > 30)
        rule.runOnUiThread { rows = l }; settle(); assertEquals(l.size, high.size)
        val bad = l.mapIndexedNotNull { i, (w, r) -> if (r.about.length > 170) "$w: ${r.about.length} characters" else if (high[i]!! > room) "$w: ${high[i]} high, room for $room" else null }
        assertTrue(bad.joinToString("\n"), bad.isEmpty()); println("ABOUT ${l.size} texts, the highest ${high.values.max()} of $room")
    }
}
