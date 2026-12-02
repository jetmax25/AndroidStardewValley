# ASV-264: Make Community Center quality rows resolve to their base item

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic+ui | ASV-204, ASV-211 |

**Parity row:** `docs/parity/MATRIX.md` → Community Center (remixed, Joja, shopping list, slots)
**iOS reference (at `034ccf35`):** `Packages/AppShell/Sources/AppShell/AppShellCoordinator.swift:1245, 2328-2342`
(`bundleItemIDForName`, `baseName(ofQualityRow:)`), `Packages/CommunityCenterFeature/Sources/CommunityCenterFeature/CommunityCenterViewModel.swift:113-115, 139`
(`itemID(of:)`, `visibleItems(in:)`), `Packages/AppShell/Tests/AppShellTests/ItemWalkTests.swift:32, 395-400`,
`Packages/GuideData/Tests/GuideDataTests/GameOrderTests.swift:37-49`.

## Scope

Found in the reviews of #129 (ASV-204) and #132 (ASV-211). iOS resolves a bundle row's item as
`item.itemID ?? tableItem?.itemID ?? bundleItemIDForName(name)`, where `bundleItemIDForName` falls back to a quality
row's base name ("Wine Silver Quality" → Wine). Android `CcItem.itemId` had no such fallback, so on the Community
Center list the seven standard quality rows sorted last A–Z instead of by their base item, and the quality regex was
copied into `BundleShoppingList.kt` and `CommunityCenterScreen.kt`.

- `checklists/communitycenter/BundleItemNames.kt` (new): the one `baseName(qualityRow)` (regex byte-identical to
  iOS) and `itemId(name, graph)` (iOS `bundleItemIDForName`).
- `CommunityCenterRooms.build`: `CcItem.itemId = item.itemId ?: BundleItemNames.itemId(item.name, graph)`. Keys
  (`CcItem.key`, ASV-008/123) are unchanged; only the resolved item id changes.
- `BundleShoppingList.kt`: the builder's `itemIdForName` uses `BundleItemNames.itemId`; its regex copy is removed.
  Line ids (`"<key>|<quality>"`) are unchanged.
- `ui/checklists/communitycenter/CommunityCenterScreen.kt`: the row sprite uses the resolved `CcItem.itemId`; its
  regex copy is removed.
- Drop the unused `CcBundle.pickNote` (the screen builds the note with `CommunityCenterStrings.pickNote`).
- Tests: `BundleItemNamesTest` (ports of iOS `ItemWalkTests` quality rows and qualifier cases, `GameOrderTests`
  37-49), a Missing Bundle order test in `CommunityCenterListModelTest`, `assertNotNull(line.itemId)` in
  `BundleShoppingListTest`, updated `CommunityCenterScreenTest` / `CommunityCenterRoomsTest`.

## Out of scope

- Item detail's status rows (`ItemStatus.kt`): iOS keeps `itemStatus` strict, so a quality row stays off its base
  item's status. Unchanged.
- Any persisted key, list id or tracker domain.

## Acceptance criteria

- [x] One quality regex in `app/src/main` (`BundleItemNames.kt`), byte-identical to iOS `baseName(ofQualityRow:)`.
- [x] `BundleItemNamesTest`: the seven quality rows resolve to iOS's literal ids; "Quality Fertilizer" and "Parsnip"
  have no base name; the two `GameOrderTests` cases hold.
- [x] `CommunityCenterListModelTest.theMissingBundleSortsItsQualityRowsByTheirBaseItem`: Prismatic Shard, Wine Silver
  Quality, Caviar, Ancient Fruit (Gold Quality), Void Salmon (Gold or iridium Quality), Dinosaur Mayonnaise.
- [x] Keys unchanged: `BundleShoppingListTest.aQualityRowTakesItsBaseItemAndGroup` (line ids), the CC rooms and
  check-off tests pass unchanged apart from `pickNote`.
- [x] Only the `cc_list_*` goldens whose order changes are re-recorded.
- [x] Validate command green (`.claude/sprint-config.json`); `gh pr checks` green on Linux.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Helper is `object BundleItemNames` in `checklists/communitycenter` | Both callers (rooms model, shopping list) live there; the screen reads the already-resolved `CcItem.itemId`, so it needs no helper call. |
| The screen's sprite uses `CcItem.itemId` instead of calling the helper | The fallback now runs once in `CommunityCenterRooms.build`; calling it again would be a second resolution path. |
| `CcBundle.pickNote` removed; its tests assert `itemPickCount` | No main code read it; the screen builds the note from `itemPickCount` via `CommunityCenterStrings.pickNote`. |
| Ticket file and README row written by the implementer | The orchestrator's dispatch for this ticket asked for both. |

## Close-out

- Validate command (`.claude/sprint-config.json`): `BUILD SUCCESSFUL in 3m 19s` (assembleDebug testDebugUnitTest
  verifyRoborazziDebug lintDebug performanceTest); `guidedata check ok: 79 files match MANIFEST.json`;
  `v4 id map and seed databases up to date`.
- Tests added: `BundleItemNamesTest` (4 cases), `CommunityCenterListModelTest.theMissingBundleSortsItsQualityRowsByTheirBaseItem`.
- Goldens re-recorded (Missing Bundle row order only): `cc_list_light`, `cc_list_dark`, `cc_list_spring_missing_light`,
  `cc_list_remixed_light`. Before: Prismatic Shard, Caviar, Dinosaur Mayonnaise, Ancient Fruit, Void Salmon, Wine;
  after: Prismatic Shard, Wine, Caviar, Ancient Fruit, Void Salmon, Dinosaur Mayonnaise (iOS order).
