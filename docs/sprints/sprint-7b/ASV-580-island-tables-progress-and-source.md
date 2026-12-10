# ASV-580: Load the Ginger Island tables, its progress rules and the island's one source

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | — |

**Parity row:** `docs/parity/MATRIX.md` → Ginger Island (+ Perfection's Golden Walnuts count and its "Ginger Island" route, deferred by S5 ASV-318 / ASV-320)
**iOS reference (at `034ccf35`):** `Packages/GuideData/Sources/GuideData/GDGingerIsland.swift:8-142` (`GDIslandArea` 8-10, `GDWalnut` 13-41, `GDParrotUnlock` 44-61, `GDIslandTrade` 64-97, `GDFieldOfficeCollection` 100-127, `GDJournalScrap` 130-142); `PipelineRows.swift:580-667` (the five decoders: a walnut with an unknown area or method is dropped, 585-602; `itemIds` and `weekdays` optional); `PipelineGuideDataLoader.swift:370-391` and `:595-605` (walnuts and unlocks by `inGameOrder`, trades in table order, collections by `inGameOrder`, scraps by `number`); `Packages/IslandFeature/Sources/IslandFeature/IslandProgress.swift:7-92` (domains 7-18; `FieldOfficeProgress` 25-47, slot id `"<collection id>.<item id>"` 28-30; `IslandCounter` 58-92); `IslandText.swift:9-45` (area and method names, "1 walnut" / "N walnuts", the locked banner); `IslandFeature.swift:11-64` (dependencies; `name(of:)` 61-63 falls back to the raw id); `IslandViewModels.swift:22-35` (`IslandFarmObserver`: farm and context change together); tests `Packages/GuideData/Tests/GuideDataTests/PipelineGuideDataLoaderTests.swift` class `GingerIslandTablesTests` (`:281` `testEveryAccessorReturnsEveryJSONRow`, `:291` `testWikiVerifiedTotals`, `:298` `testDecodedValues`, `:329` `testEveryReferencedItemResolves`); `Packages/AppShell/Tests/AppShellTests/IslandWiringTests.swift:18` `testTheTablesComeFromTheTypedLoader`; fixtures `Packages/IslandFeature/Tests/IslandFeatureTests/IslandFixtures.swift` (148 lines).

## Scope

- `…/island/IslandTables.kt` (new): `data class IslandTables(walnuts, parrotUnlocks, trades, fieldOfficeCollections, journalScraps)` with `companion suspend fun of(guideData)` over `GuideData.typedTable` (the pattern of `…/buildings/BuildingsTables.kt`). Row types `IslandWalnut`, `ParrotUnlock`, `IslandTrade`, `FieldOfficeCollection` (+ `FieldOfficeSlot`), `JournalScrap`; enums `IslandArea` (the nine areas of `Walnuts.json`), `WalnutMethod` (the nine methods), `TradeReceiveKind`, `TradeAvailability` (`always`, `weekdays`, `evenDays`, `conditional`) with `raw` / `fromRaw`. A walnut whose area or method is unknown is dropped (iOS `dto` nil). Orders as the iOS loader. Bundled figures: 64 walnut rows summing 130, 11 unlocks, 23 trades, 4 collections, 11 scraps.
- `…/island/IslandProgress.kt` (new): `object IslandDomains` (`WALNUTS = "walnuts"`, `PARROT_UNLOCKS = "parrotUnlocks"`, `FIELD_OFFICE = "fieldOffice"`, `JOURNAL_SCRAPS = "journalScraps"`, iOS bytes); `FieldOfficeProgress` (slot id, donated, `isEarned` = non-empty and every slot donated, `earnedWalnuts`); `IslandCounter` (`QI_ROOM_TARGET = 100`; `found` = Σ count over ticked walnut ids; `spent` = Σ cost over bought unlocks; `available = found − spent`, not clamped; `qiUnlocked` at found ≥ 100; `qiFraction`; `foundText`, `balanceText`, `qiText` as iOS 70-78) over plain id sets so Perfection (ASV-589) can reuse it.
- `…/island/IslandText.kt` (new): area and method names, `walnuts(n)`, `LOCKED_BANNER` (iOS bytes, `IslandText.swift:44-45`). ASV-584 adds the trader texts to this file.
- `…/island/IslandSource.kt` (new): the island screens' one source. Reads the current farm, its context (Ginger Island flag, day) and `coop.viewedPlayer(farmId)` (A20) and the four domains with **one** `FarmStore.progressByDomain` read; farm, context and progress switch together (iOS `IslandFarmObserver`; MonstersSource's pattern). `toggle(domain, id)` goes through `FarmStore.toggleCompleted(farmId, domain, id, playerId)` (read and write in one transaction), the player resolved **at write time** through `checklists/ChecklistPlayer.kt` (`forWrite`) so a switch between read and write writes the newly viewed player's `journalScraps` row; shared domains land on the host's row through `ProgressScope`. `itemName(id)` from the item graph, else the raw id (iOS `name(of:)`).
- `test/…/island/IslandFixtures.kt` (new): the iOS fixture rows, by value (`IslandFixtures.swift`), shared by ASV-581..588.

