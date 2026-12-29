package app.hearth.woodpile

import android.app.Service
import android.content.Intent
import android.os.Binder
import android.os.IBinder
import android.os.Parcel
import android.os.Process
import app.hearth.woodpile.files.*
import java.io.File
import java.nio.file.Path

/** Moves files slowly in a process of its own until the test kills it. Only in the debug build. */
class KillMe : Service() {
    /** Every step takes a moment, so a kill can hit each of them. */
    class Slow(private val d: Device) : Disk() {
        override fun there(path: Path) = d.there(path.toFile())
        override fun wrote(path: Path, bytes: Long) = Thread.sleep(20)
        override fun rename(from: Path, to: Path) { Thread.sleep(15); super.rename(from, to); Thread.sleep(15) }
    }
    override fun onBind(i: Intent?): IBinder = object : Binder() {
        override fun onTransact(code: Int, data: Parcel, reply: Parcel?, flags: Int): Boolean {
            if (code != 1) return super.onTransact(code, data, reply, flags)
            val from = File(data.readString()!!); val to = File(data.readString()!!); val notes = File(data.readString()!!)
            val d = (application as WoodpileApp).device; val disk = Slow(d); val v = d.volumes()
            val m = Mover({ v }, Trash(disk), Journal(notes, disk), HearthRules { v.map { it.root } }, disk)
            Thread { m.move(from.listFiles()!!.sortedBy { it.name }, to, ask = { Answer(Choice.REPLACE) }) }.start()
            reply?.writeInt(Process.myPid()); return true
        }
    }
}
