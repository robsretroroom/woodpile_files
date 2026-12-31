package app.hearth.woodpile

import app.hearth.woodpile.firelight.fireLicenceParagraphs
import app.hearth.woodpile.firelight.fireLicenceText
import app.hearth.woodpile.ui.parseLicences
import app.hearth.woodpile.ui.withoutRules
import org.junit.Assert.*
import org.junit.Test
import java.io.File

/** The licence texts fill any width: the kit joins the lines of a paragraph, and in Woodpile's files never a word changes. */
class LicenceTextTest {
    private val root = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "NOTICE.md").exists() }
    private fun file(n: String) = listOf(File(root, n), File(root, "licences/$n")).first { it.isFile }.readText()
    private fun words(s: String) = s.split(Regex("""\s+""")).filter { it.isNotEmpty() }
    private fun drawn(s: String) = s.length >= 5 && s.all { it == '-' || it == '=' }
    /** The lines as they are shown, without their indent. */
    private fun lines(n: String) = fireLicenceParagraphs(withoutRules(file(n)).trim()).flatMap { it.split("\n") }.map { it.trim() }
    private fun begins(n: String, vararg s: String) { val l = lines(n); s.forEach { x -> assertTrue("$n: a line begins with “$x”", l.any { it.startsWith(x) }) } }
    private fun alone(n: String, vararg s: String) { val l = lines(n); s.forEach { x -> assertTrue("$n: “$x” has a line of its own", x in l) } }
    private fun joined(n: String, vararg s: String) { val l = lines(n); s.forEach { x -> assertTrue("$n: “$x” stands inside a line", l.any { x in it }) } }

    @Test fun everyLicenceKeepsItsWords() { val notice = file("NOTICE.md"); val names = ArrayList<String>(); val shown = parseLicences(notice) { names += it; file(it) }; val bare = parseLicences(notice) { null }; assertTrue(shown.size > 20); assertEquals("each has a file", shown.size, names.size)
        shown.forEachIndexed { i, l -> assertEquals(l.name, words(bare[i].text) + words(file(names[i]).lines().filterNot { drawn(it.trim()) }.joinToString("\n")), words(fireLicenceText(l.text))) }
        assertEquals("every file is shown", File(root, "licences").list()!!.toSet() + "LICENSE", names.toSet()) }
    @Test fun aParagraphIsOneLineWithAnEmptyLineAfterIt() { assertEquals(listOf("  One two three.", "Four five"), fireLicenceParagraphs("  One\ntwo  \n   three.\n\n \n\nFour\nfive\n"))
        joined("LICENSE", "designed to take away your freedom to share and change the works.  By contrast, the GNU General Public License is intended"); assertFalse(fireLicenceParagraphs(file("LICENSE")).any { it.isBlank() }) }
    @Test fun titlesStayAlone() { alone("LICENSE", "GNU GENERAL PUBLIC LICENSE", "Version 3, 29 June 2007", "Preamble"); alone("Apache-2.0.txt", "Apache License", "Version 2.0, January 2004"); alone("FreeType.txt", "Introduction", "0. Definitions"); alone("Fraunces.txt", "PREAMBLE", "PERMISSION & CONDITIONS", "DISCLAIMER") }
    @Test fun linksStayAlone() { alone("LICENSE", "<https://www.gnu.org/licenses/>.", "<https://www.gnu.org/licenses/why-not-lgpl.html>."); alone("Fraunces.txt", "http://scripts.sil.org/OFL"); alone("Apache-2.0.txt", "http://www.apache.org/licenses/") }
    @Test fun copyrightLinesStayAlone() { alone("HarfBuzz.txt", "Copyright © 2009  Keith Stribley", "Copyright © 2016  Igalia S.L."); alone("Expat.txt", "Copyright (c) 2001-2025 Expat maintainers"); alone("LICENSE", "Copyright (C) <year>  <name of author>"); alone("Fontconfig.txt", "© 2019 Unicode®, Inc."); alone("dav1d.txt", "All rights reserved.")
        joined("FreeType.txt", "Project is copyright (C) 1996-2000  by David Turner, Robert Wilhelm"); joined("libarchive.txt", "is Copyright by Tim Kientzle and is subject") }
    /** The parts of Fontconfig's file that are comments of source code keep every line. */
    @Test fun fontconfigsCommentsStayAsTheyAre() { val stars = file("Fontconfig.txt").split("\n").map { it.trim() }.filter { it.startsWith("* ") }; assertTrue(stars.size > 80); assertEquals(stars, lines("Fontconfig.txt").filter { it.startsWith("* ") }) }
    /** The year that the font itself names. */
    @Test fun theFontsCopyright() = begins("Fraunces.txt", "Copyright 2020 The Fraunces Project Authors")
    /** Lines that are only drawn are left out, with one empty line in their place. Fewer than five signs, and signs beside words, stay. */
    @Test fun drawnLinesAreLeftOut() { val all = File(root, "licences").list()!!.toList() + "LICENSE"; assertTrue("some files have them", all.sumOf { n -> file(n).lines().count { drawn(it.trim()) } } > 15); all.forEach { n -> assertTrue(n, lines(n).none(::drawn)) }
        assertEquals("Title\n\nText here\n\n----\nmore -----\n\nend", fireLicenceText(withoutRules("Title\n=====\nText\nhere\n\n  ----------  \n\n----\nmore -----\n\nend"))); begins("FreeType.txt", "--- end of FTL.TXT ---"); alone("FreeType.txt", "Introduction", "Legal Terms", "\"\"\""); alone("Fraunces.txt", "SIL OPEN FONT LICENSE Version 1.1 - 26 February 2007"); alone("Fontconfig.txt", "/*", "*/", "*") }
    @Test fun everyListEntryBeginsALine() {
        begins("LICENSE", "a) The work must carry", "e) Convey the object code using"); begins("LGPL-3.0.txt", "0) Convey the Minimal", "1) Use a suitable", "e) Provide Installation"); begins("Apache-2.0.txt", "1. Definitions.", "(a) You must give", "(d) If the Work"); begins("Fraunces.txt", "1) Neither", "5) The Font")
        begins("libarchive.txt", "* Except as listed", "1. Redistributions", "2. Redistributions", "libarchive/mtree.5"); begins("libunibreak.txt", "1. The origin", "2. Altered", "3. This notice"); begins("FreeType.txt", "o We don't promise", "o Redistribution in binary"); begins("zstd.txt", "* Neither the name")
        assertEquals("right below each other", listOf("Things:\n- one more\n* two more.\n1. Three more;\nb) Four.\n(c) Five."), fireLicenceParagraphs("Things:\n- one\n  more\n* two\n  more.\n1. Three\n   more;\nb) Four.\n(c) Five.")) }
    /** Lines that only happen to begin like an entry. */
    @Test fun aNormalLineStaysInItsParagraph() { joined("LGPL-2.1.txt", "recompiling it.  And you must show them", "the rights that we gave you.  You must make sure"); joined("LICENSE", "with two steps: (1) assert copyright", "added under section 7.  This requirement", "modified versions of it) with contractual") }
}
