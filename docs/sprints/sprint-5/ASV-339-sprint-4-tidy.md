# ASV-339: Tidy the sprint-4 comments, dead token, warnings, golden notes, row "Details" style and saved list ids

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | ASV-330 (`ChecklistsNavGraph.kt`), ASV-337 (shopping-list goldens), ASV-338 (`CommunityCenterScreen.kt`, `ShoppingListScreen.kt`) |

**Backlog:** `docs/sprints/BACKLOG.md` 9.3.3, 9.3.4, 9.3.5, 9.3.6, 9.3.7, 9.3.10 (deleted from the backlog by the sprint-5 plan).
**Parity row:** — (tidy on ticked rows)
**iOS reference (at `034ccf35`):** row "Details" text: `Packages/CommunityCenterFeature/Sources/CommunityCenterFeature/ItemInfoDetailViewController.swift:269-280` (`detailsButton`, `useStardewFont(.body)`) and `Packages/CoreUI/Sources/CoreUI/Foundation/StardewFontBindings.swift:179-182` (`applyStardewTitle`; body style, no text shadow); saved list ids: each S5 feature's frozen `listID` (LANES "Persisted names").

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

- [x] No compiler warning at `CommunityCenterScreen.kt` for the removed condition; `grep -rn "Stats.qualityIcon\|qualityIcon: Dp" app/src` finds nothing (narrowed: see Decisions; `FishingModel`'s live `qualityIcon` field stays).
- [x] The 6 re-recorded goldens listed in the PR; no other golden changes.
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| 9.3.7: fix the doc, not the shot. `RaccoonScreenshotTest`'s KDoc now says `raccoon_request_light.png` shows the Done box, the first slot and the top of the second, and that the rewards group is checked by `RaccoonModelsTest`. | Keeps "no other golden changes" (the 6 row goldens only); a taller shot would add a seventh re-record for no new pixel rule. |
| `grep -rn qualityIcon app/src` still finds `FishingModel.FishStatRow.qualityIcon` (a live per-row star name, with `FishDetailScreen` and `FishingModelTest`). Read the criterion as "the dead token is gone": `grep -rn "qualityIcon: Dp\|Stats.qualityIcon" app/src` finds nothing. | The fishing field is a different, used property; renaming it is a behaviour-neutral change outside this ticket's files. |
| Some ticket line numbers predate ASV-330/338, so the edits went to the current lines: `ChecklistsNavGraph.kt:196` route list and `:256` search-route wording (moved by ASV-330); `CommunityCenterScreen.kt:122` condition and `:92` long line. `ShoppingListScreen.kt`'s lines did not move (ASV-338 touched only 243 and beyond): the key note is the KDoc at `:72-73`. | Carry-over from the ASV-338 review: use current lines. |
| `ChecklistsNavGraph.kt`: PR #184 (ASV-311, open) rewrites lines 259-263 of the `searchRoute` KDoc. This ticket changes only line 256 of that block (the bundle wording) and the every-tab route list at 196, so the two hunks do not overlap. | Carry-over: avoid #184's lines while it is open. |
| `ShoppingListScreen` "key note" (KDoc `:72-73`): it said the rooms key on the farm's id and Remixed setting "as the Community Center list's", but that list also keys on the route (`showsJoja`, `CommunityCenterScreen.kt:94`); it now says so and that this screen has no Joja branch. The inline comment at `:84-86` also gained the Remixed key it omitted. | 9.3.4's "key note", read against the code (fixed after the #193 review). |
| `RoomTestDb.kt`: line 27 now says the rule owns and stops the database, Room's thread and its scopes (the screen is the Compose rule's, disposed first), and the "as Sprint 3's `VillagerDetailScreenTest` does by hand" clause now says the villager tests drained by hand until ASV-336 moved them onto the rule. | 9.3.4 and the carry-over at `:34-35`. |
| `ListDisplayOptions.kt` id record: grouped by sprint, adds `communityCenter.joja` and every S5 id taken from the tree's `LIST_ID` consts and `EquipmentCollection.listId` (`monsters.goals`, `monsters.all`, `skills.mastery`, `achievements`, `equipment.weapons|rings|boots|hats|trinkets`, `perfection.stardrops`, `perfection.shipping`); notes Compare weapons saves none (LANES "Persisted names"). | 9.3.10 and the carry-over: list every S5 id exactly. |
| `CommunityCenterStrings.SHOPPING_ROW = SHOPPING_TITLE` (declared after it). | 9.3.5: point at the title instead of repeating its words. |

## Close-out

Files: `ui/design/StardewRow.kt` (the plain "Details" button draws `StardewTextStyle.Body`, no shadow), `ui/design/StardewNamedSizes.kt` (`Stats.qualityIcon` removed), `ui/design/ListDisplayOptions.kt` (saved-id record), `ui/checklists/ChecklistsNavGraph.kt` (KDoc), `ui/checklists/communitycenter/{CommunityCenterScreen,CommunityCenterStrings,ShoppingListScreen}.kt`, `extras/{BooksModels,RaccoonModels}.kt` (page-model scope KDoc), `today/FarmTodayDataSource.kt` (special orders in `specialOrderRows`' order), `test/…/testing/RoomTestDb.kt`, `test/…/ui/extras/RaccoonScreenshotTest.kt` (KDoc only). No behaviour change.

Goldens re-recorded (exactly 6, `recordRoborazziDebug` changed no others): `cc_bundle_light.png`, `cc_bundle_dark.png`, `cc_bundle_remixed_pick_note_light.png`, `component_row_control_light.png`, `component_row_control_dark.png`, `component_row_control_large_text_light.png`.

Evidence: `CommunityCenterScreen.kt:122` reads `if (showsJoja) {` and compiles (Kotlin 2 smart-casts `current` from `showsJoja`); no `w:` line for the file. `grep -rn "Stats.qualityIcon\|qualityIcon: Dp" app/src` finds nothing. Validate command green (see PR).
