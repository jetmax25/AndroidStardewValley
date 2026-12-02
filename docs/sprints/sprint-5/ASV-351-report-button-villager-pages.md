# ASV-351: Add the bar's Report button and show it on the villager, schedule, heart event and gift pages

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-350 (`ANDROID.md`, catalog files, `ui/villagers` lane order) |

**Backlog:** `docs/sprints/BACKLOG.md` 10.1.2, widened by the plan review of #154 to the S4 pages (those are ASV-352); deleted from the backlog by the sprint-5 plan.
**Parity row:** `docs/parity/MATRIX.md` → Villagers grid + detail, Heart events, Schedules, Gifts (ticked; parity gap)
**iOS reference (at `034ccf35`):** `Packages/CoreUI/Sources/CoreUI/Patterns/ReportableScreen.swift:5-8` (a screen names its `reportContext`, "<Screen>: <item>"); `Packages/AppShell/Sources/AppShell/AppShellCoordinator.swift:2822-2825` (`installReportButton` on every push, from `navigationController(_:willShow:)` at 2855); `Packages/MoreFeature/Sources/MoreFeature/FeedbackComposer.swift:286-321` (a right bar button titled "Report", accessibility label "Report incorrect info", id `report_incorrect_info`, appended after existing items, never twice; mail kind `.dataIssue`); contexts: `VillagerDetailViewController.swift:357-358` ("Villager: Abigail"), `ScheduleFeature.swift:82-83` ("Schedule: Abigail"), `EventDetailViewController.swift:188-189` ("Event: Abigail 2-heart"), `GiftDetailViewController.swift:95-96` ("Gift: Abigail"); tests `AppShellTests/ReportAndReviewTests.swift:132-160`.

## Scope

- A shared bar action: `StardewBarTitle` (`ui/design/StardewHub.kt:30`) gains an optional trailing "Report" text button (content description "Report incorrect info", test tag `report_incorrect_info`), or a new `ui/design/StardewReportButton.kt` placed by the page beside its bar title; pick the smaller change and record it. It calls the shell's feedback composer (`LocalShellEnvironment.current.feedback`, as `ui/itemdetail/ItemDetailScreen.kt:86`) with `FeedbackKind.DATA_ISSUE` and the page's context, read at tap time. Catalog entry + golden; `ANDROID.md` note.
- Pages: `ui/villagers/VillagerDetailScreen.kt` ("Villager: <name>"), `ScheduleScreen.kt` ("Schedule: <name>"), `HeartEventScreen.kt` ("Event: <villager> <n>-heart"), and the gifts-for-one-villager page if Android has one (S3 `gifts.villager`; "Gift: <villager>"; if there is none, record it).
- The item page keeps its own in-body button (iOS's `ItemDetailFeature.swift:95` is deliberately not a `ReportableScreen`).

## Out of scope

- The S4 pages (ASV-352). Crops (S6).

## Acceptance criteria

- [ ] `ReportButtonTest`: tapping Report on Abigail's page, her schedule and her 2-heart event sends contexts "Villager: Abigail", "Schedule: Abigail", "Event: Abigail 2-heart" to a fake composer (ports `ReportAndReviewTests.swift:132-160`); the button is announced "Report incorrect info".
- [ ] Goldens: `component_report_button_light` (new); the villager page goldens that now show the button re-recorded and listed.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| | |

## Close-out

(Implementer fills.) Files: the bar/button file in `…/ui/design/`, `…/ui/villagers/{VillagerDetailScreen,ScheduleScreen,HeartEventScreen}.kt` (and the gifts page if any), catalog files, `ANDROID.md`, tests, goldens. About 300 lines.
