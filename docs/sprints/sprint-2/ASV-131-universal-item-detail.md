# ASV-131: Universal item detail: the screen, "Report incorrect info", and the `item/{id}` route on every tab

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | ASV-127, ASV-128, ASV-129, ASV-130 |

**This is the "S2 universal item detail" ticket S3 waits on** (ASV-171 Gifts list; ASV-169/170 item taps). It lands the route and the screen; ASV-132 and ASV-133 fill sections into the same screen without shell edits.

**Parity row:** `docs/parity/MATRIX.md` → Universal item detail + Report incorrect info
**iOS reference (at `034ccf35`):** `Packages/ItemDetailFeature/Sources/ItemDetailFeature/ItemDetailView.swift:25-97` (body, missing item, header, "How to get it now" with the "Show all seasons" switch), `:174-178` (report button), `:210-273` (`SellPrices`: each price beside the `Gold` icon on a card); `ItemDetailFeature.swift:84-122` (re-read on every appearance); `AppShellCoordinator.swift:2301-2346` (`openItem` single entry), `:2426-2465` (`makeItemScreen`: report → `presentReportIssue`).

## Scope

- `ui/itemdetail/ItemDetailScreen.kt`: on the backdrop (ASV-128), scrolling: `StardewDetailHeader(name, Sprite(spriteKey), line = category)`; the sell-price card (`Gold` art at 18 dp scaled, quality left, price right; stacked at the largest font scales); plank "How to get it now" with the empty/out-of-season message (centred row), source rows (subtitle = conditions, `Opens` accessory and tap only when linked), "Show all seasons" switch in a card only when `canShowAllSeasons`; then slots `lovedBy`, `neededFor`, `status` (empty until ASV-132/133) and the button column with "Report incorrect info" (ASV-127 button → ASV-130 `DATA_ISSUE` with `reportContext`). A missing item: header with blank art and the centred row "This item isn't in the guide.".
- `ui/itemdetail/SellPrices.kt`, `ui/itemdetail/ItemSources.kt`.
- Shell (**S2 shell edit 1 of 3**): `ui/shell/StardewShell.kt` gets an `item/{id}` destination inside every tab's graph (a result pushes on the tab it was opened from, back returns), an `openItem(id)` callback passed to screens, a shared "Coming soon <feature>" route by feature name (`tab/<key>/soon/named/{feature}`) for destinations not built yet, a **villager route `villager/{name}` and a schedule route `villager/{name}/schedule` in every tab's graph** (schedule shown as Coming soon "Schedule" until S3 fills it) (`{name}` = the `Villagers.json` row `name`, URL-encoded with `Uri.encode`), shown as Coming soon "Villagers" until S3 ASV-167/169 render the villager detail there. iOS pushes the villager detail on the current tab (`makeItemScreen` → `pushVillagerDetail(name:on: nav)`), hence every tab. S2 links to villagers (item detail Loved by, Today rows, search results) always navigate to this route, so S3 never repoints them; `ui/shell/ShellEnvironment.kt` (new): a `CompositionLocal` holding `GuideData`, `FarmStore` and the feedback composer; `dagger/AppComponent.kt` + `AppModule.kt`: a singleton `GuideData` (`AssetGuideDataSource`) and `guideData()` provision; `src/debug/.../ShellActivity.kt` provides the environment.
- Strings: `itemdetail/ItemDetailStrings.kt` (ASV-129) extended; no `res/values` edits.

Files: `app/src/main/java/com/pickledgames/stardewvalleyguide/ui/itemdetail/{ItemDetailScreen,SellPrices,ItemSources}.kt`, `itemdetail/ItemDetailStrings.kt`, `ui/shell/{StardewShell,ShellEnvironment}.kt`, `dagger/{AppComponent,AppModule}.kt`, `app/src/debug/java/.../ui/shell/ShellActivity.kt`, tests `app/src/test/.../ui/itemdetail/ItemDetailScreenTest.kt`, `ItemDetailScreenshotTest.kt`, `app/src/testDebug/.../ui/shell/ShellActivityTest.kt` (extended). Does not edit `ShellHubs.kt`. The singleton `GuideData` binding is this ticket's; if S3 ASV-167 needs it before this merges, S3 adds it and this ticket reuses it (one binding: whichever merges second adds none).

## Out of scope

- Loved by and Needed for (ASV-132); Your status, the domain-detail row (ASV-133); Show on map (S7); Add to to-do (S6); tablet split detail (S9).

## Acceptance criteria

