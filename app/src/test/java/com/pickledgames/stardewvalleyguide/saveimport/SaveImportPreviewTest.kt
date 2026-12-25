package com.pickledgames.stardewvalleyguide.saveimport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The preview's words and the help text as a pure function, every string exact. iOS reaches these words through the
 * view model (`SaveImportViewModelTests`, `SaveImportExtendedPreviewTests` at `034ccf35`); those model cases are
 * ASV-491/492's, so the values here are the ones iOS's cases assert, built straight from a snapshot and a diff.
 */
class SaveImportPreviewTest {
    // Helpers

    private val springOne = SaveFarmDate(day = 1, season = SaveSeason.SPRING, year = 1)
    private val summer17 = SaveFarmDate(day = 17, season = SaveSeason.SUMMER, year = 3)

    private fun header(
        farmType: SaveFarmType? = SaveFarmType.WILDERNESS,
        warnings: List<SaveParseWarning> = emptyList(),
    ): SaveHeader =
        SaveHeader(
            gameVersion = "1.6.15",
            farmerName = "Mira",
            farmName = "Willow",
            day = 17,
            season = SaveSeason.SUMMER,
            year = 3,
            farmType = farmType,
            money = 0,
            totalMoneyEarned = 0,
            uniqueMultiplayerId = "-571",
            warnings = warnings,
        )

    /** iOS's test bed farm, with the names of every key the diffs below use. */
    private val farm =
        CurrentFarmState(
            date = springOne,
            farmType = SaveFarmType.STANDARD,
            communityCenter =
                CategoryState(
                    known =
                        mapOf(
                            "cc1" to "Spring Crops Bundle: Parsnip",
                            "cc2" to "Spring Crops Bundle: Potato",
                            "cc3" to "Pantry: Wood",
                        ),
                ),
            museum = CategoryState(known = mapOf("mineral|Emerald" to "Emerald", "artifact|Chipped Amphora" to "Chipped Amphora")),
            fish = CategoryState(known = mapOf("Pufferfish" to "Pufferfish")),
            cooking = CategoryState(known = mapOf("Fried Egg" to "Fried Egg")),
            friendship = FriendshipState(known = mapOf("penny" to "Penny", "haley" to "Haley", "leah" to "Leah")),
            crafting =
                CategoryState(
                    known =
                        mapOf(
                            "learned|(BC)130" to "Learned: Chest",
                            "crafted|(BC)130" to "Crafted: Chest",
                            "learned|(BC)8" to "Learned: Scarecrow",
                        ),
                ),
            shipped = CategoryState(known = mapOf("parsnip" to "Parsnip")),
            secretNotes = CategoryState(known = mapOf("note-1" to "Secret Note #1", "note-7" to "Secret Note #7")),
            monsters = KillsState(known = mapOf("slimes" to "Slimes", "bats" to "Bats")),
            mastery = CategoryState(known = mapOf("farming" to "Farming Mastery", "foraging" to "Foraging Mastery")),
        )

    /** Something in every category, with iOS's counts. */
    private val everyCategory =
        FarmImportDiff(
            categories =
                linkedMapOf(
                    ImportCategory.DATE to CategoryDiff(changed = listOf(FarmImportChange.Date(springOne, summer17))),
                    ImportCategory.FARM_TYPE to
                        CategoryDiff(changed = listOf(FarmImportChange.FarmType(SaveFarmType.STANDARD, SaveFarmType.WILDERNESS))),
                    ImportCategory.COMMUNITY_CENTER to
                        CategoryDiff(
                            toComplete = setOf("cc2", "cc1"),
                            toUncomplete = setOf("cc3"),
                            changed =
                                listOf(
                                    FarmImportChange.Route(fromJoja = false, toJoja = true),
                                    FarmImportChange.RemixedBundles(from = false, to = true),
                                ),
                        ),
                    ImportCategory.MUSEUM to
                        CategoryDiff(toComplete = setOf("mineral|Emerald"), toUncomplete = setOf("artifact|Chipped Amphora")),
                    ImportCategory.FISH to CategoryDiff(toComplete = setOf("Pufferfish")),
                    ImportCategory.COOKING to CategoryDiff(toComplete = setOf("Fried Egg")),
                    ImportCategory.FRIENDSHIP to
                        CategoryDiff(changed = listOf(FarmImportChange.Hearts("penny", from = 4, to = 6))),
                    ImportCategory.CRAFTING to
                        CategoryDiff(toComplete = setOf("learned|(BC)130", "crafted|(BC)130", "learned|(BC)8")),
                    ImportCategory.SHIPPED to CategoryDiff(toComplete = setOf("parsnip")),
                    ImportCategory.SECRET_NOTES to CategoryDiff(toComplete = setOf("note-7", "note-1")),
                    ImportCategory.MONSTERS to
                        CategoryDiff(
                            changed =
                                listOf(
                                    FarmImportChange.Kills("slimes", from = 0, to = 42),
                                    FarmImportChange.Kills("bats", from = 0, to = 1),
                                ),
                        ),
                    ImportCategory.MASTERY to CategoryDiff(toComplete = setOf("farming"), toUncomplete = setOf("foraging")),
                ),
        )

