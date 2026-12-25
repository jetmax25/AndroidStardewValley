# ASV-670: Port the split shell: a sidebar on wide windows, the tab strip on narrow ones

| Status | Layer | Depends on |
|--------|-------|------------|
| done | ui | ASV-661; every Sprint 8 ticket merged |

**Parity row:** `docs/parity/MATRIX.md` → Tablet / foldable two-pane
**iOS reference (at `034ccf35`):** `Packages/AppShell/Sources/AppShell/SplitShell.swift:1-366` (chooser 14-19, sidebar taps 131-147, hub search 160-204, moving stacks 340-366); `StardewValleyGuide/StardewValleyGuide/ShellHostViewController.swift:283-345` and its `keyCommands`; `Packages/CoreUI/Sources/CoreUI/Patterns/Shell/StardewSidebarViewController.swift`; tests `Packages/AppShell/Tests/AppShellTests/SplitShellTests.swift`, `StardewValleyGuide/StardewValleyGuideTests/SplitShellHostTests.swift`; `docs/sprints/sprint-11/SVG-460-ipad-split-view.md`

## Scope

- `ui/shell/ShellLayout.kt` (new): `enum ShellLayout { TABS, SPLIT }`; `ShellLayoutChooser.layout(widthDp, heightDp)` = `SPLIT` iff width >= 600 and height >= 480 (window size, not screen). Sidebar width 320 dp when width >= 960, else 240 dp.
- `ui/shell/StardewSidebar.kt` (new): five rows in tab order (Today, Villagers, Checklists, Farm, Explore), each the tab strip's icon and title in `StardewTextRole.Body`, the chosen one marked `selected`; no title, no hide button or swipe; wraps at large text; scrolls when short.
- `ui/shell/StardewShell.kt`: in `SPLIT` draw the sidebar beside the `NavHost` and no wood strip. The `NavHost` must sit at the same composition path in both layouts (one `Row { if split sidebar; Column { NavHost; if !split strip } }`), so saved state restores across rotation and fold/unfold. A sidebar tap on another row is the strip's tap (same `saveState`/`restoreState`, same stale-tab pop); a tap on the chosen row returns that section to its root.
- Keys, `SPLIT` only: Ctrl+1…5 select the sections; Ctrl+F returns the section to its hub and focuses the hub search (nothing on Today); ignored while a dialog or sheet is up.
- Banner (Sprint 8): it spans the content area, never under the sidebar.
- The sidebar uses `tr` with the tab titles of ASV-661.
- Wide test setup for this and ASV-671/672: `test/…/testing/WideWindows.kt` with qualifiers `TABLET = "w1194dp-h834dp-xhdpi"`, `FOLDABLE = "w673dp-h841dp-xhdpi"`, `PHONE_LANDSCAPE = "w915dp-h411dp-xhdpi"`, and a helper that changes the qualifiers and re-creates the activity.

**Files:** new `app/src/main/java/com/pickledgames/stardewvalleyguide/ui/shell/{ShellLayout,StardewSidebar}.kt`, `test/…/testing/WideWindows.kt`, `test/…/ui/shell/{ShellLayoutTest,SplitShellTest,SplitShellScreenshotTest}.kt`, goldens `split_{today,villagers_hub,farm_hub}_tablet.png`, `split_today_foldable.png`; edit `app/src/main/java/com/pickledgames/stardewvalleyguide/ui/shell/StardewShell.kt`.

Claim: this ticket owns `ui/shell/StardewShell.kt` while open. ASV-669 (tests and goldens) does not edit it and waits for this ticket if a fix needs it, so no Depends on.

## Out of scope

- The detail column (ASV-671) and multi-column lists (ASV-672). Hinge or posture handling (iOS has none). Locking orientation.

## Acceptance criteria

