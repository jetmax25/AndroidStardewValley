# ASV-713: Send feedback to the inbox, guarded by App Check

| Status | Layer | Depends on |
|--------|-------|------------|
| done (not merged) | infra | ASV-710, ASV-711, ASV-712 |

**Parity row:** `docs/parity/MATRIX.md` → More (feedback, privacy, sound, about/credits)
**iOS reference:** `sprint/12-feedback-and-usage` in the iOS repo, tickets SVG-569, SVG-571, SVG-572 (read only; not on iOS `master` yet)

## Scope

- `feedback/FirestoreFeedbackSender.kt`: one REST create per submission, over the platform's own HTTP client.
- Release builds attach an App Check token from Play Integrity. Firebase is started by hand, under its own name, only when **Send** is tapped; `FirebaseInitProvider` is removed from the manifest.
- Debug builds talk only to a Firestore emulator on the Mac (`10.0.2.2:8085`, project `demo-feedback`) and contain no Firebase.
- The live project's values come from a git-ignored `feedback.properties`; without it `bundleRelease` fails.
- `tools/check_release_apk.py` fails if Firebase starts by itself or Firebase Analytics or Crashlytics is in the APK.

## Out of scope

- Creating keys, registering the app or enforcing App Check (ASV-717).

## Acceptance criteria

- [x] A 409 counts as sent only when the answer names `ALREADY_EXISTS`. `ABORTED`, an empty answer and an unreadable one are failures.
- [x] Offline, refused, too large and server errors are told apart; without an App Check token nothing is sent.
- [x] The request equals the golden one the rules tests accept.
- [x] The release APK holds no Firebase Analytics, so nothing can report screen names by itself.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Only the App Check library is added, not Firestore's SDK | One write needs one request; the SDK adds megabytes and an offline queue the form does not want |
| A new reference when the text changed since the last try | With one reference per form (iOS), a lost answer, an edit and a retry would answer `ALREADY_EXISTS` and lose the edit |
| Play Integrity in place of App Attest | App Attest is Apple's. Play Integrity vouches only for copies installed from Google Play |

## Close-out

`FirestoreFeedbackSenderTest`, `tools/check_release_apk.py`. An independent review found that discarding during a send did not cut the connection, and that farm data was packed on the main thread; both fixed.

**Untested:** App Check with Play Integrity. It compiles and is in the release APK, but a token needs the live project and a copy installed from Google Play (ASV-717).
