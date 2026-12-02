# ASV-173: Build Heart Events: the list and the event page

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | ASV-162, ASV-166, ASV-169, ASV-177, S2 ASV-127, S2 ASV-143 |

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

- [x] `HeartEventsScreenTest`: ticking a row writes `villagerEventIds`; Missing hides it; Abigail's 14-heart event is absent until she is spouse; with Relevant now off ("Show all"), Leo's rows have no box and his event page reads "Needs Ginger Island" (iOS `HeartEventGatingTests.swift:215-229`); the store choice for `events` survives recreating the screen.
- [x] The screen halves of iOS `HeartEventGatingTests` and `EventsDisplayOptionsTests` that ASV-162 lists as not ported there are ported here (names cited).
- [x] `HeartEventScreenTest`: an event with choices lists each option and its effect as in `Villagers.json` (one event checked by id).
- [x] `SearchRoutingTest` still passes and maps `heartEvent` to `event/{id}`.
- [x] Goldens: `heart_events_{light,dark}`, `heart_events_one_villager_light`, `heart_event_detail_{light,dark}`.
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Bars: "Heart Events" (whole list), "Abigail's Events" (one villager), "Abigail — 4♥" (event page), each over the farm line | iOS `makeEventsScreen`'s title, `EventsListViewController.title`, `EventDetailViewController.title`; the farm line as every Sprint 3 list (`installBarTitle`) |
| A search id that does not parse routes to `event/<raw entity id>`; the event page shows the whole Heart Events list for any id no villager lists | iOS falls back to `makeEventsScreen` for an id no villager lists. `SearchRouting` has no tables, so the page owns the "no such event" check; the list route `events` exists only on the Villagers tab, so pushing it from another tab is not possible, while `event/{id}` is on every tab |
| With no farm: the list shows its header and no rows; the event page shows the event without **Mark Seen** | Nowhere to store a tick; same rule as Cooking (ASV-219) |
| Mark Seen goes back through `LocalOnBackPressedDispatcherOwner` (the nav host's Back), not a new `ShellNavigator` method | iOS pops after the toggle; `StardewShell.kt` is not claimed. PR #122 (`rememberToggleThenGoBack`) is not merged, so `launchEdit` from `VillagerRelationshipCards.kt` runs the write |
| Removed `VillagersStrings.HEART_EVENTS` (the placeholder title) | No route uses it any more; `HeartEventsStrings.TITLE` holds the words |
| List goldens at xxxhdpi with a 0.00003 threshold for Abigail's one tied column; the whole-list farm has Abigail at 2 hearts so Relevant now leaves her one row | 64-tall faces are tie-free only at multiples of 64 px; Abigail (58 × 65) draws 171 × 192 there, one tie (column 85). Checked in `everySprite_isDrawnAtATieFreeSize` |
| Event-page goldens at xhdpi, threshold 0.00005 for the season icon's one tied row | Same header and justification as `VillagerDetailScreenshotTest` (Abigail 148 × 166 tie-free; Fall 64 × 43, one tie) |
| Not ported: `EventsDisplayOptionsTests.testAtTheLargestSizeEveryVillagerNameWrapsWholeInBothFonts` | It measures UIKit labels at AX5; the row is ASV-166's `StardewRow`, whose title wraps and never truncates |
| `EventsFeatureTests`' screen halves were ported too (title, empty villager, detail toggle, header, planks, no-choices) | Listed by ASV-162 for this ticket; cheap with the same fixture |

## Close-out

