# ASV-567: Build the resource finder model: "I need…", quick chips, best floors and monster drops

| Status | Layer | Depends on |
|--------|-------|------------|
| done | logic | ASV-566 (`caveguide/MinesResourceIndex.kt`), ASV-564 (`caveguide/MinesHomeModel.kt`: the dangerous switch the test flips) |

**Parity row:** `docs/parity/MATRIX.md` → Cave guide
**iOS reference (at `034ccf35`):** `Packages/CaveGuideFeature/Sources/CaveGuideFeature/MinesResourceFinderViewModel.swift:23-38` (screen name "Resource finder", placeholder "I need…", the eight chip items in order: Copper Ore, Iron Ore, Gold Ore, Coal, Quartz, Amethyst, Frozen Tear, Diamond; a chip shows only when its item has a hit), `:40-139` (`Chip`, `FloorLine` with subtitle floors · status · elevator, `DropLine`, `Selection`; not a list: no list id, no display options), `:140-176` (`reload`: rebuild the index when dangerous mode changed; results only while the search is active; `noResultsMessage`; `select`, `openItem`, `showMonster`), `:180-211` (`makeSelection`, `kindName` "Ore node", "Gem node", "Geode", "Forage", "Monster drop", "Treasure chest"; "Reachable now" / "Reach floor N first"; "Nearest elevator: the entrance" / "floor N"), `:212-217` (`floorsText` "Floor 10", "Floors 40–79", "Floors 1–9, 11–19"), `:220-222` (`percent`: `String(format: "%g%%")`). Tests ported: `Packages/CaveGuideFeature/Tests/CaveGuideFeatureTests/MinesFinderPrepScreenTests.swift:100` `testSearchingGoldShowsGoldOreAndGoldOresOreNodeRangeFollowsTheDeepestFloor`, `:143` `testEachHitKindHasItsOwnBestFloorsLine`, `:168` `testMonsterDropsListExactlyTheDroppingMonstersAndHideWhenNoneDo`, `:188` `testQuickChipsShowOnlyItemsWithAHit`, `:205` `testTogglingDangerousModeRebuildsTheIndex`, `:226` `testAConditionalDropShowsItsNoteAndAnUnconditionalOneNone`, `:250` `testTheHeaderOpensTheItemAndTypingClearsThePick`; test setup `:1-99` (the slime goo and ectoplasm fixture monsters).

## Scope

- `…/caveguide/ResourceFinderModel.kt` (new): the finder model over `MinesProgress.observe()` (deepest floor and dangerous mode, so the index rebuilds when the Mines home switches dangerous mode, with no reload call), the tables and `StardewListSearch` (`ui/design/StardewList.kt:71-76`: `isActive`, `noResultsMessage` "No results for “zzz”"). `select(itemId)`, `openItem`, nullable `showMonster`. Screen-held state (search, the picked item) is the screen's `rememberSaveable` (ASV-571); the model takes them as inputs.
- `percent(value)`: C `%g` with `%`: six significant digits, trailing zeros and a trailing point dropped ("12%", "0.5%", "9.5%"), rounded from the exact binary value as printf does. Not `monsters/MonsterText.chance` (two decimals): the finder is iOS's `%g`.

## Out of scope

- The screen (ASV-571). The finder deep link `makeResourceFinder(itemId:)`: iOS's AppShell never calls it.

**Files:** new `…/caveguide/ResourceFinderModel.kt`; test `test/…/caveguide/ResourceFinderModelTest.kt` (new). About 420 lines.

## Acceptance criteria

