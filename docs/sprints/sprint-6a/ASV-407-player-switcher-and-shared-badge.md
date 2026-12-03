# ASV-407: Add the player switcher and the Shared badge to the bar, and pop the other tabs on a player switch

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-402 (`StardewShell.kt`), ASV-405, ASV-449 (catalog, `ANDROID.md`) |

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

- [ ] `CoopScreensTest` ports `testTheMountTableFollowsProgressScope`, `testEveryPerPlayerDomainAScreenReadsIsInItsSources` (each screen's sources against the domains its Android model reads, by a list the test owns), and `ProgressScopeTableTests` `testEveryDeclaredDomainIsClassified`.
- [ ] `CoopChromeTest` (`RoomTestDb`): `testTheSharedBadgeShowsOnlyWithMoreThanOnePlayer`, `testEachScreenShowsItsChromeOnlyOnACoopFarm` (on a host-only farm the bar has no chip), `testChoosingAPlayerViewsThemAndRebuildsTheScreens` (the other tabs at their roots by `currentRoute()`), `testRosterEditsAndSwitchesNeverFireACheckOffOrAMilestone` (no completion row written), `testAPlayerSwitchDoesNotRunTheDayHook` (the farm date unchanged).
- [ ] `StardewPlayerSwitcherTest`: the menu titled "Viewing" lists the players with the viewed one checked; choosing it again calls nothing; label "Player" and the hint are the accessibility label and state.
- [ ] The four new component goldens; no existing golden changes.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| `StardewInitialsAvatar` lands here, not in ASV-410. | The chip draws it (iOS `StardewPlayerSwitcherChip.swift:4`); ASV-410 reuses it. |

## Close-out

(Implementer fills.)
