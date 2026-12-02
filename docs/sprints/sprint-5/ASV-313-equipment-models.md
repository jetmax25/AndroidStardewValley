# ASV-313: Port the Equipment root, collection list and item page models

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | ASV-312 |

**Parity row:** `docs/parity/MATRIX.md` → Equipment (+ compare weapons)
**iOS reference (at `034ccf35`):** `Packages/EquipmentFeature/Sources/EquipmentFeature/EquipmentViewModels.swift:38-42` (root: five collections + "Compare weapons" with no subtitle), 54-56 (saved: sort, show-completed, `relevantNow`), 106-120 (box toggles owned; row opens the item when it resolves, else the row's page), 275-280 and 331 (page: "Owned" row, or a card "Can be had once Ginger Island is unlocked." / "Trinkets drop once the Combat Mastery perk is claimed."), 341-364 (plank "Achievement" with "Reward for: X" rows; plank "Stats": weapon summary + 6 stats + Knockback when non-zero + special, ring effect, boots "Defense: n" / "Immunity: n", trinket "Re-forging changes: x" / "Best: y", hats none; plank "Where to find"); `EquipmentFeature.swift:137-151, 173-177` (reload on appear and farm change); `EquipmentViews.swift:225-255` (page order); tests `EquipmentViewModelTests.swift`.

## Scope

Under `…/equipment/`:

- `EquipmentSource.kt`: one source per screen group (A14) over `EquipmentProgress`, `FarmContext.gingerIslandUnlocked` and the `combat` mastery flag; follows a farm switch.
- `EquipmentRootModel.kt`: rows (title, "N / M owned"), then "Compare weapons"; opens `equipment/list/{collection}` and `equipment/compare`.
- `EquipmentListModel.kt`: tracker rows per collection (sections for weapons, badges, relevant, toggleable), list id and placeholder, plank "Owned"; row tap → `openItem(itemId)` when the item resolves, else `equipment/row/{rowId}`.
- `EquipmentPageModel.kt`: by row id or by item id (`rowId(forItem)`, ASV-300's `equipment/item/{itemId}`): title, Owned row or the why-no-box card, Achievement plank (opens `achievement/{id}`), Stats, Where to find; `null` when nothing resolves.

## Out of scope

- Comparison (ASV-314). Screens (ASV-315).

## Acceptance criteria

- [x] `EquipmentModelsTest`: ports `testAHatNamedByAnAchievementHasARewardRowThatRoutesToIt`, `testAHatNamedByTwoAchievementsHasTwoRows`, `testAHatNamedByNoAchievementHasNoRow`, `testARowOpensItsItemThroughOpenItemAndARowWithNoItemItsPage`, `testThePageStatesTheWeaponsStatsAndSources` (cite names); a trinket page on a farm without Combat Mastery has the card and no Owned row (`aTrinketPageWithoutCombatMasteryHasTheCardAndNoBox`).
- [x] (Added by the ASV-312 review, #155.) A tap on a row the farm cannot have writes nothing, iOS `EquipmentViewModels.swift:105-109` (`aTapOnARowTheFarmCannotHaveWritesNothing`); "Relevant now" hides the gated rows (`relevantNowHidesTheGatedRows`).
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| The screen-group source is `EquipmentScreenSource` in `EquipmentScreenSource.kt` (not `EquipmentSource.kt`); the existing `EquipmentSource` (a row's "where to find" line, ASV-312) keeps its name. | ASV-312 review amendment: `data class EquipmentSource` already exists. Renaming it would touch ASV-312's files and tests while ASV-314 works in the same package; a file named after the class it holds avoids two "EquipmentSource" names. |
| `EquipmentCatalog.kt` edited (allowed by the #155 amendment): `EquipmentRow : TrackerRow` with `override`s; `EquipmentCollection.key` is its own `when` of English literals, not `title`; new `hasItem(itemId)`. | `TrackerListRules.visibleRows` needs a `TrackerRow`; iOS `key` is never localized (R51); `hasItem` is iOS `items.item(itemID) != nil` for a row's tap, over the catalog's existing item-name lookup. |
| The models expose destinations and callbacks (`EquipmentDestination.Collection/Comparison`, `openItem`, `openDetail`, `openAchievement`), not route strings. | iOS does the same (`openDestination`, `openDetail`, `dependencies.openAchievement`); the routes are ASV-300's `ui/equipment/EquipmentRoutes.kt` (unmerged), which ASV-315 maps them onto (`equipment/list/<raw>`, `equipment/compare`, `equipment/row/<id>`, `achievement/<id>`). |
| The list's progress plank is titled by the collection ("Weapons, 3 of 62"), counting owned rows. | iOS `EquipmentListView` passes `progressTitle: viewModel.collection.title` (`EquipmentViews.swift:58-65`); read the ticket's "plank Owned" as "the plank counts owned rows". |
| The page's weapon stat lines ("Damage: 60–80", "Speed: +4", "Crit. chance: 2%", …) are written in `EquipmentPageModel.facts` with private `signed` / `percent` helpers, calling (not editing) `EquipmentCatalog.damageText`. | iOS builds them from `WeaponComparison.Stat` (`EquipmentViewModels.swift:345-352`), which ASV-314 ports in parallel; this ticket cannot import it. Follow-up: point `facts` at ASV-314's `WeaponComparison` once both merge. |
| "Compare weapons" title and key are constants on `EquipmentRootModel` (`COMPARE_TITLE`, `COMPARE_KEY`). | iOS reads them from `WeaponComparisonViewModel` (ASV-314's); the root needs only the words. Follow-up: share one constant once ASV-314 merges. |
| Writes go through one `Mutex` in the source with a fresh read of the farm's flags (as `BooksSource` / `RaccoonSource`). | A double tap on an owned row the farm can no longer have must untick it once; without the lock the second tap ticks it back (`aDoubleTapOnAnOwnedRowTheFarmCannotHaveUnticksItOnce` fails without it: `expected:<[]> but was:<[dragontooth-cutlass]>`). |
| `testAHatNamedByTwoAchievementsHasTwoRows` builds a catalog over the bundled tables with iOS's fixture achievement pair. | No bundled hat is named by two achievements (`Achievements.json`), so the case cannot be shown on bundled data alone. |

## Close-out

Files: `…/equipment/{EquipmentScreenSource,EquipmentRootModel,EquipmentListModel,EquipmentPageModel}.kt` (new, 480 lines); `…/equipment/EquipmentCatalog.kt` (edited per the #155 amendment); `test/…/equipment/EquipmentModelsTest.kt` (new, 18 tests, `RoomTestDb`).

- iOS cases ported by name: `testAHatNamedByAnAchievementHasARewardRowThatRoutesToIt`, `testAHatNamedByTwoAchievementsHasTwoRows`, `testAHatNamedByNoAchievementHasNoRow`, `testARowOpensItsItemThroughOpenItemAndARowWithNoItemItsPage`, `testThePageStatesTheWeaponsStatsAndSources` (Galaxy Sword is Level 13, Speed +4 in the bundled table; iOS's fixture says Level 1, +2).
- Also covered: the trinket and island cards, a tap on a gated row writes nothing, Relevant now hides gated rows (an owned one stays), the double-tap lock, no farm, list ids / placeholders / planks, the empty-state way out, root rows / keys / counts / destinations, `ofItem`, each collection's Stats lines, a farm switch and a Ginger Island edit through `forCurrentFarm`.
- Lock proof: with `writes.withLock {` replaced by `run {`, `aDoubleTapOnAnOwnedRowTheFarmCannotHaveUnticksItOnce` fails (`expected:<[]> but was:<[dragontooth-cutlass]>`); restored, it passes.
- `damageText` untouched (ASV-314's).
- Validate: locally `assembleDebug testDebugUnitTest verifyRoborazziDebug lintDebug` and the four Python checks passed; `performanceTest` failed only on the search timing limits (`SearchKeystrokePerformanceTest.kt:101`, a PROCESS known flake, and `SearchPerformanceTest.kt:186`) with the Mac at load average 50 from parallel Gradle runs; this diff touches no search code. CI's `build` on the PR head is the green run of record.
