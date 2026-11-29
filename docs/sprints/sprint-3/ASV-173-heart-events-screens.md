# ASV-173: Build Heart Events: the list and the event page

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-162, ASV-166, ASV-169, ASV-177, S2 ASV-127, S2 ASV-143 |

**Parity row:** `docs/parity/MATRIX.md` → Heart events
**iOS reference (at `034ccf35`):** `Packages/EventsFeature/Sources/EventsFeature/EventsListViewController.swift`, `EventDetailViewController.swift`, `EventsFeature.swift`; tests `EventsDisplayOptionsTests.swift`, `EventsFeatureTests.swift`

## Scope

- `…/ui/villagers/HeartEventsScreen.kt`: List pattern header ("Search by villager"; list id `events`; "Missing | All" and "Relevant now" as inline pill rows, Sort (A–Z | Hearts) in the sheet, as the iOS screen builds them), no plank; rows of a box, the villager's face and name, heart-number-heart. The box ticks in place; a locked row (a `lockReason` exists) draws no box, as iOS (`EventsListViewController.swift:187-188`); the row opens the event page, which shows the lock reason in place of **Mark Seen**. One-villager mode (route `villager/{name}/events`) adds the hearts line ("Hearts: 4 of 10" / "not set").
- `…/ui/villagers/HeartEventScreen.kt`: trigger, details, the choices with their friendship effect, and **Mark Seen** (or the lock reason in its place) at route `event/{id}`.
- `VillagersNavGraph.kt`: `events`, `villager/{name}/events` and `event/{id}` render these screens.
- `ui/search/SearchRouting.kt` (Sprint 2 ASV-143's; claim it at dispatch, after S2-143): `heartEvent` results open `event/{id}` instead of Coming soon (one line; iOS `openSearchResult` `.heartEvent`).

## Out of scope

- Search provider (Sprint 2 global search; BACKLOG).

## Acceptance criteria

- [ ] `HeartEventsScreenTest`: ticking a row writes `villagerEventIds`; Missing hides it; Abigail's 14-heart event is absent until she is spouse; with Relevant now off ("Show all"), Leo's rows have no box and his event page reads "Needs Ginger Island" (iOS `HeartEventGatingTests.swift:215-229`); the store choice for `events` survives recreating the screen.
- [ ] The screen halves of iOS `HeartEventGatingTests` and `EventsDisplayOptionsTests` that ASV-162 lists as not ported there are ported here (names cited).
- [ ] `HeartEventScreenTest`: an event with choices lists each option and its effect as in `Villagers.json` (one event checked by id).
- [ ] `SearchRoutingTest` still passes and maps `heartEvent` to `event/{id}`.
- [ ] Goldens: `heart_events_{light,dark}`, `heart_events_one_villager_light`, `heart_event_detail_{light,dark}`.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out

