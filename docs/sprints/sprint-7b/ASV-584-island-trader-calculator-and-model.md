# ASV-584: Port the Island Trader calculator and its model

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | ASV-580 |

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

- [x] `IslandTraderCalculatorTest` ports by name: `forwardForAGiveFiveReceiveOneTrade` (`:30`), `forwardRoundsTradesUpForAGiveOneReceiveFiveTrade` (`:37`), `reverseListsOnlyTradesTakingTheItemWithTheMaxReceivable` (`:49`), `aWeekdayTradeIsAvailableOnItsWeekdayAndOtherwiseNamesTheNext` (`:68`), `otherAvailabilitiesAndAnUnknownWeekday` (`:81`), `everyBundledWeekdayTradeParses` (`:166`; the seven weekday trades of `IslandTraderTrades.json`). **Evidence:** `IslandTraderCalculatorTest` 8 / 8 pass (the six named, `aWeekdayNameIsReadIgnoringCase`, `theTraderTextsAreIosBytes`); mutations 1–5 below.
- [x] `IslandTraderModelTest` ports by name: `theForwardCardTextFollowsThePickedTradeAndTheWantedCount` (`:102`; "Banana Pudding recipe", "Give 30 Taro Root · 1 trade", "Give 15 Mango · 3 trades", "Give 2 Banana · 2 trades", want 0 → 1, 5000 → 999), `theReverseAnswersFollowTheItemAndTheCountHeld` (`:120`), `tradeRowBadgesFollowTheFarmsDay` (`:138`), `everyTraderChipOpensItsItem` (`:156`). **Evidence:** `IslandTraderModelTest` 6 / 6 pass (the four named, `aTradeRowsLabelJoinsItsTexts`, `noTradesPicksNothing`); mutations 6–11 below.
- [x] Validate command green (`.claude/sprint-config.json`). **Evidence:** see Close-out.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Ports about 463 iOS lines: `IslandTraderCalculator.swift` (73), `IslandTraderViewModel.swift` (170), `IslandText.swift:47-92` (46), `IslandTraderTests.swift` (174). | PROCESS ticket size. |
| The model is a pure function of the four picks; the screen keeps them in `rememberSaveable`. | A13; iOS saves nothing for the trader (`IslandFeature.swift:98-103` gives it no menu and no store). |
| `IslandTraderModel(trades, itemName)` holds no state: `initialPicks` (iOS `init`: first trade, first taken item A–Z, want 1, have 0), `setWant` / `setHave` return the clamped value, `state(picks, context)` is iOS `reload()`; `IslandTraderModel.of(source)` builds it over the island source. | The PrizeShopModel pattern (ASV-503): a what-if value kept by the screen and passed in; the farm day comes in as `snapshot.context`, so a day change redraws the badges with no re-read. |
| `TraderAvailability` is a sealed interface (`Always`, `Today`, `Next(day)`, `Tomorrow`, `Note(note)`), iOS's enum with associated values; `ODD_DAYS` maps to today on an odd day of the month, else tomorrow, as iOS. | D1; ASV-580's note. |
| `IslandText.weekday(named)` is `FarmWeekday.fromRaw(named.lowercase())`; the weekday after today is `FarmWeekday.entries[(today.ordinal + offset) % 7]` (iOS `rawValue` is the ordinal). | Ticket Scope; one weekday type (`farm/FarmWeekday.kt`). |
| `everyTraderChipOpensItsItem` drops iOS's last line (no walnut or Field Office row written): the model has no store to write to. `tradeRowBadgesFollowTheFarmsDay` stands in iOS `bed.farm.advanceDay()` by the context's day 3 → 4. | The model is pure; Next day's tracker half is `FarmStore.advanceDay`, not the model's. |
| Four cases beside the ported ten: `aWeekdayNameIsReadIgnoringCase`, `theTraderTextsAreIosBytes`, `aTradeRowsLabelJoinsItsTexts`, `noTradesPicksNothing` (iOS's nil branches); `everyBundledWeekdayTradeParses` also asserts the seven weekday trades the ticket names. | Each kills a mutation the ported cases miss or pins iOS bytes. |
| `IslandTraderModel.Chip` is the model's chip value (iOS `TraderChip`); ASV-585's `IslandChip` draws it. | ASV-585 owns the composable. |

## Close-out

- **Done.** `island/IslandTraderCalculator.kt`: `TraderAvailability` (sealed: `Always`, `Today`, `Next(day)`, `Tomorrow`, `Note(note)`), `IslandTraderCalculator.forward` (`Forward(give, trades)`), `ReverseHit`, `reverse`, `availability(trade, context)`. `island/IslandTraderModel.kt`: `Chip` (`actionName`), `TradeRow` (`accessibilityLabel`), `ReverseRow`, `Picks`, `State`, `initialPicks`, `setWant` (1…999), `setHave` (0…9999), `state(picks, context)`, `open(itemId)` / `openItem`, the eight titles, `of(source)`. `island/IslandText.kt`: `weekday(named)`, `weekday(day)`, `AVAILABLE_TODAY`, `AVAILABLE_TOMORROW`, `NOT_ALWAYS_STOCKED`, `availability(...)`, `trades(n)`.
- **Tests** (14 new): `IslandTraderCalculatorTest` 8, `IslandTraderModelTest` 6.
- **Mutations** (11 of 11 killed; table in the PR body): (1) forward trades rounded down; (2) reverse not filtered by the item; (3) no "today" check for a weekday trade; (4) odd days read as even days; (5) `weekday(named)` drops Sunday; (6) a recipe's title without " recipe"; (7) want clamped from 0; (8) taken items sorted by id; (9) "Available tomorrow" drawn as "Available today"; (10) chips received-then-given; (11) have not clamped at 9999.
- **Validate.** `assembleDebug lintDebug performanceTest` BUILD SUCCESSFUL; `testDebugUnitTest verifyRoborazziDebug` BUILD SUCCESSFUL (415 classes, 4075 tests, 0 failures); the four Python checks print ok.
- **Locks.** None: nothing is written.

### Notes for dependent tickets

- ASV-588: `val model = IslandTraderModel.of(source)`; keep `model.initialPicks`' four fields in `rememberSaveable`; draw `model.state(picks, snapshot.context)` from `source.snapshots` (null = loading); write the steppers through `model.setWant` / `model.setHave`; set `model.openItem` to the item route; chips are `IslandTraderModel.Chip` (draw with ASV-585's `IslandChip`, action label `chip.actionName`); titles are `IslandTraderModel.SCREEN_NAME` … `HAVE_TITLE`.
- The trader's controls are not check-offs (iOS `IslandWiringTests`): no S8 hook here.
