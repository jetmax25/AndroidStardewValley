# ASV-339: Tidy the sprint-4 comments, dead token, warnings, golden notes, row "Details" style and saved list ids

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-330 (`ChecklistsNavGraph.kt`), ASV-337 (shopping-list goldens), ASV-338 (`CommunityCenterScreen.kt`, `ShoppingListScreen.kt`) |

**Backlog:** `docs/sprints/BACKLOG.md` 9.3.3, 9.3.4, 9.3.5, 9.3.6, 9.3.7, 9.3.10 (deleted from the backlog by the sprint-5 plan).
**Parity row:** — (tidy on ticked rows)
**iOS reference (at `034ccf35`):** row "Details" text: `Packages/CoreUI/Sources/CoreUI/` `StardewRow` (body style, no text shadow); saved list ids: each S5 feature's frozen `listID` (LANES "Persisted names").

## Scope

- 9.3.3: `ui/design/StardewRow.kt:167`: the row's "Details" text uses `StardewTextStyle.Body` (no shadow); re-record the 6 affected goldens (named in the PR).
- 9.3.4 KDoc: `ui/checklists/ChecklistsNavGraph.kt:175` (add `bundle-record/{name}`), `:222` wording; `extras/BooksModels.kt:230, 363`, `extras/RaccoonModels.kt:244, 362` (a page model uses the page's own scope); `today/FarmTodayDataSource.kt` (special orders in the loader's order); `ui/checklists/communitycenter/ShoppingListScreen.kt:72-73`; `testing/RoomTestDb.kt:27`.
- 9.3.5: `CommunityCenterScreen.kt:119` (always-true `&& current != null`), `:92` long line; `CommunityCenterStrings.SHOPPING_ROW` points at `SHOPPING_TITLE`.
- 9.3.6: remove `StardewNamedSize.Stats.qualityIcon` (`ui/design/StardewNamedSizes.kt:51`).
- 9.3.7: `test/…/ui/extras/RaccoonScreenshotTest.kt:34-35`: the doc says what `raccoon_request_light.png` shows (or the shot is taller so it reaches the rewards group; pick and record).
- 9.3.10: `ui/design/ListDisplayOptions.kt:76-78`: the saved-id record adds `communityCenter.joja` and every S5 id (LANES "Persisted names": `monsters.goals`, `monsters.all`, `skills.mastery`, `achievements`, `equipment.weapons|rings|boots|hats|trinkets`, `perfection.stardrops`, `perfection.shipping`).

## Out of scope

- Behaviour changes (none: comments, a dead token, a text style).

## Acceptance criteria

- [ ] No compiler warning at `CommunityCenterScreen.kt` for the removed condition; `grep -rn qualityIcon app/src` finds nothing.
- [ ] The 6 re-recorded goldens listed in the PR; no other golden changes.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| | |

## Close-out

(Implementer fills.) Files: as listed in Scope; 6 goldens. About 150 lines.
