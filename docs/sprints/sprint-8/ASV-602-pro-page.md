# ASV-602: Build the Pro page

| Status | Layer | Depends on |
|--------|-------|------------|
| done (#394) | ui | ASV-601 (`pro/ProPurchases.kt`), ASV-600 |

**Parity row:** `docs/parity/MATRIX.md` → Paywall + Pro benefits, grandfathering
**iOS reference (at `034ccf35`):** `Packages/PurchasesFeature/Sources/PurchasesFeature/PurchasesFeature.swift` (`ProBenefit`), `PurchasesFeatureViewController.swift` (layout, alerts, busy state); tests `PurchasesFeatureProTests.swift`, `PurchasesFeatureTests.swift`; `AppShellCoordinator.openPurchases` (`:2066`).

Paths: `…/` = `app/src/main/java/com/pickledgames/stardewvalleyguide/`; `test/…/` = `app/src/test/java/com/pickledgames/stardewvalleyguide/`.

## Scope

- `…/pro/ProBenefit.kt`, `…/pro/ProModel.kt`, `…/ui/pro/ProScreen.kt`, `…/ui/pro/ProRoutes.kt`. Bar title "Pro". Title art (`sv_pro_page_title.png`, description "Lifetime Pro Pass"); a card "Stardew Guide Pro" with the benefits "No ads", "Reminders & notifications", "All widgets (one is free)", "Goal planner", "Crop & farm layout planner"; then "You have Pro", or the store price (content description "Price <price>"; nothing when unknown). Buttons "Purchase" (`StardewPromoButton` with sparkle; hidden when Pro) and "Restore" (no sparkle), both disabled while `busy`. Cards "Already bought Ad-Free? You already have Pro — tap Restore." (hidden when Pro) and "Free for everyone: Today dashboard, friendship tracker, notes & to-dos and save import."
- Alerts, each with "OK": "Thank You" / "You have Pro. Thanks for supporting the guide."; "Purchase Pending" / "Pro turns on as soon as the purchase is approved."; "Purchases Restored" / "Your previous purchase has been restored."; "Restore Failed" / store message or "Could not reach Google Play. Please try again."; "Error With Purchase" / "Check your Google Play account and try again."; "No Purchases To Restore" / "It appears you have no previous purchases."; cancel shows nothing. The page calls `refresh()` when shown.
- Route: in `…/ui/explore/ExploreNavGraph.kt` the Explore hub's Pro row opens the page instead of Coming soon. `ProRoutes.kt` also offers `NavHostController.openPro()`, and `ShellNavigator.openPro()` (`ui/shell/StardewShell.kt`; its controller is private) calls it: the one paywall opener every feature uses. It does: select Explore, pop to its root, push the page, no second copy.
- The route gets `ProPurchases` and the entitlement from a `LocalProServices` CompositionLocal (tests), else from the app component. No `ShellEnvironment` or `ShellActivity` edit, so a release activity gets it unchanged.
- `ui/design/StardewProGate.kt` (already exists) is the gate other features use; its tap calls `openPro()`.

**Files:** edited `…/ui/explore/ExploreNavGraph.kt`, `…/ui/shell/StardewShell.kt` (`ShellNavigator.openPro()` only), `test/…/ui/shell/ShellHubsTest.kt` and `app/src/testDebug/java/com/pickledgames/stardewvalleyguide/ui/shell/ShellActivityTest.kt` (their "Pro is Coming soon" assertions), `test/…/ui/explore/SprintSevenRoutesTest.kt` (lines 151-155 assert Coming soon); new `…/pro/{ProBenefit,ProModel}.kt`, `…/ui/pro/{ProScreen,ProRoutes}.kt`, `test/…/ui/pro/{ProScreenTest,ProScreenshotTest}.kt`, goldens `app/src/test/screenshots/pro_{free,owned}_{light,dark}.png`. About 450 lines.

## Out of scope

- The old `PurchasesFragment`. "Pro settings" (ASV-623). The ad upsell that opens this page (ASV-606).

## Acceptance criteria

- [x] `ProScreenTest` ports: benefits in the owner's order and only shipped ones; starts from the entitlement; a Pro change flips the open page; the free page; the Pro page offers no purchase; every line present and the page scrolls at font scale 2.0; every purchase and restore result re-enables the buttons; cancel is silent; restore failure shows the store's message; price is the store's string or nothing; restored and pending alerts show. Not ported: factory/delegate, window sizing (UIKit) and catalog-key tests (S9 languages).
- [x] The Explore hub's "Pro" row opens the page and `openPro()` from another tab lands on it once. Fails if the page is unreachable.
- [x] Four goldens committed.
- [x] Validate command green (`.claude/sprint-config.json`): CI run 51444328291 passed on `f76a5373`, the head merged as #394 (ticked at the sprint close).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Five benefits; no backup line. | D5: Auto Backup is free, so it is not a Pro benefit. |
| Footnote omits "the assistant"; "App Store"/"iTunes" words become Google Play. | The assistant does not exist on Android until Sprint 9; platform words. |
| Benefits from other Sprint-8 tickets count as shipped. | They land in the same sprint; no release happens before the cut-over (D11). |
| "Restore Failed" always shows "Could not reach Google Play. Please try again."; the Scope's "store message or" is dropped, and `RestoreFailed.message` / `Failed.message` are never shown. | ASV-601's decision: Play's message is debug text written for developers. |
| `ProModel` lives in a `ViewModel` on the page's back-stack entry (A22). | `events` is not replayed: an outcome must survive a tab switch or a rotation. |
| The route is registered on every tab's graph by `exploreDestinations`; `openPro()` uses only Explore's. | The one pattern every Explore route follows (A11, A18). |
| A cancel leaves any alert already up. | A cancel says nothing. |
| `ui/shell/StardewShell.kt`: besides `openPro()`, its import and the KDoc phrase "Pro stays Coming soon" changed. | The phrase was no longer true. |
| Review of #394: a tab other than the start tab showing a screen over its root loses its farm-switch mark (`StardewShell`), so a page `openPro()` opens stays. Today keeps its mark, and reselecting a tab keeps it too. A deep link onto Today pops to root and pushes; on a marked Today the next strip return shows the root. | Only the strip cleared the mark, so the next return popped the Pro page. Back reaches Today while Navigation still holds the old farm's screens, which only the mark drops (the reselect fault was older than #394). |
| Review of #394: `openPro()` shows a Pro page already on top instead of rebuilding it. | iOS `openPurchases` returns early (`AppShellCoordinator.swift:2066-2072`); a rebuild lost an unshown alert. |
| Review of #394, file outside the list: `managers/PurchasesManager.kt` tracks `awaitingResult`, which `refresh()` leaves and which never guards `buy`. | A resume before Play's result broadcast cleared `purchasing`, so a later error showed no "Error With Purchase". |
| Review of #394, files outside the list: `ui/shell/ShellHubs.kt` (KDoc), `test/…/ui/shell/FarmSwitchPopTest.kt` (the stale-mark case). | The KDoc still said Coming soon. |
| Carry from the ASV-601 review: `pro/PlayConnection.kt` (keeps `connecting` while the client reports CONNECTING; removes a cancelled caller's waiter), `pro/PlayBillingGateway.kt` (passes `connectionState`), `test/…/pro/PlayConnectionTest.kt` (both). | A second start while CONNECTING gets DEVELOPER_ERROR at once and can fail another waiter. |
| Carry from the ASV-601 review: `test/…/pro/PurchasesManagerTest.kt` uses `runBlocking(main) { yield() }`. | `runBlocking(main) {}` could return before the init query ran. |

## Close-out

Commands (JDK 21, SSD SDK, `--no-daemon`):

- `testDebugUnitTest --tests '*.pro.*' '*ui.explore.*' '*ui.shell.*' '*ui.design.StardewComponent*' '*ui.more.*' '*AdsManagerProTest'` → `BUILD SUCCESSFUL in 2m 48s`.
- `assembleDebug lintDebug compileReleaseKotlin` → `BUILD SUCCESSFUL in 4m 39s`.
- The four Python checks: all exit 0.
- The full validate command was not run locally (the Mac is loaded); CI runs it, so that box stays unticked.

Tests added: `ProScreenTest` (18), `ProScreenshotTest` (4, goldens `pro_{free,owned}_{light,dark}.png`), two in `PlayConnectionTest`. Changed: `SprintSevenRoutesTest`, `ShellHubsTest`, `ShellActivityTest` (their Coming soon assertions for Pro).

Seen to fail with the code broken on purpose, then restored:

- Run 1 (25 failures): connect timeout clears `connecting`; waiter removed without `finally`; `openPro()` does not pop; no refresh on resume; model remembered in composition instead of the back-stack entry; Purchase shown to owners; Restore never disabled; no scroll; cancel raises an alert; wrong restore-failed alert; two benefits swapped; Pro row routed to More. Every `ProScreenTest` test failed except the two below, with all four goldens, both new `PlayConnectionTest` tests and the three changed route tests.
- Run 2: a made-up price when the store has none; the free footnote removed. `thePriceIsTheStoresStringOrNothing` and `theFreePageDrawsEveryPart` failed.
- The `PurchasesManagerTest` `yield()` carry is a test-only ordering fix; it has no failing run.

Criterion 1: "restore failure shows the store's message" is met by the fixed line, not Play's text (Decisions).

Left: the real purchase sheet, restore and a pending purchase need a signed test-track build (sprint README, owner steps). The title art carries iOS's "Early Bird Special" badge, as iOS draws it.

Review round (#394): added one test each to `FarmSwitchPopTest` and `PurchasesManagerTest` and two to `ProScreenTest`. `testDebugUnitTest --tests '*.pro.*' '*ui.explore.*' '*ui.shell.*' '*AdsManagerProTest'` → `BUILD SUCCESSFUL in 12m 51s`. Each was seen to fail with its fix removed (the mark clearing; the early return; the error guard back on `purchasing`; `refresh()` not clearing `purchasing`).

Second review round: three tests added to `FarmSwitchPopTest` (a page opened over a Back-reached Today root; reselecting that root; a non-start tab's root reached without the strip keeps its mark), each seen to fail with its guard removed.
