# ASV-167: Add the Villagers tab's navigation graph

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-165, S2 ASV-131 |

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

- [ ] `VillagersNavGraphTest` (Robolectric): the five rows open routes whose screen names the row's feature; back returns; `villager/{name}` with a name containing a space or apostrophe round-trips (test with `Mr. Qi` style input).
- [ ] `villager/Abigail` and `villager/Abigail/schedule` opened from the Today and Explore tabs push on that tab, each registered exactly once per graph (test asserts one destination per route) (Coming soon until ASV-169), and `item/{id}` still resolves on every tab.
- [ ] Existing `ShellHubsTest`, `ShellActivityTest` and shell goldens unchanged and green.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| One Villagers nav graph file that every Sprint 3 screen ticket edits, rather than each ticket editing `ui/shell/`. | Keeps `ui/shell` (a single-writer hotspot shared with Sprint 2) to one Sprint 3 edit; Sprint 3 screen tickets are serialized on this file instead (LANES.md). |

## Close-out

