# ASV-717: Set up the live inbox and release

| Status | Layer | Depends on |
|--------|-------|------------|
| blocked: The Developer's yes | infra | ASV-710 to ASV-716, and The Developer's yes to each step |

**Parity row:** `docs/parity/MATRIX.md` → More (feedback, privacy, sound, about/credits)
**iOS reference:** `sprint/12-feedback-and-usage` in the iOS repo, tickets SVG-571, SVG-576 (read only; not on iOS `master` yet)

## Scope

- Each step needs its own yes from The Developer:
- Deploy the combined rules from ASV-710 to the shared Firebase project.
- Use the release app `com.pickledgames.stardewvalleyguide` registered in Firebase.
- Link Play Console to the Firebase project's Google Cloud project for Play Integrity, add Play's app-signing SHA-256 fingerprint in App Check, then enforce App Check for Firestore once both apps pass.
- Put the three values in `feedback.properties`, install from a Play internal test track, send one submission and read it back with the reader.
- Publish the privacy policy, support page and FAQ, and update Play's Data safety form, before the version is submitted.
- Send the same submission twice to the live inbox: the second answer must be 409 `ALREADY_EXISTS`, as on the emulator. If it is 403, the app would tell a player whose first answer was lost that the message could not be sent.

## Out of scope

- Anything that costs money. If a step asks for a billing account, stop and ask.

## Acceptance criteria

- [ ] One submission from a Play-installed build is read back from the live inbox, and a request without an App Check token is refused.
- [ ] The iPhone app still sends after the rules are deployed.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out

(open)
