# ASV-348: One item-sprite helper for Cooking, Community Center and Gifts

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-339 (Community Center screens, lane B2), ASV-350 (`ui/villagers` lane order) |

**Backlog:** `docs/sprints/BACKLOG.md` 10.2.2 (deleted from the backlog by the sprint-5 plan).
**Parity row:** — (shared rule on ticked rows)
**iOS reference (at `034ccf35`):** `Packages/AppShell/Sources/AppShell/AppShellDependencies.swift:51-57` (`ItemSpriteLookup.sprite(id:name:)`: one id-to-sprite rule).

## Scope

- One composable helper (`ui/design/ItemSprite.kt` or beside `rememberTodaySprite`; pick and record) resolving an item id to its sprite as iOS's `ItemSpriteLookup`; Cooking, Community Center and `ui/villagers/GiftsListScreen.kt` (`GiftsListContent`) use it; their copies go.
- `GiftsListContent`'s default sprite no longer draws blank for the ids it misses (#150): the helper's fallback is the `default_image` placeholder, as elsewhere.

## Out of scope

- S5 screens (they may adopt it after it merges; not required).

## Acceptance criteria

- [ ] `ItemSpriteTest`: the helper equals each old copy on every id of `Recipes.json`, the bundle items and the gift tables, except the ids the Gifts copy drew blank, which now draw the placeholder (listed).
- [ ] Goldens: only gifts goldens with a formerly blank sprite change (listed).
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| | |

## Close-out

(Implementer fills.) Files: the helper, the Cooking / Community Center / Gifts screens using it; tests, goldens. About 200 lines.
