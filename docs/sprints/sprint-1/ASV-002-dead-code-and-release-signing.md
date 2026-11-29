# ASV-002: Remove dead code and stop signing release builds with the debug key

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | infra | ASV-001 |

**Parity row:** `docs/parity/MATRIX.md` → Dead code, release signing (decisions A2, A3)

## Scope

- Delete the unreachable `AgeVerificationActivity` (class, layout, manifest entry) and `SplashActivity.goToAgeVerificationActivity()`.
- Move `MobileAds.initialize` to `Application.onCreate` (today it is only called from the unreachable age activity, so ads may never initialise). Keep current ad behaviour otherwise (ads rework is S8).
- Remove `AdsManager` interstitial slots for screens that do not exist (Event, Recipe, Shop) and their unit-id constants.
- Remove the leftover `io.fabric.ApiKey` manifest meta-data.
- Release signing: `signingConfigs.release` reads a git-ignored `keystore.properties` at the repo root (`storeFile`, `storePassword`, `keyAlias`, `keyPassword`); when it is absent, `release` has no signing config (unsigned) instead of the debug one. Add `keystore.properties` to `.gitignore`. Fix the duplicate `release` entry in `buildTypes`.
- Remove dependencies made unnecessary at minSdk 29: `androidx.multidex:multidex` (+ `multiDexEnabled`), `androidx.legacy:legacy-support-v4` — only if nothing references them.

## Out of scope

- Real keystore creation (Mike's). Ads policy changes (S8). Analytics/Firebase changes. Any screen change.

## Acceptance criteria

- [ ] `grep -r AgeVerification app/src` prints nothing.
- [ ] `./gradlew assembleRelease` succeeds without `keystore.properties` and the APK is unsigned (`apksigner verify` fails / reports no signature) — quoted.
- [ ] A unit or Robolectric test proves `MobileAds.initialize` is reached from `Application.onCreate` (or the call site is shown and justified in Close-out if untestable).
- [ ] Validate command green; CI green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out
