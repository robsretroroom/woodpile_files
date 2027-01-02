package app.hearth.woodpile.ui

import android.content.Context
import android.database.ContentObserver
import android.database.Cursor
import android.net.Uri
import android.os.CancellationSignal
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.hearth.woodpile.BuildConfig
import app.hearth.woodpile.firelight.FireSounds
import app.hearth.woodpile.firelight.HearthFolder

/** What Hearth says about its look, its buttons, its sound volume and where its folder is. Woodpile only reads it, and keeps the last answer. */
@Stable
class HearthLink(private val app: App) {
    /** Hearth is installed and answers. */
    var there by mutableStateOf(false)

    data class Said(val theme: String, val accent: String, val confirm: String, val letter: String, val volume: Int, val folder: String, /** "See-through menus" in Hearth: 0 or 1, -1 when it doesn't say. */ val through: Int = -1)

    companion object {
        val uri: Uri get() = Uri.parse("content://${BuildConfig.HEARTH_PACKAGE}.theme/current")
        fun read(c: Cursor): Said? {
            fun t(n: String) = c.getColumnIndex(n).takeIf { it >= 0 }?.let { c.getString(it) }.orEmpty()
            if ((t("format").toIntOrNull() ?: 0) < 1) return null
            return Said(t("mode"), t("accentName"), t("confirm").takeIf { it == "bottom" || it == "right" }.orEmpty(), t("confirmLetter").takeIf { it == "A" || it == "B" }.orEmpty(), t("soundVolume").toIntOrNull()?.coerceIn(0, 100) ?: -1, t(HearthFolder.COLUMN_FOLDER), t("seeThrough").toIntOrNull()?.takeIf { it == 0 || it == 1 } ?: -1)
        }
    }

    fun take(x: Said?) {
        there = x != null
        if (x != null) app.change { it.copy(hearthTheme = x.theme, hearthAccent = x.accent, hearthConfirm = x.confirm, hearthLetter = x.letter, hearthVolume = x.volume, hearthFolder = x.folder, hearthSeeThrough = x.through) }
        applySound()
    }

    /** The volume Hearth sets, or null when Woodpile's own counts. */
    val volume: Int? get() = if (app.s.matchHearth && there) app.s.hearthVolume.takeIf { it >= 0 } ?: 60 else null
    fun applySound() { FireSounds.enabled = app.s.sounds; FireSounds.volume = (volume ?: app.s.soundVolume) / 100f }

    private var observer: ContentObserver? = null
    fun ask(ctx: Context) {
        app.work({
            if (!app.device.hearthInstalled()) null else {
                val stop = CancellationSignal(); val h = Handler(Looper.getMainLooper()); val r = Runnable { stop.cancel() }; h.postDelayed(r, 3000)
                try { ctx.contentResolver.query(uri.buildUpon().appendQueryParameter("dark", if (app.systemDark) "1" else "0").build(), null, null, null, null, stop)?.use { c -> if (c.moveToFirst()) read(c) else null } } catch (_: Exception) { null } finally { h.removeCallbacks(r) }
            }
        }) { x ->
            take(x)
            if (x != null && observer == null) runCatching {
                val o = object : ContentObserver(Handler(Looper.getMainLooper())) { override fun onChange(self: Boolean) = ask(ctx) }
                ctx.contentResolver.registerContentObserver(uri, true, o); observer = o
            }
        }
    }
    fun quiet(ctx: Context) { observer?.let { runCatching { ctx.contentResolver.unregisterContentObserver(it) } }; observer = null }
}
