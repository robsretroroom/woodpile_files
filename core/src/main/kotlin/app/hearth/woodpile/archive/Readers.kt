package app.hearth.woodpile.archive

import app.hearth.woodpile.files.FileTrouble
import app.hearth.woodpile.files.Why
import me.zhanghai.android.libarchive.Archive
import me.zhanghai.android.libarchive.ArchiveEntry
import me.zhanghai.android.libarchive.ArchiveException
import org.apache.commons.compress.archivers.sevenz.SevenZArchiveEntry
import org.apache.commons.compress.archivers.sevenz.SevenZFile
import org.apache.commons.compress.utils.MultiReadOnlySeekableByteChannel
import java.io.Closeable
import java.io.File
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.nio.channels.SeekableByteChannel
import java.nio.charset.Charset
import java.nio.file.StandardOpenOption
import java.util.zip.CRC32

/** One thing as the archive names it. [size] is null when the archive doesn't say. */
class RawEntry(val path: String, val folder: Boolean, val size: Long?, val time: Long?, val locked: Boolean, val link: Boolean, val same: String?)

/** Walks through an archive from its first thing to its last. */
interface Reader : Closeable {
    fun next(): RawEntry?
    /** The next bytes of the thing [next] gave last, -1 at its end. */
    fun read(b: ByteBuffer): Int
}

/** libarchive: everything but 7z and RAR with a password. */
internal class LibReader(files: List<File>, password: String?, stream: InputStream? = null, private val checks: RarUnlock.Checks? = null, /** It had a password that can't be checked, so what looks damaged is most likely a wrong one. */ private val opened: Boolean = false,
    /** Not an archive but a single packed file, such as "notes.txt.gz": the name it gets. */ private val single: String? = null) : Reader {
    private val a = Archive.readNew()
    private val input = stream
    private var open = true
    private var sum: CRC32? = null; private var name = ""; private var entries = 0
    private var locked = false

    init {
        try {
            Archive.setCharset(a, "UTF-8".toByteArray())
            Archive.readSupportFilterAll(a); if (single == null) Archive.readSupportFormatAll(a) else { Archive.readSupportFormatRaw(a); Archive.readSupportFormatEmpty(a) }
            if (password != null) Archive.readAddPassphrase(a, password.toByteArray())
            if (stream == null) Archive.readOpenFileNames(a, files.map { it.path.toByteArray() }.toTypedArray(), 1 shl 18)
            else {
                val b = ByteBuffer.allocateDirect(1 shl 18); val h = ByteArray(1 shl 18)
                Archive.readSetCallbackData(a, null)
                Archive.readSetReadCallback<Any?>(a) { _, _ ->
                    val n = try { stream.read(h) } catch (e: java.io.IOException) { trouble = e; throw ArchiveException(Archive.ERRNO_FATAL, e.message, e) }
                    if (n < 0) null else { b.clear(); b.put(h, 0, n); b.flip(); b }
                }
                Archive.readOpen1(a)
            }
        } catch (e: Exception) { close(); throw said(e) }
    }

    private var trouble: Throwable? = null

    /** libarchive's words for what went wrong. */
    private fun said(e: Exception): Exception {
        generateSequence<Throwable>(trouble ?: e) { it.cause }.firstOrNull { it is FileTrouble }?.let { return it as FileTrouble }
        if (e is java.util.zip.ZipException || e is java.io.EOFException) return FileTrouble(Why.DAMAGED, e.message ?: "", e)
        if (e !is ArchiveException) return e
        val m = (e.message ?: "").lowercase()
        val why = when {
            "passphrase" in m -> Why.PASSWORD
            "encrypt" in m || "locked" in m -> Why.LOCKED_KIND
            "unavailable" in m || "unsupported" in m || "not supported" in m -> Why.KIND
            "truncated" in m && ("volume" in m || "multi" in m) || "file parts split" in m || "subsequent volume" in m -> Why.PART
            else -> if (locked || opened) Why.PASSWORD else Why.DAMAGED
        }
        return FileTrouble(why, e.message ?: "", e)
    }

    override fun next(): RawEntry? {
        try {
            val e = Archive.readNextHeader(a)
            if (e == 0L) {
                // to the very end, where gzip keeps its checksum
                if (input != null) { val h = ByteArray(1 shl 16); try { while (input.read(h) >= 0) Unit } catch (x: java.io.IOException) { trouble = x; throw x } }
                return null
            }
            entries++
            val p = single ?: text(ArchiveEntry.pathnameUtf8(e), ArchiveEntry.pathname(e)) ?: throw FileTrouble(Why.DAMAGED, "")
            val t = ArchiveEntry.filetype(e); name = p; locked = ArchiveEntry.isDataEncrypted(e)
            sum = if (checks?.knows(entries - 1) == true) CRC32() else null
            val folder = t == ArchiveEntry.AE_IFDIR || p.endsWith('/')
            return RawEntry(p, folder, if (ArchiveEntry.sizeIsSet(e)) ArchiveEntry.size(e) else null, if (ArchiveEntry.mtimeIsSet(e)) ArchiveEntry.mtime(e) * 1000 else null, locked,
                t == ArchiveEntry.AE_IFLNK || (t != 0 && t != ArchiveEntry.AE_IFREG && !folder), if (ArchiveEntry.hardlinkIsSet(e)) text(ArchiveEntry.hardlinkUtf8(e), ArchiveEntry.hardlink(e)) else null)
        } catch (e: Exception) { throw said(e) }
    }

    override fun read(b: ByteBuffer): Int = try {
        val at = b.position(); Archive.readData(a, b); val n = b.position() - at
        val s = sum
        if (n > 0) s?.update(b.duplicate().apply { position(at); limit(at + n) })
        else if (s != null && !checks!!.right(entries - 1, s.value)) throw FileTrouble(if (opened || locked) Why.PASSWORD else Why.DAMAGED, name)
        if (n == 0) -1 else n
    } catch (e: Exception) { throw said(e) }

    override fun close() { if (open) { open = false; runCatching { Archive.readFree(a) }; runCatching { input?.close() } } }

    companion object {
        /** Names are UTF-8, or, in old zip files that don't say, what fits them: Shift JIS for Japanese, else the old DOS letters. */
        fun text(utf8: String?, raw: ByteArray?): String? {
            // the bytes first: Java's own way into C writes emoji differently and breaks them
            if (raw == null) return utf8
            fun strict(c: String) = runCatching { Charset.forName(c).newDecoder().decode(ByteBuffer.wrap(raw)).toString() }.getOrNull()
            strict("UTF-8")?.let { return it }
            if (utf8 != null) return utf8
            strict("Shift_JIS")?.let { s -> if (s.any { it in '\u3040'..'\u30ff' || it in '\u4e00'..'\u9fff' } && s.none { it in '\uff61'..'\uff9f' }) return s }
            return strict("IBM437") ?: String(raw, Charsets.ISO_8859_1)
        }
    }
}

