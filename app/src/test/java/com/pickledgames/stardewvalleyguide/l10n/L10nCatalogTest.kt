package com.pickledgames.stardewvalleyguide.l10n

import com.squareup.moshi.Moshi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.security.MessageDigest

/** Reading the catalog files and the specifier rule, shared with [L10nSourceTest]. */
internal object Catalogs {
    val json = Moshi.Builder().build().adapter(Any::class.java)

    @Suppress("UNCHECKED_CAST")
    fun map(node: Any?): Map<String, Any?> = node as? Map<String, Any?> ?: emptyMap()

    fun parse(text: String): Map<String, Any?> = map(json.fromJson(text))

    /** `ios/<language>.json` for each of the six languages. */
    fun ios(): Map<String, Map<String, Any?>> =
        L10n.LANGUAGES.associateWith { parse(File("src/main/assets/i18n/ios/$it.json").readText()) }

    /** Every overlay file, by name: key -> {language: value, state}. */
    fun overlays(): Map<String, Map<String, Any?>> =
        L10nTestAssets.overlays().associateWith { parse(File("src/main/assets/i18n/android/$it").readText()) }

    private val SPECIFIER = Regex("%%|%(?:(\\d+)\\$)?(?:#@(\\w+)@|(arg|@|lld|ld|d))")

    /**
     * The specifiers of [text] as `position:type`, sorted. `%#@name@` counts as [subs]' argument, typed as the key
     * types that position; `%arg` as [subArgument].
     */
    fun specifiers(
        text: String,
        subs: Map<String, Int> = emptyMap(),
        keyTypes: Map<Int, String> = emptyMap(),
        subArgument: Int? = null,
    ): List<String> {
        var next = 0
        val out = mutableListOf<String>()
        for (match in SPECIFIER.findAll(text)) {
            if (match.value == "%%") continue
            val name = match.groupValues[2]
            val type = match.groupValues[3]
            val position = match.groupValues[1].toIntOrNull()
            when {
                name.isNotEmpty() -> {
                    val arg = subs[name]
                    if (arg == null) {
                        out += "#@$name@"
                    } else {
                        next = maxOf(next, arg)
                        out += "$arg:${keyTypes[arg]}"
                    }
                }
                type == "arg" -> out += "$subArgument:${keyTypes[subArgument]}"
                else -> out += "${position ?: ++next}:$type"
            }
        }
        return out.sorted()
    }

    private fun isSubset(part: List<String>, whole: List<String>): Boolean {
        val rest = whole.toMutableList()
        return part.all { rest.remove(it) }
    }

    /**
     * What breaks the specifier rule in [value], a translation of [key]: a plural `one` form may omit specifiers,
     * every other form has exactly the key's.
     */
    fun problems(key: String, value: Any?): List<String> {
        val wanted = specifiers(key)
        val types = wanted.associate { it.substringBefore(':').toInt() to it.substringAfter(':') }
        val problems = mutableListOf<String>()
        fun check(text: Any?, where: String, expected: List<String>, subset: Boolean, found: (String) -> List<String>) {
            if (text !is String || text.isEmpty()) {
                problems += "$where: no text"
                return
            }
            val have = found(text)
            if (if (subset) !isSubset(have, expected) else have != expected) {
                problems += "$where: specifiers $have, the key has $expected"
            }
        }

        fun forms(plural: Map<String, Any?>, where: String, expected: List<String>, subArgument: Int?) {
            if ("other" !in plural) problems += "$where: no other form"
            for ((form, text) in plural) {
                if (form != "one" && form != "other") problems += "$where: unknown form $form"
                check(text, "$where [$form]", expected, form == "one") {
                    specifiers(it, keyTypes = types, subArgument = subArgument)
                }
            }
        }

        val entry = map(value)
        when {
            value is String -> check(value, "value", wanted, false) { specifiers(it) }
            "plural" in entry -> forms(map(entry["plural"]), "plural", wanted, null)
            "value" in entry -> {
                val subs = map(entry["subs"])
                val arguments = subs.mapValues { (map(it.value)["arg"] as Number).toInt() }
                check(entry["value"], "value", wanted, false) { specifiers(it, arguments, types) }
                for ((name, sub) in subs) {
                    val arg = arguments.getValue(name)
                    forms(map(map(sub)["plural"]), "sub $name", listOf("$arg:${types[arg]}"), arg)
                }
            }
            else -> problems += "unknown value shape: $value"
        }
        return problems.map { "\"$key\" $it" }
    }

    /** What is wrong with one overlay entry. */
    fun overlayProblems(key: String, entry: Map<String, Any?>): List<String> {
        val problems = mutableListOf<String>()
        for (language in L10n.LANGUAGES) {
            val value = entry[language]
            if (value == null) problems += "\"$key\" has no $language" else {
                problems += problems(key, value).map { "$language $it" }
            }
        }
        if (entry["state"] != "needs_review") problems += "\"$key\" is not marked needs_review"
        val unknown = entry.keys - L10n.LANGUAGES.toSet() - "state"
        if (unknown.isNotEmpty()) problems += "\"$key\" has unknown fields $unknown"
        return problems
    }
}

