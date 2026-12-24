# ASV-606: Show interstitials under the iOS frequency rules

| Status | Layer | Depends on |
|--------|-------|------------|
| done (#409) | ads-iap | ASV-605 (`ads/AdHost.kt`, `ui/shell/ShellServices.kt`), ASV-602 (`openPro()`), ASV-603, ASV-604 (`LaunchCounter`) |

**Parity row:** `docs/parity/MATRIX.md` → Ads rules + UMP consent
**iOS reference (at `034ccf35`):** `StardewValleyGuide/StardewValleyGuide/AdManager.swift`, `Ads/AdHostController.swift:87-105`, `Packages/AppShell/Sources/AppShell/DetailDwellTracker.swift`; tests `AdFrequencyPolicyTests`, `AdHostControllerTests`.

Paths: `…/` = `app/src/main/java/com/pickledgames/stardewvalleyguide/`; `test/…/` = `app/src/test/java/com/pickledgames/stardewvalleyguide/`.

## Scope

- `…/ads/AdFrequencyPolicy.kt`: 3 interstitial-free launches (allowed when launch count > 3); at most 3 full-screen per session; at least 180 s apart; 120 s quiet after a check-off (any `FarmWrite.CheckOff` or `QuietOnly`); dwell of at least 7 s; each eligible exit shows with chance 1 in 4 (`placementOdds = 3`), or if the last chosen one had no ad loaded; upsell instead of the ad with chance 1 in 4, at most 2 per session, counting against the caps; a loaded ad older than 55 min is reloaded. Suppression only ever extends (`suppress(seconds)` is public for ASV-607).
- `…/ads/InterstitialAds.kt`: preload after `AdHost` may request ads; the guards of iOS `attemptAd` (skip the attempt right after an ad was shown, and the next one, as iOS); record show and dismiss; discard everything on Pro; upsell calls `openPro()`.
- `…/ads/DetailDwellTracker.kt`: kinds villager page, villager schedule, crop page. Clock restarts each time the screen resumes. Report only when the screen is popped for good: not when covered by a push or on a tab switch, not when popped onto, or past, an item detail or Today (iOS `TrackingScreen`), and not for a farm-switch pop.
- Unit ids: villager and schedule `ca-app-pub-5594325776314197/6267368292`, crop `…/7443050293`; debug `ca-app-pub-3940256099942544/1033173712`.
- **Process-wide**: the policy, its counts and times, the quiet period, suppression and the loaded ad live once per process, not in the per-activity `ShellServices`, so a rotation resets nothing.
- Wired in `ShellServices` (`store.writes` in its constructor; the nav controller only reaches it through `Provide`, where the dwell tracker and the Pro upsell are attached in a `DisposableEffect`).

**Files:** new `…/ads/{AdFrequencyPolicy,InterstitialAds,DetailDwellTracker}.kt`, `test/…/ads/{AdFrequencyPolicyTest,InterstitialAdsTest,DetailDwellTrackerTest}.kt`; edited `…/ui/shell/ShellServices.kt`, `…/ads/{AdSdk,AdHost}.kt`, `test/…/ads/FakeAdSdk.kt`. About 600 lines.

Carried from ASV-623's review (tests): `test/…/reminders/{LatestOnlyTest,ReminderSchedulerTest,ReminderRefreshesTest}.kt`, `test/…/ui/reminders/ProSettingsRouteTest.kt`; `…/reminders/ProSettingsModel.kt` (`ReminderRefreshes.run` returns its `Job` so a test can wait on it).

## Out of scope

- Rewarded ads and the 3-day trial: nothing in iOS at `034ccf35` presents them. Old screens' `AdsManager` (ASV-608).

## Acceptance criteria

- [x] `AdFrequencyPolicyTest` ports all of `AdFrequencyPolicyTests` (no history allowed; ad-free never; launches 1-3 none, 4 allowed; quiet 119 s no / 121 s yes; session cap; 180 s spacing; the documented values). The ad-unit cases become: debug uses Google test ids.
- [x] `InterstitialAdsTest` (seeded random): under 7 s never, 7 s attempts; Pro never; placements map; upsell cap 2; a check-off starts the quiet period. Fails if a free user's fourth launch never attempts an ad or a Pro user's does.
- [x] `InterstitialAdsTest.recreatingTheActivityKeepsTheCapsAndTheQuietPeriod`. Fails if a rotation lets a fourth ad through.
- [x] `DetailDwellTrackerTest` with a real `NavHost`: each pop rule above.
- [x] Validate command green (`.claude/sprint-config.json`): CI run 51505672222 passed on `7adac3e6`, the head merged as #409 (ticked at the sprint close).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Schedule reuses the villager unit; no new ids. | The Android repo has none for schedules; creating units is an owner action. |
| No gift-detail placement. | iOS's gift detail screen is unreachable (its own header comment, SVG-486). |
| Schedule shares the villager's placement, so also its loaded ad and its "no ad last time" mark (iOS keeps one per kind). | One unit, so one ad to hold. |
| A chosen exit that finds no ad loaded asks for one again (iOS does not). | Without it one failed load ends that placement's ads for the process. It changes no showing limit. |
| The dwell report waits for the screen popped onto to resume; another navigation or a stopped activity before that drops it. | iOS reports in `didShow`, after the transition, and nothing may show after the player leaves the app. `openPro()` and widget links, which pop and then push, report nothing. |
| Back from a tab's top screen is judged by tab: a screen on another tab means the detail was saved, not popped. | Navigation saves a tab's stack on a switch. |
| The upsell is recorded when taken; an interstitial when it reaches the screen. A failed show counts against no cap. | As iOS. |
| The dwell tracker reads `NavController.currentBackStack`, which Navigation restricts to its own libraries (`@SuppressLint`). | No public call lists the entries under the top; the pop rules need them, and the tracker's tests cover each. |
| `AdHost.sdk` and `AdHost.isPro` are readable. | `ShellServices` preloads with the activity's own SDK and entitlement, after `mayRequestAds`. |

## Close-out

**Commands.** Own test classes and those of the code touched (`ads`, `reminders`, `ui.reminders`, `ui.shell`, `ui.more`, `checkoff`), `assembleDebug lintDebug` and the Python checks: see the pull request for the result lines. The full validate command was not run locally; CI runs it. No test makes a real ad request (`FakeAdSdk`; `GmsAdSdk` cannot be built under Robolectric).

**Tests added.** `AdFrequencyPolicyTest`, `DetailDwellTrackerTest` (real `NavHost`), `InterstitialAdsTest` (including the `ShellServices` wiring), `ReminderRefreshesTest`, `ProSettingsRouteTest.aRefreshOnSpring4SchedulesSpring5sReminder`.

**Each guard broken once, and the test that failed.**

| Broken | Failed |
|---|---|
| Policy: ad-free, three free launches, quiet period, session cap, 180 s gap, suppression only extends, upsell cap, counting a showing | the `AdFrequencyPolicyTest` case of that name |
| Tracker: covered, tab switch, onto item/Today, past an item page, never shown, app stopped mid-pop, clock restart | the matching `DetailDwellTrackerTest` case |
| Interstitials: 7 s, Pro at the exit / load / arrival, loading and loaded guards, debug unit, placement map, resumed, policy, both passed-over exits, showing, no-roll, odds, age, retry, upsell and showing records, reload and flag on close, quiet for both writes, `suppress` | the matching `InterstitialAdsTest` case |
| Wiring: process-wide default, the shell's session, store writes, waiting for `mayRequestAds`, preload, discard on Pro, dwell attach, upsell opens Pro | the matching `InterstitialAdsTest` case |
| `LatestOnly` without its lock | `LatestOnlyTest` |
| `ReminderRefreshes.run` on a plain `scope.launch` | `ReminderRefreshesTest` |
| The thread-state assertion in `theClockIsReadInsideTheStep` | that test, which finished instead of hanging |
| An empty reminder plan | `ProSettingsRouteTest.aRefreshOnSpring4SchedulesSpring5sReminder` |

**Left.** Nothing seen on a device: whether a test interstitial loads depends on Google's servers. A detail left within moments of a check-off made on it relies on the write being reported before the pop finishes.
