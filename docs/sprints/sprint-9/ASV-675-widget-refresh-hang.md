# ASV-675: Fix the widget refresh test that fails now and then

| Status | Layer | Depends on |
|--------|-------|------------|
| done | logic | ASV-693 |

**Parity row:** none (a test fault)
**iOS reference (at `034ccf35`):** none

## Scope

- `WidgetRefreshTest.eachReceiversUpdateRefreshesTheSnapshotWithNoActivity` failed twice on CI (run 51663999857 attempt 1: "timed out waiting for BirthdaysWidgetReceiver"; run 51681275368 attempt 1: `assertNotNull` on the snapshot). Find the cause, say whether a placed widget can miss a refresh, and fix it.

**Files:** `app/src/test/java/com/pickledgames/stardewvalleyguide/widgets/WidgetRefreshTest.kt`.

## Out of scope

- The app's widget code: no fault found in it.

## Acceptance criteria

- [x] The cause is shown, and both CI failures are reproduced on the old test.
- [x] An update in the test reaches one receiver and asks for one refresh; the test fails when it reaches all three.
- [x] The test fails when one receiver asks for no refresh.

## Decisions taken by agents

| Decision | Why |
|---|---|
| The update is handed to the receiver's `onReceive`, not sent with `sendBroadcast` | Robolectric delivers a broadcast naming one component to every manifest receiver with that action. |
| The manifest declaration is asserted from the package manager | The direct call no longer goes through it. |
| `aWidgetAddedReadsTheAppsOwnStore` uses the same helper | It left two refreshes running past the end of the test. |

## Close-out

**Cause.** One update sent with `sendBroadcast` to `BirthdaysWidgetReceiver` reached all three receivers (seen by logging `onReceive`), so it started three refreshes, each adding to `runs`. The test waited for `runs == index + 1`:

- two or three ending between two looks of the test thread jump past the value, so the 60 s wait times out;
- a refresh left over from the last receiver can satisfy the next wait after the snapshot file was deleted, so the snapshot is missing.

It also meant each receiver was never tested alone.

**Players.** Not affected, from reading the code and Android's rule that a broadcast naming a component goes to it only: the app's own `REFRESH` broadcast reached one receiver even under Robolectric, the refresh lock is released before the redraw, the broadcast is finished within 8 s (a refresh slower than that can lose its process), and failures are logged. Not checked on a device.

**Not established.** Why it was not seen before ASV-693.

**Seen failing** (temporary edits, then restored):

| On | Change | Result |
|---|---|---|
| old test | test thread sleeps 3 s before its first look | "timed out waiting for BirthdaysWidgetReceiver" |
| old test | two redraws slowed by 1 s, later reads by 3 s | `assertNotNull` on the snapshot |
| new test | the update sent with `sendBroadcast` | an empty list at the assert (the three requests show only with the main looper idled after the send) |
| new test | `LocatorWidgetReceiver` asks for no refresh | one request where two were expected (the old test passed) |

The new test also passed with the 3 s sleep and the slowed redraws.

**Commands** (local; the full validate command is left to CI):

- `testDebugUnitTest --tests '*widgets.*'`: 67 tests, 0 failures.
- `assembleDebug lintDebug` and the Python checks: `BUILD SUCCESSFUL`; `check_reference_data.py`, `check_item_images.py`, `sync_ios_content.py --check` and `build_v4_id_map.py --check` pass.
