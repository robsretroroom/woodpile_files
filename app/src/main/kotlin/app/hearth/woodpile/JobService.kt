package app.hearth.woodpile

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Handler
import android.os.Looper
import android.os.PowerManager

/** Keeps a long copy going while Woodpile is not on screen, and shows how far it is. It does nothing itself: the job runs in [app.hearth.woodpile.ui.App]. */
class JobService : Service() {
    companion object {
        fun start(ctx: Context) { runCatching { ctx.startForegroundService(Intent(ctx, JobService::class.java)) } }
        private const val ID = 7; private const val STOP = "stop"
    }
    private val h = Handler(Looper.getMainLooper()); private var lock: PowerManager.WakeLock? = null
    private val notes get() = getSystemService(NotificationManager::class.java)
    private val look = object : Runnable { override fun run() { val r = WoodpileApp.app?.running; if (r == null) end() else { notes.notify(ID, note()); lock?.acquire(60_000); h.postDelayed(this, 1000) } } }
    override fun onBind(i: Intent?) = null
    override fun onStartCommand(i: Intent?, f: Int, id: Int): Int {
        if (i?.action == STOP) { WoodpileApp.app?.running?.stop?.stop(); return START_NOT_STICKY }
        notes.createNotificationChannel(NotificationChannel("jobs", "Copying and unpacking", NotificationManager.IMPORTANCE_LOW))
        runCatching { startForeground(ID, note(), ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC) }.onFailure { stopSelf(); return START_NOT_STICKY }
        if (lock == null) lock = getSystemService(PowerManager::class.java).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "woodpile:job").apply { setReferenceCounted(false) }
        h.removeCallbacks(look); look.run(); return START_NOT_STICKY
    }
    private fun note(): Notification { val r = WoodpileApp.app?.running; val s = r?.progress?.share
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE); val stop = PendingIntent.getService(this, 1, Intent(this, JobService::class.java).setAction(STOP), PendingIntent.FLAG_IMMUTABLE)
        return Notification.Builder(this, "jobs").setSmallIcon(R.drawable.ic_note).setContentTitle(r?.title ?: "Woodpile").setContentText(r?.sub).setOngoing(true).setOnlyAlertOnce(true).setContentIntent(open).setProgress(1000, ((s ?: 0f) * 1000).toInt(), s == null).addAction(Notification.Action.Builder(null, "Stop", stop).build()).build() }
    private fun end() { h.removeCallbacks(look); lock?.takeIf { it.isHeld }?.release(); stopForeground(STOP_FOREGROUND_REMOVE); stopSelf() }
    /** Android gives this kind of service six hours a day. The job itself goes on as long as Woodpile stays alive. */
    override fun onTimeout(id: Int, type: Int) = end()
    override fun onDestroy() { h.removeCallbacks(look); lock?.takeIf { it.isHeld }?.release(); super.onDestroy() }
}
