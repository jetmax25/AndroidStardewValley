# ASV-170: Add the friendship and marriage cards and the Children screen to the villager detail

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | ASV-166, ASV-169, ASV-175, S2 ASV-127 |

**Parity row:** `docs/parity/MATRIX.md` → Villagers grid + detail (marriage, children)
**iOS reference (at `034ccf35`):** `Packages/VillagersFeature/Sources/VillagersFeature/VillagerRelationshipModel.swift`, `VillagerRelationshipViews.swift`, `VillagersFeature.swift` (`makeChildren`); tests `VillagerRelationshipTests.swift`

## Scope

- Under the Schedule/Events buttons: the **Friendship** card (hearts stepper with "not set", "Hearts: 4 of 10"/"of 14") for every villager; for the 13 marriage rows, the spouse or roommate selector ("Set as spouse" / "Clear spouse", "roommate" for Krobus; status line naming the current partner when it is someone else), then the marriage facts from `Marriage.json` (dating and proposal hearts and items as chips, move-in days, required building name, patio, daily behaviour, children yes/no) and a **Children** row.
- `…/ui/villagers/ChildrenScreen.kt`: the wait and stages 1–4 from `Children.json`, read-only cards, at route `children`.
- Item chips call `VillagersDependencies.openItem`, as in ASV-169.
- Drives ASV-175's `VillagerRelationshipModel`; writes are edits only (`setValue`/`setText`).

## Out of scope

- The Friendship tracker list (ASV-175).

## Acceptance criteria

- [x] `VillagerRelationshipCardTest` (Robolectric, the screen cases of iOS `VillagerRelationshipTests`, names cited): stepper writes `friendshipHearts`; − from 0 clears it; setting Abigail then Haley as spouse leaves one `spouse/current` row = `Haley`; Krobus's button says "Set as roommate".
- [x] Marriage facts for Abigail match `Marriage.json` (dating 8 hearts, proposal 10, item names resolved) in a test.
- [x] Goldens: `villager_detail_marriage_{light,dark}`, `children_light`.
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| The items the marriage facts name are drawn as iOS draws them at `034ccf35`: one `StardewRow` each under the facts card (sprite frame, name, arrow), not chips on the card. A tap calls `VillagersDependencies.openItem` (the tab-bound `ShellNavigator.openItem`). | iOS `MarriageCard` (gate fix B2) replaced the chips with rows under the card; D1 makes iOS the parity target. |
| The cards show when the page has a farm or the villager has a marriage row; with neither (Pierre, no farm) there are none. A candidate with no farm shows them and the stepper writes nothing. | iOS `addRelationship`: `deps.tracker != nil \|\| marriage != nil`; Android's farm stands for iOS's tracker. |
| Every card write (hearts, spouse or roommate) and ASV-169's "Gave as gift today" stamp run through `launchEdit`: launched undispatched from the screen's scope, then `withContext(NonCancellable)`. ASV-169's gift write in `VillagerDetailScreen.kt` moved from a bare `scope.launch` onto it. | A Back press disposing the page cancels the screen's `rememberCoroutineScope`; an undispatched start plus `NonCancellable` means a started write always finishes (`launchEdit_finishesTheWrite_whenTheScopeIsCancelled`). |
| A marriage item's art is looked up by its `spriteKey`, else its name (iOS `deps.sprite(id, name)`). The Bouquet and the Mermaid's Pendant have neither, so their rows draw a blank 48 dp frame, as on iOS. | Parity; the golden test asserts that neither has exported art. |
| The facts card is one TalkBack stop that reads its lines in order; the Children screen's cards likewise. | iOS `.accessibilityElement(children: .combine)`. |
| Children screen: a `LazyColumn` of plank + card per stage, `space.xl` bottom padding in place of iOS's assistant-bubble clearance (no assistant on Android yet). The bar title is "Children" over the farm line. | Ticket notes; the assistant is S9. |
| The page's existing goldens `villager_detail_{light,dark}.png` and `villager_detail_gift_menu_light.png` were re-recorded: the cards now sit between the buttons and the gifts. The gift-menu shot first scrolls to the gift header, so it no longer shows the season icon and now compares exactly. The tie check scrolls there too before reading the gift tiles. | Inserting the cards under the buttons, as the ticket requires, changes the top of the page. |
| `VillagersNavGraphTest` (outside the claimed tests) changed in one place: `children` now asserts the Children screen ("Newborn", the "Children" bar) instead of Coming soon. | The `VillagersNavGraph.kt` change requires it; there are no other edits. |
| Fixes the ASV-169 test flake: `VillagerDetailScreenTest` (and `VillagerDetailScreenshotTest`, `VillagerDetailNavTest`, and the new `VillagerRelationshipCardTest` and `ChildrenScreenTest`) hosts its content behind a `composed` flag. `@After` sets the flag to false, waits for idle (disposing the screen cancels its `FriendshipProgress` / `FarmStore` collectors), then closes the database. | A run failed with "connection pool has been closed": a collector still ran after `db.close()`. `VillagerDetailScreenTest` passed 20 runs in a row afterwards (see Close-out). |

