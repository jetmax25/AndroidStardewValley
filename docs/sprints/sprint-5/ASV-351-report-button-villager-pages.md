# ASV-351: Add the bar's Report button and show it on the villager, schedule and heart event pages

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | ASV-350 (`ANDROID.md`, catalog files, `ui/villagers` lane order) |

**Backlog:** `docs/sprints/BACKLOG.md` 10.1.2, widened by the plan review of #154 to the S4 pages (those are ASV-352); deleted from the backlog by the sprint-5 plan.
**Parity row:** `docs/parity/MATRIX.md` → Villagers grid + detail, Heart events, Schedules (ticked; parity gap)
**iOS reference (at `034ccf35`):** `Packages/CoreUI/Sources/CoreUI/Patterns/ReportableScreen.swift:5-8` (a screen names its `reportContext`, "<Screen>: <item>"); `Packages/AppShell/Sources/AppShell/AppShellCoordinator.swift:2822-2825` (`installReportButton` on every push, from `navigationController(_:willShow:)` at 2855); `Packages/MoreFeature/Sources/MoreFeature/FeedbackComposer.swift:286-321` (a right bar button titled "Report", accessibility label "Report incorrect info", id `report_incorrect_info`, appended after existing items, never twice; mail kind `.dataIssue`); contexts: `VillagerDetailViewController.swift:357-358` ("Villager: Abigail"), `ScheduleFeature.swift:82-83` ("Schedule: Abigail"), `EventDetailViewController.swift:188-189` ("Event: Abigail 2-heart"); `GiftDetailViewController.swift:95-96` conforms too but has no route (SVG-486, `ReportAndReviewTests.swift:127-130`); tests `AppShellTests/ReportAndReviewTests.swift:132-160`.

## Scope

- A shared bar action: `StardewBarTitle` (`ui/design/StardewHub.kt:30`) gains an optional trailing "Report" text button (content description "Report incorrect info", test tag `report_incorrect_info`), or a new `ui/design/StardewReportButton.kt` placed by the page beside its bar title; pick the smaller change and record it. It calls the shell's feedback composer (`LocalShellEnvironment.current.feedback`, as `ui/itemdetail/ItemDetailScreen.kt:86`) with `FeedbackKind.DATA_ISSUE` and the page's context, read at tap time. Catalog entry + golden; `ANDROID.md` note.
- Pages: `ui/villagers/VillagerDetailScreen.kt` ("Villager: <name>"), `ScheduleScreen.kt` ("Schedule: <name>"), `HeartEventScreen.kt` ("Event: <villager> <n>-heart"). No gift page: iOS's has no route, and a Gifts tile opens the item page, which already reports.
- The item page keeps its own in-body button (iOS's `ItemDetailFeature.swift:95` is deliberately not a `ReportableScreen`).

## Out of scope

- The S4 pages (ASV-352). Crops (S6).

## Acceptance criteria

- [x] `ReportButtonTest`: tapping Report on Abigail's page, her schedule and her 2-heart event sends contexts "Villager: Abigail", "Schedule: Abigail", "Event: Abigail 2-heart" to a fake composer (ports `ReportAndReviewTests.swift:132-160`); the button is announced "Report incorrect info".
- [x] Goldens: `component_report_button_light` (new); the villager page goldens that now show the button re-recorded and listed.
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| `StardewBarTitle` gains `onReport: (() -> Unit)? = null` (the smaller change for the pages: one argument each), and the button itself is a new public `StardewReportButton(onClick)` in `ui/design/StardewReportButton.kt` (both options of the Scope, combined). | A page (and ASV-352) passes one lambda and gets the button placed as iOS's right bar button; the button stays reusable and catalogued on its own. Null keeps every other bar exactly as it was (no other golden moved). |
| With a Report, the bar title is centred between two button-wide margins (a small `Layout`), not overlaid as the hub's "Cancel" is. | A long title ("Abigail — Schedule" at large text) would otherwise run under the button; iOS centres the title between bar items. |
| The button is drawn as iOS draws a bar button's title: "Report" in `callout` (Pixellari 16) capped at `BAR_BUTTON_MAXIMUM` (22), no shadow, in `tint`, at 60% while pressed; 44 dp minimum, no ripple; TalkBack "Report incorrect info", test tag `report_incorrect_info`. (Review round 1 of #198: first drawn in `body` uncapped, which at 200% outgrew the bar title.) | iOS's plain `UIBarButtonItem` titled "Report" with the full accessibility label and id (`FeedbackComposer.swift:286-321`), under the bar button appearance (`StardewTheme.swift:497-506`, GUIDELINES "bar", `ANDROID.md` bar caps). `StardewReportButtonTest` pins the cap. |
| The spoken label reuses `ItemDetailStrings.REPORT_INCORRECT_INFO` (read, not edited) through `StardewReportButtonMetric.LABEL`. | LANES "Shared files": ASV-351 reuses that string without editing the file. |
| `VillagersDependencies` gains `feedback: FeedbackComposer? = null`, set by `rememberVillagersDependencies` from the shell environment; the three pages show Report only when it is set. **Out of the ticket's Files line:** `…/ui/villagers/VillagersNavGraph.kt` (lane V's own file). | The villager pages get everything through `deps`; most screen tests build `deps` with no shell, and reading `LocalShellEnvironment` there would throw. Also in the PR body under "Out-of-ticket edits". |
| One shared `villagerReport(deps) { context }` (in `VillagerDetailScreen.kt`) returns the tap action and hosts the composer's `FeedbackAlertHost`; contexts live in each page's strings object (`reportContext`). | One wiring for three pages; the context is read on each tap (iOS `ReportContextProvider`). |
| The heart event page's Report is on the event page only; an id that falls back to the Heart Events list draws no Report. | iOS's events list is not a `ReportableScreen`. |
| `ReportButtonTest` drives the real shell (Villagers tab → Abigail → Schedule, Back → Events (6) → first row) on a farm. | Ports iOS's "reached the way a user reaches it"; the Events list shows no rows with no farm. |
| `NoMail`, a never-opened `FeedbackEnvironment`, sits beside `ReportButtonTest` for the villager detail golden's `deps`. | The golden must show the button, as the shell's page does. |

