package com.pickledgames.stardewvalleyguide.assistant

/**
 * A passage of the guides as it is shown (ASV-705). The corpus is raw wiki text: tables, image addresses and markup.
 * iOS shows it as it is (`AssistantEngine.swift:101-109` at `034ccf35`), which the exit demo found unreadable. Only the
 * shown text changes: the search, its passages, their order, the links and the length limit stay iOS's.
 *
 * - A table row becomes one line, "Name — Header: value, …"; its header and separator are not shown, nor an image cell.
 * - A bullet, a row and a heading start a line; other lines run on, as iOS joins them.
 * - No web address, `imageURL`, wiki attribute or tag.
 */
internal object PassageText {

    /** [body] cleaned and cut to [limit] characters, at a word, with "…"; empty when nothing readable is left. */
    fun shown(body: String, limit: Int): String = cut(clean(body), limit)

    fun clean(body: String): String {
        val lines = stripMarkup(body).split('\n').map { it.trim() }
        val out = StringBuilder()
        var headers = emptyList<String>()
        var brokeLast = false

        fun add(text: String, breaks: Boolean) {
            val tidy = text.replace(SPACES, " ").trim()
            if (tidy.isEmpty()) return
            if (out.isNotEmpty()) out.append(if (breaks || brokeLast) '\n' else ' ')
            out.append(tidy)
            brokeLast = breaks
        }

        for ((index, line) in lines.withIndex()) {
            when {
                line.isEmpty() -> headers = emptyList()
                SEPARATOR.matches(line) -> Unit
                line.startsWith("|") -> {
                    val cells = cells(line)
                    if (lines.getOrNull(index + 1)?.let(SEPARATOR::matches) == true) {
                        headers = cells
                    } else {
                        add(row(cells, headers), breaks = true)
                    }
                }
                // A wiki table's column titles say nothing alone; one with an id names what follows.
                line.startsWith("!") -> if (ID_ATTRIBUTE.containsMatchIn(line)) add(plain(line.substringAfterLast('|')), true)
                line.startsWith("{|") || line.startsWith("|}") -> Unit
                line.startsWith("*") || line.startsWith("- ") || line == "-" -> {
                    val text = plain(line.replaceFirst(BULLET, ""))
                    // "- -" is a wiki table's row break.
                    if (text.any(Char::isLetterOrDigit)) add("• $text", breaks = true)
                }
                line.startsWith("=") -> add(plain(line.trim('=', ' ')), breaks = true)
                else -> add(plain(line.trimStart(':')), breaks = false)
            }
        }
        return out.toString()
    }

    private fun cells(line: String): List<String> = line.removePrefix("|").removeSuffix("|").split('|').map { plain(it) }

    private fun row(cells: List<String>, headers: List<String>): String {
        val named = cells.mapIndexed { index, cell -> headers.getOrNull(index).orEmpty() to cell }
            .filter { it.second.isNotEmpty() }
        val first = named.firstOrNull() ?: return ""
        val rest = named.drop(1).joinToString(", ") { (header, cell) ->
            if (header.isEmpty() || header.equals("Image", ignoreCase = true)) cell else "$header: $cell"
        }
        return if (rest.isEmpty()) first.second else "${first.second} — $rest"
    }

    /** A piece of one line with its attributes and pipes gone. */
    private fun plain(text: String): String =
        text.replace(ATTRIBUTES, "").replace('|', ' ').replace(SPACES, " ").trim()

    private fun stripMarkup(body: String): String {
        var text = body
        for ((pattern, replacement) in MARKUP) text = text.replace(pattern, replacement)
        return text
    }

    /** At most [limit] characters (grapheme clusters, as iOS's `prefix`), the "…" one of them. */
    private fun cut(text: String, limit: Int): String {
        if (SwiftText.length(text) <= limit) return text
        var seen = 0
        var end = text.length
        SwiftText.forEachCharacter(text) { from, _ ->
            if (seen == limit - 1) end = minOf(end, from)
            seen++
        }
        val head = text.substring(0, end)
        // Cut between words; a run with no break in the second half is cut where it is.
        val space = if (text[end].isWhitespace()) end else head.indexOfLast { it.isWhitespace() }
        val kept = if (space > end / 2) head.substring(0, space) else head
        return kept.trimEnd(' ', '\n', ',', ';', ':', '•', '—', '-', '(') + "…"
    }

    /** A list line's markers; a "-" before a digit is the number's, not a marker. */
    private val BULLET = Regex("^(?:[*: ]|-(?!\\d))+")
    private val SPACES = Regex("[ \\t\\u00A0]+")
    private val SEPARATOR = Regex("\\|?(\\s*:?-{3,}:?\\s*\\|)+(\\s*:?-{3,}:?)?\\s*")
    private val ID_ATTRIBUTE = Regex("\\bid\\s*=")
    private val ATTRIBUTES = Regex(
        "(?:\\b(?:id|style|class|rowspan|colspan|data-sort-value|align|valign|width|scope)\\s*=\\s*" +
            "(?:\"[^\"]*\"|[^\\s|]+)\\s*)+\\|?",
    )

    /** In this order: what holds a pipe or an address goes before the lines are read. */
    private val MARKUP = listOf(
        Regex("\\[Section truncated[^\\]]*]") to "",
        // The corpus's own note of where a table came from.
        Regex("(?m)^Parsed from \\S+.*$") to "",
        Regex("imageURL:\\s*\\S*") to "",
        Regex("(?:https?://|www\\.)\\S+") to "",
        Regex("\\b(?:[\\w-]+\\.)+(?:com|net|org)\\b(?:/\\S*)?") to "",
        Regex("\\[\\[(?:File|Image):[^\\]\\n]*(?:]]|$)", RegexOption.MULTILINE) to "",
        Regex("\\[\\[(?:[^\\]|\\n]*\\|)?([^\\]|\\n]*)]]") to "$1",
        Regex("\\[\\[|]]") to "",
        // Image names left outside links, and an image gallery's settings.
        Regex("File:HeartIcon\\w*\\.png") to "hearts",
        Regex("File:[^|\\]\\n]*?\\.(?:png|jpg|gif)") to "",
        Regex("\\|(?:link=[^|\\n]*|\\d+px)") to "",
        // A page's section, written bare: "Ginger Island#Beach Resort".
        Regex("(?<=\\p{L})#(?=\\p{L})") to " ",
        Regex("\\{\\{[^}\\n]*\\}\\}|\\|class=inline|\\}\\}|\\{\\{") to "",
        Regex("<ref[^>]*/>|<ref[^>]*>.*?</ref>|<ref\\b.*$", RegexOption.MULTILINE) to "",
        Regex("</?[a-zA-Z!][^>\\n]*>") to "",
        Regex("\\[\\d+]") to "",
        Regex("&nbsp;") to " ",
        Regex("&amp;") to "&",
        Regex("&lt;") to "<",
        Regex("&gt;") to ">",
        Regex("&quot;") to "\"",
        Regex("''+") to "",
        Regex(":Category:") to "",
    )
}