- [x] `ShellLayoutTest`: the three qualifiers above and 599 x 900, 600 x 480, 600 x 479 (ports `testTheChooserGivesRegularTheSplitAndEverythingElseTheTabs`, `testTheCompactHostIsTheTabLayout`). Evidence: `ShellLayoutTest` (3).
- [x] `SplitShellTest` ports: sidebar order (`testTheSidebarListsTheFiveSectionsInTabOrder`), selection highlight, tap on the chosen row pops, every hub search route selects its row, hub search offered on every hub but Today, Ctrl+1…5, Ctrl+F pops to the hub and focuses, coop switcher works, the paywall is detected as visible on split. Evidence: `SplitShellTest` (22).
- [x] `SplitShellTest.aSizeRoundTripKeepsTheSectionAndItsStack`: villager page open with scrolled list, tablet → phone → tablet with activity re-creation: same route, same scroll (ports `testMovingToSplitAndBackKeepsEveryStackInstanceAndTheSection`, `testASizeClassRoundTripKeepsTheSectionAndItsStack`, `testARotationSizedChangeKeepsTheSplitAndItsChildren`). It fails if the `NavHost` moves in the tree. Evidence: the test; fails with the `NavHost` moved (Close-out).
- [x] Goldens committed; every existing shell golden unchanged. Evidence: four new `split_*` goldens; `verifyRoborazziDebug` on `*.ui.shell.*` and `*.ui.design.*` green.
- [x] Not applicable, recorded: stack-instance identity tests (UIKit), `testAFramePinnedContentScreenStandsBesideTheSidebar`, `testInThePortraitOverlayTheBannerStaysOffTheSidebar`, `testGoingFromSidebarAwayToTiledLaysTheBannerOutAgain` (no overlay or hideable sidebar on Android). Recorded in Close-out.
- [x] Validate command green (`.claude/sprint-config.json`): CI `build` passed on the final head `e0d4c1a2` of #422 (run 51599639466).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Split at width >= 600 and height >= 480 dp | iOS splits on regular width; a phone in landscape is wide but too short for a sidebar and two columns. |
| 240 dp sidebar below 960 dp | An unfolded foldable is about 673 dp; 320 would leave 353 for the content. |
| Ctrl for iOS's Command | Platform convention. |
| Ctrl+1…5 and Ctrl+F work on the Pro page | As iOS: the paywall is pushed on the Explore stack, and ⌘1 leaves it (`testThePaywallOnSplitSuppressesAndLeavingItReleases`). |
| Dialogs and sheets need no guard of the shell's own, so anything modal has to be its own window | Keys typed in a `Dialog`, `ModalBottomSheet` or focusable `Popup` never reach the shell's window. |
| `ui/farm/FarmsScreen.kt` edited, outside the Files line: the farm's action sheet is a `Dialog` | It was drawn in the main window, so the keys acted behind it; iOS ignores them there. It now covers the strip and banner too, as iOS's sheet does and as ASV-445 did for Set kills. The only such overlay found. |
| Below API 30 the banner's side reads `displayMetrics`, the shell the window size Compose reports | No public source gives Compose's figure outside composition. The two can differ by the system bars there, so a window that close to 480 dp high could get a banner sized for the other layout. |
| `ads/AdHost.kt` and its test `ads/AdHostTest.kt` edited, outside the Files line | The adaptive banner was sized to the window; in the split it asks for the content's width. |
| With the keyboard up the screens end at its top; the banner stays under it | The strip no longer stands between the content and the keyboard, and an ad must not ride on the keyboard. |
| A sidebar row has the role Tab; at large text the title goes under the icon | Screen readers say "tab, selected"; no word is cut in two. |
| The round trip measures the villager page scrolled to its second item | Further down, that page lands elsewhere after any re-creation, in either layout and on master too (Close-out). |

## Close-out

### Commands and results (local)

