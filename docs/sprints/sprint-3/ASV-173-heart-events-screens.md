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
| Mark Seen acts once per visit: a remembered `AtomicBoolean` plus a `RESUMED` lifecycle check, as `FishDetailScreen` (ASV-218 rule). Pinned by `HeartEventScreenTest.twoQuickTaps_storeOneRow_andLandOnTheOpener` (fails without the guard: the second tap undoes the write) | PR #134 review round 1, blocking: a second tap during the exit fade undid the write and popped past the opener. PR #122's `rememberToggleThenGoBack` is not merged |
| No hearts line for a villager the guide lists no events for | iOS draws no section, so no header, there (review round 1, non-blocking) |
| Not ported: `EventsDisplayOptionsTests.testAtTheLargestSizeEveryVillagerNameWrapsWholeInBothFonts` | It measures UIKit labels at AX5; the row is ASV-166's `StardewRow`, whose title wraps and never truncates |
| `EventsFeatureTests`' screen halves were ported too (title, empty villager, detail toggle, header, planks, no-choices) | Listed by ASV-162 for this ticket; cheap with the same fixture |

## Close-out

- `ui/villagers/HeartEventsScreen.kt` (new): `HeartEventsScreen(deps, onOpenEvent, villagerName)` over ASV-162's `HeartEventsModel.forFarm` and `HeartEventsList(...)`. It has the bar (farm line), then one `LazyColumn` (`StardewListScreen`). That holds the header "Search by villager", Sort & filter on list `events` (`ListDisplayOptionsMenu.saved`, `InGameSort.HEARTS`, A–Z unsaved, the `relevantNow` extra) and the pill rows "Missing | All" and "Relevant now | Show all", with the sort in `StardewFilterSheet`. Then the optional hearts line and `StardewRow(hearts = n)` rows. A locked row has no box. The box toggles through `launchEdit`, and the row opens `event/{id}`. The empty states come from iOS `emptyState`; a villager with no events gets "No heart events listed in the guide yet."
- `ui/villagers/HeartEventScreen.kt` (new): `HeartEventScreen(id, deps, onOpenEvent, onDone)` and `HeartEventPage(...)`. The page has the bar "Abigail — 4♥", the portrait header with "Fall 13", the Trigger and Description planks over centred rows, and the "Option | Friendship" plank over a `Value` row per choice. Then **Mark Seen** / **Mark Not Seen**, or the lock reason, disabled. An unknown id shows the whole list.
- `VillagersNavGraph.kt`: the `events` hub route, `villager/{name}/events` and `event/{id}` now show these screens.
- `ui/search/SearchRouting.kt`: `heartEvent` results go to `Route(ShellRoutes.event(tab, id))`, with the id parsed by `HeartEventsSearchProvider.eventId`. `comingSoonFeature(HEART_EVENT)` is null.
- Tests:
  - `HeartEventsScreenTest` (26): the ticket criteria, then the screen halves of `HeartEventGatingTests`, `EventsDisplayOptionsTests` and the list halves of `EventsFeatureTests`, each named after its iOS case. It also holds the shared fixture `HeartEventsTestRoom`, which does the teardown: the test owns Room's executor, waits for the art (catching only `ComposeTimeoutException`), disposes, drains Room, and closes in a `finally`.
  - `HeartEventScreenTest` (10): the choices of event 135 checked against `Villagers.json`, the B1 spouse button, Leo's island lock, the toggle following the store, Mark Seen writing and going back, the header, planks, no choices, the unknown-id fallback, and no farm.
  - `SearchRoutingTest` (7): a new heart-event row for parsed and unparsed ids.
  - `VillagersNavGraphTest` (8): a new Heart Events hub-row test, and the `villager/{name}/events` and `event/{id}` placeholder asserts replaced.
  - Screenshot tests: `HeartEventsScreenshotTest` (4) and `HeartEventScreenshotTest` (3), each with a tie check.
- Goldens:
  - `heart_events_{light,dark}.png`: 1568 × 4160, xxxhdpi, threshold 0.00003 for Abigail's one tied column.
  - `heart_events_one_villager_light.png`: Alex at 5 hearts, exact.
  - `heart_event_detail_{light,dark}.png`: 820 × 1800, xhdpi, threshold 0.00005 for the season icon's one tied row, as `VillagerDetailScreenshotTest`.
- Repeats: `--tests '*.ui.villagers.HeartEvent*' '*VillagersNavGraphTest' '*SearchRoutingTest' --rerun` ran 10 times in a row, 10 × (58 tests, 0 failures, 0 errors).
- Validate command, after merging `origin/master` (ASV-179 included): `BUILD SUCCESSFUL in 6m 19s` (1533 unit tests, 0 failed). Then "Reference data ok. 830 image names checked, 38 use the placeholder…", "missing 0", "guidedata check ok: 79 files match MANIFEST.json" and "v4 id map and seed databases up to date"; exit 0. The run before the merge failed only on `SearchKeystrokePerformanceTest.keystrokeToRowsOnScreen`, a timing test, under load; it passed alone.

- Review round 1 (PR #134): Mark Seen guarded once per visit; `markSeen_writesTheEventAndGoesBack_andMarkNotSeenUndoesIt` split into `markSeen_writesTheEvent_andGoesBack` and `markNotSeen_onASeenEvent_unticksIt_andGoesBack` (one action per page) plus the new `twoQuickTaps_storeOneRow_andLandOnTheOpener`; `aRow_isTheHeartsRow_withItsBox` renamed `aRow_readsNameAndHearts_withItsBoxStateAndAction` (the face is pinned by the goldens); the no-events villager asserts no hearts line. Evidence: see the PR thread.

## Follow-ups

- Move `launchEdit` to `ui/design/StardewEdits.kt` and use `rememberToggleThenGoBack` for Mark Seen once Sprint 4's PR #122 merges. That PR was still open here.
- The event page's "♥" in the bar comes from the fallback font, not Pixellari. iOS shows the same character in its system fallback.
- TalkBack: iOS exposes Mark Seen's toggle state ("Seen", on/off, via `exposeToggleState`). Android's `StardewButton` reads only its title.
- `docs/design-system/ANDROID.md`'s screenshot list does not name the `heart_event*` goldens. That file is not claimed by this ticket.

