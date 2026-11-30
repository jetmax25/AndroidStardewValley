# ASV-249: Port the quests catalog: relevance, boards, start rules, active orders

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-248 |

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

- [ ] `QuestsCatalogTest` (against the bundled JSON): on Spring 1, year 1 "A Dark Reagent" (letter Winter 12) is not relevant and has no box; on Winter 12 it is; a quest with a prerequisite becomes relevant only after that quest is ticked; the one farm-type quest is relevant only on its farm type; "A Curious Substance" cannot start before Fall 2, year 1, can on Fall 2, and after `complete` (non-repeatable) cannot again; Qi orders are closed while Ginger Island is locked.
- [ ] Reward lines for "A Dark Reagent" read ["1,000g", "+250 friendship with Wizard"]; every iOS `QuestsRelevanceTests` case ported (cite names).
- [ ] Two active orders with 3 and 6 days left sort 3 first; equal days put town before Qi.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out

(Implementer fills.)

Files: `…/quests/QuestsCatalog.kt` (new); test `app/src/test/…/quests/QuestsCatalogTest.kt`. About 500 lines.
