# ASV-162: Store heart events seen and port the iOS event gating

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | ASV-161 |

**Parity row:** `docs/parity/MATRIX.md` → Heart events
**iOS reference (at `034ccf35`):** `Packages/EventsFeature/Sources/EventsFeature/EventsViewModel.swift`, `EventsModels.swift`; `Packages/FarmStorage/Sources/FarmStorage/ProgressScope.swift` (`FarmProgressColumn.villagerEventIds`); tests `Packages/EventsFeature/Tests/EventsFeatureTests/EventsFeatureTests.swift`, `HeartEventGatingTests.swift`, `EventsDisplayOptionsTests.swift`

## Scope

- Storage: domain `villagerEventIds` (constant `TrackerDomains.VILLAGER_EVENT_IDS`), entity id = the event id as a decimal string (`"133"`), completion flag. Add it to `ProgressScope`'s table as per-player (iOS: `FarmProgressColumn.villagerEventIds` is `.perPlayer`, and this is the exact domain iOS writes a non-host player's copy to).
- `…/villagers/HeartEventProgress.kt`: `isSeen(eventId)`, `setSeen`, `toggle` over `FarmStore` (a check-off).
- `…/villagers/HeartEventsModel.kt`: a port of `EventsViewModel`'s logic as a plain class fed by `Flow`s: rows for every villager with events (optionally one villager), `sort` (`inGame` = hearts, villager, id; `alphabetical` = villager, hearts, id; default A–Z), `showOnlyIncomplete`, `relevantNow` (default on), `isShown` (G2: a `spouseOnly` event only for the spouse or once seen), `isRelevantNow` (G3: Leo needs Ginger Island; hearts above a stored value are not relevant; nothing stored = relevant), `lockReason` ("Needs spouse or roommate", "Needs Ginger Island"), `canTick`, `heartsLine` for one villager, the empty-state choice through the existing `ListEmptyState.resolve` (`ui/design/StardewList.kt`), not a second port.
- JVM tests porting the iOS events tests named above, case by case.

## Out of scope

- Screens (ASV-173). Migrating old-app event ticks: the old app (Room v4) stores no heart events (ASV-008 map has no events domain), so D10 has nothing to carry.
- Global search provider for events (Sprint 2 search; follow-up).

## Acceptance criteria

- [x] `HeartEventProgressTest` (Room in-memory): ticking event 133 writes `domain=villagerEventIds, entityId=133, completed=true` with the viewing player's `playerId`; unticking clears it.
- [x] `HeartEventsModelTest`: the model halves of `HeartEventGatingTests` and the sort/filter cases of `EventsFeatureTests` ported (iOS test names cited; the cases that drive a screen or the saved list choices are listed by name in the test header as ported by ASV-173), including: Abigail's 14-heart event hidden until she is spouse; Leo's events locked without Ginger Island; a villager with hearts 4 hides 6-heart events under Relevant now; a seen event always stays and can always be unticked.
- [x] Event facts checked against the bundled JSON: the test asserts the count of events and of `spouseOnly` events per villager for 3 villagers, values taken from `Villagers.json`.
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Heart events seen are stored in the tracker table under domain `villagerEventIds`, for the host too. | Android has no `SDFarm` column for it; iOS already uses this exact domain and entity form for every non-host player, so a later iOS-format import/export maps 1:1. (Orchestrator, planning.) |
| The sort is a plain `sortInGame: MutableStateFlow<Boolean>` (true = iOS `.inGame` "Hearts", false = `.alphabetical`, default false), not a new public enum. | ASV-164's `ListSort` (PR #66) was not on `origin/master` when this ticket ran; the dispatch said to use a plain parameter rather than duplicate a public type. Swapping to `ListSort` is a follow-up once #66 merges. (Implementer.) |
| The model is `HeartEventsModel` (Flows in, `state: Flow<HeartEventsState>` out); the gates (`isShown`, `isRelevantNow`, `lockReason`, `canTick`, `heartsLine`, `emptyState`, `current`) are functions of the `HeartEventsState` snapshot. | iOS's gates read the last `reload()` snapshot; a snapshot data class keeps that rule and lets ASV-173 call the gates from a composable without suspending. (Implementer.) |
| `HeartEventsModel.forFarm` builds stored hearts by combining `FriendshipProgress.storedHearts(id)` for each villager with events, and Ginger Island from the farm's `FarmContext`. | Reuses ASV-161's clamping rule instead of re-deriving it; ASV-161's file is not claimed by this ticket, so no all-hearts Flow was added there. (Implementer.) |
| Lock and hearts-line strings live as constants in `HeartEventsModel` (`PARTNER_LOCK`, `ISLAND_LOCK`, `HEARTS_NOT_SET`, `heartsOf`), English only. | Same English as iOS's `Localizable.xcstrings`; translations are D9 (Sprint 9) and the screens (ASV-173) own resources. (Implementer.) |
| `HeartEventProgress.toggle` reads then writes under a process-wide `Mutex`. | Same pattern as ASV-161's `logGift`: iOS toggles on the main actor, so a read-then-write never interleaves. (Implementer.) |
| iOS `testReadingTheListDoesNotHitTheStore` and `testSettingTheSameSortDoesNotRereadTheStore` are recorded as not applicable, not ported. | They guard iOS's per-read store hits (SVG-101); here the store is observed once as a Flow and every state is a snapshot. (Implementer.) |

## Close-out

- `farm/ProgressScope.kt`: `TrackerDomains.VILLAGER_EVENT_IDS = "villagerEventIds"`, classified `PER_PLAYER` (iOS `FarmProgressColumn.villagerEventIds`).
- `villagers/HeartEventProgress.kt` (new): `seenIds()` / `isSeen(eventId)` Flows, `setSeen`, `toggle` over `FarmStore` (completion flag, entity id = decimal event id, per player). This is the API ASV-125 reads `eventSeen` from.
- `villagers/HeartEventsModel.kt` (new): port of iOS `EventsViewModel` + `Event` / `Villager` (`HeartEventRow`, `EventVillager`, `HeartEventsState`): rows for every villager with events or one villager, sort (in-game / A–Z), `showOnlyIncomplete`, `relevantNow` (default on), gates G2/G3 (`isShown`, `isRelevantNow`, `lockReason`, `canTick`), `heartsLine`, `emptyState` through the existing `ListEmptyState.resolve`, `toggle` that refuses a locked event, and `forFarm(guideData, store, farmId, playerId, villagerName)`.
- Tests: `HeartEventProgressTest` (7, Room in-memory: host and farmhand rows, untick deletes, toggle, farm isolation, `forFarm` wiring incl. Ginger Island), `HeartEventsModelTest` (23: 11 `HeartEventGatingTests` + 3 model halves, 3 `EventsFeatureTests` + 2 model halves, 3 `EventsDisplayOptionsTests` + 1 model half, an extra empty-state case, and the `Villagers.json` counts for Abigail 7/1, Krobus 1/1, Leo 4/0, Shane 10/1). The header lists by name every iOS case left to ASV-173.
- Follow-ups: switch `sortInGame` to ASV-164's `ListSort` once PR #66 merges; heart events in global search (already deferred to Sprint 2 / ASV-173).
