# Feedback inbox

The feedback form (ASV-710 to ASV-714) adds one document per submission to `feedback/{reference}`. `firestore.rules` lets an app create a valid document and nothing else.

**`firestore.rules` is live** in `stardew-valley-companion` since 28 December 2026 (ASV-717). A Firestore database has exactly one ruleset, and the iPhone app uses the same one, so this file accepts both apps' submissions. Deploying the iPhone repo's own older file would shut Android out. Every deploy needs The Developer's yes; compare the live rules with this file first.

## Test

`firebase/run_rules_tests.sh` runs the rules on a local emulator (needs the Firebase CLI and Java). `tests/golden_commit_android.json` is the exact request this app builds; `FirestoreFeedbackSenderTest` holds the app to it. `tests/golden_commit_ios.json` is the iPhone app's.

## Try the form by hand

1. `cd firebase && firebase emulators:start --only firestore --project demo-feedback`
2. Run a debug build on an Android emulator. Debug builds send only to `10.0.2.2:8085`, the Mac as the Android emulator sees it.

## Release builds

`bundleRelease` needs a git-ignored `feedback.properties` at the repository root:

```properties
projectId=
apiKey=
applicationId=
```

They are the Firebase project's id, and the API key and app id of the Android app registered in it. All three end up readable inside the published app; the rules and App Check are what guard the inbox. Never put a service account key here.
