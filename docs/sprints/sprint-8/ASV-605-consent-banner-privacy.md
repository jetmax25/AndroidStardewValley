# ASV-605: Ask consent with UMP, then show the banner, with privacy options in More

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ads-iap | ASV-604 (`ui/shell/ShellServices.kt`), ASV-601 (`ProPurchases.refresh`), ASV-620 (`app/build.gradle`, `gradle/libs.versions.toml`), ASV-623 (`ui/more/MoreRoutes.kt`) |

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

- [ ] `AdHostTest` (fake `AdSdk`) ports: Pro does no ad work but Play is still asked once, and an unacknowledged purchase is acknowledged; entitlement check completes before any ad work; an owned entitlement never reaches consent; buying during consent stops the SDK; buying while the SDK starts loads no banner; consent runs once; a consent error still follows `canRequestAds`; no ad leaves no gap; content ends at the banner top; removing twice or with no banner is safe; a test purchase removes the banner and the next start skips ads. Split-view, UIKit inset and layout-pass cases are listed as not applicable. Fails if an ad is requested before consent or for a Pro user.
- [ ] `UmpPrivacyOptionsTest` and `MoreScreenTest`: the Privacy section shows only when required; a double tap presents once.
- [ ] `grep -rn 'MobileAds.initialize' app/src/main` finds only `StardewApp.initializeAds` and `AdSdk.kt`.
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Old screens request ads without UMP, as today, until the cut-over. | D11: release builds keep the old screens unchanged; consent arrives with the new shell. |
| A form lost on rotation is not re-presented automatically. | The row stays; one more tap opens it. |

## Owner steps

- In AdMob, create and publish the GDPR (and US states) consent message for this app. Without it UMP may report that ads cannot be requested; do this before release.

## Close-out

(Implementer fills: commands run with their result lines, tests added, screenshots, anything left.)
