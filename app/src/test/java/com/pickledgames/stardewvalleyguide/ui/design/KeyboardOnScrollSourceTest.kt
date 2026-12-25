package com.pickledgames.stardewvalleyguide.ui.design

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * ASV-704: every file that draws a text field says how the player's drag closes its keyboard, so a new screen cannot
 * forget it. The behaviour of each way is [KeyboardOnScrollTest]'s (the festival page: `FestivalScreenTest`).
 */
class KeyboardOnScrollSourceTest {

    private val root = File("src/main/java/com/pickledgames/stardewvalleyguide/ui")

    /** How a field's screen is covered: [file] holds [call], or nothing scrolls it ([call] null) for the reason given. */
    private class Cover(val file: String, val call: String?, val reason: String = "")

    private val own = "closesKeyboardOnDrag("

    /** The shared list: its `LazyColumn` carries the drag ([StardewColumnsLazyColumn]). */
    private val columns = "StardewColumnsLazyColumn("

    private val screens = mapOf(
        "animals/AnimalEditorScreen.kt" to Cover("animals/AnimalEditorScreen.kt", "NotesEditorFrame("),
        "assistant/AssistantScreen.kt" to Cover("assistant/AssistantScreen.kt", own),
        "calendar/PrizeShopSection.kt" to Cover("calendar/FestivalDetailScreen.kt", own),
        "caveguide/FloorBrowserScreen.kt" to Cover("caveguide/FloorBrowserScreen.kt", own),
        "caveguide/PrepChecklistScreen.kt" to Cover("caveguide/PrepChecklistScreen.kt", "StardewListScreen("),
        "caveguide/ResourceFinderScreen.kt" to Cover("caveguide/ResourceFinderScreen.kt", own),
        "caveguide/VolcanoScreen.kt" to Cover("caveguide/VolcanoScreen.kt", columns),
        "checklists/communitycenter/CommunityCenterScreen.kt" to
            Cover("checklists/communitycenter/CommunityCenterScreen.kt", columns),
        "checklists/communitycenter/JojaChecklist.kt" to Cover("checklists/communitycenter/JojaChecklist.kt", columns),
        "crafting/MaterialsPickerScreen.kt" to Cover("crafting/MaterialsPickerScreen.kt", own),
        "design/StardewList.kt" to Cover("design/StardewColumns.kt", own),
        // ASV-687's shared alert field: drawn in dialogs, which do not scroll; a screen that draws it is listed itself.
        "design/StardewTextField.kt" to Cover("design/StardewTextField.kt", null, "a dialog's field"),
        "farm/FarmEditorScreen.kt" to
            Cover("farm/FarmEditorScreen.kt", null, "iOS's UIKit farm creator keeps its keyboard on a drag"),
        "farm/FarmSettingsScreen.kt" to Cover("farm/FarmSettingsScreen.kt", null, "its fields are dialogs'"),
        "island/IslandTraderScreen.kt" to Cover("island/IslandTraderScreen.kt", own),
        "machines/ChainCalculatorScreen.kt" to Cover("machines/ChainCalculatorScreen.kt", own),
        "monsters/KillGoalsScreen.kt" to Cover("monsters/KillGoalsScreen.kt", "StardewListScreen("),
        "notes/NoteEditorScreen.kt" to Cover("notes/NoteEditorScreen.kt", "NotesEditorFrame("),
        "notes/TodoEditorScreen.kt" to Cover("notes/TodoEditorScreen.kt", own),
        "search/GlobalSearchField.kt" to Cover("search/SearchResults.kt", own),
        "shell/StardewShell.kt" to Cover("search/SearchResults.kt", own),
        "villagers/BirthdaysScreen.kt" to Cover("villagers/BirthdaysScreen.kt", columns),
        "villagers/VillagerDetailScreen.kt" to Cover("villagers/VillagerDetailScreen.kt", own),
    )

    /** A call that draws a text field (a KDoc's mention of one is not a call: comment lines are left out). */
    private val field = Regex(
        """\b(BasicTextField|TextField|OutlinedTextField|StardewSearchField|StardewListHeader|GlobalSearchField|NotesTextField|StardewTextField)\(""",
    )

    private fun code(path: String): String = File(root, path).readLines()
        .filterNot { it.trimStart().let { line -> line.startsWith("*") || line.startsWith("/") } }
        .joinToString("\n")

    @Test
    fun everyFileWithATextFieldSaysHowADragClosesItsKeyboard() {
        val withFields = root.walk().filter { it.extension == "kt" }
            .map { it.relativeTo(root).invariantSeparatorsPath }
            .filter { field.containsMatchIn(code(it)) }
            .toSortedSet()
        assertTrue("the sources were not read", "design/StardewList.kt" in withFields)
        assertEquals("a file draws a text field and is not listed here", emptySet<String>(), withFields - screens.keys)
        // ASV-687 (PR 439) adds the shared alert field.
        assertEquals(
            "listed, but draws no field",
            emptySet<String>(),
            screens.keys - withFields - "design/StardewTextField.kt",
        )
        val missing = screens.filterKeys { it in withFields }
            .filterValues { it.call != null && it.call !in code(it.file) }
            .map { (screen, cover) -> "$screen: ${cover.file} lacks ${cover.call}" }
        assertEquals(emptyList<String>(), missing)
    }

    /** The lists with no field of their own draw the shared one, whose list carries the drag. */
    @Test
    fun theSharedListDrawsTheSharedLazyColumn() {
        assertTrue("StardewColumnsLazyColumn(state" in code("design/StardewList.kt"))
        assertTrue("closesKeyboardOnDrag(scroll.list.interactionSource)" in code("design/StardewColumns.kt"))
        assertTrue("StardewListScreen(" in code("design/StardewTrackerList.kt"))
    }
}
