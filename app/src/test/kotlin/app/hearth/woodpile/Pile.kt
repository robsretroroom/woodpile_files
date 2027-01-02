package app.hearth.woodpile

import android.graphics.Bitmap
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.graphics.asImageBitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import app.hearth.woodpile.files.Volume
import app.hearth.woodpile.player.Player
import app.hearth.woodpile.player.VideoEngine
import app.hearth.woodpile.ui.App
import app.hearth.woodpile.ui.HearthLink
import app.hearth.woodpile.ui.Sounds
import app.hearth.woodpile.ui.firstPins
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import java.io.File
import java.io.RandomAccessFile
import java.nio.file.Files
import java.util.TimeZone

/** A device that isn't there: two storages in a temporary folder, with the files of the canvas, on 29 December 2026 at 16:48. */
class Pile(cards: Boolean = true) : Device {
    init { TimeZone.setDefault(TimeZone.getTimeZone("UTC")) }
    companion object { const val NOW = 1798562880000L; const val DAY = 86_400_000L }
    val top: File = Files.createTempDirectory("pile").toFile()
    val inner = Volume("primary", "This device", File(top, "device").apply { mkdirs() }, false)
    val card = Volume("ABCD-1234", "SD card", File(top, "card").apply { mkdirs() }, true)
    var out = !cards; var files = true; var notes = true; var installs = true; var hearth = false
    val asked = ArrayList<String>()
    override fun volumes() = if (out) listOf(inner) else listOf(inner, card)
    override fun total(v: Volume) = if (v === inner) 128_000_000_000L else 512_000_000_000L
    override fun free(v: Volume) = if (v === inner) 41_000_000_000L else 212_000_000_000L
    override fun there(f: File) = !(out && f.path.startsWith(card.root.path))
    var clock = NOW
    override fun now() = clock
    override fun battery() = 82
    override fun hasFiles() = files; override fun askFiles() { asked += "files" }
    override fun hasNotifications() = notes; override fun askNotifications() { asked += "notes" }
    override fun hasInstall() = installs; override fun askInstall() { asked += "install" }
    /** The other apps that take files, and those of them that are gone by the time they are opened. */
    var apps = listOf("Gallery", "Notes", "Reader").map(::taker); val gone = HashSet<String>()
    override fun takers(l: List<File>, open: Boolean) = apps
    override fun hand(l: List<File>, open: Boolean, to: Taker): Boolean { if (to.id in gone) return false; asked += (if (open) "open ${l[0].name}" else "share ${l.size}") + " with ${to.name}"; return true }
    override fun openWith(f: File): Boolean { asked += "open ${f.name}"; return true }
    override fun share(l: List<File>): Boolean { asked += "share ${l.size}"; return true }
    override fun install(f: File): Boolean { asked += "install ${f.name}"; return true }
    override fun installed(apk: File) = apk.name.startsWith("Old")
    override fun leave() { asked += "leave" }
    override fun hearthInstalled() = hearth
    override fun copyText(label: String, text: String) { asked += "copy" }
    override fun asset(name: String): String? { val n = name.removePrefix("licences/"); val root = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "NOTICE.md").exists() }; return listOf(File(root, n), File(root, "licences/$n")).firstOrNull { it.isFile }?.readText() }

    fun file(path: File, size: Long, daysAgo: Double): File { path.parentFile!!.mkdirs(); if (!path.exists()) path.createNewFile(); if (size > path.length()) RandomAccessFile(path, "rw").use { it.setLength(size) }; path.setLastModified(NOW - (daysAgo * DAY).toLong()); return path }
    /** A real picture: hills under a sky, each with colours of its own. */
    fun picture(path: File, seed: Int, size: Long, daysAgo: Double, w: Int = 320, h: Int = 200): File { path.parentFile!!.mkdirs()
        path.outputStream().use { scene(seed, w, h).compress(Bitmap.CompressFormat.PNG, 90, it) }; return file(path, size, daysAgo) }

    fun fill(): Pile {
        val d = File(card.root, "Download"); val names = listOf("Harbor at night.png" to 3_100_000L, "Super Metroid.zip" to 2_100_000L, "Manual G2.pdf" to 4_600_000L)
        picture(File(d, names[0].first), 1, names[0].second, 0.11); file(File(d, names[1].first), names[1].second, 0.2); file(File(d, names[2].first), names[2].second, 0.31)
        file(File(d, "Emulator 1.19.apk"), 38_000_000, 1.1); file(File(d, "Speedrun.mp4"), 184_000_000, 1.3); file(File(d, "Campfire.mp3"), 7_400_000, 1.4)
        File(d, "Wallpapers").mkdirs(); for (i in 1..12) file(File(d, "Wallpapers/w$i.png"), 900_000, 4.0); File(d, "Wallpapers").setLastModified(NOW - 4 * DAY)
        file(File(d, "Saves backup.zip"), 12_000_000, 5.0); file(File(d, "Notes.txt"), 2_300, 6.0); for (i in 1..15) file(File(d, "Page ${"%02d".format(i)}.pdf"), 400_000L + i * 31_000, 8.0 + i); d.setLastModified(NOW - DAY / 9)
        val p = File(inner.root, "Pictures"); val shots = listOf("Lake", "Dunes", "Harbor", "Forest", "Old town", "Night train", "Field", "Bay", "Storm", "Ridge", "Snow", "Lighthouse")
        shots.forEachIndexed { i, n -> picture(File(p, "$n.png"), i, 1_400_000L + i * 210_000, if (i < 5) 0.05 * (i + 1) else if (i < 9) 1.0 + i * 0.03 else 2.2 + i * 0.01) }
        val m = File(inner.root, "Movies"); file(File(m, "Speedrun.mp4"), 184_000_000, 2.0); file(File(m, "Holiday.mkv"), 1_900_000_000, 40.0)
        val s = File(inner.root, "Music"); listOf("Campfire", "First light", "Kindling", "Long road", "Morning rain", "Old radio", "Quiet water", "Red barn").forEachIndexed { i, n -> file(File(s, "${"%02d".format(i + 1)} $n.mp3"), 5_200_000L + i * 640_000, 60.0) }
        file(File(inner.root, "Download/Invoice.pdf"), 220_000, 3.0)
        val h = File(card.root, "Hearth"); file(File(h, "suite.json"), 0, 90.0).writeText("{ \"format\": 1 }"); listOf("snes", "n64", "psx").forEach { file(File(h, "Roms/$it/Game.sfc"), 1_000_000, 90.0) }
        file(File(h, "Saves/snes/Super Metroid.srm"), 8_192, 0.4); File(h, "Backups").mkdirs(); File(h, "Shared").mkdirs()
        return this
    }
    fun app(io: CoroutineDispatcher = Dispatchers.Unconfined, video: () -> VideoEngine = { StillVideo() }, s: (Settings) -> Settings = { it }): App {
        val dir = File(top, "own").apply { mkdirs() }; val store = Store(dir)
        store.save(s(Settings(setupDone = true, tourDone = true, animations = false, controller = 1, weeklyBackup = false, autoUpdate = false, lastSweep = NOW, lastFolder = File(card.root, "Download").path)))
        return App(this, store, dir, File(top, "cache").apply { mkdirs() }, Player(), video, io, sounds = Quiet())
    }
    fun gone() { top.deleteRecursively() }
}
/** An app with a coloured icon of its own. */
fun taker(name: String) = Taker("x/$name", name) { px -> Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888).also { b -> val c = Canvas(b); val p = Paint(Paint.ANTI_ALIAS_FLAG); p.color = android.graphics.Color.HSVToColor(floatArrayOf((name.hashCode() and 0xFFFF) % 360f, 0.65f, 0.75f)); c.drawCircle(px / 2f, px / 2f, px / 2f, p); p.color = -1; c.drawCircle(px / 2f, px / 2f, px / 5f, p) } }
/** Hearth answers, with its look and its buttons. [through]: its "See-through menus", -1 for an older one that doesn't say. */
fun App.withHearth(theme: String = "dark", accent: String = "Blue", confirm: String = "right", letter: String = "A", through: Int = -1) = link.take(HearthLink.Said(theme, accent, confirm, letter, 40, "", through))
/** No sound in the tests, but what would have played is counted. */
class Quiet : Sounds() { val played = ArrayList<String>(); override fun out(x: app.hearth.woodpile.firelight.FireSound) { played += x.name } }

