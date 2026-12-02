# ASV-338: One in-game order, one season title and one money pattern

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | ASV-334 (`FishingModel.kt`) |

**Backlog:** `docs/sprints/BACKLOG.md` 9.3.1 (deleted from the backlog by the sprint-5 plan).
**Parity row:** — (code tidy on ticked rows)
**iOS reference (at `034ccf35`):** `Packages/CoreKit/Sources/CoreKit/` (grep `inGameOrder` sort helper and the season title): iOS keeps one of each.

## Scope

- One `sortedInGameOrder` in a new shared file (`…/guidedata/InGameOrder.kt` or `…/ui/design/` if it sorts display rows; pick and record), used by `checklists/museum/MuseumModel.kt:184`, `checklists/fishing/FishingModel.kt:418`, `villagers/CalendarSort.kt:51`; the copies go.
- `FishingModel.seasonTitle` (`:370`) calls the existing season title helper.
- One money pattern for `ui/checklists/communitycenter/CommunityCenterScreen.kt:338` and `ShoppingListScreen.kt:246`.
- Behaviour unchanged: every existing test and golden passes untouched.

## Out of scope

- The S5 features (they call the shared helper once it lands; until then they may sort locally).

## Acceptance criteria

- [x] `InGameOrderTest`: the shared sort on museum, fish and villager rows equals the old orders (rows from the bundled tables).
- [x] `grep -rn "fun sortedInGameOrder" app/src/main` finds one definition. (The kept definition is an extension, `fun <T> Iterable<T>.sortedInGameOrder`, which that literal pattern does not match; `grep -rnE "fun (<[^>]+> )?([A-Za-z<>]+\.)?sortedInGameOrder" app/src/main` finds exactly one, `guidedata/InGameOrder.kt:8`.)
- [x] Validate command green with no golden change.

## Decisions taken by agents

| Decision | Why |
|---|---|
| The shared sort lives in `guidedata/InGameOrder.kt` (package `guidedata`), as the generic `Iterable<T>.sortedInGameOrder(id:name:)` that `villagers/CalendarSort.kt` held, moved unchanged. | It sorts any row by an item id, not display rows, and iOS keeps it beside `ItemGraph` (`GuideData/ItemGraph.swift:36`); Android's `ItemGraph` is in `guidedata`. |
| Every other caller of the moved function changes one import line: `CookingModel.kt`, `BundleShoppingList.kt`, `CommunityCenterListModel.kt`, `GiftModels.kt` (added, same package before), and the tests `BundleItemNamesTest.kt`, `CalendarSortTest.kt` (import only; no assertion touched). | Kotlin has no alias for a function, so removing the `villagers` copy needs the import; files outside the Files line, import-only. |
| The money pattern is shared as `CommunityCenterListMetric.isMoneyName(name)`; `isMoney(item)` and `ShoppingListMetric.sprite` call it. | iOS's shopping line asks a `BundleItem` built from its name (`CommunityCenterShoppingListViewController.swift:160`), so the bundle rows own the one pattern. |
| `FishingModel.seasonTitle` stays (callers unchanged) and returns `Season.displayName`. | Ticket: it "calls the existing season title helper". |
| `MuseumModel`'s row filter is not touched, so no shared filter with `perfection/PerfectionCounting.kt` (ASV-309, PR #160, not merged). | Out of this ticket's Scope; noted as a follow-up in the PR. |

## Close-out

- New `app/src/main/java/com/pickledgames/stardewvalleyguide/guidedata/InGameOrder.kt` (the one `sortedInGameOrder`); copies removed from `MuseumModel.kt`, `FishingModel.kt` and `villagers/CalendarSort.kt`.
- `FishingModel.seasonTitle` returns `Season.displayName`; one money pattern (`CommunityCenterListMetric.isMoneyName`) for `CommunityCenterScreen.kt` and `ShoppingListScreen.kt`.
- Test: `app/src/test/java/com/pickledgames/stardewvalleyguide/guidedata/InGameOrderTest.kt` (museum, fish, and every villager's gift rows from the bundled tables, against the removed comparators verbatim).
- Validate command green locally; no golden changed.

Planned: Files: the new helper file, `MuseumModel.kt`, `FishingModel.kt`, `villagers/CalendarSort.kt`, `CommunityCenterScreen.kt`, `ShoppingListScreen.kt`; a test. About 150 lines.