| Command | Result |
|---|---|
| `testDebugUnitTest` `*.ui.shell.*`, `*.ads.*`, `*.l10n.*`, `*.ui.pro.*` | BUILD SUCCESSFUL |
| `verifyRoborazziDebug` `*.ui.shell.*`, `*.ui.design.*` | BUILD SUCCESSFUL; no existing golden changed |
| `assembleDebug lintDebug` | BUILD SUCCESSFUL |
| `check_reference_data.py`, `check_item_images.py`, `sync_ios_content.py --check`, `build_v4_id_map.py --check`, `sync_ios_strings.py --check` | all pass |

The full validate command was not run locally (the Mac is shared); CI runs it.

### Tests added

`ShellLayoutTest` (3), `SplitShellTest` (22), `SplitShellScreenshotTest` (4 goldens, each looked at), one `AdHostTest`
case (the banner after a window change). No existing test changed.
`testing/WideWindows` holds the three window qualifiers and the resize helper for ASV-671 and ASV-672.

### Tests proven to fail

Each was broken once, then restored.

| Broken | Failed |
|---|---|
| `NavHost` keyed on the layout (moves in the tree) | `aSizeRoundTripKeepsTheSectionAndItsStack` (scroll position on the phone) |
| Chooser: `>` for `>=`; no height rule; no 320 dp step | `theEdges`, `theThreeTestWindows`, `theSidebarWidensAt960` |
| Row never selected; no role; sidebar not scrolling; title never under the icon | the selection tests, the sidebar order test, the insets test, `largeTextBreaksNoWord` |
| No pop on the chosen row; no stale-tab pop | `aTapOnTheChosenRowPopsToTheHub`, `theCoopSwitcherWorks_andASidebarTapPopsTheStaleTab` |
| Keys: no Ctrl check; registered in tabs; no focus request; no pop on Ctrl+F; Today not skipped | the plain-key, phone-landscape and Ctrl+F tests |
| Banner width; start inset not consumed; no end/bottom insets; no keyboard padding; banner height ignored; sidebar insets | the banner test, the insets test |
| Selected fill not drawn | all four `split_*` goldens |
| `tap` as a local function reference (a real bug met on the way: the strip kept an old tap) | `FarmSwitchPopTest`, `ShellActivityTest`, `ShellDeepLinksTest`, `ShellPlayerSwitchTest` (8 tests) |
| Keys held back on the Pro page | `thePaywallOnSplitIsSeen_andCtrlOneLeavesIt` |
| Farm's sheet drawn in the main window | `theKeysAreIgnoredWhileTheFarmsSheetIsUp` |
| Keys left to a focused text field | `theKeysWorkWithATextFieldFocused` |
| Selection following taps, not the route | `everyHubSearchRouteSelectsItsSidebarRow`, `aDeepLinkSelectsItsRow` |
| No saved state when leaving a section | `aSizeRoundTripKeepsTheSectionAndItsStack` (the other section's stack), two tap and key tests |
| Banner keeping its first width | `aResizedWindowsBannerIsSizedToTheNewContentWidth` |
| No `selectableGroup` | `theSidebarListsTheFiveSectionsInTabOrder_andThereIsNoStrip` |

`theKeysAreIgnoredWhileADialogIsUp` and `…ASheetIsUp` send the key to the newest window, as Android gives it to the
focused one. They prove the shell listens on its own window only; no single line of the shell's breaks them.
`theKeysWorkWithATextFieldFocused` gives Ctrl keys no character, as a device's key map does (Robolectric's gives one).

### Not applicable

Stack-instance identity tests (UIKit), `testAFramePinnedContentScreenStandsBesideTheSidebar`,
`testInThePortraitOverlayTheBannerStaysOffTheSidebar`, `testGoingFromSidebarAwayToTiledLaysTheBannerOutAgain`
(no overlay or hideable sidebar on Android).

### Left

- The villager page loses its place when scrolled past its first items and the activity is re-created: rows that arrive
  late. It does so on master too (seen with a temporary test on master's shell). Follow-up.
- Not tried on a device or emulator: physical keyboard, split screen, a fold.
