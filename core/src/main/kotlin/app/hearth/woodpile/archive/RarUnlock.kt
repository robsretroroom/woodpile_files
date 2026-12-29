package app.hearth.woodpile.archive

import app.hearth.woodpile.files.FileTrouble
import app.hearth.woodpile.files.Why
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.io.RandomAccessFile
import java.util.zip.CRC32
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * RAR archives with a password. libarchive unpacks RAR but knows nothing of its passwords, so this takes the lock off: it reads
 * the parts one after the other, turns every locked header and file into an open one, and hands the result on as one stream.
 *
 * Written for Woodpile from the published RAR 5.0 format and public descriptions of the older one. Nothing in here comes from
 * unRAR, whose licence doesn't fit the GPL, and nothing in here unpacks or packs: that is all libarchive's.
 */
object RarUnlock {
    private val SIGN4 = byteArrayOf(0x52, 0x61, 0x72, 0x21, 0x1A, 0x07, 0x00)
    private val SIGN5 = byteArrayOf(0x52, 0x61, 0x72, 0x21, 0x1A, 0x07, 0x01, 0x00)

    enum class Lock { NONE, FILES, NAMES }
    data class Look(val version: Int, val lock: Lock)

    /** Which RAR [f] is and what of it is locked, or null when it is none. */
    fun look(f: File): Look? = RandomAccessFile(f, "r").use { r ->
        val s = ByteArray(8); if (r.read(s) < 8) return null
        when {
            s.contentEquals(SIGN5) -> Look(5, runCatching { five(r, null, ByteArrayOutputStream(), Five(), true) }.getOrElse { if (it is FileTrouble && it.why == Why.PASSWORD) Lock.NAMES else Lock.NONE })
            s.copyOf(7).contentEquals(SIGN4) -> { r.seek(7); Look(4, runCatching { four(r, null, ByteArrayOutputStream(), Four(), true) }.getOrElse { if (it is FileTrouble && it.why == Why.PASSWORD) Lock.NAMES else Lock.NONE }) }
            else -> null
        }
    }

    /**
     * The checksums libarchive doesn't look at: those of RAR 4 files that are only stored, and those the lock changed. By the
     * file's number in the archive.
     */
    class Checks { internal val of = java.util.concurrent.ConcurrentHashMap<Int, (Long) -> Boolean>(); fun right(n: Int, crc: Long) = of[n]?.invoke(crc) ?: true; fun knows(n: Int) = of.containsKey(n) }

    /** What the headers of an archive say. [goesOn]: the last part says that another one follows. */
    class Heads(val checks: Checks, val goesOn: Boolean)

    /** Goes through the headers of all [parts], without unpacking anything. */
    fun heads(parts: List<File>, password: String?): Heads {
        val c = Checks(); val v = look(parts.first())!!.version; val a = Five().apply { skip = true; checks = c }; val b = Four().apply { skip = true; checks = c }
        for (p in parts) RandomAccessFile(p, "r").use { r ->
            // a part of something else, or one that begins with noise
            if (look(p)?.version != v) throw FileTrouble(Why.DAMAGED, p.path)
            a.goesOn = false; b.goesOn = false
            if (v == 5) five(r, password, Nowhere, a, false) else four(r, password, Nowhere, b, false)
        }
        return Heads(c, a.goesOn || b.goesOn)
    }
    private object Nowhere : java.io.OutputStream() { override fun write(b: Int) {}; override fun write(b: ByteArray, o: Int, n: Int) {} }

    /** The archive [parts] (in their order) without its lock. */
    fun open(parts: List<File>, password: String): InputStream {
        val v = look(parts.first())?.version ?: throw FileTrouble(Why.DAMAGED, parts.first().path)
        return Parts(parts) { r, out -> if (v == 5) { r.seek(8); five(r, password, out, it5, false) } else { r.seek(7); four(r, password, out, it4, false) } }
    }

