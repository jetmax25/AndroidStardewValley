# ASV-587: Build the Parrot unlocks, Field Office and Journal Scraps screens

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-582, ASV-583, ASV-586 (`ui/island/IslandRoutes.kt` chain: 586 → 587 → 588) |

**Parity row:** `docs/parity/MATRIX.md` → Ginger Island (+ Perfection's Golden Walnuts count and its "Ginger Island" route, deferred by S5 ASV-318 / ASV-320)
**iOS reference (at `034ccf35`):** `Packages/IslandFeature/Sources/IslandFeature/IslandViews.swift:242-335` (`ParrotUnlocksView`, `ParrotUnlockRows`: the counter card without the hint, the pinned "Next" plank, the "Unlocks" plank; `ParrotUnlockRowView`: box, name, "<area> · N walnuts · <state>", "Affordable now" drawn only when affordable); `IslandChecklistViews.swift:1-205` (`FieldOfficeView` / `FieldOfficeRows` 11-73: reward lines and total, a plank per collection with its "X of Y donated" progress; `FieldOfficeSlotRowView` 78-107: box, item chip, "×N" only above one; `FieldOfficeSlotControls` 111-124; `JournalScrapsView` / `JournalScrapRows` / `JournalScrapRowView` 128-205); `IslandFeature.swift:106-130` (`makeFieldOffice`, `makeJournalScraps`, `makeParrotUnlocks`: bar titles "Field Office", "Journal Scraps", "Parrot unlocks"; each has its menu); tests `IslandScreenTests.swift:172`, `:204`, `:219`, `:292`, `:424`, `:471`, `:489`, `:516`; `IslandWiringTests.swift:132`, `:156`.

## Scope

- `…/ui/island/ParrotUnlocksScreen.kt`, `…/ui/island/FieldOfficeScreen.kt`, `…/ui/island/JournalScrapsScreen.kt` (new): each a `StardewListScreen` over its ASV-582 / 583 model and the group's one source (ASV-586's holder), with its placeholder, "Sort & filter" sheet, empty state, `StardewBarTitle(<screen name>, farm = rememberShellFarmName())` with **no co-op chrome** (sprint-7a LANES rule 15: iOS `coopScoped` registers only the island root, `AppShellCoordinator.swift:520`, `AppShellCoop.swift:133-137`, and `installCoopChrome` returns early for any other screen, `:141-142`; as ASV-569's pushed pages), no Report button. A per-player page reads and writes the player chosen on the root (the group's source follows `coop.viewedPlayer(farmId)`). Item chips call `ExploreDependencies.openItem`. Toggling a row keeps the page open (A12: iOS reloads in place).
- `…/ui/island/IslandRoutes.kt` (edit, after ASV-586): the `island/parrotUnlocks`, `island/fieldOffice` and `island/journalScraps` placeholders draw these screens. `island/trader` stays a placeholder (ASV-588).

## Out of scope

- The trader (ASV-588). The walnut row and chip (ASV-585, reused).

**Files:** `…/ui/island/ParrotUnlocksScreen.kt`, `…/ui/island/FieldOfficeScreen.kt`, `…/ui/island/JournalScrapsScreen.kt` (new), `…/ui/island/IslandRoutes.kt` (edit); tests `test/…/ui/island/IslandChecklistScreensTest.kt` (new), `test/…/ui/island/IslandScreenshotTest.kt` (ASV-586's, add three cases), goldens `island_parrot_unlocks_{light,dark}.png`, `island_field_office_{light,dark}.png`, `island_journal_scraps_{light,dark}.png`. About 480 lines. Existing files edited: `ui/island/IslandRoutes.kt`, `test/…/ui/island/IslandScreenshotTest.kt` (both this sprint's).

## Acceptance criteria

- [ ] `IslandChecklistScreensTest` (`RoomTestDb`) ports by name: `theRenderedParrotUnlocksComposesThePinAndItsRowsAct` (`:172`), `affordableNowIsDrawnOnlyWhenAffordable` (`:204`), `theChipsBoxesAndRowsAre44PointTargets` (`:219`, parrot half, at 48 dp), `theFieldOfficeHintIsDrawnOnTheWalnutCounterOnly` (`:292`, parrot half: never on the unlocks' counter), `theRenderedFieldOfficeComposesEveryPartAndItsRowsAct` (`:424`), `aSlotDrawsItsChipAndOnlyAQuantityAboveOne` (`:471`), `theRenderedJournalScrapsComposesItsRowsAndTheyAct` (`:489`), `theNewRowsAndControlsAre44PointTargets` (`:516`, slot and scrap half, at 48 dp; the trader half is ASV-588's).
- [ ] Ports `IslandWiringTests` by name, in halves: `theSlotAndScrapBoxesAreCheckOffsAndTheTradersControlsAreNot` (`:132`, slot and scrap half: ticking `bat.(O)827` reads "Bat: 1 walnut · Earned"; ticking `scrap-10` writes `journalScraps`), `traderAndSlotChipsOpenTheSharedItemDetail` (`:156`, slot half: the `snake.(O)826` chip "Snake Vertebrae" opens `tab/Explore/item/(O)826`).
- [ ] `aScrapTickedOnAFarmhandStaysTheFarmhands` (A20, on the screen: switch to the farmhand, tick, switch back, the host's row is unticked); `aTickKeepsThePageOpen` (A12, on each of the three).
- [ ] `IslandScreenshotTest`: the three golden pairs above recorded on Linux and listed in the PR.
- [ ] `IslandChecklistScreensTest.aPushedPageDrawsTheFarmLineAndNoSwitcher`: on a co-op farm the three pushed pages' bars carry the farm line and neither the switcher nor the Shared badge; with Sam chosen on the root, a scrap ticked on the pushed page is Sam's row, and the host's reads unticked.
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Ports about 466 iOS lines: `IslandViews.swift:242-335` (94), `IslandChecklistViews.swift` (205), `IslandFeature.swift:106-130` (25), the eight `IslandScreenTests` cases (about 110), two `IslandWiringTests` halves (about 30). | PROCESS ticket size. |
| iOS's ad-hook "check-off" counts (`IslandWiringTests.swift:132`) are asserted as the completion flag written, and "no check-off" as no tracker row written. | Android has no ad hook until S8, as ASV-461 and ASV-471 recorded. |
| Three screens in one ticket. | They share the island group's route file and holder, and one chain step keeps `IslandRoutes.kt` to one editor at a time; each screen is a thin list over its model. |

## Close-out

(filled at close)
