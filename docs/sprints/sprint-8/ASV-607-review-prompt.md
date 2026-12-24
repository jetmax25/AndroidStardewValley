# ASV-607: Ask for a Play review under the iOS policy

| Status | Layer | Depends on |
|--------|-------|------------|
| done (#410) | logic | ASV-606 (`ShellServices.kt`, ad suppression), ASV-605 (`app/build.gradle`, version catalog), ASV-603, ASV-604, ASV-602 (Pro route), ASV-624 (`day/FarmDayFollow.kt`, the Perfection percent) |

**Parity row:** `docs/parity/MATRIX.md` → Review prompt policy
**iOS reference (at `034ccf35`):** `StardewValleyGuide/StardewValleyGuide/ReviewPromptPolicy.swift`, `Packages/AppShell/Sources/AppShell/{PerfectionMilestones,ShellHostViewController}.swift` (`ReviewPromptHook`, `ReviewPromptSuppression`); tests `ReviewPromptPolicyTests`, `PerfectionMilestoneTests`, `ReviewPromptSuppressionTests`, `ShellHostViewControllerTests`.

Paths: `…/` = `app/src/main/java/com/pickledgames/stardewvalleyguide/`; `test/…/` = `app/src/test/java/com/pickledgames/stardewvalleyguide/`.

## Scope

- `…/review/ReviewPromptPolicy.kt`: minimum 10 check-ons across 3 distinct sessions, or a milestone; never in session 1; once per `versionName` (empty never asks); 60 s after a full-screen ad. Keys in `StardewApp.PREFS`: `reviewPrompt.lastAskedVersion`, `reviewPrompt.checkoffCount`, `reviewPrompt.checkoffSessions` (last 3 session numbers, comma-separated).
- Every changed check-on is recorded, even when held back. Held back: session 1; ad visible or within 60 s; Pro page or save import on screen; purchase or restore in flight (`ProPurchases.busy`, ignored after 600 s), plus 60 s after the last of these ends; activity not resumed. After a request, suppress ads 60 s.
- Milestones: a completed bundle/room (`completedMilestone`), and Perfection crossing 25/50/75/100 (iOS `PerfectionMilestones.swift` rules exactly: first sighting seeds silently, percent observed on the farm day hook never on a check-on, one pending crossing consumed by one check-on not held back, `FarmWrite.Imported` rebaselines). Keys `review.perfectionMilestones.<farm id>` (comma-separated) and `review.perfectionMilestonePending.<farm id>` (0 = next pass silent). Percent = `PerfectionCalculator(…).summary(farm).first().overallTrackedWholePercent` (same call as ASV-624), computed by this ticket's own day-hook subscriber whether or not a widget exists. The review state that is not in `PREFS` (sessions, suppression, in-flight times) is process-wide, not per activity.
- `…/review/PlayReviewRequester.kt` behind a `ReviewRequester` interface: `com.google.android.play:review-ktx:2.0.2`, `requestReviewFlow` → `launchReviewFlow`; errors ignored. Marked as asked when launched.
- Wired in `ShellServices`; the day-hook subscriber is added in `day/FarmDayFollow.kt`.

**Files:** new `…/review/{ReviewPromptPolicy,PerfectionMilestones,ReviewPrompter,PlayReviewRequester}.kt`, `test/…/review/{ReviewPromptPolicyTest,PerfectionMilestonesTest,ReviewPrompterTest}.kt`; edited `app/build.gradle`, `gradle/libs.versions.toml`, `…/ui/shell/ShellServices.kt`, `…/day/FarmDayFollow.kt`. About 500 lines.

## Out of scope

- The old screens' own review dialog (`MainActivity`). Custom rating UI.

## Acceptance criteria

- [x] `ReviewPromptPolicyTest` ports all cases of `ReviewPromptPolicyTests`. `PerfectionMilestonesTest` ports 19 of the 20 cases of `PerfectionMilestoneTests` and replaces 1 (`testIsSaveImportInFlightFollowsTheScreen` by `aSaveImportOnScreenLeavesTheCrossing`); `PerfectionMilestoneCostTests` is not applicable (the percent is never computed on a check-on; a test asserts that).
- [x] `ReviewPrompterTest` (fake requester) ports the suppression and host cases (each hold-back, overlapping reasons, the 600 s cap, a held-back check-on keeps a pending crossing, milestone requests once and holds ads). UI-test-launch and split-view cases are not applicable. Fails if the 10th check-on in the 3rd session does not request.
- [x] `PerfectionMilestonesTest.aMilestoneIsNoticedWithNoWidgetPlaced`.
- [x] Validate command green (`.claude/sprint-config.json`): CI run 51515501791 passed on `f346fbae`, the head merged as #410 (ticked at the sprint close).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Farm row id replaces the iOS farm UUID in the key. | Android farms have no UUID; `models/Farm.kt:31` is `autoGenerate`, so Room never reuses an id. |
| Play decides whether a dialog appears. | Platform equivalent of `SKStoreReviewController`; its quota is not observable. |
| A Mark all petted counts each changed pet as a check-on; imports and bulk transaction writes never report `CheckOff`, so never count. | iOS parity: the count is of the player's own changes. For the orchestrator to note. |
| The Pro page and Import from Save hold the prompt only while on screen, not while on another tab's stack. | The ticket says "on screen". The Pro page does not differ from iOS (`isPurchasesScreenVisible` is the top screen only). Import from Save does: iOS holds while its screen is on any stack (`isSaveImportInFlight`); BACKLOG 18.1.1. |
| The request is split: `prepare` (no Activity) and `launch(activity)`, with every hold-back checked again at launch. | The Activity is passed to the launch only; rotation keeps the prepared review, leaving the app drops it. |
| A percent computed before an import is discarded (a generation number per farm). | Otherwise a slow pass could re-seed the baseline the import had just cleared. |
| `InterstitialFullScreenAds` converts the 60,000 ms suppression to the 60 s `InterstitialAds.suppress` takes. The Pro upsell never reads as showing; it only sets `lastFullScreenAdAt`. | ASV-606 counts in seconds. |
| ASV-606 follow-up: `ShellServices` calls `interstitials.onWrite` before the suspending `checkSound.onWrite`. | Leaving while the sound setting is read could lose the quiet period. |
| ASV-606 follow-up: the `ShellServices` contract no longer says nothing outlives the activity. | Interstitials and the review prompt are process-wide and hold no Activity (A22). |
| `ConsentForms.isShowing`, set by `AdStartup` and `UmpPrivacyOptions`. | Nothing reported that a consent or privacy form was up. |
| `StardewApp.reviewRequester()` is overridable; every test application returns `NoReviewRequester`, and `PlayReviewRequester` refuses to run under Robolectric. | No test may reach Google Play. |
| Files outside the Files line: `StardewApp.kt`, `ads/{AdSdk,AdHost,UmpPrivacyOptions}.kt`, `test/…/review/ReviewFakes.kt`, `app/src/testDebug/…/ui/shell/ShellReviewTest.kt`, and a `reviewRequester()` override in seven test files. | The two signals above, the requester seam and its tests. |

## Close-out

**Run locally (JDK 21, after merging `origin/master` with ASV-605, 606 and 608):**

- `testDebugUnitTest` for `review`, `day`, `ui.shell`, `ads`, `WidgetRefresh`, `PurchasesManager`, `AdsManagerPro`, `StardewAppAdsInit`, `DailyDomainRegistrations`, `OldScreensBelowActionBar`, `MoreScreen`: one failure, a wrong fake `Random` in a new test.
- After that fix: `testDebugUnitTest --tests '*.review.*' assembleDebug lintDebug`: `BUILD SUCCESSFUL in 3m 9s`.
- `check_reference_data.py`, `check_item_images.py`, `sync_ios_content.py --check`, `build_v4_id_map.py --check`: exit 0.
- The full validate command was not run locally; CI runs it on the PR head. Its box stays open until then.

**Tests added:** `ReviewPromptPolicyTest` (14), `PerfectionMilestonesTest` (22), `ReviewPrompterTest` (28), `ShellReviewTest` (10, `testDebug`).

**Each guard removed once, and the test that then failed:**

| Removed | Failed |
|---|---|
| Session 1 rule; minimum sessions; once per version; ad cooldown | the matching policy cases |
| 600 s purchase cap; late purchase end; initial not-busy ignored; in-flight check | the purchase cases |
| Drop on leaving; left-before-answer; second request while preparing; recheck at launch; mark as asked; ad suppression | the matching prompter cases |
| Changed-only; held-back keeps pending; resumed; suppression reasons | the matching prompter cases |
| Percent generation; all-fired skip; silent first sighting; import rebaseline; day-hook subscriber | the matching milestone cases |
| `ShellServices`: session, follow, purchases, resumed/paused, ready collector, route | `ShellReviewTest` |
| Consent and privacy form signals, and their `finally` | `theConsentFormSaysItIsShowing`, `aConsentPassCutShortStopsSayingSo`, `thePrivacyFormSaysItIsShowing` |
| Robolectric guard | `theRealRequesterRefusesToRunUnderRobolectric` |
| Milliseconds to seconds | `theAdsAreHeldBackForSixtySecondsNotSixtyThousand` |
| Ad showing; last ad time | `anInterstitialOnScreenAndItsCooldownHoldThePrompt` |
| Process interstitials | `theProcessPrompterReadsTheProcessInterstitials` |
| `onWrite` order | `aWaitingSoundNeverDelaysTheAdsQuietPeriod` |

**Left:** nothing in this ticket. Whether Play shows a dialog can only be seen on an internal-testing build.
