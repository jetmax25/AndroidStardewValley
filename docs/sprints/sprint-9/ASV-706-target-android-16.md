# ASV-706: Target Android 16 (API 36)

| Status | Layer | Depends on |
|--------|-------|------------|
| done | ui | — |

**Parity row:** none (a Google Play rule; iOS has nothing to match)
**iOS reference:** none

## Why

Google Play has required API 36 for every app update since 31 August 2026 (extensions ended 1 November 2026):
<https://developer.android.com/google/play/requirements/target-sdk>. The app targeted 35, so version code 615 could not
be uploaded.

## Scope

| Change | File |
|---|---|
| `targetSdkVersion` 35 → 36 | `app/build.gradle` |
| The release APK check fails on a target below 36 | `tools/check_release_apk.py` |
| Robolectric's SDK 36 jar, so tests can run on 36 | `gradle/libs.versions.toml`, `app/build.gradle` |
| Back on SDK 36, through the window's `OnBackInvokedDispatcher` | `ui/shell/Android16BackTest.kt` (new) |

No app code, manifest, lint baseline, version or dependency version changed.

## Behaviour changes of Android 16, item by item

Sources: [apps targeting 16](https://developer.android.com/about/versions/16/behavior-changes-16) and
[all apps](https://developer.android.com/about/versions/16/behavior-changes-all), read on 2026-12-25. "The APK" is the
release APK built from this branch and its merged manifest.

### For apps that target 36

| Item | Applies | Evidence |
|---|---|---|
| Edge-to-edge opt-out disabled | No effect | No style in the APK sets `windowOptOutEdgeToEdgeEnforcement`; `ShellActivity` already calls `enableEdgeToEdge` |
| Predictive back on by default; no `onBackPressed`, no `KEYCODE_BACK` | **Yes** | No `onBackPressed` override and no `KEYCODE_BACK` handling in `src/main`. Back is taken by `BackHandler` (hub search, the alert, the farm, layout and set-kills confirmations), Navigation, Material's bottom sheet, Compose's `Dialog` and `Popup`, each of which registers a platform callback. `rememberPageBack` calls the AndroidX dispatcher itself, which the system change does not touch. The ads SDK's `AdActivity` opts itself out (`enableOnBackInvokedCallback="false"`) |
| `elegantTextHeight` ignored | No | Not set; the app has no `TextView`, and none of its seven languages uses a listed script |
| `scheduleAtFixedRate` runs one missed execution | No | Not called in `src/main` |
| Orientation, resizability and aspect-ratio limits ignored at 600 dp and wider | No effect | The manifest sets none of them, and the APK's manifest has none from a library |
| Health and fitness permissions | No | No sensor or health permission or API |
| Bluetooth bond intents, `removeBond` | No | No Bluetooth |
| `MediaStore#getVersion` per app | No | No `MediaStore` |
| Safer intents | No | Opt-in (`intentMatchingFlags`), not set |
| GPU system-call filtering | No | No GPU code of its own |
| Local network permission | No | Opt-in; the app opens no local connection |
| App-owned photos pre-selected | No | No photo or video permission |

### For all apps on 16

| Item | Applies | Evidence |
|---|---|---|
| Job quota changes | Libraries only | The app schedules no job. Glance redraws widgets through WorkManager, and the ads SDK uses it |
| Abandoned jobs' stop reason; `setImportantWhileForeground` ignored | No | No `JobScheduler` use of its own |
| Ordered broadcast priority no longer global | No | No receiver sets a priority |
| ART internal changes | No | No reflection into the platform in `src/main` |
| 16 KB page size compatibility mode | No | The only native library (`libandroidx.graphics.path.so`, four ABIs) passes `zipalign -c -P 16`, which checks its offset in the APK only; the reviewer checked the libraries' own 16 KB segment alignment, in all four ABIs |
| `announceForAccessibility` deprecated | **Yes, not changed** | `ui/assistant/AssistantScreen.kt` says each new answer this way. The call still works; it came with Android 16 for every target, so it is not this ticket's. Follow-up: a live region |
| Predictive back for three-button navigation | Yes | As predictive back above |
| Themed icons made by the system (16 QPR2) | Yes, cosmetic | The launcher icon has no monochrome layer, so Android tints it itself. Not changed |
| Virtual device owner overrides | No | Nothing to set |
| Intent redirection protection | No | No intent is read out of another intent's extras and started |
| Companion discovery timeouts; bond loss handling | No | No companion or Bluetooth use |

## Libraries

Release notes searched for target 36, at the versions the app has. None states that an upgrade is needed; that is
"nothing found", not "confirmed to work". No library was upgraded.

| Library | Found |
|---|---|
| play-services-ads 25.5.0 | Nothing about API 36 up to 25.6.0 ([notes](https://developers.google.com/admob/android/rel-notes)) |
| UMP 4.0.0 | Nothing about 36; 3.0.0 fixed the consent form in edge-to-edge apps ([notes](https://developers.google.com/admob/android/privacy/release-notes)) |
| billing 9.1.0, review-ktx 2.0.2 | Nothing about 36 ([billing](https://developer.android.com/google/play/billing/release-notes), [review](https://developer.android.com/reference/com/google/android/play/core/release-notes-in_app_reviews)) |
| Glance 1.2.0, Room 2.8.5, WorkManager 2.12.0 | Nothing about 36 in the pages read ([Jetpack releases](https://developer.android.com/jetpack/androidx/versions)) |
| Navigation 2.10.2, Activity 1.13.0, Compose BOM 2026.09.00 | Predictive back supported (Navigation since 2.8.0); no requirement about 36 found (no source cited) |

The long Jetpack pages were read only in part.

## Tests

- `tools/check_release_apk.py`: the release manifest's target is at least 36.
- `ui/shell/Android16BackTest.kt`, Robolectric SDK 36 (the jar is a Gradle dependency, as SDK 35's is): the target is
  at least 36, and the system's Back pops a page, cancels a hub's search, closes a confirmation dialog, closes a menu and
  closes the detail column. It has no Material bottom sheet; the emulator run covered the filter and assistant sheets. Robolectric does not opt a window in by the target, so the test sets the opt-in flag
  itself when the target is 36 or more. Its failing below 36 therefore proves that gate only, not the system's behaviour.
- Edge-to-edge got no test: nothing about the insets changes with this target, and the app was edge-to-edge already.

| Broken by | Failed |
|---|---|
| `targetSdkVersion 35` | all six tests of `Android16BackTest`; `check_release_apk.py` on a build of `master` ("targetSdkVersion is [35], below 36") |
| the hub search's `BackHandler` off; the menu and the farm sheet not dismissed by Back | `backCancelsAHubsSearch`, `backClosesAMenu`, `backClosesAConfirmationAndKeepsThePage` |
| a `BackHandler` over the whole shell that does nothing | `backPopsAPushedPage` |

The detail column's test was not seen to fail from a broken handler.

## Run on Android 16

Emulator `ASV_API_36` (API 36, google_apis, arm64, 1080x2400), airplane mode from before the first start. The release
APK of this branch at `66a85e96`, signed with a throwaway key kept outside the repository; build 615 at target 35 is
`master` (`b4238f7d`) signed with the same key. The commits after `66a85e96` change documents and the test-only Robolectric setup, not the APK. Pictures are in
`demo/ASV-706/`. Nothing was found that comes from Android 16 or the new target.

| Expected | Observed | Evidence |
|---|---|---|
| A clean install opens; every tab and hub page opens | As expected for every page opened: each was left by the back swipe, landing on its hub. Checklists' Skills page was never opened (Not run, below) | UI dumps |
| No crash, ANR or StrictMode report of the app | None of each in logcat, the crash buffer and the drop box | logcat |
| An update over build 615 at target 35 keeps progress | Farm day Spring 2, Minerals 2 of 53 and both farms kept | UI dumps |
| Back swipe: detail to list; second tab to Today; the first screen leaves the app, which comes back warm | As expected | UI dumps |
| Three-button Back: the same | As expected | UI dumps |
| Back with a sheet, a confirmation or a menu open closes only it | As expected: filter sheet, farm switch sheet, farm type menu. The assistant sheet at full height first goes to half height, then closes (Material's sheet) | `surfaces`, UI dumps |
| Back with the keyboard up hides it first; with search active then closes the search | As expected | UI dumps |
| Back on a form with typed text | The app has no unsaved-changes prompt, at either target: Back leaves the form and nothing is saved | UI dumps |
| A held back swipe previews; pulled back, the screen returns unharmed | As expected for a detail page, the first screen (back-to-home), a sheet, the assistant with typed text, a confirmation, the farm form with typed text and the detail column | `back`, `split` |
| Split layout: Back closes the detail column, the list stays | As expected | `split` |
| Rotation and resizing keep the state (tablet size 800 x 1280 dp by `wm size`) | The open page was kept over rotations and the change back to phone size; the detail column folds onto the page and returns; typed text in the farm form was kept | `split`, UI dumps |
| Status and navigation bars readable, light and dark, both orientations | As expected on the screens pictured (Today on a phone, villagers on a tablet), except that the light theme's status-bar icons are dim on Today (below) | `bars-phone`, `split` |
| Nothing hidden under a bar or cutout | **Not so on a phone in landscape**, at either target (below) | `cutout` |
| The keyboard does not cover fields | Portrait as expected. **Not so on a phone in landscape**, at either target (below) | `keyboard` |
| A single reminder, and three grouped, are delivered and open Today | As expected, by moving the clock past the planned time; Pro was set in the app's preferences as root | `surfaces` |
| A widget is placed and tapped | The Perfection widget was placed, showed 0% and opened Perfection | `surfaces` |
| A `stardewguide` link, app running and not | Perfection and paywall open their pages; another host opens Today; Back from a cold link goes to its section | UI dumps |
| The Pro page opens | As expected. The picture shows "You have Pro" (set in the preferences for the reminders) and **Restore**; no purchase | `surfaces` |
| The consent entry opens | **Not run**: the entry shows only where consent is required, which needs the network | — |

### Found, not from this target (not changed)

- Light theme: the system's status-bar icons are dim on Today and on Pro (`surfaces`, about 2:1). The app code is the same at both targets (BACKLOG 19.53).
- Phone in landscape: pages are not kept clear of a side display cutout, nor of the three-button bar at the side: rows
  and buttons run under it (the tab strip stays clear of the bar). The cutout case is the same on `master` at target
  35; the side bar was looked at on this build only, and no layout code differs.
- `cutout`, left to right: gesture navigation; the three-button bar at the right, over the ends of the rows; gesture navigation again, with another farm name. No frame shows a visible display cutout, so the picture is evidence for the side bar only; the cutout finding rests on the run.
- Phone in landscape: the keyboard covers the new farm's name field while it is typed in. The same on `master`.

### Not run on Android 16

- Checklists' Skills page.
- The calendar-day, save-import-help and planting-editor bottom sheets (not in `Android16BackTest` either).
- A physical device, and so the feel of the gesture and animations.
- Ads: offline, no banner, interstitial or consent form loaded, so the ads SDK's `AdActivity` was never opened.
- Play Billing's purchase sheet and the review prompt.
- TalkBack, including the deprecated announcement.
- Split-screen and desktop windowing, a foldable, the other two widgets, languages other than English.

## Acceptance criteria

- [x] The app targets 36, and a build below that fails the release check.
- [x] Every Android 16 behaviour change is recorded with whether it applies.
- [x] The back surfaces tested or run have a callback the system can invoke: a pushed page, a hub's search, a confirmation dialog, a menu and the detail column (`Android16BackTest`); the filter and assistant bottom sheets on the emulator run only. The calendar-day, save-import-help and planting-editor sheets were neither tested nor run.
- [x] Run on an Android 16 system (emulator).
- [x] Validate command green (CI): `build` passed on `6e1d45ef` (run 51874391822; 5936 tests, 0 failures).

## Decisions taken by agents

| Decision | Why |
|---|---|
| No `android:enableOnBackInvokedCallback` attribute | The target already turns it on at 36; setting it would change Android 13 to 15 too |
| `announceForAccessibility` left | It works, and it is not caused by the target |
| No library upgrade | No release note asks for one |

## Privacy policy link (no change)

The app has no link to a privacy policy, and iOS's app has none either (`MoreViewController` at `034ccf35` has only the
ad-consent "Privacy Options"). It fits on the More screen: an always-listed "Privacy Policy" row under About. The
Privacy section is not the place as it stands, because it shows only where consent is required. It needs a published
address from the owner.
