package com.pickledgames.stardewvalleyguide.l10n

import org.junit.Assert.assertFalse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.util.Locale
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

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
        // The translation's own text is marked, never an argument.
        assertEquals("2⟦ Tiere⟧", trn(2, "%lld animal", "%lld animals"))
        assertEquals("b⟦ / ⟧a", tr("%@ of %@", "a", "b"))
        L10n.use("en", null)
        assertEquals("⟦Done⟧", tr("Done"))
        assertEquals("Done", L("Done"))
    }

    @Test
    fun trncReadsACountedStringFromItsTable() {
        val hearts = { words: String ->
            """{"value": "%1${'$'}@: %#@hearts@", "subs": {"hearts": {"arg": 2, "plural": {"one": "%arg $words", "other": "%arg ${words}s"}}}}"""
        }
        val file = """{"strings": {"%@: %lld hearts": ${hearts("Herz")}},
            "tables": {"SaveImportFeature": {"%@: %lld hearts": ${hearts("Punkt")}}}}"""
        L10n.use("de", L10nMemorySource(mapOf("de" to file)))

        fun spoken(table: String, n: Int) = trnc(table, n, "%@: %lld heart", "%@: %lld hearts", "Sam", n)
        assertEquals("Sam: 1 Punkt", spoken("SaveImportFeature", 1))
        assertEquals("Sam: 2 Punkts", spoken("SaveImportFeature", 2))
        assertEquals("Sam: 2 Herzs", spoken("EventsFeature", 2))

        L10n.use("en", null)
        assertEquals("Sam: 1 heart", spoken("SaveImportFeature", 1))
        assertEquals("Sam: 2 hearts", spoken("SaveImportFeature", 2))
    }

    /** A cold start installs from `Application.onCreate` and again from the first activity: one read. */
    @Test
    fun aLanguageStillLoadingIsNotReadAgain() {
        val reads = AtomicInteger()
        val started = CountDownLatch(1)
        val release = CountDownLatch(1)
        val source = object : L10n.Source {
            override fun read(path: String): String? {
                reads.incrementAndGet()
                started.countDown()
                release.await(10, TimeUnit.SECONDS)
                return null
            }

            override fun overlays(): List<String> = emptyList()
        }
        try {
            L10n.install("fr", source)
            assertTrue(started.await(10, TimeUnit.SECONDS))
            L10n.install("fr", source)
        } finally {
            release.countDown()
        }
        tr("Anything")

        assertEquals(1, reads.get())
    }

    /** German is still being read when French is installed: French is what stays, also once German's read ends. */
    @Test
    fun theSecondOfTwoLanguageChangesDuringALoadWins() {
        val started = CountDownLatch(1)
        val release = CountDownLatch(1)
        var germanLoad: Thread? = null
        fun source(word: String, hold: Boolean) = object : L10n.Source {
            override fun read(path: String): String? {
                if (hold) {
                    germanLoad = Thread.currentThread()
                    started.countDown()
                    release.await(10, TimeUnit.SECONDS)
                }
                return if (path.startsWith("i18n/ios/")) """{"strings": {"Done": "$word"}}""" else null
            }

            override fun overlays(): List<String> = emptyList()
        }
        try {
            L10n.install("de", source("Fertig", hold = true))
            assertTrue(started.await(10, TimeUnit.SECONDS))
            L10n.install("fr", source("Terminé", hold = false))
            assertEquals("Terminé", tr("Done"))
        } finally {
            release.countDown()
        }
        val load = checkNotNull(germanLoad)
        load.join(10_000)
        assertFalse("German's load has ended", load.isAlive)

        assertEquals("fr", L10n.language)
        assertEquals("Terminé", tr("Done"))
    }

    /** A broken catalog is English, on the load thread and on the caller's: never a crash (ASV-673). */
    @Test
    fun aBrokenCatalogIsEnglish_andNothingIsThrown() {
        val uncaught = AtomicReference<Throwable>()
        val before = Thread.getDefaultUncaughtExceptionHandler()
        var load: Thread? = null
        val started = CountDownLatch(1)
        Thread.setDefaultUncaughtExceptionHandler { _, e -> uncaught.set(e) }
        try {
            L10n.install("es", object : L10n.Source {
                override fun read(path: String): String {
                    load = Thread.currentThread()
                    started.countDown()
                    return """{"strings": {"Done": {"plural": {}}}}"""
                }

                override fun overlays(): List<String> = emptyList()
            })
            assertTrue(started.await(10, TimeUnit.SECONDS))
            checkNotNull(load).join(10_000)

            assertEquals("Done", tr("Done"))
            assertNull(uncaught.get())
        } finally {
            Thread.setDefaultUncaughtExceptionHandler(before)
        }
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
