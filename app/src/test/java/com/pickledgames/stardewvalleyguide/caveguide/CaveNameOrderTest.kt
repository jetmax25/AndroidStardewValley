package com.pickledgames.stardewvalleyguide.caveguide

import android.app.Application
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptions
import com.pickledgames.stardewvalleyguide.ui.design.ListSort
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale

/**
 * ASV-690: the Cave Guide's A–Z against iOS `localizedCaseInsensitiveCompare`. Every expected order below was read off
 * `compare(_:options: .caseInsensitive, locale:)` on an iOS 27.0 simulator, with the language set as the first
 * preferred language.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class CaveNameOrderTest {
    private val saved = Locale.getDefault()

    @After
    fun restore() = Locale.setDefault(saved)

    private fun sorted(language: String, names: List<String>): List<String> {
        Locale.setDefault(Locale.forLanguageTag(language))
        return names.sortedWith(CaveNameOrder.comparator<String>(name = { it }))
    }

    @Test
    fun spacesAndPunctuationCountAndComeBeforeDigitsWhichComeBeforeLetters() {
        val ios = listOf(
            " torch", "-torch", "'torch", "(torch)", "10", "2", "a b", "a-b", "ab", "apple pie", "apple-pie",
            "applepie", "apples", "torch",
        )
        assertEquals(ios, sorted("en-US", ios.reversed()))
    }

    @Test
    fun caseIsIgnoredAndAccentsAreKept() {
        Locale.setDefault(Locale.US)
        val order = CaveNameOrder.comparator<String>(name = { it })
        assertEquals(0, order.compare("apple", "APPLE"))
        assertEquals(0, order.compare("café", "CAFÉ"))
        assertEquals("composed and decomposed", 0, order.compare("café", "cafe\u0301"))
        assertEquals(0, order.compare("Strauß", "strauss"))
        assertEquals(0, order.compare("STRAUẞ", "strauss"))
        val ios = listOf("cafe", "café", "cafes", "resume", "resumé", "résumé", "rèsume")
        assertEquals(ios, sorted("en-US", ios.reversed()))
        // Names that tie keep the order given, unless an id settles it.
        assertEquals(listOf("b", "B"), sorted("en-US", listOf("b", "B")))
        assertEquals(
            listOf("B" to 1, "b" to 2),
            listOf("b" to 2, "B" to 1).sortedWith(CaveNameOrder.comparator({ it.first }, { "${it.second}" })),
        )
    }

    @Test
    fun theFirstLanguagesRulesApply() {
        val names = listOf("z", "ö", "o", "ñ", "nz", "火把", "a", "たいまつ")
        assertEquals(listOf("a", "ñ", "nz", "o", "ö", "z", "たいまつ", "火把"), sorted("en-US", names))
        assertEquals(listOf("a", "nz", "ñ", "o", "ö", "z", "たいまつ", "火把"), sorted("es-ES", names))
        // A language the app has no words for still sorts by its own rules.
        assertEquals(listOf("a", "ñ", "nz", "o", "z", "ö", "たいまつ", "火把"), sorted("sv-SE", names))
        // Japanese keeps Latin first; ICU's own Japanese order would put kana and kanji before it.
        assertEquals(listOf("a", "ñ", "nz", "o", "ö", "z", "たいまつ", "火把"), sorted("ja-JP", names))
        assertEquals(listOf("火把", "a", "ñ", "nz", "o", "ö", "z", "たいまつ"), sorted("zh-Hans-CN", names))
    }

    @Test
    fun theForgeUsesIt() {
        Locale.setDefault(Locale.US)
        val names = listOf("Fire-Ice", "Firefly", "fire", "Fire Fly", "Fíre")
        val enchantments = names.mapIndexed { index, name -> template.copy(id = "$index", name = name) }
        assertEquals(
            listOf("fire", "Fíre", "Fire Fly", "Fire-Ice", "Firefly"),
            ForgeBrowser(enchantments).entries.map { it.enchantment.name },
        )
    }

    @Test
    fun thePrepChecklistUsesIt() {
        Locale.setDefault(Locale.US)
        val state = PrepChecklistModel.state(
            categories = emptyList(),
            itemName = { null },
            farmId = 1L,
            snapshot = MinesPrepSnapshot(customItems = listOf("Torches", "torch", "-rope", "Tor ch", "Tórch", "10 torches")),
            options = ListDisplayOptions(sort = ListSort.ALPHABETICAL),
            searchText = "",
        )
        assertEquals(listOf("-rope", "10 torches", "Tor ch", "torch", "Tórch", "Torches"), state.shownTitles)
    }

    private val template = ForgeEnchantment(id = "", name = "", effect = "", appliesTo = emptyList(), innateSet = null, cost = emptyList())
}
