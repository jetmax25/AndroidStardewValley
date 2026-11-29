# ASV-106: Act on the right farm after a delete on the Edit Farms list

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | — |

**Parity row:** none (old-app data bug; D10 no lost progress)

## Scope

Found in the ASV-102 review (PR #50, about 85 % sure, not reproduced on a device): `adapters/FarmsAdapter.kt:39-42` captures each row's position when the row is bound, and `notifyItemRemoved` does not rebind the rows below. After one delete, a delete or rename on a lower row acts on the farm one row further down, and a delete also wipes that farm's progress.

- Reproduce first with a Robolectric test on `FarmsAdapter` with a `RecyclerView` (bind 3 farms, remove row 0 via the adapter's own path, click delete/rename on the new row 1, assert the callback gets farm "C"'s id, not "D"/out of range). If it does not reproduce, write that in the Close-out with the test kept as a guard and stop.
- Fix: resolve the position at click time (`bindingAdapterPosition`, ignore `NO_POSITION`), never a captured one.

## Out of scope

- `FarmRepository.kt`, `EditFarmsFragment.kt` (ASV-103/104 lane). Any visual change.

## Acceptance criteria

- [x] The test above fails before the fix (or the Close-out shows it does not reproduce) and passes after.
- [x] Validate command green; CI green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Primary constructor takes a click callback `(Farm, Int) -> Unit`; a secondary `(List<Farm>, MainActivity)` constructor keeps the old dialog-opening behaviour, so `EditFarmsFragment.kt` is unchanged. | A JVM test cannot build `MainActivity` (Dagger, ads); the ticket keeps the fragment out of scope. |
| The click listener is set once in `onCreateViewHolder` and reads both the farm and the position from `farms[bindingAdapterPosition]` at tap time; `NO_POSITION` or a position past the list end does nothing. | Farm and position can never disagree; a tap during a remove animation is dropped rather than acting on the wrong farm. |
| Row text and sprite use the row's own `Context` instead of `MainActivity`. | Same resources; no behaviour change, lets the test host the adapter in a plain Activity. |
| Test uses 4 farms (A–D), not 3. | With 3, the stale tap on new row 1 lands out of range and `updateFarm` silently ignores it; 4 shows the data-loss case (D). A third test covers the out-of-range case. |

## Close-out

- **Reproduced.** `app/src/test/java/com/pickledgames/stardewvalleyguide/adapters/FarmsAdapterTest.kt`, run against the adapter with the test seam but the old bind-time position: 3 tests, 2 failed. `aTapAfterADeleteAboveActsOnTheFarmNowInThatRow`: `expected:<1> but was:<2>` (the tap on C's row reported D's position, so a delete would have removed D and its progress). `aTapOnTheLastRowAfterADeleteStaysInRange`: `expected:<2> but was:<3>` (out of range; the fragment ignores it).
- **Fixed.** `adapters/FarmsAdapter.kt` resolves the row with `bindingAdapterPosition` at tap time. Same test: 3 tests, 0 failures.
- **Validate command:** `BUILD SUCCESSFUL in 1m 19s`; `Reference data ok. 830 image names checked, 0 use the placeholder.`; `placeholders 0` / `missing 0`; `guidedata check ok: 79 files match MANIFEST.json`; `v4 id map and seed databases up to date`.
- CI: see the PR checks.