/** Every translation file is whole and obeys the specifier rule (ASV-660). */
class L10nCatalogTest {

    @Test
    fun everyIosEntryIsInAllSixLanguages_andKeepsTheSpecifiers() {
        val ios = Catalogs.ios()
        val keys = ios.getValue("de").let { Catalogs.map(it["strings"]).keys }
        assertTrue(keys.size > 1000)
        val problems = mutableListOf<String>()
        for ((language, file) in ios) {
            val strings = Catalogs.map(file["strings"])
            if (strings.keys != keys) problems += "$language: keys differ from de"
            for ((key, value) in strings) problems += Catalogs.problems(key, value).map { "$language $it" }
            for ((table, values) in Catalogs.map(file["tables"])) {
                for ((key, value) in Catalogs.map(values)) {
                    problems += Catalogs.problems(key, value).map { "$language $table $it" }
                }
            }
        }
        assertEquals(emptyList<String>(), problems)
    }

    @Test
    fun everyOverlayEntryIsInAllSixLanguages_andKeepsTheSpecifiers() {
        val problems = Catalogs.overlays().flatMap { (name, file) ->
            file.flatMap { (key, entry) -> Catalogs.overlayProblems(key, Catalogs.map(entry)).map { "$name: $it" } }
        }
        assertEquals(emptyList<String>(), problems)
    }

    @Test
    fun aKeyInTwoOverlayFilesIsTheSameInBoth() {
        assertEquals(emptyList<String>(), differing(Catalogs.overlays()))
    }

    private fun differing(overlays: Map<String, Map<String, Any?>>): List<String> =
        overlays.values.flatMap { it.entries }.groupBy({ it.key }, { it.value })
            .filter { it.value.distinct().size > 1 }.keys.toList()

    @Test
    fun theManifestMatchesTheGeneratedFiles() {
        val directory = File("src/main/assets/i18n/ios")
        val files = Catalogs.map(Catalogs.parse(File(directory, "MANIFEST.json").readText())["files"])
        assertEquals(directory.list().orEmpty().filter { it != "MANIFEST.json" }.toSet(), files.keys)
        assertEquals(6, files.size)
        for ((name, digest) in files) {
            val actual = MessageDigest.getInstance("SHA-256").digest(File(directory, name).readBytes())
                .joinToString("") { "%02x".format(it) }
            assertEquals(name, digest, actual)
        }
    }

    // Negative fixtures: the checks above can fail.

    @Test
    fun aSpecifierMissingFromAnOtherForm_orAddedToAOneForm_isRefused() {
        val key = "%lld chores left today"
        val good = mapOf("plural" to mapOf("one" to "1 Aufgabe", "other" to "%lld Aufgaben"))
        assertEquals(emptyList<String>(), Catalogs.problems(key, good))
        val dropped = mapOf("plural" to mapOf("one" to "1 Aufgabe", "other" to "Aufgaben"))
        assertEquals(1, Catalogs.problems(key, dropped).size)
        val added = mapOf("plural" to mapOf("one" to "%lld %@ Aufgabe", "other" to "%lld Aufgaben"))
        assertEquals(1, Catalogs.problems(key, added).size)
        assertEquals(1, Catalogs.problems("%@ of %@", "%@").size)
        assertEquals(emptyList<String>(), Catalogs.problems("%@ of %@", "%2\$@ von %1\$@"))
        val sub = mapOf(
            "value" to "%#@n@ · %2\$@",
            "subs" to mapOf("n" to mapOf("arg" to 1.0, "plural" to mapOf("other" to "%arg Ziele"))),
        )
        assertEquals(emptyList<String>(), Catalogs.problems("%lld targets · %@", sub))
        val silent = mapOf(
            "value" to "%#@n@ · %2\$@",
            "subs" to mapOf("n" to mapOf("arg" to 1.0, "plural" to mapOf("other" to "Ziele"))),
        )
        assertEquals(1, Catalogs.problems("%lld targets · %@", silent).size)
    }

    @Test
    fun anOverlayEntryWithoutALanguage_orWithUnequalCopies_isRefused() {
        val entry = L10n.LANGUAGES.associateWith<String, Any?> { "x" } + ("state" to "needs_review")
        assertEquals(emptyList<String>(), Catalogs.overlayProblems("Key", entry))
        assertEquals(listOf("\"Key\" has no ja"), Catalogs.overlayProblems("Key", entry - "ja"))
        val other = entry + ("de" to "y")
        assertEquals(listOf("Key"), differing(mapOf("a" to mapOf("Key" to entry), "b" to mapOf("Key" to other))))
    }
}
