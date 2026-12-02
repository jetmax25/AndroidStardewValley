# ASV-252: Build the Quests list and the two special-order boards

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | ASV-240, ASV-242, ASV-243, ASV-250 |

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

- [x] `QuestsListScreenTest`: plank "Story quests, 0 of 54"; board row "Town special orders · 0 of 18 done" opens `tab/Checklists/quests/orders/town` with plank "Town special orders, 0 of 18"; with an active order stored, "Complete" ticks it and the card leaves both lists; "Remove" clears it without ticking.
- [x] Goldens `quests_list_{light,dark}`, `quests_list_active_light` (one active order), `quests_board_town_light`.
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| The hub route and `quests/orders/{board}` sit in one nested graph `tab/Checklists/quests/group`; its back-stack entry holds a `QuestsSourceHolder` ViewModel whose `viewModelScope` is the one shared `QuestsSource`'s scope (`rememberQuestsSource`, KDoc'd). The models are per visit (`rememberCoroutineScope`). | Review note: one source per quests screen group, cancelled when the group closes, never rebuilt per recomposition or visit. Navigation adds the graph entry as parent whether the hub row or a board route is pushed, and pops it with the group's last screen. A per-visit model re-reads the saved choices on each appearance, as iOS `viewWillAppear` reloads its menu. |
| Out-of-ticket edits: `ShellNavigator.backStackEntry(route)` (`ui/shell/StardewShell.kt`) and `ChecklistsDependencies.backStackEntry` (default `{ null }`, wired in `rememberChecklistsDependencies`; `ui/checklists/ChecklistsNavGraph.kt`). | A destination cannot reach its parent graph's entry without the `NavController`, which only the shell holds. Outside the shell (screen tests, goldens) the source falls back to the screen's own entry. |
| `ui.quests.QuestsStrings` (ASV-240 placeholder) renamed `QuestsScreenStrings` (only `TITLE`). | Review note: no two same-named `QuestsStrings`; renaming in `QuestsRoutes.kt` keeps ASV-248's `quests/QuestsStrings.kt` untouched. |
| An unknown board in `quests/orders/{board}` shows Coming soon "Quests". | Only `town` and `qi` exist; nothing else links there. |
| The board list draws no pinned header while its board has no order under way. | iOS `SpecialOrdersHeader` pads vertically 0 when empty, so nothing shows. |
| `quests_board_town_light` is shot on Fall 2, year 1 (the other three on a new farm's Spring 1). | On Spring 1 the town board is closed, so "Relevant now" leaves only the empty state; Fall 2 shows its rows. |
| A requirement row's sprite is the item's `spriteKey`, else its graph name (iOS `deps.sprite(id, name)`); writes run through `launchEdit` from `ui/villagers` (PR #122 has not merged). | Same lookup as Cooking / Today; review note on `launchEdit`. |

## Close-out

- New: `ui/quests/{QuestsListScreen,SpecialOrdersListScreen,ActiveOrdersSection}.kt`; `QuestsRoutes.kt` registers both screens once, in the nested graph. Tests `QuestsListScreenTest` (5), `QuestsScreenshotTest` (4 goldens).
- Search text is `rememberSaveable`; countdown text comes only from `SpecialOrderCountdown.text` (via `QuestsCatalog.activeCards`); the active card is `StardewFactCard` with the card's `accessibilityLabel` as `spokenLabel`.
- Out of scope, untouched: the quest page (`quest/{id}` stays Coming soon until ASV-253, which can read the group's source through `rememberQuestsSource`).

Files: `…/ui/quests/{QuestsListScreen,SpecialOrdersListScreen,ActiveOrdersSection}.kt` (new), `…/ui/quests/QuestsRoutes.kt`; tests `app/src/test/…/ui/quests/{QuestsListScreenTest,QuestsScreenshotTest}.kt`, goldens. About 450 lines.