    /** Reads a part only as far as the next piece is needed. A piece is a header or a stretch of data. */
    private class Parts(private val files: List<File>, private val whole: Parts.(RandomAccessFile, java.io.OutputStream) -> Unit) : InputStream() {
        val it5 = Five(); val it4 = Four()
        private val pipe = java.util.concurrent.ArrayBlockingQueue<Any>(8)
        @Volatile private var closed = false
        private var cur = ByteArray(0); private var at = 0; private var ended = false
        private val worker = Thread({
            val out = object : java.io.OutputStream() {
                override fun write(b: Int) = write(byteArrayOf(b.toByte()))
                override fun write(b: ByteArray, o: Int, n: Int) { if (n > 0) put(b.copyOfRange(o, o + n)) }
            }
            try { for (f in files) RandomAccessFile(f, "r").use { this.whole(it, out) }; put(END) } catch (e: Throwable) { runCatching { put(e) } }
        }, "rar").apply { isDaemon = true; start() }
        private fun put(x: Any) { while (!closed) if (pipe.offer(x, 100, java.util.concurrent.TimeUnit.MILLISECONDS)) return; throw java.io.IOException("closed") }
        override fun read(): Int { val b = ByteArray(1); return if (read(b, 0, 1) < 0) -1 else b[0].toInt() and 255 }
        override fun read(b: ByteArray, o: Int, n: Int): Int {
            while (at == cur.size) {
                if (ended) return -1
                when (val x = pipe.take()) { END -> { ended = true; return -1 }; is ByteArray -> { cur = x; at = 0 }; is Throwable -> { ended = true; throw (x as? java.io.IOException ?: java.io.IOException(x)) } }
            }
            val k = minOf(n, cur.size - at); System.arraycopy(cur, at, b, o, k); at += k; return k
        }
        override fun close() { closed = true; pipe.clear() }
        private companion object { val END = Any() }
    }

    // ---- both ----

