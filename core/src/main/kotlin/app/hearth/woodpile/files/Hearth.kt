package app.hearth.woodpile.files

import java.io.File

/**
 * What Woodpile may do in the Hearth folder (FIRELIGHT.md, "The Hearth folder"): everything the person asks for, but the
 * folder itself and its suite.json are never moved, renamed, replaced or deleted. The names are handed in from the kit's
 * HearthFolder.kt by the app, so they are spelled in one place only.
 */
class HearthRules(
    private val name: String = "Hearth", private val marker: String = "suite.json", private val roms: String = "Roms",
    val saves: String = "Saves", val backups: String = "Backups", private val skewer: String = "Skewer",
    /** The storages' topmost folders, and the folder Hearth itself names. */
    private val places: () -> List<File>,
) {
    /** Every Hearth folder on this device. */
    fun folders(): List<File> = places().flatMap { p ->
        listOf(p, File(p, name)).filter { it.name.equals(name, true) && it.isDirectory && (File(it, marker).exists() || File(it, roms).isDirectory) }
    }.distinctBy { it.absolutePath.lowercase() }

    private fun File.same(o: File) = absoluteFile.normalize().path.equals(o.absoluteFile.normalize().path, true)
    private fun File.inside(o: File) = (absoluteFile.normalize().path + "/").startsWith(o.absoluteFile.normalize().path + "/", true)

    /** The Hearth folder itself, its suite.json, or a folder one of them lies in. */
    fun fixed(f: File): Boolean = folders().any { h -> f.same(h) || f.same(File(h, marker)) || h.inside(f) }

    /** The Hearth folder [f] lies in, or null. */
    fun folderOf(f: File): File? = folders().firstOrNull { f.inside(it) }

    /** Which app needs [f]: only for what lies in Saves and Backups, or is one of them. "" when it is several apps'. */
    fun ownerOf(f: File): String? {
        val h = folderOf(f) ?: return null
        val rel = f.absoluteFile.normalize().path.drop(h.absoluteFile.normalize().path.length).trim('/').split('/').filter { it.isNotEmpty() }
        return when {
            rel.isEmpty() -> null
            rel[0].equals(saves, true) -> if (rel.size == 1) "" else if (rel[1].equals(skewer, true)) "Skewer" else "Cauldron"
            rel[0].equals(backups, true) -> {
                val app = if (rel.size == 1) null else if (rel[1].equals("Artwork", true)) rel.getOrNull(2) else rel[1].substringBefore("-backup-", "").ifEmpty { null }
                app?.replaceFirstChar { it.uppercase() } ?: ""
            }
            else -> null
        }
    }

    fun inSaves(f: File): Boolean = folderOf(f)?.let { f.inside(File(it, saves)) } ?: false
}
