# ASV-348: One item-sprite helper for Cooking, Community Center and Gifts

| Status | Layer | Depends on |
|--------|-------|------------|
| done | ui | ASV-339 (Community Center screens, lane B2), ASV-351 (`ui/villagers` lane order) |

**Backlog:** `docs/sprints/BACKLOG.md` 10.2.2 (deleted from the backlog by the sprint-5 plan).
**Parity row:** — (shared rule on ticked rows)
**iOS reference (at `034ccf35`):** `Packages/AppShell/Sources/AppShell/AppShellDependencies.swift:51-57` (`ItemSpriteLookup.sprite(id:name:)`: with an id, only the item's `spriteKey`; none draws a blank). BACKLOG 9.1.8 records that Android matches iOS by drawing blank.

## Scope

- One helper, `sprite(id, name) = if (id == null) name else graph?.item(id)?.spriteKey` (in `ui/design/ItemSprite.kt` or beside `rememberTodaySprite`; pick and record), replacing the three copies (`ui/checklists/cooking/CookingScreen.kt:185-195`, `ui/checklists/communitycenter/CommunityCenterScreen.kt:350-357`, `ui/villagers/GiftsListScreen.kt:195-201`, each "null, a blank as on iOS"). The three old functions (`CookingListMetric.itemSprite`, `CommunityCenterListMetric.sprite`'s id branch, the Gifts one) stay as one-line delegates to the helper, so their other callers (`CookingDetailScreen.kt:122`, `BundleScreen.kt:109`, `VillagerDetailScreen.kt:361`, `CookingScreenTest.kt:312-313`, `CommunityCenterScreenTest.kt:379-398`) do not change; ASV-352, which edits two of those screens, runs after this.
- `GiftsListContent`'s default `sprite` parameter (`GiftsListScreen.kt:77`, `sprite(null, id, name)`, used only by test fixtures) goes; callers pass the helper (the #150 review's fix).
- Behaviour unchanged: an item with no `spriteKey` still draws blank (49 gift items do, as on iOS).

## Out of scope

- S5 screens (they may adopt it after it merges; not required). Sprites iOS lacks (BACKLOG 9.1.8, S9).

## Acceptance criteria

- [x] `ItemSpriteTest`: the helper returns exactly what each old copy returned for every id of `Recipes.json`, the bundle items and the gift tables (blank where the item has no `spriteKey`).
- [x] No golden changes; `grep -rn "GiftsListSections.sprite(null" app/src` finds nothing (the Gifts default parameter is gone). Reworded by ASV-442 (BACKLOG 11.10.3): the literal `grep -n "sprite(null" app/src/main` still finds `ui/today/TodayBirthdays.kt` and `ui/today/TodaySections.kt`, which call the Today host's `TodaySprite` with `sprite(null, villager.name)` for a villager's face (no item id, so the name), correctly.
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Keep the blank for an item without `spriteKey`. | iOS draws blank (`AppShellDependencies.swift:51-57`); a placeholder would be a parity regression (plan review of #154, finding 5). |
| The helper lives in a new `ui/design/ItemSprite.kt` as `ItemSprite.of(graph, id, name)`, not beside `rememberTodaySprite`. | The three callers are list screens in `ui/checklists` and `ui/villagers`; `ui/design` is the shared layer they already import, and `ui/today` is a sibling screen package. |
| Community Center keeps its own no-id branch (null while the graph loads, else the name) and the money branch; only the id branch delegates. | The scope says "the id branch"; the no-id branch differs from the helper (null, not the name, before the graph loads), and changing it would change behaviour. |
| The literal criterion `grep -n "sprite(null" app/src/main` still finds two lines, `ui/today/TodayBirthdays.kt:62` and `ui/today/TodaySections.kt:151`; they were not edited. | Both call the Today host's `TodaySprite` for a villager's face (no item id, so the name), not an item lookup with a missing graph; the criterion targets the Gifts default parameter, which is gone (`grep -rn "GiftsListSections.sprite(null" app/src` finds nothing). Editing `ui/today` is outside the Files line. |
| `ui/today/TodayRoute.kt`'s `todayItemSprite` is a fourth copy of the same body; left as is. | Not one of the three copies the scope names, and outside the Files line; recorded as a follow-up in the PR. |
| Gifts test fixtures pass `NO_GRAPH_SPRITE = { id, name -> ItemSprite.of(null, id, name) }`, the old default's exact behaviour. | Keeps the fixtures' tiles unchanged (no graph: blank with an id, the name without), so no golden moves. |

## Close-out

Files: `ui/design/ItemSprite.kt` (new, the helper), `ui/checklists/cooking/CookingScreen.kt`, `ui/checklists/communitycenter/CommunityCenterScreen.kt`, `ui/villagers/GiftsListScreen.kt`, `test/…/ui/villagers/GiftsListScreenTest.kt` (the fixtures that used the old default), `test/…/ui/design/ItemSpriteTest.kt` (new). No out-of-ticket edits.

- `ItemSpriteTest` (4 tests) compares the helper and each old function (now delegates) with the pre-ASV-348 bodies, copied into the test as oracles, for every `Recipes.json` dish id and ingredient id, every bundle item of `Bundles.json` (standard and remixed, ids resolved as `CommunityCenterRooms` does), and every unique gift item, each with the item graph and with none. It also asserts 49 gift items with an id draw blank.
- `CookingScreenTest`, `CommunityCenterScreenTest`, `GiftsListScreenTest` and `VillagerDetailScreenshotTest` pass unchanged apart from the fixtures; `verifyRoborazziDebug` passes with no golden re-recorded.
- Callers of the old functions (`CookingDetailScreen.kt:122`, `BundleScreen.kt:109`, `VillagerDetailScreen.kt:356`) are untouched.
