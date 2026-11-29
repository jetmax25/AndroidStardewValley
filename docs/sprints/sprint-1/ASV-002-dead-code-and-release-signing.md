# ASV-002: Remove dead code and stop signing release builds with the debug key

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | infra | ASV-001 |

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

- [x] `grep -r AgeVerification app/src` prints nothing.
- [x] `./gradlew assembleRelease` succeeds without `keystore.properties` and the APK is unsigned (`apksigner verify` fails / reports no signature) — quoted.
- [x] A unit or Robolectric test proves `MobileAds.initialize` is reached from `Application.onCreate` (or the call site is shown and justified in Close-out if untestable).
- [x] Validate command green; CI green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Removed the four `ads_permission_*` strings and the one lint-baseline entry for the deleted layout (hand-edited, not regenerated). | Only the deleted layout used them; leaving them adds unused-resource noise. |
| `MobileAds.initialize` sits in a `protected open fun initializeAds()` called last in `StardewApp.onCreate`; no `RequestConfiguration` is set. | The age screen never ran, so no request configuration was ever applied in practice; setting one now would be an ads-policy change (S8). Correction to the Scope wording "ads may never initialise": ads already loaded, because the SDK starts itself lazily on the first ad request; the explicit call is the documented start-up and starts the SDK early. The open hook lets a Robolectric test application count the call without the real SDK. S8 must move the call behind UMP consent and the Pro check (iOS `AdHostController.swift:262`, `:341-342`). |
| `StardewApp` now extends `android.app.Application` instead of `MultiDexApplication`. | Native multidex at minSdk 29; required to drop the `multidex` dependency. |
| `legacy-support-v4` removed: the only related references are two `androidx.viewpager.widget.ViewPager` layouts, and `androidx.viewpager` still arrives through `androidx.fragment` (appcompat). | Ticket: remove only if nothing references it; build, tests and lint pass without it. |
| Release signing: `signingConfigs.release` is created only when `keystore.properties` exists; `storeFile` resolves against the repo root (absolute paths also work). | Ticket wording; unsigned otherwise. Checked both paths (see Close-out). |
| Added Robolectric 4.16 + `androidx.test:core` 1.7.0 as test dependencies and `unitTests.includeAndroidResources = true`. | First Robolectric test in the repo; A4 makes Robolectric the UI-test tool anyway. |
| Declared `kotlinx-coroutines-android` 1.9.0 and `okio` 3.7.0 at the versions already resolved transitively. | Explicit deps for the `guidedata` loader without changing the resolved graph. |
| Disabled lint `PlaySdkIndexNonCompliant`, `PlaySdkIndexVulnerability`, `PlaySdkIndexGenericIssues`, `PlaySdkIndexDeprecated` (ids read from lint-checks 32.5.1). | Severity can change from network data alone and fail PRs with no code change. |
| Added `python3 tools/sync_ios_content.py --check` to CI, `validateCommand` and PROCESS; updated the script's docstring that said CI does not run it. | Orchestrator follow-up; the docstring would otherwise be wrong. |

## Close-out

- `grep -r AgeVerification app/src` → no output, exit 1.
- Without `keystore.properties`: `./gradlew assembleRelease` → `BUILD SUCCESSFUL`, output `app-release-unsigned.apk`; `apksigner verify --verbose` (build-tools 36.0.0) → `DOES NOT VERIFY` / `ERROR: Missing META-INF/MANIFEST.MF`, exit 1.
- With a throwaway `keystore.properties` (deleted afterwards; `git check-ignore` → `.gitignore:4:keystore.properties`): `assembleRelease` → `app-release.apk`, `apksigner verify --print-certs` → `Signer #1 certificate DN: CN=throwaway`.
- `StardewAppAdsInitTest` (Robolectric, `@Config(application = RecordingStardewApp)`) asserts `StardewApp.onCreate` calls `initializeAds()` exactly once; with the call commented out it fails (`onCreate_initializesAdsOnce FAILED`). `initializeAds()` is the single line `MobileAds.initialize(this) {}`.
- Validate command (with `clean`): `Lint found no new issues (and 24 errors and 1988 warnings filtered by baseline lint-baseline.xml)`, `BUILD SUCCESSFUL`, `Reference data ok. 830 image names checked, 0 use the placeholder.`, `missing 0`, `guidedata check ok: 79 files match MANIFEST.json`; 20 unit tests, 0 failures.
- `grep -nE '\$HOME|/Users/|worktrees' app/lint-baseline.xml` → nothing.
- CI (PR #40, run 46292298234): `build` pass in 2m0s; log shows `Lint found no new issues` and the new step `guidedata check ok: 79 files match MANIFEST.json`.
