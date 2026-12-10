# ASV-567: Build the resource finder model: "I need…", quick chips, best floors and monster drops

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-566 (`caveguide/MinesResourceIndex.kt`), ASV-564 (`caveguide/MinesHomeModel.kt`: the dangerous switch the test flips) |

**Parity row:** `docs/parity/MATRIX.md` → Cave guide
**iOS reference (at `034ccf35`):** `Packages/CaveGuideFeature/Sources/CaveGuideFeature/MinesResourceFinderViewModel.swift:23-38` (screen name "Resource finder", placeholder "I need…", the eight chip items in order: Copper Ore, Iron Ore, Gold Ore, Coal, Quartz, Amethyst, Frozen Tear, Diamond; a chip shows only when its item has a hit), `:40-139` (`Chip`, `FloorLine` with subtitle floors · status · elevator, `DropLine`, `Selection`; not a list: no list id, no display options), `:140-176` (`reload`: rebuild the index when dangerous mode changed; results only while the search is active; `noResultsMessage`; `select`, `openItem`, `showMonster`), `:180-211` (`makeSelection`, `kindName` "Ore node", "Gem node", "Geode", "Forage", "Monster drop", "Treasure chest"; "Reachable now" / "Reach floor N first"; "Nearest elevator: the entrance" / "floor N"), `:212-217` (`floorsText` "Floor 10", "Floors 40–79", "Floors 1–9, 11–19"), `:220-222` (`percent`: `String(format: "%g%%")`). Tests ported: `Packages/CaveGuideFeature/Tests/CaveGuideFeatureTests/MinesFinderPrepScreenTests.swift:100` `testSearchingGoldShowsGoldOreAndGoldOresOreNodeRangeFollowsTheDeepestFloor`, `:143` `testEachHitKindHasItsOwnBestFloorsLine`, `:168` `testMonsterDropsListExactlyTheDroppingMonstersAndHideWhenNoneDo`, `:188` `testQuickChipsShowOnlyItemsWithAHit`, `:205` `testTogglingDangerousModeRebuildsTheIndex`, `:226` `testAConditionalDropShowsItsNoteAndAnUnconditionalOneNone`, `:250` `testTheHeaderOpensTheItemAndTypingClearsThePick`; test setup `:1-99` (the slime goo and ectoplasm fixture monsters).

## Scope

- `…/caveguide/ResourceFinderModel.kt` (new): the finder model over `MinesProgress.observe()` (deepest floor and dangerous mode, so the index rebuilds when the Mines home switches dangerous mode, with no reload call), the tables and `StardewListSearch` (`ui/design/StardewList.kt:71-76`: `isActive`, `noResultsMessage` "No results for “zzz”"). `select(itemId)`, `openItem`, nullable `showMonster`. Screen-held state (search, the picked item) is the screen's `rememberSaveable` (ASV-571); the model takes them as inputs.
- `percent(value)`: C `%g` with `%`: six significant digits, trailing zeros and a trailing point dropped ("12%", "0.5%", "9.5%"), rounded from the exact binary value as printf does. Not `monsters/MonsterText.chance` (two decimals): the finder is iOS's `%g`.

## Out of scope

- The screen (ASV-571). The finder deep link `makeResourceFinder(itemId:)`: iOS's AppShell never calls it.

**Files:** new `…/caveguide/ResourceFinderModel.kt`; test `test/…/caveguide/ResourceFinderModelTest.kt` (new). About 420 lines.

## Acceptance criteria

- [ ] `ResourceFinderModelTest` ports by name: `searchingGoldShowsGoldOreAndGoldOresOreNodeRangeFollowsTheDeepestFloor` (Gold Ore and Gold Bar listed; with deepest one short of the first gold floor, "Reach floor N first" and the nearest elevator; at it, "Reachable now"), `eachHitKindHasItsOwnBestFloorsLine` (titles in kind order, "Floor 1" … "Floor 10", statuses, the last subtitle "Floor 10 · Reach floor 10 first · Nearest elevator: floor 10", first elevator "the entrance"), `monsterDropsListExactlyTheDroppingMonstersAndHideWhenNoneDo` ("Normal Frozen", "Normal Lava"; "Floors 41–49, 51–59, 61–69, 71–79 · 20%"; the last chance "0.5%"; Copper Ore has none), `quickChipsShowOnlyItemsWithAHit` (fixture: "Copper Ore", "Iron Ore", "Quartz"; shipped: all eight in order), `togglingDangerousModeRebuildsTheIndex` (dangerous on through `MinesHomeModel.setDangerousMode`: "Dangerous Earth", "Floors 1–9, 11–19, 21–29, 31–39"; off: back), `aConditionalDropShowsItsNoteAndAnUnconditionalOneNone` (fixture and shipped Ectoplasm note "Only while the quest \"A Curious Substance\" is active", "· 9.5% ·"; Gold Ore from a ghost none), `theHeaderOpensTheItemAndTypingClearsThePick`.
- [ ] `ResourceFinderModelTest.percentIsPrintfG`: 12.0 → "12%", 0.5 → "0.5%", 9.5 → "9.5%", 0.1 → "0.1%", 33.333333 → "33.3333%".
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Ports about 400 iOS lines: `MinesResourceFinderViewModel.swift` 223, seven cases about 160, the shared setup about 20 of `:1-99`. | Budget. |
| `testTheDeepLinkOpensTheFinderOnTheItem` (`MinesFinderPrepScreenTests.swift:263`) is not ported: it tests `makeResourceFinder(itemId:)`, which iOS's AppShell never calls, and Android has no route that would. | No caller on either platform; adding one would be behaviour iOS does not have. |
| The model watches the Room flow instead of iOS's reload on appear; the dangerous-mode test asserts the next emitted state after the write. | DECISIONS A13 / A18. |

## Close-out

(Implementer fills: commands run with their result lines, tests added, screenshots, anything left.)
