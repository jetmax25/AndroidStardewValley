# ASV-625: Draw the three Glance widgets and open the right screen from a tap

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-620 (provider XML, intent filter), ASV-624 (snapshot, store, `WidgetTimelineLogic`, `WidgetDeepLink`; `WidgetReceivers.kt`), ASV-622 and ASV-604 (`ShellActivity.kt`, edited there first), ASV-602 (`openPro()`) |

**Parity row:** `docs/parity/MATRIX.md` → Widgets (Glance)
**iOS reference (at `034ccf35`):** `StardewValleyGuide/StardewGuideWidgets/SnapshotEntryView.swift` (whole), `StardewGuideWidgets.swift` (whole), `StardewValleyGuide/StardewValleyGuide/SceneDelegate.swift:40-100` (cold and warm launch), `Packages/AppShell/Sources/AppShell/AppShellRoute.swift`; tests `Packages/AppShell/Tests/AppShellTests/WidgetSnapshotWiringTests.swift` (routing cases).

Paths: `…/` = `app/src/main/java/com/pickledgames/stardewvalleyguide/`; `test/…/` = `app/src/test/java/com/pickledgames/stardewvalleyguide/`.

## Scope

**Widgets** (`…/widgets/StardewWidgets.kt`, the three `GlanceAppWidget`s; `WidgetContent.kt`, one composable per `WidgetEntryContent`). System fonts and `GlanceTheme` colours (follows light/dark). Collect the store's flow **inside** `provideContent` (a running Glance session does not re-run `provideGlance`), seeded by `store.read()`.

| Content | Text |
|---|---|
| NeedsApp | "SV Guide" / "Open SV Guide to set up this widget." |
| ProPlaceholder | "Pro" / "Unlock Pro to see this widget." |
| Birthdays | "Birthdays", date label; "No birthdays today." or each name with "Loves <gift>" (no line without a gift) |
| Locator | "Where is everyone"; "<date> · at <time> (set in Today) · Sunny-day schedule"; "No villagers to show yet." or rows name · place (place one line) |
| Perfection | "Perfection"; "<n>%" with a linear progress bar, or "Not tracked yet" |

The whole widget is one click target: `actionStartActivity` of `ACTION_VIEW WidgetDeepLink(content, kind)`, `setPackage(packageName)`, `FLAG_ACTIVITY_NEW_TASK or CLEAR_TOP or SINGLE_TOP`. No activity class is named, so the Sprint 9 release activity takes over by declaring the same intent filter and calling the same handler.

**Taps** (`…/ui/shell/ShellDeepLinks.kt`): `NavHostController.openDeepLink(link)`: selects the tab as the tab strip does (`popUpTo(start){saveState}`, `launchSingleTop`, `restoreState`) and pops it to its root; `today` → Today; `perfection` → Checklists then `ChecklistsHubRoute.Perfection.route`; `paywall` → `openPro()`.
Debug `ShellActivity`: read `intent.data` through `WidgetDeepLink.parse` in `onCreate` (only when `savedInstanceState == null`) and in `onNewIntent`; hold it as pending state; a `LaunchedEffect` placed after `StardewShell` opens it once. The notification tap (ASV-622) takes the same path.

**Files:** new `…/widgets/{StardewWidgets,WidgetContent}.kt`, `…/ui/shell/ShellDeepLinks.kt`; edited `…/widgets/WidgetReceivers.kt` (placeholder widgets replaced), `app/src/debug/java/com/pickledgames/stardewvalleyguide/ui/shell/ShellActivity.kt`; tests `test/…/widgets/{WidgetContentTest,WidgetScreenshotTest}.kt`, `test/…/ui/shell/ShellDeepLinksTest.kt`, `app/src/testDebug/java/com/pickledgames/stardewvalleyguide/ui/shell/ShellActivityDeepLinkTest.kt`; goldens `app/src/test/screenshots/widget_*.png`. About 450 lines.

## Out of scope

- iOS's Lock Screen families (`accessoryRectangular`, `accessoryCircular`): no Android phone equivalent. Widget preview images and pixel polish. Widget configuration screens. Pixel font in widgets (RemoteViews cannot load it).

## Acceptance criteria

- [ ] `WidgetContentTest` (`runGlanceAppWidgetUnitTest`): every row of the table, with exact texts, a clickable root, and the store's new value redrawing. Fails if a Pro widget shows data to a free user.
- [ ] `WidgetContentTest.tapsDeepLinkIntoTheMatchingScreen`: the intent built for each content/kind has iOS's URL, the package set and no component.
- [ ] `ShellDeepLinksTest` ports `todayAndPerfectionRoutesLandOnTheirScreens` (from a pushed screen: Today at its root; Perfection over the Checklists hub) and `aStardewguideLinkGoesToTheRouter` (paywall → the Pro route on Explore).
- [ ] `ShellActivityDeepLinkTest`: a cold start with `stardewguide://perfection` lands on Perfection; `onNewIntent` with `stardewguide://today` returns to Today; a recreation does not replay the link; a `stardewguide` view intent with the package set resolves to `ShellActivity`.
- [ ] Goldens: each widget state rendered through `GlanceRemoteViews` → `RemoteViews.apply` under Robolectric, light (Birthdays with a name, Locator, Perfection 42%, placeholder, needs-app). If this cannot render the same on Mac and Linux CI, record why, drop the goldens and keep the semantics tests; the exit demo then holds the screenshots.
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Implicit intent limited to the app's package, not a named activity. | Survives the cut-over without touching the widgets. |
| One resizable size per widget, no responsive variants. | Alpha; iOS ships one home size each. |
| Text only, no SF Symbol stand-ins. | Alpha; icons are polish. |

## Close-out

(Implementer fills: commands run with their result lines, tests added, screenshots, anything left.)
