# ASV-710: Accept Android feedback in the inbox rules, tested on the local emulator

| Status | Layer | Depends on |
|--------|-------|------------|
| done (not merged) | infra | — |

**Parity row:** `docs/parity/MATRIX.md` → More (feedback, privacy, sound, about/credits)
**iOS reference:** `sprint/12-feedback-and-usage` in the iOS repo, tickets SVG-566 (read only; not on iOS `master` yet)

## Scope

- `firebase/firestore.rules`: the iPhone app's ruleset plus an Android shape in the same `feedback` collection. An Android document has `platform` = `android` and `androidVersion` where an iPhone one has `iosVersion`; every other field and limit is the same.
- `firebase/firebase.json` (emulator on 127.0.0.1:8085), `firebase/run_rules_tests.sh`, `firebase/tests/test_rules.py`, and one golden request per platform.
- `firebase/README.md`: how to test, and that nothing here is deployed without The Developer's yes.

## Out of scope

- Deploying the rules, or any call to the live project.

## Acceptance criteria

- [x] A valid Android submission is stored once; the same reference again answers 409 `ALREADY_EXISTS`.
- [x] The exact request the iPhone app sends today is still accepted by these rules.
- [x] Read, list, change and delete are refused; so are unknown fields, a document with both or neither platform version, wrong sizes and a client-chosen time.
- [x] `firebase/run_rules_tests.sh` passes with project `demo-feedback`, which never reaches a live service.

## Decisions taken by agents

| Decision | Why |
|---|---|
| One ruleset for both apps | A Firestore database has exactly one ruleset. An Android-only one would lock the iPhone app out when deployed |
| `androidVersion` and `platform` instead of reusing `iosVersion` | The iPhone field is required and named for iOS; a wrong name in every Android report would mislead whoever reads them |

## Close-out

`firebase/run_rules_tests.sh`: 9 of 9 pass on the local emulator, with both apps' real requests. Nothing deployed.