    private fun preview(
        diff: FarmImportDiff,
        snapshot: SaveSnapshot = SaveSnapshot(header()),
        itemName: (String) -> String? = { null },
    ): SaveImportPreview = SaveImportPreview.make(snapshot = snapshot, diff = diff, farm = farm, itemName = itemName)

    private fun row(
        preview: SaveImportPreview,
        category: ImportCategory,
    ): SaveImportPreview.Category = preview.categories.single { it.id == category }

    // The ticket's cases

    /**
     * Gate G2: a remixed bundle reads "Remixed bundles aren't imported yet: <name>" in the not-tracked list, as it is,
     * even when the item-name lookup would name it. iOS `testRemixedBundlesReadAsNotImportedYet`
     * (`SaveImportExtendedPreviewTests.swift:99-107`); the first half through [FarmImportDiff.make], the second direct.
     */
    @Test
    fun testRemixedBundlesReadAsNotImportedYet() {
        val rareCrops = checkNotNull(SaveBundleDefinition.parse("Pantry/5", "Rare Crops/O 347 1/417 1 0 433 1 0/0//5"))
        val snapshot = SaveSnapshot(header(), bundles = mapOf(5 to rareCrops), bundleProgress = mapOf(5 to listOf(true, false)))
        val diff = FarmImportDiff.make(current = farm, incoming = snapshot, mapping = SaveImportMapping())
        val preview = preview(diff, snapshot, itemName = { "Wrong" })
        assertTrue(
            preview.notTracked.toString(),
            preview.notTracked.contains("Remixed bundles aren't imported yet: Rare Crops"),
        )
        assertEquals(
            "Remixed bundles aren't imported yet: Pantry/9",
            SaveImportPreview.displayName(unmapped = "Remixed bundles aren't imported yet: Pantry/9", itemName = { "Wrong" }),
        )
    }

    /** One row per category with a change, in category order, in iOS's words, with the names it would change. */
    @Test
    fun eachCategoryTitleAndCountReadsAsIOS() {
        val preview = preview(everyCategory)
        assertEquals(
            listOf(
                "Date: Spring 1, Year 1 → Summer 17, Year 3",
                "Farm type: Standard → Wilderness",
                "Community Center: +2 bundle items, 1 removed, route: Joja, remixed bundles on",
                "Museum: +1 donated, 1 removed",
                "Fish: +1 caught",
                "Cooking: +1 cooked",
                "Friendship: 1 villager's hearts changed",
                "Crafting: +2 learned, +1 crafted",
                "Shipped: +1 shipped",
                "Secret notes: +2 found",
                "Monster goals: 2 goals' kills changed",
                "Mastery: +1 claimed, 1 removed",
            ),
            preview.categories.map { it.title },
        )
        assertEquals(ImportCategory.entries.toList(), preview.categories.map { it.id })
        val museum = row(preview, ImportCategory.MUSEUM)
        assertEquals(listOf("Emerald"), museum.added)
        assertEquals("an un-check is listed apart", listOf("Chipped Amphora"), museum.removed)
        assertEquals(
            listOf("Spring Crops Bundle: Parsnip", "Spring Crops Bundle: Potato"),
            row(preview, ImportCategory.COMMUNITY_CENTER).added,
        )
        assertEquals(listOf("Pantry: Wood"), row(preview, ImportCategory.COMMUNITY_CENTER).removed)
        assertEquals(listOf("Fried Egg"), row(preview, ImportCategory.COOKING).added)
        assertEquals(listOf("Penny: 6 hearts"), row(preview, ImportCategory.FRIENDSHIP).added)
        assertEquals(
            listOf("Crafted: Chest", "Learned: Chest", "Learned: Scarecrow"),
            row(preview, ImportCategory.CRAFTING).added,
        )
        assertEquals(listOf("Parsnip"), row(preview, ImportCategory.SHIPPED).added)
        assertEquals(listOf("Secret Note #1", "Secret Note #7"), row(preview, ImportCategory.SECRET_NOTES).added)
        assertEquals(listOf("Slimes: 42 kills", "Bats: 1 kill"), row(preview, ImportCategory.MONSTERS).added)
        assertEquals(listOf("Farming Mastery"), row(preview, ImportCategory.MASTERY).added)
        assertEquals(listOf("Foraging Mastery"), row(preview, ImportCategory.MASTERY).removed)
        assertEquals(2, museum.itemCount)
    }

