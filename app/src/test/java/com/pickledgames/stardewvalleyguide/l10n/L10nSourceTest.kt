package com.pickledgames.stardewvalleyguide.l10n

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The source scan (ASV-660): a small Kotlin tokenizer, so comments, templates and nesting are read as the compiler
 * reads them. It checks
 *
 * - every literal key of `tr` / `trc` / `trn` / `L`, in all of `src/main`: in all six languages, keeping the
 *   specifier rule, and `trc` where the translation differs between iOS tables;
 * - in the paths of `i18n/migrated/<group>.txt`: no other literal that reads as text;
 * - in all of `src/main`: no translation stored in a `val` of an object, a companion or a file, nor in an enum entry.
 *
 * It cannot see: a stored copy of a translating getter (`A(Words.DONE)`, `val ROWS = build()`, which would need the
 * call graph across files), an unwrapped single lower-case word, nor which `tr(variable)` reads an `L("…")` key, so
 * a key that differs between tables and is marked with `L` must be drawn with `trc` by hand. Only `src/main` is read.
 */
internal object SourceScan {
    class Token(val text: String, val line: Int, val isString: Boolean = false, val startsLine: Boolean = false)

    private val PUNCTUATION = listOf("->", "::", "?.", "==", "!=", ">=", "<=", "&&", "||", "+=", "-=", "?:")

    /** The source as tokens. A string is one token (its unescaped static text), then its `${…}` code in brackets. */
    fun tokens(source: String): List<Token> {
        val out = mutableListOf<Token>()
        var i = 0
        var line = 1
        var fresh = true

        fun add(text: String, isString: Boolean = false, at: Int = line) {
            out += Token(text, at, isString, fresh)
            fresh = false
        }

        fun code(untilBrace: Boolean) {
            var depth = 0
            while (i < source.length) {
                val c = source[i]
                when {
                    c == '\n' -> { line++; fresh = true; i++ }
                    c.isWhitespace() -> i++
                    source.startsWith("//", i) -> while (i < source.length && source[i] != '\n') i++
                    source.startsWith("/*", i) -> {
                        var open = 0
                        do {
                            when {
                                source.startsWith("/*", i) -> { open++; i += 2 }
                                source.startsWith("*/", i) -> { open--; i += 2 }
                                else -> { if (source[i] == '\n') { line++; fresh = true }; i++ }
                            }
                        } while (open > 0 && i < source.length)
                    }
                    c == '"' -> {
                        val raw = source.startsWith("\"\"\"", i)
                        i += if (raw) 3 else 1
                        val at = line
                        val text = StringBuilder()
                        val index = out.size
                        add("", isString = true, at = at)
                        while (i < source.length) {
                            if (raw && source.startsWith("\"\"\"", i) && !source.startsWith("\"\"\"\"", i)) { i += 3; break }
                            if (!raw && source[i] == '"') { i++; break }
                            if (!raw && source[i] == '\\') {
                                when (val next = source[i + 1]) {
                                    'n' -> text.append('\n')
                                    't' -> text.append('\t')
                                    'u' -> { text.append(source.substring(i + 2, i + 6).toInt(16).toChar()); i += 4 }
                                    else -> text.append(next)
                                }
                                i += 2
                            } else if (source.startsWith("\${", i)) {
                                i += 2
                                add("(")
                                code(untilBrace = true)
                                add(")")
                                text.append("\${}")
                            } else if (source[i] == '$' && i + 1 < source.length && (source[i + 1].isLetter() || source[i + 1] == '_')) {
                                i++
                                while (i < source.length && (source[i].isLetterOrDigit() || source[i] == '_')) i++
                                text.append("\${}")
                            } else {
                                if (source[i] == '\n') line++
                                text.append(source[i])
                                i++
                            }
                        }
                        out[index] = Token(text.toString(), at, isString = true, startsLine = out[index].startsLine)
                    }
                    c == '\'' -> {
                        i++
                        while (source[i] != '\'') i += if (source[i] == '\\') 2 else 1
                        i++
                        add("'")
                    }
                    c.isLetter() || c == '_' || c == '`' -> {
                        val start = i
                        i++
                        while (i < source.length && (source[i].isLetterOrDigit() || source[i] == '_' || source[i] == '`')) i++
                        add(source.substring(start, i))
                    }
                    else -> {
                        if (untilBrace && c == '}' && depth == 0) { i++; return }
                        if (c == '{') depth++
                        if (c == '}') depth--
                        val long = PUNCTUATION.firstOrNull { source.startsWith(it, i) }
                        add(long ?: c.toString())
                        i += long?.length ?: 1
                    }
                }
            }
        }
        code(untilBrace = false)
        return out
    }

