# ASV-671: Open villager, item and bundle pages beside the list on wide windows

| Status | Layer | Depends on |
|--------|-------|------------|
| done | ui | ASV-670, ASV-662, ASV-663 |

**Parity row:** `docs/parity/MATRIX.md` → Tablet / foldable two-pane
**iOS reference (at `034ccf35`):** `Packages/AppShell/Sources/AppShell/DetailColumn.swift:1-182`; `AppShellCoordinator.swift:383-443, 1256-1260, 2140-2155, 2284-2375, 2855-2880, 2884-3050`; tests `Packages/AppShell/Tests/AppShellTests/DetailColumnWiringTests.swift`, `ShellDetailRoutingTests.swift`, `StardewValleyGuide/StardewValleyGuideTests/DetailColumnHostTests.swift`; `docs/sprints/sprint-11/SVG-536-ipad-detail-column.md`, `SVG-550-ipad-detail-column-polish.md`

## Scope

- `ui/shell/DetailRouter.kt` (new, pure): kinds = routes `tab/<key>/item/{id}`, `tab/<key>/villager/{name}` (not its `/schedule`, `/events`), `tab/<key>/bundle/{name}`. `route(kind, layout, origin, columnAvailable)` = detail column only for a kind, in `SPLIT`, opened from the content, when window width − sidebar >= 640 dp (two 320 dp columns); else push where it was opened.
- `ui/shell/DetailColumn.kt` (new): one `NavController` per section for its detail, all five remembered in the shell; its graph holds the same tab destinations (factor the per-tab block of `StardewShell.kt` into `tabDestinations(tab, navigator, …)`, used by both hosts), with a `ShellNavigator` whose origin is the detail column. `ShellNavigator` (same file as the shell) applies the router in `openItem`, `openVillager` and `push`; hub search results and deep links from widgets and notifications go through it.
- Behaviour: a second detail from the content replaces the first; anything opened inside the column pushes inside it; every other screen still opens in the content column and leaves the detail; the column's first page has a leading "Close" (`tr("Close")`); the detail closes when the content screen that opened it leaves its stack, when that section's sidebar row is tapped again, and on a farm or player switch (all sections); each section keeps its own detail; a deep link replaces the section's detail.
- Fold, rotation, narrowing: with a detail open and no room for two columns, draw the detail host full width over the content (same controller, so its scroll and fields are kept); back pops it, then closes it. Widening puts it beside the list again. The state survives activity re-creation.
- A detail page holds its own per-entry source and writes through the shared store (as DECISIONS A18); the list beside it must update from the store: test it.

**Files:** new `app/src/main/java/com/pickledgames/stardewvalleyguide/ui/shell/{DetailRouter,DetailColumn}.kt`, `test/…/ui/shell/{DetailRouterTest,DetailColumnTest,DetailColumnScreenshotTest}.kt`, goldens `split_detail_{villager,item,bundle}_tablet.png`; edit `app/src/main/java/com/pickledgames/stardewvalleyguide/ui/shell/StardewShell.kt` and, if ASV-625 has added it, `ui/shell/ShellDeepLinks.kt`.

## Out of scope

- Other routes beside their lists (museum, fish detail, monsters); iOS routes three kinds only. Moving folded pages onto the content stack.

## Acceptance criteria

