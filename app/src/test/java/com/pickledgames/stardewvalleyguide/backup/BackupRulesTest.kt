package com.pickledgames.stardewvalleyguide.backup

import com.pickledgames.stardewvalleyguide.StardewApp
import com.pickledgames.stardewvalleyguide.database.StardewDatabase
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.today.TODAY_PREFERENCES
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/** The Auto Backup rules (ASV-620), read from the source files. */
class BackupRulesTest {

    private val expected = listOf(
        "database" to "STARDEW",
        "database" to "STARDEW-wal",
        "database" to "STARDEW-shm",
        "database" to "STARDEW-journal",
        "sharedpref" to "PREFS.xml",
        "sharedpref" to "list_display_options.xml",
        "sharedpref" to "today.xml",
    )

    private fun parse(path: String): Element =
        DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(File(path)).documentElement

    private fun Element.childElements(): List<Element> =
        (0 until childNodes.length).mapNotNull { childNodes.item(it) as? Element }

    /** The three include blocks, by name. */
    private fun blocks(): Map<String, Element> {
        val old = parse("src/main/res/xml/backup_rules.xml")
        assertEquals("full-backup-content", old.tagName)
        val new = parse("src/main/res/xml/data_extraction_rules.xml")
        assertEquals("data-extraction-rules", new.tagName)
        assertEquals(listOf("cloud-backup", "device-transfer"), new.childElements().map { it.tagName })
        return mapOf("full-backup-content" to old) + new.childElements().associateBy { it.tagName }
    }

    @Test
    fun everyBlockHasExactlyTheIncludesAndNoExclude() {
        blocks().forEach { (name, block) ->
            val children = block.childElements()
            assertEquals("$name: only includes", emptyList<String>(), children.map { it.tagName }.filter { it != "include" })
            assertEquals(name, expected, children.map { it.getAttribute("domain") to it.getAttribute("path") })
        }
    }

    @Test
    fun everyFileTheAppWritesIsDecided() {
        blocks().forEach { (name, block) ->
            val included = block.childElements().map { it.getAttribute("domain") to it.getAttribute("path") }.toSet()
            val database = StardewDatabase.DATABASE_NAME
            listOf(database, "$database-wal", "$database-shm", "$database-journal").forEach {
                assertTrue("$name drops farm data: $it", ("database" to it) in included)
            }
            listOf(StardewApp.PREFS, ListDisplayOptionsStore.PREFERENCES_NAME, TODAY_PREFERENCES).forEach {
                assertTrue("$name drops $it", ("sharedpref" to "$it.xml") in included)
            }
            listOf("ads_settings", "com.pickledgames.stardewvalleyguide_preferences").forEach {
                assertFalse("$name carries $it", ("sharedpref" to "$it.xml") in included)
            }
        }

        // Every getSharedPreferences call must name a store decided above, from any file. A new name fails here.
        val decided = setOf(StardewApp.PREFS, ListDisplayOptionsStore.PREFERENCES_NAME, TODAY_PREFERENCES)
        val references = mapOf(
            "StardewApp.PREFS" to StardewApp.PREFS,
            "ListDisplayOptionsStore.PREFERENCES_NAME" to ListDisplayOptionsStore.PREFERENCES_NAME,
            "TODAY_PREFERENCES" to TODAY_PREFERENCES,
        )
        val call = Regex("""getSharedPreferences\(\s*([^,)]+)""")
        val constant = Regex("""const val (\w+)(?:\s*:\s*String)?\s*=\s*"([^"]*)\"""")
        var calls = 0
        val undecided = mainSources().flatMap { file ->
            val source = file.readText()
            // A bare name means the constant this file declares.
            val declared = constant.findAll(source).associate { it.groupValues[1] to it.groupValues[2] }
            call.findAll(source).mapNotNull { match ->
                calls++
                val expression = match.groupValues[1].trim()
                val name = expression.removeSurrounding("\"").takeIf { it != expression }
                    ?: declared[expression] ?: references[expression]
                if (name in decided) null else "${file.name}: $expression"
            }.toList()
        }
        assertEquals("getSharedPreferences names not yet decided", emptyList<String>(), undecided)
        assertTrue("the scan found nothing", calls > 0)
    }

    @Test
    fun noOtherWayOfWritingABackedUpFileIsInUse() {
        // These write files the scan above does not see. Decide the file in the backup rules before allowing one.
        val banned = Regex(
            """getDefaultSharedPreferences|\bgetPreferences\(|preferencesDataStore|PreferenceDataStoreFactory|""" +
                """openFileOutput|\bfilesDir\b|getFilesDir|openOrCreateDatabase|SQLiteOpenHelper|getExternalFilesDir""",
        )
        // ASV-700: the one file that wraps Room's own open helper names these two types; every other ban holds there.
        val wrapper = Regex("""\b(Support|FrameworkSupport|Framework)SQLiteOpenHelper(Factory)?\b""")
        fun source(file: File): String =
            file.readText().let { if (file.name == "ProtectedOpenHelper.kt") it.replace(wrapper, "") else it }
        assertEquals(emptyList<String>(), mainSources().filter { banned.containsMatchIn(source(it)) }.map { it.name })
        val databases = mainSources().filter { "databaseBuilder(" in it.readText() }.map { it.name }
        assertEquals(listOf("StardewDatabase.kt"), databases)
    }

    @Test
    fun theManifestUsesTheRulesAndTheAgent() {
        val application = parse("src/main/AndroidManifest.xml").childElements().single { it.tagName == "application" }
        mapOf(
            "allowBackup" to "true",
            "fullBackupContent" to "@xml/backup_rules",
            "dataExtractionRules" to "@xml/data_extraction_rules",
            "backupAgent" to ".backup.StardewBackupAgent",
            "fullBackupOnly" to "true",
        ).forEach { (name, value) -> assertEquals(name, value, application.getAttribute("android:$name")) }
    }

    private fun mainSources(): List<File> =
        File("src/main/java").walkTopDown().filter { it.isFile && (it.extension == "kt" || it.extension == "java") }.toList()
}