    class Key(val function: String, val table: String?, val key: String, val line: Int)

    class Literal(val text: String, val line: Int)

    /** [singulars]: the `one` words of `trn` and `trnc`, which are drawn but are no catalog key. */
    class Found(val keys: List<Key>, val literals: List<Literal>, val stored: List<Int>, val singulars: List<String>)

    private val OPEN = setOf("(", "[", "{")
    private val CLOSE = setOf(")", "]", "}")
    private val TRANSLATIONS = setOf("tr", "trc", "trn", "trnc")
    private val EXEMPT_CALLS = setOf("require", "check", "error", "requireNotNull", "checkNotNull", "testTag")

    /** A call's opening bracket to the closing one, and its arguments' token ranges. */
    private class Call(val close: Int, val arguments: List<IntRange>)

    private fun call(tokens: List<Token>, open: Int): Call {
        var depth = 0
        var start = open + 1
        val arguments = mutableListOf<IntRange>()
        for (i in open until tokens.size) {
            val t = tokens[i]
            if (t.isString) continue
            if (t.text in OPEN) depth++
            if (t.text in CLOSE) depth--
            if (depth == 1 && t.text == ",") {
                arguments += start until i
                start = i + 1
            }
            if (depth == 0) {
                if (start < i) arguments += start until i
                return Call(i, arguments)
            }
        }
        return Call(tokens.lastIndex, arguments)
    }

    private fun isCall(tokens: List<Token>, i: Int): Boolean =
        !tokens[i].isString && tokens.getOrNull(i + 1)?.text == "(" && tokens.getOrNull(i - 1)?.text != "fun"

