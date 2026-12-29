package app.hearth.woodpile

import app.hearth.woodpile.files.Volume
import java.io.File

/** What Woodpile asks Android for. The tests put a device of their own in here. */
interface Device {
    fun volumes(): List<Volume>
    fun free(v: Volume): Long = v.root.usableSpace
    fun total(v: Volume): Long = v.root.totalSpace
    /** The storage a path is on is there. */
    fun there(f: File): Boolean = true
    fun now(): Long = System.currentTimeMillis()
    fun h24(): Boolean = true
    fun battery(): Int? = null

    fun hasFiles(): Boolean
    fun askFiles()
    fun hasNotifications(): Boolean
    fun askNotifications()
    fun hasInstall(): Boolean
    fun askInstall()

    fun openWith(f: File): Boolean
    fun share(l: List<File>): Boolean
    fun install(f: File): Boolean
    /** True: this app is installed in this version or a newer one. Null: it can't be read. */
    fun installed(apk: File): Boolean?
    fun openPage(url: String) {}
    fun copyText(label: String, text: String) {}
    /** Tells Android's own list of pictures and music what changed. */
    fun changed(l: List<File>) {}
    fun vibrate() {}
    fun leave() {}

    fun hearthInstalled(): Boolean = false
    /** The texts that lie in the app itself: licences and what changed. */
    fun asset(name: String): String? = null
    fun online(): Boolean = true
}
