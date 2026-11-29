# ASV-130: Port "Report incorrect info" (the feedback email)

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | — |

**Parity row:** `docs/parity/MATRIX.md` → Universal item detail + Report incorrect info (the general feedback row reuses it in S7 More)
**iOS reference (at `034ccf35`):** `Packages/MoreFeature/Sources/MoreFeature/FeedbackComposer.swift:18-260` (`FeedbackKind` subjects and prompts, `FeedbackDiagnostics`, `FeedbackMessage`: recipient, "Stardew Guide: Incorrect info — <context>" subject, "Screen and item: " line, body, `mailtoURL` with `+` encoded; fallback order composer → mailto → alert with "Copy Address", "Copy Address & Device Info", "OK"); `MoreFeature.swift:112-120` (`presentReportIssue`); `AppShellCoordinator.swift:1217-1226`.

## Scope

- `feedback/FeedbackMessage.kt`: `FeedbackKind` (`GENERAL`, `DATA_ISSUE`), `FeedbackDiagnostics(appVersion "<name> (<code>)", osVersion, deviceModel)`, `FeedbackMessage(kind, diagnostics, context)` with the iOS recipient, subjects, prompts and body text verbatim (the body's "iOS Version:" line reads "Android Version:"), `mailtoUri()`.
- `feedback/FeedbackComposer.kt`: `present(kind, context)` starts `ACTION_SENDTO` with the `mailto:` URI (subject and body as extras too); on `ActivityNotFoundException` shows the iOS alert ("Email Not Available", the message with the address and, for a report, the subject; "Copy Address", "Copy Address & Device Info", "OK") through a Compose `AlertDialog` styled with Stardew roles; copying uses `ClipboardManager`. A seam (`FeedbackEnvironment`) for tests.
- No `<queries>` manifest entry (no `resolveActivity`): the exception path covers a device with no mail app.

Files: `app/src/main/java/com/pickledgames/stardewvalleyguide/feedback/{FeedbackMessage,FeedbackComposer}.kt`, `app/src/test/java/com/pickledgames/stardewvalleyguide/feedback/FeedbackComposerTest.kt`.

## Out of scope

- The More screen's general feedback row (S7). The report button itself (ASV-131).

## Acceptance criteria

- [x] `FeedbackComposerTest`: context "Item: Parsnip" gives subject "Stardew Guide: Incorrect info — Item: Parsnip", body starting "Screen and item: Item: Parsnip" then the data-issue prompt, ending with the three diagnostics lines; blank context gives the plain kind subject; the mailto URI encodes `+` as `%2B`; with no mail app the dialog shows and "Copy Address" puts the address on the clipboard (Robolectric).
- [x] Ports iOS `MoreFeature` tests of `FeedbackMessage` / `FeedbackComposer` routes that apply (list names in the file header).
- [x] Validate command green; CI green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| "iOS Version" reads "Android Version"; device model is `Build.MANUFACTURER Build.MODEL`. | Same diagnostics on the platform the report comes from. |
| iOS's composer and `mailto:` routes are one Android route (`Route.MAIL_APP`: `ACTION_SENDTO` to any mail app); the alert is `Route.MANUAL_ALERT`. | Android has no MessageUI composer; `ACTION_SENDTO` with `mailto:` is the platform's mail composer. |
| The alert and email words are Kotlin constants (English), not string resources. | Same as `StardewComponentStrings`: the languages ticket (S9, D9) moves them with the iOS translations. |
| `mailtoUri()` uses `Uri.encode`, which percent-encodes every reserved character (`+` → `%2B`, space → `%20`, `&`, `=`). | Stricter than iOS `URLComponents` but decodes to the same subject and body; the iOS goal (no `+` read as space) holds. |
| The alert is Compose state on the composer (`alertMessage`) drawn by `FeedbackAlertHost`; the three buttons are stacked, ending with "OK". `rememberFeedbackComposer()` builds one over `LocalContext`. | iOS stacks three alert actions; callers (ASV-131) place one host per screen. |
| Not ported: iOS report-button tests and `ReportIncorrectInfo.context`. | The button is ASV-131. |

## Close-out

- Added `feedback/FeedbackMessage.kt` (`FeedbackKind`, `FeedbackDiagnostics`, `FeedbackMessage` with `mailtoUri()`) and `feedback/FeedbackComposer.kt` (`FeedbackEnvironment`, `SystemFeedbackEnvironment`, `FeedbackComposer.present`, `FeedbackAlertHost`, `rememberFeedbackComposer`). Recipient, subjects, prompts, body layout and alert words match iOS `034ccf35` verbatim, with "Android Version:" for "iOS Version:".
- `FeedbackComposerTest`: 15 tests, 0 failures (Robolectric; includes the real `SystemFeedbackEnvironment` with `checkActivities(true)`: dialog shows, "Copy Address" puts `pickledgamesinc@gmail.com` on the system clipboard). Ported iOS test names are listed in the file header.
- Validate command: `BUILD SUCCESSFUL`; reference data ok; 0 placeholders; guidedata 79 files match; v4 id map up to date.
- Nothing is sent: the flow only starts the player's mail app with the composed email.
