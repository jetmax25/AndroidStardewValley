# ASV-253: Build the quest and special-order page

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | ASV-252 (`QuestsRoutes.kt`, `ActiveOrdersSection.kt`) |

**Parity row:** `docs/parity/MATRIX.md` → Quests + special orders
**iOS reference (at `034ccf35`):** `Packages/QuestsFeature/Sources/QuestsFeature/QuestsViews.swift:189-254` (`QuestDetailView`, `QuestDetailContent`); `QuestsFeature.swift:177-197`; `AppShellCoordinator.swift:2192-2197` (search: unknown id → the Quests list).

## Scope

- `app/src/main/java/com/pickledgames/stardewvalleyguide/ui/quests/QuestDetailScreen.kt`: title (`screenTitle`, heading); "Completed" box when toggleable; the active card (`ActiveOrdersSection`) or a "Start" `StardewButton` when `canStart`; plank "About" + fact card; plank "Requirements" + item rows (hidden while active); plank "Rewards" + reward lines fact card + reward item rows (open the item on the same tab).
- `ui/quests/QuestsRoutes.kt`: `quest/{id}` (every tab) renders it; an id neither table holds shows the Quests list.

## Out of scope

- "Add to to-do" (S6).

## Acceptance criteria

- [x] `QuestDetailScreenTest`: "A Dark Reagent" shows "Bring the Wizard a void essence" opening `item/(O)769`; "A Curious Substance" on Fall 2 shows Start; tapping it shows the card "A Curious Substance, Town board · 6 days left, Due Fall 8, year 1" and hides Requirements; search result `quest:a-curious-substance` from Explore lands here on the Explore tab.
- [x] Goldens `quest_detail_{light,dark}` (A Dark Reagent), `quest_detail_active_light`.
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| `rememberQuestsSource` now remembers the `QuestsSourceHolder` itself (fetched once with `ViewModelProvider(owner.viewModelStore, QuestsSourceHolder.Factory)`), not the owner, and its KDoc says so. | Review note on #135: `viewModel(owner)` on every recomposition reads the group entry's store, and Navigation throws once that entry is destroyed while the page animates out. Same file the ticket edits (`QuestsRoutes.kt`). |
| The page reads the group's source when pushed over the Quests lists on Checklists, else its own entry's (no group on the stack: another tab, a search result). | Binding note; `quest/{id}` stays per tab, outside the group (A11). |
| An unknown id renders `QuestsListScreen` on the page's own tab, keeping the route `quest/{id}`. | iOS pushes `makeQuestsScreen(on: nav)` in place of the detail (`AppShellCoordinator.swift:2192-2197`); mirrors the museum detail's fallback (ASV-216). |
| While the tables load, the page draws the backdrop alone; until progress is read, the title alone. | Same as the lists (nothing before `isLoaded`); avoids flashing the Quests list for a valid id. |
| No write pops the page (box, Start, Complete, Remove stay on it), so no `rememberToggleThenGoBack`. | iOS `QuestDetailContent` reloads in place after each write. |

## Close-out

- `QuestDetailScreen.kt` (new) ports iOS `QuestDetailContent`; `QuestsRoutes.kt` puts it on `quest/{id}` on every tab, with the Quests list for an unknown id.
- `QuestDetailScreenTest` (7 tests, `RoomTestDb`): the three criteria plus unknown id → list, the Completed box writes, reward lines, and popping the whole group while the page is on top.
- Goldens `quest_detail_light`, `quest_detail_dark`, `quest_detail_active_light` recorded (no threshold changes).
- Follow-up (not in this diff): the "Deliver an ectoplasm" and "Recipe: Mini-Obelisk" rows draw no sprite (the row-sprite lookup from ASV-252, `rememberQuestItemSprite`, finds none for them; the story list's golden shows the same).

Files: `…/ui/quests/QuestDetailScreen.kt` (new), `…/ui/quests/QuestsRoutes.kt`; tests `app/src/test/…/ui/quests/{QuestDetailScreenTest,QuestDetailScreenshotTest}.kt`, goldens. About 300 lines.
