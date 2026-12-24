package com.pickledgames.stardewvalleyguide.l10n

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The words Android reads from resources, not from the catalog (ASV-668): the manifest's labels and the app-widget
 * descriptions exist in every language's `values-*` folder. Debug-only resources are not shipped, so not checked.
 * The app's name is one name everywhere, and a language folder of `main` would win over the debug build's own.
 */
class ResourceTranslationTest {
    private val main = File("src/main")
    private val folders = listOf("values-es", "values-pt-rBR", "values-de", "values-fr", "values-b+zh+Hans", "values-ja")
    private val reference = Regex("@string/([A-Za-z0-9_.]+)")
    private val declared = Regex("""<string\s+name="([^"]+)"""")

    private fun names(folder: String): Set<String> = File(main, "res/$folder").listFiles().orEmpty()
        .flatMap { file -> declared.findAll(file.readText()).map { it.groupValues[1] }.toList() }
        .toSet()

    @Test
    fun everyStringAManifestOrAppWidgetNamesIsInAllSixLanguages() {
        val widgets = File(main, "res/xml").listFiles().orEmpty().filter { "<appwidget-provider" in it.readText() }
        assertEquals(3, widgets.size)
        val named = (widgets + File(main, "AndroidManifest.xml"))
            .flatMap { file -> reference.findAll(file.readText()).map { it.groupValues[1] }.toList() }
            .toSortedSet()
        assertTrue("widget_birthdays_label" in named && "app_name" in named)
        assertEquals(L10n.LANGUAGES.size, folders.size)
        val missing = folders.flatMap { folder -> (named - "app_name" - names(folder)).map { "$folder: $it" } }
        assertEquals(emptyList<String>(), missing)
        assertEquals(emptyList<String>(), folders.filter { "app_name" in names(it) })
    }
}
