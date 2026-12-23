# ASV-606: Show interstitials under the iOS frequency rules

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ads-iap | ASV-605 (`ads/AdHost.kt`, `ui/shell/ShellServices.kt`), ASV-602 (`openPro()`), ASV-603, ASV-604 (`LaunchCounter`) |

**Parity row:** `docs/parity/MATRIX.md` → Ads rules + UMP consent
**iOS reference (at `034ccf35`):** `StardewValleyGuide/StardewValleyGuide/AdManager.swift`, `Ads/AdHostController.swift:87-105`, `Packages/AppShell/Sources/AppShell/DetailDwellTracker.swift`; tests `AdFrequencyPolicyTests`, `AdHostControllerTests`.

Paths: `…/` = `app/src/main/java/com/pickledgames/stardewvalleyguide/`; `test/…/` = `app/src/test/java/com/pickledgames/stardewvalleyguide/`.

## Scope

- `…/ads/AdFrequencyPolicy.kt`: 3 interstitial-free launches (allowed when launch count > 3); at most 3 full-screen per session; at least 180 s apart; 120 s quiet after a check-off (any `FarmWrite.CheckOff` or `QuietOnly`); dwell of at least 7 s; each eligible exit shows with chance 1 in 4 (`placementOdds = 3`), or if the last chosen one had no ad loaded; upsell instead of the ad with chance 1 in 4, at most 2 per session, counting against the caps; a loaded ad older than 55 min is reloaded. Suppression only ever extends (`suppress(seconds)` is public for ASV-607).
- `…/ads/InterstitialAds.kt`: preload after `AdHost` may request ads; the guards of iOS `attemptAd` (skip the attempt right after an ad was shown, and the next one, as iOS); record show and dismiss; discard everything on Pro; upsell calls `openPro()`.
- `…/ads/DetailDwellTracker.kt`: kinds villager page, villager schedule, crop page. Clock restarts each time the screen resumes. Report only when the screen is popped for good: not when covered by a push or on a tab switch, not when popped onto, or past, an item detail or Today (iOS `TrackingScreen`), and not for a farm-switch pop.
- Unit ids: villager and schedule `ca-app-pub-5594325776314197/6267368292`, crop `…/7443050293`; debug `ca-app-pub-3940256099942544/1033173712`.
- **Process-wide**: the policy, its counts and times, the quiet period, suppression and the loaded ad live once per process, not in the per-activity `ShellServices`, so a rotation resets nothing.
- Wired in `ShellServices` (it already has the nav controller and `store.writes`).

**Files:** new `…/ads/{AdFrequencyPolicy,InterstitialAds,DetailDwellTracker}.kt`, `test/…/ads/{AdFrequencyPolicyTest,InterstitialAdsTest,DetailDwellTrackerTest}.kt`; edited `…/ui/shell/ShellServices.kt`, `…/ads/AdSdk.kt`. About 600 lines.

## Out of scope

- Rewarded ads and the 3-day trial: nothing in iOS at `034ccf35` presents them. Old screens' `AdsManager` (ASV-608).

## Acceptance criteria

- [ ] `AdFrequencyPolicyTest` ports all of `AdFrequencyPolicyTests` (no history allowed; ad-free never; launches 1-3 none, 4 allowed; quiet 119 s no / 121 s yes; session cap; 180 s spacing; the documented values). The ad-unit cases become: debug uses Google test ids.
- [ ] `InterstitialAdsTest` (seeded random): under 7 s never, 7 s attempts; Pro never; placements map; upsell cap 2; a check-off starts the quiet period. Fails if a free user's fourth launch never attempts an ad or a Pro user's does.
- [ ] `InterstitialAdsTest.recreatingTheActivityKeepsTheCapsAndTheQuietPeriod`. Fails if a rotation lets a fourth ad through.
- [ ] `DetailDwellTrackerTest` with a real `NavHost`: each pop rule above.
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Schedule reuses the villager unit; no new ids. | The Android repo has none for schedules; creating units is an owner action. |
| No gift-detail placement. | iOS's gift detail screen is unreachable (its own header comment, SVG-486). |

## Close-out

(Implementer fills: commands run with their result lines, tests added, screenshots, anything left.)
