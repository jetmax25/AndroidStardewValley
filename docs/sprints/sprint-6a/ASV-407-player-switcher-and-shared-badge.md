# ASV-407: Add the player switcher and the Shared badge to the bar, and pop the other tabs on a player switch

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | ASV-402 (`StardewShell.kt`), ASV-405, ASV-449 (catalog, `ANDROID.md`) |

**Parity row:** `docs/parity/MATRIX.md` → Co-op players, per-player/shared progress
**iOS reference (at `034ccf35`):** `Packages/AppShell/Sources/AppShell/AppShellCoop.swift:16-87` (`CoopScreen`: each screen's sources; `chrome` = switcher when any source is per-player, Today always; else the Shared badge), `:133-137` (`coopScoped`, root builders only), `:141-152` (`installCoopChrome`: only with more than one player; before the Report button), `:196-202` (`switchPlayer`), `:214-240` (`reloadForPlayerSwitch`: the other tabs pop to root, the visible top screen and Today re-read); `Packages/CoreUI/Sources/CoreUI/Components/StardewPlayerSwitcherChip.swift:4, 28-32, 73-114` (an initials avatar of the viewed player with a menu titled "Viewing", one checked row per player; label "Player", hint "Chooses whose progress this screen shows"; ids `coop.playerSwitcher`, `coop.playerSwitcher.<id>`; choosing the current player does nothing), `StardewSharedBadge.swift:14-16` ("Shared", `coop.sharedBadge`, hint "Every player on this farm shares this progress"); tests `AppShellTests/CoopChromeTests.swift`, `ProgressScopeTableTests.swift`.

**The only S6a edit of `ui/design/StardewHub.kt`; the last of `ui/shell/StardewShell.kt`.**

## Scope

- New `…/ui/design/StardewInitialsAvatar.kt` (initials of a name in a round tile; also ASV-410's pack-villager avatar), `…/ui/design/StardewPlayerSwitcher.kt` (the chip and its menu), `…/ui/design/StardewSharedBadge.kt`.
- `…/ui/design/StardewHub.kt` `StardewBarTitle`: a `coop: CoopChrome?` slot drawn before the Report button (`onReport`); null draws exactly today's bar (every existing `shell_*`, bar and screen golden unchanged).
- New `…/ui/shell/CoopScreens.kt`: Android's `CoopScreen` table, each screen with its domains (iOS names; `fishNames` → `fish`, `eventIds` and `villagerEventIds` Android's columns, `.world` → `ccStandard` / `museum`), `chrome` derived from `ProgressScope.of` as iOS; and `rememberCoopChrome(screen)`: reads `LocalShellEnvironment.current.coop` / `viewedPlayer`; returns null on a farm with one player; choosing a player calls `CoopPlayers.setViewedPlayer` (never a check-off).
- `…/ui/shell/StardewShell.kt` (after ASV-402): a change of the viewed player id (`distinctUntilChanged`) pops every other tab to its root, as a farm switch does; the visible stack stays and re-reads through flows (README decision 9).
- Catalog: `ComponentCatalog.kt` entries and goldens `component_player_switcher_{light,dark}`, `component_shared_badge_light`, `component_initials_avatar_light`; `docs/design-system/ANDROID.md` rows.

## Out of scope

- Mounting on screens (ASV-411, 412, 413; 6b ASV-481). Co-op Perfection (ASV-414).

**Files:** new `…/ui/design/{StardewInitialsAvatar,StardewPlayerSwitcher,StardewSharedBadge}.kt`, new `…/ui/shell/CoopScreens.kt`; `…/ui/design/StardewHub.kt`, `…/ui/shell/StardewShell.kt`, `app/src/debug/…/ui/design/catalog/ComponentCatalog.kt`, `app/src/testDebug/…/ui/design/catalog/ComponentScreenshotTest.kt`, `docs/design-system/ANDROID.md`; tests new `test/…/ui/shell/{CoopScreensTest,CoopChromeTest}.kt`, `test/…/ui/design/StardewPlayerSwitcherTest.kt`. About 500 lines.

## Acceptance criteria

- [x] `CoopScreensTest` ports `testTheMountTableFollowsProgressScope`, `testEveryPerPlayerDomainAScreenReadsIsInItsSources` (each screen's sources against the domains its Android model reads, by a list the test owns), and `ProgressScopeTableTests` `testEveryDeclaredDomainIsClassified`.
- [x] `CoopChromeTest` (`RoomTestDb`): `testTheSharedBadgeShowsOnlyWithMoreThanOnePlayer`, `testEachScreenShowsItsChromeOnlyOnACoopFarm` (on a host-only farm the bar has no chip), `testChoosingAPlayerViewsThemAndRebuildsTheScreens` (the other tabs at their roots by `currentRoute()`), `testRosterEditsAndSwitchesNeverFireACheckOffOrAMilestone` (no completion row written), `testAPlayerSwitchDoesNotRunTheDayHook` (the farm date unchanged).
- [x] `StardewPlayerSwitcherTest`: the menu titled "Viewing" lists the players with the viewed one checked; choosing it again calls nothing; label "Player" and the hint are the accessibility label and state.
- [x] The four new component goldens; no existing golden changes.
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| `StardewInitialsAvatar` lands here, not in ASV-410. | The chip draws it (iOS `StardewPlayerSwitcherChip.swift:4`); ASV-410 reuses it. |
| The co-op item sits outermost at the bar's trailing edge, Report to its left. | iOS `installCoopChrome` inserts it at index 0 of `rightBarButtonItems`, which UIKit draws outermost; "before the Report button" read as that array order. |
| The avatar is round by default, with a `shape` parameter. | The ticket says a round tile (the chip); iOS's villager portrait is a square, so ASV-410 passes its own shape. |
| `CoopScreen.sources` adds the per-player domains Android's models read beyond iOS's list: Today `friendshipHearts`, `friendshipDating`, `villagerEventIds`, `quest`; Achievements `skillLevel`; Equipment `mastery`; Perfection `eradication`. | `testEveryPerPlayerDomainAScreenReadsIsInItsSources` requires it; no chrome changes (all were already switcher screens). |
| The watch follows `combine(currentFarmId, viewedPlayer)`, distinct, and Today's own root (the default `todayRoot`, now nullable) starts it. | ASV-402 review note 1; a custom `todayRoot` (the shell goldens) does not start it, so it may draw with no environment. |
| `ShellProgressKeys.onRead` (a `@VisibleForTesting` seam in `StardewShell.kt`) sees every pair the watch reads. | The activity-level tests (ASV-405 review) need what the re-created shell reads first and that no host follows; no screen draws the chip in the activity before ASV-411. |
| The activity-level tests are a new file, `app/src/testDebug/.../ui/shell/ShellPlayerSwitchTest.kt`, not `ShellActivityTest.kt`. | Brief: a new file unless `ShellActivityTest` is needed; it is not. Recorded as a file outside the Files line. |

## Close-out

- Validation (local, 4 GB heap): `testDebugUnitTest` + `verifyRoborazziDebug` 2609 tests, 1 failure (`ShellHubsTest.releaseBuild_cannotReachShellActivity`: a KDoc in `StardewShell.kt` named the activity; fixed, re-run green); `lintDebug` green; the four python checks green. `assembleDebug`/`performanceTest` left to CI. `CoopScreensTest` caught `friendshipDating` read by Today but missing from its sources before the fix (the test can fail).
- Files outside the Files line: new `app/src/testDebug/java/com/pickledgames/stardewvalleyguide/ui/shell/ShellPlayerSwitchTest.kt` (ASV-405 / ASV-402 review tests with the real `ShellActivity`).
- New goldens: `component_player_switcher_light.png`, `component_player_switcher_dark.png`, `component_shared_badge_light.png`, `component_initials_avatar_light.png` (all exact, text and shapes only). No existing golden changes.
- Co-op writes: the switcher only calls `CoopPlayers.setViewedPlayer` on the farm current at the tap; `rememberCoopChrome`'s KDoc states that a co-op screen's writes ask `CoopPlayers.viewedPlayerId(farmId)` at write time.
