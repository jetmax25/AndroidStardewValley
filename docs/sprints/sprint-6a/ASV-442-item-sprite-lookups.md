# ASV-442: Route the remaining item-sprite lookups through `ItemSprite`

| Status | Layer | Depends on |
|--------|-------|------------|
| done | ui | ASV-411 (`TodayRoute.kt`), ASV-412 (quests, museum, shopping-list screens), ASV-441 (`CalendarSort.kt` and the `Season` member it adds; `ShoppingListMetricTest`) |

**Backlog:** `docs/sprints/BACKLOG.md` 11.8.1, 11.10.3 (deleted from the backlog by the sprint-6a plan).
**Parity row:** Quests + special orders (a parity bug on a ticked row); otherwise tidy.
**iOS reference (at `034ccf35`):** `Packages/AppShell/Sources/AppShell/AppShellDependencies.swift:51-57` (`ItemSpriteLookup.sprite(id:name:)`: the item's `spriteKey`, nil draws a blank frame); `Packages/QuestsFeature/Sources/QuestsFeature/QuestsFeature.swift:28-29` ("An item's sprite; `nil` draws a blank frame"), used by `QuestsViews.swift:63, 92, 237, 246`.

## Scope

- **11.8.1**: each lookup below calls `ItemSprite.of(graph, id, name)` (`ui/design/ItemSprite.kt:16`, ASV-348) instead of its own copy:
  - `ui/today/TodayRoute.kt` `todayItemSprite` (about lines 170–172: `if (id == null) name else graph?.item(id)?.spriteKey`).
  - `ui/checklists/communitycenter/ShoppingListScreen.kt` `ShoppingListMetric.sprite` (about lines 252–255): the money line keeps `CommunityCenterListMetric.GOLD_ART` first; the item part goes through `ItemSprite.of`. Its "no item id while the graph loads draws null" rule stays as it is today (record whether `ItemSprite.of` already gives it, or keep that one guard).
  - `ui/checklists/museum/MuseumScreen.kt` `sprite(entry, graph)` (about lines 194–198): the Lost Book sprite stays first; the item part goes through `ItemSprite.of`.
  - `ui/quests/QuestsListScreen.kt` `rememberQuestItemSprite` (about lines 156–159): today `row.itemId?.let { source.items?.item(it)?.spriteKey } ?: row.name` falls back to the **name** when an item has no `spriteKey`, where iOS draws a blank. Through `ItemSprite.of` a row with an item id and no `spriteKey` draws the blank frame; a row with no item id keeps its name.
- **11.10.3**: `docs/sprints/sprint-5/ASV-348-shared-item-sprite-helper.md` criterion 2 ("`grep -n "sprite(null" app/src/main` finds nothing") is not literally true: `ui/today/TodayBirthdays.kt:62` and `ui/today/TodaySections.kt:151` still call `sprite(null, villager.name)` (a villager's face, by name). Reword the criterion to the grep it meant (`grep -rn "GiftsListSections.sprite(null" app/src` finds nothing) and note the two Today calls, keeping the box ticked.
- **11.1.8 (the tail ASV-441 leaves):** delete the deprecated `Season.displayName` extension in `villagers/CalendarSort.kt` (ASV-441 kept it as a delegate) and repoint its eight importers to the `Season` member: `ui/villagers/VillagerDetailScreen.kt`, `ui/villagers/BirthdaysCalendar.kt`, `ui/checklists/communitycenter/BundleScreen.kt`, `checklists/fishing/FishingModel.kt`, the bundle shopping list and `CommunityCenterListModel.kt` (as ASV-441's list names them), and the two tests `CommunityCenterScreenTest.kt`, `BundleScreenTest.kt` (import lines only). This ticket runs after ASV-411 and ASV-412, the last other editors of those files (LANES rule 1).

## Out of scope

- The two Today villager-face calls (correct: no item id, so the name).
- Any golden other than a quest row whose item has no `spriteKey`.

**Files:** `…/ui/today/TodayRoute.kt` (after ASV-411), `…/ui/checklists/communitycenter/ShoppingListScreen.kt`, `…/ui/checklists/museum/MuseumScreen.kt`, `…/ui/quests/QuestsListScreen.kt` (after ASV-412), their tests (`TodayRouteTest` or the Today sprite test, `ShoppingListMetricTest` from ASV-441 unchanged, `MuseumScreenTest`, `QuestsListScreenTest`), `docs/sprints/sprint-5/ASV-348-shared-item-sprite-helper.md` (criterion text); import lines only in `…/villagers/CalendarSort.kt`, `…/ui/villagers/{VillagerDetailScreen,BirthdaysCalendar}.kt`, `…/ui/checklists/communitycenter/BundleScreen.kt`, `…/checklists/fishing/FishingModel.kt`, the bundle shopping list and `…/checklists/communitycenter/CommunityCenterListModel.kt`, `test/…/ui/checklists/communitycenter/{CommunityCenterScreenTest,BundleScreenTest}.kt`. About 150 lines.

## Acceptance criteria

- [x] `grep -rn "?.spriteKey" app/src/main/java/com/pickledgames/stardewvalleyguide/ui/{today/TodayRoute.kt,checklists/communitycenter/ShoppingListScreen.kt,checklists/museum/MuseumScreen.kt,quests/QuestsListScreen.kt}` finds nothing.
- [x] `QuestsListScreenTest.anItemWithNoSpriteKey_drawsTheBlankFrame_notItsName`: a quest item row whose item has `spriteKey == null` but whose name the manifest resolves draws null; it fails on the old `?: row.name` (recorded).
- [x] `ShoppingListMetricTest` (ASV-441), `MuseumScreenTest` and the Today tests green and unchanged; no golden changes except any quest golden the fix changes (listed in the PR).
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| (Plan) Layer stays `ui` with a stated exemption: the ticket changes screens, but its Roborazzi evidence is only a re-recorded quest golden if one draws an item with no `spriteKey`; when none does, `QuestsListScreenTest.anItemWithNoSpriteKey_drawsTheBlankFrame_notItsName` is the evidence and no shot is committed. | The `ui` layer check (`.claude/sprint-config.json`) assumes a new shot; this is a lookup fix behind existing goldens (review of #204, layers note). |
| (Plan) Runs last in lane CK4, after ASV-411 and ASV-412. | It touches files of both lanes (`TodayRoute.kt`; the quests, museum and shopping-list screens). |

## Close-out

- 11.8.1: `todayItemSprite`, `ShoppingListMetric.sprite`, `MuseumListMetric.sprite` and `rememberQuestItemSprite` call `ItemSprite.of`; the criterion's grep finds nothing. Shopping list: `ItemSprite.of` answers the name for a line with no item id, so the one guard (no item id and the graph still loading draws null) stays beside it; `ShoppingListMetricTest` unchanged and green. Museum keeps the Lost Book first; the money line keeps the gold coin first.
- Quests: a row whose item has no `spriteKey` now draws the blank frame. `QuestsListScreenTest.anItemWithNoSpriteKey_drawsTheBlankFrame_notItsName` ("(O)102", Lost Book, whose name the manifest resolves) failed on the old `?: row.name` at its `assertNull` (reverted after). No quest golden draws such an item: no golden changed.
- 11.10.3: ASV-348 criterion 2 reworded to `grep -rn "GiftsListSections.sprite(null" app/src` (finds nothing), naming the two Today villager-face calls; box stays ticked.
- 11.1.8 tail: the `@Deprecated` `Season.displayName` delegate is gone from `villagers/CalendarSort.kt`; its eight importers lost the import line only (`VillagerDetailScreen.kt`'s conflict with ASV-411 resolved by keeping 411's `VillagerRelationshipState` import).
- Follow-up (lane K, outside this Files line): `crops/CropsText.seasonTitle` still rebuilds the season name from `Season.raw`; it can read `Season.displayName`.
- Tests (4 GB heap): `ui.today.*`, `ui.quests.*`, `ui.checklists.museum.*`, `ui.checklists.communitycenter.*`, `checklists.*`, `ui.villagers.*`, `villagers.*`, `ItemSpriteTest`, `SeasonTest` green; `lintDebug` green. `verifyRoborazziDebug`: 2809 tests, 1 failure, `VillagerDetailScreenshotTest.detail_light`, shot before the Friendship section loaded under full-suite load (the gifts list drawn instead); green when re-run alone. Not this ticket's code (an import line only); recorded as a villager-detail screenshot wait to tighten (lane V).
