package app.hearth.woodpile.files

import java.nio.file.Path

/** Names of files: what is allowed, and which one is free. */
object Names {
    /** The most bytes a name may have on Android's file systems. */
    const val MAX_BYTES = 255
    private val double = listOf(".tar.gz", ".tar.xz", ".tar.bz2", ".tar.zst", ".tar.lz4", ".tar.lzma")

    /** The ending with its dot, "" when there is none. A name that only begins with a dot has none. */
    fun ending(name: String): String {
        double.firstOrNull { name.length > it.length && name.endsWith(it, true) }?.let { return name.takeLast(it.length) }
        val dot = name.lastIndexOf('.')
        return if (dot <= 0 || dot == name.length - 1 || name.length - dot > 12 || name.substring(dot).any { it == ' ' }) "" else name.substring(dot)
    }

    fun base(name: String): String = name.removeSuffix(ending(name))

    enum class Bad { EMPTY, SIGNS, DOTS, LONG }

    /** What is wrong with a name a person typed, null when nothing is. The signs are those an SD card can't hold. */
    fun wrong(name: String): Bad? = when {
        name.isBlank() -> Bad.EMPTY
        name == "." || name == ".." || name.endsWith('.') || name.endsWith(' ') || name.startsWith(' ') -> Bad.DOTS
        name.any { it in "/\\:*?\"<>|" || it < ' ' || it == '\u007f' } -> Bad.SIGNS
        name.toByteArray().size > MAX_BYTES -> Bad.LONG
        else -> null
    }

    /** Cuts [base] so that it fits with [rest] behind it, never through the middle of a letter or emoji. */
    fun fit(base: String, rest: String): String {
        val room = MAX_BYTES - rest.toByteArray().size
        if (base.toByteArray().size <= room) return base + rest
        val b = StringBuilder(); var n = 0; var i = 0
        while (i < base.length) {
            val c = base.codePointAt(i); val s = String(Character.toChars(c)); val l = s.toByteArray().size
            if (n + l > room) break
            b.append(s); n += l; i += s.length
        }
        return b.toString().trimEnd(' ', '.', '\u200d') + rest
    }

    /** [name], or the first of "name (2)", "name (3)" that is free. */
    fun free(dir: Path, name: String, folder: Boolean, taken: (Path) -> Boolean = { false }): String {
        fun ok(n: String) = dir.resolve(n).let { !it.isThere() && !taken(it) }
        if (ok(name)) return name
        val end = if (folder) "" else ending(name)
        val whole = name.removeSuffix(end)
        val m = Regex("""^(.*) \((\d{1,4})\)$""", RegexOption.DOT_MATCHES_ALL).matchEntire(whole)
        val base = m?.groupValues?.get(1) ?: whole
        var n = (m?.groupValues?.get(2)?.toInt() ?: 1) + 1
        while (true) { val c = fit(base, " ($n)$end"); if (ok(c)) return c; n++ }
    }
}
