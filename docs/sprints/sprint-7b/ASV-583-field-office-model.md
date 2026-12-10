# ASV-583: Port the Field Office model: donations per slot and each collection's walnut reward

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-580 |

**Parity row:** `docs/parity/MATRIX.md` → Ginger Island (+ Perfection's Golden Walnuts count and its "Ginger Island" route, deferred by S5 ASV-318 / ASV-320)
**iOS reference (at `034ccf35`):** `Packages/IslandFeature/Sources/IslandFeature/IslandChecklistViewModels.swift:1-146` (`FieldOfficeSlotRow` 14-30: quantity "×N" only above one, chip action "Open <name>", accessibility "<name>, N to donate"; `FieldOfficeSection` 33-39; `FieldOfficeViewModel` 48-146: list id `island.fieldOffice`, placeholder "Search fossils", screen name "Field Office", "Earned"; reward lines "<collection>: <n walnuts> · Earned" or "· X of Y donated" in in-game order; total "Earned X of Y walnuts"; A–Z sorts collections and slots by name; search over the collection name or the item name); `IslandProgress.swift:25-47` (`FieldOfficeProgress`, ASV-580); tests `IslandChecklistTests.swift:19`, `:34`, `:55`, `:70`, `:101`, `:109`.

## Scope

- `…/island/FieldOfficeModel.kt` (new): sections per collection (progress "X of Y donated"), slot rows (item chip, quantity), reward lines, reward total, hide completed, sorts, search, empty state, `toggle(slotId)` through ASV-580's source (`fieldOffice` is shared: the host's row), the `trackerMenu` over `island.fieldOffice`.

## Out of scope

- The screen (ASV-587). Ticking the matching walnut rows when a reward is earned: iOS only hints (`IslandChecklistTests:120`, ASV-581).

**Files:** `…/island/FieldOfficeModel.kt` (new); test `test/…/island/FieldOfficeModelTest.kt` (new, `RoomTestDb`). About 260 lines. No existing file is edited.

## Acceptance criteria

- [ ] `FieldOfficeModelTest` ports by name: `theSavedKeysAndListIDsAreFrozenLiterals` (Field Office half of `:19`: domain `fieldOffice`, list id `island.fieldOffice`, placeholder "Search fossils", slot id `large.(O)823`), `aCollectionIsEarnedOnlyWhenEverySlotIsDonated` (`:34`), `donatedSlotsPersistPerFarm` (`:55`), `fieldOfficeRowsSortHideAndSearch` (`:70`), `aSlotsChipOpensItsItem` (`:101`), `theBundledSlotIDsAreUnique` (`:109`; 4 collections, 9 slot ids).
- [ ] `theRewardLinesAndTotalReadTheDonations` ("Bat: 1 walnut · Earned", "Earned 1 of 11 walnuts" on the bundled tables; iOS `IslandWiringTests.swift:39`'s "Earned 0 of 11 walnuts").
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Ports about 250 iOS lines: `IslandChecklistViewModels.swift:1-146` (146) and the six cases (about 100). | PROCESS ticket size. |

## Close-out

(filled at close)
