# ASV-253: Build the quest and special-order page

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-252 (`QuestsRoutes.kt`, `ActiveOrdersSection.kt`) |

**Parity row:** `docs/parity/MATRIX.md` → Quests + special orders
**iOS reference (at `034ccf35`):** `Packages/QuestsFeature/Sources/QuestsFeature/QuestsViews.swift:189-254` (`QuestDetailView`, `QuestDetailContent`); `QuestsFeature.swift:177-197`; `AppShellCoordinator.swift:2192-2197` (search: unknown id → the Quests list).

## Scope

- `app/src/main/java/com/pickledgames/stardewvalleyguide/ui/quests/QuestDetailScreen.kt`: title (`screenTitle`, heading); "Completed" box when toggleable; the active card (`ActiveOrdersSection`) or a "Start" `StardewButton` when `canStart`; plank "About" + fact card; plank "Requirements" + item rows (hidden while active); plank "Rewards" + reward lines fact card + reward item rows (open the item on the same tab).
- `ui/quests/QuestsRoutes.kt`: `quest/{id}` (every tab) renders it; an id neither table holds shows the Quests list.

## Out of scope

- "Add to to-do" (S6).

## Acceptance criteria

- [ ] `QuestDetailScreenTest`: "A Dark Reagent" shows "Bring the Wizard a void essence" opening `item/(O)769`; "A Curious Substance" on Fall 2 shows Start; tapping it shows the card "A Curious Substance, Town board · 6 days left, Due Fall 8, year 1" and hides Requirements; search result `quest:a-curious-substance` from Explore lands here on the Explore tab.
- [ ] Goldens `quest_detail_{light,dark}` (A Dark Reagent), `quest_detail_active_light`.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out

(Implementer fills.)

Files: `…/ui/quests/QuestDetailScreen.kt` (new), `…/ui/quests/QuestsRoutes.kt`; tests `app/src/test/…/ui/quests/{QuestDetailScreenTest,QuestDetailScreenshotTest}.kt`, goldens. About 300 lines.
