# ASV-162: Store heart events seen and port the iOS event gating

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-161 |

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

- [ ] `HeartEventProgressTest` (Room in-memory): ticking event 133 writes `domain=villagerEventIds, entityId=133, completed=true` with the viewing player's `playerId`; unticking clears it.
- [ ] `HeartEventsModelTest`: the model halves of `HeartEventGatingTests` and the sort/filter cases of `EventsFeatureTests` ported (iOS test names cited; the cases that drive a screen or the saved list choices are listed by name in the test header as ported by ASV-173), including: Abigail's 14-heart event hidden until she is spouse; Leo's events locked without Ginger Island; a villager with hearts 4 hides 6-heart events under Relevant now; a seen event always stays and can always be unticked.
- [ ] Event facts checked against the bundled JSON: the test asserts the count of events and of `spouseOnly` events per villager for 3 villagers, values taken from `Villagers.json`.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Heart events seen are stored in the tracker table under domain `villagerEventIds`, for the host too. | Android has no `SDFarm` column for it; iOS already uses this exact domain and entity form for every non-host player, so a later iOS-format import/export maps 1:1. (Orchestrator, planning.) |

## Close-out

