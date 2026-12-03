# ASV-412: Put the switcher and the Shared badge on the sprint-4 Checklists screens, gate raccoon requests on any player, and give them the shell's farm line (BACKLOG 10.1.8)

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-407, ASV-431, ASV-444 (lane CK4 order) |

**Parity row:** `docs/parity/MATRIX.md` → Co-op players, per-player/shared progress (and the Checklists S4 note "co-op player chip and co-op scoping (S6)")
**Backlog:** `docs/sprints/BACKLOG.md` 10.1.8 (the sprint-4 screens' part) (deleted from the backlog by the sprint-6 plan).
**iOS reference (at `034ccf35`):** `Packages/AppShell/Sources/AppShell/AppShellCoop.swift:39-48` (switcher: crafting `crafting`/`craftingLearned`, cooking `eventIds`, fishing `fishNames`, secret notes, books `bookRead`, quests `quest`/`specialOrder`/`activeSpecialOrder`), `:56-68` (Shared badge: Community Center, museum, raccoon — its Giant Stump read is every player's —, fish ponds), `:182-192` (`anyPlayerHasCompleted`: one player's done quest opens the raccoon requests for all); tests `AppShellTests/CoopChromeTests.swift:76` `testEachScreenShowsItsChromeOnlyOnACoopFarm`, `:180` `testTheGiantStumpGateIsDoneWhenAnyPlayerHasDoneIt`, `:198` `testTheGiantStumpGateOnASinglePlayerFarmReadsAsBefore`; `StardewValleyGuideTests/CoopSwitcherStorageTests.swift` `testAFarmhandFishListResolvesThePlayerOnce`.

## Scope

- **Viewed player** for every sprint-4 model that reads or writes a per-player domain, pushed pages included: Cooking (`checklists/cooking/CookingModel.kt`), Fishing (`checklists/fishing/FishingModel.kt`, "host until S6" note dropped), Crafting (`crafting/*`), Secret notes (`secretnotes/*`), Books (`extras/BooksModels.kt`), Quests and special orders (`quests/*`). Each group holder's source keys on `(farmId, playerId)` (`distinctUntilChanged`, LANES rule 3); a write re-reads the player inside it (LANES rule 2). Shared screens (Community Center, Museum, Fish ponds, Raccoon) keep the host row as today (`ProgressScope` already maps shared domains to `""`).
- **Raccoon gate.** `extras/RaccoonModels.kt` `doneQuestIds` (`:68`, the "co-op any player is S6's" note at `:62`) comes from `CoopPlayers.anyPlayerHasCompleted` for the stump quest; a single-player farm reads as before.
- **Chrome** on the root screens only: switcher on Cooking, Fishing, Crafting, Secret Notes, Books, Quests; badge on Community Center, Museum, Raccoon Requests, Fish Ponds (`rememberCoopChrome`, ASV-407).
- **10.1.8**: every sprint-4 screen that starts its farm line from `currentFarm()` (`CookingScreen.kt`, `CookingDetailScreen.kt`, `FishingScreen.kt`, `FishDetailScreen.kt`, `CommunityCenterScreen.kt`, `BundleScreen.kt`, `ShoppingListScreen.kt`, `MuseumScreen.kt`, `MuseumDetailScreen.kt`, `QuestsListScreen.kt`, `CraftingListScreen.kt`, `CraftingDetailScreen.kt`, `MaterialsPickerScreen.kt`, `SecretNotesListScreen.kt`, `BooksListScreen.kt`) reads `rememberShellFarmName()`.

## Out of scope

- The S5 screens (ASV-413). "Add to to-do" (ASV-431, before this). Item sprite helpers (ASV-442, after this).

**Files:** `…/ui/checklists/**`, `…/checklists/**`, `…/ui/quests/**`, `…/quests/**`, `…/ui/crafting/**`, `…/crafting/**`, `…/ui/secretnotes/**`, `…/secretnotes/**`, `…/ui/extras/**`, `…/extras/**`, their tests and goldens that change. About 600 lines.

## Acceptance criteria

- [ ] `CoopChecklistsTest` (`RoomTestDb`, host + Sam): each of the six switcher screens shows the chip and the four badge screens "Shared" (`testEachScreenShowsItsChromeOnlyOnACoopFarm`), none on a host-only farm; a fish caught with Sam viewed is Sam's only (`testAFarmhandFishListResolvesThePlayerOnce`); a museum donation shows for both.
- [ ] `RaccoonModelsTest`: `testTheGiantStumpGateIsDoneWhenAnyPlayerHasDoneIt`, `testTheGiantStumpGateOnASinglePlayerFarmReadsAsBefore`.
- [ ] `aCheckOffDuringASwitchLandsOnTheShownPlayer` (Cooking): two threads; fails with a captured id (record how).
- [ ] 10.1.8: a first-frame farm-line test per screen group (fails with `produceState(null)`).
- [ ] Every sprint-4 golden unchanged on a single-player farm.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out

(Implementer fills.)
