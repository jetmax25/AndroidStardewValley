package com.pickledgames.stardewvalleyguide.caveguide

import android.app.Application
import android.app.LocaleManager
import android.os.LocaleList
import com.pickledgames.stardewvalleyguide.l10n.L10n
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptions
import com.pickledgames.stardewvalleyguide.ui.design.ListSort
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale

/**
 * ASV-690: the Cave Guide's A–Z against iOS `localizedCaseInsensitiveCompare`. Every expected order below was read off
 * `compare(_:options: .caseInsensitive, locale:)` on an iOS 27.0 simulator (macOS Foundation gives the same order), with
 * the language set as the first preferred language.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class CaveNameOrderTest {
    private val saved = Locale.getDefault()

    @After
    fun restore() {
        Locale.setDefault(saved)
        L10n.reset()
    }

    /** The device's first language, as a tag's resource qualifier (`sv-rSE`). */
    private fun speak(language: String) {
        val locale = Locale.forLanguageTag(language)
        RuntimeEnvironment.setQualifiers(if (locale.script.isEmpty()) "+${locale.language}" else "+b+${locale.language}+${locale.script}")
    }

    private fun sorted(language: String, names: List<String>): List<String> {
        speak(language)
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
        speak("en-US")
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
        // Kanji comes right after kana, before Greek, Cyrillic and Hangul.
        assertEquals(listOf("z", "たいまつ", "把", "α", "я", "한"), sorted("ja-JP", listOf("한", "я", "α", "把", "たいまつ", "z")))
        assertEquals(listOf("火把", "a", "ñ", "nz", "o", "ö", "z", "たいまつ"), sorted("zh-Hans-CN", names))
    }

    @Test
    fun theLanguageIsThePlayersFirstNotTheOneAndroidPutInFront() {
        val names = listOf("z", "ö", "o")
        val swedish = listOf("o", "z", "ö")
        val german = listOf("o", "ö", "z")
        val app = RuntimeEnvironment.getApplication()
        L10n.install(app)
        speak("sv-SE")
        // What Android does for a Swedish then German phone: German, which the app has words for, becomes the default.
        Locale.setDefault(Locale.GERMANY)
        assertEquals(swedish, names.sortedWith(CaveNameOrder.comparator<String>(name = { it })))
        // The app's own language setting wins over the device's.
        app.getSystemService(LocaleManager::class.java).applicationLocales = LocaleList.forLanguageTags("de-DE")
        assertEquals(german, names.sortedWith(CaveNameOrder.comparator<String>(name = { it })))
    }

    @Test
    fun theForgeUsesIt() {
        speak("en-US")
        val names = listOf("Fire-Ice", "Firefly", "fire", "Fire Fly", "Fíre")
        val enchantments = names.mapIndexed { index, name -> template.copy(id = "$index", name = name) }
        assertEquals(
            listOf("fire", "Fíre", "Fire Fly", "Fire-Ice", "Firefly"),
            ForgeBrowser(enchantments).entries.map { it.enchantment.name },
        )
    }

    @Test
    fun thePrepChecklistUsesIt() {
        speak("en-US")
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