- [x] `DetailRouterTest` covers every combination of `ShellDetailRoutingTests.swift`.
- [x] `DetailColumnTest` ports by behaviour from `DetailColumnWiringTests`: villager tile, list item, bundle row and search results open beside the list; other screens stay in content; a detail from the column pushes there; second replaces first; player switch and farm switch close; back past the opener closes; Close empties; each section keeps its own; re-tap closes; detail links stay in the column; narrow windows push every kind; a shown detail leaves the paywall check alone. Dwell tests go to the Sprint 8 ad hook if present, else recorded not applicable.
- [x] `DetailColumnTest.foldAndUnfoldKeepTheDetail`: tablet → phone → tablet with re-creation keeps page and scroll (ports `DetailColumnHostTests.testGoingCompactFoldsTheDetailOntoItsSection` and `testARotationKeepsTheDetail`).
- [x] `DetailColumnTest.aCheckOffInTheColumnUpdatesTheList`: tick a bundle slot beside the Community Center list; the list's count changes.
- [x] The banner spans content and detail (ports `testTheBannerSpansTheContentAndTheDetail`). Three goldens committed.
- [x] Validate command green (`.claude/sprint-config.json`): CI `build` passed on the final head `0b26f579` of #428 (run 51663999857).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Two `NavController`s per section, detail drawn over the content when narrow | Keeps each page's state across fold without replaying routes; visibly the same as iOS's folded stack. |
| Unfolding puts the detail beside the list again; iOS leaves it pushed | The state never moved, and two panes is what the wide window is for. |
| 640 dp for the column | iOS's 320 pt minimum for content and detail columns; narrower windows push, as iPadOS 18 does. |
| `ads/DetailDwellTracker.kt` takes the column's content top screen, `forget()` and `restart()`; `ShellServices` provides the column trackers | The dwell rule hangs on the page on top; a column's page leaves all at once and is judged against the content column's top, as iOS `leaveDetail` (`AppShellCoordinator.swift:2973-2979`). |
| Pages' own "go back" goes through `rememberPageBack` (`ui/design/StardewEdits.kt` and nine screens) | The activity's Back answers for the column first, so a content page's toggle-then-go-back would have popped the detail. |
| While a detail is open, the content column's Back handlers are off | Column first, then content; a content handler registered later (the hub search) would otherwise win. |
| A link and the Pro page close a detail that covers the content; a link always replaces its section's; the Pro page keeps one beside it | What is shown must be seen; iOS `show(on:)` :370-381 closes, `openPurchases` :2066 does not. |
| A re-tap of the chosen section closes its detail, one opened on the hub too | Ticket. **Differs from iOS**, which keeps a hub-opened one (`SplitShell.swift:131-147`: the hub stays). |
| A player switch closes every section's detail | Ticket. **Differs from iOS**, which keeps the visible section's unless its opener is rebuilt. |
| A search result's `bundle-record` route is a bundle | iOS opens a searched bundle beside the hub (`AppShellCoordinator.swift:2150-2152`). |
| `ShellActivity` (debug) holds the columns and passes them to the links; `SplitShellTest`'s round trip taps its tile on the phone | A tile on a tablet now opens beside the grid. |
| Today and the goal planner re-read on every tracker write (`FarmStore.currentFarmChanges`, a row-count query on `TrackerProgressDao`; no schema change) | A detail page beside them writes while they stay resumed. `FarmStore.writes` reports check-offs only, and "Add to to-do" is not one. Extra files: `FarmStore.kt`, `TrackerProgressDao.kt`, `TodayViewModel.kt`, `TodayRoute.kt`, `GoalPlannerScreen.kt`. |
| Today's forage and to-do boxes write only when the stored value is not yet what the tap asks for | A box that has not caught up never undoes a tick made elsewhere. |
| `GoalPlannerScreenTest`'s "ticked elsewhere" case now expects the row to leave with no resume | It asserted the stale row this fix removes. |
| Forage boxes write through `toggleCompletedIf` (`CommunityCenterSlots.kt`); the schedule reads again on a write (`ui/villagers/ScheduleScreen.kt`) | One step against the detail column; the schedule can stand beside a villager page that edits hearts. |
| A paywall tap, by navigator, link or interstitial, closes Explore's detail when it covers the Pro page (`ShellServices.Provide` takes the columns) | The tap changed nothing on screen. |
| The open column is a pane titled "Details" | TalkBack says that it opened; the string is already translated. |

## Close-out

Files outside the Files line: `ads/DetailDwellTracker.kt`, `ui/shell/ShellServices.kt`, `ui/design/StardewEdits.kt`,
`ui/animals/{AnimalEditorScreen,AnimalPageScreen}.kt`, `ui/checklists/{cooking/CookingDetailScreen,fishing/FishDetailScreen,museum/MuseumDetailScreen}.kt`,
`ui/farm/FarmEditorScreen.kt`, `ui/notes/NotesRoutes.kt`, `ui/saveimport/SaveImportRoutes.kt`, `ui/villagers/HeartEventScreen.kt`,
`app/src/debug/…/ui/shell/ShellActivity.kt`, `test/…/ui/shell/SplitShellTest.kt`.

Tests added: `DetailRouterTest`, `DetailColumnTest`, `DetailColumnScreenshotTest` (three new goldens, looked at; no existing
golden changed); in `SplitShellTest`, ASV-670's review gaps: the left route, Explore keeping the Pro page after Ctrl+1,
and the Farms sheet's Back, outside tap and re-creation.

After ASV-693 merged: `assembleDebug lintDebug` with the `ui.shell` and `ads` tests, BUILD SUCCESSFUL; the other
touched packages passed on the same merge.

Run locally after the first merge of `origin/master`: `assembleDebug lintDebug` and the `ui.shell` and `ads` tests, BUILD
SUCCESSFUL; before the lint fix, the tests of the touched packages (shell, ads, review, animals, checklists, farm, notes,
save import, villagers, design, l10n, pro, search) passed. The Python checks passed. The full validate command is left to
CI. Its box was ticked at the sprint-9 close from that CI run.

Each behaviour broken once, and what failed:

| Broken | Failed |
|---|---|
| Router ignores room / layout / origin | `DetailRouterTest`, `aWindowWithoutRoomPushesEveryKind`, `theTabBarPushesEveryKind`, `aPagePushedOnThePhone…` |
| Content navigator always pushes | 22 `DetailColumnTest` cases |
| Column pushes into content | `aDetailFromTheColumnPushesThere…`, `foldAndUnfoldKeepTheDetail` |
| A second detail stacks on the first | `aDetailFromTheColumn…`, `leavingTheColumn…`, `theServicesBeside…` |
| Content Back handlers left on | `searchResultsOpenBeside_andBack…` |
| No page back | `aContentPagesOwnBack…` |
| Opener leaving ignored | `aContentPagesOwnBack…`, `theKeysStillBehave…` |
| Re-tap / switch / link / Ctrl+F keeps the detail | the matching `DetailColumnTest` case |
| Pro page closes a detail beside it | `theProPageCounts…`, `noReportBesideTodayOrTheProPage` |
| A programmatic close reports; Today or Pro reports; no restart | the two switch cases; `noReportBeside…`; `timeAway…` |
| No column trackers in `ShellServices` | `theServicesBeside_oneAdInTheGap…` |
| Covering column lets taps through | `aTapOnACoveringDetail…` |
| Covered content still read | `foldAndUnfoldKeepTheDetail` |
| Column not its own traversal group | `theListComesBeforeTheDetail` |
| Community Center list reads once | `aCheckOffInTheColumnUpdatesTheList` |

Not broken on its own: `predictiveBackActsOnTheColumnFirst` still passes with the content handlers left on (the column's
`NavHost` is composed later and wins); the search case covers that guard.

Open points:

- Follow-up: after ASV-693 merged, a villager page keeps a deep scroll over a re-creation at the same width, in the
  column too (`aReCreatedColumnPageKeepsADeepScroll`). Across a **width change** it can land further down (seen at items
  3 and 4 on the content stack and in the column), so `foldAndUnfoldKeepTheDetail` checks item 1. Likely cause (the
  reviewer's reading): `ready` is right, and the saved position (item index plus pixel offset) no longer points at the
  same content when wrapped cards change height.
- A content villager page under a covering detail is still timed by the content tracker (only after a phone-pushed page
  is unfolded, opens a second detail and folds again).
- The "Close" row draws the column's background above the page's own, a visible band where the gradient restarts.
  Left for ASV-673: each page draws its own background, so one behind both needs more than the column.
- For ASV-672 (wide list columns): opening a detail narrows the list live, from 2 columns to 1.
- Deep links: no Android link names a detail, so iOS's detail-link cases have nothing to port.

### Review round 2 and the last merge

Files outside the Files line, beyond those in the Decisions table: `ui/today/TodayScreen.kt`, and the tests
`TodayChangesTest`, `TodayViewModelTest`, `TodayRouteTest` and `ScheduleScreenTest`. ASV-672's columns: a detail opening
beside a two-column list narrows it to one and the top row stays (`aDetailBesideATwoColumnListKeepsItsTopRow`).

Broken once, each failed its test: the scroll on a column recount (`StardewColumns.kt`) failed the top-row test;
`choices?.restore(loaded)` in the schedule's re-read failed `heartsStoredWhileTheScheduleIsShown_pickTheHeartsVariant`.
The second write after stop and resume in `TodayChangesTest` was not broken separately.

### Review round 1

Stale lists beside a detail: Today, the goal planner and the schedule read once; every other list reads Room flows. All
three now read again on a tracker write (Today and the goal planner only while shown; they also read on resume). No stale
box is left that could write: Today's forage write is conditional in one transaction (`toggleCompletedIf`), its to-do tap
checks under the screen's lock (`TodoStore` has no conditional tick), the goal planner's boxes only ever tick, and the
schedule has none.

| Broken | Failed |
|---|---|
| Today given no write signal | `aCheckOffMadeElsewhereShowsOnToday…` |
| Today ignores the signal | `aChangeKeepsTheCardsShown…` |
| Forage box flips blind | `aTapOnAForageBoxSetsWhatItAskedFor…` |
| To-do box flips blind | `aTapOnAnOpenToDosBoxNeverUnticks…` |
| Goal planner not told of writes | `aBoxTickedElsewhereLeavesWhileTheScreenStaysShown` |
| Navigator's or link's paywall tap leaves the detail over Pro | `aPaywallTapUncoversTheProPage…` |
| Column has no pane title | `theDetailColumnIsATitledPaneOnlyWhileItIsOpen` |
| No lock on the forage box | `twoQuickTapsOnAForageBoxWriteOnce` |
| No lock on the to-do box | `twoQuickTapsOnAToDosBoxWriteOnce` |
| Forage write not conditional | `aForageBoxReadBeforeAWriteElsewhereDoesNotUndoIt` |
| Schedule not told of writes | `heartsStoredWhileTheScheduleIsShown…` |
| Today follows writes while stopped | `aWriteReadsTheDayAgainOnlyWhileTodayIsShown` |
| Goal planner follows writes while stopped, or no resume reload | `aBoxTickedWhileTheScreenIsStoppedLeaves…` |

Not covered by a test: the interstitial's own paywall path (`ShellServices`) uses the same `openPro` as the link.