    fun scan(source: String): Found {
        val tokens = tokens(source)
        val keys = mutableListOf<Key>()
        val singulars = mutableListOf<String>()
        val exempt = BooleanArray(tokens.size)

        for (i in tokens.indices) {
            if (!isCall(tokens, i)) continue
            val name = tokens[i].text
            val dotted = tokens.getOrNull(i - 1)?.text
            val receiver = tokens.getOrNull(i - 2)?.text
            val isLog = dotted == "." && receiver == "Log"
            val isAnnotation = dotted == "@"
            if (name in EXEMPT_CALLS || isLog || isAnnotation) {
                var end = call(tokens, i + 1).close
                // The message of `require(…) { "…" }` is a lambda after the brackets.
                if (!isAnnotation && tokens.getOrNull(end + 1)?.text == "{") end = call(tokens, end + 1).close
                for (j in i..end) exempt[j] = true
                continue
            }
            val isTranslation = (name in TRANSLATIONS || name == "L") && (dotted != "." || receiver == "l10n")
            if (!isTranslation) continue
            val arguments = call(tokens, i + 1).arguments
            val (tableArgument, keyArguments) = when (name) {
                "trc" -> 0 to listOf(1)
                "trn" -> null to listOf(1, 2)
                "trnc" -> 0 to listOf(2, 3)
                else -> null to listOf(0)
            }
            // The catalog key is the last of them: `trn`'s and `trnc`'s `other`.
            val wanted = keyArguments.last()
            val table = tableArgument?.let { arguments.getOrNull(it) }?.let { literalsOf(tokens, it).singleOrNull() }
            for (index in keyArguments + listOfNotNull(tableArgument)) {
                val range = arguments.getOrNull(index) ?: continue
                for (j in range) if (tokens[j].isString) exempt[j] = true
            }
            for (index in keyArguments - wanted) {
                arguments.getOrNull(index)?.let { range -> singulars += literalsOf(tokens, range).map { it.text } }
            }
            arguments.getOrNull(wanted)?.let { range ->
                for (literal in literalsOf(tokens, range)) keys += Key(name, table?.text, literal.text, literal.line)
            }
        }

        // A test tag or a route named by its declaration: `const val TEST_TAG = "…"`, `fun rowTag(id) = "…"`.
        // Only that declaration's own string (and what is concatenated to it) is excused.
        for (i in tokens.indices) {
            if (tokens[i].isString || tokens[i].text !in setOf("val", "var", "fun")) continue
            var j = i + 1
            var name = ""
            while (j < tokens.size && tokens[j].text !in setOf("=", "(", ":", "{", "}", "by")) name = tokens[j++].text
            if (!Regex("TAG|ROUTE|Tag|Route|tag$|route$").containsMatchIn(name)) continue
            // Over a function's parameters and the declared type, to the `=`.
            if (tokens.getOrNull(j)?.text == "(") j = call(tokens, j).close + 1
            // A parameter's type ends at the next parameter too: `route: String, title: String = "…"`.
            if (tokens.getOrNull(j)?.text == ":") {
                var depth = 0
                while (j < tokens.size && !tokens[j].startsLine) {
                    val text = tokens[j].text
                    if (depth == 0 && text in setOf("=", "{", "}", ",", ")")) break
                    if (text == "(" || text == "<") depth++
                    if (text == ")" || text == ">") depth--
                    j++
                }
            }
            if (tokens.getOrNull(j)?.text != "=") continue
            j++
            while (j < tokens.size && tokens[j].isString) {
                exempt[j++] = true
                // The string's `${…}` code follows it, each in its own brackets.
                while (tokens.getOrNull(j)?.text == "(") j = call(tokens, j).close + 1
                if (tokens.getOrNull(j)?.text != "+") break
                j++
            }
        }

        val literals = tokens.indices
            .filter { tokens[it].isString && !exempt[it] && readsAsText(tokens[it].text) }
            .map { Literal(tokens[it].text, tokens[it].line) }
        return Found(keys, literals, stored(tokens), singulars)
    }

    private fun literalsOf(tokens: List<Token>, range: IntRange): List<Token> {
        // A literal inside a nested translation belongs to that call.
        val out = mutableListOf<Token>()
        var i = range.first
        while (i <= range.last) {
            val t = tokens[i]
            if (t.isString) out += t
            i = if (t.text in TRANSLATIONS && !t.isString && isCall(tokens, i)) call(tokens, i + 1).close + 1 else i + 1
        }
        return out
    }

    /** Two or more letters, and a space or a capital first. */
    fun readsAsText(literal: String): Boolean {
        val static = literal.replace("\${}", "")
        return static.count { it.isLetter() } >= 2 && (' ' in static || literal.first().isUpperCase())
    }

    private val DECLARATION_STARTS = setOf(
        "val", "var", "fun", "private", "public", "internal", "protected", "const", "override", "object", "class",
        "interface", "companion", "data", "enum", "sealed", "init", "lateinit", "abstract", "open", "@",
    )

