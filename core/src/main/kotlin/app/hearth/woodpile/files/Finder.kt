package app.hearth.woodpile.files

import java.io.File
import java.text.Normalizer

/** Looks through folders without changing anything: search, what takes up room, and files that are there twice. */
object Finder {
    const val MOST = 300

    /** Lower case and without the dots and strokes over letters: "Uber" finds "Über". */
    fun plain(s: String): String = Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").lowercase()

    /** Every file and folder under [roots], without links, the trash and Woodpile's unfinished files. Nearest first. */
    fun walk(roots: List<File>, hidden: Boolean, stop: Stopper, each: (File, Boolean) -> Boolean) {
        val todo = ArrayDeque(roots)
        while (todo.isNotEmpty()) {
            stop.check()
            val l = todo.removeFirst().listFiles() ?: continue
            for (f in l) {
                if (!hidden && f.name.startsWith(".") || f.name == Trash.FOLDER || Journal.isTemp(f.name)) continue
                val d = f.toPath().isFolder()
                if (!each(f, d)) return
                if (d) todo += f
            }
        }
    }

    /** Everything with all words of [query] in its name. */
    fun find(roots: List<File>, query: String, hidden: Boolean, stop: Stopper = Stopper()): List<File> {
        val words = plain(query).split(' ').filter { it.isNotEmpty() }; if (words.isEmpty()) return emptyList()
        val out = ArrayList<File>()
        walk(roots, hidden, stop) { f, _ -> val n = plain(f.name); if (words.all { it in n }) out += f; out.size < MOST }
        // names that begin with it come first
        return out.sortedBy { !plain(it.name).startsWith(words[0]) }
    }

    data class Found(val file: File, val size: Long)
    /** [bytes] of each kind, by the name [kind] gives it; the biggest files, and those worth a closer look. */
    class Room(val kinds: Map<String, Long>, val biggest: List<Found>, val apps: List<Found>, val same: Map<Long, List<File>>)

    fun room(root: File, stop: Stopper = Stopper(), kind: (File) -> String): Room {
        val kinds = HashMap<String, Long>(); val big = java.util.PriorityQueue<Found>(compareBy { it.size }); val apps = ArrayList<Found>(); val sizes = HashMap<Long, ArrayList<File>>()
        walk(listOf(root), true, stop) { f, d ->
            if (!d) { val n = f.length(); kinds.merge(kind(f), n, Long::plus); big += Found(f, n); if (big.size > 20) big.poll()
                if (f.name.endsWith(".apk", true)) apps += Found(f, n)
                if (n >= 100_000) sizes.getOrPut(n) { ArrayList(1) } += f }
            true
        }
        return Room(kinds, big.sortedByDescending { it.size }, apps, sizes.filterValues { it.size > 1 })
    }

    /** Files that are exactly the same, compared byte for byte in the end. The oldest of each group comes first: it stays. */
    fun twins(same: Map<Long, List<File>>, stop: Stopper = Stopper()): List<List<File>> {
        fun sum(f: File, most: Long): Long? = runCatching { val s = Sum(); val b = ByteArray(1 shl 16); var n = 0L; f.inputStream().use { i -> while (n < most) { stop.check(); val k = i.read(b); if (k < 0) break; s.add(java.nio.ByteBuffer.wrap(b, 0, k)); n += k } }; s.value }.getOrElse { if (it is Stopped) throw it; null }
        fun split(l: List<File>, by: (File) -> Long?) = l.mapNotNull { f -> by(f)?.let { it to f } }.groupBy({ it.first }, { it.second }).values.filter { it.size > 1 }
        return same.values.flatMap { l -> split(l) { sum(it, 1 shl 16) } }.flatMap { l -> split(l) { sum(it, Long.MAX_VALUE) } }.map { l -> l.sortedBy { it.lastModified() } }.sortedByDescending { it[0].length() * (it.size - 1) }
    }
}
