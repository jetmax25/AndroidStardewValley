# ASV-240: Bind the part-B rows, detail routes, search kinds and Books details in the Checklists nav graph

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-200 |

**Parity row:** `docs/parity/MATRIX.md` → Crafting, Quests + special orders, Secret notes + lost books, Raccoon requests / books / fish ponds (routing for all four)
**iOS reference (at `034ccf35`):** `Packages/AppShell/Sources/AppShell/AppShellCoordinator.swift` — hub rows 222 (Quests), 224 (Secret Notes), 226 (Raccoon Requests), 232 (Crafting), 234 (Books), 264 (Fish Ponds, Farm tab); `craftingDeps` 1066-1080 (friendship unlock → villager on the same stack 1075-1078); `secretNotesDeps` 854-875 (Museum row 867-870); `extrasDeps` 962-979; `openSearchResult` 2180-2203; `domainDetail` Books 2406-2411.

**No shell edit.** ASV-200 is the only S4 ticket that edits `ui/shell/StardewShell.kt`, `ShellHubs.kt` and `ui/search/SearchRouting.kt`. This is part B's only edit to `ui/checklists/ChecklistsNavGraph.kt` (claim it at dispatch; part B screen tickets never touch it).

## Scope

Paths under `app/src/main/java/com/pickledgames/stardewvalleyguide/`.

- `ui/checklists/ChecklistsNavGraph.kt` (ASV-200's):
  - The Quests, Secret Notes, Raccoon Requests, Crafting and Books rows' Checklists-tab routes (the slugs ASV-200 gives them) call the part-B feature route functions below instead of `ComingSoonScreen`.
  - `checklistDestinations(tab, …)` also calls the part-B every-tab routes: `crafting/{id}`, `quest/{id}`, `secretNote/{id}`, `book/{id}`, and the Fish Ponds routes `fishPonds`, `fishPonds/list/{kind}`, `fishPonds/pond/{id}` (so they exist on the Farm tab's graph without a shell edit).
  - `ChecklistsRoutes.searchRoute`: `CRAFTING` → `crafting/{recipeId}`, `QUEST` → `quest/{id}`, `SECRET_NOTE` → `secretNote/{id}`, ids from the existing `CraftingSearchProvider.recipeId`, `QuestsSearchProvider.questId`, `SecretNotesSearchProvider.noteId` (iOS 2180-2203).
  - `ChecklistsRoutes.domainRoute`: `Books` → `book/{Books.json id}` for the `Books.json` row whose `itemId` is the item (iOS 2406-2411).
- New part-B route files, each registering its routes with `ComingSoonScreen` naming the feature until its screen ticket (which then edits only that file): `ui/crafting/CraftingRoutes.kt` (`crafting`, `crafting/materials`, `crafting/{id}`), `ui/quests/QuestsRoutes.kt` (`quests`, `quests/orders/{board}`, `quest/{id}`), `ui/secretnotes/SecretNotesRoutes.kt` (`secretNotes`, `secretNote/{id}`), `ui/extras/ExtrasRoutes.kt` (`books`, `book/{id}`, `raccoon`, `raccoon/{id}`), `ui/extras/FishPondsRoutes.kt` (the three Fish Ponds routes). Builders tab-prefixed, arguments `Uri.encode`d, pushed with ASV-200's `ChecklistsDependencies.push(route)`; villagers via `ShellRoutes.villager(tab, name)`; the Museum via ASV-200's `MuseumRoutes`.

## Out of scope

- Real screens (ASV-246…261). Any shell, `ShellHubs.kt` or `SearchRouting.kt` edit.
- **The Farm hub's "Fish Ponds" row binding**: `ShellTab.hubRowRoute` for the Farm tab lives in `ShellHubs.kt` (ASV-200 only). Requested of the orchestrator as a one-line addition to ASV-200 (Farm row 7 → `tab/Farm/fishPonds`); if not taken there, the Farm-tab seam ticket of S6 binds it. Until then the Fish Ponds screens are reachable by route (tests) only.

## Acceptance criteria

- [ ] `PartBChecklistsRoutesTest` (Robolectric): the Quests, Secret Notes, Raccoon Requests, Crafting and Books hub rows open screens naming the row (Coming soon from these route files); the other nine rows unchanged from ASV-200; `crafting/(BC)10`, `quest/a-dark-reagent`, `secretNote/note-1`, `book/price-catalogue` and `fishPonds/pond/goby` push on the Today, Explore and Farm tabs (parentheses round-trip).
- [ ] Same test: search results `crafting:(BC)10`, `quest:a-curious-substance`, `secretNote:note-3` open their routes on the searched tab; item detail of `(UNSOURCED)PriceCatalogue` (a `Books.json` row) → "Books details" opens `book/price-catalogue`.
- [ ] ASV-200's `ChecklistsNavGraphTest`, `SearchRoutingTest`, `ShellHubsTest`, `ShellActivityTest` and every `shell_*` golden green and unchanged.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Part B binds everything in one edit of `ChecklistsNavGraph.kt`, then one route file per feature. | ASV-200 is the only shell writer (orchestrator, 2026-11-30); screen tickets then edit only their own route file and run in parallel. |
| Fish Ponds' routes registered through `checklistDestinations` (every tab). | Puts them on the Farm graph without a shell edit; only the Farm hub row needs ASV-200's `ShellHubs.kt`. |

## Close-out

(Implementer fills.)

Files: `…/ui/checklists/ChecklistsNavGraph.kt`; new `…/ui/crafting/CraftingRoutes.kt`, `…/ui/quests/QuestsRoutes.kt`, `…/ui/secretnotes/SecretNotesRoutes.kt`, `…/ui/extras/ExtrasRoutes.kt`, `…/ui/extras/FishPondsRoutes.kt`; test `app/src/test/…/ui/checklists/PartBChecklistsRoutesTest.kt`. About 350 lines.
