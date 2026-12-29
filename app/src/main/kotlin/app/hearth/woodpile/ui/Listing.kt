package app.hearth.woodpile.ui

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.hearth.woodpile.Kind
import app.hearth.woodpile.Sort
import app.hearth.woodpile.Words
import app.hearth.woodpile.files.Journal
import app.hearth.woodpile.files.Trash
import java.io.File

data class Entry(val file: File, val name: String, val folder: Boolean, val size: Long, val time: Long) {
    val kind: Kind = if (folder) Kind.FOLDER else Kind.of(name)
}

/** What is in a folder, read beside the screen and in the order that was chosen. */
@Stable
class Listing(private val app: App, val dir: File, private val always: Sort? = null) {
    var entries by mutableStateOf<List<Entry>>(emptyList()); private set
    var ready by mutableStateOf(false); private set
    /** It can't be read: the card is out, or Android says no. */
    var gone by mutableStateOf(false); private set
    /** How many things are in the folders, filled in as they are read. */
    val counts = mutableStateMapOf<String, String>()
    private var turn = 0

    val sort: Sort get() = always ?: app.s.sorts[dir.path] ?: if (isMusic) Sort.NAME else app.s.sort
    private var isMusic = false
    val files get() = entries.count { !it.folder }
    val folders get() = entries.count { it.folder }

    fun read(then: () -> Unit = {}) {
        val t = ++turn; val hidden = app.s.hidden; val first = app.s.foldersFirst; val had = ready
        app.work({
            val l = if (app.device.there(dir)) dir.listFiles() else null
            l?.filter { (hidden || !it.name.startsWith(".")) && it.name != Trash.FOLDER && !Journal.isTemp(it.name) }?.map { f -> val d = f.isDirectory; Entry(f, f.name, d, if (d) 0 else f.length(), f.lastModified()) }
        }) { l ->
            if (t != turn) return@work
            gone = l == null; if (!had) isMusic = l != null && l.count { it.kind == Kind.MUSIC }.let { n -> n > 0 && n * 2 > l.count { e -> !e.folder } }
            entries = order(l ?: emptyList(), sort, first); ready = true; then()
        }
    }
    fun resort() { entries = order(entries, sort, app.s.foldersFirst) }

    /** Asked for by the rows that are on screen. */
    fun count(e: Entry) {
        if (e.file.path in counts) return
        counts[e.file.path] = ""
        val hidden = app.s.hidden
        app.work({ e.file.list()?.filter { hidden || !it.startsWith(".") }?.let { names -> val d = if (names.size > 2000) 0 else names.count { File(e.file, it).isDirectory }; if (names.isEmpty()) "Empty" else if (d == names.size) Words.folders(d) else if (d == 0) Words.files(names.size) else "${Words.count(names.size)} things" } ?: "" }) { counts[e.file.path] = it }
    }

    companion object {
        /** By name as people sort: "2" comes before "10". */
        val byName = Comparator<String> { a, b ->
            var i = 0; var j = 0; var r = 0
            while (i < a.length && j < b.length && r == 0) {
                val c = a[i]; val d = b[j]
                if (c in '0'..'9' && d in '0'..'9') {
                    var x = i; while (x < a.length && a[x] in '0'..'9') x++; var y = j; while (y < b.length && b[y] in '0'..'9') y++
                    val m = a.substring(i, x).trimStart('0'); val n = b.substring(j, y).trimStart('0')
                    r = if (m.length != n.length) m.length - n.length else m.compareTo(n); i = x; j = y
                } else { r = c.lowercaseChar().compareTo(d.lowercaseChar()); i++; j++ }
            }
            if (r != 0) r else if (i < a.length) 1 else if (j < b.length) -1 else a.compareTo(b)
        }
        fun order(l: List<Entry>, s: Sort, foldersFirst: Boolean): List<Entry> {
            val name = compareBy(byName) { e: Entry -> e.name }
            val c: Comparator<Entry> = when (s) { Sort.NEWEST -> compareByDescending<Entry> { it.time }.then(name); Sort.OLDEST -> compareBy<Entry> { it.time }.then(name); Sort.BIGGEST -> compareByDescending<Entry> { it.size }.then(name); Sort.NAME -> name }
            return l.sortedWith(if (foldersFirst) compareByDescending<Entry> { it.folder }.then(c) else c)
        }
    }
}
