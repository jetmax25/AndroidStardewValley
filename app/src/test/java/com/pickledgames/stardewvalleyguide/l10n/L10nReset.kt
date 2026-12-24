package com.pickledgames.stardewvalleyguide.l10n

import org.junit.rules.ExternalResource
import java.io.File

/**
 * Put it on every test that touches [L10n]: after it the language is English again, with `pseudo` off and no misses.
 * English, not what stood before: an application under a German qualifier installs before the rules run, and the
 * next test in the same Robolectric sandbox, with a plain `Application`, would read German.
 */
class L10nReset : ExternalResource() {
    override fun after() = L10n.reset()
}

/** The app's own catalog files, read from the source tree, so no Android is needed. */
object L10nTestAssets : L10n.Source {
    private val root = File("src/main/assets")

    override fun read(path: String): String? = File(root, path).takeIf { it.isFile }?.readText()

    override fun overlays(): List<String> = File(root, "i18n/android").list().orEmpty().sorted()

    /** Installs [language] from these files. */
    fun use(language: String) = L10n.use(language, this)
}

/** A catalog held in memory: `ios` language files and overlay files, as JSON text. */
class L10nMemorySource(
    private val ios: Map<String, String> = emptyMap(),
    private val android: Map<String, String> = emptyMap(),
) : L10n.Source {
    override fun read(path: String): String? = when {
        path.startsWith("i18n/ios/") -> ios[path.removePrefix("i18n/ios/").removeSuffix(".json")]
        else -> android[path.removePrefix("i18n/android/")]
    }

    override fun overlays(): List<String> = android.keys.sorted()
}

/**
 * The allow files (`src/test/resources/i18n/allow/<group>.txt`): one `literal<TAB>reason` a line. A reason starting
 * `id:` excuses the literal in the source only; any other also excuses it in a sweep.
 */
object L10nAllow {
    private val directory = File("src/test/resources/i18n/allow")

    data class Entry(val literal: String, val reason: String) {
        val isSourceOnly: Boolean get() = reason.startsWith("id:")
    }

    fun parse(text: String): List<Entry> = text.lines()
        .filter { it.isNotBlank() && !it.startsWith("#") }
        .map {
            val tab = it.indexOf('\t')
            require(tab > 0 && it.substring(tab + 1).isNotBlank()) { "allow line needs literal<TAB>reason: $it" }
            Entry(it.substring(0, tab), it.substring(tab + 1).trim())
        }

    /** The entries of [groups]; with none, of every group. */
    fun of(vararg groups: String): List<Entry> {
        val files = if (groups.isEmpty()) {
            directory.listFiles().orEmpty().sortedBy { it.name }
        } else {
            groups.map { File(directory, "$it.txt") }
        }
        return files.flatMap { parse(it.readText()) }
    }
}