## Close-out

- `StardewBarTitle(screen, modifier, farm, onReport)` (`ui/design/StardewHub.kt`) and `StardewReportButton` (`ui/design/StardewReportButton.kt`): documented API for ASV-352: pass `onReport = { feedback.present(FeedbackKind.DATA_ISSUE, context) }` and place `FeedbackAlertHost(feedback)` on the page.
- Pages: `VillagerDetailScreen` ("Villager: <name>"), `ScheduleScreen` / `ScheduleList` ("Schedule: <name>"), `HeartEventScreen` / `HeartEventPage` ("Event: <villager> <n>-heart"). The item page keeps its in-body button.
- `StardewReportButtonTest` (review round 1): the button's width grows from 1x to the cap's scale (22 / 16) and is the same at 2x and 3x, so the word is capped at 22. Revert check: a cap of 24 fails it (89 px against 81).
- Review round 1 goldens: all 12 re-recorded and pixel-diffed against the round-0 files: on the 11 page goldens only the Report word's box changes (x 688-789, 34 px tall, 1625 px each); `component_report_button_light` changes the word and the titles, whose margins follow the now narrower button.
- `ReportButtonTest` also asserts no Report on Abigail's Heart Events list, and the schedule leg's route by `ShellNavigator.currentRoute()` (review round 1).
- `ReportButtonTest` passes: each leg has exactly one Report node, content description "Report incorrect info", role Button, and its tap starts one mail intent whose subject and body are `composer.message(DATA_ISSUE, "<context>")`'s (three intents in all).
- Goldens: new `component_report_button_light` (catalog "Report button", exact, text only). Re-recorded for the bar's button: `villager_detail_{light,dark}`, `villager_detail_marriage_{light,dark}`, `villager_detail_gift_menu_light`, `schedule_{light,dark}`, `schedule_alternatives_light`, `schedule_sheet_light`, `heart_event_detail_{light,dark}`; thresholds unchanged (the button is text, no sprite). Listed in `ANDROID.md`.
- Revert check: with the event context changed to "Event: Abigail", `ReportButtonTest` fails (subject "… Event: Abigail" vs "… Event: Abigail 2-heart"); restored.
- Validate command: `BUILD SUCCESSFUL in 5m 10s` (assembleDebug, testDebugUnitTest, verifyRoborazziDebug, lintDebug, performanceTest), then "Reference data ok", "missing 0", "guidedata check ok: 79 files match MANIFEST.json", "v4 id map and seed databases up to date".

Files: `…/ui/design/{StardewHub,StardewReportButton}.kt`, `…/ui/villagers/{VillagerDetailScreen,ScheduleScreen,HeartEventScreen,VillagersNavGraph}.kt`, `ComponentCatalog.kt`, `ComponentScreenshotTest.kt`, `docs/design-system/ANDROID.md`, `ReportButtonTest.kt` and `StardewReportButtonTest.kt` (new), `{VillagerDetail,Schedule,HeartEvent}ScreenshotTest.kt`, 12 goldens.