    /** "Summer 17, Year 3", every farm type's word, and the five facts in order. */
    @Test
    fun theDateAndFarmTypeFactsReadAsIOS() {
        assertEquals(
            listOf("Farmer: Mira", "Farm: Willow", "Date: Summer 17, Year 3", "Farm type: Wilderness", "Game version: 1.6.15"),
            preview(FarmImportDiff()).facts,
        )
        assertEquals("Summer 17, Year 3", SaveImportPreview.date(summer17))
        assertEquals("Fall 28, Year 12", SaveImportPreview.date(SaveFarmDate(day = 28, season = SaveSeason.FALL, year = 12)))
        assertEquals("Winter 1, Year 1", SaveImportPreview.date(SaveFarmDate(day = 1, season = SaveSeason.WINTER, year = 1)))
        assertEquals(
            listOf(
                "Standard",
                "Riverland",
                "Forest",
                "Hill-top",
                "Wilderness",
                "Four Corners",
                "Beach",
                "Meadowlands",
                "Not one the app knows",
            ),
            (SaveFarmType.entries + listOf(null)).map(SaveImportPreview::farmType),
        )
        val unknownType = preview(FarmImportDiff(), SaveSnapshot(header(farmType = null)))
        assertEquals("Farm type: Not one the app knows", unknownType.facts[3])
    }

    /**
     * Header warnings, then the snapshot's, in iOS's words; every section name, and an unknown section as it is. iOS
     * `testParserWarningsAreListed`, `testMissingNewSectionsAreNamed`.
     */
    @Test
    fun everyWarningReadsAsIOS() {
        val snapshot =
            SaveSnapshot(
                header(
                    farmType = null,
                    warnings =
                        listOf(
                            SaveParseWarning.UnrecognisedFarmType("Mod"),
                            SaveParseWarning.SaveGameInfoMismatch(saveGameInfoName = "Ann", farmFileName = "Mira"),
                        ),
                ),
                warnings = listOf(SaveParseWarning.MissingSection("LibraryMuseum")),
            )
        assertEquals(
            listOf(
                "This save's farm type (Mod) isn't one the app knows, so your farm type is left as it is.",
                "The SaveGameInfo file names Ann but the farm file names Mira; the farm file is used.",
                "Museum donations isn't in this save, so the app leaves it as it is.",
            ),
            preview(FarmImportDiff(), snapshot).warnings,
        )
        val sections =
            listOf(
                "CommunityCenter" to "Community Center bundles",
                "bundleData" to "Community Center bundles",
                "bundles" to "Community Center bundles",
                "LibraryMuseum" to "Museum donations",
                "museumPieces" to "Museum donations",
                "fishCaught" to "Fish caught",
                "recipesCooked" to "Dishes cooked",
                "friendshipData" to "Friendship",
                "mailReceived" to "Joja membership",
                "cookingRecipes" to "Cooking recipes",
                "craftingRecipes" to "Crafting recipes",
                "basicShipped" to "Items shipped",
                "goldenWalnutsFound" to "Golden walnuts",
                "collectedNutTracker" to "Golden walnuts",
                "secretNotesSeen" to "Secret notes",
                "specificMonstersKilled" to "Monster kills",
                "achievements" to "Achievements",
                "SomethingNew" to "SomethingNew",
            )
        for ((section, words) in sections) {
            assertEquals(
                "$words isn't in this save, so the app leaves it as it is.",
                SaveImportPreview.warning(SaveParseWarning.MissingSection(section)),
            )
        }
    }

