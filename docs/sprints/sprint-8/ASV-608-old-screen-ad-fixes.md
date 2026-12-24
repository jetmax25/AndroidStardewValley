# ASV-608: Fix the old screens' late interstitial and remove the age-gate leftovers

| Status | Layer | Depends on |
|--------|-------|------------|
| done (#408) | ads-iap | ASV-605 (`activities/MainActivity.kt`), ASV-601 (`dagger/AppModule.kt`) |

**Parity row:** `docs/parity/MATRIX.md` → Ads rules + UMP consent
**iOS reference (at `034ccf35`):** `StardewValleyGuide/StardewValleyGuide/AdManager.swift` (`attemptAd`, `deactivateForAdFree`).

Paths: `…/` = `app/src/main/java/com/pickledgames/stardewvalleyguide/`; `test/…/` = `app/src/test/java/com/pickledgames/stardewvalleyguide/`.

## Scope

- BACKLOG 17.2: `…/managers/AdsManager.kt` `onAdLoaded` shows nothing if the user is Pro by then.
- BACKLOG 5.10: delete `…/ads/AdsService.kt`, its `ads_settings` provider in `…/dagger/AppModule.kt` and the injections in `activities/{SplashActivity,MainActivity}.kt` and `fragments/{Villager,Gift,Fish,MuseumItem,CommunityCenterItem,Crop}Fragment.kt` (the fragments' `if (adsService.areAdsEnabled())`, always true, becomes the bare call).
- Nothing else changes on the old screens: same unit ids, same 1-in-6 roll, banner still hidden.

**Files:** deleted `…/ads/AdsService.kt`; edited the files above, `test/…/managers/AdsManagerProTest.kt`. About 100 lines.

## Out of scope

- Turning on the hidden banner (17.1). Frequency caps on old screens (they are replaced at the cut-over).

## Acceptance criteria

- [x] `AdsManagerProTest.anAdThatLoadsAfterProTurnsOnIsNotShown`. Fails if a new owner sees the pending interstitial.
- [x] `grep -r 'AdsService\|ads_settings' app/src/main app/src/debug` finds nothing.
- [x] Validate command green (`.claude/sprint-config.json`): CI run 51500071437 passed on `f5c7039e`, the head merged as #408 (ticked at the sprint close).

## Decisions taken by agents

| Decision | Why |
|---|---|
| 17.1 stays open: the banner stays hidden. | Turning it on changes what free players see today; it goes away at the cut-over. |
| `StardewInterstitialAd` takes `isPro: () -> Boolean` and `onAdLoaded` reads it again. It holds nothing new. | The class has no purchases reference; a check keeps it that way. |
| File outside Files: `test/…/backup/BackupRulesTest.kt` drops its `AdsService.PREFS_NAME` references and `ads_settings` from the decided stores. The include list still must not carry `ads_settings` (old installs have the file). | It does not compile without `AdsService`, and a new `ads_settings` write should now fail it. |
| No UMP on the old screens, and no other change to them. | D11. |

## Close-out

Run after merging `origin/master` with ASV-605 (one conflict, an import in `MainActivity.kt`; `startAdsSdk()` stays before `loadAd`; every test application already overrides `adSdk()`):

- `testDebugUnitTest` for `AdsManagerProTest`, `BackupRulesTest`, `OldScreensBelowActionBarTest`, `StardewAppAdsInitTest`, `AdHostTest`: BUILD SUCCESSFUL.
- `assembleDebug lintDebug`: BUILD SUCCESSFUL. The four Python checks pass.
- The full validate command was not run locally (the Mac is overloaded); CI runs it.

Tests added in `AdsManagerProTest`: `anAdThatLoadsAfterProTurnsOnIsNotShown`, `aFreePlayersAdIsShownWhenItLoads`. Each guard broken once:

| Break | Failed |
|---|---|
| The Pro check in `onAdLoaded` never returns | `anAdThatLoadsAfterProTurnsOnIsNotShown` |
| `onAdLoaded` always returns | `aFreePlayersAdIsShownWhenItLoads` |
| A `getSharedPreferences("ads_settings", 0)` call added to main | `BackupRulesTest.everyFileTheAppWritesIsDecided` |

BACKLOG: closes 5.10, 17.2; 17.1 stays open.
