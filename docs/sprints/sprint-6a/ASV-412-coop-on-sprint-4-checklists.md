# ASV-412: Put the switcher and the Shared badge on the sprint-4 Checklists screens, gate raccoon requests on any player, and give them the shell's farm line (BACKLOG 10.1.8)

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-407, ASV-431, ASV-444 (lane CK4 order), ASV-441 (`checklists/museum/MuseumModel.kt` order) |

**Parity row:** `docs/parity/MATRIX.md` → Co-op players, per-player/shared progress (and the Checklists S4 note "co-op player chip and co-op scoping (S6)")
**Backlog:** `docs/sprints/BACKLOG.md` 10.1.8 (the sprint-4 screens' part) (deleted from the backlog by the sprint-6 plan).
**iOS reference (at `034ccf35`):** `Packages/AppShell/Sources/AppShell/AppShellCoop.swift:39-48` (switcher: crafting `crafting`/`craftingLearned`, cooking `eventIds`, fishing `fishNames`, secret notes, books `bookRead`, quests `quest`/`specialOrder`/`activeSpecialOrder`), `:56-68` (Shared badge: Community Center, museum, raccoon — its Giant Stump read is every player's —, fish ponds), `:182-192` (`anyPlayerHasCompleted`: one player's done quest opens the raccoon requests for all); tests `AppShellTests/CoopChromeTests.swift:76` `testEachScreenShowsItsChromeOnlyOnACoopFarm`, `:180` `testTheGiantStumpGateIsDoneWhenAnyPlayerHasDoneIt`, `:198` `testTheGiantStumpGateOnASinglePlayerFarmReadsAsBefore`; `StardewValleyGuideTests/CoopSwitcherStorageTests.swift` `testAFarmhandFishListResolvesThePlayerOnce`.

## Scope

- **Viewed player** for every sprint-4 model that reads or writes a per-player domain, pushed pages included: Cooking (`checklists/cooking/CookingModel.kt`), Fishing (`checklists/fishing/FishingModel.kt`, "host until S6" note dropped), Crafting (`crafting/*`), Secret notes (`secretnotes/*`), Books (`extras/BooksModels.kt`), Quests and special orders (`quests/*`). Each group holder's source keys on `(farmId, playerId)` (`distinctUntilChanged`, LANES rule 3); as iOS (D1), **a write looks the viewed player up at write time**: the write path reads `viewedPlayer.value` when it runs (then, inside its lock, the stored value fresh, LANES rule 2), never a player id captured when the screen or source was built. iOS screens get the coordinator's store, built with `player = .active(...)` (`StardewValleyGuide/StardewValleyGuide/SwiftData/SDTrackerProgressService.swift:52-62`), and each write resolves the row's player then: `update` (`:233-250`) → `rowPlayer` → `farmhandID()` (`:174-193`); only Perfection's co-op counts, the any-player gate and save import use `.pinned` stores. On a switch the visible screen is rebuilt at once (`reloadForPlayerSwitch`, `Packages/AppShell/Sources/AppShell/AppShellCoop.swift:214-240`), so no stale control survives: on Android the sources re-key on the viewed player through `distinctUntilChanged` and redraw on the flow's next emission (Room flows emit asynchronously; harmless, because a write reads the viewed player fresh), and ASV-407 pops the other tabs (review of #204, round 2, finding 2). Shared screens (Community Center, Museum, Fish ponds, Raccoon) keep the host row as today (`ProgressScope` already maps shared domains to `""`).
- **Raccoon gate.** `extras/RaccoonModels.kt` `doneQuestIds` (`:68`, the "co-op any player is S6's" note at `:62`) comes from `CoopPlayers.anyPlayerHasCompleted` for the stump quest; a single-player farm reads as before.
- **Chrome** on the root screens only: switcher on Cooking, Fishing, Crafting, Secret Notes, Books, Quests; badge on Community Center, Museum, Raccoon Requests, Fish Ponds (`rememberCoopChrome`, ASV-407).
- **10.1.8**: every sprint-4 screen whose bar **draws a farm line** (passes `farm =` to `StardewBarTitle`; checked on `83825602`) and starts it from `currentFarm()` reads `rememberShellFarmName()`: `CookingScreen.kt`, `FishingScreen.kt`, `CommunityCenterScreen.kt` (and `JojaChecklist.kt`), `BundleScreen.kt`, `ShoppingListScreen.kt`, `MuseumScreen.kt`, `QuestsListScreen.kt`, `SpecialOrdersListScreen.kt`, `CraftingListScreen.kt`, `MaterialsPickerScreen.kt`, `SecretNotesListScreen.kt`, `BooksListScreen.kt`, `BookDetailScreen.kt`, `RaccoonListScreen.kt`, `RaccoonRequestScreen.kt`, `FishPondsRootScreen.kt`, `PondListScreen.kt`, `FishPondScreen.kt`. The detail pages that read `currentFarm()` only for the farm id and draw no farm line (`CookingDetailScreen.kt`, `FishDetailScreen.kt`, `MuseumDetailScreen.kt`, `CraftingDetailScreen.kt`) are unchanged by this bullet (review of #204). A screen in the list whose farm line does not start with `produceState(null)` is left as it is and recorded.

## Out of scope

- The S5 screens (ASV-413). "Add to to-do" (ASV-431, before this). Item sprite helpers (ASV-442, after this).

**Files:** `…/ui/checklists/**`, `…/checklists/**`, `…/ui/quests/**`, `…/quests/**`, `…/ui/crafting/**`, `…/crafting/**`, `…/ui/secretnotes/**`, `…/secretnotes/**`, `…/ui/extras/**`, `…/extras/**`, their tests and goldens that change. About 1,000 lines (15 screens' bar lines, six models' player, ten chrome mounts and their tests; the largest S6a ticket, not split: every edit is the same mechanical change across lane CK4's files, one owner).

## Acceptance criteria

- [ ] `CoopChecklistsTest` (`RoomTestDb`, host + Sam): `testEachScreenShowsItsChromeOnlyOnACoopFarm` (each of the six switcher screens shows the chip and the four badge screens "Shared"; none on a host-only farm), `testAFarmhandFishListResolvesThePlayerOnce` (a fish caught with Sam viewed is Sam's only), `aMuseumDonationShowsForEveryPlayer`, `aCraftingTickAndAQuestTickWithSamViewedLandOnSamsRows`.
- [ ] `RaccoonModelsTest`: `testTheGiantStumpGateIsDoneWhenAnyPlayerHasDoneIt`, `testTheGiantStumpGateOnASinglePlayerFarmReadsAsBefore`.
- [ ] `aCheckOffAfterASwitchToSam_landsOnSam` (Cooking check-off): deterministic, no thread timing. With the host viewed, switch to Sam, wait until the screen shows Sam's values, then use a dish's check-off; the write lands on Sam's row and the host's row is unchanged (iOS: the rebuilt screen writes through the active-player store).
- [ ] `aCheckOffReadsTheViewedPlayerAtWriteTime` (Cooking check-off, the model's write path, no recomposition): build the source with the host viewed, set `viewedPlayer` to Sam without letting the screen redraw, then invoke the write; it lands on Sam's row (iOS `farmhandID()` at write time, `SDTrackerProgressService.swift:174-193, 233-250`). It fails when the write uses a player id captured when the source or screen was built (record the run).
- [ ] `CoopChecklistsFarmLineTest` (10.1.8): `theFarmLineDrawsInTheFirstFrame_<group>` for Cooking, Fishing, Community Center, Museum, Quests, Crafting, Secret notes, Books, Raccoon and Fish ponds: the first composed frame already shows the farm line; each fails with `produceState(null)` (record one run).
- [ ] Every sprint-4 golden unchanged on a single-player farm.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out

(Implementer fills.)