fun scene(seed: Int, w: Int, h: Int): Bitmap {
    val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); val c = Canvas(b); val p = Paint(Paint.ANTI_ALIAS_FLAG)
    val skies = listOf(0xFF22324A to 0xFFC97B4A, 0xFF3A2438 to 0xFFE0925A, 0xFF16283A to 0xFF5D8AA0, 0xFF2D4A3A to 0xFFB9C98A, 0xFF4A2F22 to 0xFFE8B870, 0xFF1A1A2E to 0xFF6A5A9A); val (a, z) = skies[seed % skies.size]
    p.shader = LinearGradient(0f, 0f, 0f, h.toFloat(), a.toInt(), z.toInt(), Shader.TileMode.CLAMP); c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p); p.shader = null
    p.color = 0xFFFFE2B0.toInt(); c.drawCircle(w * (0.2f + 0.13f * (seed % 5)), h * 0.32f, h * 0.09f, p)
    for (k in 0..2) { p.color = android.graphics.Color.rgb(50 - k * 14 + seed * 3 % 20, 44 - k * 12, 40 - k * 10); val path = android.graphics.Path().apply { moveTo(0f, h.toFloat()); var x = 0; while (x <= w) { lineTo(x.toFloat(), h * (0.58f + k * 0.13f) + kotlin.math.sin((x * (0.012 + k * 0.006)) + seed + k * 2).toFloat() * h * 0.07f); x += 8 }; lineTo(w.toFloat(), h.toFloat()); close() }; c.drawPath(path, p) }
    return b
}
/** A video that stands still. */
class StillVideo(private val broken: Boolean = false) : VideoEngine() {
    override fun open(f: File, from: Long) { playing = true; at = 754_000; length = 2_530_000; sounds = listOf("Japanese", "English"); texts = listOf("English", "German"); text = 0; if (broken) trouble = "Neither this device nor Woodpile can play it." }
    @androidx.compose.runtime.Composable override fun Picture(textScale: Float, textLift: Float) { val b = androidx.compose.runtime.remember { scene(2, 960, 540).asImageBitmap() }
        androidx.compose.foundation.Image(b, null, androidx.compose.ui.Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Fit) }
}
