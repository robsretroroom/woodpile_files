package app.hearth.woodpile.ui

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.hearth.woodpile.BuildConfig
import app.hearth.woodpile.files.Stopper
import app.hearth.woodpile.firelight.*
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

data class Release(val version: String, val apk: String?, val sha: String?, val notes: String)

/** Looks for new versions on GitHub. A download is only offered to Android when its checksum is the published one. */
@Stable
class Updates(private val app: App, private val dir: File) {
    var state by mutableStateOf(FireUpdate("Woodpile", app.version, BuildConfig.UPDATE_NAME)); private set
    var release: Release? = null; private set
    /** A version that was found without asking, until its message was on the screen. */
    var untold by mutableStateOf<String?>(null); private set
    fun told(v: String) { if (untold == v) untold = null; app.change { it.copy(toldVersion = v) } }
    /** The tests put GitHub's answer in here. */
    var fetch: (String) -> String = { u -> open(u).inputStream.use { it.readBytes().decodeToString() } }

    companion object {
        private fun nums(v: String) = v.trimStart('v', 'V').substringBefore('-').split('.').map { it.toIntOrNull() ?: 0 }
        fun newer(a: String, b: String): Boolean {
            val x = nums(a); val y = nums(b)
            for (i in 0 until maxOf(x.size, y.size)) { val p = x.getOrElse(i) { 0 }; val q = y.getOrElse(i) { 0 }; if (p != q) return p > q }
            fun test(v: String) = v.substringAfter('-', "").let { s -> if (s.isEmpty()) Int.MAX_VALUE else s.filter { it.isDigit() }.toIntOrNull() ?: 0 }
            return test(a) > test(b)
        }
        /** The highest version with an APK, wherever it stands in GitHub's list: that list puts rc9 before rc10 of the same day. */
        fun pick(json: String, tests: Boolean): Release? {
            val l = Json.parseToJsonElement(json).jsonArray.map { it.jsonObject }
            fun tag(r: JsonObject) = r["tag_name"]?.jsonPrimitive?.contentOrNull.orEmpty()
            fun url(r: JsonObject, end: String) = r["assets"]?.jsonArray.orEmpty().map { it.jsonObject }.firstOrNull { it["name"]?.jsonPrimitive?.contentOrNull?.endsWith(end) == true }?.get("browser_download_url")?.jsonPrimitive?.contentOrNull
            val r = l.filter { Regex("v?\\d.*").matches(tag(it)) && it["draft"]?.jsonPrimitive?.booleanOrNull != true && (tests || it["prerelease"]?.jsonPrimitive?.booleanOrNull != true) && url(it, ".apk") != null }.reduceOrNull { a, b -> if (newer(tag(b), tag(a))) b else a } ?: return null
            return Release(tag(r).trimStart('v', 'V'), url(r, ".apk"), url(r, ".apk.sha256"), r["body"]?.jsonPrimitive?.contentOrNull.orEmpty())
        }
        /** The part of CHANGELOG.md about [version]. */
        fun changes(log: String, version: String): String? = log.replace("\r", "").split(Regex("(?m)^## ")).drop(1).firstOrNull { it.lineSequence().first().trim() == version }?.substringAfter('\n', "")
        private fun open(u: String): HttpURLConnection {
            if (!u.startsWith("https://")) throw IOException("not https")
            val c = URL(u).openConnection() as HttpURLConnection; c.connectTimeout = 15000; c.readTimeout = 30000; c.setRequestProperty("User-Agent", "Woodpile/${BuildConfig.VERSION_NAME}")
            if (c.responseCode !in 200..299) throw IOException("answer ${c.responseCode}"); return c
        }
    }

    /** [asked]: with "Check for updates". The row says what came of it, and never a window by itself. */
    fun check(asked: Boolean, then: (() -> Unit)? = null) {
        if (state.download != null) return
        if (asked) state = state.copy(answer = FireUpdateAnswer.Looking)
        val tests = app.testVersions
        app.work({ runCatching { pick(fetch("https://api.github.com/repos/${BuildConfig.GITHUB_REPO}/releases?per_page=30"), tests) } }) { r ->
            r.onSuccess { x ->
                app.change { it.copy(lastCheck = app.device.now()) }
                val new = x != null && newer(x.version, app.version); release = if (new) x else null
                state = state.copy(answer = if (new) null else if (asked) FireUpdateAnswer.UpToDate else state.answer, available = if (new) x!!.version else null)
                untold = if (new && !asked && then == null && app.s.toldVersion != x!!.version) x.version else null
                if (then != null) then() else if (asked) app.ring()
            }.onFailure { app.log(it); if (asked) { state = state.copy(answer = FireUpdateAnswer.Unreachable); app.ring() } }
        }
    }
    fun automatic() { val now = app.device.now(); if (app.s.autoUpdate && app.s.setupDone && (now < app.s.lastCheck || now - app.s.lastCheck > 24 * 3600_000L)) check(false) }

