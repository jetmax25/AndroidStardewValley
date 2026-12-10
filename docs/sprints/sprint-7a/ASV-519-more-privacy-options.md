# ASV-519: Add More's Privacy section behind a consent hook that S8's UMP fills

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-516 (`more/MoreModel.kt`), ASV-518 (`ui/more/MoreScreen.kt`, `ui/more/MoreRoutes.kt`) |

**Parity row:** `docs/parity/MATRIX.md` → More (feedback, privacy, sound, about/credits)
**iOS reference (at `034ccf35`):**
- `Packages/MoreFeature/Sources/MoreFeature/MoreViewController.swift:16-24` (`PrivacyOptionsPresenting`: `isRequired`, and `present(from:completion:)` handing back any error), `:26-32` (`NoPrivacyOptions`: the row never shows), `:124-127` and `:181` (Privacy is listed after Contact only when the consent SDK says the entry point is required, snapshotted when the screen loads), `:222` (header "Privacy"), `:233-234` (footer "Review or change how your data is used for ads."), `:282-284` (row "Privacy Options", id `more_privacy_options`), `:314-315` (a tap presents the form), `:420-434` (on an error: an alert "Privacy Options Unavailable", message "We couldn't open your privacy options. Please check your connection and try again.", one "OK"; no alert on success).
- `Packages/MoreFeature/Sources/MoreFeature/MoreFeature.swift:46-47` (`privacyOptions`: nil hides the row), `:94` (nil becomes `NoPrivacyOptions`).
- `StardewValleyGuide/StardewValleyGuide/AppLaunchCoordinator.swift:238` (the app passes `UMPPrivacyOptions()`, the UMP SDK's form; S8 on Android).
- Tests ported (`Packages/MoreFeature/Tests/MoreFeatureTests/MoreViewControllerTests.swift`): `:29` `testPrivacySectionHiddenWhenNotRequired`, `:37` `testPrivacySectionShownWhenRequired`, `:47` `testContactRowsUnchangedWhenPrivacyShown`, `:68` `testSelectingPrivacyRowPresentsForm`, `:78` `testFormErrorShowsAlert`, `:93` `testFormSuccessShowsNoAlert`.

## Scope

- `…/more/MoreModel.kt` (ASV-516's file, edit): `interface PrivacyOptionsPresenting { val isRequired: Boolean; fun present(activity: Activity, completion: (Throwable?) -> Unit) }` (iOS's protocol; the Android form needs an `Activity`, as UMP's `showPrivacyOptionsForm(activity, …)` does); `MoreSection.PRIVACY` between `CONTACT` and `PRO`; the model takes `privacyOptions: PrivacyOptionsPresenting?`, reads `isRequired` **once** when built (iOS snapshots it in `viewDidLoad`), lists "Privacy" with the row "Privacy Options" (`more_privacy_options`, accessory `Opens`) and the footer "Review or change how your data is used for ads."; `MoreState.privacyError: Boolean` set when `present` completes with an error and cleared by `dismissPrivacyError()`.
- `…/ui/more/MoreScreen.kt` (ASV-518's file, edit): a tap on the row calls `present` with the screen's `Activity` (`LocalActivity`); on an error the screen shows a Stardew alert like `FeedbackAlertHost` titled "Privacy Options Unavailable" with the iOS message and one "OK".
- `…/ui/more/MoreRoutes.kt` (edit): passes `privacyOptions = null` (see Decisions); S8's UMP ticket passes its presenter here and nothing else changes.

## Out of scope

- The UMP SDK, the consent form, and deciding `isRequired` (S8, MATRIX "Ads rules + UMP consent", D8). Until S8 the row is absent on every device, as iOS shows it only when UMP says the entry point is required (EEA/UK).

**Files:** edit `…/more/MoreModel.kt`, `…/ui/more/MoreScreen.kt`, `…/ui/more/MoreRoutes.kt`; tests edit `test/…/more/MoreModelTest.kt`, `test/…/ui/more/MoreScreenTest.kt`, `test/…/ui/more/MoreScreenshotTest.kt`; goldens `more_privacy_light.png`, `more_privacy_unavailable_light.png`. About 200 lines (main about 70, tests about 130).

## Acceptance criteria

- [ ] `MoreModelTest.privacySectionHiddenWhenNotRequired` (iOS `testPrivacySectionHiddenWhenNotRequired`): a fake with `isRequired = false` gives the headers "Contact the Developer", "About"; `privacyOptions = null` gives the same.
- [ ] `MoreModelTest.privacySectionShownWhenRequired` (iOS `testPrivacySectionShownWhenRequired`): `isRequired = true` lists "Privacy" second with one row tagged `more_privacy_options`.
- [ ] `MoreModelTest.contactRowsUnchangedWhenPrivacyShown` (iOS `testContactRowsUnchangedWhenPrivacyShown`): Contact still holds `more_send_feedback`, `more_report_info`.
- [ ] `MoreModelTest.isRequiredIsReadOnceWhenBuilt`: a fake whose `isRequired` turns false after the model is built keeps the section.
- [ ] `MoreScreenTest.selectingPrivacyRowPresentsForm` (iOS `testSelectingPrivacyRowPresentsForm`): one tap on "Privacy Options" calls `present` once, with the screen's activity.
- [ ] `MoreScreenTest.formErrorShowsAlert` (iOS `testFormErrorShowsAlert`): a fake completing with an error shows "Privacy Options Unavailable" and the iOS message; "OK" closes it.
- [ ] `MoreScreenTest.formSuccessShowsNoAlert` (iOS `testFormSuccessShowsNoAlert`).
- [ ] `MoreScreenTest.theRoutePassesNoPrivacyOptionsUntilS8`: `MoreRoutes.more(ShellTab.Explore)` draws no `more_privacy_options`.
- [ ] Goldens `more_privacy_light.png` (fake required: Contact, Privacy, Sound, Text, About) and `more_privacy_unavailable_light.png` (the alert) committed, exact on Linux.
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Ports about 135 iOS lines: `MoreViewController.swift:16-32, 124-127, 181, 222, 233-234, 282-284, 314-315, 420-434`, `MoreFeature.swift:46-47, 94`, `AppLaunchCoordinator.swift:238`, `MoreViewControllerTests.swift:29-106, 436-453` (the fake). | Budget. |
| Until S8 the route passes no privacy options, so no device shows the row. | iOS hides the row with no presenter or when UMP does not require it (`MoreFeature.swift:46`, `MoreViewController.swift:124-127, 181`). Android has no UMP before S8 and the new shell shows no ads before S8 (D8, D11), so there is no consent to review; showing a row that opens nothing would be behaviour iOS does not have. D1 + D8 settle it; not a product question. |
| The hook and its tests land in S7, not S8. | The More screen and its section order are S7 (MATRIX More row); S8 then supplies only the UMP presenter, one argument in `MoreRoutes.kt`. |
| `present` takes an `Activity`. | UMP's Android form is shown from an `Activity` (`UserMessagingPlatform.showPrivacyOptionsForm(activity, listener)`), as iOS's takes the presenting view controller. |

## Close-out

(Implementer fills: commands run with their result lines, tests added, screenshots, anything left.)
