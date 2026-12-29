package app.hearth.woodpile.player

import android.graphics.Bitmap
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.File

/** What the music does, for the screens. The real one ([MusicPlayer]) drives Media3; the tests use this one as it is. */
@Stable
open class Player {
    var song by mutableStateOf<File?>(null); protected set
    var playing by mutableStateOf(false); protected set
    var at by mutableLongStateOf(0L); protected set
    var length by mutableLongStateOf(0L); protected set
    var cover by mutableStateOf<Bitmap?>(null); protected set
    var title by mutableStateOf<String?>(null); protected set
    var artist by mutableStateOf<String?>(null); protected set
    /** Set when a file can't be played. */
    var trouble by mutableStateOf<String?>(null)
    var list: List<File> = emptyList(); protected set

    open fun play(songs: List<File>, first: File) { list = songs; song = first; playing = true; at = 0; length = 192_000 }
    open fun toggle() { playing = !playing }
    open fun next() = step(1)
    open fun previous() = step(-1)
    protected fun step(d: Int) { val i = list.indexOf(song) + d; if (i in list.indices) play(list, list[i]) }
    open fun seek(ms: Long) { at = ms.coerceIn(0, length) }
    open fun stop() { song = null; playing = false }
    /** Called a few times a second while a song plays and Woodpile is on screen. */
    open fun tick() {}
    /** Files that were moved or deleted leave the list. */
    open fun gone(l: List<File>) { if (song != null && l.any { song!!.path == it.path || song!!.path.startsWith(it.path + "/") }) stop() }
}
