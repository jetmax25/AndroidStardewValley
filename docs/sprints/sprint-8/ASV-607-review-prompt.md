# ASV-607: Ask for a Play review under the iOS policy

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-606 (`ShellServices.kt`, ad suppression), ASV-605 (`app/build.gradle`, version catalog), ASV-603, ASV-604, ASV-602 (Pro route), ASV-624 (`day/FarmDayFollow.kt`, the Perfection percent) |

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

- [ ] `ReviewPromptPolicyTest` ports all cases of `ReviewPromptPolicyTests`. `PerfectionMilestonesTest` ports the 20 cases of `PerfectionMilestoneTests`; `PerfectionMilestoneCostTests` is not applicable (the percent is never computed on a check-on; a test asserts that).
- [ ] `ReviewPrompterTest` (fake requester) ports the suppression and host cases (each hold-back, overlapping reasons, the 600 s cap, a held-back check-on keeps a pending crossing, milestone requests once and holds ads). UI-test-launch and split-view cases are not applicable. Fails if the 10th check-on in the 3rd session does not request.
- [ ] `PerfectionMilestonesTest.aMilestoneIsNoticedWithNoWidgetPlaced`.
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Farm row id replaces the iOS farm UUID in the key. | Android farms have no UUID; `models/Farm.kt:31` is `autoGenerate`, so Room never reuses an id. |
| Play decides whether a dialog appears. | Platform equivalent of `SKStoreReviewController`; its quota is not observable. |

## Close-out

(Implementer fills: commands run with their result lines, tests added, screenshots, anything left.)
