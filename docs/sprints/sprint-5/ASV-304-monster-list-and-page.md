# ASV-304: Build the Monster list and the monster page

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-303 (`MonstersRoutes.kt`; also needs ASV-300, ASV-302) |

**Parity row:** `docs/parity/MATRIX.md` → Monsters + eradication
**iOS reference (at `034ccf35`):** `Packages/MonstersFeature/Sources/MonstersFeature/MonstersFeature.swift:103-106` (row → page), 183 (page title = monster name); `MonstersViews.swift:328-350` (facts card, goal line), 354-391 ("Where it spawns", "Drops" planks; Mines rows tappable only with a Cave Guide); `AppShellCoordinator.swift:2155-2160` (search → page, unknown → root); tests `MonstersScreenTests.swift` (list renders, detail renders, drop chips, 44 pt targets), `MonsterSearchProviderTests.swift` (`ShippedAllSearchable`).

## Scope

- `ui/monsters/MonsterListScreen.kt`: `StardewListScreen`, planks per area (The Mines … Elsewhere), rows with subtitle and "Not reached yet" badge, saved sort, session search, no-matches empty state; a row pushes `monster/{id}` on the same tab.
- `ui/monsters/MonsterDetailScreen.kt`: bar = monster name + farm line; optional "Not reached yet" centred row; fact card (stats, description, goal line); "Where it spawns" plank (rows with no action); "Drops" plank of chips (sprite by item id, "Name 9.5%", condition note) each opening the item on the same tab. Read-only page: nothing written. Unknown id → the bar "Monsters" over the backdrop (iOS falls back to the root; here the every-tab page cannot push the Checklists-only root, so it shows the empty page, as `book/{id}` does).
- `ui/monsters/MonstersRoutes.kt`: `monsters/list` and `monster/{id}` render these (the page works on every tab; inside the Monsters group it uses the group's source, otherwise its own, as `book/{id}`).

## Out of scope

- Cave Guide floor pushes (S7). Monster search provider changes (exists: `search/providers/MonsterSearchProvider.kt`).

## Acceptance criteria

- [ ] `MonsterListScreenTest` (`RoomTestDb`): The Mines plank first; Green Slime's row pushes `monster/green-slime`; search `slime` then Back from the page keeps the text; a fresh farm shows "Not reached yet" on Mines-only monsters (no `mines` row: iOS's fresh-farm state).
- [ ] `MonsterDetailScreenTest`: opened from search on the Explore tab, the page shows "HP", "Where it spawns", "Drops"; a drop chip opens `item/<id>` on Explore (`currentRoute()`); no spawn row has a click action.
- [ ] Goldens `monster_list_{light,dark}`, `monster_detail_light` (Green Slime).
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| | |

## Close-out

(Implementer fills.) Files: `…/ui/monsters/{MonsterListScreen,MonsterDetailScreen}.kt` (new), `…/ui/monsters/MonstersRoutes.kt`; tests `test/…/ui/monsters/{MonsterListScreenTest,MonsterDetailScreenTest}.kt`, goldens. About 400 lines.
