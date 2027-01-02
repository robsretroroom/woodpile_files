package app.hearth.woodpile

import android.Manifest
import android.app.Activity
import android.content.ClipData
import android.content.ComponentName
import android.graphics.Bitmap
import android.graphics.Canvas
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.os.storage.StorageManager
import android.os.storage.StorageVolume
import android.provider.Settings
import android.system.Os
import android.text.format.DateFormat
import androidx.core.content.FileProvider
import app.hearth.woodpile.files.Volume
import java.io.File

/** Android itself. [window] is the open window, for what Android wants to show over it. */
class AndroidDevice(private val ctx: Context) : Device {
    var window: Activity? = null
    var askNotes: (() -> Unit)? = null
    private val storage = ctx.getSystemService(StorageManager::class.java)

    override fun volumes(): List<Volume> = storage.storageVolumes.filter { it.state == Environment.MEDIA_MOUNTED && it.directory != null }.sortedByDescending { it.isPrimary }.let { l ->
        val cards = l.count { !it.isPrimary }
        l.map { v -> Volume(v.uuid ?: "primary", if (v.isPrimary) "This device" else name(v, cards), v.directory!!, !v.isPrimary) }
    }
    private fun name(v: StorageVolume, cards: Int): String { val d = v.getDescription(ctx).orEmpty(); val usb = d.contains("usb", true); return if (cards == 1) (if (usb) "USB storage" else "SD card") else d.ifEmpty { "SD card" } }
    /** A card that was taken out leaves an empty folder behind on some devices: only Android's word counts. */
    override fun there(f: File): Boolean = runCatching { storage.getStorageVolume(f) }.getOrNull()?.let { it.state == Environment.MEDIA_MOUNTED } ?: !f.path.startsWith("/storage/")
    override fun h24() = DateFormat.is24HourFormat(ctx)
    override fun battery(): Int? = ctx.getSystemService(BatteryManager::class.java).getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY).takeIf { it in 0..100 }

    private fun go(i: Intent): Boolean = runCatching { val w = window; if (w != null) w.startActivity(i) else ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true }.getOrDefault(false)
    private val own get() = Uri.parse("package:${ctx.packageName}")
    /** Android throws here while no storage is ready yet, right after the device was switched on. */
    override fun hasFiles() = runCatching { Environment.isExternalStorageManager() }.getOrDefault(false)
    override fun askFiles() { if (!go(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, own))) go(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)) }
    override fun hasNotifications() = ctx.getSystemService(android.app.NotificationManager::class.java).areNotificationsEnabled()
    override fun askNotifications() {
        val w = window
        // Android asks at most twice; after that only its own page can change it
        if (Build.VERSION.SDK_INT >= 33 && ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED && w != null && (!asked || w.shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS))) { asked = true; askNotes?.invoke() }
        else go(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName))
    }
    private var asked: Boolean
        get() = ctx.getSharedPreferences("asked", 0).getBoolean("notes", false)
        set(v) = ctx.getSharedPreferences("asked", 0).edit().putBoolean("notes", v).apply()
    override fun hasInstall() = ctx.packageManager.canRequestPackageInstalls()
    override fun askInstall() { go(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, own)) }

    private fun uri(f: File) = FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", f)
    private fun viewing(f: File) = Intent(Intent.ACTION_VIEW).setDataAndType(uri(f), Kind.mime(f.name)).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    private fun sending(l: List<File>): Intent {
        val u = ArrayList(l.map(::uri)); val kinds = l.map { Kind.mime(it.name) }.toSet(); val type = kinds.singleOrNull() ?: kinds.map { it.substringBefore('/') }.toSet().singleOrNull()?.let { "$it/*" } ?: "*/*"
        val i = if (u.size == 1) Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, u[0]) else Intent(Intent.ACTION_SEND_MULTIPLE).putParcelableArrayListExtra(Intent.EXTRA_STREAM, u)
        i.type = type; i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION); i.clipData = ClipData.newRawUri(null, u[0]).apply { u.drop(1).forEach { addItem(ClipData.Item(it)) } }; return i
    }
    /** As Android's popup finds them, without Woodpile itself, without Android's own entries ("android" leads only to another popup) and without what other apps may not open. */
    private fun whoTakes(i: Intent) = ctx.packageManager.queryIntentActivities(i, PackageManager.MATCH_DEFAULT_ONLY).filter { r -> val a = r.activityInfo
        a.packageName != ctx.packageName && a.packageName != "android" && a.exported && (a.permission.isNullOrEmpty() || ctx.checkSelfPermission(a.permission) == PackageManager.PERMISSION_GRANTED) }
    override fun takers(l: List<File>, open: Boolean): List<Taker> = runCatching { val pm = ctx.packageManager
        whoTakes(if (open) viewing(l[0]) else sending(l)).map { r -> Taker(ComponentName(r.activityInfo.packageName, r.activityInfo.name).flattenToString(), r.loadLabel(pm).toString()) { px -> runCatching { r.loadIcon(pm).let { d ->
            Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888).also { d.setBounds(0, 0, px, px); d.draw(Canvas(it)) } } }.getOrNull() } }.distinctBy { it.id } }.getOrDefault(emptyList())
    override fun hand(l: List<File>, open: Boolean, to: Taker): Boolean = runCatching {
        // what is shared opens beside Woodpile, as Android's popup does it
        val i = if (open) viewing(l[0]) else sending(l).addFlags(Intent.FLAG_ACTIVITY_NEW_DOCUMENT or Intent.FLAG_ACTIVITY_MULTIPLE_TASK)
        go(i.setComponent(ComponentName.unflattenFromString(to.id) ?: return false))
    }.getOrDefault(false)
    override fun openWith(f: File): Boolean = runCatching {
        val i = viewing(f); if (whoTakes(i).isEmpty()) return false
        go(Intent.createChooser(i, null).putExtra(Intent.EXTRA_EXCLUDE_COMPONENTS, arrayOf(ComponentName(ctx, MainActivity::class.java))))
    }.getOrDefault(false)
    override fun share(l: List<File>): Boolean = runCatching { go(Intent.createChooser(sending(l), null)) }.getOrDefault(false)
    override fun install(f: File): Boolean = runCatching { go(Intent(Intent.ACTION_VIEW).setDataAndType(uri(f), "application/vnd.android.package-archive").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)) }.getOrDefault(false)
    override fun installed(apk: File): Boolean? = runCatching { val p = ctx.packageManager.getPackageArchiveInfo(apk.path, 0) ?: return null; try { ctx.packageManager.getPackageInfo(p.packageName, 0).longVersionCode >= p.longVersionCode } catch (_: PackageManager.NameNotFoundException) { false } }.getOrNull()
    override fun openPage(url: String) { go(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
    override fun copyText(label: String, text: String) = ctx.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText(label, text))
    override fun changed(l: List<File>) { if (l.isNotEmpty()) MediaScannerConnection.scanFile(ctx, l.take(500).map { it.path }.toTypedArray(), null, null) }
    private val vibrator: Vibrator by lazy { ctx.getSystemService(VibratorManager::class.java).defaultVibrator }
    override fun vibrate() { runCatching { if (vibrator.hasVibrator()) vibrator.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK)) } }
    override fun leave() { window?.moveTaskToBack(true) }
    override fun hearthInstalled() = runCatching { ctx.packageManager.getPackageInfo(BuildConfig.HEARTH_PACKAGE, 0); true }.getOrDefault(false)
    override fun asset(name: String): String? = runCatching { ctx.assets.open(name).use { it.readBytes().decodeToString() } }.getOrNull()

    /**
     * The file another app handed over with "Open with". When it is a file Woodpile can reach, that very file, so the pictures
     * beside it can be turned to; else a copy in the cache.
     */
    fun received(u: Uri, type: String?): File? = runCatching {
        ctx.contentResolver.openFileDescriptor(u, "r")!!.use { d ->
            val real = runCatching { File(Os.readlink("/proc/self/fd/${d.fd}")) }.getOrNull()?.let { File(it.path.replace("/mnt/user/0/", "/storage/").replace("/data/media/", "/storage/emulated/")) }
            if (real != null && real.isFile && real.canRead() && real.path.startsWith("/storage/")) return real
            var name = ctx.contentResolver.query(u, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { if (it.moveToFirst()) it.getString(0) else null } ?: "File"
            if (Kind.of(name) == Kind.DOCUMENT) android.webkit.MimeTypeMap.getSingleton().getExtensionFromMimeType(type ?: ctx.contentResolver.getType(u))?.let { name = "$name.$it" }
            val dir = File(ctx.cacheDir, "opened").apply { deleteRecursively(); mkdirs() }
            File(dir, name.replace('/', '_').takeLast(120)).also { f -> android.os.ParcelFileDescriptor.AutoCloseInputStream(d.dup()).use { i -> f.outputStream().use { o -> i.copyTo(o, 1 shl 16) } } }
        }
    }.getOrNull()
}
