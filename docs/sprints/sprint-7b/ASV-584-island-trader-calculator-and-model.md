# ASV-584: Port the Island Trader calculator and its model

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-580 |

**Parity row:** `docs/parity/MATRIX.md` → Ginger Island (+ Perfection's Golden Walnuts count and its "Ginger Island" route, deferred by S5 ASV-318 / ASV-320)
**iOS reference (at `034ccf35`):** `Packages/IslandFeature/Sources/IslandFeature/IslandTraderCalculator.swift:1-73` (`TraderAvailability` 9-20; `forward` 25-29: trades = ⌈want / receive⌉, give = trades × give quantity; `ReverseHit` 32-38; `reverse` 42-47: ⌊have / give⌋ × receive over the trades taking the item; `availability` 52-72 from the farm's day); `IslandTraderViewModel.swift:1-170` (chips 12-17, trade row 20-34, reverse row 37-43; titles "Island Trader", "What do I need?", "What can I get?", "All trades", "Trade", "Want", "Item", "I have" 49-56; the first trade and the first taken item picked at start; "Give N <item> · Get M"; "Give N <item> · <trades>"; taken items unique, A–Z by (name, id); "Up to N <title> · <trades>" and "<title>: not enough for one trade, needs N"; want clamped 1…999 139-142; have clamped 0…9999 150-153; a recipe's title "<name> recipe" 161-164; chips give then receive 166-169); `IslandText.swift:47-92` (weekday names, `weekday(named:)` lower-cases first 50-61, "Available today", "Available tomorrow", "Next: <Weekday>", the note or "Not always stocked" 79-87, "1 trade" / "N trades" 90-92); tests `Packages/IslandFeature/Tests/IslandFeatureTests/IslandTraderTests.swift` (10 cases).

## Scope

- `…/island/IslandTraderCalculator.kt` (new): `TraderAvailability`, `forward`, `ReverseHit`, `reverse`, `availability(trade, day)` over `farm/FarmWeekday.kt` (`FarmWeekday.fromRaw(name.lowercase())`; `ofDay`); an unknown weekday name is no restriction, as iOS.
- `…/island/IslandTraderModel.kt` (new): a pure state of (picked trade id, want, picked item id, have) and the source's tables, item names and farm day: trade rows with their badge, forward card text and chips, taken items, reverse rows and texts, the clamps. Nothing is saved (iOS keeps the picks in memory only); the screen (ASV-588) holds the four picks in `rememberSaveable` (A13).
- `…/island/IslandText.kt` (ASV-580's file): append the trader texts of `IslandText.swift:47-92`.

## Out of scope

- The screen (ASV-588).

**Files:** `…/island/IslandTraderCalculator.kt`, `…/island/IslandTraderModel.kt` (new), `…/island/IslandText.kt` (edit, ASV-580's file, after it lands); tests `test/…/island/IslandTraderCalculatorTest.kt`, `test/…/island/IslandTraderModelTest.kt` (new). About 450 lines. Existing file edited: `…/island/IslandText.kt` (this sprint's).

## Acceptance criteria

- [ ] `IslandTraderCalculatorTest` ports by name: `forwardForAGiveFiveReceiveOneTrade` (`:30`), `forwardRoundsTradesUpForAGiveOneReceiveFiveTrade` (`:37`), `reverseListsOnlyTradesTakingTheItemWithTheMaxReceivable` (`:49`), `aWeekdayTradeIsAvailableOnItsWeekdayAndOtherwiseNamesTheNext` (`:68`), `otherAvailabilitiesAndAnUnknownWeekday` (`:81`), `everyBundledWeekdayTradeParses` (`:166`; the seven weekday trades of `IslandTraderTrades.json`).
- [ ] `IslandTraderModelTest` ports by name: `theForwardCardTextFollowsThePickedTradeAndTheWantedCount` (`:102`; "Banana Pudding recipe", "Give 30 Taro Root · 1 trade", "Give 15 Mango · 3 trades", "Give 2 Banana · 2 trades", want 0 → 1, 5000 → 999), `theReverseAnswersFollowTheItemAndTheCountHeld` (`:120`), `tradeRowBadgesFollowTheFarmsDay` (`:138`), `everyTraderChipOpensItsItem` (`:156`).
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Ports about 463 iOS lines: `IslandTraderCalculator.swift` (73), `IslandTraderViewModel.swift` (170), `IslandText.swift:47-92` (46), `IslandTraderTests.swift` (174). | PROCESS ticket size. |
| The model is a pure function of the four picks; the screen keeps them in `rememberSaveable`. | A13; iOS saves nothing for the trader (`IslandFeature.swift:98-103` gives it no menu and no store). |

## Close-out

(filled at close)
