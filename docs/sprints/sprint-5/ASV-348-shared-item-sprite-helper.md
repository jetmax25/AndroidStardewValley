# ASV-348: One item-sprite helper for Cooking, Community Center and Gifts

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-339 (Community Center screens, lane B2), ASV-351 (`ui/villagers` lane order) |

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

- [ ] `ItemSpriteTest`: the helper returns exactly what each old copy returned for every id of `Recipes.json`, the bundle items and the gift tables (blank where the item has no `spriteKey`).
- [ ] No golden changes; `grep -n "sprite(null" app/src/main` finds nothing.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Keep the blank for an item without `spriteKey`. | iOS draws blank (`AppShellDependencies.swift:51-57`); a placeholder would be a parity regression (plan review of #154, finding 5). |

## Close-out

(Implementer fills.) Files: the helper, `CookingScreen.kt`, `CommunityCenterScreen.kt`, `GiftsListScreen.kt` and the tests using the old default. About 150 lines.
