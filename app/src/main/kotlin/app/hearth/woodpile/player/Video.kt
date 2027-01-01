package app.hearth.woodpile.player

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import io.github.anilbeesetti.nextlib.media3ext.ffdecoder.FfmpegSubtitleExtractorsFactory
import io.github.anilbeesetti.nextlib.media3ext.ffdecoder.NextRenderersFactory
import io.github.anilbeesetti.nextlib.media3ext.ffdecoder.withFfmpegSubtitles
import java.io.File
import java.util.Locale

/** One video that is playing, for the screen. The tests use it as it is, with a still picture. */
@Stable
open class VideoEngine {
    var playing by mutableStateOf(false); protected set
    var at by mutableLongStateOf(0L); protected set
    var length by mutableLongStateOf(0L); protected set
    var ended by mutableStateOf(false); protected set
    /** The names of the sound and subtitle tracks, and which one is on: -1 is none. */
    var sounds by mutableStateOf<List<String>>(emptyList()); protected set
    var sound by mutableIntStateOf(0); protected set
    var texts by mutableStateOf<List<String>>(emptyList()); protected set
    var text by mutableIntStateOf(-1); protected set
    var speed by mutableFloatStateOf(1f); protected set
    /** Set when it can't be played, not even with the decoders Woodpile brings along. */
    var trouble by mutableStateOf<String?>(null); protected set

    open fun open(f: File, from: Long) { playing = true; at = from }
    open fun toggle() { if (ended) seek(0); playing = !playing }
    open fun pause() { playing = false }
    open fun seek(ms: Long) { at = ms.coerceIn(0, maxOf(0, length)); ended = false }
    open fun pickSound(i: Int) { sound = i }
    open fun pickText(i: Int) { text = i }
    open fun pickSpeed(x: Float) { speed = x }
    /** Called a few times a second while it is on screen. */
    open fun tick() {}
    open fun close() {}
    @Composable open fun Picture(textScale: Float, textLift: Float) {}
}

@OptIn(UnstableApi::class)
object Decoders {
    /**
     * The device's own decoders always come first: they are fast and spare the battery. FFmpeg's step in when the device has none
     * for a format, or ([own]) after the device's failed on this file.
     */
    fun renderers(ctx: Context, own: Boolean): NextRenderersFactory = NextRenderersFactory(ctx).apply {
        setExtensionRendererMode(if (own) DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER else DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON); setEnableDecoderFallback(true)
    }
    fun player(ctx: Context, own: Boolean, audio: Int): ExoPlayer {
        val data = DefaultDataSource.Factory(ctx)
        val sources = DefaultMediaSourceFactory(ctx, FfmpegSubtitleExtractorsFactory()).setDataSourceFactory(data)
        return ExoPlayer.Builder(ctx).setRenderersFactory(renderers(ctx, own)).setMediaSourceFactory(sources.withFfmpegSubtitles(data))
            .setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(audio).build(), true).setHandleAudioBecomingNoisy(true).build()
    }
    fun isDecoder(e: PlaybackException) = e.errorCode in PlaybackException.ERROR_CODE_DECODER_INIT_FAILED..PlaybackException.ERROR_CODE_DECODING_RESOURCES_RECLAIMED
}

/** Subtitles in files of their own: "film.srt" or "film.en.srt" beside "film.mkv". */
object Subtitles {
    private val kinds = mapOf("srt" to MimeTypes.APPLICATION_SUBRIP, "ass" to MimeTypes.TEXT_SSA, "ssa" to MimeTypes.TEXT_SSA, "vtt" to MimeTypes.TEXT_VTT)
    fun beside(f: File): List<Pair<File, String>> { val base = f.nameWithoutExtension
        return f.parentFile?.listFiles().orEmpty().filter { it.extension.lowercase() in kinds && (it.nameWithoutExtension.equals(base, true) || it.name.startsWith("$base.", true)) }.sortedBy { it.name }.map { it to it.nameWithoutExtension.drop(base.length).trim('.', ' ', '_', '-') } }
    fun mime(f: File) = kinds[f.extension.lowercase()]
    /** Text that is not UTF-8 is turned into it, so umlauts and other letters come out right. */
    fun text(b: ByteArray): String {
        if (b.size > 2 && b[0] == 0xFF.toByte() && b[1] == 0xFE.toByte()) return String(b, 2, b.size - 2, Charsets.UTF_16LE)
        if (b.size > 2 && b[0] == 0xFE.toByte() && b[1] == 0xFF.toByte()) return String(b, 2, b.size - 2, Charsets.UTF_16BE)
        return try { Charsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(b)).toString().removePrefix("\uFEFF") } catch (_: java.nio.charset.CharacterCodingException) {
            val s = runCatching { charset("Shift_JIS").newDecoder().decode(java.nio.ByteBuffer.wrap(b)).toString() }.getOrNull()
            // Japanese shows its own letters; everything else in the west and middle of Europe is Windows' old alphabet
            if (s != null && s.count { it in '\u3040'..'\u30ff' } > s.length / 50) s else String(b, charset("windows-1252"))
        }
    }
    fun ready(f: File, cache: File): File { if (f.length() > 16_000_000) return f; val d = File(cache, "subtitles").apply { mkdirs() }; return File(d, "${f.path.hashCode().toUInt()}.${f.extension.lowercase()}").apply { writeText(text(f.readBytes())) } }
}

