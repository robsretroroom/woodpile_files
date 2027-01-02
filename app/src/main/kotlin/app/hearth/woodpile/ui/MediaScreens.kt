package app.hearth.woodpile.ui

import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hearth.woodpile.Kind
import app.hearth.woodpile.Words
import app.hearth.woodpile.firelight.*
import app.hearth.woodpile.player.VideoEngine
import coil.compose.AsyncImage
import coil.request.ImageRequest
import java.io.File

/** Over a picture or a video everything is drawn as on Dark, whatever the theme: it stands on the picture, not on the app. */
private val App.overPal get() = if (pal.isDark) pal else firePal(FireMode.Dark, Accents.colors[accent])
private val topShade = Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.75f), Color.Transparent)); private val lowShade = Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f)))

/** A line with a round knob that shows and sets a position. With the focus ([lit]) the knob itself gets larger and cream, with the accent's edge and the glow: no frame round the line. */
@Composable
fun Position(app: App, pal: FirePal, share: Float, m: Modifier, lit: Boolean = false, seek: (Float) -> Unit) {
    var drag by remember { mutableStateOf<Float?>(null) }
    BoxWithConstraints(m.height(28.dp).pointerInput(Unit) { detectTapGestures { app.touch { seek((it.x / size.width).coerceIn(0f, 1f)) } } }
        .pointerInput(Unit) { detectHorizontalDragGestures(onDragEnd = { drag?.let(seek); drag = null }, onDragCancel = { drag = null }) { c, _ -> drag = (c.position.x / size.width).coerceIn(0f, 1f) } }, contentAlignment = Alignment.CenterStart) {
        val x = (drag ?: share).coerceIn(0f, 1f); FireBarTrack(x, pal, pal.text.copy(alpha = 0.28f), height = 5.dp)
        val knob = if (lit) 26.dp else 18.dp // it grows round its middle
        Box(Modifier.offset(x = (maxWidth - 18.dp) * x + 9.dp - knob / 2).size(knob).fireFocus(lit, FireFocusKind.Grow, knob / 2, pal, false).background(if (lit) pal.focusFill else pal.text, CircleShape).border(2.dp, pal.accent, CircleShape))
    }
}

// ---- pictures ----