    private var stop = Stopper()
    /** What a press on the row does: the window of the new version, a look for one, or how far the download is. Never a second download. */
    fun press() { val d = state.download; if (d != null) app.say(fireStillDownloading(d.progress), null) else if (state.available != null) app.show(UpdateQuestion(app)) else check(true) }
    /** Back from Android's page for "Install apps": when it is allowed now, the update goes on by itself. Android may have closed Woodpile meanwhile. */
    fun goOn() { val t = app.s.updateWaits; if (t == 0L) return; app.change { it.copy(updateWaits = 0) }; if (app.device.now() - t !in 0..30 * 60_000L || !app.device.hasInstall()) return
        if (release != null) download() else check(false) { download() } }

    fun download() {
        val r = release ?: return; if (state.download != null) return
        if (!app.device.hasInstall()) { app.show(Question(app, "Let Woodpile install apps?", "Android asks for it once, for APK files and for new versions of Woodpile.", listOf(Act("Not now"), Act("Continue", main = true) { app.change { it.copy(updateWaits = app.device.now()) }; app.device.askInstall() }))); return }
        if (r.apk == null || r.sha == null) { app.say("This release has no app to download", false); return }
        stop = Stopper(); state = state.copy(download = FireDownload(null))
        app.work({
            runCatching {
                val want = Regex("[0-9a-fA-F]{64}").find(open(r.sha).inputStream.use { it.readBytes().decodeToString() })?.value?.lowercase() ?: throw IOException("no checksum")
                dir.mkdirs(); val f = File(dir, "Woodpile.apk"); val d = java.security.MessageDigest.getInstance("SHA-256"); val c = open(r.apk); val all = c.contentLengthLong; var n = 0L
                c.inputStream.use { i -> f.outputStream().use { o -> val b = ByteArray(1 shl 16); while (true) { stop.check(); val k = i.read(b); if (k < 0) break; d.update(b, 0, k); o.write(b, 0, k); n += k; if (all > 0) state = state.copy(download = FireDownload(n.toFloat() / all)) } } }
                if (d.digest().joinToString("") { "%02x".format(it) } != want) { f.delete(); throw IOException("checksum") }
                f
            }
        }) { x -> x.onSuccess(::ready).onFailure { app.log(it); state = state.copy(download = null); app.say(if (it.message == "checksum") "The download was damaged and thrown away" else "The download didn’t work. Try again", false) } }
    }
    /** The download is there: first a backup, silent when it works, then Android's own window. Without one it asks. */
    fun ready(apk: File) = app.backups.beforeUpdate { r -> state = state.copy(download = null); if (r == Backups.Before.SAFE) install(apk, true) else { app.show(noBackup(app, r) { install(apk, false) }); app.ring() } }
    /** [news]: the download has just finished, which chimes once. */
    private fun install(apk: File, news: Boolean) { if (!app.device.install(apk)) app.say("Android didn’t open the installer", false) else if (news) app.ring() }
    /** The installer is done or was cancelled long ago: the file is of no use any more. */
    fun clear() { dir.listFiles()?.forEach { if (app.device.now() - it.lastModified() > 24 * 3600_000L || app.device.installed(it) == true) it.delete() } }
}

/** The backup before an update didn't work. The focus starts on "Not now". */
fun noBackup(app: App, r: Backups.Before, go: () -> Unit) = Question(app, "Update without a backup?", if (r == Backups.Before.NONE) "There is no Hearth folder, so Woodpile has no place for a backup of your settings." else if (r == Backups.Before.OUT) "The Hearth folder is not there, so your settings could not be backed up. Its SD card may be out." else "Your settings could not be backed up into the Hearth folder. There may be no room on its storage.", listOf(Act("Not now"), Act("Update anyway", main = true, run = go)), 0)

/** CHANGELOG.md, as it was when this version was built. */
fun App.changesText(): String? = device.asset("licences/CHANGELOG.md")
/** NOTICE.md in parts: "## name", then "Licence:", "By:" and "Text:" (a file beside it), then what else there is to say. */
fun App.licences(): List<FireLicence> = device.asset("licences/NOTICE.md")?.let { parseLicences(it) { n -> device.asset("licences/$n") } }.orEmpty()
fun parseLicences(notice: String, text: (String) -> String?): List<FireLicence> = notice.replace("\r", "").split(Regex("(?m)^## ")).drop(1).map { p ->
    val l = p.lines(); fun of(k: String) = l.firstOrNull { it.startsWith("$k: ") }?.removePrefix("$k: ")?.trim().orEmpty()
    val more = l.drop(1).filter { s -> listOf("Licence: ", "By: ", "Text: ").none { s.startsWith(it) } }.joinToString("\n").trim()
    FireLicence(l[0].trim(), of("Licence"), of("By"), listOfNotNull(more.ifEmpty { null }, of("Text").ifEmpty { null }?.let(text)?.replace("\r", "")?.trim()).joinToString("\n\n"))
}
