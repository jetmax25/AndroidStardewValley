# ASV-130: Port "Report incorrect info" (the feedback email)

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | — |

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

- [ ] `FeedbackComposerTest`: context "Item: Parsnip" gives subject "Stardew Guide: Incorrect info — Item: Parsnip", body starting "Screen and item: Item: Parsnip" then the data-issue prompt, ending with the three diagnostics lines; blank context gives the plain kind subject; the mailto URI encodes `+` as `%2B`; with no mail app the dialog shows and "Copy Address" puts the address on the clipboard (Robolectric).
- [ ] Ports iOS `MoreFeature` tests of `FeedbackMessage` / `FeedbackComposer` routes that apply (list names in the file header).
- [ ] Validate command green; CI green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| "iOS Version" reads "Android Version"; device model is `Build.MANUFACTURER Build.MODEL`. | Same diagnostics on the platform the report comes from. |

## Close-out

(Implementer fills.)