    /** The lines of translations stored where they outlive a language change. */
    private fun stored(tokens: List<Token>): List<Int> {
        val lines = mutableListOf<Int>()
        /** One open brace: whether it holds process-wide vals, and for an enum body whether entries are still open. */
        class Scope(val isStatic: Boolean, var inEntries: Boolean)

        val scopes = mutableListOf<Scope>()
        var pending: String? = null
        var round = 0

        fun isTranslationAt(i: Int) = tokens[i].text in TRANSLATIONS && isCall(tokens, i)

        for (i in tokens.indices) {
            val t = tokens[i]
            if (t.isString) continue
            val isStatic = scopes.lastOrNull()?.isStatic ?: true
            when (t.text) {
                "(", "[" -> round++
                ")", "]" -> round--
                "object" -> pending = "object"
                "class", "interface" -> if (tokens.getOrNull(i - 1)?.text != "::") {
                    pending = if (tokens.getOrNull(i - 1)?.text == "enum") "enum" else "class"
                }
                "fun" -> pending = null
                "{" -> {
                    scopes += Scope(pending == "object" && round == 0, pending == "enum" && round == 0)
                    pending = null
                }
                "}" -> scopes.removeLastOrNull()
                ";" -> scopes.lastOrNull()?.inEntries = false
                "val", "var" -> if (round == 0) {
                    pending = null
                    if (isStatic) {
                        initializer(tokens, i)?.let { range ->
                            if (range.any(::isTranslationAt)) lines += t.line
                        }
                    }
                }
            }
            if (scopes.lastOrNull()?.inEntries == true && isTranslationAt(i)) lines += t.line
        }
        return lines
    }

    /** The tokens of the initializer of the property declared at [start]; null for one with a getter or none. */
    private fun initializer(tokens: List<Token>, start: Int): IntRange? {
        var i = start + 1
        var angle = 0
        while (i < tokens.size) {
            val t = tokens[i]
            if (angle == 0 && (t.text == "=" || t.text == "by")) break
            if (angle == 0 && (t.text == "get" || t.text == "{" || t.text == "}")) return null
            if (angle == 0 && t.startsLine && t.text in DECLARATION_STARTS) return null
            if (t.text == "<") angle++
            if (t.text == ">") angle--
            i++
        }
        val first = i + 1
        var depth = 0
        var j = first
        while (j < tokens.size) {
            val t = tokens[j]
            if (depth == 0 && j > first && t.startsLine && (t.text in DECLARATION_STARTS || t.text == "get" || t.text == "set")) break
            if (!t.isString && t.text in OPEN) depth++
            if (!t.isString && t.text in CLOSE && --depth < 0) break
            if (depth == 0 && t.text == ";") break
            j++
        }
        return first until j
    }

    /** The catalog as the checks need it. */
    class Catalog(
        private val ios: Map<String, Map<String, Any?>>,
        private val overlay: Map<String, Map<String, Any?>>,
    ) {
        private val conflicting: Set<String> = ios.values.flatMap { file ->
            Catalogs.map(file["tables"]).values.flatMap { Catalogs.map(it).keys }
        }.toSet()

        fun problems(key: Key): List<String> {
            val problems = mutableListOf<String>()
            val override = overlay[key.key]
            if (override != null) return Catalogs.overlayProblems(key.key, override)
            if (key.key in conflicting && key.function !in setOf("trc", "trnc", "L")) {
                problems += "\"${key.key}\" differs between iOS tables: call trc (trnc for a counted string) with the table"
            }
            for (language in L10n.LANGUAGES) {
                val file = ios.getValue(language)
                val table = key.table?.let { Catalogs.map(Catalogs.map(file["tables"])[it]) }
                val value = table?.get(key.key) ?: Catalogs.map(file["strings"])[key.key]
                if (value == null) {
                    problems += "\"${key.key}\" has no $language translation"
                } else {
                    problems += Catalogs.problems(key.key, value).map { "$language $it" }
                }
            }
            val knownInTable = key.table == null || key.key !in conflicting || ios.values.any {
                key.key in Catalogs.map(Catalogs.map(it["tables"])[key.table])
            }
            if (!knownInTable) problems += "\"${key.key}\" is not in table ${key.table}"
            return problems
        }
    }

    /** Keys and stored translations of [sources] (path to source). */
    fun problems(sources: Map<String, String>, catalog: Catalog): List<String> = sources.flatMap { (path, source) ->
        val found = scan(source)
        found.keys.flatMap { key -> catalog.problems(key).map { "$path:${key.line} $it" } } +
            found.stored.map { "$path:$it stores a translation: use a getter" }
    }

