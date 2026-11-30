# ASV-249: Port the quests catalog: relevance, boards, start rules, active orders

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | ASV-248 |

**Parity row:** `docs/parity/MATRIX.md` → Quests + special orders
**iOS reference (at `034ccf35`):** `Packages/QuestsFeature/Sources/QuestsFeature/QuestsRows.swift:8-48` (`QuestsRow`, `QuestItemRow`, `ActiveOrderCard`), 52-229 (`QuestsCatalog`: quest relevance 78-89, toggleable 92-99, board open 105-112, offer season 115-117, order relevance 124-126, `canStart` 129-132, order toggleable 135-142, `start` 144-147, requirement/reward rows 156-171, reward lines 174-183, `activeCards` 188-203, `questRows` 207-213, `orderRows` 215-228); tests `QuestsRelevanceTests.swift`.

## Scope

- `app/src/main/java/com/pickledgames/stardewvalleyguide/quests/QuestsCatalog.kt` over the ASV-248 rows, `FarmContext` and `QuestsProgress`:
  - Quest relevant (gate G4): farm type matches when set; the trigger date reached (a day-less date is day 1; no season → the year); prerequisite done. Box only when relevant or ticked; toggling an untoggleable id does nothing.
  - Order: board open (Ginger Island when needed; first day `unlock`), in offer season (`seasons` empty = all), active = has due day; relevant = active, or open and in season; `canStart` (not active, open, in season, not a finished one-off); box once open or ticked.
  - `QuestsRow` implementing `TrackerRow` (ASV-241): quest subtitle "From <giver>" else the trigger text; order subtitle "<requester> · <duration>", badge "Active", trailing countdown.
  - Requirement rows (item rows open the item; no item → text), reward rows then "Recipe: <name>" rows, reward lines ("1,000g", "50 Qi Gems", "+250 friendship with Wizard", "+N friendship with everyone you have met", notes).
  - `activeCards(board?)` sorted by days left, town before Qi, then in-game order; status "Town board · 6 days left", due text, spoken label.

## Out of scope

- View models and the board-count rows (ASV-250).

## Acceptance criteria

- [x] `QuestsCatalogTest` (against the bundled JSON): on Spring 1, year 1 "A Dark Reagent" (letter Winter 12) is not relevant and has no box; on Winter 12 it is; a quest with a prerequisite becomes relevant only after that quest is ticked; the one farm-type quest is relevant only on its farm type; "A Curious Substance" cannot start before Fall 2, year 1, can on Fall 2, and after `complete` (non-repeatable) cannot again; Qi orders are closed while Ginger Island is locked.
- [x] Reward lines for "A Dark Reagent" read ["1,000g", "+250 friendship with Wizard"]; every iOS `QuestsRelevanceTests` case ported (cite names).
- [x] Two active orders with 3 and 6 days left sort 3 first; equal days put town before Qi.
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| `QuestsCatalog` is one read (a snapshot) of the farm context and the three quests domains, with `observe(...)` combining the `QuestsProgress` flows; the writes (`toggleQuest`, `toggleOrder`, `start`) take a `QuestsProgress` and re-check their guard against that read. | iOS re-reads its tracker synchronously on each call; Android's store is Flow/suspend, and `MuseumSnapshot` (ASV-205) set the snapshot pattern. |
| The catalog's own words ("From X", "Recipe: X", "N Qi Gems", the friendship lines, "Active") live in `QuestsCatalog`'s companion, not in `QuestsStrings`. | Keeps the diff inside the ticket's Files line; S9 moves all of them to string resources (D9) either way. |
| `FarmType` maps to the iOS `GDFarmType` raw value (`forrest`, `four corners`, …) inside `QuestsCatalog.iosFarmType`. | `Quests.json`'s `farmType` uses iOS raw values; Android's `FarmType.type` is the display name. No shared mapping existed. |
| The active card's spoken label keeps the "·" ("Town board · 5 days left"). | It is iOS's code (`"\(title), \(status), \(dueText)"`); only the iOS doc comment shows a comma. |
| The order countdown goes through `SpecialOrderCountdown.text(...)`, never `QuestsStrings.daysLeft` directly. | ASV-248 review: `daysLeft(1)` reads "1 days left". |

## Close-out

- `QuestsCatalog.kt`: `QuestsRow` (a `TrackerRow`), `QuestItemRow`, `ActiveOrderCard`, `QuestsCatalog` (quest relevance/toggleable/toggle, board open, offer season, active, order relevance, `canStart`, order toggleable/toggle, `start`, requirement/reward rows, reward lines, `activeCards`, `questRows`, `orderRows`, `observe`).
- `QuestsCatalogTest.kt`: 18 tests over the bundled JSON and a Room in-memory `FarmStore`, including the four iOS `QuestsRelevanceTests` cases (`testAQuestTriggeredInSummerYear1IsNotRelevantOnSpring5AndIsOnSummer1`, `testAQuestWaitsForItsPrerequisiteAndItsFarmType`, `testTownOrdersWaitForFall2Year1AndTheirSeason`, `testQiOrdersWaitForGingerIslandAndAnActiveOrderStaysRelevant`) over the iOS fixture tables.
- Validate command green (Gradle `BUILD SUCCESSFUL`; the four Python checks ok).

Files: `…/quests/QuestsCatalog.kt` (new); test `app/src/test/…/quests/QuestsCatalogTest.kt`. About 500 lines.
