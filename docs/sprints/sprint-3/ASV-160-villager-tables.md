# ASV-160: Read the marriage and children tables, and check the villager tables against iOS

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | data | S2 ASV-120 |

**Parity row:** `docs/parity/MATRIX.md` → Villagers grid + detail (marriage, children, show on map)
**iOS reference (at `034ccf35`):** `Packages/GuideData/Sources/GuideData/` (`GDMarriage`, `GDChildStage`, `GDVillager`, `GDScheduleFlag`, `GDWeekday` in `GDCalendar.swift`, `PipelineRows.swift`), `PipelineGuideDataLoader` (`marriages()`, `childStages()`, `schedule(villagerID:)`, `giftReactions()`)

## Scope

- `…/villagers/VillagerTables.kt` (new; **no edit to `guidedata/GuideData.kt` or `Rows.kt`**, which Sprint 2 ASV-120 owns): `MarriageRow` and `ChildStageRow` with every field of `Marriage.json` / `Children.json` rows (`kind` as an enum `spouse` / `roommate`; `requires` nullable), iOS field names and optionality, loaded through ASV-120's public `GuideData.typedTable(name, row)`.
- Gift category: iOS's gift rows carry the item's category from the item graph (`PipelineGuideDataLoader.giftReactions()`, nil → `""`). Read it from ASV-120's `ItemGraph` (`item(id)`), not a second lookup; document the iOS line it ports.
- Constants for the schedule enums iOS has as Swift enums: `ScheduleFlag` (`communityCenterRestored`, `busRestored`, `beachBridgeRepaired`, `railroadOpen`, `greenRain`, `married`, with the raw strings `Schedules.json` uses) and the one weekday type `FarmWeekday` in a new `…/farm/FarmWeekday.kt` (the cross-sprint type ASV-161's `FarmDate` and Sprint 2 use), in iOS `GDWeekday` order (monday…sunday; day of month d is weekday `(d-1) % 7`, `GuideData/…/GDCalendar.swift:9`). As iOS (`PipelineRows.swift:1665-1690`), a variant naming an unknown flag is dropped at load; the test fails if any is dropped from the bundled data.
- Tests `test/…/villagers/VillagerTablesTest.kt` over the bundled assets.

## Out of scope

- Any friendship, schedule or screen logic (ASV-161…175). Editing any JSON (A1: never hand-edit).

## Acceptance criteria

- [x] `VillagerTablesTest`: 34 villagers; 13 marriage rows (12 candidates + Krobus `roommate`); 5 child stages in `order`; every `MarriageRow.villagerId` is a Villagers id; every item id in a marriage row resolves in `Items.json`.
- [x] Every one of the 34 villagers has a `Schedules.json` row, and no variant is dropped for an unknown flag or weekday (test).
- [x] Gift category: for 5 named items (test lists them, with the category iOS gives by the iOS loader's rule) the lookup returns the same string; an item with none gives `""`.
- [x] Every event id in `Villagers.json` is unique across villagers (test; ASV-162 stores by it).
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Kotlin field names follow the JSON (`villagerId`, `datingItemId`, `buildingId`), not iOS's Swift `…ID` spelling; optionality and types match iOS. | Same convention as ASV-120's `Rows.kt`; Moshi reads them without `@Json` renames. |
| `Marriage.json` is parsed into an internal row with `kind` as a string, then mapped to `MarriageRow` with `MarriageKind`; an unknown kind drops the row. | iOS `MarriageRow.dto` returns nil for an unknown kind; a Moshi enum would fail the whole table instead. |
| `VillagerTables.schedules()` also applies iOS's variant order (priority descending, ties by id) and sorts villagers by id, besides dropping unreadable variants. | That is iOS `ScheduleRow.dto` / `cachedSchedules` at load; ASV-163's resolver can rely on it. An unknown season drops the variant too, as iOS. |
| `FarmWeekday` carries the `GDWeekday` raw string; its ordinal is iOS `FarmStorage.FarmWeekday`'s Int raw value. `ofDay(d)` rejects `d < 1`. | One Android type for both iOS enums (same order), as the ticket asks. |
| Gift-category "none" case uses Bee House `(BC)10` (in `Items.json`, no category) and an id outside the graph. | Every `GiftTastes.json` item has a category in the bundled data, so no real gift row yields `""`. |

## Close-out

- Files: `…/villagers/VillagerTables.kt` (`MarriageRow`, `MarriageKind`, `ChildStageRow`, `ScheduleFlag`, `VillagerTables` with `marriages()`, `childStages()`, `schedules()`, `giftCategory()`, `isKnown()`), `…/farm/FarmWeekday.kt`, `test/…/villagers/VillagerTablesTest.kt` (10 tests, all pass). No edit to `GuideData.kt`, `Rows.kt`, `ItemGraph.kt` or any JSON.
- Bundled data at `034ccf35`: 34 villagers, 13 marriage rows (12 `spouse` + Krobus `roommate`), 5 child stages, 34 schedule rows with no variant dropped, 172 heart event ids all unique.
- Validate command green: `BUILD SUCCESSFUL`, `guidedata check ok: 79 files match MANIFEST.json`, `v4 id map and seed databases up to date`.
