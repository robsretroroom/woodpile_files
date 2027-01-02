package app.hearth.woodpile

import app.hearth.woodpile.player.Subtitles
import app.hearth.woodpile.ui.*
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.nio.file.Files

/** Settings, backups, updates, words: everything that can be checked without drawing it. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class LogicTest {
    // ---- settings ----
    @Test fun aBrokenSettingsFileFallsBackToTheLastGoodOne() { val d = Files.createTempDirectory("s").toFile(); val s = Store(d)
        s.save(Settings(accent = 3)); s.save(Settings(accent = 4)); File(d, "settings.json").writeText("{ \"theme\": \"Li"); assertEquals(3, Store(d).load().accent) }
    @Test fun unknownSettingsOfANewerVersionDoNotHurt() { val d = Files.createTempDirectory("s").toFile(); File(d, "settings.json").writeText("""{"theme":"Light","soon":5}"""); assertEquals("Light", Store(d).load().theme) }
    /** A new setting has to be decided on: in the backup, or only for this device. */
    @Test fun everySettingIsInTheBackupOrBelongsToTheDevice() {
        val all = Json.parseToJsonElement(Settings.json.encodeToString(Settings.serializer(), Settings())).jsonObject.keys
        val inBackup = setOf("theme", "accent", "seeThrough", "matchHearth", "hearthButtons", "confirmIsB", "controller", "sounds", "soundVolume", "vibration", "animations", "hidden", "foldersFirst", "sort", "sorts", "grids", "pins", "background", "resume", "subtitleSize", "weeklyBackup", "autoUpdate", "prerelease")
        assertEquals("decide for each new setting", all, inBackup + Settings.DEVICE); assertTrue(inBackup.none { it in Settings.DEVICE })
        assertEquals(inBackup, Json.parseToJsonElement(Backups.text(Settings())).jsonObject.keys)
    }

    // ---- backups ----
    /** "See-through menus" is off at first, also for settings from before it; a backup brings it back, and one that doesn't name it leaves it as it is, like every other setting. */
    @Test fun seeThroughMenusInTheSettingsAndTheBackup() { val old = Settings.json.decodeFromString(Settings.serializer(), "{\"theme\":\"Light\",\"accent\":3}"); assertEquals("Light", old.theme); assertFalse("off after the update", old.seeThrough)
        val on = Settings(seeThrough = true); assertTrue(Backups.merged(Settings(), Backups.text(on))!!.seeThrough); assertFalse(Backups.merged(on, Backups.text(Settings()))!!.seeThrough)
        val before = kotlinx.serialization.json.JsonObject(Json.parseToJsonElement(Backups.text(Settings(accent = 4))).jsonObject - "seeThrough").toString(); for (s in listOf(on, Settings())) { val n = Backups.merged(s, before)!!; assertEquals(4, n.accent); assertEquals(s.seeThrough, n.seeThrough) } }
    @Test fun aBackupBringsTheSettingsBackAndLeavesTheDeviceAlone() {
        val t = Backups.text(Settings(theme = "Light", accent = 5, pins = listOf("/a"), lastFolder = "/x", setupDone = true)); val n = Backups.merged(Settings(lastFolder = "/mine"), t)!!
        assertEquals("Light", n.theme); assertEquals(5, n.accent); assertEquals(listOf("/a"), n.pins); assertEquals("/mine", n.lastFolder); assertFalse(n.setupDone)
        assertNull(Backups.merged(Settings(), "nonsense")); assertNull(Backups.merged(Settings(), "{\"a\":1}"))
    }
    @Test fun whatWasSetByHandInTheSetupStays() {
        val back = Settings(theme = "Light", matchHearth = true, hearthButtons = true, confirmIsB = false)
        val now = Settings(setupByHand = listOf("match", "confirm"), matchHearth = false, confirmIsB = true, confirmLetter = "A")
        val r = SetupScreen.keep(now, back)
        assertFalse(r.matchHearth); assertTrue(r.confirmIsB); assertEquals("A", r.confirmLetter); assertFalse("the learned button wins over Hearth's", r.hearthButtons); assertEquals("Light", r.theme)
        val none = SetupScreen.keep(Settings(), back); assertTrue(none.matchHearth); assertTrue(none.hearthButtons)
        assertFalse(SetupScreen.keep(Settings(setupByHand = listOf("layout"), hearthButtons = false), back).hearthButtons)
    }
    private fun pile(f: (Pile) -> Unit) { val p = Pile().fill(); try { f(p) } finally { p.gone() } }
    @Test fun theNewestTenStayAndTheOneJustWrittenAlways() = pile { p ->
        val d = File(p.card.root, "Hearth/Backups"); for (i in 0..9) File(d, "woodpile-backup-2027010$i-101010.json").writeText("{}"); File(d, "cauldron-backup-20200101-101010.json").writeText("x")
        val a = p.app(); val f = a.backups.write()!!; assertTrue("the clock was wrong before: the new one stays", f.isFile); assertEquals(10, a.backups.list().size); assertTrue(File(d, "cauldron-backup-20200101-101010.json").isFile) }
    @Test fun noHearthFolderNoBackupAnywhere() = pile { p -> p.out = true; val a = p.app(s = { it.copy(weeklyBackup = true, hearthFolder = File(p.card.root, "Hearth").path) }); File(p.inner.root, "Hearth/Roms").mkdirs(); a.refresh()
        assertNull("Hearth's folder is on the card that is out: no other one is taken", a.backups.write()); a.backups.weekly(); assertEquals(emptyList<File>(), p.inner.root.walk().filter { it.name.startsWith("woodpile-backup") }.toList()) }
    @Test fun aWeeklyBackupOnlyWhenSomethingChanged() = pile { p -> val a = p.app(); val s = Settings(setupDone = true, weeklyBackup = true); val now = Pile.NOW
        assertTrue(a.backups.due(s, now)); val done = s.copy(lastBackup = now, lastPrint = Backups.text(s)); assertFalse(a.backups.due(done.copy(accent = 2), now + Pile.DAY)); assertFalse("nothing changed", a.backups.due(done, now + 8 * Pile.DAY))
        assertTrue(a.backups.due(done.copy(accent = 2), now + 8 * Pile.DAY)); assertTrue("a backup in the future counts as due", a.backups.due(done.copy(accent = 2, lastBackup = now + 90 * Pile.DAY), now)) }

    /** Before an update: only when something changed since the newest one, among the ten, and silent. */
    private fun idle() = org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
    private fun asked(p: Pile) = p.asked.count { it.startsWith("install") }
    private val apk = File("Woodpile.apk")
    @Test fun aBackupBeforeEveryUpdate() = pile { p -> val a = p.app(); val d = File(p.card.root, "Hearth/Backups"); fun mine() = d.listFiles()!!.filter { it.name.startsWith(Backups.PREFIX) }
        a.updates.ready(apk); idle(); assertEquals("also with the weekly one switched off", 1, mine().size); assertEquals(Backups.text(a.s), mine()[0].readText()); assertEquals(Pile.NOW, a.s.lastBackup); assertEquals(Backups.text(a.s), a.s.lastPrint); assertEquals(1, asked(p)); assertNull("silent", a.note); assertTrue(a.overlays.isEmpty())
        p.clock += Pile.DAY; a.updates.ready(apk); idle(); assertEquals("nothing changed", 1, mine().size); assertEquals(2, asked(p)); assertTrue(a.overlays.isEmpty())
        a.change { it.copy(accent = 4) }; for (i in 1..11) { p.clock += Pile.DAY; a.change { it.copy(subtitleSize = 100 + i) }; a.updates.ready(apk); idle() }; assertEquals("the newest ten", 10, mine().size); assertEquals(13, asked(p)); assertEquals(Backups.text(a.s), a.backups.list().first().readText())
        mine().forEach { it.delete() }; a.updates.ready(apk); idle(); assertEquals("the files are gone, so there is none any more", 1, mine().size) }
    @Test fun withoutAHearthFolderTheUpdateAsks() = pile { p -> File(p.card.root, "Hearth").deleteRecursively(); asks(p, p.app(), "There is no Hearth folder, so Woodpile has no place for a backup of your settings."); assertTrue(p.top.walk().none { it.name.startsWith(Backups.PREFIX) }) }
    /** The card is out: nothing is installed before someone says so, and the focus stands on "Not now". */
    private fun asks(p: Pile, a: App, words: String) { a.updates.ready(apk); idle(); assertEquals("not yet", 0, asked(p)); val q = a.top as Question; assertEquals("Not now", "b:0", q.focus.at); assertEquals(words, q.text); a.press(Btn.A); idle(); assertEquals("not now", 0, asked(p)); assertTrue(a.overlays.isEmpty())
        a.updates.ready(apk); idle(); (a.top as Question).press("b:1"); idle(); assertEquals("anyway", 1, asked(p)); assertTrue(a.overlays.isEmpty()) }
    private val gone = "The Hearth folder is not there, so your settings could not be backed up. Its SD card may be out."
    @Test fun withTheCardOutTheUpdateAsks() = pile { p -> val h = File(p.card.root, "Hearth").path; p.out = true; File(p.inner.root, "Hearth/Roms").mkdirs(); asks(p, p.app(s = { it.copy(hearthFolder = h) }), gone); assertTrue("nothing on another storage", p.inner.root.walk().none { it.name.startsWith(Backups.PREFIX) }) }
    @Test fun withTheCardOutTheUpdateAsksWithoutHearthToo() = pile { p -> p.out = true; asks(p, p.app(s = { it.copy(lastBackup = Pile.NOW - Pile.DAY) }), gone) }
    @Test fun whenTheBackupFailsTheUpdateAsks() = pile { p -> val d = File(p.card.root, "Hearth/Backups"); d.deleteRecursively(); d.writeText("no folder"); val a = p.app(); asks(p, a, "Your settings could not be backed up into the Hearth folder. There may be no room on its storage."); assertEquals("it doesn't count as made", 0L, a.s.lastBackup) }

    // ---- the trash ----
    @Test fun afterALeapOfTheClockTheTrashWaitsSevenDays() = pile { p -> val a = p.app(); a.trashNow(listOf(File(p.card.root, "Download/Notes.txt"))); fun lies() = a.trash.list(p.card).size
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle(); assertEquals(1, lies()); fun day(d: Long) { p.clock = Pile.NOW + d * Pile.DAY; a.daily(); org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle() }
        for (d in 50L..56L) { day(d); assertEquals("day $d", 1, lies()) }; day(57); assertEquals(0, lies()) }

    // ---- updates ----
    @Test fun versions() {
        assertTrue(Updates.newer("0.3.0", "0.3.0-rc9")); assertTrue(Updates.newer("0.3.0-rc10", "0.3.0-rc9")); assertTrue(Updates.newer("0.10.0", "0.9.9")); assertFalse(Updates.newer("0.3.0-rc1", "0.3.0-rc1")); assertFalse(Updates.newer("0.2.9", "0.3.0-rc1"))
        val j = """[{"tag_name":"v0.3.1-rc1","prerelease":true,"assets":[{"name":"Woodpile-0.3.1-rc1.apk","browser_download_url":"https://b"}]},{"tag_name":"v0.3.0","body":"x","assets":[{"name":"Woodpile-0.3.0.apk","browser_download_url":"https://a"}]},{"tag_name":"latest-debug","assets":[]},{"tag_name":"v9.0.0","draft":true}]"""
        assertEquals("0.3.0", Updates.pick(j, false)!!.version); assertEquals("0.3.1-rc1", Updates.pick(j, true)!!.version); assertNull(Updates.pick(j, false)!!.sha)
    }
    private fun releases(vararg v: String) = v.joinToString(",", "[", "]") { x -> val t = x.removePrefix("-"); """{"tag_name":"v$t","prerelease":${'-' in t},"body":"","assets":[${if (x.startsWith("-")) "" else """{"name":"Woodpile-$t.apk","browser_download_url":"https://x/$t.apk"},{"name":"Woodpile-$t.apk.sha256","browser_download_url":"https://x/$t.apk.sha256"}"""}]}""" }
    /** What [have] is offered when GitHub answers with [json], through the same way as in the app. */
    private fun offered(have: String, json: String, s: (Settings) -> Settings = { it }): String? { var r: String? = null; pile { p -> val a = p.app(s = s); a.version = have; a.updates.fetch = { json }; a.updates.check(true); org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle(); assertTrue(a.s.lastCheck > 0); r = a.updates.release?.version }; return r }
    /** GitHub's real order: of several versions from one day rc9 stands before rc10. A "-" before a version: it has no APK. */
    @Test fun updatesTakeTheHighestVersion() {
        val day = releases("0.3.0-rc9", "0.3.0-rc8", "0.3.0-rc7", "0.3.0-rc10", "0.2.0")
        assertEquals("0.3.0-rc10", offered("0.3.0-rc9", day)); assertEquals("0.3.0-rc10", offered("0.3.0-rc7", day)); assertNull("nothing newer", offered("0.3.0-rc10", day)); assertNull("never an older one", offered("0.3.0", day)); assertNull(offered("0.4.0-rc1", day))
        val full = releases("0.3.0-rc9", "0.3.0", "0.3.0-rc10"); assertEquals("a test version finds the full one", "0.3.0", offered("0.3.0-rc10", full)); assertEquals("also without test versions", "0.3.0", offered("0.3.0-rc10", full) { it.copy(prereleaseSet = true) })
        assertEquals("one without an APK is passed over", "0.3.0-rc10", offered("0.3.0-rc9", releases("-0.3.0-rc11", "0.3.0-rc9", "0.3.0-rc10"))); assertNull(offered("0.3.0-rc9", releases("-0.3.0-rc10", "0.3.0-rc9")))
    }
    @Test fun testVersionsAreIncludedInATestVersionUntilSomeoneChooses() { val l = releases("0.4.0-rc1", "0.3.0"); fun on(v: String, s: (Settings) -> Settings = { it }): Boolean { var r = false; pile { p -> val a = p.app(s = s); a.version = v; r = a.testVersions }; return r }
        assertTrue(on("0.3.0-rc4")); assertFalse(on("0.3.0")); assertFalse("switched off", on("0.3.0-rc4") { it.copy(prereleaseSet = true) }); assertTrue("switched on", on("0.3.0") { it.copy(prerelease = true, prereleaseSet = true) }); assertTrue("switched on before there was a note of it", on("0.3.0") { it.copy(prerelease = true) })
        assertEquals("0.4.0-rc1", offered("0.3.0-rc4", l)); assertNull(offered("0.3.0", l)); assertEquals("0.3.0", offered("0.3.0-rc4", l) { it.copy(prereleaseSet = true) }) }
    @Test fun whatChangedNamesThisVersion() = pile { p -> val a = p.app(); val t = Updates.changes(a.changesText()!!, a.version); assertNotNull("CHANGELOG.md has no part for ${a.version}", t); assertTrue(t!!.contains("- ")) }
    @Test fun everyLicenceHasItsText() = pile { p -> val l = p.app().licences(); assertTrue(l.size > 20); l.forEach { assertTrue(it.name, it.licence.isNotEmpty() && it.owner.isNotEmpty() && it.text.length > 200) } }

    // ---- words ----
    @Test fun sizesAndDays() { java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("UTC"))
        assertEquals("999 B", Words.size(999)); assertEquals("1 KB", Words.size(1000)); assertEquals("3.1 MB", Words.size(3_100_000)); assertEquals("41 GB", Words.size(41_000_000_000)); assertEquals("1 GB", Words.size(999_600_000))
        assertEquals("Today, 16:48", Words.date(Pile.NOW, Pile.NOW, true)); assertEquals("Yesterday", Words.date(Pile.NOW - Pile.DAY, Pile.NOW, true)); assertEquals("1:02:03", Words.long(3_723_000)); assertEquals("0:09", Words.long(9_000)) }
    @Test fun kinds() { assertEquals(Kind.PICTURE, Kind.of("A.PNG")); assertEquals(Kind.ARCHIVE, Kind.of("a.tar.gz")); assertEquals(Kind.GAME, Kind.of("a.sfc")); assertEquals(Kind.SAVE, Kind.of("a.srm")); assertEquals(Kind.DOCUMENT, Kind.of("README")) }
    @Test fun oldSubtitlesKeepTheirLetters() {
        assertEquals("Grüße", Subtitles.text("Grüße".toByteArray(charset("windows-1252")))); assertEquals("Grüße", Subtitles.text("\uFEFFGrüße".toByteArray())); assertEquals("こんにちは、せかい", Subtitles.text("こんにちは、せかい".toByteArray(charset("Shift_JIS")))); assertEquals("Hé", Subtitles.text(byteArrayOf(-1, -2) + "Hé".toByteArray(Charsets.UTF_16LE)))
        val d = Files.createTempDirectory("v").toFile(); listOf("Film.mkv", "Film.srt", "Film.en.srt", "Filmed.srt", "Other.srt").forEach { File(d, it).writeText("x") }; assertEquals(listOf("en", ""), Subtitles.beside(File(d, "Film.mkv")).map { it.second })
    }

    // ---- Hearth and the setup ----
    @Test fun matchHearthTakesTheLookAndTheButtons() = pile { p -> val a = p.app(); a.withHearth("light", "Mint", "right", "A"); assertFalse(a.following); a.change { it.copy(matchHearth = true, hearthButtons = true) }
        assertTrue(a.following); assertFalse(a.pal.isDark); assertEquals(1, a.accent); assertTrue(a.letters.confirmIsB); assertEquals("A", a.letter(Btn.A)); assertEquals("B", a.letter(Btn.B)); assertEquals("X", a.letter(Btn.X)); assertEquals(40, a.link.volume) }
    @Test fun longNamesAreCutInTheMiddle() { fun at(n: Int, s: String) = Words.short(s) { it.length <= n }
        assertEquals("Screenshot_…-112403.png", at(23, "Screenshot_20261229-112403.png")); assertEquals("Notes.txt", at(9, "Notes.txt"))
        val l = "A picture from the last evening of the summer holidays (2).tar.gz"; for (n in 14..40) { val c = at(n, l); assertTrue(c, c.length in n - 1..n && c.endsWith(".tar.gz") && c.startsWith("A") && '…' in c) }
        val e = "🔥🔥🔥🔥🔥🔥🔥🔥🔥🔥👩‍👩‍👧‍👦👩‍👩‍👧‍👦.png"; for (n in 6..e.length) { val c = at(n, e).split("…"); assertTrue(e.startsWith(c[0])); assertTrue(e.endsWith(c.last())); c.forEach { p -> assertFalse(p.isNotEmpty() && (p.first().isLowSurrogate() || p.last().isHighSurrogate())) } }
        at(1, "abcdef.png"); at(0, "a"); at(0, "ab"); at(1, "abc") }
}