## Out of scope

- Every model and screen (ASV-581..588). Perfection (ASV-589). Save import of walnuts: iOS never applies them (`SaveImport/FarmImportDiff.swift:263-267`, `SaveImportApplier.swift:35-36`).

**Files:** `…/island/IslandTables.kt`, `…/island/IslandProgress.kt`, `…/island/IslandText.kt`, `…/island/IslandSource.kt` (all new); tests `test/…/island/IslandTablesTest.kt`, `test/…/island/IslandProgressTest.kt`, `test/…/island/IslandSourceTest.kt`, `test/…/island/IslandFixtures.kt` (all new). About 550 lines (see Decisions). No existing file is edited.

## Acceptance criteria

- [ ] `IslandTablesTest` ports `GingerIslandTablesTests` by name: `everyAccessorReturnsEveryJSONRow`, `wikiVerifiedTotals` (130 walnuts, unlock costs sum 116, scraps 1…11, 23 trades), `decodedValues` (gourmand-frog 15 / islandWest / farming / requires islandFarmhouse / items `(O)254`, `(O)262`, `(O)248`; banana-pudding-recipe gives `(O)881` × 30; bluebird-mask weekdays `wednesday`; Large Animal reward 6; islandWest cost 10, prerequisite islandNorth; scrap 4's walnut `scrap-4-dig`), `everyReferencedItemResolves` (every item id in the five tables is in the item graph). Plus `IslandWiringTests.testTheTablesComeFromTheTypedLoader` as `theTablesComeFromTheTypedLoader` (64, 11, 23, 4, 11) and `aWalnutWithAnUnknownAreaOrMethodIsDropped`.
- [ ] `IslandProgressTest`: `theDomainNamesAreFrozenLiterals` (the four strings and the fixture slot id `large.(O)823`; the list-id halves of `WalnutTrackerViewModelTests:25` and `IslandChecklistTests:19` are ported by name with their models, ASV-581..583); `aCollectionIsEarnedOnlyWhenEverySlotIsDonated` (an empty collection is never earned); `availableIsFoundMinusSpentAndNeverClamped`; `qisRoomUnlocksAtOneHundredNotNinetyNine` (the counter part of iOS `:81`); the three texts byte for byte.
- [ ] `IslandSourceTest` (`RoomTestDb`): one `progressByDomain` read per emission (query callback count); a farm switch emits the new farm's flag and rows together, never the old flag with new rows; `twoTogglesOnTwoThreadsEndWhereTheyBegan` (as `HeartEventsModelRoomTest`: own in-memory DB, `setQueryCallback` `CountDownLatch(2)` gate, two-thread pool, never `RoomTestDb.io`; LANES rule 2); `aToggleAfterASwitchWritesTheNewlyViewedPlayer` (journalScraps is per player: viewing Sam after the read writes Sam's row); `aSharedToggleLandsOnTheHostsRow` (walnuts ticked while viewing a farmhand); `anItemWithNoNameShowsItsRawId`.
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Ports about 585 iOS lines: `GDGingerIsland.swift` (142), `PipelineRows.swift:580-667` (88), the loader parts (about 30), `IslandProgress.swift` (92), `IslandText.swift:1-45` (45), `IslandFixtures.swift` (148), `GingerIslandTablesTests` (about 60); re-budgeted: about 550 Kotlin lines, because the fixtures are shared by eight tickets and one fixture file is cheaper than eight. | PROCESS ticket size. |
| `IslandCounter` and `FieldOfficeProgress` take plain id sets, not the source. | Perfection (ASV-589) counts walnuts from the host's `walnuts` rows without an island screen or holder (sprint-6b's rule for Buildings counts: Room flows, never a feature model). |
| One source for the whole island group (walnuts, unlocks, Field Office, scraps); the trader reads the same source's farm day. | A14: one source per screen group; iOS hands every island screen the same tracker and farm context (`IslandFeature.swift:11-64`). |
| `journalScraps` is per player and the other three shared, as Android `farm/ProgressScope.kt` already says (`:86`, `:116`, `:121`, `:127`); no scope change. | Matches iOS; the co-op chrome is the switcher (`CoopScreen.GINGER_ISLAND`, `ui/shell/CoopScreens.kt:59`). |
| `IslandFeatureLocalizationTests.testItsCatalogHoldsTheKeysItsCodeAsksFor` (`Packages/IslandFeature/Tests/IslandFeatureTests/IslandFeatureLocalizationTests.swift:38`) is not ported. | It checks the iOS string catalog; Android localization is S9 (DECISIONS D9), as every earlier feature's localization case. |

## Close-out

(filled at close)
