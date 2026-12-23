# ASV-670: Port the split shell: a sidebar on wide windows, the tab strip on narrow ones

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-661; every Sprint 8 ticket merged |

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

- [ ] `ShellLayoutTest`: the three qualifiers above and 599 x 900, 600 x 480, 600 x 479 (ports `testTheChooserGivesRegularTheSplitAndEverythingElseTheTabs`, `testTheCompactHostIsTheTabLayout`).
- [ ] `SplitShellTest` ports: sidebar order (`testTheSidebarListsTheFiveSectionsInTabOrder`), selection highlight, tap on the chosen row pops, every hub search route selects its row, hub search offered on every hub but Today, Ctrl+1…5, Ctrl+F pops to the hub and focuses, coop switcher works, the paywall is detected as visible on split.
- [ ] `SplitShellTest.aSizeRoundTripKeepsTheSectionAndItsStack`: villager page open with scrolled list, tablet → phone → tablet with activity re-creation: same route, same scroll (ports `testMovingToSplitAndBackKeepsEveryStackInstanceAndTheSection`, `testASizeClassRoundTripKeepsTheSectionAndItsStack`, `testARotationSizedChangeKeepsTheSplitAndItsChildren`). It fails if the `NavHost` moves in the tree.
- [ ] Goldens committed; every existing shell golden unchanged.
- [ ] Not applicable, recorded: stack-instance identity tests (UIKit), `testAFramePinnedContentScreenStandsBesideTheSidebar`, `testInThePortraitOverlayTheBannerStaysOffTheSidebar`, `testGoingFromSidebarAwayToTiledLaysTheBannerOutAgain` (no overlay or hideable sidebar on Android).
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Split at width >= 600 and height >= 480 dp | iOS splits on regular width; a phone in landscape is wide but too short for a sidebar and two columns. |
| 240 dp sidebar below 960 dp | An unfolded foldable is about 673 dp; 320 would leave 353 for the content. |
| Ctrl for iOS's Command | Platform convention. |

## Close-out

(Implementer fills: commands run with their result lines, tests added, screenshots, anything left.)
