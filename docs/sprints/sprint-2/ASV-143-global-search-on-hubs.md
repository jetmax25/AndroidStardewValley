# ASV-143: Put global search on every hub and open each result

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | ASV-128, ASV-131, ASV-140, ASV-141, ASV-142 |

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

- [x] `ShellActivityTest`: on Explore, typing "pufferfsh" lists Pufferfish first; tapping it opens `item/(O)128` on Explore, back returns to the results; "Cancel" clears focus and shows the hub; on Villagers, "abig" → Abigail opens `villager/Abigail`; a search on Farm and one on Checklists keep separate queries.
- [x] `SearchRoutingTest`: every `SearchKind` maps to a destination (a new kind fails the test).
- [x] `shell_{explore,farm,checklists,villagers}_{light,dark}` re-recorded with the search slot and backdrop; `shell_today_*` unchanged.
- [x] Validate command green; CI green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| The search is "up" from a tap on the field (a press, or focus in touch mode, as TalkBack's double tap) or the first typed character until Cancel or back; focus the system gives the field by itself outside touch mode (hardware keyboard) does not put it up. | Outside touch mode Compose focuses the first focusable on every hub, which would replace every hub with results unasked; iOS activates only on a tap. |
| The view model is made at the first activation (`viewModel(key = "search/<tab>")` in the hub's back stack entry) and prepared then; while up, `onFocused` also calls `prepare()`. | A hub never searched reads nothing, and the hub goldens need no `ShellEnvironment`; one entry per hub keeps Farm and Checklists separate. |
| Query and "up" are `rememberSaveable` in the hub entry, so back from a result returns to the results; a re-made model re-runs the saved query. | iOS's search stays up under a pushed result. |
| Cancel (and system back while up) clears focus, empties the query and shows the hub. | iOS `isActive = false` dismisses and empties the search bar; Android back is the platform's way out. |
| An item or recipe with no item id opens `item/<title>`; a heart event opens Coming soon "Heart Events" (not `event/{id}`). | iOS `openFindingDetail(GDItemID(entity.title))`; the ticket's mapping (the event route's id space is ASV-173's to bind). |
| `StardewHubScreen` gained `barTrailing` and `replacement` slots; the hub list keeps its scroll state while replaced. | The Cancel button and results swap need hub slots (ticket allows `StardewHub.kt`). |
| Results sprites reuse `rememberTodaySprite` (item `spriteKey` by id, else the title). | Same lookup as iOS `villagerAwareSprite` minus content packs (none on Android yet). |
| `ShellNavigator.currentRoute()` (`@VisibleForTesting`) lets tests assert the pushed route. | Villager assertions are on the route, robust to ASV-169 replacing the placeholder. |
| `ShellActivityTest` puts the window in touch mode (via `ViewRootImpl.ensureTouchMode`) for the Explore test. | Robolectric's injected touches never enter touch mode, so Compose re-focuses the field after Cancel; a phone is in touch mode. |
| Added `SearchProvidersTest` (registration order). | Covers `SearchProviders.kt`'s iOS order. |
| Carry-over (PR #91 review): `TodayRoute` sets `TodayNavigatorHolder` in a `DisposableEffect` that clears it on dispose; the bundle-row test waits for the item detail and asserts `tab/Today/item/…`; `ShellScreenshotTest` owns its `TodayViewModel` in a `ViewModelStore` cleared after use; `.gitignore` adds `replay_pid*.log`, `hs_err_pid*.log`. | Requested by the orchestrator. |

## Close-out

- Hubs draw the backdrop and the global search; results replace the list while up, Cancel at the bar's trailing edge; results route per `SearchRouting` on the searched tab.
- Tests: `ShellActivityTest` (4 new search tests + bundle-row fix), `SearchRoutingTest` (5), `SearchProvidersTest` (2).
- Goldens: 8 hub goldens re-recorded; `shell_today_*` unchanged.
- Validate command: `BUILD SUCCESSFUL`; python checks all ok.
- Follow-ups: `SearchViewModel(guideData)` secondary constructor still wires only the core provider (unused by the shell now); heart-event results could open `event/{id}` once ASV-173 confirms the id space.