/** 7z archives with a password, with Apache Commons Compress. */
internal class SevenReader(files: List<File>, private val password: String?) : Reader {
    private val channel: SeekableByteChannel = if (files.size == 1) FileChannel.open(files[0].toPath(), StandardOpenOption.READ) else MultiReadOnlySeekableByteChannel.forFiles(*files.toTypedArray())
    private val z: SevenZFile = try { SevenZFile.builder().setSeekableByteChannel(channel).setPassword(password?.toCharArray()).get() } catch (e: Exception) { channel.close(); throw said(e, true) }
    private var e: SevenZArchiveEntry? = null
    private val buf = ByteArray(1 shl 16)

    private fun said(e: Exception, head: Boolean): Exception = when {
        e is FileTrouble -> e
        e is org.apache.commons.compress.PasswordRequiredException -> FileTrouble(Why.PASSWORD, "", e)
        // with a wrong password everything looks damaged: there is no way to tell the two apart
        password != null && (head || locked(this.e)) -> FileTrouble(Why.PASSWORD, "", e)
        else -> FileTrouble(Why.DAMAGED, "", e)
    }
    private fun locked(x: SevenZArchiveEntry?): Boolean = x?.contentMethods?.any { it.method == org.apache.commons.compress.archivers.sevenz.SevenZMethod.AES256SHA256 } ?: true

    override fun next(): RawEntry? = try {
        z.nextEntry?.let { x -> e = x; RawEntry(x.name ?: "file", x.isDirectory, x.size, if (x.hasLastModifiedDate) x.lastModifiedDate.time else null, x.hasStream() && locked(x), false, null) }
    } catch (e: Exception) { throw said(e, false) }

    override fun read(b: ByteBuffer): Int = try {
        if (e?.hasStream() != true) -1 else { val n = z.read(buf, 0, minOf(buf.size, b.remaining())); if (n > 0) b.put(buf, 0, n); n }
    } catch (e: Exception) { throw said(e, false) }

    override fun close() { runCatching { z.close() }; runCatching { channel.close() } }
}
