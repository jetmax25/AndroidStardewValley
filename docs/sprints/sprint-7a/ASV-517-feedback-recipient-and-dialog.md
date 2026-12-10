# ASV-517: Send the feedback address once and draw "Email Not Available" as iOS does (BACKLOG 8.3.1, 8.3.2)

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | — |

**Parity row:** `docs/parity/MATRIX.md` → More (feedback, privacy, sound, about/credits); BACKLOG 8.3.1, 8.3.2 (`docs/sprints/BACKLOG.md:110-111`)
**iOS reference (at `034ccf35`):**
- `Packages/MoreFeature/Sources/MoreFeature/FeedbackComposer.swift:121-134` (`mailtoURL`: the recipient is the URL's path, once), `:150-158` (the system composer is given the recipient once, `setToRecipients([message.recipient])`), `:242-259` (`makeManualAlert`: a `UIAlertController` `.alert` titled "Email Not Available", message "Mail isn't set up on this device. Please email us at <address>." plus the subject line for a report, actions "Copy Address" and "Copy Address & Device Info" (`.default`) then "OK" (`.cancel`)). With three actions UIKit stacks them full width, each title centred, separated by hairlines, the `.cancel` action last and in bold; the title is bold and centred over the centred message.
- Tests: `Packages/MoreFeature/Tests/MoreFeatureTests/FeedbackComposerTests.swift:92` `testPresentWithContextPutsItemInMailtoSubject` and `:202` `testManualAlertShowsAddressAndCopyActions` (already ported by S2's ASV-130 as `FeedbackComposerTest.presentWithContextPutsItemInMailtoSubjectAndExtras` and `manualAlertShowsAddressAndCopyActions`; this ticket changes their Android assertions, below).

## Scope

- `…/feedback/FeedbackComposer.kt` (edit):
  - **8.3.1:** `present` (about lines 77-90) builds `ACTION_SENDTO` with the `mailto:<address>?subject=…&body=…` URI and the `EXTRA_SUBJECT` / `EXTRA_TEXT` extras, and no longer puts `EXTRA_EMAIL` (line 80), so the address reaches the mail app once, in the URI, as iOS hands it over once. The subject and body extras stay: the S2 review of #57 found the platform's `MailTo.parse` cuts a subject at a decoded `&` (a name such as `Produce & Forage Shipped`), and the extras carry the exact text.
  - **8.3.2:** `FeedbackAlertHost` (about lines 133-161) draws iOS's alert: the title "Email Not Available" centred and bold; the message centred; the three actions stacked full width in iOS order ("Copy Address", "Copy Address & Device Info", "OK"), each title centred, a hairline separator (`StardewColors` separator role) above each; "OK" in bold weight (iOS's `.cancel` style). Words, colours and roles otherwise as now (Stardew roles, D3); dismiss on outside tap and Back as now.
  - The KDoc's "iOS's first two routes … are one" note is kept; a line records that the recipient goes in the URI only (8.3.1).
- `test/…/feedback/FeedbackComposerTest.kt` (edit): `presentWithContextPutsItemInMailtoSubjectAndExtras` (about lines 164-180) asserts the URI's address is `pickledgamesinc@gmail.com` and `EXTRA_EMAIL` is absent (was: present, line 178); `manualAlertShowsAddressAndCopyActions` (about lines 237-251) also asserts the three actions are in iOS order top to bottom (by their bounds) and each is as wide as the dialog's content.
- `test/…/feedback/FeedbackAlertScreenshotTest.kt` (new): the alert for a report ("Item: Parsnip", so the subject line shows), light and dark, at `w410dp-h1000dp-xhdpi`.

## Out of scope

- The alert surviving a configuration change (noted informationally in the #57 review; no BACKLOG row). The More screen's Contact rows (ASV-516, ASV-518), which call `present` unchanged.
- Any change to the email's subject, body or address (S2, pinned by `FeedbackComposerTest`).

**Files:** edit `…/feedback/FeedbackComposer.kt`, `test/…/feedback/FeedbackComposerTest.kt`; new `test/…/feedback/FeedbackAlertScreenshotTest.kt`; goldens `feedback_email_not_available_light.png`, `feedback_email_not_available_dark.png`. About 120 lines (main about 40, tests about 80).

## Acceptance criteria

- [x] `FeedbackComposerTest.presentWithContextPutsItemInMailtoSubjectAndExtras`: the started intent is `ACTION_SENDTO`, its `mailto` URI's address is `pickledgamesinc@gmail.com`, its subject query and `EXTRA_SUBJECT` are "Stardew Guide: Incorrect info — Item: Parsnip", `EXTRA_TEXT` is the body, and `intent.hasExtra(Intent.EXTRA_EMAIL)` is false (BACKLOG 8.3.1). *Evidence: passes (feedback suite 17/17); fails when `EXTRA_EMAIL` is re-added (M1).*
- [x] `FeedbackComposerTest.manualAlertShowsAddressAndCopyActions`: as today, plus "Copy Address" above "Copy Address & Device Info" above "OK", each node's width equal to the first's (BACKLOG 8.3.2). *Evidence: passes at `w410dp-h1000dp-xhdpi`; also asserts each spans the card, is ≥ 44 dp, has `Role.Button`, the title is a heading and the card's pane title is "Email Not Available"; fails under M2, M3, M7, M8, M10, M12, M13.*
- [x] `FeedbackAlertScreenshotTest` goldens `feedback_email_not_available_light.png` and `feedback_email_not_available_dark.png` committed: centred bold title, centred message with the subject line, three stacked full-width actions with separators, "OK" bold and last (BACKLOG 8.3.2). *Evidence: goldens committed and checked by eye (44 dp rows after review); `verifyRoborazziDebug` fails under M2, M4, M5, M6, M8.*
- [x] Every other `FeedbackComposerTest` case passes unchanged. *Evidence: 17 tests, 0 failures; only the two named cases edited, two new cases added.*
- [x] Validate command green (`.claude/sprint-config.json`). *Evidence: see Close-out "Commands"; CI `build` green on PR #313.*

## Decisions taken by agents

| Decision | Why |
|---|---|
| Ports about 40 iOS lines (`FeedbackComposer.swift:121-134, 150-158, 242-259`); the work is two BACKLOG fixes on S2 code. | Budget. |
| Drop `EXTRA_EMAIL`, keep the address in the `mailto:` URI. | `ACTION_SENDTO` reads its recipient from the URI; with both, some mail apps list the address twice (BACKLOG 8.3.1). The URI is where mail apps read browser `mailto:` links. |
| Keep `EXTRA_SUBJECT` and `EXTRA_TEXT` beside the URI's query. | The #57 review's probe: `MailTo.parse` cuts a subject at a decoded `&`; the extras carry the exact words. |
| Bold "OK" in the Stardew role's face (synthetic bold for Pixellari, which has one weight), not the system alert font. | D3 (Stardew roles, not Material default); the dialog already draws in Stardew roles. iOS's alert is system-drawn; the role and the weight are what 8.3.2 asks to match. |
| Draw the alert in a `Dialog` (outside tap and Back still dismiss) 270 dp wide, not Material's `AlertDialog`. | Material's `AlertDialog` lays its buttons out end-aligned in a flow row; iOS's three-action alert stacks them full width. 270 dp is iOS's alert width (270 pt). |
| Tag the alert's card `FeedbackComposer.ALERT_TEST_TAG` ("feedback.alert"). | `manualAlertShowsAddressAndCopyActions` checks each action spans the card, not only that the three match. |
| Light and dark goldens are byte-identical. | `StardewColors.light` and `.dark` are one role table (iOS has one palette); the dark golden still pins that. |
| No `Depends on`: this ticket edits only `feedback/` files; ASV-518 calls `FeedbackComposer.present` and `FeedbackAlertHost` with their current signatures, which do not change. | One owner per file (LANES rule 1): no file is shared with another sprint-7 ticket. |

## Close-out

- **Changes:** `FeedbackComposer.present` no longer puts `EXTRA_EMAIL` (the address is in the `mailto:` URI only; subject and body extras kept). `FeedbackAlertHost` now draws a `Dialog` card: bold centred title, centred message, three full-width actions in iOS order under one-pixel `separator` lines, "OK" bold. After review: the action rows are `Role.Button`, at least `StardewNamedSize.Button.minimumHeight` (44 dp) tall, draw no ripple (`indication = null`, D3); the card carries `paneTitle` "Email Not Available" and the title `heading()`, as `CoopPrompt`. KDoc records 8.3.1; the "first two routes … are one" note is kept.
- **Tests:** `FeedbackComposerTest.presentWithContextPutsItemInMailtoSubjectAndExtras` (URI address `pickledgamesinc@gmail.com`, `hasExtra(EXTRA_EMAIL)` false); `manualAlertShowsAddressAndCopyActions` (top-to-bottom order by bounds, each action's width equal to the first's and spanning the alert's card, ≥ 44 dp, `Role.Button`, heading and pane title; runs at `w410dp-h1000dp-xhdpi`, where text alone is 39.5 dp, so the 44 dp check bites). New `copyAddressAndDeviceInfoActionCopiesAddressSubjectAndDeviceInfo` (tap copies address, subject, device info) and `backDismissesTheAlert` (Back on the dialog's dispatcher clears `alertMessage`); "OK" asserted to copy nothing. New `FeedbackAlertScreenshotTest` (`emailNotAvailable_light`, `emailNotAvailable_dark`), goldens `app/src/test/screenshots/feedback_email_not_available_{light,dark}.png`.
- **Mutations (each fails the named tests, then reverted):** re-add `EXTRA_EMAIL` → `presentWithContextPutsItemInMailtoSubjectAndExtras`; swap the first two actions → `manualAlertShowsAddressAndCopyActions` + both goldens; drop the action's `fillMaxWidth` → `manualAlertShowsAddressAndCopyActions`; "OK" not bold → both goldens; drop the separators → both goldens; message not centred → both goldens. After review: no `Role.Button` (M7) → `manualAlert…`; no 44 dp minimum (M8) → `manualAlert…` + both goldens; second action calls `copyAddress` (M9) → `copyAddressAndDeviceInfoAction…`; "OK" calls `copyAddress` (M10) → `manualAlert…`; `onDismissRequest = {}` (M11) → `backDismissesTheAlert`; no `heading()` (M12) and no `paneTitle` (M13) → `manualAlert…`.
- **Commands:** `./gradlew assembleDebug lintDebug performanceTest` → BUILD SUCCESSFUL; `./gradlew testDebugUnitTest verifyRoborazziDebug` → BUILD SUCCESSFUL (3557 tests, 0 failures, 0 errors; the first run caught `NoRippleSourceTest` on the new action row, fixed with `indication = null`, D3); the four Python checks → "Reference data ok…", "missing 0", "guidedata check ok: 79 files match MANIFEST.json", "v4 id map and seed databases up to date".
- **Downstream notes (checked against code):** `FeedbackComposer.present(kind, context)` and `FeedbackAlertHost(composer)` keep their signatures; callers today are `StardewReportButton.kt:78-79` and `ItemDetailScreen.kt:100,110` (ASV-516/518's Contact rows call the same two). A screen test that found the alert's actions as Material `TextButton`s now finds plain clickable rows with the same text. `FeedbackComposer.ALERT_TEST_TAG` is new.
- **Left:** the alert surviving a configuration change (out of scope).
- **Follow-up decision (orchestrator to log):** this alert dismisses on an outside tap, while `CoopPrompt` records that iOS's `.alert` never does; which one is right is not settled here.
- **Known gap:** the alert has no scroll container, so with large text in landscape its lower actions can fall off screen.
