# ASV-160: Read the marriage and children tables, and check the villager tables against iOS

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | data | S2 ASV-120 |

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

- [ ] `VillagerTablesTest`: 34 villagers; 13 marriage rows (12 candidates + Krobus `roommate`); 5 child stages in `order`; every `MarriageRow.villagerId` is a Villagers id; every item id in a marriage row resolves in `Items.json`.
- [ ] Every one of the 34 villagers has a `Schedules.json` row, and no variant is dropped for an unknown flag or weekday (test).
- [ ] Gift category: for 5 named items (test lists them, with the category iOS gives by the iOS loader's rule) the lookup returns the same string; an item with none gives `""`.
- [ ] Every event id in `Villagers.json` is unique across villagers (test; ASV-162 stores by it).
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out

