# ASV-503: Port the festival detail model, its "Bring this" checks and the prize shop model

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-502 (`calendar/FestivalTables.kt`, `calendar/FestivalText.kt`) |

**Parity row:** `docs/parity/MATRIX.md` → Calendar + festivals
**iOS reference (at `034ccf35`):** `Packages/CalendarFeature/Sources/CalendarFeature/FestivalViewModels.swift:9-14` (domain `festivalBring`; ids `<festivalId>.<year>.<purpose>`, persisted), `:134-253` (`FestivalDetailViewModel`: `ItemChip` "Open <name>"; `BringRow` id / title (the purpose heading) / lines (category rule, note; empty ones dropped) / chips / checked, read as "title, lines…, Items: a, b"; `StockRow`; titles "Bring this", "Shop", "Tips"; `init?` nil for an unknown id; `bringID` :198-200; `facts` :203-211 "<dates> · <countdown>", hours, place, "Town shops are closed that day", summary; `tips`; `stockRows` :216-225 "<name> recipe", "Ng" or "N <currency plural>", " · up to N"; `reload` :227-242, the year is the next occurrence's; `toggle` :245-248 a check-off then reload; `open` :250-252), `:255-343` (`PrizeShopViewModel`: states "Affordable" / "Reached", `maximum` 999, `have` in memory only, title "<currency> shop" (buy) / "<currency> prizes" (sequence), `explanation`, `haveText` "I have N <plural>", `setHave` clamps 0…999, `setHave(text:)` keeps digits, first four, empty is 0; rows "<name> ×q", "N <currency>" singular when N is 1, " · up to N", " · one of these each day"; buy: cost ≤ have is affordable; sequence: index < have is reached); `Packages/GuideData/Sources/GuideData/GDFestivals.swift:93-137` (`GDPrizeShop`, modes `buy` / `sequence`), `PipelineRows.swift:1059-1083` (`PrizeShopRow`: an unknown mode drops the row), `PipelineGuideDataLoader.swift:472-474`, `:640-641` (prize shops by id); `Packages/AppShell/Sources/AppShell/AppShellCoop.swift:69` (`.calendar: [.domain("festivalBring")]`), `Packages/FarmStorage/Sources/FarmStorage/ProgressScope.swift:91` (`festivalBring` is shared). Tests: `FestivalViewModelTests.swift:102` `testBringChecksArePerFarmAndPerYear`, `:128` `testOnceThisYearsFestivalHasPassedTheListIsNextYears`, `:136` `testABringRowNamesItsItemsAndEachIsAnOpenAction`, `:151` `testTheFactsShopAndTips`, `:175` `testStockAndPrizeRowsOpenTheirItems`, `:187` `testCalicoEggAffordabilityFlipsExactlyAtTheCost`, `:207` `testGoldenTagMarksExactlyTheFirstNRowsReached`, `:224` `testTheHaveFieldReadsDigitsAndClamps`, `:255` `testSavedKeysAreTheShippedLiterals`; `Packages/AppShell/Tests/AppShellTests/FestivalsWiringTests.swift:75` `testABringCheckReachesTheAdHookAndAnIHaveEditDoesNot`, `:90` `testTheRealCalicoEggShopWithOneHundredEggs`.

## Scope

- `…/calendar/FestivalTables.kt` (ASV-502's file, edit): add `prizeShops: List<PrizeShopRow>` read with `guideData.typedTable("PrizeShops", …)` (unknown mode drops the row; by id), `prizeShop(festivalId)`; the types `PrizeShopRow(id, festivalId, currencyItemId, mode: PrizeShopMode, stock: List<PrizeShopStock(itemId, cost, quantity, limit?, rotating)>)`.
- `…/calendar/FestivalDetailModel.kt` (new): iOS `FestivalDetailViewModel` over `FestivalTables`, `FarmStore`, the item graph's names and `ChecklistPlayer`; `FESTIVAL_BRING = "festivalBring"`, `bringId(festivalId, year, purpose)`; `facts`, `tips`, `stockRows`, `bringRows: StateFlow` (each checked from `FarmStore.completedIds(farmId, "festivalBring", player)` where `player` is `ChecklistPlayer.viewedOn(farmId)`: the store maps the shared domain to the host, `ProgressScope.kt:134`), `year`, `countdown`; `toggle(rowId)`: `FarmStore.toggleCompleted(farmId, "festivalBring", rowId, ChecklistPlayer.forWrite(farmId))` (read and write in one Room transaction, `FarmStore.kt:204`), the player looked up at write time (A20); `open(itemId)` through the item opener. `of(festivalId)` returns null for an id the table does not hold. Re-reads on every farm change (A13: keyed on the farm id).
- `…/calendar/PrizeShopModel.kt` (new): iOS `PrizeShopViewModel` word for word; `have` is a plain value the screen keeps (`rememberSaveable`, A13), never saved.

## Out of scope

- The screens (ASV-508 detail, ASV-509 prize shop). The co-op chrome: the detail is a pushed page and carries none (iOS mounts the switcher on the Calendar root only, ASV-506).

**Files:** edit `…/calendar/FestivalTables.kt`; new `…/calendar/{FestivalDetailModel,PrizeShopModel}.kt`; tests new `test/…/calendar/{FestivalDetailModelTest,PrizeShopModelTest}.kt`, edit `test/…/calendar/FestivalFixtures.kt` (the fixture prize shops). About 450 lines.

## Acceptance criteria

- [ ] `FestivalDetailModelTest` (`RoomTestDb`): `bringChecksArePerFarmAndPerYear` (`luau.1.luauSoup`, "For the potluck soup"; farm B clean, farm A intact; year 2 reads `luau.2.luauSoup` unchecked), `onceThisYearsFestivalHasPassedTheListIsNextYears`, `aBringRowNamesItsItemsAndEachIsAnOpenAction` (read "Before you go, Gold for seeds, Plant by the 16th., Items: Strawberry Seeds"), `theFactsShopAndTips` (incl. "10am–2am (next day)"; an unknown id gives null), `stockAndPrizeRowsOpenTheirItems`, `savedKeysAreTheShippedLiterals` (`calendar.festivals`, "Search festivals", `hidePast`, `on`, `festivalBring`, `luau.3.grangeDisplay`, purposes `eggHunt`, `luauSoup`, `grangeDisplay`, `other`).
- [ ] Same test: `aBringCheckIsACompletionAndAnIHaveEditWritesNothing` (iOS `testABringCheckReachesTheAdHookAndAnIHaveEditDoesNot`: the flag for `luau.1.luauSoup` written; `setHave(100)` and `setHave("7")` leave the farm's tracker rows unchanged).
- [ ] Co-op (A20), same test: `aBringCheckAfterASwitchLandsOnTheSharedHostRow` — a two-player farm, `CoopPlayers` viewed player switched to the farmhand, then `toggle` at once (no collection in between): the row is stored under `ProgressScope.HOST` and reads checked while viewing either player.
- [ ] Race, same test: `twoTogglesOnTwoThreadsEndWhereTheyBegan` — two `toggle` calls of one row from two real threads, each farm-row read held at a gate until both have read (as `HeartEventsModelRoomTest.twoTogglesOnTwoThreadsEndWhereTheyBegan`); the `FarmStore` is built with `io = Dispatchers.IO`, never `RoomTestDb.io`; the row ends unchecked; the test fails if the read is taken outside `FarmStore.toggleCompleted`'s transaction.
- [ ] `PrizeShopModelTest`: `calicoEggAffordabilityFlipsExactlyAtTheCost`, `goldenTagMarksExactlyTheFirstNRowsReached`, `theHaveFieldReadsDigitsAndClamps`; over the real tables, `theRealCalicoEggShopWithOneHundredEggs` (affordable count = rows costing 100 or less; the 120-egg row unmarked).
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Ports about 470 iOS lines: `FestivalViewModels.swift:9-14,134-343` 216, `GDFestivals.swift:93-137` 45, `PipelineRows.swift:1059-1083` 25, loader 5, `FestivalViewModelTests.swift:102-135,136-163,175-241,255-266` about 155, `FestivalsWiringTests.swift:75-98` 24. | Budget (PROCESS). |
| "A check-off" (iOS's ad-hook count) is asserted as the completion flag written; the "I have" edit as no tracker write. | Android has no ad hook until S8 (as ASV-461, ASV-471 recorded). |
| The bring write uses `FarmStore.toggleCompleted` (one Room transaction) rather than a per-farm `Mutex`. | Brief "Race tests": one Room transaction that reads fresh inside it is allowed; the gated two-thread test still guards it. |
| The co-op test asserts the host row, not the farmhand's. | `festivalBring` is shared on both platforms (`ProgressScope.kt:134`, iOS `ProgressScope.swift:91`); A20's write-time lookup still runs (`ChecklistPlayer.forWrite`), and the store maps a shared domain to the host. |
| A12: a bring toggle stays on the page. | iOS `toggle` reloads in place (`:245-248`). |

## Close-out

(Implementer fills.)
