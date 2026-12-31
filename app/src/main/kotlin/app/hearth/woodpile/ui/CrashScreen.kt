package app.hearth.woodpile.ui

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.hearth.woodpile.firelight.*

/** After a crash, at the next start: what happened, in plain words. The report goes nowhere by itself. */
class CrashScreen(app: App, private val report: String) : Window(app, "go") {
    override fun exists(id: String) = id == "go" || id == "copy"; override fun home() = "go"
    override fun press(id: String) { if (id == "copy") { app.device.copyText("Woodpile", report); app.say("Copied") } else app.close(this) }
    @Composable override fun Draw() = Card("Woodpile stopped", "Something went wrong the last time. Your files are safe: an unfinished copy never replaces anything.") { Pill(this@CrashScreen, "copy", "Copy details", style = FireButtonStyle.Quiet); Pill(this@CrashScreen, "go", "Continue", style = FireButtonStyle.Accent) }
}
