package app.hearth.woodpile.files

import java.io.File

/** Runs in a process of its own, slowly, until the test kills it. */
fun main(a: Array<String>) {
    val slow = object : Disk() {
        override fun wrote(path: java.nio.file.Path, bytes: Long) = Thread.sleep(25)
        override fun rename(from: java.nio.file.Path, to: java.nio.file.Path) { Thread.sleep(15); super.rename(from, to); Thread.sleep(15) }
    }
    val v = listOf(Volume("a", "a", File(a[0]), false), Volume("b", "b", File(a[1]), true))
    val m = Mover({ v }, Trash(slow), Journal(File(a[2]), slow), HearthRules { v.map { it.root } }, slow)
    println("ready")
    m.move(listOf(File(a[0], "one"), File(a[0], "S")), File(a[1]), ask = { Answer(Choice.REPLACE) })
    Thread.sleep(5000)
}
