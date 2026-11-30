# ASV-167: Add the Villagers tab's navigation graph

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | ASV-165, S2 ASV-131 |

**Parity row:** `docs/parity/MATRIX.md` → Villagers (S3) rows (routing seam for all of them)
**iOS reference (at `034ccf35`):** `Packages/AppShell/Sources/AppShell/AppShellCoordinator.swift` (Villagers hub rows 207–214; `villagerDeps`, `pushSchedule`, `showEvents`, `showChildren`, ~2566–2660)

**Hotspot:** edits `ui/shell/StardewShell.kt` (and `ShellEnvironment.kt`). Order (LANES "Files both sprints edit"): after Sprint 2 ASV-131; then one at a time with S2-136 and S2-143 in claim order: at dispatch the orchestrator claims the files in `file-claims.md` (PROCESS "Parallelism") and waits if another sprint's ticket holds them.

## Scope

- `…/ui/villagers/VillagersNavGraph.kt`: the Villagers tab's routes in one place: the five hub rows (`villagers`, `gifts`, `birthdays`, `events`, `friendship`) plus `friendship/{name}`, rendered in the Villagers tab's graph. Every route renders the shell's existing "Coming soon" screen until its ticket replaces it; route builders encode names safely.
- `villagerDestinations(builder, deps)`: one function that registers the villager pages on **every** tab's graph, because Sprint 2 links (Today rows, item detail "Loved by", search results) open villagers from any tab: `villager/{name}` and `villager/{name}/schedule` (replacing **both** Coming soon destinations Sprint 2 ASV-131 put there, same route strings: `{name}` = the `Villagers.json` row name, URL-encoded; each route is registered once per tab, never twice), `villager/{name}/events`, `event/{id}`, `children`. `StardewShell.kt` calls it for each tab and keeps ASV-131's `item/{id}` route on every tab.
- `ui/shell/StardewShell.kt` / `ShellHubs.kt`: the Villagers tab's hub rows navigate into `VillagersNavGraph` instead of the generic `comingSoonRoute(row)`. Other tabs unchanged. This is the only Sprint 3 edit to `ui/shell/`; later Sprint 3 tickets edit only `VillagersNavGraph.kt`.
- A `VillagersDependencies` holder (FarmStore, GuideData, ASV-165's `ListDisplayOptionsStore`, sprite lookup, `openItem` = Sprint 2 ASV-131's shell `openItem(id)`, the `GuideData` singleton binding ASV-131 adds, and a nullable `showOnMap` hook, null until Sprint 7's Map, as iOS's `showOnMap` returns nil) passed from the shell.
- Tests: each hub row opens its route; back returns to the hub; deep route `villager/Abigail` resolves.

## Out of scope

- Any real screen.

## Acceptance criteria

