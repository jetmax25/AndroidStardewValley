# ASV-252: Build the Quests list and the two special-order boards

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-240, ASV-242, ASV-243, ASV-250 |

**Parity row:** `docs/parity/MATRIX.md` → Quests + special orders
**iOS reference (at `034ccf35`):** `Packages/QuestsFeature/Sources/QuestsFeature/QuestsViews.swift:38-104` (`QuestsButton`, `QuestItemRows`, `ActiveOrdersSection`), 108-150 (`QuestsListView`, `QuestsListHeader`), 154-185 (board list); `QuestsFeature.swift:113-175` (bar titles with farm, re-read on appear); tests `QuestsScreenTests.swift`.

## Scope

- `app/src/main/java/com/pickledgames/stardewvalleyguide/ui/quests/QuestsListScreen.kt`: `StardewTrackerList` (ASV-242) with plank "Story quests", pinned header = "Active special orders" plank and one block per active card (`StardewFactCard` with the card's spoken label, its requirement rows, then `StardewButton`s "Complete" and "Remove"), then the two board rows (open `quests/orders/{town|qi}`); rows open `quest/{id}`.
- `ui/quests/SpecialOrdersListScreen.kt`: the board's tracker with that board's active cards pinned.
- `ui/quests/ActiveOrdersSection.kt`: shared by both lists and the detail (ASV-253).
- `ui/quests/QuestsRoutes.kt`: `quests` and `quests/orders/{board}` render these.

## Out of scope

- The quest page (ASV-253).

## Acceptance criteria

- [ ] `QuestsListScreenTest`: plank "Story quests, 0 of 54"; board row "Town special orders · 0 of 18 done" opens `tab/Checklists/quests/orders/town` with plank "Town special orders, 0 of 18"; with an active order stored, "Complete" ticks it and the card leaves both lists; "Remove" clears it without ticking.
- [ ] Goldens `quests_list_{light,dark}`, `quests_list_active_light` (one active order), `quests_board_town_light`.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out

(Implementer fills.)

Files: `…/ui/quests/{QuestsListScreen,SpecialOrdersListScreen,ActiveOrdersSection}.kt` (new), `…/ui/quests/QuestsRoutes.kt`; tests `app/src/test/…/ui/quests/{QuestsListScreenTest,QuestsScreenshotTest}.kt`, goldens. About 450 lines.
