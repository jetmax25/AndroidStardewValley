# ASV-200: Add the Checklists tab's navigation graph and route its hub rows, item domains and search results

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | — (S2 ASV-131, ASV-143 and S3 ASV-167 are merged) |

**Parity row:** `docs/parity/MATRIX.md` → Checklists (S4–S5) rows (routing seam for all of them)
**iOS reference (at `034ccf35`):** `Packages/AppShell/Sources/AppShell/AppShellCoordinator.swift`: Checklists hub rows `217-242`; `makeCommunityCenterScreen` `~1228-1233`, `communityCenterDeps` `1241-1262`, `cookingDeps` `1094-1106`, Fishing `1108`, Museum `1112-1125`; `openSearchResult` `.bundle` / `.museum` `2137-2160`; `makeBundleScreen` `2236-2244`; `makeMuseumRecordScreen` `2246-2254`; `domainDetail(for:on:)` `2380-2400`; `fishingDeps` `2524-2540`.

**Hotspot:** the **only** Sprint 4 (part A) ticket that edits `ui/shell/StardewShell.kt`, `ui/shell/ShellHubs.kt` and `ui/search/SearchRouting.kt`. Claim them in `file-claims.md` at dispatch (PROCESS "Parallelism"). Part B's Checklists tickets (ASV-240+) need no shell edit after this one: they edit `ui/checklists/ChecklistsNavGraph.kt` only (LANES "Shared with part B").

## Scope

Same pattern as S3 ASV-167 (`ui/villagers/VillagersNavGraph.kt`). Paths shorten `app/src/main/java/com/pickledgames/stardewvalleyguide/` to `…/`.

- `…/ui/checklists/ChecklistsNavGraph.kt` (new):
  - `ChecklistsDependencies` (`FarmStore`, `GuideData`, `ListDisplayOptionsStore`, `sprite: (iosName) -> Int`, `openItem(id)` bound to the opener's tab, `push(route)`), built by `rememberChecklistsDependencies(tab, navigator)` inside a destination, as `rememberVillagersDependencies`.
  - `checklistsHubRowRoute(row)`: every one of the 14 Checklists rows (`ShellHubs.checklists`, iOS order) gets a route `tab/Checklists/<slug>`; `checklistsTabDestinations(...)` registers them. The four rows of this plan call their feature's route function (below); the other ten render `ComingSoonScreen(row.title)` until part B binds them.
  - `checklistDestinations(tab, ...)`, called for **every** tab: the four features' detail routes (below), each registered once per graph.
  - `ChecklistsRoutes.domainRoute(tab, title, itemId)`: the item screen's "<Domain> details" button (iOS `domainDetail`, `2380-2400`): `Fishing` → `fish/{itemId}` (a `Fish.json` id equals its item id), `Cooking` → `dish/{itemId}` (a `Recipes.json` id equals its item id), `Museum` → `museum/{itemId}` (the museum detail resolves an item id to the first `Museum.json` row whose name maps to it, iOS `2397`); any other title → null (Coming soon, as today).
  - `ChecklistsRoutes.searchRoute(entity, tab)`: `BUNDLE` → `bundle/{title}` (iOS opens by name, `2150-2152`); `MUSEUM` with no item id → `museum/{rowId}` from the entity id `museum:<rowId>` (`2153-2154`); null for every other kind (part B fills its own kinds here).
- Feature route stubs (new; each later ticket edits only its own feature's file, so the four features can build in parallel): `…/ui/checklists/communitycenter/CommunityCenterRoutes.kt` (`tab/Checklists/communityCenter`, `tab/Checklists/communityCenter/shopping`, `tab/<key>/bundle/{name}`), `…/ui/checklists/museum/MuseumRoutes.kt` (`tab/Checklists/museum`, `tab/<key>/museum/{id}`), `…/ui/checklists/fishing/FishingRoutes.kt` (`tab/Checklists/fishing`, `tab/<key>/fish/{id}`), `…/ui/checklists/cooking/CookingRoutes.kt` (`tab/Checklists/cooking`, `tab/<key>/dish/{id}`). Each renders `ComingSoonScreen` naming its feature until its screen ticket lands. Arguments `Uri.encode`d.
- `…/ui/shell/ShellHubs.kt`: `ShellTab.hubRowRoute` sends Checklists rows to `checklistsHubRowRoute`.
- `…/ui/shell/StardewShell.kt`: the Checklists graph calls `checklistsTabDestinations`; every graph calls `checklistDestinations`; `sharedTabDestinations`' `onOpenDomain` tries `ChecklistsRoutes.domainRoute` first, else Coming soon; `ShellNavigator.push(route)` (one generic push, so no later ticket edits the shell).
- `…/ui/search/SearchRouting.kt`: a `SearchDestination.Route(route)` case; `destination` asks `ChecklistsRoutes.searchRoute` before the Coming soon fallback.

## Out of scope

- Any real screen (ASV-211…220). Part B's rows beyond Coming soon. The co-op player chip iOS wraps these screens in (`coopScoped`, S6). The iPad "beside" routing (`routeDetail`, S9).

- **Farm hub Fish Ponds row (orchestrator ruling):** also bind the Farm hub's "Fish Ponds" row in `ShellHubs.kt` to the `fishPonds` route that ASV-240 registers (one line; until ASV-261 merges it opens the named Coming soon "Fish Ponds"), because ASV-200 is the only S4 ticket allowed to edit `ShellHubs.kt`.

## Acceptance criteria

- [ ] `ChecklistsNavGraphTest` (Robolectric): each of the 14 Checklists hub rows opens a route whose screen is Coming soon naming that row; back returns to the hub.
- [ ] `bundle/Spring Crops Bundle`, `museum/lostbook:1`, `fish/(O)128`, `dish/(O)194` open from Today and Explore and push on that tab (Coming soon); names with spaces, apostrophes and parentheses round-trip (`Chef's Bundle`, `(O)128`).
- [ ] Item detail of Pufferfish `(O)128` → "Fishing details" opens `tab/<key>/fish/(O)128`; Fried Egg `(O)194` → `dish/(O)194`; an item whose domain is Crops still opens Coming soon (ids checked against `Fish.json`, `Recipes.json`, `Crops.json`).
- [ ] `SearchRoutingTest`: a `bundle:spring-crops-bundle` result routes to `bundle/Spring Crops Bundle`; `museum:lostbook:1` (no item id) to `museum/lostbook:1`; a monster result still to Coming soon "Monsters".
- [ ] `ShellHubsTest`, `ShellActivityTest`, `ShellScreenshotTest` and every `shell_*` golden unchanged and green.
- [ ] Validate command green (`docs/parity/PROCESS.md`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| One Checklists graph for all 14 rows, with a route file per feature. | Keeps the shell to one Sprint 4 edit (as ASV-167 did for Villagers) and lets the four features build in parallel without sharing a file. |
| `ShellNavigator.push(route)` rather than one method per destination. | Any further method would be another shell edit; route builders live in the feature files. |
| The museum detail route accepts a `Museum.json` row id or an item id. | The item screen's button knows only the item id; the two id forms never collide (`artifact:`/`mineral:`/`lostbook:` vs `(O)`). |

## Close-out

(Implementer fills.)
