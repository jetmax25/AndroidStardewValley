# ASV-160: Read the marriage and children tables, and check the villager tables against iOS

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | data | — |

**Parity row:** `docs/parity/MATRIX.md` → Villagers grid + detail (marriage, children, show on map)
**iOS reference (at `034ccf35`):** `Packages/GuideData/Sources/GuideData/` (`GDMarriage`, `GDChildStage`, `GDVillager`, `GDScheduleFlag`, `GDWeekday`), `PipelineGuideDataLoader` (`marriages()`, `childStages()`, `schedule(villagerID:)`, `giftReactions()`)

## Scope

- `…/guidedata/Rows.kt`: add `MarriageRow` and `ChildStageRow` with every field of `Marriage.json` / `Children.json` rows (`kind` as an enum `spouse` / `roommate`; `requires` nullable). Use the iOS field names and optionality.
- `…/guidedata/GuideData.kt`: `marriages()` and `childStages()` (typed `GuideTable`s, checked like the others).
- Gift category: iOS's gift rows carry the item's category from the item graph (`PipelineGuideDataLoader.giftReactions()`, nil → `""`). Add `GuideData.giftItemCategory(itemId)` or an equivalent lookup over `Items.json` that gives the same category string iOS gives; document the iOS line it ports.
- Constants for the schedule enums iOS has as Swift enums: `ScheduleFlag` (`communityCenterRestored`, `busRestored`, `beachBridgeRepaired`, `railroadOpen`, `greenRain`, `married`, with the raw strings `Schedules.json` uses) and `Weekday` (the seven raw strings in the JSON's order). Unknown raw strings fail the table check.
- Tests `test/…/guidedata/VillagerTablesTest.kt` over the bundled assets.

## Out of scope

- Any friendship, schedule or screen logic (ASV-161…175). Editing any JSON (A1: never hand-edit).

## Acceptance criteria

- [ ] `VillagerTablesTest`: 34 villagers; 13 marriage rows (12 candidates + Krobus `roommate`); 5 child stages in `order`; every `MarriageRow.villagerId` is a Villagers id; every item id in a marriage row resolves in `Items.json`.
- [ ] Every one of the 34 villagers has a `Schedules.json` row, and every schedule variant's flags/weekdays parse to the new enums (test).
- [ ] Gift category: for 5 named items (test lists them, with the category iOS gives, read from the iOS loader's rule) the lookup returns the same string; an item with none gives `""`.
- [ ] Every event id in `Villagers.json` is unique across villagers (test; ASV-162 stores by it).
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out

