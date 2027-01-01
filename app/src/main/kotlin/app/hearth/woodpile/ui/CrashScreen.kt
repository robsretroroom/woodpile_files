package app.hearth.woodpile.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.ui.Modifier

/** After a crash, at the next start: what happened, in plain words, on a page of its own. The report goes nowhere by itself. */
@Stable
class CrashScreen(app: App, private val report: String) : Layer(app, "go") {
    override fun exists(id: String) = id == "go" || id == "copy"; override fun home() = "go"
    override val hints get() = listOf(Hint(Btn.A, "Select"), Hint(Btn.B, "Continue"))
    override fun press(id: String) { if (id == "copy") { app.device.copyText("Woodpile", report); app.say("Copied") } else back() }
    override fun back(): Boolean { app.close(this); app.tourWhenNew(); return true }
    @Composable override fun Draw() = Frame(this, header = {}) { State("Woodpile stopped", "Something went wrong the last time. Your files are safe: an unfinished copy never replaces anything.", Modifier.fillMaxSize()) { Pill(this@CrashScreen, "go", "Continue"); Pill(this@CrashScreen, "copy", "Copy details") } }
}
