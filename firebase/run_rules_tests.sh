#!/bin/bash
# Rules tests on the local emulator (needs the Firebase CLI and Java). `demo-` projects never reach a live service.
set -euo pipefail
cd "$(dirname "$0")"
firebase emulators:exec --only firestore --project demo-feedback "python3 tests/test_rules.py -v"
