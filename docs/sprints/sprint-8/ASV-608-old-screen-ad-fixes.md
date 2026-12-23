# ASV-608: Fix the old screens' late interstitial and remove the age-gate leftovers

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ads-iap | ASV-605 (`activities/MainActivity.kt`), ASV-601 (`dagger/AppModule.kt`) |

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

- [ ] `AdsManagerProTest.anAdThatLoadsAfterProTurnsOnIsNotShown`. Fails if a new owner sees the pending interstitial.
- [ ] `grep -r 'AdsService\|ads_settings' app/src/main app/src/debug` finds nothing.
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| 17.1 stays open: the banner stays hidden. | Turning it on changes what free players see today; it goes away at the cut-over. |

## Close-out

(Implementer fills: commands run with their result lines, tests added, screenshots, anything left.)