    private fun RandomAccessFile.need(n: Int): ByteArray { val b = ByteArray(n); try { readFully(b) } catch (e: java.io.EOFException) { throw FileTrouble(Why.DAMAGED, "", e) }; return b }
    private fun aes(key: ByteArray, iv: ByteArray) = Cipher.getInstance("AES/CBC/NoPadding").apply { init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), IvParameterSpec(iv)) }
    private fun up16(n: Int) = (n + 15) and 15.inv()

    /** [size] bytes from [r], as they are. */
    private fun data(r: RandomAccessFile, size: Long, out: java.io.OutputStream) {
        var left = size; val b = ByteArray(1 shl 18)
        while (left > 0) { val n = minOf(left, b.size.toLong()).toInt(); try { r.readFully(b, 0, n) } catch (e: java.io.EOFException) { throw FileTrouble(Why.DAMAGED, "", e) }; out.write(b, 0, n); left -= n }
    }

    /**
     * The locked data of one file. In an archive in several parts it is cut anywhere, also through the middle of a locked block of
     * 16 bytes, so what is left of a block waits here for the next part.
     */
    private class Flow(private val key: ByteArray, private val iv: ByteArray) {
        private val cipher = aes(key, iv)
        private var got = 0L // locked bytes of the parts before
        private var tail = ByteArray(0) // the last ones of them
        // RAR 5: the packed data is a row of blocks that say how long they are and which one is the last
        private var next = 0L; private val head = ArrayList<Int>(5); private var lost = false

        /** How many open bytes the next [size] locked ones give. */
        fun open(size: Long) = (got + size) / 16 * 16 - got / 16 * 16

        /**
         * Where the packed data of a RAR 5 file ends, counted from this part's first open byte: the lock fills it up to a multiple
         * of 16, and libarchive would take that for more data. Only the few bytes that say it are opened. Null: it goes on, or nothing is clear.
         */
        fun end(r: RandomAccessFile, size: Long): Long? {
            if (lost) return null
            val start = r.filePointer; val all = (got + size) / 16 * 16; val c = Cipher.getInstance("AES/ECB/NoPadding").apply { init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES")) }
            var have = -1L; val open = ByteArray(16)
            fun locked(b: Long) = ByteArray(16).also { x -> for (i in 0..15) { val p = b * 16 + i; if (p < got) x[i] = tail[(tail.size - (got - p)).toInt()] else { r.seek(start + p - got); r.readFully(x, i, 16 - i); return@also } } }
            fun at(p: Long): Int {
                val b = p / 16
                if (b != have) { val before = if (b == 0L) iv else locked(b - 1); val y = c.doFinal(locked(b)); for (i in 0..15) open[i] = (y[i].toInt() xor before[i].toInt()).toByte(); have = b }
                return open[(p % 16).toInt()].toInt() and 255
            }
            try {
                while (next < all) {
                    head += at(next++); val need = 2 + ((head[0] shr 3) and 3) + 1
                    if (head.size < need) continue
                    var n = 0L; for (i in 2 until need) n = n or (head[i].toLong() shl (8 * (i - 2)))
                    val sum = 0x5a xor head[0] xor (n and 255).toInt() xor ((n shr 8) and 255).toInt() xor ((n shr 16) and 255).toInt(); val last = head[0] and 0x40 != 0; val right = sum == head[1]
                    head.clear(); if (!right) { lost = true; return null }
                    next += n; if (last) { lost = true; return (next - got / 16 * 16).takeIf { next <= all && all - next < 16 && it >= 0 } }
                }
                return null
            } catch (e: java.io.EOFException) { throw FileTrouble(Why.DAMAGED, "", e) } finally { r.seek(start) }
        }

        /** The next [size] locked bytes from [r]; only the first [keep] open ones go on. */
        fun data(r: RandomAccessFile, size: Long, keep: Long, out: java.io.OutputStream) {
            var left = size; var go = keep; val b = ByteArray(1 shl 18)
            while (left > 0) {
                val n = minOf(left, b.size.toLong()).toInt()
                try { r.readFully(b, 0, n) } catch (e: java.io.EOFException) { throw FileTrouble(Why.DAMAGED, "", e) }
                val x = cipher.update(b, 0, n)
                if (x != null) { val k = minOf(go, x.size.toLong()).toInt(); out.write(x, 0, k); go -= k }
                tail = (tail + b.copyOfRange(maxOf(0, n - 32), n)).let { it.copyOfRange(maxOf(0, it.size - 32), it.size) }
                got += n; left -= n
            }
        }
        val whole get() = got % 16 == 0L
    }

    // ---- RAR 5 ----

    private class Five { val keys = HashMap<String, Keys>(); var left = HashMap<String, Long>(); var checks = Checks(); var skip = false; var goesOn = false; var n = -1; val flows = HashMap<String, Flow>() }
    /** The three keys RAR 5 makes from a password: for the data, for the checksums, and to see whether the password is right. */
    private class Keys(val data: ByteArray, val hash: ByteArray, val check: ByteArray)

    private fun keys5(s: Five, password: String, salt: ByteArray, lg: Int): Keys = s.keys.getOrPut(salt.joinToString() + lg) {
        if (lg > 24) throw FileTrouble(Why.DAMAGED, "")
        val mac = Mac.getInstance("HmacSHA256").apply { init(SecretKeySpec(password.toByteArray().let { if (it.isEmpty()) ByteArray(1) else it }, "HmacSHA256")) }
        var u = mac.doFinal(salt + byteArrayOf(0, 0, 0, 1)); val f = u.copyOf(); val out = ArrayList<ByteArray>()
        fun rounds(n: Int) { repeat(n) { u = mac.doFinal(u); for (i in f.indices) f[i] = (f[i].toInt() xor u[i].toInt()).toByte() }; out += f.copyOf() }
        rounds((1 shl lg) - 1); rounds(16); rounds(16)
        Keys(out[0], out[1], ByteArray(8).also { c -> out[2].forEachIndexed { i, b -> c[i and 7] = (c[i and 7].toInt() xor b.toInt()).toByte() } })
    }

    private class Bytes(val b: ByteArray, var at: Int = 0, val end: Int = b.size) {
        fun num(): Long { var v = 0L; var s = 0; while (true) { if (at >= end || s > 63) throw FileTrouble(Why.DAMAGED, ""); val x = b[at++].toInt(); v = v or ((x and 127).toLong() shl s); if (x and 128 == 0) return v; s += 7 } }
        fun take(n: Int): ByteArray { if (n < 0 || at + n > end) throw FileTrouble(Why.DAMAGED, ""); return b.copyOfRange(at, at + n).also { at += n } }
        fun rest() = take(end - at)
    }
    private fun ByteArrayOutputStream.num(v: Long) { var x = v; while (true) { val d = (x and 127).toInt(); x = x ushr 7; if (x == 0L) { write(d); return }; write(d or 128) } }

    private fun check5(k: Keys, check: ByteArray) { if (!k.check.contentEquals(check.copyOf(8))) throw FileTrouble(Why.PASSWORD, "") }

    /** One part. With [only] it stops at the first file and says what is locked. */
    private fun five(r: RandomAccessFile, password: String?, out: java.io.OutputStream, s: Five, only: Boolean): Lock {
        r.seek(8); out.write(SIGN5); var head: Keys? = null
        while (r.filePointer < r.length()) {
            val raw: ByteArray // the header from its size on
            val h = head
            if (h == null) {
                val crc = r.need(4); val size = ByteArrayOutputStream(); do { val b = r.read(); if (b < 0) throw FileTrouble(Why.DAMAGED, ""); size.write(b) } while (b and 128 != 0 && size.size() < 3)
                val n = Bytes(size.toByteArray()).num().toInt(); if (n > 1 shl 21 || n < 1) throw FileTrouble(Why.DAMAGED, "")
                raw = size.toByteArray() + r.need(n); if (!crcIs(raw, crc)) throw FileTrouble(Why.DAMAGED, "")
            } else {
                val c = aes(h.data, r.need(16)); val first = c.update(r.need(16)); val b = Bytes(first, 4); val n = b.num().toInt(); val total = b.at + n
                if (n > 1 shl 21 || n < 1) throw FileTrouble(Why.PASSWORD, "")
                val all = if (total > 16) first + c.update(r.need(up16(total) - 16)) else first
                raw = all.copyOfRange(4, total); if (!crcIs(raw, all.copyOf(4))) throw FileTrouble(Why.DAMAGED, "")
            }
            val b = Bytes(raw); b.num(); val type = b.num().toInt(); val flags = b.num()
            val extra = if (flags and 1 != 0L) b.num().toInt() else 0; val size = if (flags and 2 != 0L) b.num() else 0L
            if (extra < 0 || extra > raw.size - b.at || size < 0) throw FileTrouble(Why.DAMAGED, "")
            val body = b.take(raw.size - b.at - extra); val more = b.rest()
            when (type) {
                4 -> { // everything after this is locked, names too
                    if (password == null) throw FileTrouble(Why.PASSWORD, "")
                    val e = Bytes(body); if (e.num() != 0L) throw FileTrouble(Why.LOCKED_KIND, ""); val f = e.num(); val lg = e.take(1)[0].toInt()
                    val k = keys5(s, password, e.take(16), lg); if (f and 1 != 0L) check5(k, e.take(8)); head = k
                }
                1 -> block5(out, 1, flags and 3L.inv(), ByteArray(0), null, body)
                2 -> {
                    if (flags and 8 == 0L) s.n++
                    // the extra records: 1 is the lock, 2 a longer checksum
                    val keep = ByteArrayOutputStream(); var lock: Bytes? = null; val x = Bytes(more); val records = ArrayList<Pair<Long, ByteArray>>()
                    while (x.at < x.end) { val n = x.num().toInt(); val rec = x.take(n); val t = Bytes(rec); val id = t.num(); if (id == 1L) lock = t else records += id to rec }
                    if (only) return if (lock != null) Lock.FILES else Lock.NONE
                    val l = lock; val after = flags and 0x10 != 0L // goes on in the next part
                    val y = Bytes(body); val ff = y.num(); val open = y.num(); val attr = y.num(); val time = if (ff and 2 != 0L) y.take(4) else null; val crc = if (ff and 4 != 0L) y.take(4) else null
                    if (l == null && crc != null && !after) s.checks.of[s.n] = { c -> le(c, 4).contentEquals(crc) }
                    if (l == null) { records.forEach { (_, q) -> keep.num(q.size.toLong()); keep.write(q) }; block5(out, 2, flags, keep.toByteArray(), size, body); if (s.skip) r.seek(r.filePointer + size) else data(r, size, out); continue }
                    if (password == null) { if (s.skip) { r.seek(r.filePointer + size); continue }; throw FileTrouble(Why.PASSWORD, "") }
                    if (l.num() != 0L) throw FileTrouble(Why.LOCKED_KIND, "")
                    val f = l.num(); val lg = l.take(1)[0].toInt(); val k = keys5(s, password, l.take(16), lg); val iv = l.take(16); if (f and 1 != 0L) check5(k, l.take(8))
                    val method = y.num(); val os = y.num(); val name = y.take(y.num().toInt()); val key = name.decodeToString()
                    val tweaked = f and 2 != 0L
                    if (crc != null && !after) s.checks.of[s.n] = { c -> (if (tweaked) tweak(k.hash, c) else le(c, 4)).contentEquals(crc) }
                    val drop = tweaked || after || flags and 8 != 0L // of a file in pieces libarchive can only check whole ones: [Checks] does it
                    if (s.skip) { r.seek(r.filePointer + size); continue }
                    val new = ByteArrayOutputStream().apply { num(if (drop) ff and 4L.inv() else ff); num(open); num(attr); time?.let(::write); if (!drop) crc?.let(::write); num(method); num(os); num(name.size.toLong()); write(name) }
                    records.forEach { (id, q) -> if (!(drop && id == 2L)) { keep.num(q.size.toLong()); keep.write(q) } }
                    // a file that is only stored has no end of its own: what the lock filled up must go
                    val left = s.left[key]?.takeIf { flags and 8 != 0L } ?: open
                    val flow = s.flows.getOrPut(key) { Flow(k.data, iv) }; val gives = flow.open(size)
                    val now = if ((method shr 7) and 7 == 0L && ff and 8 == 0L) minOf(gives, left) else flow.end(r, size) ?: gives
                    if (after) s.left[key] = left - now else { s.left.remove(key); s.flows.remove(key) }
                    block5(out, 2, flags, keep.toByteArray(), now, new.toByteArray()); flow.data(r, size, now, out)
                    if (!after && !flow.whole) throw FileTrouble(Why.DAMAGED, "")
                }
                5 -> { s.goesOn = Bytes(body).num() and 1L != 0L; block5(out, 5, flags and 3L.inv(), ByteArray(0), null, body); return if (only) Lock.NONE else Lock.FILES }
                else -> r.seek(r.filePointer + size) // comments, quick lists and repair data: nobody needs them here
            }
        }
        return Lock.NONE
    }

    private fun block5(out: java.io.OutputStream, type: Int, flags: Long, extra: ByteArray, size: Long?, body: ByteArray) {
        val f = (flags and 3L.inv()) or (if (extra.isNotEmpty()) 1L else 0L) or (if (size != null) 2L else 0L)
        val h = ByteArrayOutputStream().apply { num(type.toLong()); num(f); if (extra.isNotEmpty()) num(extra.size.toLong()); if (size != null) num(size); write(body); write(extra) }.toByteArray()
        val all = ByteArrayOutputStream().apply { num(h.size.toLong()); write(h) }.toByteArray()
        val c = CRC32().apply { update(all) }.value; out.write(le(c, 4) + all)
    }

    /** The checksum as a locked archive stores it. */
    private fun tweak(key: ByteArray, crc: Long): ByteArray {
        val d = Mac.getInstance("HmacSHA256").apply { init(SecretKeySpec(key, "HmacSHA256")) }.doFinal(le(crc, 4))
        return ByteArray(4).also { o -> d.forEachIndexed { i, b -> o[i and 3] = (o[i and 3].toInt() xor b.toInt()).toByte() } }
    }

    private fun le(v: Long, n: Int) = ByteArray(n) { (v ushr (8 * it)).toByte() }
    private fun crcIs(b: ByteArray, crc: ByteArray) = le(CRC32().apply { update(b) }.value, 4).contentEquals(crc)

    // ---- RAR 4 (the format of RAR 2.9 to 4.x) ----

    private class Four { var checks = Checks(); val flows = HashMap<String, Flow>(); val keys = HashMap<String, Pair<ByteArray, ByteArray>>(); val left = HashMap<String, Long>(); var skip = false; var goesOn = false; var n = -1 }

    private fun keys4(s: Four, password: String, salt: ByteArray): Pair<ByteArray, ByteArray> = s.keys.getOrPut(salt.joinToString()) {
        val raw = password.take(127).toByteArray(Charsets.UTF_16LE) + salt; val sha = OldSha1(); val iv = ByteArray(16)
        for (i in 0 until 0x40000) {
            sha.add(raw); sha.add(byteArrayOf(i.toByte(), (i shr 8).toByte(), (i shr 16).toByte()))
            if (i % 0x4000 == 0) iv[i / 0x4000] = sha.copy().end()[19]
        }
        val d = sha.end(); ByteArray(16) { d[(it and 12) + 3 - (it and 3)] } to iv
    }

    private fun u16(b: ByteArray, i: Int) = (b[i].toInt() and 255) or ((b[i + 1].toInt() and 255) shl 8)
    private fun u32(b: ByteArray, i: Int) = u16(b, i).toLong() or (u16(b, i + 2).toLong() shl 16)

    private fun four(r: RandomAccessFile, password: String?, out: java.io.OutputStream, s: Four, only: Boolean): Lock {
        r.seek(7); out.write(SIGN4); var locked = false
        while (r.filePointer < r.length()) {
            val h: ByteArray
            if (!locked) {
                val f = r.need(7); val n = u16(f, 5); if (n < 7) throw FileTrouble(Why.DAMAGED, ""); h = f + r.need(n - 7)
            } else {
                val (k, iv) = keys4(s, password!!, r.need(8)); val c = aes(k, iv); val f = c.update(r.need(16)); val n = u16(f, 5)
                if (n < 7 || f[2].toInt() and 255 !in 0x72..0x7b) throw FileTrouble(Why.PASSWORD, "")
                h = (if (n > 16) f + c.update(r.need(up16(n) - 16)) else f).copyOf(n)
                if (crc4(h) != u16(h, 0)) throw FileTrouble(Why.PASSWORD, "")
            }
            val type = h[2].toInt() and 255; val flags = u16(h, 3)
            when (type) {
                0x73 -> {
                    if (flags and 0x80 != 0) { if (password == null) throw FileTrouble(Why.PASSWORD, ""); locked = true }
                    // without the lock, and without the note about repair data, which is left out
                    out.write(seal(h.copyOf(13).also { put16(it, 3, flags and (0x80 or 0x02 or 0x40).inv()); put16(it, 5, 13) }))
                }
                0x74 -> {
                    if (h.size < 32) throw FileTrouble(Why.DAMAGED, "")
                    val big = flags and 0x100 != 0; val names = 32 + if (big) 8 else 0
                    val size = u32(h, 7) or (if (big) u32(h, 32) shl 32 else 0); val open = u32(h, 11) or (if (big) u32(h, 36) shl 32 else 0)
                    val nameLen = u16(h, 26); val key = String(h, names, nameLen, Charsets.ISO_8859_1); val has = flags and 4 != 0
                    if (only) return if (has) Lock.FILES else Lock.NONE
                    if (flags and 1 == 0) s.n++
                    if (flags and 2 == 0 && flags and 0xe0 != 0xe0) { val crc = u32(h, 16); s.checks.of[s.n] = { it == crc } }
                    if (s.skip) { r.seek(r.filePointer + size); continue }
                    if (!has) { out.write(h); data(r, size, out); continue }
                    if (password == null) throw FileTrouble(Why.PASSWORD, "")
                    if ((h[24].toInt() and 255) < 29 || flags and 0x400 == 0) throw FileTrouble(Why.LOCKED_KIND, "")
                    val at = names + nameLen; val (k, iv) = keys4(s, password, h.copyOfRange(at, at + 8))
                    val flow = s.flows.getOrPut(key) { Flow(k, iv) }; val gives = flow.open(size); val after = flags and 2 != 0
                    val left = s.left[key]?.takeIf { flags and 1 != 0 } ?: open; val now = if (h[25].toInt() == 0x30) minOf(gives, left) else gives
                    if (after) s.left[key] = left - now else { s.left.remove(key); s.flows.remove(key) }
                    val new = h.copyOf(at) + h.copyOfRange(at + 8, h.size)
                    put16(new, 3, flags and (0x4 or 0x400).inv()); put16(new, 5, new.size); le(now, 4).copyInto(new, 7); if (big) le(now ushr 32, 4).copyInto(new, 32)
                    out.write(seal(new)); flow.data(r, size, now, out); if (!after && !flow.whole) throw FileTrouble(Why.DAMAGED, "")
                }
                0x7b -> { s.goesOn = flags and 1 != 0; out.write(h); return if (only) Lock.NONE else Lock.FILES }
                else -> r.seek(r.filePointer + if (flags and 0x8000 != 0 && h.size >= 11) u32(h, 7) else 0)
            }
        }
        return Lock.NONE
    }

    private fun put16(b: ByteArray, i: Int, v: Int) { b[i] = v.toByte(); b[i + 1] = (v shr 8).toByte() }
    private fun crc4(h: ByteArray) = (CRC32().apply { update(h, 2, h.size - 2) }.value and 0xffff).toInt()
    private fun seal(h: ByteArray) = h.also { put16(it, 0, crc4(it)) }

    /**
     * SHA-1 as RAR 3 and 4 use it for their keys. It has a fault that became part of the format: a whole block that lies inside
     * the text it is given is written over while it is counted in, so with passwords longer than 28 letters the text changes on the way.
     */
    internal class OldSha1 {
        private var h = intArrayOf(0x67452301, -0x10325477, -0x67452302, 0x10325476, -0x3c2d1e10); private val buf = ByteArray(64); private var n = 0L; private val w = IntArray(80)
        fun copy() = OldSha1().also { it.h = h.copyOf(); buf.copyInto(it.buf); it.n = n }
        fun add(d: ByteArray, change: Boolean = true) {
            var j = (n and 63).toInt(); n += d.size; var i = 0
            if (j + d.size > 63) {
                i = 64 - j; d.copyInto(buf, j, 0, i); block(buf, 0)
                while (i + 63 < d.size) { block(d, i); if (change) for (k in 0 until 16) { val v = w[64 + k]; for (q in 0..3) d[i + k * 4 + q] = (v ushr (8 * q)).toByte() }; i += 64 }
                j = 0
            }
            d.copyInto(buf, j, i, d.size)
        }
        private fun block(b: ByteArray, o: Int) {
            for (i in 0 until 16) w[i] = ((b[o + i * 4].toInt() and 255) shl 24) or ((b[o + i * 4 + 1].toInt() and 255) shl 16) or ((b[o + i * 4 + 2].toInt() and 255) shl 8) or (b[o + i * 4 + 3].toInt() and 255)
            for (i in 16 until 80) w[i] = Integer.rotateLeft(w[i - 3] xor w[i - 8] xor w[i - 14] xor w[i - 16], 1)
            var a = h[0]; var bb = h[1]; var c = h[2]; var d = h[3]; var e = h[4]
            for (i in 0 until 80) {
                val f = when { i < 20 -> ((bb and c) or (bb.inv() and d)) + 0x5A827999; i < 40 -> (bb xor c xor d) + 0x6ED9EBA1; i < 60 -> ((bb and c) or (bb and d) or (c and d)) - 0x70e44324; else -> (bb xor c xor d) - 0x359d3e2a }
                val t = Integer.rotateLeft(a, 5) + f + e + w[i]; e = d; d = c; c = Integer.rotateLeft(bb, 30); bb = a; a = t
            }
            h[0] += a; h[1] += bb; h[2] += c; h[3] += d; h[4] += e
        }
        fun end(): ByteArray {
            val bits = n * 8; add(byteArrayOf(-128), false); while (n and 63 != 56L) add(byteArrayOf(0), false); add(ByteArray(8) { (bits ushr (56 - 8 * it)).toByte() }, false)
            return ByteArray(20) { (h[it / 4] ushr (24 - 8 * (it and 3))).toByte() }
        }
    }
}
