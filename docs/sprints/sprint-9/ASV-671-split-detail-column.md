# ASV-671: Open villager, item and bundle pages beside the list on wide windows

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-670, ASV-662, ASV-663 |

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

- [ ] `DetailRouterTest` covers every combination of `ShellDetailRoutingTests.swift`.
- [ ] `DetailColumnTest` ports by behaviour from `DetailColumnWiringTests`: villager tile, list item, bundle row and search results open beside the list; other screens stay in content; a detail from the column pushes there; second replaces first; player switch and farm switch close; back past the opener closes; Close empties; each section keeps its own; re-tap closes; detail links stay in the column; narrow windows push every kind; a shown detail leaves the paywall check alone. Dwell tests go to the Sprint 8 ad hook if present, else recorded not applicable.
- [ ] `DetailColumnTest.foldAndUnfoldKeepTheDetail`: tablet → phone → tablet with re-creation keeps page and scroll (ports `DetailColumnHostTests.testGoingCompactFoldsTheDetailOntoItsSection` and `testARotationKeepsTheDetail`).
- [ ] `DetailColumnTest.aCheckOffInTheColumnUpdatesTheList`: tick a bundle slot beside the Community Center list; the list's count changes.
- [ ] The banner spans content and detail (ports `testTheBannerSpansTheContentAndTheDetail`). Three goldens committed.
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Two `NavController`s per section, detail drawn over the content when narrow | Keeps each page's state across fold without replaying routes; visibly the same as iOS's folded stack. |
| Unfolding puts the detail beside the list again; iOS leaves it pushed | The state never moved, and two panes is what the wide window is for. |
| 640 dp for the column | iOS's 320 pt minimum for content and detail columns; narrower windows push, as iPadOS 18 does. |

## Close-out

(Implementer fills: commands run with their result lines, tests added, screenshots, anything left.)
