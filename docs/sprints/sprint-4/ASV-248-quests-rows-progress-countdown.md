# ASV-248: Read the quest and special-order tables, store their progress, and port the countdown

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | data | — |

**Parity row:** `docs/parity/MATRIX.md` → Quests + special orders
**iOS reference (at `034ccf35`):** `Packages/QuestsFeature/Sources/QuestsFeature/QuestsProgress.swift:6-25` (domains), 30-63 (`SpecialOrderCountdown`), 68-115 (`QuestsProgress`); `QuestsText.swift:6-65`; `Packages/GuideData/Sources/GuideData/GDQuests.swift`, `PipelineRows.swift:1408-1499` (`QuestRow`, `SpecialOrderRow` `dto`), `PipelineGuideDataLoader.swift:263-272`; tests `QuestsProgressTests.swift`, `SpecialOrderCountdownTests.swift`.

## Scope

Under `app/src/main/java/com/pickledgames/stardewvalleyguide/quests/`:

- `QuestsRows.kt`: full `QuestRow` (`trigger` {day, season, year, prerequisiteQuestId, text}, `farmType`, `giverName`, `summary`, `requirements` [{itemId, quantity, text}], `rewards` {gold, qiGems, friendship {villagerId, points}, itemIds, recipeItemIds, notes}) and `SpecialOrderRow` (`board`, `anchor`, `durationDays`, `repeatable`, `requirementsMode`, `requesterName`, `unlock` {day, season, year, seasons, gingerIsland, text}, …) loaded with `typedTable`. Loaders `questRows()` / `specialOrderRows()` apply the **same** kind/board filters and order as the existing `questSearchRows()` / `specialOrderSearchRows()` (`search/providers/ProgressSearchRows.kt`, reusing its `SPECIAL_ORDER_BOARDS`); rows iOS `dto` rejects (unknown anchor, requirementsMode) are dropped.
- `QuestsProgress.kt`: domains `QUEST = "quest"` (completion per `Quests.json` id), `SPECIAL_ORDER = "specialOrder"` (completion per `SpecialOrders.json` id), `ACTIVE_SPECIAL_ORDER = "activeSpecialOrder"` (int = due day as `FarmDate.absoluteDay`, 0-based; null = not under way); `toggleQuest`, `toggleOrder`, `dueDay`, `start(order, today)`, `remove`, `complete` (sets done **and** clears the due day) through `FarmStore`.
- `SpecialOrderCountdown`: anchor day (week = today − weekday index with day 1 a Monday; season = day 1 of the season; accepted = today), `dueDay`, `daysLeft`, text "N days left" / "Last day" / "Expired", "Due <Season> <d>, year <y>".
- `QuestsStrings.kt`: season names, date, board ("Town board", "Qi's board"), board list ("Town special orders", "Qi special orders"), duration ("1 day"/"N days"), gold ("1,000g", en-US grouping), quantity.

## Out of scope

- Relevance, rows and models (ASV-249, 250). "Add to to-do" (S6 Notes & To-dos).

## Acceptance criteria

- [x] `QuestsRowsTest` (against `Quests.json`, `SpecialOrders.json`): 54 quests, 28 orders (18 town then 10 Qi); id order equals `questSearchRows()` / `specialOrderSearchRows()` order.
- [x] `QuestsProgressTest`: `complete("a-curious-substance")` leaves `specialOrder` completed=1 and `activeSpecialOrder` intValue null; `start` on Fall 2, year 1 stores 63 (week anchor: Monday Fall 1 = 56, + 7 days); `ProgressScope.of` is per-player for `quest`, shared for `specialOrder` and `activeSpecialOrder`; every iOS `QuestsProgressTests` / `SpecialOrderCountdownTests` case ported (cite names).
- [x] `SpecialOrderCountdownTest`: due 63 on Fall 2 → "6 days left", on Fall 7 → "Last day", on Fall 8 → "Expired"; `dueText(63)` = "Due Fall 8, year 1".
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Full rows are new types; the minimal search rows stay as ASV-141 made them, and the test pins both loaders to one id order. | Search rows were kept minimal on purpose (ASV-141); one order source checked by test, no second rule. |
| Domain constants in `quests/QuestsProgress.kt`. | `ProgressScope` already classifies them; no shared-file edit. |
| Constants live in `object QuestsDomains` (in `QuestsProgress.kt`), not top-level vals. | Mirrors `TrackerDomains`; avoids clashing names with other feature files. |
| Full rows decode through internal `QuestJson` / `SpecialOrderJson` (strings), then map to typed rows (`SpecialOrderBoard`, `SpecialOrderAnchor`, `RequirementsMode`, strict `Season`). | Moshi would throw on an unknown enum value; this drops the row as iOS `dto` does, and keeps the public rows type-safe. `farmType` stays the iOS raw string (no Android `GDFarmType` raw enum exists). |
| `start(order, today)` takes the weekday from `today.weekday` (default arg on `SpecialOrderCountdown`). | Android `FarmDate` already knows its weekday; same arithmetic as iOS's separate `weekday` parameter. |
| `QuestsProgress` also exposes `doneQuestIds()`, `doneOrderIds()`, `dueDays()` flows. | ASV-250 / 251 models read lists; one place over `FarmStore`. |
| iOS view-model-level cases (list ids, `canStart`, pinned cards, search) ported at the progress/arithmetic layer, each citing its iOS name; list ids, cards and `canStart` stay with ASV-250; search was ASV-141's. | Those models are out of scope (ASV-249/250). |
| `boardSingular` and `requirement` from `QuestsText` not ported. | Not in Scope; search subtitles were ASV-141's and a requirement prints its `text` as is. |

## Close-out

- `quests/QuestsRows.kt`: `QuestRow`, `SpecialOrderRow` (+ requirement, rewards, trigger, unlock), loaders `questRows()` / `specialOrderRows()` with the search loaders' filter and order (`SPECIAL_ORDER_BOARDS` reused); rows iOS `dto` rejects are dropped (tested).
- `quests/QuestsProgress.kt`: `QuestsDomains`, `SpecialOrderCountdown`, `QuestsProgress` over `FarmStore`.
- `quests/QuestsStrings.kt`: seasons, date, board, board list, duration, gold (en-US), quantity, countdown words.
- Tests: `QuestsRowsTest` (7), `QuestsProgressTest` (9), `SpecialOrderCountdownTest` (10), all green; validate command green (see PR).
- iOS cases ported: `QuestsProgressTests` — `testTheDomainsAndListIDsAreThePersistedNames`, `testSeveralActiveOrdersAreAllPinnedAndCompletingOneLeavesTheRest`, `testAFinishedOneOffOrderCannotBeStartedAgain`, `testStartAndRemoveFireNoCheckOff`, `testCompleteAndTheBoxesAreCheckOffs`, `testCompletionAndActiveOrdersOnFarmAAreAbsentOnFarmB`, `testTheBundledTablesMakeEveryRowAndNameEveryRequirementItem` (in `QuestsRowsTest`); `testSearchListsEveryQuestAndOrder…` is ASV-141's (search). `SpecialOrderCountdownTests` — all seven cases.

Files: `…/quests/{QuestsRows,QuestsProgress,QuestsStrings}.kt` (new); tests `app/src/test/…/quests/{QuestsRowsTest,QuestsProgressTest,SpecialOrderCountdownTest}.kt`. About 500 lines.