    /** Unwrapped text in [source], but for [allowed]. */
    fun unwrapped(path: String, source: String, allowed: Set<String>): List<String> =
        scan(source).literals.filter { it.text !in allowed }.map { "$path:${it.line} \"${it.text}\" is not translated" }
}

class L10nSourceTest {
    private val root = File("src/main/java/com/pickledgames/stardewvalleyguide")

    private fun sources(): Map<String, String> = root.walk().filter { it.extension == "kt" }
        .associate { it.relativeTo(root).path to it.readText() }

    private val catalog by lazy {
        SourceScan.Catalog(
            Catalogs.ios(),
            Catalogs.overlays().values.flatMap { it.entries }.associate { it.key to Catalogs.map(it.value) },
        )
    }

    @Test
    fun everyKeyIsTranslated_andNoTranslationIsStored() {
        assertEquals(emptyList<String>(), SourceScan.problems(sources(), catalog))
    }

    @Test
    fun migratedPathsHaveNoUnwrappedText() {
        val sources = sources()
        val groups = File("src/test/resources/i18n/migrated").listFiles().orEmpty()
        assertTrue(groups.any { it.name == "component.txt" })
        val allowed = HashMap<String, MutableSet<String>>()
        for (group in groups) {
            val literals = L10nAllow.of(group.nameWithoutExtension).map { it.literal }
            for (line in group.readLines().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }) {
                val covered = sources.keys.filter { it == line || it.startsWith("$line/") }
                assertTrue("${group.name}: no source at $line", covered.isNotEmpty())
                covered.forEach { allowed.getOrPut(it) { HashSet() }.addAll(literals) }
            }
        }
        val problems = allowed.toSortedMap().flatMap { (path, literals) ->
            SourceScan.unwrapped(path, sources.getValue(path), literals)
        }
        assertEquals(problems.joinToString("\n"), 0, problems.size)
    }

    /**
     * A plain allow entry excuses its word in the source scan and in every sweep that names its file, so a group's
     * own file may not hold a word the group also translates: an unwrapped copy of it would pass both. Such a word
     * goes in a narrow, sweep-only file ([NARROW]) named only by the sweeps that draw it untranslated.
     */
    @Test
    fun noAllowEntryExcusesAWordItsGroupTranslates() {
        assertEquals(emptyList<String>(), translatedAllowEntries(sources()))
    }

    /**
     * [files] are allow file names with their entries. A file is checked against the group its name starts with; a
     * sweep-only file of no group (no `migrated/` partner) is checked against every group's words.
     */
    private fun translatedAllowEntries(
        sources: Map<String, String>,
        files: Map<String, List<L10nAllow.Entry>> = allowFiles(),
    ): List<String> {
        val migrated = File("src/test/resources/i18n/migrated")
        val groups = migrated.listFiles().orEmpty().map { it.nameWithoutExtension }
        val translated = HashMap<String, Set<String>>()
        fun wordsOf(group: String) = translated.getOrPut(group) {
            val paths = File(migrated, "$group.txt").readLines().map { it.trim() }
                .filter { it.isNotEmpty() && !it.startsWith("#") }
            sources.filterKeys { file -> paths.any { file == it || file.startsWith("$it/") } }.values
                .flatMap { source -> SourceScan.scan(source).let { found -> found.keys.map { it.key } + found.singulars } }
                .toSet()
        }
        return files.toSortedMap().filterKeys { it !in NARROW }.flatMap { (name, entries) ->
            val group = name.substringBefore('-')
            val owners = if (group in groups) listOf(group) else groups
            val words = owners.flatMapTo(HashSet()) { wordsOf(it) }
            entries.filter { !it.isSourceOnly && it.literal in words }
                .map { "$name.txt: \"${it.literal}\" is translated screen text" }
        }
    }

    private fun allowFiles(): Map<String, List<L10nAllow.Entry>> =
        File("src/test/resources/i18n/allow").listFiles().orEmpty().map { it.nameWithoutExtension }
            .associateWith { L10nAllow.of(it) }

    /** A file of no group is still held to every group's words, a plural's `one` form among them. */
    @Test
    fun aSweepOnlyFileWithNoGroupIsHeldToEveryGroupsWords() {
        val sources = mapOf("farm/F.kt" to """fun f(n: Int) = trn(n, "One thing", "%lld things")""")
        fun entry(literal: String) = L10nAllow.Entry(literal, "a reason")

        val found = translatedAllowEntries(sources, mapOf("nogroup" to listOf(entry("One thing"), entry("g"))))

        assertEquals(listOf("nogroup.txt: \"One thing\" is translated screen text"), found)
    }

    private companion object {
        /** The sweep-only files: each is named by the few sweeps that draw its words as iOS does, in English. */
        val NARROW = setOf(
            "checklists-seasons", "explore-english", "farm-keg", "farm-seasons", "farm-typelines", "farm-typenames",
            "pro-goals", "progress-island", "progress-names", "shell-seasons", "villagers-dates", "villagers-names",
        )
    }

    // One negative fixture per rule.

    private val fixtureCatalog = SourceScan.Catalog(
        L10n.LANGUAGES.associateWith {
            Catalogs.parse("""{"strings": {"Hello there": "x", "Done": "x", "%@ left": "no"}, "tables": {"CoreUI": {"Done": "y"}}}""")
        },
        emptyMap(),
    )

    private fun problems(source: String) = SourceScan.problems(mapOf("F.kt" to source), fixtureCatalog)

    private fun unwrapped(source: String, vararg allowed: String) = SourceScan.unwrapped("F.kt", source, allowed.toSet())

    @Test
    fun aMissingKeyFails() {
        assertEquals(emptyList<String>(), problems("""fun f() = tr("Hello there")"""))
        assertEquals(6, problems("""fun f() = tr("Good bye")""").size)
        assertEquals(6, problems("""fun f(x: Boolean) = tr(if (x) "Hello there" else "Good bye")""").size)
        assertEquals(6, problems("""fun f() = trn(2, "Hello there", "Good byes")""").size)
        assertEquals(6, problems("""val x = L("Good bye")""").size)
        assertEquals(6, problems("""fun f(n: Int) = tr("Hello ${'$'}n")""").size)
        assertEquals("comments are not code", emptyList<String>(), problems("""/** `tr("…")` */ fun f() = 1 // tr("no")"""))
    }

    @Test
    fun aBrokenSpecifierFails() {
        assertEquals(6, problems("""fun f() = tr("%@ left", 1)""").size)
    }

    @Test
    fun aConflictingKeyThroughTrFails() {
        assertEquals(1, problems("""fun f() = tr("Done")""").size)
        assertEquals(emptyList<String>(), problems("""fun f() = trc("CoreUI", "Done")"""))
        assertEquals(1, problems("""fun f() = trc("CoreIU", "Done")""").size)
    }

    @Test
    fun anUnwrappedLiteralFails() {
        assertEquals(1, unwrapped("""fun f() = Text("Hello there")""").size)
        assertEquals(1, unwrapped("""fun f() = Text("Hello")""").size)
        assertEquals(1, unwrapped("""fun f(n: Int) = "${'$'}n of ${'$'}n"""").size)
        assertEquals(1, unwrapped("""fun f(x: Boolean) = "a ${'$'}{if (x) "Yes" else no}"""").size)
        assertEquals(1, unwrapped("""fun f() = tr("Hello there", "An Argument")""").size)
        val excused = """
            const val TEST_TAG: String = "A Tag"
            fun rowTag(id: String): String = "Row ${'$'}id"
            const val HOME_ROUTE = "Home/{id}"
            @Deprecated("Deprecated here")
            fun f() {
                require(true) { "Never drawn" }
                check(true) { "Never drawn" }
                error("Never drawn")
                Log.w("Tag Name", "Never drawn")
                Modifier.testTag("A Tag")
                trc("CoreUI", "Done")
                trn(1, "One cow", "%lld cows")
                L("Hello there")
                val plain = "lower" + "x" + " · "
            }
        """
        assertEquals(emptyList<String>(), unwrapped(excused))
        assertEquals(emptyList<String>(), unwrapped("""val x = "Allowed Name"""", "Allowed Name"))
    }

    @Test
    fun aCountedStringNamesItsTableThroughTrnc() {
        assertEquals(emptyList<String>(), problems("""fun f() = trnc("CoreUI", 2, "One", "Done")"""))
        assertEquals(1, problems("""fun f() = trnc("CoreIU", 2, "One", "Done")""").size)
        assertEquals(6, problems("""fun f() = trnc("CoreUI", 2, "Done", "Good byes")""").size)
        assertEquals("trn cannot name a table", 1, problems("""fun f() = trn(2, "One", "Done")""").size)
        assertEquals(emptyList<String>(), unwrapped("""fun f() = trnc("CoreUI", 2, "One cow", "%lld cows")"""))
    }

    /** A tag's or a route's name excuses its own string, never what stands after it. */
    @Test
    fun aTagOrRouteNameExcusesOnlyItsOwnString() {
        assertEquals(1, unwrapped("""fun f() { val tag = g(); Text("Hello there") }""").size)
        assertEquals(1, unwrapped("""fun TagsLine() { Text("Hello there") }""").size)
        assertEquals(1, unwrapped("""val rowTag = "A Tag"; val title = "Hello there"""").size)
        assertEquals(1, unwrapped("""fun homeRoute(id: String = g()): String { return "Hello there" }""").size)
        assertEquals(
            emptyList<String>(),
            unwrapped("""fun rowTag(id: Int): String = "Row ${'$'}{id + 1}" + " Tag" + id"""),
        )
    }

    /** A `route` or `tag` parameter does not excuse the default of the parameter after it. */
    @Test
    fun aRouteParameterDoesNotExcuseTheNextDefault() {
        assertEquals(1, unwrapped("""class C(val route: String, val title: String = "Hello there")""").size)
        assertEquals(1, unwrapped("""class C(val testTag: Map<String, Int>, val title: String = "Hello there")""").size)
        assertEquals(emptyList<String>(), unwrapped("""class C(val route: Map<String, Int> = m(), val tag: String = "A Tag")"""))
    }

    /** The message names both ways to give a table. */
    @Test
    fun aConflictNamesTrcAndTrnc() {
        val message = problems("""fun f() = tr("Done")""").single()
        assertTrue(message, "trc" in message && "trnc" in message)
    }

    @Test
    fun aStoredTranslationFails() {
        fun stored(source: String) = SourceScan.scan(source).stored.size
        assertEquals("top level", 1, stored("""val X = tr("a")"""))
        assertEquals("object", 1, stored("""object O { val X: String = tr("a") }"""))
        assertEquals("companion", 1, stored("""class C { companion object { private val x = trc("T", "a") } }"""))
        assertEquals("listOf", 1, stored("object O {\n  val X: List<String> = listOf(\n    \"a\",\n    tr(\"b\"),\n  )\n}"))
        assertEquals("by lazy", 1, stored("object O {\n  val X by lazy {\n    tr(\"a\")\n  }\n}"))
        assertEquals("continued line", 1, stored("val X =\n    \"a\" +\n        tr(\"b\")"))
        assertEquals("enum entry", 1, stored("""enum class E(val t: String) { A(tr("a")); val u: String get() = tr("b") }"""))
        assertEquals("getter", 0, stored("""object O { val X: String get() = tr("a") }"""))
        assertEquals("getter below", 0, stored("object O {\n  val X: String\n    get() = tr(\"a\")\n}"))
        assertEquals("function", 0, stored("""object O { fun x() = tr("a") }"""))
        assertEquals("local", 0, stored("""object O { fun x(): String { val y = tr("a"); return y } }"""))
        assertEquals("instance", 0, stored("""class C { val x = tr("a") }"""))
        assertEquals("plain val before", 0, stored("object O {\n  val A = 1\n  fun b() = tr(\"a\")\n}"))
    }
}
