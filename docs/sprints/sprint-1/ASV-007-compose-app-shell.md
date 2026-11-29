# ASV-007: Build the five-tab Compose shell behind a debug switch

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | ASV-005, ASV-006, ASV-009 |

**Parity row:** `docs/parity/MATRIX.md` → 5-tab shell behind debug switch (decision D11)
**iOS reference (at `034ccf35`):** `Packages/AppShell/Sources/AppShell/AppShellCoordinator.swift` (hub wiring ~178–272), `Packages/CoreUI/Sources/CoreUI/Patterns/Hub/`, `TabIcons.xcassets` and `Icons.xcassets` (Today and Farm icons, see `TabBarAppearance.swift:66-72`)

## Scope

- `ShellActivity` (Compose, Navigation Compose) with the wooden tab strip: **Today | Villagers | Checklists | Farm | Explore**, tab icons from the exported iOS sprites the iOS tab bar uses (`TabBarAppearance.swift`).
- Each hub tab shows its hub screen with every row iOS has, in iOS order, grouped and iconed as iOS. Rows whose feature is not built yet open a shared "Coming soon" placeholder screen naming the feature. Today shows a placeholder.
- A current-farm header bound to `FarmStore` (ASV-006).
- Entry: debug builds only — a "Try the new app" row in the old app's Purchases/More area or a launcher shortcut, gated by `BuildConfig.DEBUG`. Release builds never reach `ShellActivity`.
- Robolectric/Roborazzi screenshots: each of the 5 hubs, light and dark.

## Out of scope

- Any real feature screen (S2+). Tablet two-pane (S9).

## Acceptance criteria

- [x] Screenshot tests for the 5 hubs pass with committed goldens.
- [x] A test asserts each hub's row titles equal the iOS hub's rows (list transcribed in the test with the iOS file:line cited).
- [x] Release build: `ShellActivity` unreachable (manifest/source-set check quoted).
- [x] Validate command green; CI green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Entry is a second launcher entry, "Try the new app", declared on `ShellActivity` in `src/debug/AndroidManifest.xml` (own `taskAffinity`), not a row in the old Purchases screen. | The debug source set is a stronger gate than `BuildConfig.DEBUG`: release has no class and no manifest entry, so nothing can reach it. Touches no old screen. |
| Only `ShellActivity` lives in `src/debug`; the shell UI (`ui/shell/StardewShell.kt`, `ShellHubs.kt`) is in `src/main`, unreachable in release. | Later sprints build feature screens in `main` and the cut-over (S9) makes the shell default; keeping the UI in `main` lets plain JVM tests cover it. |
| "Current-farm header" = iOS's own placement: the Farm hub's Farm Settings row subtitle (iOS `AppShellCoordinator.swift:249`), plus the farm line under Today's placeholder title (`StardewBarTitle(farm:)`). Hub bars stay the name alone, as iOS. | Parity; a new header bar iOS lacks would be undone later. Today shows it so the exit demo sees the current farm on launch. |
| Farm name formatted by a port of iOS `FarmRecord.displayName(for:)` (`farm/FarmDisplayName.kt`): "Sunny" -> "Sunny Farm", "Unnamed"/empty -> "Unnamed Farm". | iOS's one farm-name formatter. |
| `SpriteResolver.warmUp` is called from `ShellActivity.onCreate` (it already runs on an IO thread), not `StardewApp`. | Release never uses the sprite resolver yet; warming in `StardewApp` would parse 470 KB for nothing in release. Test seam: `ShellActivity.spriteWarmUp`. |
| `AppComponent.farmStore()` provision added so the activity gets the singleton `FarmStore` without a Dagger activity binding. | `ActivityModule` (main) cannot name a debug-only class. |
| Each tab is its own Navigation Compose graph with saved state; re-tapping the chosen tab pops to its hub. "Coming soon" routes carry the row index. | iOS: one navigation stack per tab, `UITabBarController` re-tap pops to root. Index avoids URL-encoding titles like "Notes & To-dos". |
| No search slot on hubs; no backdrop art (screens sit on `surfaceScreen`). | Global search is S2 (D12); no backdrop component exists yet (follow-up). |
| Shell screenshots allow a 0.05% pixel difference. | Many nearest-neighbour sprites; same Linux/macOS sampling issue ASV-009 documented for `Map`. A changed title differs by far more. |

## Close-out

- `ShellActivity` (debug only) -> `StardewShell`: wood tab strip Today | Villagers | Checklists | Farm | Explore, iOS strip icons; 4 hubs with all 37 iOS rows in order with icons and groups; every row opens the shared "Coming soon" screen naming its feature; Today is a placeholder with the current farm.
- Tests: `ShellHubsTest` (rows vs iOS with file:line, icons exported, display name, source-set gate), `ShellActivityTest` (warm-up called once with the app context, current farm bound and follows a `SELECTED_FARM_ID` switch, row -> Coming soon -> back, per-tab stacks), `ShellScreenshotTest` (10 goldens `app/src/test/screenshots/shell_*`).
- Release proof: `assembleRelease` merged manifest has 0 `ShellActivity` lines and `app-release-unsigned.apk` dex has 0 `ShellActivity` class definitions (debug: 2 lines, 1 class).
- Known old bug left alone: a fresh install can list "Unnamed" twice.

