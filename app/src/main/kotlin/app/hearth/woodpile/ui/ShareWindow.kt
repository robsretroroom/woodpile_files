package app.hearth.woodpile.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import app.hearth.woodpile.Kind
import app.hearth.woodpile.Settings
import app.hearth.woodpile.Taker
import app.hearth.woodpile.Words
import app.hearth.woodpile.firelight.*
import kotlinx.coroutines.withContext
import java.io.File

/** What is handed over, as the window says it: the name of the one file, or how many, and below it what they are and their size. */
class Handed(val files: List<File>) {
    private val kinds = files.map { Kind.of(it.name) }.distinct(); private val size = Words.size(files.sumOf { it.length() })
    val name = files.singleOrNull()?.name ?: Words.files(files.size)
    val detail = if (files.size == 1) "${Kind.words(name)} · $size" else if (kinds.size > 2 || Kind.DOCUMENT in kinds) size else kinds.map(::many).let { l -> (l.take(1) + l.drop(1).map { it.lowercase() }).joinToString(", ") } + " · $size"
    val icon = (kinds.singleOrNull() ?: Kind.DOCUMENT).icon
    /** A picture or a video shows itself. */
    val picture = files.singleOrNull()?.takeIf { kinds[0] == Kind.PICTURE || kinds[0] == Kind.VIDEO }?.let { Entry(it, it.name, false, it.length(), it.lastModified()) }
    private fun many(k: Kind) = if (k == Kind.MUSIC) k.word else k.word + "s"
}

/** "Share", or "Open with" for one file ([open]): looks for the apps, and shows them in a window. [none] is said when there is none. [then]: another app was chosen and has opened. */
fun App.handOver(l: List<File>, open: Boolean, none: String = if (open) "No app opens this kind of file" else "No app takes this", then: () -> Unit = {}) {
    if (looksForApps || l.isEmpty() || top is ShareWindow) return
    looksForApps = true; val was = screen; val last = s.takes(l, open)
    work({ Handed(l) to device.takers(l, open).sortedWith(compareBy<Taker> { it.id != last }.thenBy { it.name.lowercase() }) }) { (what, apps) -> looksForApps = false
        if (screen === was) { if (apps.isEmpty()) say(none, null) else show(ShareWindow(this, what, open, apps, none, then)) } }
}
/** The app that was used last for the same. */
private fun Settings.takes(l: List<File>, open: Boolean) = if (open) lastOpen[Kind.mime(l[0].name)] else lastShare

/** The window of "Share" and "Open with", in place of Android's popup, in which a controller can't choose anything. Its tiles are "s:0", "s:1" and so on; the last one opens that popup. */
class ShareWindow(app: App, private val what: Handed, private val open: Boolean, private val apps: List<Taker>, private val none: String, private val then: () -> Unit) : Window(app, "s:0") {
    private val icons = mutableStateMapOf<String, Pair<ImageBitmap, Boolean>>()
    /** How many stand in a row, as they are drawn. */
    var columns = 5; private set
    private val names = apps.map { it.name } + FireShareWords.ANDROID
    private fun at(id: String) = id.drop(2).toIntOrNull() ?: -1
    override fun exists(id: String) = id.startsWith("s:") && at(id) in names.indices
    override fun home() = "s:0"
    override fun move(dir: Btn): Boolean { settle(); val i = at(focus.at); val c = columns; val last = names.lastIndex
        val n = when (dir) { Btn.LEFT -> if (i % c == 0) return false else i - 1; Btn.RIGHT -> if (i % c == c - 1 || i == last) return false else i + 1; Btn.UP -> if (i < c) return false else i - c; else -> if (i / c == last / c) return false else minOf(i + c, last) }
        focus.at = "s:$n"; return true }
    override fun press(id: String) { app.close(this); val l = what.files; val a = apps.getOrNull(at(id))
        if (a == null) { if (!(if (open) app.device.openWith(l[0]) else app.device.share(l))) app.say(none, null); return }
        if (!app.device.hand(l, open, a)) { app.say("${inWords(a.name)} didn’t open", false); return }
        app.change { if (open) it.copy(lastOpen = it.lastOpen + (Kind.mime(l[0].name) to a.id)) else it.copy(lastShare = a.id) }; then() }
    @Composable override fun Draw() { columns = rememberFireShareColumns(names); val px = with(LocalDensity.current) { FireShareSpec.ICON.roundToPx() }
        LaunchedEffect(Unit) { apps.forEach { a -> withContext(app.io) { a.icon(px)?.let { b -> b.asImageBitmap() to fireLightOutline(b) } }?.let { icons[a.id] = it } } }
        val tiles = apps.map { a -> val i = icons[a.id]; FireShareApp(a.name, i?.first, i?.second == true) } + FireShareApp(FireShareWords.ANDROID, lines = FireIcons.more)
        // a high window ends below the time
        Box(Modifier.fillMaxSize().padding(top = if (app.upright) 0.dp else FireSpec.HEADER, bottom = 8.dp), contentAlignment = Alignment.Center) {
            FireShareCard(if (open) FireShareWords.OPEN_WITH else FireShareWords.SHARE, what.name, what.detail, app.pal, tiles, if (app.top === this@ShareWindow) at(focus.at) else -1, columns, icon = what.icon, picture = what.picture?.let { e -> { Thumb(e, 160) } },
                glass = true, overContent = app.overVideo, animate = app.animate, tileModifier = { i -> Modifier.item(this@ShareWindow, "s:$i") }) } }
}
