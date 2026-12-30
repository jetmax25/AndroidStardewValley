# ASV-714: Replace the feedback emails with an in-app form

| Status | Layer | Depends on |
|--------|-------|------------|
| done (not merged) | ui | ASV-713 |

**Parity row:** `docs/parity/MATRIX.md` → More (feedback, privacy, sound, about/credits)
**iOS reference:** `sprint/12-feedback-and-usage` in the iOS repo, tickets SVG-570 (read only; not on iOS `master` yet)

## Scope

- One form for **Send Feedback**, **Report Missing/Incorrect Info** and every **Report** button: kind, message, optional email, the list of what is sent, Send, and the reference after sending.
- Drawn once over the shell. Closing with unsent text asks first. The text survives rotation, a language change and the app being stopped in the background.
- The email flow, its alert, its strings and its tests are deleted. More's Contact footer says what happens now.

## Out of scope

- Attachments and screenshots.

## Acceptance criteria

- [x] Every former email entry opens the form, with the reported item named.
- [x] Send works once per tap, a failed send keeps the text, and an unchanged retry keeps its reference.
- [x] With tracking off, the form says so and the submission carries no feature use.
- [x] A widget or notification link never discards typed text.
- [x] Goldens: form light and dark, a report, a failure, the sent state, and More.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Hosted by the activity, not by each page | One form, and no page can lose it by being closed |

## Close-out

`FeedbackFormModelTest`, `FeedbackFormTest`, `DeepLinkAlertRestoreTest`, `ShellDeepLinksTest`. By hand on an Android 15 emulator: a report with an email, text kept through rotation, offline then **Try Again**, tracking off, Back asking first; all read back from the local inbox.

**Untested:** TalkBack on the form.
