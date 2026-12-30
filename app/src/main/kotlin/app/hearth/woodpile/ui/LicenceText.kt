package app.hearth.woodpile.ui

// Wildfire's rule (LicenceText.kt there), with the kinds of list entry that stand in Woodpile's licence files.

private val linkLine = Regex("""\s*([A-Z][A-Za-z ]*: )?<?https?://\S+""")
private val copyrightLine = Regex("""\bCopyright (\([cC]\)|©|\[|\d)|^\s*©""")
/** A file named in a list of files, one on each line. */
private val fileLine = Regex("""\s*[\w.]+(/[\w.]+)+""")
/** A heading in capitals right above its text. */
private val capitals = Regex("""[A-Z][A-Z &]{4,28}""")
/** "- ", "* " and "• " always begin an entry. The stars down the side of a comment count too: joined, they would stand in the middle of a sentence. */
private val bullet = Regex("""\s*[-*•]\s+\S.*""")
/** "1. ", "a) ", "(a) " or "o ". Inside a paragraph a normal line can begin like that by chance, see [beginsEntry]. */
private val numbered = Regex("""\s*(\(?(\d{1,2}|[a-z])[.)]|o)\s+\p{Lu}.*""")

/** A title is centred in the licence files with a deep indent. */
private fun isTitle(line: String) = line.length - line.trimStart().length >= 18
/** A line made only of signs: ---- or ====, and the ends of a comment. */
private fun isSigns(line: String) = line.none { it.isLetterOrDigit() }
/** Lines that stay on their own, whatever is above or below them. */
private fun standsAlone(line: String) = isSigns(line) || isTitle(line) || linkLine.matches(line) || copyrightLine.containsMatchIn(line) || fileLine.matches(line)
/** Whether [line] begins a list entry right below [above]: a numbered one only with a capital, and where the sentence before it is over. */
private fun beginsEntry(line: String, above: String) = bullet.matches(line) || numbered.matches(line) && above.trimEnd().last() in ".:;"

/**
 * The text of a licence file as paragraphs, the fixed lines of each one joined, so it fills any width. Titles, links, copyright lines,
 * lines made only of signs and the beginning of a list entry keep a line of their own. Only line breaks and the spaces around them change,
 * never a word.
 */
internal fun licenceParagraphs(text: String): List<String> = text.trimEnd().split(Regex("""\n(?:[ \t\r]*\n)+""")).map { block -> val lines = block.split("\n")
    buildString { lines.forEachIndexed { i, line ->
        if (i == 0) append(line.trimEnd())
        else if (i == 1 && capitals.matches(lines[0].trimEnd())) append('\n').append(line.trim())
        else if (standsAlone(line) || standsAlone(lines[i - 1]) || beginsEntry(line, lines[i - 1])) append('\n').append(line.trimEnd())
        else append(' ').append(line.trim())
    } } }
