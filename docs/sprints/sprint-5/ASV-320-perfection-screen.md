# ASV-320: Build the Perfection screen and its screen group

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | ASV-300, ASV-353 (and so ASV-318) |

**Parity row:** `docs/parity/MATRIX.md` → Perfection calculator
**iOS reference (at `034ccf35`):** `Packages/PerfectionFeature/Sources/PerfectionFeature/PerfectionViewController.swift:36-58` (title "Perfection"; four sections), 90-117 (recompute on every appear), 127-130 and 260 (row "c / t · p%" or "Unavailable", caption "W% of Perfection"), 136-188 (taps: Stardrops → list, Produce Shipped → list, other categories → the host's routes; next best step opens what it names), 216-239 (headers "Overall (tracked categories)", "Next best step", "Perfection Categories", "Other Checklists (not part of Perfection)" and the footers), 266-273 and 412-416 (a row with no route has no arrow and no highlight), 418-440 (overall card: "N%" or "Unavailable", "X of 11 categories tracked in this app"); `AppShellCoordinator.swift:1127, 1174-1193` (routes: Monster Slayer → Monsters, Great Friends → Villagers `makeVillagersScreen(on:)` at 1186, Farmer Level → Skills, Cooking / Crafting / Fishing → their screens; Obelisks, Gold Clock → Buildings; Walnuts → Ginger Island); tests `PerfectionScreenTests.swift` (11 rows in data order; Unavailable; next step card; rows open their routes; no-route rows have no arrow; reading writes nothing).

## Scope

- `ui/perfection/PerfectionRoutes.kt` (ASV-300's): **creates the Perfection screen group**: a nested graph `tab/Checklists/perfection/group` whose entry holds `PerfectionSourceHolder` (a `ViewModel` whose `viewModelScope` is the one `PerfectionSource`'s scope, ASV-318), remembered once per screen through `rememberPerfectionSource` (as `rememberQuestsSource`, A14). `perfection` renders the screen inside it; `perfection/stardrops` and `perfection/shipping` stay ASV-300's placeholders, moved inside the group so ASV-321 only swaps their content. Adds `perfection/villagers` (below).
- `ui/perfection/PerfectionScreen.kt`: Compose port of the four sections over the group's source, using `StardewPlank`, `StardewRow`, `StardewFactCard`; overall card; next-step row (hidden when null); 11 category rows; Other Checklists rows (no action). Taps push on the Checklists tab: Stardrops → `perfection/stardrops`, Produce Shipped → `perfection/shipping`, Monster Slayer → `tab/Checklists/monsters`, Farmer Level → `tab/Checklists/skills`, Cooking / Crafting / Fishing → their Checklists rows, Great Friends → `perfection/villagers`, a route this ticket registers that draws S3's Villagers grid screen on the Checklists stack (iOS pushes on the opener's stack), building its `VillagersDependencies` as the Villagers tab does, with no edit to `ui/villagers/**`; its villager taps use the every-tab `villager/{name}` route (A11). Obelisks, Golden Clock, Golden Walnuts have no route yet (no arrow; iOS's no-route form). Recomputes on resume and farm change; writes nothing.

## Out of scope

- The two lists' content (ASV-321). Wide-screen columns (S9). Buildings / Island routes (S6 / S7).

## Acceptance criteria

- [x] `PerfectionScreenTest` (`RoomTestDb`): 11 rows in table order; Obelisks, Golden Clock, Golden Walnuts read "Unavailable" with no click action; "8 of 11 categories tracked in this app"; Farming level 10 (ASV-305 store) makes Farmer Level "5 / 25"; each routed row pushes its route (`currentRoute()`); the next-step row opens what it names; opening the screen writes no row; a recomposition after the group's entry is popped never reads that entry again (as ASV-259's `aPageRedrawn_afterItsGroupEntryIsDestroyed_neverReadsThatEntryAgain`).
- [x] Goldens `perfection_{light,dark}` (fresh farm), `perfection_progress_light` (a few categories ticked).
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| The group's nested graph is `tab/Checklists/perfectionGroup` (a sibling of `perfection`), not the Scope's `perfection/group`. | Same form as `monstersGroup` / `skillsGroup` / `fishPondsGroup` (ASV-303, ASV-307 decisions); no `perfection/…` route or `{id}` pattern can ever match the group route. The ticket's intent (one nested graph whose entry holds the holder) is unchanged. |
| `PerfectionSourceHolder` + `rememberPerfectionSource` live in `PerfectionRoutes.kt` as `MonstersSourceHolder` does; the holder itself is remembered once per screen (A14). The `stardrops`, `shipping` and `villagers` routes are inside the group, so ASV-321's lists read this same holder. | Review note: one holder per screen group, ASV-321's adapter reads from it. |
| Recompute on resume = the source's live flows (summary, next step) re-emit on any write and follow the current farm; no explicit resume hook. | iOS reloads on `viewWillAppear` because it has no observation; a live flow shows the same figures on Back, after a farm switch, and while open (hearts re-emit test). |
| Next best step's taps follow iOS `destination(for suggestion:)`: a stardrop opens the Stardrops list; a shipped item or fish the item graph holds opens the item detail on the Checklists tab (`openItem`); otherwise its category's route; Golden Walnuts / Obelisks / Gold Clock steps have no route yet, so no arrow and no tap. | iOS `PerfectionViewController.swift:150-164`. |
| Routing rule: every route this screen pushes is a Checklists-tab route, and the screen itself is Checklists-only (no every-tab page), so no every-tab page pushes a Checklists-only route. The villager tiles push the every-tab `villager/{name}` on the Checklists tab (A11). | Review note; PROCESS screen rules / backlog 9.1.1. |
| `perfection/villagers` builds a `VillagersDependencies` from the `ChecklistsDependencies` parts the Villagers tab uses (same store, tables, list options, sprites, item detail bound to Checklists); no edit to `ui/villagers/**`. | Scope. |
| Row form: `StardewRow` with the caption as subtitle and "c / t · p%" / "Unavailable" as the trailing figure, arrow only with a route; the overall card is a `StardewFactCard` ("Perfection", "N%"/"Unavailable", tracked caption); iOS's per-row progress bar is not drawn (no shared progress-bar component yet). | Scope names these three components; the figures and captions are iOS's verbatim. Progress bars are polish (alpha rule). |
| Community Center count: left as the calculator reads it (the farm's own set, remixed or standard), isolated in `PerfectionCalculator`; the screen only displays it. | Review note: open question for the close-out jury; iOS reads the standard set only (`SDCommunityCenterService.swift:24-28`). |
| Optional `PerfectionCalculatorTest:260-284` dish-comment fix not taken; the hearts re-emit test was added (`heartsSetWhileOpen_recountGreatFriends`). | The calculator test is ASV-318's file, outside this ticket's Files line; the hearts test fits this ticket's screen test. |

## Close-out

Files: `app/src/main/java/com/pickledgames/stardewvalleyguide/ui/perfection/PerfectionScreen.kt` (new), `…/ui/perfection/PerfectionRoutes.kt` (group, holder, `perfection/villagers`); tests `app/src/test/java/com/pickledgames/stardewvalleyguide/ui/perfection/{PerfectionScreenTest,PerfectionScreenshotTest}.kt` (10 + 3 tests), goldens `perfection_light.png`, `perfection_dark.png`, `perfection_progress_light.png`.

- `PerfectionScreenTest` (`RoomTestDb`): 11 rows in table order (by drawn position); Obelisks, Golden Clock, Golden Walnuts end "Unavailable" with no click action; overall "8 of 11 categories tracked in this app"; Farming 10 → Farmer Level "5 / 25 · 20%"; the 8 routed rows each push their route (`currentRoute()`), then Back; Great Friends' grid tile pushes `tab/Checklists/villager/Abigail`; a fresh farm's next step "Befriend another villager (+0.32%)" opens `perfection/villagers`; next-step destination rules (stardrop / item held / item not held / fish / no route); opening the screen writes no row (`allRows` 0 before and after); `aPageRedrawn_afterItsGroupEntryIsDestroyed_neverReadsThatEntryAgain` (one store read, then a heart write redraws); hearts re-emit.
- Goldens: fresh farm light and dark; progress light (Farming 10, two friends at 10 hearts, Parsnip shipped, one dish).
- Validate: see the PR body for the result lines.