/** Media3 on the device. */
@OptIn(UnstableApi::class)
class Media3Video(private val ctx: Context) : VideoEngine() {
    private var p by mutableStateOf<ExoPlayer?>(null); private var file: File? = null; private var own = false; private var start = 0L
    private var soundTracks = emptyList<Pair<Tracks.Group, Int>>(); private var textTracks = emptyList<Pair<Tracks.Group, Int>>()

    override fun open(f: File, from: Long) { file = f; own = false; start = from; trouble = null; make(from, true) }
    private fun make(from: Long, go: Boolean) {
        p?.release(); val x = Decoders.player(ctx, own, C.AUDIO_CONTENT_TYPE_MOVIE); p = x
        x.addListener(object : androidx.media3.common.Player.Listener {
            override fun onPlayerError(e: PlaybackException) {
                // the device's decoder failed: once more with Woodpile's own, from the same place
                android.util.Log.w("Woodpile", e)
                if (!own && Decoders.isDecoder(e)) { own = true; make(x.currentPosition, true) } else { playing = false; trouble = if (e.errorCode in 3000..3999) "The file is damaged, or of a kind Woodpile doesn’t know." else if (e.errorCode in 2000..2999) "The file can’t be read. Is the storage still there?" else "Neither this device nor Woodpile can play it." }
            }
            override fun onIsPlayingChanged(on: Boolean) { playing = x.playWhenReady && x.playbackState != androidx.media3.common.Player.STATE_ENDED }
            override fun onPlayWhenReadyChanged(on: Boolean, why: Int) { playing = on && x.playbackState != androidx.media3.common.Player.STATE_ENDED }
            override fun onPlaybackStateChanged(s: Int) { ended = s == androidx.media3.common.Player.STATE_ENDED; if (ended) playing = false; tick() }
            override fun onTracksChanged(t: Tracks) = read(t)
        })
        val f = file!!; val subs = Subtitles.beside(f).mapNotNull { (s, n) -> val r = runCatching { Subtitles.ready(s, ctx.cacheDir) }.getOrNull() ?: return@mapNotNull null
            MediaItem.SubtitleConfiguration.Builder(Uri.fromFile(r)).setMimeType(Subtitles.mime(s)).setLabel(n.ifEmpty { "Beside the video" }).setId("side:" + s.name).build() }
        x.setMediaItem(MediaItem.Builder().setUri(Uri.fromFile(f)).setSubtitleConfigurations(subs).build()); x.setPlaybackSpeed(speed); x.seekTo(from); x.playWhenReady = go; x.prepare()
    }
    private fun word(f: androidx.media3.common.Format, i: Int, kind: String): String { val l = f.language?.let { Locale.forLanguageTag(it).getDisplayLanguage(Locale.ENGLISH) }?.takeIf { it.isNotBlank() && it != "und" }; val n = f.label?.takeIf { it.isNotBlank() }; return if (l != null && n != null && !n.contains(l, true)) "$l, $n" else n ?: l ?: "$kind ${i + 1}" }
    private fun read(t: Tracks) {
        fun of(k: Int) = t.groups.filter { it.type == k }.flatMap { g -> (0 until g.length).filter { g.isTrackSupported(it) }.map { g to it } }
        soundTracks = of(C.TRACK_TYPE_AUDIO); textTracks = of(C.TRACK_TYPE_TEXT)
        sounds = soundTracks.mapIndexed { i, (g, k) -> word(g.getTrackFormat(k), i, "Sound") }; texts = textTracks.mapIndexed { i, (g, k) -> word(g.getTrackFormat(k), i, "Subtitles") }
        sound = soundTracks.indexOfFirst { (g, k) -> g.isTrackSelected(k) }; text = textTracks.indexOfFirst { (g, k) -> g.isTrackSelected(k) }
    }
    private fun choose(kind: Int, l: List<Pair<Tracks.Group, Int>>, i: Int) { val x = p ?: return; val b = x.trackSelectionParameters.buildUpon().clearOverridesOfType(kind).setTrackTypeDisabled(kind, i < 0); l.getOrNull(i)?.let { (g, k) -> b.setOverrideForType(TrackSelectionOverride(g.mediaTrackGroup, k)) }; x.trackSelectionParameters = b.build() }
    override fun pickSound(i: Int) { choose(C.TRACK_TYPE_AUDIO, soundTracks, i); sound = i }
    override fun pickText(i: Int) { choose(C.TRACK_TYPE_TEXT, textTracks, i); text = i }
    override fun pickSpeed(x: Float) { speed = x; p?.setPlaybackSpeed(x) }
    override fun toggle() { val x = p ?: return; if (ended) x.seekTo(0); x.playWhenReady = !playing }
    override fun pause() { p?.pause() }
    override fun seek(ms: Long) { p?.let { it.seekTo(ms.coerceIn(0, maxOf(0, length))); at = it.currentPosition } }
    override fun tick() { p?.let { at = it.currentPosition; if (it.duration != C.TIME_UNSET) length = it.duration } }
    override fun close() { p?.release(); p = null }
    @Composable override fun Picture(textScale: Float, textLift: Float) = AndroidView({ c -> PlayerView(c).apply { useController = false; resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT; setShutterBackgroundColor(android.graphics.Color.BLACK); keepScreenOn = true; isFocusable = false } }, Modifier.fillMaxSize(),
        update = { v -> v.player = p; v.keepScreenOn = playing; v.subtitleView?.setFractionalTextSize(0.0533f * textScale); v.subtitleView?.setBottomPaddingFraction(textLift) })
}