@Stable
class ViewerScreen(app: App, start: List<File>, first: File) : Layer(app, "pic") {
    private var list by mutableStateOf(start); var i by mutableIntStateOf(start.indexOf(first).coerceAtLeast(0)); private set
    private val now get() = list.getOrNull(i)
    var bars by mutableStateOf(true); private set; private var zoom by mutableFloatStateOf(1f); private var pan by mutableStateOf(Offset.Zero); private var box = androidx.compose.ui.unit.IntSize.Zero
    override val bare = true
    override fun exists(id: String) = id == "pic"; override fun home() = "pic"
    override val hints get() = listOfNotNull(if (list.size > 1) Hint(Btn.L1, "Previous, next", Btn.R1) else null, if (zoom > 1f) Hint(Btn.L2, "Zoom", Btn.R2) else Hint(Btn.R2, "Closer"), Hint(Btn.A, if (zoom > 1f) "Whole picture" else "Zoom"), Hint(Btn.X, "Options"), Hint(Btn.Y, "Hide all"), Hint(Btn.B, "Back"))
    override fun press(id: String) { if (!bars) bars = true else if (zoom > 1f) reset() else to(2.5f) }
    private fun reset() { zoom = 1f; pan = Offset.Zero }
    private fun to(z: Float) { zoom = z.coerceIn(1f, 8f); keep() }
    private fun keep() { val x = box.width * (zoom - 1) / 2; val y = box.height * (zoom - 1) / 2; pan = Offset(pan.x.coerceIn(-x, x), pan.y.coerceIn(-y, y)) }
    fun turn(d: Int): Boolean { val n = i + d; if (n !in list.indices) return false; i = n; reset(); return true }
    override fun move(dir: Btn): Boolean { settle(); if (zoom > 1f) { val s = box.width * 0.18f; val was = pan; pan += when (dir) { Btn.LEFT -> Offset(s, 0f); Btn.RIGHT -> Offset(-s, 0f); Btn.UP -> Offset(0f, s); else -> Offset(0f, -s) }; keep(); return pan != was }; return when (dir) { Btn.LEFT -> turn(-1); Btn.RIGHT -> turn(1); else -> false } }
    override fun button(b: Btn): Boolean { when (b) { Btn.L1 -> return turn(-1); Btn.R1 -> return turn(1); Btn.L2 -> { if (zoom <= 1f) return false; to(zoom / 1.5f) }; Btn.R2 -> to(zoom * 1.5f); Btn.Y -> bars = !bars; Btn.X -> now?.let { app.show(OptionsMenu(app, listOf(it), null)) } ?: return false; else -> return false }; return true }
    override fun back(): Boolean { if (!bars) { bars = true; return true }; val f = now; app.close(this); (app.screen as? FolderScreen)?.let { s -> f?.let { x -> s.list.entries.indexOfFirst { it.file == x }.takeIf { it >= 0 }?.let { s.focus.at = s.rows.id(it) } } }; return true }
    @Composable override fun Draw() { val pal = app.overPal; val ctx = LocalContext.current
        LaunchedEffect(app.changes) { app.work({ list.filter { it.exists() } }) { l -> if (l.size != list.size) { val f = now; val k = l.indexOf(f); list = l; i = if (k >= 0) k else i.coerceIn(0, maxOf(0, l.lastIndex)); reset(); if (l.isEmpty()) app.close(this@ViewerScreen) } } }
        Box(Modifier.fillMaxSize().background(Color.Black).onSizeChanged { box = it }.pointerInput(Unit) { detectTapGestures(onDoubleTap = { app.touch { if (zoom > 1f) reset() else to(2.5f) } }, onTap = { app.touch { bars = !bars } }) }
            .pointerInput(Unit) { var dx = 0f; awaitPointerEventScopeLoop({ dx = 0f }, { p, z -> if (zoom > 1f || z != 1f) { zoom = (zoom * z).coerceIn(1f, 8f); pan += p; keep() } else dx += p.x }, { if (zoom <= 1f && kotlin.math.abs(dx) > size.width * 0.12f) app.touch { turn(if (dx < 0) 1 else -1) }; dx = 0f }) }) {
            val f = now; if (f != null) AsyncImage(ImageRequest.Builder(ctx).data(f).size(4096).memoryCacheKey("big" + f.path).build(), f.name, Modifier.fillMaxSize().graphicsLayer { scaleX = zoom; scaleY = zoom; translationX = pan.x; translationY = pan.y }, contentScale = ContentScale.Fit)
            if (bars && f != null) {
                Box(Modifier.fillMaxWidth().height(110.dp).background(topShade)); Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(if (app.showsHints) 170.dp else 110.dp).background(lowShade))
                Column(Modifier.fillMaxSize().then(if (app.upright) Modifier else Modifier.fireClearOfCamera())) { Strip(pal)
                    FireHeader(side = app.side, right = { if (!app.showsHints || app.touched) FireIconButton(FireIcons.more, "Options", pal, false, onTap = { app.touch { button(Btn.X) } }); Clock(pal) }) { FireScreenTitle(f.name, pal, Modifier.weight(1f, false), sub = "${i + 1} of ${if (list.size == 1) "1 picture" else "${Words.count(list.size)} pictures"}", onBack = { app.touch { app.sounds.back(); app.goBack() } }, animate = app.animate, fileName = true) }
                    OverSign(this@ViewerScreen, pal); Spacer(Modifier.weight(1f))
                    if (list.size > 1) { val r = if (app.narrow) 2 else 3; Row(Modifier.align(Alignment.CenterHorizontally).padding(bottom = 10.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) { for (k in i - r..i + r) { val g = list.getOrNull(k); if (g == null) Spacer(Modifier.size(if (app.narrow) 48.dp else 66.dp, 44.dp)) else FirePictureTile(pal, k == i && app.top === this@ViewerScreen, false, Modifier.size(if (k == i) (if (app.narrow) 70.dp else 88.dp) else if (app.narrow) 48.dp else 66.dp, if (k == i) 58.dp else 44.dp).pointerInput(g) { detectTapGestures { app.touch { turn(k - i) } } }, radius = if (k == i) 14.dp else 10.dp, animate = app.animate) { Thumb(Entry(g, g.name, false, 0, 0), 200) } } } }
                    if (app.showsHints) HintBar(this@ViewerScreen, hintsOf(this@ViewerScreen), pal, page = false)
                }
            }
        }
    }
}
/** Dragging with one finger and zooming with two, with a word at the beginning and at the end. */
private suspend fun androidx.compose.ui.input.pointer.PointerInputScope.awaitPointerEventScopeLoop(begin: () -> Unit, moved: (Offset, Float) -> Unit, end: () -> Unit) = kotlinx.coroutines.coroutineScope {
    awaitPointerEventScope { while (true) { val d = awaitPointerEvent(); if (d.changes.none { it.pressed }) continue; begin(); var go = false; var sum = Offset.Zero
        while (true) { val e = awaitPointerEvent(); val p = e.calculatePanCompat(); val z = e.calculateZoomCompat(); sum += p; if (!go && (sum.getDistance() > viewConfiguration.touchSlop || z != 1f)) go = true; if (go) { moved(p, z); e.changes.forEach { it.consume() } }; if (e.changes.none { it.pressed }) break }
        if (go) end() } } }
