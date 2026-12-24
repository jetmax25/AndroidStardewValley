package com.pickledgames.stardewvalleyguide.l10n

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.semantics.AccessibilityAction
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import com.squareup.moshi.Moshi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import java.io.File

/**
 * Draws a screen and proves everything it shows and says is translated (ASV-660):
 *
 * 1. drawn in English;
 * 2. drawn again with [L10n.pseudo] on: after the `⟦…⟧` spans (the translations' own text, never their arguments), the groups' allowed literals, guide-data
 *    strings that are not catalog keys and
 *    [seeded] names are removed, no letter may be left in any node's text or spoken words;
 * 3. drawn again in German: [L10n.misses] may hold only allowed keys.
 *
 * Each pass composes [screen]'s content from scratch with a new `ViewModelStoreOwner`, so build models inside the
 * content lambda (`remember { … }`), not outside it. Make the window tall enough (`@Config(qualifiers = …)`) for every
 * row of a lazy list to be composed: what is not composed is not checked. The test class needs [L10nReset].
 *
 * @param groups whose allow files apply (`i18n/allow/<group>.txt`); none means every group's.
 * @param seeded names the test itself put on screen (farm, player, note text).
 */
class L10nSweep(
    private val compose: ComposeContentTestRule,
    private vararg val groups: String,
    private val seeded: List<String> = emptyList(),
) {
    private val generation = mutableStateOf(0)
    private val content = mutableStateOf<(@Composable () -> Unit)?>(null)
    private var isSet = false

    /** The sweep-only files of the screen now swept, on top of [groups]. */
    private var also: List<String> = emptyList()

    private val base: List<String> by lazy {
        L10nAllow.of(*groups).filterNot { it.isSourceOnly }.map { it.literal } + seeded + guideStrings
    }

    private val allowed: List<String>
        get() {
            val more = if (also.isEmpty()) emptyList() else {
                L10nAllow.of(*also.toTypedArray()).filterNot { it.isSourceOnly }.map { it.literal }
            }
            return (base + more).filter { it.isNotEmpty() }.distinct().sortedByDescending { it.length }
        }

    /**
     * Sweeps one screen. [open] runs after every pass's draw: open the dialog, sheet or menu to check, or wait for the
     * data. It may find nodes by test tag, or by text written with `tr(…)`, which gives the pass's own words.
     * Call it again for the next screen. [also] names sweep-only allow files for this screen alone.
     */
    fun screen(open: () -> Unit = {}, also: List<String> = emptyList(), content: @Composable () -> Unit) {
        this.also = also
        L10n.use("en", null)
        L10n.pseudo = false
        show(content, open)

        L10n.pseudo = true
        show(content, open)
        assertAllTranslated()

        L10n.pseudo = false
        L10nTestAssets.use("de")
        L10n.clearMisses()
        show(content, open)
        assertNoMisses()
    }

    private fun show(screen: @Composable () -> Unit, open: () -> Unit) {
        compose.runOnUiThread {
            content.value = screen
            generation.value++
        }
        if (!isSet) {
            isSet = true
            compose.setContent {
                key(generation.value) {
                    val owner = remember {
                        object : ViewModelStoreOwner {
                            override val viewModelStore = ViewModelStore()
                        }
                    }
                    DisposableEffect(owner) { onDispose { owner.viewModelStore.clear() } }
                    CompositionLocalProvider(LocalViewModelStoreOwner provides owner) { content.value?.invoke() }
                }
            }
        }
        compose.waitForIdle()
        open()
        compose.waitForIdle()
    }

    /** Pass 2's check on what is on screen now, for a test that draws the app itself. */
    fun assertAllTranslated() {
        val texts = texts()
        assertTrue("nothing with text on screen: the sweep would pass vacuously", texts.isNotEmpty())
        val words = allowed
        val left = texts.filter { it !in LIBRARY_WORDS && residue(it, words).any(Char::isLetter) }
        assertEquals("not translated (left over: ${left.map { residue(it, words) }})", emptyList<String>(), left)
    }

    /** Pass 3's check: no key missing from the catalog, but an allowed one. */
    fun assertNoMisses() {
        val words = allowed.toSet()
        assertEquals("keys with no translation", emptyList<String>(), L10n.misses.filter { it !in words })
    }

    /** Every drawn and spoken string of every window (dialogs, sheets and menus are their own roots). */
    fun texts(): List<String> {
        compose.waitForIdle()
        val out = mutableListOf<String>()
        fun walk(node: SemanticsNode) {
            val config = node.config
            config.getOrNull(SemanticsProperties.Text)?.forEach { out += it.text }
            config.getOrNull(SemanticsProperties.EditableText)?.let { out += it.text }
            config.getOrNull(SemanticsProperties.ContentDescription)?.let { out += it }
            config.getOrNull(SemanticsProperties.StateDescription)?.let { out += it }
            config.getOrNull(SemanticsProperties.PaneTitle)?.let { out += it }
            config.getOrNull(SemanticsProperties.Error)?.let { out += it }
            config.getOrNull(SemanticsActions.CustomActions)?.forEach { out += it.label }
            for ((_, value) in config) (value as? AccessibilityAction<*>)?.label?.let { out += it }
            node.children.forEach(::walk)
        }
        compose.onAllNodes(isRoot(), useUnmergedTree = true).fetchSemanticsNodes().forEach(::walk)
        return out.filter { it.isNotBlank() }
    }

    private fun residue(text: String, words: List<String>): String {
        var left = text
        while (true) {
            val next = SPAN.replace(left, " ")
            if (next == left) break
            left = next
        }
        for (word in words) left = remove(left, word)
        return left
    }

    /** [text] without [word] where it stands as whole words. */
    private fun remove(text: String, word: String): String {
        var left = text
        var from = 0
        while (true) {
            val at = left.indexOf(word, from)
            if (at < 0) return left
            val end = at + word.length
            val joinsBefore = word.first().isLetter() && at > 0 && left[at - 1].isLetter()
            val joinsAfter = word.last().isLetter() && end < left.length && left[end].isLetter()
            if (joinsBefore || joinsAfter) {
                from = at + 1
            } else {
                left = left.substring(0, at) + " " + left.substring(end)
                from = at
            }
        }
    }

    private companion object {
        val SPAN = Regex("⟦[^⟦⟧]*⟧")

        /** What Material 3 says of its own dialogs and sheets: a whole string, in the library's own translations. */
        val LIBRARY_WORDS = setOf(
            "Dialog", "Bottom Sheet", "Close sheet", "Dismiss bottom sheet", "Drag handle", "tooltip", "show tooltip",
        )

        /** Guide-data fields that no screen draws: ids, file and sprite names, search words. */
        val METADATA = setOf(
            "id", "table", "tables", "spriteKey", "sourceId", "gameKey", "targetId", "requesterId", "giverId",
            "villagerId", "villagerIds", "ownerVillagerId", "attribution", "aliases", "term", "respecSourcePage",
        )

        /** Every catalog key. A screen that draws one of these untranslated is not excused by the guide data. */
        val catalogKeys: Set<String> by lazy {
            val ios = Catalogs.parse(File("src/main/assets/i18n/ios/de.json").readText())
            Catalogs.map(ios["strings"]).keys +
                Catalogs.map(ios["tables"]).values.flatMap { Catalogs.map(it).keys } +
                Catalogs.overlays().values.flatMap { it.keys }
        }

        /**
         * The guide data's names and texts, which are never translated (D9). Metadata fields, ids (one lower-case
         * word) and strings that are also catalog keys are left out: a real exception goes in an allow file.
         */
        val guideStrings: List<String> by lazy {
            val json = Moshi.Builder().build().adapter(Any::class.java)
            val out = LinkedHashSet<String>()
            fun walk(node: Any?) {
                when (node) {
                    is Map<*, *> -> node.forEach { (field, value) -> if (field !in METADATA) walk(value) }
                    is List<*> -> node.forEach(::walk)
                    is String -> if (node.length >= 2 && (' ' in node || node.first().isUpperCase())) out += node
                }
            }
            File("src/main/assets/guidedata").walk()
                .filter { it.extension == "json" && it.name != "MANIFEST.json" }
                .forEach { walk(json.fromJson(it.readText())) }
            out.filter { it !in catalogKeys }
        }
    }
}