- [x] `VillagersNavGraphTest` (Robolectric): the five rows open routes whose screen names the row's feature; back returns; `villager/{name}` with a name containing a space or apostrophe round-trips (test with `Mr. Qi` style input).
- [x] `villager/Abigail` and `villager/Abigail/schedule` opened from the Today and Explore tabs push on that tab, each registered exactly once per graph (test asserts one destination per route) (Coming soon until ASV-169), and `item/{id}` still resolves on every tab.
- [x] Existing `ShellHubsTest`, `ShellActivityTest` and shell goldens unchanged and green.
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| One Villagers nav graph file that every Sprint 3 screen ticket edits, rather than each ticket editing `ui/shell/`. | Keeps `ui/shell` (a single-writer hotspot shared with Sprint 2) to one Sprint 3 edit; Sprint 3 screen tickets are serialized on this file instead (LANES.md). |
| Route shape corrected (orchestrator's dispatch note): every route carries Sprint 2 ASV-131's tab prefix, `tab/<key>/villager/{name}`, `…/villager/{name}/schedule`, `…/villager/{name}/events`, `tab/<key>/event/{id}`, `tab/<key>/children`; the Villagers tab's own routes are `tab/Villagers/villagers`, `…/gifts`, `…/birthdays`, `…/events`, `…/friendship` and `…/friendship/{name}`. Builders live in `ShellRoutes` (tab-prefixed, `Uri.encode`d arguments) with `internal` patterns; nothing writes a bare `villager/{name}`. | ASV-131 already ships tab-prefixed routes and every Sprint 2 link builds them with `ShellRoutes`; a bare route would not resolve on a tab graph. The ticket's bare wording predates ASV-131's merge. |
| `villagerDestinations(tab, navigator, deps)` replaces ASV-131's two villager placeholders by moving them out of `sharedTabDestinations` (which keeps `item/{id}` and the named Coming soon) instead of registering them a second time. | Navigation keeps only the first destination registered for a route, so a second registration would silently never show; each route is now registered once per tab graph. |
| "One destination per route" is tested as "the screen shown for the villager and schedule routes, opened from Today and Explore, is the one `villagerDestinations` renders" (route pattern, tab graph and Coming soon naming Abigail), not by counting destinations. | Navigation stores one destination per route, so a count can never fail (dispatch note). |
| `openVillagerEvents`, `openEvent`, `openChildren` and `openFriendship` added to `ShellNavigator` now. | This is the only Sprint 3 edit to `ui/shell/`; ASV-169/170/173/176 need them and may not edit the shell. `openFriendship(name)` always pushes on the Villagers tab, the only graph holding `friendship/{name}` (opened from the Friendship hub row only). |
| `deps` is a composable provider (`VillagersDependenciesProvider`), invoked inside a destination, rather than a value built at the shell's root. | The hub screenshot test draws `StardewShell` without a `ShellEnvironment`; reading it at the root would crash there. Only an opened villager screen reads the environment. |
| `ListDisplayOptionsStore` comes from `ListDisplayOptionsStore.create(applicationContext)` inside `rememberVillagersDependencies`, not from `ShellEnvironment`; `ShellEnvironment.kt` is unchanged. | Adding it to `ShellEnvironment` would force edits to `ShellActivity.kt` and `ItemDetailScreenTest.kt`, neither claimed; every store instance reads the same preferences file and `observe` listens on it, so instances agree. |
| `showOnMap` is `((villagerName: String) -> Unit)?`, null. | Sprint 7's Map decides its final shape; the screens draw the row only when non-null (ASV-169). |
| No new Roborazzi golden. | The ticket adds no screen (Out of scope); every route renders the existing `ComingSoonScreen`, whose look the `shell_*` goldens already pin, and those must stay unchanged. |

## Close-out

- Files: new `ui/villagers/VillagersNavGraph.kt` (`VillagersDependencies`, `rememberVillagersDependencies`, `VillagersHubRoute`, `villagersHubRowRoute`, `villagersTabDestinations`, `villagerDestinations`); `ui/shell/StardewShell.kt` (villager placeholders moved out of `sharedTabDestinations`; new `ShellRoutes` builders and patterns; `ShellNavigator.openVillagerEvents/openEvent/openChildren/openFriendship`; each tab graph calls `villagerDestinations`, the Villagers graph also `villagersTabDestinations`); `ui/shell/ShellHubs.kt` (`ShellTab.hubRowRoute`). `ShellEnvironment.kt`, `ShellActivityTest.kt` and every golden unchanged.
- Tests added: `app/src/test/.../ui/villagers/VillagersNavGraphTest.kt`, 5 tests, 0 failures: the five hub rows open `tab/Villagers/{villagers,gifts,birthdays,events,friendship}` showing Coming soon naming the row, back returns to the hub; `Mr. Qi` and `Qi's Friend` round-trip through `villager/{name}` and `friendship/{name}`; `villager/Abigail`, its schedule and events, `event/2` and `children` from Today and Explore push on that tab with Coming soon naming Abigail, and back walks the same tab; `item/(O)24` resolves on all five tabs; `rememberVillagersDependencies` hands the shell's `FarmStore`/`GuideData`, `SpriteResolver`, an `openItem` bound to the opener's tab and `showOnMap == null`.
- Existing suites green: `ShellHubsTest` 10/10, `ShellActivityTest` 9/9 (unchanged), `ShellScreenshotTest` 10/10 against unchanged `shell_*` goldens, `ItemDetailScreenTest` 7/7.
- Validate command: `BUILD SUCCESSFUL in 2m 13s`, `Reference data ok.`, `missing 0`, `guidedata check ok: 79 files match MANIFEST.json`, `v4 id map and seed databases up to date`, exit 0.
- Left: nothing in scope. No screenshot added (no new screen; see decisions).