## Close-out

- `ui/villagers/VillagerRelationshipCards.kt` (new): `MarriageFacts`/`MarriageItem` (iOS `MarriageFacts`: dating, proposal or roommate, "First: <building>.", wedding or move-in days, patio, daily behaviour, children), `VillagerRelationshipContent.load` (`VillagerTables.marriages()`, item names from the item graph, building names from `Buildings.json`), `VillagerFriendshipCards` (Friendship plank, ASV-166's `StardewHeartsStepper` driven by ASV-175's `VillagerRelationshipState`, the partner status card and the "Set as spouse" / "Clear spouse" / "Set as roommate" row), `VillagerMarriageCards` (plank, facts card, item rows, Children row), `ChildrenText`, `launchEdit`, and the tags and strings.
- `ui/villagers/ChildrenScreen.kt` (new): the wait and stages 1–4 from `VillagerTables.childStages()`, read-only plank and card each, "Children" over the farm line.
- `ui/villagers/VillagerDetailScreen.kt`: new `onOpenChildren`; the items `villager.friendship` and `villager.marriage` under the Schedule/Events row in the one `LazyColumn`; the gift stamp write moved onto `launchEdit`.
- `ui/villagers/VillagersNavGraph.kt`: `children` renders `ChildrenScreen(deps(tab))` on every tab; the detail's Children row calls `ShellNavigator.openChildren(tab)`.
- Tests: `VillagerRelationshipCardTest` (13), which ports these iOS `VillagerRelationshipTests` cases: `testBelowZeroIsNotSetAndZeroIsStored`, `testTheHeartsStepperCapsAtTenForANonSpouseAndFourteenForTheSpouse` (from "not set" upward), `testSettingHaleyAfterAbigailLeavesOnlyHaley` (one `spouse/current` row = `Haley`), `testTheSelectorIsTheTwelveCandidatesPlusKrobusAsRoommate` ("Set as roommate"), `testTheEventsCountFollowsTheRoommate`, `testTheDetailHostsTheCardsAndTheirTapsReachTheHost`, `testAbigailsFactsNameTheBouquetThePendantAndTheKitchen` (over the real `Marriage.json`: dating 8, proposal 10, "Bouquet", "Mermaid's Pendant", "Kitchen"), `testKrobusIsARoommateWithNoDatingAndNoChildren`, `testANonCandidateHasHeartsButNoSelectorOrFacts`, `testNoStoreAndNoMarriageRowDrawsNoCards`, `testTheStepperAndTheSelectorNeverCheckOff`, plus `launchEdit` surviving a cancelled scope. `ChildrenScreenTest` (2): `testTheChildrenScreenShowsTheWaitThenTheFourStages` and the golden. `VillagerDetailScreenshotTest`: two marriage goldens, and the tie check covers the rows' arrow.
- Goldens (`app/src/test/screenshots/`): `villager_detail_marriage_light.png`, `villager_detail_marriage_dark.png` (exact: Haley is the spouse, Abigail has 8 hearts, scrolled to the Friendship plank), `children_light.png` (exact). Re-recorded: `villager_detail_light.png`, `villager_detail_dark.png` (season-row threshold as before), `villager_detail_gift_menu_light.png` (now exact).
- Validate command: `./gradlew assembleDebug testDebugUnitTest verifyRoborazziDebug lintDebug performanceTest` printed `BUILD SUCCESSFUL in 2m 5s` (final run, after the flake fix) (885 unit tests, 0 failed; 5 performance tests, 0 failed). Then `check_reference_data.py` printed "Reference data ok.", `check_item_images.py` printed "missing 0", `sync_ios_content.py --check` printed "guidedata check ok: 79 files match MANIFEST.json", and `build_v4_id_map.py --check` printed "v4 id map and seed databases up to date". The chain exited 0.
- Flake check: `./gradlew testDebugUnitTest --tests '*.ui.villagers.VillagerDetailScreenTest' --rerun` ran 20 times in a row: `pass=20 fail=0`.

## Follow-ups

- `docs/design-system/ANDROID.md`'s screenshot list does not name the new goldens. That file is not claimed by this ticket; the sprint-close PR or a docs ticket can add them.
- `VillagerRelationshipModel.onChange` is unused: "Events (n)" already follows the spouse flow.
- The partner status names the other partner by Villagers id ("Haley is your spouse or roommate now…"), as iOS does; ids equal names for every marriage row.