    /** The help sheet's title, intro, every platform's folder (Android's as iOS writes it) and the consoles' line. */
    @Test
    fun theHelpTextListsEveryPlatformAndTheConsoleLine() {
        assertEquals("Where are my saves?", SaveImportHelp.TITLE)
        assertEquals(
            "Each save is a folder named like Farmer_123456789. Copy it to this device (for example with a USB " +
                "cable or a cloud service), then choose that folder here.",
            SaveImportHelp.INTRO,
        )
        assertEquals(
            listOf(
                "Windows: %appdata%\\StardewValley\\Saves",
                "Mac: ~/.config/StardewValley/Saves",
                "Android: Android/data/com.chucklefish.stardewvalley/files/Saves (on Android 11 and later you may need a " +
                    "computer to reach this folder)",
                "iOS and iPadOS: Files → On My Device → Stardew Valley",
            ),
            SaveImportHelp.lines,
        )
        assertEquals(listOf("Windows", "Mac", "Android", "iOS and iPadOS"), SaveImportHelp.locations.map { it.platform })
        assertEquals(
            "Switch, PlayStation and Xbox saves can't be exported without third-party tools, so they aren't supported.",
            SaveImportHelp.CONSOLES,
        )
    }

    // More of iOS's words

    /** English plurals as iOS's String Catalog: the singular for exactly 1, the plural for 0 and for many. */
    @Test
    fun countWordsTakeTheCatalogsEnglishPlurals() {
        val one =
            preview(
                FarmImportDiff(
                    linkedMapOf(
                        ImportCategory.COMMUNITY_CENTER to CategoryDiff(toComplete = setOf("cc1")),
                        ImportCategory.FRIENDSHIP to
                            CategoryDiff(
                                changed =
                                    listOf(
                                        FarmImportChange.Hearts("penny", from = 0, to = 1),
                                        FarmImportChange.Hearts("haley", from = 2, to = 0),
                                    ),
                            ),
                        ImportCategory.MONSTERS to CategoryDiff(changed = listOf(FarmImportChange.Kills("bats", from = 0, to = 1))),
                    ),
                ),
            )
        assertEquals(
            listOf(
                "Community Center: +1 bundle item",
                "Friendship: 2 villagers' hearts changed",
                "Monster goals: 1 goal's kills changed",
            ),
            one.categories.map { it.title },
        )
        assertEquals(listOf("Penny: 1 heart", "Haley: 0 hearts"), row(one, ImportCategory.FRIENDSHIP).added)
        assertEquals(listOf("Bats: 1 kill"), row(one, ImportCategory.MONSTERS).added)
        val cc = row(one, ImportCategory.COMMUNITY_CENTER)
        assertEquals("Show 1 change (Community Center)", SaveImportPreview.showTitle(cc))
        val museum = row(preview(everyCategory), ImportCategory.MUSEUM)
        assertEquals("Show 2 changes (Museum)", SaveImportPreview.showTitle(museum))
        assertEquals("Hide changes (Museum)", SaveImportPreview.hideTitle(museum))
        assertEquals("Removed: Chipped Amphora", SaveImportPreview.removedLine(museum.removed.single()))
        val oneVillager = CategoryDiff(changed = listOf(FarmImportChange.Hearts("penny", from = 0, to = 1)))
        val hearts = preview(FarmImportDiff(linkedMapOf(ImportCategory.FRIENDSHIP to oneVillager)))
        assertEquals("Friendship: 1 villager's hearts changed", hearts.categories.single().title)
    }

