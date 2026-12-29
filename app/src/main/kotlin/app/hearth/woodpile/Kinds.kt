package app.hearth.woodpile

import app.hearth.woodpile.archive.Archives
import app.hearth.woodpile.firelight.FireIcons
import java.io.File
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** What a file is, by its ending. */
enum class Kind(val icon: List<String>, val word: String) {
    FOLDER(FireIcons.folder, "Folder"), PICTURE(FireIcons.image, "Picture"), VIDEO(FireIcons.video, "Video"), MUSIC(FireIcons.music, "Music"),
    ARCHIVE(FireIcons.archive, "Archive"), APP(FireIcons.app, "App"), SAVE(FireIcons.save, "Save"), GAME(FireIcons.pad, "Game"), DOCUMENT(FireIcons.document, "File");

    companion object {
        private val pictures = setOf("png", "jpg", "jpeg", "webp", "gif", "bmp", "heic", "heif", "avif")
        private val videos = setOf("mp4", "mkv", "webm", "mov", "avi", "m4v", "3gp", "ts", "m2ts", "mts", "mpg", "mpeg", "ogv", "flv", "wmv")
        private val songs = setOf("mp3", "ogg", "oga", "opus", "flac", "m4a", "aac", "wav", "wma", "mka", "alac", "aiff", "ac3", "eac3", "dts", "mid", "midi")
        private val saves = setOf("srm", "sav", "state", "dsv", "eep", "fla", "mcr", "mcd", "gci", "ps2")
        private val games = setOf("sfc", "smc", "nes", "gb", "gbc", "gba", "nds", "3ds", "cia", "z64", "n64", "v64", "gcm", "rvz", "wbfs", "nsp", "xci", "nsz", "xcz", "nup", "nutshell", "iso", "chd", "cso", "pbp", "cue", "gen", "md", "sms", "gg", "pce", "ngp", "ngc", "ws", "wsc", "a26", "a78", "lnx", "vb", "gdi", "cdi", "wua", "wux")
        private val subtitles = setOf("srt", "ass", "ssa", "vtt", "sub", "sup", "idx")
        fun isSubtitle(name: String) = end(name) in subtitles
        private fun end(name: String) = name.substringAfterLast('.', "").lowercase()
        fun of(name: String): Kind = end(name).let { e -> when {
            e in pictures -> PICTURE; e in videos -> VIDEO; e in songs -> MUSIC; e == "apk" -> APP; e in saves -> SAVE
            e == "zip" && name.contains("save", true) -> SAVE; e in games -> GAME; Archives.isArchive(name) -> ARCHIVE; else -> DOCUMENT
        } }
        fun of(f: File): Kind = if (f.isDirectory) FOLDER else of(f.name)
        /** "Picture, PNG" */
        fun words(name: String): String = of(name).let { k -> val e = end(name).uppercase(); if (e.isEmpty()) k.word else "${k.word}, $e" }
        fun mime(name: String): String = when (end(name)) {
            "mkv" -> "video/x-matroska"; "flac" -> "audio/flac"; "opus", "ogg", "oga" -> "audio/ogg"; "7z" -> "application/x-7z-compressed"; "rar" -> "application/vnd.rar"; "apk" -> "application/vnd.android.package-archive"
            else -> android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(end(name)) ?: "*/*"
        }
    }
}

/** Sizes and times in words. */
object Words {
    /** A name that is too long, cut in the middle: "Screenshot_…-112403.png". Its ending always stays, and no sign is cut in two. [fits] says whether there is room for it. */
    fun short(name: String, fits: (String) -> Boolean): String {
        if (fits(name)) return name
        val end = app.hearth.woodpile.files.Names.ending(name).length; val signs = java.text.BreakIterator.getCharacterInstance().apply { setText(name) }
        fun cut(k: Int): String { val tail = maxOf((k + 1) / 2, minOf(end + 3, k - 1)); var h = k - tail; var t = name.length - tail; if (!signs.isBoundary(h)) h = signs.preceding(h); if (!signs.isBoundary(t)) t = signs.following(t); return name.substring(0, h) + "…" + name.substring(t) }
        var low = 2; var high = name.length - 1
        if (high <= low) return name
        while (low < high) { val k = (low + high + 1) / 2; if (fits(cut(k))) low = k else high = k - 1 }
        return cut(low)
    }
    /** "3.1 MB", counted in thousands as Android does. */
    fun size(b: Long): String {
        if (b < 1000) return "$b B"
        var v = b / 1000.0; var u = 0; val names = listOf("KB", "MB", "GB", "TB")
        while (v >= 999.5 && u < names.lastIndex) { v /= 1000; u++ }
        return (if (v < 9.95 && u > 0) String.format(Locale.ROOT, "%.1f", v).removeSuffix(".0") else Math.round(v).toString()) + " " + names[u]
    }
    fun files(n: Int) = if (n == 1) "1 file" else "${count(n)} files"
    fun folders(n: Int) = if (n == 1) "1 folder" else "${count(n)} folders"
    fun count(n: Int): String = String.format(Locale.US, "%,d", n)

    private fun day(t: Long) = Calendar.getInstance().apply { timeInMillis = t; set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }.timeInMillis
    fun daysAgo(t: Long, now: Long): Int = Math.round((day(now) - day(t)) / 86_400_000.0).toInt()
    private fun year(t: Long) = Calendar.getInstance().apply { timeInMillis = t }.get(Calendar.YEAR)
    fun clock(t: Long, h24: Boolean): String = java.text.SimpleDateFormat(if (h24) "HH:mm" else "h:mm a", Locale.US).format(Date(t))
    private fun fmt(p: String, t: Long) = java.text.SimpleDateFormat(p, Locale.US).format(Date(t))
    /** "Today, 14:02", "Yesterday", "12 Dec", "12 Dec 2025". */
    fun date(t: Long, now: Long, h24: Boolean): String = when (daysAgo(t, now)) { 0 -> "Today, " + clock(t, h24); 1 -> "Yesterday"; else -> if (year(t) == year(now)) fmt("d MMM", t) else fmt("d MMM yyyy", t) }
    /** The heading of a day. */
    fun day(t: Long, now: Long): String = when (daysAgo(t, now)) { 0 -> "Today"; 1 -> "Yesterday"; else -> if (year(t) == year(now)) fmt("d MMMM", t) else fmt("d MMMM yyyy", t) }
    fun moment(t: Long, h24: Boolean): String = fmt("d MMM", t) + ", " + clock(t, h24)
    fun long(ms: Long): String { val s = ms / 1000; return if (s >= 3600) String.format(Locale.ROOT, "%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60) else String.format(Locale.ROOT, "%d:%02d", s / 60, s % 60) }
}
