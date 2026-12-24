# ASV-605: Ask consent with UMP, then show the banner, with privacy options in More

| Status | Layer | Depends on |
|--------|-------|------------|
| done (#403) | ads-iap | ASV-604 (`ui/shell/ShellServices.kt`), ASV-601 (`ProPurchases.refresh`), ASV-620 (`app/build.gradle`, `gradle/libs.versions.toml`), ASV-623 (`ui/more/MoreRoutes.kt`) |

**Parity row:** `docs/parity/MATRIX.md` → Ads rules + UMP consent
**iOS reference (at `034ccf35`):** `StardewValleyGuide/StardewValleyGuide/Ads/AdHostController.swift`, `Ads/PrivacyOptions.swift`; tests `StardewValleyGuideTests` `AdHostControllerTests`.

Paths: `…/` = `app/src/main/java/com/pickledgames/stardewvalleyguide/`; `test/…/` = `app/src/test/java/com/pickledgames/stardewvalleyguide/`.

## Scope

- Add `com.google.android.ump:user-messaging-platform:4.0.0` (already pulled in by play-services-ads) through `gradle/libs.versions.toml`.
- `…/ads/AdSdk.kt` (seam over UMP and MobileAds) and `…/ads/AdHost.kt`, owned by `ShellServices`. Order:
  1. Once per process, for **every** player, call `ProPurchases.refresh()`, as iOS does at each launch (`AppDelegate.swift:35-36`): it finds purchases made elsewhere and retries a failed acknowledgement, which Play would otherwise refund. If the saved flag is Pro, do not wait for it and stop: no consent, no SDK, no ad request. Otherwise await it (at most 5 s); Pro now → stop.
  2. UMP `requestConsentInfoUpdate` (on error log and continue) → `loadAndShowConsentFormIfRequired` (log errors).
  3. Only if `canRequestAds` and still free: `MobileAds.initialize`, then an anchored adaptive banner.
  Re-check Pro after every asynchronous step. Consent runs once per process.
- Banner: above the wood tab strip through a `LocalShellBanner` slot read by `ui/shell/StardewShell.kt` (content ends at the banner top); zero height until an ad arrives, 1 s fade. Turning Pro collapses and destroys it at once.
- Unit ids: live banner `@string/banner_ad_id` (`ca-app-pub-5594325776314197/5332464105`); debug `ca-app-pub-3940256099942544/9214589741`.
- Debug EEA test: when the launch intent has boolean extra `ump_eea`, set `ConsentDebugSettings` `DEBUG_GEOGRAPHY_EEA` (debug builds only; emulators are test devices).
- Privacy options: `…/ads/UmpPrivacyOptions.kt` implements `PrivacyOptionsPresenting` (`more/MoreModel.kt`): `isRequired` = status `REQUIRED`; `present` on the main thread, once per visit (a double tap shows one form; BACKLOG 15.17). Make it the default of `moreDestinations(privacyOptions=)`; replace `MoreScreenTest.theRoutePassesNoPrivacyOptionsUntilS8`.
- BACKLOG 5.9: `StardewApp.onCreate` no longer initializes the ads SDK. Keep `initializeAds()` for overrides and add a public `startAdsSdk()` that calls it; old `activities/MainActivity.kt` calls it only when not Pro.
- `StardewApp` supplies the `AdSdk` through an open method, so test applications return a no-op one.

**Files:** new `…/ads/{AdSdk,AdHost,UmpPrivacyOptions}.kt`, `test/…/ads/{AdHostTest,UmpPrivacyOptionsTest}.kt`; edited `app/build.gradle`, `gradle/libs.versions.toml`, `…/ui/shell/{ShellServices,StardewShell}.kt`, `…/ui/more/MoreRoutes.kt`, `…/StardewApp.kt`, `…/activities/MainActivity.kt`, `test/…/{StardewAppAdsInitTest,farm/DailyDomainRegistrationsTest,managers/AdsManagerProTest,activities/OldScreensBelowActionBarTest,ui/more/MoreScreenTest}.kt`. About 500 lines.

## Out of scope

- Interstitials (ASV-606). The old screens' banner stays hidden and unchanged (BACKLOG 17.1). ATT (iOS only). Publishing the consent message (owner step).

## Acceptance criteria

- [x] `AdHostTest` (fake `AdSdk`) ports: Pro does no ad work but Play is still asked once, and an unacknowledged purchase is acknowledged; entitlement check completes before any ad work; an owned entitlement never reaches consent; buying during consent stops the SDK; buying while the SDK starts loads no banner; consent runs once; a consent error still follows `canRequestAds`; no ad leaves no gap; content ends at the banner top; removing twice or with no banner is safe; a test purchase removes the banner and the next start skips ads. Split-view, UIKit inset and layout-pass cases are listed as not applicable. Fails if an ad is requested before consent or for a Pro user.
- [x] `UmpPrivacyOptionsTest` and `MoreScreenTest`: the Privacy section shows only when required; a double tap presents once.
- [x] `grep -rn 'MobileAds.initialize' app/src/main` finds only `StardewApp.initializeAds` and `AdSdk.kt`.
- [x] Validate command green (`.claude/sprint-config.json`): CI run 51494694034 passed on `93ae5186`, the head merged as #403 (ticked at the sprint close).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Old screens request ads without UMP, as today, until the cut-over. | D11: release builds keep the old screens unchanged; consent arrives with the new shell. |
| Nothing re-presents the privacy form after a rotation. | UMP 4.0.0 keeps it over a rotation itself (review of #403). |
| `AdStartup` (process-wide, in `ads/AdHost.kt`) holds the Play check and the consent pass, each done only on completion. | `ShellServices` is rebuilt on rotation. A consent pass cut short runs again in the next activity; the Play check runs in its own scope, so it is not cut. |
| Debug builds pass the test unit id from code (`AdHost.DEBUG_BANNER_UNIT_ID`); `banner_ad_id` is unchanged. | The old screens' fixed-size banner reads the debug string; the adaptive banner needs the other test unit. |
| `AdSdkProvider` (in `ads/AdSdk.kt`) is how `UmpPrivacyOptions` reaches the app's `AdSdk`. | A plain `Application` (tests) then lists no Privacy, and a test can supply a fake. |
| `ShellServices` takes a defaulted `ads: AdHost?`, null where the app is not `StardewApp`. | The shell tests run on a plain `Application`. |
| "Once per visit" is a guard while the form is up, not one form per visit. | The row must reopen the form after it closes or is lost. |
| Files outside the Files line: new `test/…/ads/FakeAdSdk.kt`; `test/…/pro/PurchasesManagerTest.kt` and `test/…/widgets/WidgetRefreshTest.kt` (their test applications return `NoAdSdk`). | The fake is shared by three test classes; `ShellActivityTest` runs the real shell on `NoAdsSdkApp`, which reached the real UMP. |
| `GmsAdSdk` cannot be built under Robolectric (`Build.FINGERPRINT`). | A test application that forgets `adSdk()`, or a test on the default `StardewApp` that reaches it, fails instead of calling Google. |
| A Play check that `refresh()` reports as failed, or that throws, is forgotten; the next activity asks again. | It must be asked and answered once per process, not merely tried. |
| The form, the SDK start and the banner each wait for the activity to be resumed. | Nothing starts behind a player who has pressed Home. |
| The banner is sized and padded clear of the side insets; the width subtracts them from Android 15 only. | iOS sizes it to the safe width. Earlier versions leave the insets out of `screenWidthDp` already (review of #403). |
| `AdHost.mayRequestAds` and `ShellServices.ads` are public. | For ASV-606. |

## Owner steps

- In AdMob, create and publish the GDPR (and US states) consent message for this app. Without it UMP may report that ads cannot be requested; do this before release.

## Close-out

Tests added: `ads/AdHostTest` (38), `ads/UmpPrivacyOptionsTest` (5), two more in `StardewAppAdsInitTest` (old screens, free and Pro), and two in `MoreScreenTest` replacing `theRoutePassesNoPrivacyOptionsUntilS8`.

iOS cases not applicable: split-view placement and width reload, UIKit inset arithmetic, layout-pass repositioning, the bar-less tab bar, `.removeAd` notification plumbing. Interstitial, dwell and check-off cases are ASV-606's.

Each was seen to fail with the code broken on purpose, then restored (29 breaks, all caught):
- Pro checks: before the form, after consent, after SDK start, on ad load together with the Pro collector, all early checks together, and `canRequestAds`;
- once and waiting: consent not remembered, remembered at the start, Play check not remembered, no 5 s limit, no wait for Play, no wait for resume;
- banner: not removed on Pro, not destroyed, not paused, shown before an ad, drawn under the strip, not provided by `ShellServices`, no default `AdHost`, live unit on debug, `ump_eea` ignored, SDK errors not caught;
- privacy: no in-flight guard, guard never released, no main-thread post, no default presenter;
- old screens: SDK started in `StardewApp.onCreate`, started for a Pro player, not started for a free one.

Not covered by a test: a saved Pro player not waiting for Play has no visible effect of its own; `GmsAdSdk` itself (it would call Google).

Not run: the full validate command (the Mac is shared and loaded; CI runs it). No real ad or consent form was seen on a device.

Review round 1: the fixes above, with tests for the release unit id, the `BuildConfig.DEBUG` guard on `ump_eea` and a saved Pro player not waiting for Play. The old screens' own `AdView` in `OldScreensBelowActionBarTest` and `StardewAppAdsInitTest` does not go through `AdSdk` and is as before.

Left open: the owner step above. **Device check before the cut-over:** rotating while the consent form is still loading may show it on the destroyed activity.
