# ASV-625: Draw the three Glance widgets and open the right screen from a tap

| Status | Layer | Depends on |
|--------|-------|------------|
| done (#404) | ui | ASV-620 (provider XML, intent filter), ASV-624 (snapshot, store, `WidgetTimelineLogic`, `WidgetDeepLink`; `WidgetReceivers.kt`), ASV-622 and ASV-604 (`ShellActivity.kt`, edited there first), ASV-602 (`openPro()`) |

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

**Files:** new `…/widgets/{StardewWidgets,WidgetContent}.kt`, `…/ui/shell/ShellDeepLinks.kt`; edited `…/widgets/WidgetReceivers.kt` (placeholder widgets replaced), `app/src/debug/java/com/pickledgames/stardewvalleyguide/ui/shell/ShellActivity.kt`, `…/ui/shell/StardewShell.kt` and `test/…/ui/shell/FarmSwitchPopTest.kt` (the two older switch faults), `app/src/main/res/values/strings.xml` (`widget_needs_app` removed); deleted `test/…/widgets/PlaceholderWidgetTest.kt` (its placeholder is gone); new `test/…/widgets/WidgetFixtures.kt`, `test/…/ui/design/NoRippleSourceTest.kt` (Glance exemption), `app/src/main/res/xml/widget_locator.xml` (minimum height), new `test/…/widgets/WidgetSizeTest.kt`; tests `test/…/widgets/{WidgetContentTest,WidgetScreenshotTest}.kt`, `test/…/ui/shell/ShellDeepLinksTest.kt`, `app/src/testDebug/java/com/pickledgames/stardewvalleyguide/ui/shell/ShellActivityDeepLinkTest.kt`; goldens `app/src/test/screenshots/widget_*.png`. About 450 lines.

## Out of scope

- iOS's Lock Screen families (`accessoryRectangular`, `accessoryCircular`): no Android phone equivalent. Widget preview images and pixel polish. Widget configuration screens. Pixel font in widgets (RemoteViews cannot load it).

## Acceptance criteria

- [x] `WidgetContentTest` (`runGlanceAppWidgetUnitTest`): every row of the table, with exact texts, a clickable root, and the store's new value redrawing. Fails if a Pro widget shows data to a free user.
- [x] `WidgetContentTest.tapsDeepLinkIntoTheMatchingScreen`: the intent built for each content/kind has iOS's URL, the package set and no component.
- [x] `ShellDeepLinksTest` ports `todayAndPerfectionRoutesLandOnTheirScreens` (from a pushed screen: Today at its root; Perfection over the Checklists hub) and `aStardewguideLinkGoesToTheRouter` (paywall → the Pro route on Explore).
- [x] `ShellActivityDeepLinkTest`: a cold start with `stardewguide://perfection` lands on Perfection; `onNewIntent` with `stardewguide://today` returns to Today; a recreation does not replay the link; a `stardewguide` view intent with the package set resolves to `ShellActivity`.
- [x] Goldens: each widget state rendered through `GlanceRemoteViews` → `RemoteViews.apply` under Robolectric, light (Birthdays with a name, Locator, Perfection 42%, placeholder, needs-app). If this cannot render the same on Mac and Linux CI, record why, drop the goldens and keep the semantics tests; the exit demo then holds the screenshots.
- [x] Validate command green (`.claude/sprint-config.json`): CI run 51484936385 passed on `7ac5ff9d`, the head merged as #404 (ticked at the sprint close).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Implicit intent limited to the app's package, not a named activity. | Survives the cut-over without touching the widgets. |
| One resizable size per widget, no responsive variants. | Alpha; iOS ships one home size each. |
| Text only, no SF Symbol stand-ins. | Alpha; icons are polish. |
| An unknown `stardewguide` host still opens Today; only other schemes, other actions and redelivery from Recents do nothing. | `WidgetDeepLink.parse` (ASV-624) and iOS `AppShellRoute` do this. |
| A link intent flagged `LAUNCHED_FROM_HISTORY` is ignored. | Reopening from Recents after Back redelivers the old intent with no saved state, so it would replay. |
| The widgets' words are `WidgetStrings`; the `widget_needs_app` resource is removed. | One place, built at display time (ASV-668). |
| The shell drops Today's held screens when Today's root is shown after another tab, by restoring and popping them. | Fixes both older faults: an old farm's page returning after a switch made on a Back-reached Today root, and a newer page being replaced by the earlier one. `clearBackStack` crashed (the NavHost composed a dropped entry). |
| `NoRippleSourceTest` skips a `clickable` call only in a file importing `androidx.glance.action.clickable` and no Compose foundation tap modifier (orchestrator ruling, CI run 51472096270). | D3 is about Compose controls inside the app; Glance's `clickable` takes no `indication`. |
| A Pro widget shows data only if the file and the live entitlement both say Pro (review). | A safeguard only: Pro is never revoked (ASV-601), so the file and the entitlement should not disagree. |
| The Locator's minimum height is 180 dp, three cells (review). | Four rows clipped at 110 dp. They fit up to font scale 1.15; at 1.3 the last row still clips until the widget is made taller. |
| `FarmSwitchPopTest.aPageOpenedOnABackReachedTodayRoot…` now expects the newer page, not the root. | Its old assertion pinned the second fault (the new page was lost). |

## Close-out

Tests added: `WidgetContentTest` (16), `WidgetScreenshotTest` (5 goldens `widget_*_light.png`), `WidgetSizeTest` (2), `ShellDeepLinksTest` (6), `ShellActivityDeepLinkTest` (5), `FarmSwitchPopTest` (+2, 1 changed), `NoRippleSourceTest` (+1). The redraw test runs a real `PerfectionWidget` session (`runComposition`): the Glance unit-test composition does not recompose on a flow change.

Each guard broken once, its tests seen failing, then restored:

| Broken | Failed |
|---|---|
| `collectAsState(initial = seed)` without `?: seed` | the content tests (needs-app shown) |
| no collect (`written.value`) | `aNewWrite_redrawsARunningWidget` |
| Pro forced on | both free-user placeholder tests |
| Locator widget given the Birthdays kind | `eachPlacedWidget_drawsItsOwnKind` |
| no clickable / no `setPackage` | the `opens()` content tests / `tapsDeepLinkIntoTheMatchingScreen` |
| no progress bar; no empty-state lines | the Perfection test; the three empty-state tests |
| padding changed | all five goldens |
| no `restoreState` | `aPerfectionLinkAfterAFarmSwitch…` only: for Today the shell drops the held screens itself, so no test can tell |
| no pop to root; no Perfection push; PAYWALL does nothing | the `ShellDeepLinksTest` route tests |
| no action check / no Recents check | `onlyAStardewguideViewIntentIsALink` |
| no `savedInstanceState` guard | `aRecreation_doesNotReplayTheLink` |
| `onNewIntent` ignored; pending link not cleared | `aNewTodayLink_returnsToToday` |
| link never opened | both cold-start tests |
| widgets given a null seed | `aWidgetInAProcessThatWroteNothing_drawsTheFile` |
| live entitlement not read | `withNoLiveEntitlement_theFileSayingProShowsThePlaceholder`, `aWidgetWithNoStoredPurchase_drawsNoData…` |
| Locator minimum back at 110 dp | both `WidgetSizeTest` cases |
| manifest scheme changed | `aStardewguideViewIntentForThePackage_resolvesToTheShell` |
| Today's held screens not dropped | the three new or changed `FarmSwitchPopTest` cases |

Not run: the emulator (the exit demo checks the placed widgets), including the Linux comparison of the goldens before CI.

For ASV-668: the word "Year" in `WidgetText.dateLabel` (`widgets/WidgetSnapshot.kt`) is shown by the widgets and is outside `WidgetStrings`.

Close-out fixes from the reviews (each changed or new test seen failing with its guard broken):

- Pro is only ever granted (ASV-601), so the comments, two test names and the decision row no longer speak of a refund; the live check stays as a safeguard.
- The free Birthdays content test now runs with no live entitlement; broken: the live flag gating every kind.
- `aPurchase_redrawsARunningWidget`: a purchase redraws a running widget; broken: `isPro.value` in place of `isPro.collectAsState()`.
- `WidgetSizeTest` uses the longest note ("Summer 28, Year 999" at "12:00 AM"): all four rows stay whole up to font scale 1.15, so no size changed. Broken: a 160 dp minimum (the large-font case fails).
- The two running-session tests wait past empty first frames (`firstFrame`). Glance 1.2.0 `runSession` can read the recomposer as idle before `setContent` when its coroutines run on several threads (the tests collect on `Dispatchers.Default`); `SessionWorker` runs them in order on `Dispatchers.Main`, so a placed widget does not publish the empty root. (A later review of #407 disputes this explanation: BACKLOG 18.2.5.)
