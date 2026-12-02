# ASV-265: Give the row a control slot inside its glass, and move the bundle screen's Details button into it

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | ASV-212 |

**Parity row:** `docs/parity/MATRIX.md` → Community Center (remixed, Joja, shopping list, slots)
**iOS reference (at `034ccf35`):** `Packages/CoreUI/Sources/CoreUI/Components/StardewRow.swift:400-430` (`StardewRowCell.accessory`: a control inside the glass before the arrow, under the title at the accessibility sizes, SVG-174 / SVG-150; the row stays the one VoiceOver stop unless `accessoryIsTheStop`), `:807-818` (`placeAccessory`); `Packages/CommunityCenterFeature/Sources/CommunityCenterFeature/ItemInfoDetailViewController.swift:220-231` (Details in the slot, the row's custom action "Details"), `:270-282` (`detailsButton`: `.plain()`, `body`, 44 pt minimum); `CommunityCenterFeature.swift:84-93` (`makeBundleDetail(name:)` reads the service's records only: search opens the standard bundle); `CommunityCenterListViewController.swift:309` (the list pushes the bundle it shows).

Follow-up from the review of PR #139 (ASV-212): the bundle screen drew "Details" beside the row, outside its glass, as a second TalkBack stop ("Details for …").

## Scope

- `ui/design/StardewRow.kt`: `StardewRowControl(actionLabel, onAction, content)` and `StardewRowControl.button(title, onClick)` (a plain titled button: no fill, `body`, 44 dp minimum); `StardewRow(control = …)`, default null. The control sits inside the glass after any figure and before the mark, and on its own line under the title at the accessibility text sizes. The row stays one TalkBack stop; the control adds its custom action after the box's "Mark done". Existing callers and their goldens do not change.
- `ui/checklists/communitycenter/BundleScreen.kt`: the row uses the slot with `StardewRowControl.button("Details")`; the separate "Details for …" stop is gone (`CommunityCenterStrings.detailsFor` removed). `BundleScreen(standardSet = true)` reads the standard records on any farm.
- `CommunityCenterRoutes.kt`: `standardBundle(tab, name)` → `tab/<key>/bundle-record/{name}`, the bundle screen over the standard records. `ChecklistsNavGraph.searchRoute`: a bundle search result opens it (iOS `makeBundleDetail`).
- Catalog sample "Row, control" and "Row, control, large text" (`// ASV-265` blocks) with goldens; a line in `docs/design-system/ANDROID.md`.
- ASV-212's Decisions rows 1 and 3 describe iOS correctly.

Files: `app/src/main/java/…/ui/design/StardewRow.kt`, `…/ui/checklists/communitycenter/BundleScreen.kt`, `…/ui/checklists/communitycenter/CommunityCenterRoutes.kt`, `…/ui/checklists/communitycenter/CommunityCenterStrings.kt`, `…/ui/checklists/ChecklistsNavGraph.kt`, `app/src/debug/…/ui/design/catalog/ComponentCatalog.kt`, `app/src/testDebug/…/ui/design/catalog/ComponentScreenshotTest.kt`, `app/src/test/…/ui/design/StardewRowControlTest.kt`, `app/src/test/…/ui/checklists/communitycenter/BundleScreenTest.kt`, goldens `cc_bundle_*`, `component_row_control_*`, `docs/design-system/ANDROID.md`, `docs/sprints/sprint-4/ASV-212-bundle-screen.md`, `docs/sprints/sprint-4/README.md`.

## Out of scope

- `accessoryIsTheStop` (iOS More's Sound switch, the control as the stop): no Android caller yet.
- Moving the box and sprite onto a line above the title at the accessibility sizes (iOS SVG-174 fix round 2): a row-wide change to every caller's goldens.

## Acceptance criteria

- [x] `StardewRowControlTest`: the row is one TalkBack stop (no child node) with "Mark done" then "Details"; the action runs the control only; a tap on the control runs it and not the row, a tap on the title runs the row; no control and no extra action by default; beside the title at the default size, on a line of its own at twice the font scale.
- [x] `BundleScreenTest`: a row's actions are "Mark done", "Details", with no "Details" node of its own; the Details action and a tap on the button open the item without a check-off; on a Remixed farm the Spring Crops search result opens `bundle-record/…` with the standard four items and no pick note, while the list's route opens the remixed six; the ASV-212 criteria still hold.
- [x] Goldens: `cc_bundle_{light,dark}`, `cc_bundle_remixed_pick_note_light` re-recorded (Details inside the glass); new `component_row_control_{light,dark}`, `component_row_control_large_text_light`. No other golden changed.
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| The slot is a `StardewRowControl` (action label, action, content), not a bare composable lambda. | The row clears its children's semantics, so a control is only reachable through a custom action; bundling the two means a caller cannot add a control TalkBack cannot reach. |
| The parameter is `control`, not `accessory`. | `StardewRow` already has `accessory: StardewRowAccessory` (iOS `StardewRowContent.Accessory`, the mark); iOS uses the one word for both. |
| Search opens a new route `bundle-record/{name}` rather than a query argument on `bundle/{name}`. | A query argument would change `ShellNavigator.currentRoute()`'s output for every existing bundle route; a separate path keeps `bundle/{name}` as it was. |
| The standard records are read by passing the farm with Remixed off to `CommunityCenterRooms.rooms`. | Same rooms, keys and order as a Standard farm (iOS `rooms` returns the records when not remixed), with no change to `CommunityCenterRooms`. |
| `CommunityCenterStrings.detailsFor` removed. | The button is no longer a TalkBack stop, so nothing reads its name (on iOS too the row is the element). |
| Tests outside the Files line updated for the new search route: `SearchRoutingTest`, `ShellActivityTest` (`tab/Checklists/bundle-record/Dye Bundle`), `ChecklistsNavGraphTest` (one round-trip case). | Their expected route for a bundle search result changed with the behaviour. |
| The sprint README row is added here. | The dispatch asked for it (PROCESS "Shared status files" otherwise leaves it to the orchestrator). |

## Close-out

- Validate command (JDK 21): `BUILD SUCCESSFUL in 3m 15s`, `Reference data ok. 830 image names checked…`, `missing 0`, `guidedata check ok: 79 files match MANIFEST.json`, `v4 id map and seed databases up to date`.
- `recordRoborazziDebug --tests '*BundleScreenshotTest' --tests '*ComponentScreenshotTest'`: only `cc_bundle_{light,dark}`, `cc_bundle_remixed_pick_note_light` changed; `component_row_control_{light,dark}`, `component_row_control_large_text_light` added.
- Tests added: `StardewRowControlTest` (5); `BundleScreenTest` +3 (one stop with Mark done then Details, Details action and tap, remixed search opens the standard record); existing Details tests now tap the button inside the row.
- Left: `accessoryIsTheStop` and the box/sprite line above the title at AX sizes (Out of scope).