- [x] `ResourceFinderModelTest` ports by name: `searchingGoldShowsGoldOreAndGoldOresOreNodeRangeFollowsTheDeepestFloor` (Gold Ore and Gold Bar listed; with deepest one short of the first gold floor, "Reach floor N first" and the nearest elevator; at it, "Reachable now"), `eachHitKindHasItsOwnBestFloorsLine` (titles in kind order, "Floor 1" … "Floor 10", statuses, the last subtitle "Floor 10 · Reach floor 10 first · Nearest elevator: floor 10", first elevator "the entrance"), `monsterDropsListExactlyTheDroppingMonstersAndHideWhenNoneDo` ("Normal Frozen", "Normal Lava"; "Floors 41–49, 51–59, 61–69, 71–79 · 20%"; the last chance "0.5%"; Copper Ore has none), `quickChipsShowOnlyItemsWithAHit` (fixture: "Copper Ore", "Iron Ore", "Quartz"; shipped: all eight in order), `togglingDangerousModeRebuildsTheIndex` (dangerous on through `MinesHomeModel.setDangerousMode`: "Dangerous Earth", "Floors 1–9, 11–19, 21–29, 31–39"; off: back), `aConditionalDropShowsItsNoteAndAnUnconditionalOneNone` (fixture and shipped Ectoplasm note "Only while the quest \"A Curious Substance\" is active", "· 9.5% ·"; Gold Ore from a ghost none), `theHeaderOpensTheItemAndTypingClearsThePick`.
- [x] `ResourceFinderModelTest.percentIsPrintfG`: 12.0 → "12%", 0.5 → "0.5%", 9.5 → "9.5%", 0.1 → "0.1%", 33.333333 → "33.3333%".
- [x] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Ports about 400 iOS lines: `MinesResourceFinderViewModel.swift` 223, seven cases about 160, the shared setup about 20 of `:1-99`. | Budget. |
| `testTheDeepLinkOpensTheFinderOnTheItem` (`MinesFinderPrepScreenTests.swift:263`) is not ported: it tests `makeResourceFinder(itemId:)`, which iOS's AppShell never calls, and Android has no route that would. | No caller on either platform; adding one would be behaviour iOS does not have. |
| The model watches the Room flow instead of iOS's reload on appear; the dangerous-mode test asserts the next emitted state after the write. | DECISIONS A13 / A18. |
| Constructor `ResourceFinderModel(tables, store, farmId, scope, player = HOST, openItem, showMonster = null, initialSearch = "", initialSelection = null)`, the ASV-564 shape. The finder writes nothing; `player` only reaches `MinesProgress` (host reads, `mines` is shared). | One Cave Guide constructor shape (ASV-564 close-out); A20. |
| The search text and the pick are screen inputs: `setSearch(text)` (iOS `didSet`: unchanged text is a no-op; an active field clears the pick) and `select(itemId)`; the state echoes `search` and `selectedItemId` so the screen's `rememberSaveable` mirrors them, and `initialSearch` / `initialSelection` restore them. | Scope ("the model takes them as inputs"); A13. |
| The index is rebuilt in one `runningFold` over `MinesProgress.observe()` only when the stored Dangerous mode differs from the one built, then one `combine` with the inputs; no `reload()`. | iOS `reload()` rebuild rule; one consistent (state, index) pair per emission. |
| `percent` is C `%g` over `BigDecimal(value)` (exact binary) rounded `HALF_EVEN` to 6 significant digits, zeros stripped, `e±XX` outside `-4 <= exp < 6`; `java.util.Formatter`'s `%g` keeps trailing zeros and is not used. | Ticket Scope; printf semantics. |
| Three Android-only cases: `theStateIsNotLoadedUntilTheFarmIsReadAndRestoresTheSavedInputs` (LANES rule 6 and the saved inputs), `withoutShowMonsterDropNamesDoNotOpen` (iOS's optional `showMonster`), and `percentIsPrintfG`'s extra rows (`1e-05%`, `1.23457e+06%`, the half-even tie `1.23456e+06%`, `100%`, `0%`). | Rule 6; each kills a mutation the ported cases leave open. |
| The ASV-566 review carry: the iOS Gold Bar assertion (only monsters drop Gold Bar; it must be listed) is ported inside `searchingGold…`, both the "listed exactly when it has a hit" and the unconditional "listed" checks. | Review of #352. |
| Review of #361 (1): `setSearch` compares the old and new text trimmed (iOS `guard search != oldValue` over `StardewListSearch.text`, trimmed): the same search keeps the pick and only updates the text ("gold" → "gold " keeps it); a changed non-empty search clears it; an empty one keeps it. | Parity with iOS's trimmed search. |
| Review of #361 (N2): `showsResults` is also false until `isLoaded`. | LANES rule 6. |
| Review of #361 (N1): Apple's `%g` keeps trailing zeros on an exact tie that rounds down in exponent form (1500005 → "1.50000e+06"); not reproduced (needs at least 1e6; drop chances are at most 100), recorded in `percent`'s KDoc. | No reachable value differs. |

## Close-out

- **Done.** `caveguide/ResourceFinderModel.kt` (new): `ResourceFinderState` (`isLoaded`, `search`, `selectedItemId`, `results`, `noResultsMessage`, `chips`, `selection`, `dangerousMode`, `showsResults`) and `ResourceFinderModel` (`Chip`, `FloorLine` with `subtitle`, `DropLine` with `subtitle` and `opens`, `Selection` with `showsMonsterDrops`; `state: StateFlow`, `setSearch`, `select`, `openItem`, `showMonster`, `monstersOpen`; companion `SCREEN_NAME` "Resource finder", `PLACEHOLDER` "I need…", `CHIP_ITEM_IDS` (eight, iOS order), `kindName`, `floorsText`, `percent`).
- **Tests added.** `test/…/caveguide/ResourceFinderModelTest.kt` (12): the seven iOS names in the acceptance box, `percentIsPrintfG`, and Android-only `theStateIsNotLoadedUntilTheFarmIsReadAndRestoresTheSavedInputs` (also: not-loaded hides results; the same restored search keeps the pick), `withoutShowMonsterDropNamesDoNotOpen`, `aTrailingSpaceIsTheSameSearchAndKeepsThePick`, `onlyANonEmptyFieldClearsThePick` (the last two from the review of #361). Saved keys pinned as literals (`"mines"`, `"deepestFloor"`). `testTheDeepLinkOpensTheFinderOnTheItem` not ported (Decisions).
- **Evidence.** Targeted `testDebugUnitTest --tests '*caveguide.ResourceFinderModelTest'`: BUILD SUCCESSFUL, 10 tests, 0 failures. Validate: `assembleDebug lintDebug performanceTest` BUILD SUCCESSFUL; `testDebugUnitTest verifyRoborazziDebug` BUILD SUCCESSFUL, 427 classes, 4200 tests, 0 failures, 0 errors; `Reference data ok`, `missing 0`, `guidedata check ok: 79 files match MANIFEST.json`, `v4 id map and seed databases up to date`.
- **Mutations** (each applied alone to `ResourceFinderModel.kt`, the test class run, the file restored; 12 of 12 killed):

  | # | Mutation | Killed by |
  |---|---|---|
  | M1 | chips not filtered by hits | `quickChipsShowOnlyItemsWithAHit` |
  | M2 | index never rebuilt on a Dangerous change | `togglingDangerousModeRebuildsTheIndex` |
  | M3 | status names the nearest elevator, not the first floor | `searchingGoldShowsGoldOreAndGoldOresOreNodeRangeFollowsTheDeepestFloor`, `eachHitKindHasItsOwnBestFloorsLine` |
  | M4 | no "the entrance" wording | `eachHitKindHasItsOwnBestFloorsLine` |
  | M5 | typing keeps the pick | `theHeaderOpensTheItemAndTypingClearsThePick` |
  | M6 | condition note left out of the subtitle | `aConditionalDropShowsItsNoteAndAnUnconditionalOneNone` |
  | M7 | percent as two decimals | `percentIsPrintfG`, `monsterDropsListExactlyTheDroppingMonstersAndHideWhenNoneDo`, `aConditionalDropShowsItsNoteAndAnUnconditionalOneNone` |
  | M8 | one floor reads "Floors" | `eachHitKindHasItsOwnBestFloorsLine` |
  | M9 | loaded before the farm is read | `theStateIsNotLoadedUntilTheFarmIsReadAndRestoresTheSavedInputs`, `quickChipsShowOnlyItemsWithAHit` |
  | M10 | drop names always open | `withoutShowMonsterDropNamesDoNotOpen` |
  | M11 | an empty field lists every item | `searchingGoldShowsGoldOreAndGoldOresOreNodeRangeFollowsTheDeepestFloor` |
  | M12 | `%g` rounds half-up | `percentIsPrintfG` |
  | X1 | (review of #361) raw, untrimmed comparison in `setSearch` | `aTrailingSpaceIsTheSameSearchAndKeepsThePick`, `theStateIsNotLoaded…` |
  | X2 | (review of #361) unchanged-text guard removed | `aTrailingSpaceIsTheSameSearchAndKeepsThePick`, `theStateIsNotLoaded…` |
  | X3 | (review of #361) any change of the field clears the pick | `onlyANonEmptyFieldClearsThePick` |
  | X4 | (review of #361) `showsResults` without `isLoaded` | `theStateIsNotLoaded…` |

  After the review round: targeted `ResourceFinderModelTest` BUILD SUCCESSFUL, 12 tests, 0 failures.

- **A19.** The merge-base diff lists the ticket's two Files and this ticket file only.

### Notes for dependent tickets

- **ASV-571 (screen):** build the model on `rememberKeyedScope(farmId, …)` (A14; `state` is `SharingStarted.Eagerly`); hold the field and the pick in `rememberSaveable`, pass them as `initialSearch` / `initialSelection`, call `setSearch` on each change and `select` on a chip or result row, and write `state.selectedItemId` back into the saved pick (typing clears it in the model). Draw the header alone while `!state.isLoaded`. Title `ResourceFinderModel.SCREEN_NAME`, placeholder `PLACEHOLDER`. Results show while `state.showsResults`; "Monster drops" only while `selection.showsMonsterDrops`; a drop name taps only when `DropLine.opens`. Pass `showMonster = { deps.push(MonstersRoutes.monster(tab, it)) }` and `openItem` as the Mines home does. The screen's own strings (iOS `MinesFinderViews.swift:70-73, 84` at `034ccf35`): section titles "Best floors" and "Monster drops", and "No floor holds it: only monsters drop it" when the item has no floor line.
