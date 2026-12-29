package app.hearth.woodpile

import android.app.Application
import app.hearth.woodpile.player.Media3Video
import app.hearth.woodpile.player.MusicPlayer
import app.hearth.woodpile.ui.App
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.ImageDecoderDecoder
import coil.decode.VideoFrameDecoder
import java.io.File

class WoodpileApp : Application(), ImageLoaderFactory {
    companion object { var app: App? = null; private set }
    lateinit var device: AndroidDevice; private set
    /** Made with the first window: it stays while Woodpile runs, also when Android makes the window anew. */
    fun app(): App = app ?: App(device, Store(filesDir), filesDir, cacheDir, MusicPlayer(this), { Media3Video(this) }).also { app = it }
    override fun onCreate() { super.onCreate(); Crash.watch(this); device = AndroidDevice(this) }
    /** Moving pictures move, and videos show one of their frames. */
    override fun newImageLoader() = ImageLoader.Builder(this).components { add(ImageDecoderDecoder.Factory()); add(VideoFrameDecoder.Factory()) }.crossfade(false).build()
}

/** Keeps the report of a crash for the next start. Nothing is ever sent by itself. */
object Crash {
    private fun file(app: Application) = File(app.filesDir, "crash.txt")
    fun watch(app: Application) {
        val was = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            runCatching { file(app).writeText("Woodpile ${BuildConfig.VERSION_NAME}, Android ${android.os.Build.VERSION.RELEASE}, ${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}\n\n" + android.util.Log.getStackTraceString(e)) }
            was?.uncaughtException(t, e)
        }
    }
    /** The report, once. */
    fun take(app: Application): String? = file(app).takeIf { it.isFile }?.let { f -> runCatching { f.readText() }.getOrNull().also { f.delete() } }
}
