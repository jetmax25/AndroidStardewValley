# ASV-143: Put global search on every hub and open each result

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-128, ASV-131, ASV-140, ASV-141, ASV-142 |

**Lane order (not a dependency):** runs after ASV-136 only because both edit `ui/shell/StardewShell.kt` and the shell goldens (LANES.md lane S). If ASV-136 is still waiting on S3, this ticket may go first and ASV-136 rebases on it.

**Parity row:** `docs/parity/MATRIX.md` → Global search
**iOS reference (at `034ccf35`):** `AppShellCoordinator.swift:281-293` (`makeHubTab`: every hub has its own search on its own stack), `:2080-2131` (providers gathered, `onActiveChanged` → hub "Cancel"), `:2133-2240` (`openSearchResult`: an entity with an item id opens the item detail; each other kind its screen, falling back to its list); `Patterns/Hub/StardewHubViewController.swift:73-95` (`installSearch`, `showCancelSearch` "Cancel").

## Scope

- **S2 shell edit 3 of 3:** `ui/shell/StardewShell.kt`: each hub's `search` slot gets `GlobalSearchField` with its own `SearchViewModel` (all providers from ASV-139/140/141, in `search/providers/SearchProviders.kt`); while the field has focus, the results (ASV-142) replace the hub list and a "Cancel" text button shows at the bar's trailing edge; tapping a result pushes on that tab: item id → `item/{id}` (ASV-131); a villager → `villager/{name}` (ASV-131); otherwise the named Coming soon for the kind's hub row ( bundle → "Community Center", museum without item → "Museum", monster → "Monsters", festival → "Calendar", machine → "Machines", animal → "Animals", crafting → "Crafting", upgrade → "Buildings", quest → "Quests", secretNote → "Secret Notes", skill → "Skills", shop → "Shops", achievement → "Achievements", heartEvent → "Heart Events"), each later replaced by its sprint.
- Hubs draw the backdrop (ASV-128) behind the list.
- `search/providers/SearchProviders.kt`: the registration list in iOS order.
- Re-record the four hub goldens `shell_{explore,farm,checklists,villagers}_{light,dark}.png`.

Files: `ui/shell/StardewShell.kt`, `ui/search/SearchRouting.kt` (kind → destination), `search/providers/SearchProviders.kt`, `app/src/testDebug/.../ui/shell/{ShellActivityTest,ShellScreenshotTest}.kt`, goldens `shell_{explore,farm,checklists,villagers}_{light,dark}.png`, and `ui/design/StardewHub.kt` if the Cancel button or the results swap needs a hub slot (U-lane file: claim it, see LANES.md). Does not edit `ShellHubs.kt`.

## Out of scope

- Today has no search (iOS: hubs only). Tablet split routing (S9).

## Acceptance criteria

- [ ] `ShellActivityTest`: on Explore, typing "pufferfsh" lists Pufferfish first; tapping it opens `item/(O)128` on Explore, back returns to the results; "Cancel" clears focus and shows the hub; on Villagers, "abig" → Abigail opens `villager/Abigail`; a search on Farm and one on Checklists keep separate queries.
- [ ] `SearchRoutingTest`: every `SearchKind` maps to a destination (a new kind fails the test).
- [ ] `shell_{explore,farm,checklists,villagers}_{light,dark}` re-recorded with the search slot and backdrop; `shell_today_*` unchanged.
- [ ] Validate command green; CI green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out

(Implementer fills.)
