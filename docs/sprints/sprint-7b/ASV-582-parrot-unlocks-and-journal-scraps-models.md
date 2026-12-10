# ASV-582: Port the Parrot unlocks and Journal Scraps models

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-580, ASV-581 (two iOS cases drive both screens) |

**Parity row:** `docs/parity/MATRIX.md` → Ginger Island (+ Perfection's Golden Walnuts count and its "Ginger Island" route, deferred by S5 ASV-318 / ASV-320)
**iOS reference (at `034ccf35`):** `Packages/IslandFeature/Sources/IslandFeature/IslandViewModels.swift:325-439` (`ParrotUnlockRow` 328-351: state "Bought", "Affordable now", "Needs 1 more walnut", "Needs N more walnuts"; subtitle "<area> · N walnuts · <state>"; `ParrotUnlocksViewModel` 359-439: list id `island.parrotUnlocks`, placeholder "Search unlocks", screen name "Parrot unlocks", section titles "Next" and "Unlocks"; the pinned next = the first unbought by (in-game order, name), ignoring search and sort; search over name and area); `IslandChecklistViewModels.swift:148-231` (`JournalScrapRow` 151-159, title "Journal Scrap N"; `JournalScrapsViewModel` 166-231: list id `island.journalScraps`, placeholder "Search scraps", screen name "Journal Scraps"; A–Z by (location, number), in-game by (number, id); search title and location); tests `WalnutTrackerViewModelTests.swift:25`, `:45`, `:60`, `:283`; `IslandChecklistTests.swift:19`, `:141`, `:157`.

## Scope

- `…/island/ParrotUnlocksModel.kt` (new): rows, the pinned "Next" row, the "Unlocks" section, the counter (shared `IslandCounter`), hide completed, sorts, search, empty state, `toggle(id)` through ASV-580's source, the `trackerMenu` over `island.parrotUnlocks`.
- `…/island/JournalScrapsModel.kt` (new): rows "Journal Scrap N" with location subtitle, sorts, search, hide completed, empty state, `toggle(id)` (per player: ASV-580's source resolves the viewed player at write time), the `trackerMenu` over `island.journalScraps`.

## Out of scope

- Field Office (ASV-583). Screens (ASV-587).

**Files:** `…/island/ParrotUnlocksModel.kt`, `…/island/JournalScrapsModel.kt` (new); tests `test/…/island/ParrotUnlocksModelTest.kt`, `test/…/island/JournalScrapsModelTest.kt` (new, `RoomTestDb`). About 320 lines. No existing file is edited.

## Acceptance criteria

- [ ] `ParrotUnlocksModelTest` ports by name: `theSavedKeysAndListIDsAreFrozenLiterals` (parrot half of `:25`: domain `parrotUnlocks`, list id `island.parrotUnlocks`), `buyingAnUnlockLowersAvailableByItsCost` (`:45`; "Spent 0 · Available 96", 86, "Spent 10 · Available 86", "Spent 11 · Available 85"), `affordableNowFlipsExactlyAtAvailableEqualsCost` (`:60`; "Needs 1 more walnut", "Affordable now", "Island South · 10 walnuts · Affordable now", "Needs 10 more walnuts", "Bought"), `theNextUnboughtUnlockIsPinnedAndHideCompletedHidesBoughtOnes` (`:283`).
- [ ] `JournalScrapsModelTest` ports by name: `theSavedKeysAndListIDsAreFrozenLiterals` (journal half of `IslandChecklistTests:19`: domain `journalScraps`, list id `island.journalScraps`, placeholder "Search scraps"), `journalScrapsHonourHideCompleted` (`:141`), `journalScrapsSortSearchAndArePerFarm` (`:157`); plus `aScrapTickedWhileViewingAFarmhandIsTheFarmhandsAlone` (A20: the host's row stays unticked).
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Ports about 305 iOS lines: `IslandViewModels.swift:325-439` (115), `IslandChecklistViewModels.swift:148-231` (84), the seven cases (about 105). | PROCESS ticket size. |
| The two frozen-literal iOS cases are ported in halves, each half by the iOS name in the test class of the model it names. | Keeps each model ticket's test file its own; the four literals are all pinned (ASV-581, 582, 583). |

## Close-out

(filled at close)
