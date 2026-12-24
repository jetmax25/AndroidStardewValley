package com.pickledgames.stardewvalleyguide.l10n

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * ASV-669: the whole app is covered. Every source file is either listed by some `i18n/migrated/<group>.txt` (so
 * [L10nSourceTest] proves it has no unwrapped text) or is one that draws nothing on the new shell. A new package, or a
 * new file outside every listed path, fails here until a translation group lists it.
 *
 * The packages in [DRAWS_NOTHING] were checked file by file at ASV-669: they hold the old View app (out of scope until
 * the cut-over deletes it, ASV-684) and code with no words of its own. The strings the new shell reaches in them are
 * ids, table, column, file and drawable names, log messages, guide data's own game names (D9, never translated) and
 * `repositories/FarmRepository.kt`'s stored farm name "Unnamed" (identity: drawn through `farm/FarmDisplayName.kt`).
 */
class L10nCompleteTest {
    private val root = File("src/main/java")
    private val app = "com/pickledgames/stardewvalleyguide/"

    private fun sources(): Map<String, String> = root.walk().filter { it.extension == "kt" || it.extension == "java" }
        .associate { it.relativeTo(root).invariantSeparatorsPath.removePrefix(app) to it.readText() }

    private fun listed(): List<String> = File("src/test/resources/i18n/migrated").listFiles().orEmpty()
        .flatMap { it.readLines() }.map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }

    /** The files no translation group lists and nothing excuses. */
    private fun uncovered(files: Collection<String>, listed: List<String>): List<String> = files.filter { path ->
        listed.none { path == it || path.startsWith("$it/") } &&
            path.substringBefore('/', "") !in DRAWS_NOTHING &&
            path !in EXCEPTIONS
    }.sorted()

    /** The files of the excused set that could draw: they would need a translation group. */
    private fun drawing(files: Map<String, String>): List<String> = files.filter { (path, source) ->
        (path.substringBefore('/', "") in DRAWS_NOTHING || path in EXCEPTIONS) &&
            (DRAWS.containsMatchIn(source) || drawsViews(path, source) || SourceScan.scan(source).keys.any { it.function != "L" })
    }.keys.sorted()

    /**
     * A toast, a View widget or a platform notification, outside the old View app (which is made of them) and the
     * [VIEW_EXCEPTIONS].
     */
    private fun drawsViews(path: String, source: String): Boolean =
        path.substringBefore('/', "") !in OLD_VIEW_APP && path !in VIEW_EXCEPTIONS && VIEWS.containsMatchIn(source)

    @Test
    fun everySourceFileIsTranslatedOrDrawsNothing() {
        val sources = sources()
        assertTrue(sources.size > 500)
        assertEquals("list these in an i18n/migrated file and translate them", emptyList<String>(), uncovered(sources.keys, listed()))
    }

    @Test
    fun nothingExcusedDraws() {
        assertEquals("these draw: list them in an i18n/migrated file", emptyList<String>(), drawing(sources()))
    }

    @Test
    fun everyExceptionIsAFileThatExists() {
        val sources = sources()
        assertEquals(emptyList<String>(), (EXCEPTIONS.keys + VIEW_EXCEPTIONS.keys).filter { it !in sources })
        assertEquals(
            "a view exception that has no view code any more",
            emptyList<String>(),
            VIEW_EXCEPTIONS.keys.filterNot { VIEWS.containsMatchIn(sources.getValue(it)) },
        )
        assertEquals(
            "a package that holds nothing any more",
            emptyList<String>(),
            DRAWS_NOTHING.filter { name -> sources.keys.none { it.startsWith("$name/") } },
        )
    }

    @Test
    fun aNewPackageOrRootFileIsUncovered() {
        val listed = listOf("shops", "farm/FarmDisplayName.kt")
        val files = listOf("shops/A.kt", "farm/FarmDisplayName.kt", "farm/B.kt", "shopsextra/C.kt", "newthing/D.kt", "E.kt", "utils/F.kt")
        assertEquals(listOf("E.kt", "farm/B.kt", "newthing/D.kt", "shopsextra/C.kt"), uncovered(files, listed))
    }

    @Test
    fun anExcusedFileThatDrawsIsFound() {
        val composable = "import androidx.compose.runtime.Composable\n@Composable fun X() = Unit"
        assertEquals(
            listOf("utils/A.kt", "utils/B.kt"),
            drawing(mapOf("utils/A.kt" to composable, "utils/B.kt" to "fun f() = tr(\"Hello\")", "utils/C.kt" to "fun str() = 1", "ui/D.kt" to composable)),
        )
    }

    @Test
    fun aToastAWidgetOrANotificationCounts_outsideTheOldViewApp() {
        val files = mapOf(
            "utils/A.kt" to "import android.widget.Toast",
            "utils/B.kt" to "fun f() = Toast.makeText(context, \"Hi\", 0)",
            "managers/C.kt" to "import android.app.Notification",
            "models/D.kt" to "import android.app.Notification.Builder",
            "utils/E.kt" to "import android.app.NotificationManager",
            "fragments/F.kt" to "import android.widget.TextView",
        )
        assertEquals(listOf("managers/C.kt", "models/D.kt", "utils/A.kt", "utils/B.kt"), drawing(files))
    }

    private companion object {
        val DRAWS_NOTHING = setOf(
            "activities", "adapters", "fragments", "views", "interfaces", "dagger", "database", "repositories",
            "models", "managers", "utils", "migration", "guidedata", "l10n",
        )

        /** File by file, outside those packages: path to why it draws nothing. */
        val EXCEPTIONS = mapOf(
            "StardewApp.kt" to "the Application: installs the catalog and starts SDKs",
        )

        /** Compose, Glance or a support notification. A translation asked for counts too, read by [SourceScan]. */
        val DRAWS = Regex("""import androidx\.(compose|glance)\.|NotificationCompat""")

        /** Platform UI. `android.app.NotificationManager` and `NotificationChannel` alone draw no words. */
        val VIEWS = Regex("""import android\.widget\.|\bToast\.makeText|android\.app\.Notification\b""")

        /** The shipped View app, deleted at the cut-over (ASV-684). */
        val OLD_VIEW_APP = setOf("activities", "adapters", "fragments", "views", "interfaces")

        /** File by file: View code the old app calls, whose words are Android string resources. */
        val VIEW_EXCEPTIONS = mapOf(
            "managers/PurchasesManager.kt" to "the old app's billing toast, a string resource",
            "utils/Extensions.kt" to "underlines an old View's text",
            "utils/FragmentUtil.kt" to "the old fragments' helpers, string resources",
            "utils/ImageUtil.kt" to "sets an old View's drawable",
        )
    }
}
