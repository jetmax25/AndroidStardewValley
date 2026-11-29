# ASV-167: Add the Villagers tab's navigation graph

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-165 |

**Parity row:** `docs/parity/MATRIX.md` → Villagers (S3) rows (routing seam for all of them)
**iOS reference (at `034ccf35`):** `Packages/AppShell/Sources/AppShell/AppShellCoordinator.swift` (Villagers hub rows 207–214; `villagerDeps`, `pushSchedule`, `showEvents`, `showChildren`, ~2566–2660)

**Hotspot:** edits `ui/shell/StardewShell.kt` (and `ShellEnvironment.kt` if Sprint 2 ASV-131 has added it). Sprint 2 edits the shell in ASV-131, 136, 143; never two shell PRs open at once: before dispatch the orchestrator checks `gh pr list` and starts this only when no Sprint 2 shell PR is open (whichever opens second rebases on the first).

## Scope

- `…/ui/villagers/VillagersNavGraph.kt`: the Villagers tab's routes in one place: the five hub rows (`villagers`, `gifts`, `birthdays`, `events`, `friendship`) plus `villager/{name}`, `villager/{name}/schedule`, `villager/{name}/events`, `children`, `event/{id}`, `friendship/{name}`. Every route renders the shell's existing "Coming soon" screen until its ticket replaces it; route builders encode names safely.
- `ui/shell/StardewShell.kt` / `ShellHubs.kt`: the Villagers tab's hub rows navigate into `VillagersNavGraph` instead of the generic `comingSoonRoute(row)`. Other tabs unchanged. This is the only Sprint 3 edit to `ui/shell/`; later Sprint 3 tickets edit only `VillagersNavGraph.kt`.
- A `VillagersDependencies` holder (FarmStore, GuideData, ASV-165's `ListDisplayOptionsStore`, sprite lookup, `openItem` = Sprint 2 ASV-131's shell `openItem(id)` if merged, else a no-op hook, and a nullable `showOnMap` hook, null until Sprint 7's Map, as iOS's `showOnMap` returns nil) passed from the shell.
- Sprint 2 ASV-131's named Coming soon routes that point at Villagers destinations (Today's villager rows, item detail "Loved by", search villager results), if merged: repoint them at the real `villager/{name}` route.
- Tests: each hub row opens its route; back returns to the hub; deep route `villager/Abigail` resolves.

## Out of scope

- Any real screen.

## Acceptance criteria

- [ ] `VillagersNavGraphTest` (Robolectric): the five rows open routes whose screen names the row's feature; back returns; `villager/{name}` with a name containing a space or apostrophe round-trips (test with `Mr. Qi` style input).
- [ ] Existing `ShellHubsTest`, `ShellActivityTest` and shell goldens unchanged and green.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| One Villagers nav graph file that every Sprint 3 screen ticket edits, rather than each ticket editing `ui/shell/`. | Keeps `ui/shell` (a single-writer hotspot shared with Sprint 2) to one Sprint 3 edit; Sprint 3 screen tickets are serialized on this file instead (LANES.md). |

## Close-out