private fun androidx.compose.ui.input.pointer.PointerEvent.calculatePanCompat(): Offset { val l = changes.filter { it.pressed && it.previousPressed }; if (l.isEmpty()) return Offset.Zero; return Offset(l.sumOf { (it.position.x - it.previousPosition.x).toDouble() }.toFloat() / l.size, l.sumOf { (it.position.y - it.previousPosition.y).toDouble() }.toFloat() / l.size) }
private fun androidx.compose.ui.input.pointer.PointerEvent.calculateZoomCompat(): Float { val l = changes.filter { it.pressed && it.previousPressed }; if (l.size < 2) return 1f; val a = (l[0].position - l[1].position).getDistance(); val b = (l[0].previousPosition - l[1].previousPosition).getDistance(); return if (b > 0f && a > 0f) a / b else 1f }

// ---- video ----

@Stable
class VideoScreen(app: App, val file: File, val engine: VideoEngine = app.newVideo()) : Layer(app, "play") {
    var bars by mutableStateOf(true); private set; private var used by mutableIntStateOf(0); private val from = if (app.s.resume) app.s.places[file.path] ?: 0L else 0L
    private val music = app.player.playing.also { if (it) app.player.toggle() }
    init { engine.open(file, from) }
    override val bare get() = !bars && engine.trouble == null
    override fun exists(id: String) = if (engine.trouble != null) id == "other" || id == "close" else id == "play" || id == "at" || id == "speed" || id == "text" || id == "sound" && engine.sounds.size > 1 || id == "back"
    override fun goesBack(id: String) = id == "back" || id == "close"
    override fun home() = if (engine.trouble != null) "close" else "play"
    override val hints get() = if (engine.trouble != null) listOf(Hint(Btn.A, "Select"), Hint(Btn.B, "Back")) else listOf(Hint(Btn.A, if (focus.at == "play" || focus.at == "at") (if (engine.playing) "Pause" else "Play") else "Select"), Hint(Btn.L1, "10 seconds", Btn.R1), Hint(Btn.L2, "1 minute", Btn.R2), Hint(Btn.Y, "Hide all"), Hint(Btn.B, "Back"))
    private fun wake(): Boolean { used++; val was = bars; bars = true; return was }
    override fun press(id: String) { if (!wake()) { if (focus.at == "play" || focus.at == "at") engine.toggle(); return }; when (id) {
        "play", "at" -> engine.toggle(); "back", "close" -> { app.sounds.back(); app.goBack() }; "other" -> app.handOver(listOf(file), true, "No other app plays this") { app.close(this); leave() }
        "speed" -> { val l = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f); app.show(Choose(app, "Speed", l.map(::times), l.indexOf(engine.speed)) { engine.pickSpeed(l[it]) }) }
        "sound" -> app.show(Choose(app, "Sound", engine.sounds, engine.sound) { engine.pickSound(it) })
        "text" -> if (engine.texts.isEmpty()) app.say("This video has no subtitles", null) else app.show(Choose(app, "Subtitles", listOf("Off") + engine.texts, engine.text + 1) { engine.pickText(it - 1) }) } }
    private fun times(x: Float) = (if (x == x.toInt().toFloat()) x.toInt().toString() else x.toString()) + "×"
    private fun jump(ms: Long) { wake(); engine.seek(engine.at + ms) }
    override fun move(dir: Btn): Boolean { settle(); if (engine.trouble == null) { if (!bars) { if (dir == Btn.LEFT || dir == Btn.RIGHT) { jump(if (dir == Btn.LEFT) -10_000 else 10_000); return true }; wake(); return true }; wake(); if (focus.at == "at" && (dir == Btn.LEFT || dir == Btn.RIGHT)) { jump(if (dir == Btn.LEFT) -10_000 else 10_000); return true }
            // on the line left and right wind, so down leads back to the button; from the first word above, left does
            if (focus.at == "at" && dir == Btn.DOWN || focus.at == "text" && dir == Btn.LEFT) { focus.at = "play"; return true }
            // up goes to the words first, and from there to the arrow
            if (dir == Btn.UP && (focus.at == "play" || focus.at == "at")) focus.near(dir) { it != "back" && exists(it) }?.let { focus.at = it; return true } }; return super.move(dir) }
    override fun button(b: Btn): Boolean { if (engine.trouble != null) return false; when (b) { Btn.L1 -> jump(-10_000); Btn.R1 -> jump(10_000); Btn.L2 -> jump(-60_000); Btn.R2 -> jump(60_000); Btn.Y -> { used++; bars = !bars }; Btn.START -> engine.toggle(); else -> return false }; return true }
    /** Where it was stopped is kept, unless it was nearly over. */
    fun keepPlace() { val l = engine.length; val a = engine.at; if (l <= 0) return; app.change { s -> val m = LinkedHashMap(s.places); m.remove(file.path); if (l > 60_000 && a > 15_000 && a < l - maxOf(30_000, l / 40)) m[file.path] = a; while (m.size > 200) m.remove(m.keys.first()); s.copy(places = m) } }
    private fun leave() { keepPlace(); engine.close(); if (music) app.player.toggle() }
    override fun back(): Boolean { app.close(this); leave(); return true }
    @Composable override fun Draw() { val pal = app.overPal
        LaunchedEffect(engine) { while (true) { engine.tick(); if (engine.trouble != null) settle(); kotlinx.coroutines.delay(250) } }
        LaunchedEffect(used, engine.playing, bars, app.top) { if (bars && engine.playing && app.animate && app.top === this@VideoScreen && focus.at in setOf("play", "at")) { kotlinx.coroutines.delay(4000); bars = false } }
        Box(Modifier.fillMaxSize().background(Color.Black).pointerInput(Unit) { detectTapGestures(onTap = { app.touch { used++; bars = !bars } }, onDoubleTap = { app.touch { jump(if (it.x < size.width / 2) -10_000 else 10_000) } }) }) {
            engine.Picture(app.s.subtitleSize / 100f, if (bars) 0.34f else 0.07f); val t = engine.trouble
            if (t != null) FireBackdrop(pal) { Column(Modifier.fillMaxSize()) { Box(Modifier.weight(1f).fillMaxWidth()) { FireStateScreen("This video can’t be played", t, pal, Modifier.fillMaxSize(), mark = { FireDimIcon(FireIcons.video, pal) }) { FireButton("Open with another app", pal, lit("other"), Modifier.item(this@VideoScreen, "other")); FireButton("Back", pal, lit("close"), Modifier.item(this@VideoScreen, "close")) }; CornerSign(this@VideoScreen, here = !app.showsHints) }
                // this page has no strip, so its bar shows the sign held upright too
                if (app.showsHints) HintBar(this@VideoScreen, hintsOf(this@VideoScreen), pal, strip = false) } }
            else if (bars) { Box(Modifier.fillMaxWidth().height(110.dp).background(topShade)); Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(if (app.showsHints) 220.dp else 170.dp).background(lowShade))
                Column(Modifier.fillMaxSize().then(if (app.upright) Modifier else Modifier.fireClearOfCamera())) { Strip(pal)
                    FireHeader(side = app.side, right = { Clock(pal) }) { FireScreenTitle(file.name, pal, Modifier.weight(1f, false), sub = if (from > 0) "Goes on where you stopped" else null, onBack = { app.touch { app.sounds.back(); app.goBack() } }, backFocused = lit("back"), backModifier = Modifier.item(this@VideoScreen, "back", "Back"), animate = app.animate, fileName = true) }
                    OverSign(this@VideoScreen, pal); Spacer(Modifier.weight(1f)); // where the words with the language don't all fit, as on a phone and a square screen, the short ones stand there; the window behind the button shows the language
                    fun words(short: Boolean) = listOfNotNull("text" to if (short) "Subtitles" else if (engine.text < 0) "Subtitles off" else "Subtitles: ${engine.texts.getOrNull(engine.text)}", if (engine.sounds.size > 1) "sound" to (if (short) "Sound" else "Sound: ${engine.sounds.getOrNull(engine.sound) ?: "off"}") else null, "speed" to "Speed ${times(engine.speed)}")
                    val measure = rememberTextMeasurer(); val look = fireText(FireType.BUTTON, Color.Unspecified, FontWeight.SemiBold)
                    val pills: @Composable (Modifier) -> Unit = { m -> BoxWithConstraints(m) { val room = constraints.maxWidth; val d = LocalDensity.current; val long = words(false)
                        val fits = with(d) { long.sumOf { (_, w) -> measure.measure(w, look, softWrap = false, maxLines = 1).size.width + 1 + 44.dp.roundToPx() } + 10.dp.roundToPx() * (long.size - 1) } <= room
                        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp, Alignment.End)) { (if (fits) long else words(true)).forEach { (id, w) -> FireButton(w, pal, lit(id), Modifier.item(this@VideoScreen, id, w), animate = app.animate) } } } }
                    pills(Modifier.fillMaxWidth().padding(horizontal = app.side).padding(bottom = 10.dp))
                    Row(Modifier.fillMaxWidth().padding(horizontal = app.side).padding(bottom = 4.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) { PlayKey(app, pal, engine.playing, lit("play"), 46.dp, Modifier.item(this@VideoScreen, "play", if (engine.playing) "Pause" else "Play")); Seek(pal, Modifier.weight(1f)) }
                    if (app.showsHints) HintBar(this@VideoScreen, hintsOf(this@VideoScreen), pal, page = false) else Spacer(Modifier.height(20.dp))
                } }
        } }
    @Composable private fun Seek(pal: FirePal, m: Modifier) = Row(m, Arrangement.spacedBy(12.dp), Alignment.CenterVertically) { Txt(Words.long(engine.at), FireType.SMALL, pal.text); Position(app, pal, if (engine.length > 0) engine.at.toFloat() / engine.length else 0f, Modifier.weight(1f).item(this@VideoScreen, "at", "Position"), lit("at")) { engine.seek((it * engine.length).toLong()); used++ }; Txt(Words.long(engine.length), FireType.SMALL, pal.text) }
}
@Composable
fun PlayKey(app: App, pal: FirePal, playing: Boolean, lit: Boolean, size: androidx.compose.ui.unit.Dp, m: Modifier) = Box(m.fireFocus(lit, FireFocusKind.Grow, size / 2, pal, app.animate).size(size).clip(CircleShape).fireFocusFill(lit, pal, CircleShape, app.animate, Modifier.background(pal.accent, CircleShape)), contentAlignment = Alignment.Center) { FireIcon(if (playing) FireIcons.pause else FireIcons.play, fireInk(lit, pal.onFocus, pal.onAccent, app.animate), size = size * 0.42f, stroke = 2.4f) }