- [x] Goldens: `item_parsnip_{light,dark}` (summer farm: out-of-season message), `item_parsnip_all_seasons_light`, `item_fried_egg_light` (table price, no source), `item_missing_light`.
- [x] `ItemDetailScreenTest`: the switch shows only when it reveals more and toggling lists all sources; a linked source opens `item/(O)472` on the same tab and back returns; "Report incorrect info" calls the composer with "Item: Parsnip"; a farm season change re-reads the sources.
- [x] `ShellActivityTest`: `openItem("(O)24")` from the Explore and Villagers tabs pushes onto that tab; re-tapping the tab pops to its hub; the named Coming soon route shows its feature; `villager/{name}` with a name containing a space and a dot round-trips (URL-encoded) on every tab and shows Coming soon "Villagers".
- [x] Release build: still no `ShellActivity` (manifest and dex check as ASV-007).
- [x] Validate command green; CI green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Shared routes are prefixed by the tab: `tab/<key>/item/{id}`, `tab/<key>/villager/{name}`, `tab/<key>/villager/{name}/schedule`, `tab/<key>/soon/named/{feature}` (`ShellRoutes`). | Navigation needs a route to be unique across the whole graph; the prefix is what makes "push on the tab it was opened from" work, as the existing `tab/<key>/soon/{row}` does. |
| The shared destinations are registered by one function, `NavGraphBuilder.sharedTabDestinations(tab, navigator)`, called inside each tab's `navigation {}` block. | S3 ASV-167 moves the Villagers graph out of `StardewShell.kt`; its own graph builder calls the same function, so the routes stay on every tab with no copy. |
| `openItem` / `openVillager` / `openVillagerSchedule` / `openComingSoon` live on `ShellNavigator(navController)`, each taking the tab; a screen gets them as callbacks bound to its own tab (the item screen's `onOpenItem`). They are not in `ShellEnvironment`. | iOS `openItem(_:on: nav)` takes the opener's stack; a callback bound to the tab cannot push on the wrong one. `ShellEnvironment` holds only services (`GuideData`, `FarmStore`, the feedback composer). |
| The villager and schedule placeholders show the villager's name under the title ("Villagers, Mr. Qi"), through `ComingSoonScreen`'s existing subtitle line. | Makes the URL-encoded round trip visible and testable; S3 replaces the destination. |
| Status-bar padding moved from the `NavHost` into each destination (hub, Coming soon, item screen). The item screen puts `stardewBackground()` on its full-size root, then the status-bar inset, then `verticalScroll`. | PR #64 review: the backdrop must cover the viewport under the system bars and never sit after a `verticalScroll`. The shell goldens are unchanged (Robolectric has no status-bar inset). |
| The sell prices stack at iOS's accessibility sizes, measured as `body` drawn at 28 sp or more (iOS AX1's body size). | Android has one font scale; this is the same growth measure `scaledSize` uses. |
| Before the tables are read the screen draws only the backdrop. | Otherwise a real item flashes "This item isn't in the guide." for a frame. |
| One `ItemDetailViewModel` per back-stack entry (`viewModel(key = "item/<id>")` in the entry's store); the screen hosts `FeedbackAlertHost` for the environment's composer. | Each pushed item keeps its own "Show all seasons" state; ASV-130 says the screen that calls `present` hosts the alert. |
| `ItemDetailContent` takes `lovedBy`, `neededFor` and `status` slots, empty by default. | ASV-132/133 fill them inside `ItemDetailScreen.kt` with no shell edit. |
| iOS report-button tests ported: `ItemDetailTests.testTheReportButtonSendsTheItemContextFromThisStack`, `FeedbackComposerTests.testReportButtonShowsItsTitle…` (title is the words and the TalkBack name) and `testReportButtonInstallsOnce…` (one button). Not ported: `testReportButtonSendsTheContextAsItStandsWhenTapped`, `testReportContextFormatting` (the navigation-bar report button and its `ReportIncorrectInfo.context`, which the item screen does not use) and `testTheRoundReportButtonIsACapsuleAtAnyHeight` (the schedule's floating button, S3). | The item screen has its own in-body button (iOS `ItemDetailHostingController` is not a `ReportableScreen`); the bar and round buttons belong to the screens that install them. |
| `ShellActivity` gets a `guideDataProvider` seam and exposes its `navigator` (`@VisibleForTesting`). | Same pattern as the existing `farmStoreProvider`; `ShellActivityTest` opens the shared routes, which no hub row links to yet. |

## Close-out

- New `ui/itemdetail/ItemDetailScreen.kt` (stateful screen from the shell environment, `ItemDetailContent` with the ASV-132/133 slots), `SellPrices.kt` (`Gold` coin at 18 dp scaled with `body`, stacked at the accessibility sizes), `ItemSources.kt` (plank, centred message, source rows with `Opens` only when linked, "Show all seasons" `StardewSwitch` only when `canShowAllSeasons`). Strings added to `itemdetail/ItemDetailStrings.kt`.
- Shell edit 1 of 3: `StardewShell.kt` adds `sharedTabDestinations` (item, villager, villager schedule, named Coming soon) to every tab's graph, `ShellRoutes` (`Uri.encode` arguments) and `ShellNavigator`; status-bar padding moved into each destination. New `ShellEnvironment.kt` (`LocalShellEnvironment`: `GuideData`, `FarmStore`, `FeedbackComposer`). Dagger: the one singleton `GuideData` (`AssetGuideDataSource`) in `AppModule` and `AppComponent.guideData()`. `ShellActivity` provides the environment.
- Tests: `ItemDetailScreenTest` 7/7, `ShellActivityTest` 9/9 (4 new), `ItemDetailScreenshotTest` 5 goldens (`item_parsnip_{light,dark}`, `item_parsnip_all_seasons_light`, `item_fried_egg_light`, `item_missing_light`); the 10 `shell_*` goldens re-recorded unchanged.
- Release proof: `assembleRelease` merged manifest has 0 `ShellActivity` lines, `app-release-unsigned.apk` dex has 0 `ShellActivity` class definitions (debug: 2 lines, 1 class); `ShellHubsTest.releaseBuild_cannotReachShellActivity` passes.
- Validate command: `BUILD SUCCESSFUL`, lint "no errors or warnings", the four Python checks ok, exit 0. CI `build` green on PR #74 (run 46343018962).
