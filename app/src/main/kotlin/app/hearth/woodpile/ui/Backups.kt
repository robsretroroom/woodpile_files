package app.hearth.woodpile.ui

import app.hearth.woodpile.Settings
import app.hearth.woodpile.files.writeSafely
import app.hearth.woodpile.firelight.HearthFolder
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Woodpile's own settings as a file in the Hearth folder. Without a Hearth folder, or while its card is out, nothing is made anywhere. */
class Backups(private val app: App) {
    companion object {
        const val KEEP = 10; const val WEEK = 7 * 24 * 3600_000L
        val PREFIX = HearthFolder.backupPrefix("woodpile")
        /** The settings as text, without what belongs to this device. */
        fun text(s: Settings): String = JsonObject(Settings.json.parseToJsonElement(Settings.json.encodeToString(Settings.serializer(), s)).jsonObject.filterKeys { it !in Settings.DEVICE }).toString()
        /** [now] with everything [text] holds; what belongs to the device stays. Null when it is no backup. */
        fun merged(now: Settings, text: String): Settings? = runCatching {
            val b = Settings.json.parseToJsonElement(text).jsonObject; if ("theme" !in b) return null
            val a = Settings.json.parseToJsonElement(Settings.json.encodeToString(Settings.serializer(), now)).jsonObject
            val n = Settings.json.decodeFromJsonElement(Settings.serializer(), JsonObject(a + b.filterKeys { it !in Settings.DEVICE }))
            // the letters are printed on this device: with the other button confirming it is the other letter
            if (now.confirmLetter.isNotEmpty() && n.confirmIsB != now.confirmIsB) n.copy(confirmLetter = if (now.confirmLetter == "A") "B" else "A") else n
        }.getOrNull()
    }
    /** The folder Hearth names. While its card is out there is none, even if another storage has a Hearth folder too. */
    private fun folder(): File? { val said = app.s.hearthFolder; val l = app.hearth.folders(); return (if (said.isNotEmpty()) l.firstOrNull { it.path == said } else l.firstOrNull())?.let { File(it, HearthFolder.BACKUPS) } }
    fun list(): List<File> = folder()?.listFiles { f -> f.isFile && f.name.startsWith(PREFIX) && f.name.endsWith(".json") }.orEmpty().sortedByDescending { it.name }
    fun day(f: File): String = runCatching { SimpleDateFormat("d MMMM yyyy", Locale.US).format(SimpleDateFormat("yyyyMMdd", Locale.US).apply { isLenient = false }.parse(f.name.removePrefix(PREFIX).take(8))!!) }.getOrDefault(f.name)

    /** Null: there is no Hearth folder. The one just written never goes, whatever the clock says. */
    fun write(text: String = text(app.s)): File? {
        val d = folder() ?: return null
        if (!d.isDirectory && !d.mkdirs()) throw java.io.IOException("no folder")
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date(app.device.now())); val f = File(d, "$PREFIX$stamp.json")
        writeSafely(f, text); list().filter { it != f }.drop(KEEP - 1).forEach { it.delete() }
        return f
    }
    /** What came of the backup before an update. [NONE]: there is no Hearth folder, so there are no backups at all. [OUT]: there was one, and it is not there now. */
    enum class Before { SAFE, NONE, OUT, FAILED }
    /** Before an update: a backup unless the newest one holds the same already. It counts among the ten. The weekly switch doesn't matter here. */
    fun beforeUpdate(then: (Before) -> Unit) { val t = text(app.s); val had = app.s.hearthFolder.isNotEmpty() || app.s.lastBackup > 0
        app.work({ runCatching { if (folder() == null) (if (had) Before.OUT else Before.NONE) to false else if (list().firstOrNull()?.let { f -> runCatching { f.readText() }.getOrNull() } == t) Before.SAFE to false else { write(t); Before.SAFE to true } }.getOrDefault(Before.FAILED to false) }) { (r, new) ->
            if (new) app.change { it.copy(lastBackup = app.device.now(), lastPrint = t) }; then(r) } }
    fun due(s: Settings, now: Long): Boolean = s.weeklyBackup && s.setupDone && (s.lastBackup > now || now - s.lastBackup >= WEEK) && text(s) != s.lastPrint
    fun weekly() { val now = app.device.now(); if (due(app.s, now)) app.work({ runCatching { write() }.getOrNull() }) { f -> if (f != null) app.change { it.copy(lastBackup = now, lastPrint = text(it)) } } }
    fun now() = app.work({ runCatching { write() } }) { r -> r.onSuccess { f -> if (f == null) app.say("Hearth folder not found", false) else { app.change { it.copy(lastBackup = app.device.now(), lastPrint = text(it)) }; app.say("Backup saved in the Hearth folder") } }.onFailure { app.log(it); app.say("The backup could not be saved. There may be no room", false) } }
    /** Asks first: what the backup replaces, and what stays. */
    fun askRestore(f: File, keep: (Settings) -> Settings = { it }, then: () -> Unit = {}) = app.show(Question(app, "Restore the backup from ${day(f)}?", "Your settings and pinned folders of today are replaced by the ones in the backup. What belongs to this device stays.", listOf(Act("Cancel"), Act("Restore", main = true) { restore(f, keep, then) }), 0))
    /** [keep] puts back what was set by hand in this setup. */
    fun restore(f: File, keep: (Settings) -> Settings = { it }, then: () -> Unit = {}) = app.work({ runCatching { f.readText() }.getOrNull() }) { t -> val n = t?.let { merged(app.s, it) }; if (n == null) app.say("This backup can’t be read", false) else { app.change { keep(n) }; app.link.applySound(); app.refresh(); app.say("Restored"); then() } }
}