    /** Spouse, cleared hearts, dating both ways, and a goal reset to zero. iOS `category` 144-202. */
    @Test
    fun friendshipAndMonsterRowsNameEachChange() {
        val married =
            preview(
                FarmImportDiff(
                    linkedMapOf(
                        ImportCategory.FRIENDSHIP to
                            CategoryDiff(
                                toComplete = setOf("leah", "haley"),
                                toUncomplete = setOf("penny"),
                                changed =
                                    listOf(
                                        FarmImportChange.Spouse(from = null, to = "haley"),
                                        FarmImportChange.Hearts("leah", from = 3, to = null),
                                        FarmImportChange.Hearts("abigail", from = null, to = 2),
                                    ),
                            ),
                        ImportCategory.MONSTERS to
                            CategoryDiff(changed = listOf(FarmImportChange.Kills("slimes", from = 10, to = 0))),
                    ),
                ),
            )
        val friendship = row(married, ImportCategory.FRIENDSHIP)
        assertEquals(
            "Friendship: spouse: Haley, 2 villagers' hearts changed, +2 dating, 1 no longer dating",
            friendship.title,
        )
        assertEquals(listOf("Spouse: Haley", "abigail: 2 hearts", "Dating: Haley", "Dating: Leah"), friendship.added)
        assertEquals(listOf("Leah: hearts", "Dating: Penny"), friendship.removed)
        val monsters = row(married, ImportCategory.MONSTERS)
        assertEquals("Monster goals: 1 goal's kills changed", monsters.title)
        assertEquals(listOf("Slimes: kills"), monsters.removed)
        val divorced =
            preview(
                FarmImportDiff(
                    linkedMapOf(
                        ImportCategory.FRIENDSHIP to
                            CategoryDiff(changed = listOf(FarmImportChange.Spouse(from = "haley", to = null))),
                    ),
                ),
            )
        assertEquals("Friendship: spouse cleared", divorced.categories.single().title)
        assertEquals(listOf("Spouse: Haley"), divorced.categories.single().removed)
    }

    /**
     * A Community Center row that is the route alone reads as the route; one present and empty has no row; Joja off
     * and remix off read as iOS; crafting un-checks read "removed".
     */
    @Test
    fun aRouteOnlyCommunityCenterRowAndAnEmptyCategoryReadAsIOS() {
        val routeOnly =
            preview(
                FarmImportDiff(
                    linkedMapOf(
                        ImportCategory.DATE to CategoryDiff(),
                        ImportCategory.COMMUNITY_CENTER to
                            CategoryDiff(
                                changed =
                                    listOf(
                                        FarmImportChange.Route(fromJoja = true, toJoja = false),
                                        FarmImportChange.RemixedBundles(from = true, to = false),
                                    ),
                            ),
                        ImportCategory.MUSEUM to CategoryDiff(unmapped = listOf("(O)126")),
                        ImportCategory.CRAFTING to CategoryDiff(toUncomplete = setOf("learned|(BC)8")),
                    ),
                ),
            )
        assertEquals(
            "an empty date and a museum with only unmapped entries have no row",
            listOf("Community Center: route: Community Center, remixed bundles off", "Crafting: 1 removed"),
            routeOnly.categories.map { it.title },
        )
        assertEquals(0, row(routeOnly, ImportCategory.COMMUNITY_CENTER).itemCount)
        assertEquals(listOf("Learned: Scarecrow"), row(routeOnly, ImportCategory.CRAFTING).removed)
        assertEquals(listOf("Item 126"), routeOnly.notTracked)
    }

    /**
     * Rows and not-tracked names follow [ImportCategory] order (iOS `ImportCategory.allCases`, 63 and 73), whatever
     * order the diff's map was filled in.
     */
    @Test
    fun rowsAndNotTrackedNamesFollowTheCategoryOrderNotTheMapsOrder() {
        val backwards =
            FarmImportDiff(
                linkedMapOf(
                    ImportCategory.MASTERY to CategoryDiff(toComplete = setOf("farming"), unmapped = listOf("mastery_5")),
                    ImportCategory.FISH to CategoryDiff(toComplete = setOf("Pufferfish"), unmapped = listOf("(O)RiverJelly")),
                    ImportCategory.DATE to
                        CategoryDiff(changed = listOf(FarmImportChange.Date(springOne, summer17)), unmapped = listOf("(O)126")),
                ),
            )
        val preview = preview(backwards)
        assertEquals(
            listOf("Date: Spring 1, Year 1 → Summer 17, Year 3", "Fish: +1 caught", "Mastery: +1 claimed"),
            preview.categories.map { it.title },
        )
        assertEquals(listOf("Item 126", "River Jelly", "mastery_5"), preview.notTracked)
    }

