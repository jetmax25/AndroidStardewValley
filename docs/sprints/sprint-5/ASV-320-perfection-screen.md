# ASV-320: Build the Perfection screen

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-300, ASV-318 |

**Parity row:** `docs/parity/MATRIX.md` → Perfection calculator
**iOS reference (at `034ccf35`):** `Packages/PerfectionFeature/Sources/PerfectionFeature/PerfectionViewController.swift:36-58` (title "Perfection"; four sections), 90-117 (recompute on every appear), 127-130 and 260 (row "c / t · p%" or "Unavailable", caption "W% of Perfection"), 136-188 (taps: Stardrops → list, Produce Shipped → list, other categories → the host's routes; next best step opens what it names), 216-239 (headers "Overall (tracked categories)", "Next best step", "Perfection Categories", "Other Checklists (not part of Perfection)" and the footers), 266-273 and 412-416 (a row with no route has no arrow and no highlight), 418-440 (overall card: "N%" or "Unavailable", "X of 11 categories tracked in this app"); `AppShellCoordinator.swift:1127, 1174-1193` (routes: Monster Slayer → Monsters, Great Friends → Villagers, Farmer Level → Skills, Cooking / Crafting / Fishing → their screens; Obelisks, Gold Clock → Buildings; Walnuts → Ginger Island); tests `PerfectionScreenTests.swift` (11 rows in data order; Unavailable; next step card; rows open their routes; no-route rows have no arrow; reading writes nothing).

## Scope

- `ui/perfection/PerfectionScreen.kt`: Compose port of the four sections over `PerfectionSource` (ASV-318), using `StardewPlank`, `StardewRow`, `StardewFactCard`; overall card; next-step row (hidden when null); 11 category rows; Other Checklists rows (no action). Taps push on the Checklists tab: Stardrops → `perfection/stardrops`, Produce Shipped → `perfection/shipping`, Monster Slayer → `tab/Checklists/monsters`, Farmer Level → `tab/Checklists/skills`, Cooking / Crafting / Fishing → their Checklists rows, Great Friends → `perfection/villagers`, a Checklists route this ticket registers in `PerfectionRoutes.kt` that draws S3's Villagers grid screen on the Checklists stack (iOS `makeVillagersScreen(on:)` pushes on the opener's stack, `AppShellCoordinator.swift:1186`), building its `VillagersDependencies` as the Villagers tab does, with no edit to `ui/villagers/**`; its villager taps use the every-tab `villager/{name}` route (A11); Obelisks, Golden Clock, Golden Walnuts have no route yet (no arrow; iOS's no-route form). Recomputes on resume and farm change; writes nothing.
- `ui/perfection/PerfectionRoutes.kt` (ASV-300's): `perfection` renders it; adds `perfection/villagers` (above).

## Out of scope

- The two lists (ASV-321, same route file, after this). Wide-screen columns (S9). Buildings / Island routes (S6 / S7).

## Acceptance criteria

- [ ] `PerfectionScreenTest` (`RoomTestDb`): 11 rows in table order; Obelisks, Golden Clock, Golden Walnuts read "Unavailable" with no click action; "8 of 11 categories tracked in this app"; Farming level 10 (ASV-305 store) makes Farmer Level "5 / 25"; each routed row pushes its route (`currentRoute()`); the next-step row opens what it names; opening the screen writes no row.
- [ ] Goldens `perfection_{light,dark}` (fresh farm), `perfection_progress_light` (a few categories ticked).
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| | |

## Close-out

(Implementer fills.) Files: `…/ui/perfection/PerfectionScreen.kt` (new), `…/ui/perfection/PerfectionRoutes.kt`; tests `test/…/ui/perfection/{PerfectionScreenTest,PerfectionScreenshotTest}.kt`, goldens. About 450 lines.
