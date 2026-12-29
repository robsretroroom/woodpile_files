package app.hearth.woodpile.player

import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.annotation.OptIn
import androidx.core.content.ContextCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionToken
import app.hearth.woodpile.MainActivity
import com.google.common.util.concurrent.ListenableFuture
import java.io.File

/** Keeps the music going while Woodpile is not on screen, with Android's own notification and media buttons. */
@OptIn(UnstableApi::class)
class MusicService : MediaSessionService() {
    private var session: MediaSession? = null; private var own = false
    override fun onCreate() { super.onCreate(); make() }
    private fun make(items: List<MediaItem> = emptyList(), at: Int = 0, ms: Long = 0) {
        val p = Decoders.player(this, own, C.AUDIO_CONTENT_TYPE_MUSIC)
        p.addListener(object : androidx.media3.common.Player.Listener { override fun onPlayerError(e: PlaybackException) {
            if (!own && Decoders.isDecoder(e)) { own = true; val l = List(p.mediaItemCount) { p.getMediaItemAt(it) }; val i = p.currentMediaItemIndex; val t = p.currentPosition; android.os.Handler(mainLooper).post { make(l, i, t); p.release() } }
        } })
        if (items.isNotEmpty()) { p.setMediaItems(items, at, ms); p.prepare(); p.play() }
        val s = session
        if (s == null) session = MediaSession.Builder(this, p).setSessionActivity(PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)).build() else s.player = p
    }
    /** Only Woodpile itself and Android's own controls may steer the music. */
    override fun onGetSession(c: MediaSession.ControllerInfo): MediaSession? = session.takeIf { c.packageName == packageName || c.isTrusted }
    override fun onTaskRemoved(i: Intent?) { val p = session?.player; if (p == null || !p.playWhenReady || p.mediaItemCount == 0) stopSelf() }
    override fun onDestroy() { session?.run { player.release(); release() }; session = null; super.onDestroy() }
}

/** The music as the screens see it, over [MusicService]. */
@OptIn(UnstableApi::class)
class MusicPlayer(private val ctx: Context) : Player() {
    private var c: MediaController? = null; private var wait: ListenableFuture<MediaController>? = null; private val then = ArrayList<(MediaController) -> Unit>()
    private fun with(f: (MediaController) -> Unit) {
        c?.takeIf { it.isConnected }?.let { f(it); return }
        then += f; if (wait != null) return
        val w = MediaController.Builder(ctx, SessionToken(ctx, ComponentName(ctx, MusicService::class.java))).setListener(object : MediaController.Listener { override fun onDisconnected(x: MediaController) { c = null; wait = null; song = null; playing = false } }).buildAsync(); wait = w
        w.addListener({ val x = runCatching { w.get() }.getOrNull(); wait = null; if (x == null) { then.clear(); return@addListener }
            c = x; x.addListener(object : androidx.media3.common.Player.Listener { override fun onEvents(p: androidx.media3.common.Player, e: androidx.media3.common.Player.Events) = read(p); override fun onPlayerError(e: PlaybackException) { trouble = song?.name ?: "" } }); then.toList().also { then.clear() }.forEach { it(x) } }, ContextCompat.getMainExecutor(ctx))
    }
    private fun read(p: androidx.media3.common.Player) {
        song = p.currentMediaItem?.mediaId?.takeIf { it.isNotEmpty() }?.let(::File); playing = p.playWhenReady && p.playbackState != androidx.media3.common.Player.STATE_ENDED && p.playerError == null
        if (p.duration != C.TIME_UNSET) length = p.duration; at = p.currentPosition; val m = p.mediaMetadata; title = m.title?.toString(); artist = m.artist?.toString()
        val a = m.artworkData; if (a !== art) { art = a; cover = a?.let { d -> runCatching { val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }; BitmapFactory.decodeByteArray(d, 0, d.size, o); var n = 1; while (maxOf(o.outWidth, o.outHeight) / n > 1000) n *= 2; BitmapFactory.decodeByteArray(d, 0, d.size, BitmapFactory.Options().apply { inSampleSize = n }) }.getOrNull() } }
    }
    private var art: ByteArray? = null
    override fun play(songs: List<File>, first: File) { list = songs; song = first; playing = true; at = 0; length = 0; with { x -> x.setMediaItems(songs.map { f -> MediaItem.Builder().setMediaId(f.path).setUri(Uri.fromFile(f)).setRequestMetadata(MediaItem.RequestMetadata.Builder().setMediaUri(Uri.fromFile(f)).build()).setMediaMetadata(MediaMetadata.Builder().setDisplayTitle(f.nameWithoutExtension).build()).build() }, songs.indexOf(first).coerceAtLeast(0), 0); x.prepare(); x.play() } }
    override fun toggle() = with { x -> if (x.playerError != null) { x.prepare(); x.play() } else if (x.playbackState == androidx.media3.common.Player.STATE_ENDED) { x.seekTo(0, 0); x.play() } else if (x.playWhenReady) x.pause() else x.play() }
    override fun next() = with { it.seekToNextMediaItem() }
    override fun previous() = with { if (it.currentPosition > 4000) it.seekTo(0) else it.seekToPreviousMediaItem() }
    override fun seek(ms: Long) = with { it.seekTo(ms.coerceIn(0, maxOf(0, length))); at = ms }
    override fun stop() { c?.let { it.stop(); it.clearMediaItems() }; super.stop() }
    override fun gone(l: List<File>) { val x = c ?: return; for (i in x.mediaItemCount - 1 downTo 0) { val p = x.getMediaItemAt(i).mediaId; if (l.any { p == it.path || p.startsWith(it.path + "/") }) x.removeMediaItem(i) }; if (x.mediaItemCount == 0) stop() }
    override fun tick() { c?.let { if (song != null) { at = it.currentPosition; if (it.duration != C.TIME_UNSET) length = it.duration } } }
}
