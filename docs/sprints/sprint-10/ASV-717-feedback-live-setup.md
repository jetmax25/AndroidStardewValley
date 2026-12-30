# ASV-717: Set up the live inbox and release

| Status | Layer | Depends on |
|--------|-------|------------|
| on hold: The Developer's yes to each live step | infra | ASV-710 to ASV-716, and The Developer's yes to each step |

**Parity row:** `docs/parity/MATRIX.md` → More (feedback, privacy, sound, about/credits)
**iOS reference:** `sprint/12-feedback-and-usage` in the iOS repo, tickets SVG-571, SVG-576 (read only; not on iOS `master` yet)

## Scope

- Each step needs its own yes from The Developer:
- Deploy the combined rules from ASV-710 to the shared Firebase project. First check that the live rules still equal the iPhone branch's file, and keep a copy to go back to. From then on both repos must hold the combined file: a deploy of the iPhone repo's own file would shut Android out.
- Use the release app `com.pickledgames.stardewvalleyguide` registered in Firebase.
- Link Play Console to the Firebase project's Google Cloud project for Play Integrity, add Play's app-signing SHA-256 fingerprint in App Check. App Check is already enforced for Firestore (iOS SVG-576, 28 December 2026), so nothing from Android is accepted before this step.
- Put the three values in `feedback.properties`, install from a Play internal test track, send one submission and read it back with the reader.
- Publish the privacy policy, support page and FAQ, and update Play's Data safety form, before the version is submitted.
- Send the same submission twice to the live inbox: the second answer must be 409 `ALREADY_EXISTS`, as on the emulator. If it is 403, the app would tell a player whose first answer was lost that the message could not be sent.

## Decided by The Developer (28 December 2026)

- Android feedback goes into the iPhone app's inbox, in the same Firebase project. This settles the design; each live step above still needs its own yes.

## Out of scope

- Anything that costs money. If a step asks for a billing account, stop and ask.

## Acceptance criteria

- [ ] One submission from a Play-installed build is read back from the live inbox, and a request without an App Check token is refused.
- [ ] The iPhone app still sends after the rules are deployed.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out

**Done so far**

- 28 December 2026: combined rules deployed on The Developer's yes. Before: the live rules equalled the iPhone branch's `firebase/firestore.rules` at `3fa85daf` (ruleset `315cc615`), which is the file to go back to. After: the live rules equal this repo's file (ruleset `3253edd8`), an outside read gives 403, and the database is still on the free tier.

- 29 December 2026: `feedback.properties` (git-ignored, on The Developer's Mac only) holds the three values; `checkFeedbackInbox`, the release build and `tools/check_release_apk.py` pass with them, and a read of the live inbox with them is refused by the rules (403).

- 30 December 2026: on The Developer's yes, the Play app signing SHA-256 was added to the Android app in Firebase, and Google accepted the app's Play Integrity registration. Reading the settings back cannot prove that registration; only a send from a Play-installed build can.

**Open**

- Play Console is not connected to the Google Cloud project yet.
- No Play-installed build has been tested.
- Every other step in Scope.