    /** Gate G1's informational rows, after the categories, never a category. */
    @Test
    fun walnutsAndAchievementsReadAsGateG1() {
        val preview =
            preview(
                FarmImportDiff(
                    information = listOf(ImportInformation.Walnuts(found = 12), ImportInformation.Achievements(count = 2)),
                ),
            )
        assertEquals(
            listOf("Golden walnuts found: 12 — not tracked per location yet", "Achievements: 2 — not mapped yet"),
            preview.information.map { it.text },
        )
        assertEquals(listOf("walnuts", "achievements"), preview.information.map { it.id })
        assertTrue(preview.categories.isEmpty())
    }

    /**
     * Every unmapped form, by name, first occurrence kept, in category order. iOS `testUnmappedEntriesReadAsNotTrackedYet`
     * and the forms the Android diffs write: item ids, `<field>:<raw>` keys, villager names, "Secret Note #<n>",
     * the remix words.
     */
    @Test
    fun everyUnmappedFormReadsAsNotTrackedYet() {
        val diff =
            FarmImportDiff(
                linkedMapOf(
                    ImportCategory.COMMUNITY_CENTER to
                        CategoryDiff(unmapped = listOf("Remixed bundles aren't imported yet: Rare Crops", "bundles:x7")),
                    ImportCategory.MUSEUM to CategoryDiff(unmapped = listOf("(O)126")),
                    ImportCategory.FISH to CategoryDiff(unmapped = listOf("(O)Goby", "(O)RiverJelly")),
                    ImportCategory.COOKING to CategoryDiff(unmapped = listOf("(O)MossSoup", "(O)Goby")),
                    ImportCategory.FRIENDSHIP to CategoryDiff(unmapped = listOf("Marlon", "friendshipData:Haley")),
                    ImportCategory.CRAFTING to CategoryDiff(unmapped = listOf("Oil Of Garlic", "craftingRecipes:WoodSign")),
                    ImportCategory.SHIPPED to CategoryDiff(unmapped = listOf("basicShipped:-5", "basicShipped:(O)StrangeDoll1")),
                    ImportCategory.SECRET_NOTES to CategoryDiff(unmapped = listOf("Secret Note #30")),
                    ImportCategory.MONSTERS to CategoryDiff(unmapped = listOf("Shadow Guy")),
                    ImportCategory.MASTERY to CategoryDiff(unmapped = listOf("mastery_5")),
                ),
            )
        val preview = preview(diff, itemName = { if (it == "(O)Goby") "Goby" else null })
        assertEquals(
            listOf(
                "Remixed bundles aren't imported yet: Rare Crops",
                "x 7",
                "Item 126",
                "Goby",
                "River Jelly",
                "Moss Soup",
                "Marlon",
                "Haley",
                "Oil Of Garlic",
                "Wood Sign",
                "-5",
                "Strange Doll 1",
                "Secret Note #30",
                "Shadow Guy",
                "mastery_5",
            ),
            preview.notTracked,
        )
        assertEquals("Not tracked by the app yet", SaveImportPreview.NOT_TRACKED_TITLE)
        assertEquals(
            "These are in your save, but the app has no checklist entry for them yet. Nothing is wrong with your save.",
            SaveImportPreview.NOT_TRACKED_NOTE,
        )
        for (words in listOf(SaveImportPreview.NOT_TRACKED_TITLE, SaveImportPreview.NOT_TRACKED_NOTE) + preview.notTracked) {
            assertFalse(words, words.lowercase().contains("error"))
            assertFalse(words, words.lowercase().contains("fail"))
        }
        assertEquals("Strange Doll 1", SaveImportPreview.spelledOut("StrangeDoll1"))
        assertEquals("Haley", SaveImportPreview.displayName(unmapped = "friendshipData:Haley", itemName = { null }))
        assertEquals(
            "the raw part is looked up after the colon",
            "Goby",
            SaveImportPreview.displayName(unmapped = "fishCaught:(O)Goby", itemName = { if (it == "(O)Goby") "Goby" else null }),
        )
        assertEquals("Item 7", SaveImportPreview.displayName(unmapped = "bundles:7", itemName = { null }))
    }
}
