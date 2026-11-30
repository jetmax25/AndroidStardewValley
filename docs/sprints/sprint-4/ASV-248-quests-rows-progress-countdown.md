# ASV-248: Read the quest and special-order tables, store their progress, and port the countdown

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | data | — |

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

- [ ] `QuestsRowsTest` (against `Quests.json`, `SpecialOrders.json`): 54 quests, 28 orders (18 town then 10 Qi); id order equals `questSearchRows()` / `specialOrderSearchRows()` order.
- [ ] `QuestsProgressTest`: `complete("a-curious-substance")` leaves `specialOrder` completed=1 and `activeSpecialOrder` intValue null; `start` on Fall 2, year 1 stores 63 (week anchor: Monday Fall 1 = 56, + 7 days); `ProgressScope.of` is per-player for `quest`, shared for `specialOrder` and `activeSpecialOrder`; every iOS `QuestsProgressTests` / `SpecialOrderCountdownTests` case ported (cite names).
- [ ] `SpecialOrderCountdownTest`: due 63 on Fall 2 → "6 days left", on Fall 7 → "Last day", on Fall 8 → "Expired"; `dueText(63)` = "Due Fall 8, year 1".
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Full rows are new types; the minimal search rows stay as ASV-141 made them, and the test pins both loaders to one id order. | Search rows were kept minimal on purpose (ASV-141); one order source checked by test, no second rule. |
| Domain constants in `quests/QuestsProgress.kt`. | `ProgressScope` already classifies them; no shared-file edit. |

## Close-out

(Implementer fills.)

Files: `…/quests/{QuestsRows,QuestsProgress,QuestsStrings}.kt` (new); tests `app/src/test/…/quests/{QuestsRowsTest,QuestsProgressTest,SpecialOrderCountdownTest}.kt`. About 500 lines.