// ---- music ----

/** Left and right wind the song by 10 seconds. */
fun app.hearth.woodpile.player.Player.wind(dir: Btn): Boolean { if (dir != Btn.LEFT && dir != Btn.RIGHT) return false; seek((at + if (dir == Btn.LEFT) -10_000 else 10_000).coerceIn(0, maxOf(0, length))); return true }

private fun App.songTitle() = player.title?.takeIf { it.isNotBlank() } ?: player.song?.nameWithoutExtension.orEmpty()
/** The song beside the list. */
@Composable
fun SongPanel(l: Layer) { val app = l.app; val pal = app.pal; val p = app.player; val c = p.cover
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxWidth().aspectRatio(1.62f).clip(RoundedCornerShape(FireSpec.CARD_RADIUS)).then(if (c == null) Modifier.card(app, FireSpec.CARD_RADIUS) else Modifier), contentAlignment = Alignment.Center) { if (c != null) Image(remember(c) { c.asImageBitmap() }, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) else FireIcon(FireIcons.music, pal.sub, size = 56.dp, stroke = 1.4f) }
        Column(Modifier.padding(start = 4.dp, top = 10.dp)) { Title(app.songTitle(), FireType.CARD_TITLE_NARROW); Txt(p.artist?.takeIf { it.isNotBlank() } ?: if (app.s.background) "Keeps playing when you leave" else "Stops when you leave", FireType.SMALL, pal.sub) }
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) { Txt(Words.long(p.at), FireType.SMALL); Position(app, pal, if (p.length > 0) p.at.toFloat() / p.length else 0f, Modifier.weight(1f).item(l, "song.at", "Position"), l.lit("song.at")) { p.seek((it * p.length).toLong()) }; Txt(Words.long(p.length), FireType.SMALL) }
        Row(Modifier.align(Alignment.CenterHorizontally).padding(top = 4.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) { Round(l, "song.prev", FireIcons.previous, "Previous song"); PlayKey(app, pal, p.playing, l.lit("song.play"), 50.dp, Modifier.item(l, "song.play", if (p.playing) "Pause" else "Play")); Round(l, "song.next", FireIcons.next, "Next song") }
    } }
/** The song on a phone, above the bar. */
@Composable
fun SongStrip(l: Layer) { val app = l.app; val p = app.player; Column(Modifier.padding(top = 8.dp).fillMaxWidth().card(app, FireSpec.CARD_RADIUS).padding(horizontal = 16.dp, vertical = 8.dp)) { Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) { Column(Modifier.weight(1f)) { Title(app.songTitle(), FireType.CARD_TITLE_NARROW); Txt("${Words.long(p.at)} of ${Words.long(p.length)}", FireType.SMALL, app.pal.sub) }; Round(l, "song.prev", FireIcons.previous, "Previous song"); PlayKey(app, app.pal, p.playing, l.lit("song.play"), 44.dp, Modifier.item(l, "song.play", if (p.playing) "Pause" else "Play")); Round(l, "song.next", FireIcons.next, "Next song") }
    Position(app, app.pal, if (p.length > 0) p.at.toFloat() / p.length else 0f, Modifier.fillMaxWidth().item(l, "song.at", "Position"), l.lit("song.at")) { p.seek((it * p.length).toLong()) } } }
