package com.pickledgames.stardewvalleyguide.l10n

import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.util.Locale

/** The lookup's rules (ASV-660), over a catalog held in memory. */
class L10nTest {
    @get:Rule
    val reset = L10nReset()

    private val ios = """
        {"strings": {
           "Done": "Erledigt",
           "%@ of %@": "%2$@ / %1$@",
           "Farm": "Hof",
           "Title": "iOS-Titel",
           "%lld animals": {"plural": {"one": "%lld Tier", "other": "%lld Tiere"}},
           "%lld targets · %@": {"value": "%#@targets@ · %2$@",
               "subs": {"targets": {"arg": 1, "plural": {"one": "%arg Ziel", "other": "%arg Ziele"}}}}
         },
         "tables": {"CoreUI": {"Done": "Fertig"}}}
    """

    private val overlay = """
        {"Title": {"es": "t", "pt-BR": "t", "de": "Android-Titel", "fr": "t", "zh-Hans": "t", "ja": "t", "state": "needs_review"}}
    """

    private fun install(language: String) {
        val file = if (language in listOf("zh-Hans", "ja")) {
            """{"strings": {"%lld animals": {"plural": {"one": "1", "other": "n=%lld"}}}}"""
        } else {
            """{"strings": {"%lld animals": {"plural": {"one": "one %lld", "other": "other %lld"}}}}"""
        }
        L10n.use(language, L10nMemorySource(mapOf(language to file)))
    }

    @Before
    fun german() {
        L10n.use("de", L10nMemorySource(mapOf("de" to ios), mapOf("test.json" to overlay)))
        L10n.clearMisses()
        L10n.pseudo = false
    }

    @Test
    fun positionalSpecifiersReorder() {
        assertEquals("10 / 3", tr("%@ of %@", 3, 10))
    }

    @Test
    fun aSubstitutionTakesItsFormFromItsOwnArgument() {
        assertEquals("1 Ziel · Farm", tr("%lld targets · %@", 1, "Farm"))
        assertEquals("2 Ziele · Farm", tr("%lld targets · %@", 2, "Farm"))
        assertEquals("1 Ziel · Farm", trn(1, "%lld target · %@", "%lld targets · %@", 1, "Farm"))
    }

    @Test
    fun pluralRules_atZeroOneAndTwo() {
        val expected = mapOf(
            "es" to listOf("other 0", "one 1", "other 2"),
            "de" to listOf("other 0", "one 1", "other 2"),
            "fr" to listOf("one 0", "one 1", "other 2"),
            "pt-BR" to listOf("one 0", "one 1", "other 2"),
            "zh-Hans" to listOf("n=0", "n=1", "n=2"),
            "ja" to listOf("n=0", "n=1", "n=2"),
        )
        for ((language, lines) in expected) {
            install(language)
            assertEquals(language, lines, (0..2).map { trn(it, "%lld animal", "%lld animals") })
            assertEquals(language, lines, (0..2).map { tr("%lld animals", it) })
        }
        L10n.use("en", null)
        assertEquals(listOf("0 animals", "1 animal", "2 animals"), (0..2).map { trn(it, "%lld animal", "%lld animals") })
    }

    @Test
    fun trnWithArgumentsChoosesByTheCount() {
        assertEquals("1 Tier", trn(1, "%lld animal", "%lld animals", 1))
        // The count picks the form even where the argument drawn is another number.
        assertEquals("5 Tier", trn(1, "%lld animal", "%lld animals", 5))
        assertEquals("1 chore left today", run {
            L10n.use("en", null)
            trn(1, "1 chore left today", "%lld chores left today")
        })
    }

    @Test
    fun trcReadsItsTableThenTheStrings() {
        assertEquals("Fertig", trc("CoreUI", "Done"))
        assertEquals("Erledigt", trc("AppShell", "Done"))
        assertEquals("Hof", trc("CoreUI", "Farm"))
        assertEquals("Erledigt", tr("Done"))
    }

    @Test
    fun theAndroidOverlayWinsOverIos() {
        assertEquals("Android-Titel", tr("Title"))
        assertEquals("Android-Titel", trc("CoreUI", "Title"))
    }

    @Test
    fun aMissingKeyIsEnglishAndRecorded() {
        assertEquals("No 3 here", tr("No %lld here", 3))
        assertEquals("1 cow", trn(1, "%lld cow", "%lld cows"))
        assertEquals(setOf("No %lld here", "%lld cows"), L10n.misses)
    }

    @Test
    fun englishFormatsTheKey_withoutAMiss() {
        L10n.use("en", null)
        assertEquals("Sunny Farm 100%", tr("%@ Farm 100%%", "Sunny"))
        assertEquals("2 of 3", tr("%2\$@ of %1\$@", 3, 2))
        assertEquals("7 and 8", tr("%ld and %d", 7, 8))
        assertEquals("%@ alone", tr("%@ alone"))
        assertEquals("Key", L("Key"))
        assertEquals(emptySet<String>(), L10n.misses)
    }

    @Test
    fun pseudoWrapsEveryResultOnce() {
        L10n.pseudo = true
        assertEquals("⟦Fertig⟧", trc("CoreUI", "Done"))
        assertEquals("⟦2 Tiere⟧", trn(2, "%lld animal", "%lld animals"))
        L10n.use("en", null)
        assertEquals("⟦Done⟧", tr("Done"))
        assertEquals("Done", L("Done"))
    }

    @Test
    fun locales() {
        val cases = mapOf(
            "en-US" to "en", "es-ES" to "es", "es-419" to "es", "pt-BR" to "pt-BR", "pt-PT" to "pt-BR",
            "de-AT" to "de", "fr-CA" to "fr", "ja-JP" to "ja", "zh-CN" to "zh-Hans", "zh" to "zh-Hans",
            "zh-Hans-CN" to "zh-Hans", "zh-Hans-SG" to "zh-Hans", "zh-Hant" to "en", "zh-Hant-CN" to "en",
            "zh-TW" to "en", "zh-HK" to "en", "zh-MO" to "en", "ko-KR" to "en", "it-IT" to "en",
        )
        assertEquals(cases, cases.mapValues { L10n.languageOf(Locale.forLanguageTag(it.key)) })
    }
}
