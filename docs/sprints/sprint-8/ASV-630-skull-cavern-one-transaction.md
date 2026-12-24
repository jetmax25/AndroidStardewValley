# ASV-630: Write the Skull Cavern kit and luck in one transaction, and pin its race and luck picker (BACKLOG 16.1.1, 16.3.4, 16.3.7)

| Status | Layer | Depends on |
|--------|-------|------------|
| done (#391) | logic | ASV-603 (edits `caveguide/SkullCavernProgress.kt` and `farm/FarmStore.kt`) |

**Parity row:** `docs/parity/MATRIX.md` → Cave guide
**iOS reference (at `034ccf35`):** `Packages/CaveGuideFeature/Sources/CaveGuideFeature/SkullCavernProgress.swift:47-91` (`luckToday`, `lastKit`, `clear`: synchronous on the main actor, so no reader sees a half write)

`…/` = `app/src/main/java/com/pickledgames/stardewvalleyguide/`, `test/…/` = `app/src/test/java/com/pickledgames/stardewvalleyguide/`.

## Scope

- `…/caveguide/SkullCavernProgress.kt`: `writeLuck` clears the other tiers and then sets the new one as separate one-row writes (five in all), so a reader, or a killed process, can see two or zero flags. Make each public write (`setLastKit`, `setLuck`, `update`, `clear`) do all its row writes (kit text and luck flags) in **one** `FarmStore.inTransaction`. Keep: the per-farm `lockFor`; the write player resolved by `player.forWrite(farmId)` before the transaction; `update`'s fresh read inside the lock and its rule that an unchanged luck rewrites no luck row; the write order; no stored key or byte changes.
- `…/farm/FarmStore.kt`: add the blocking `setCompletedNow(farmId, domain, entityId, done, playerId)` beside `setTextNow`, through `writeNow` (the tombstone guard). It reports exactly what ASV-603 makes an edit (`checkOff = false`) report: never a check-off. Do not use `applyImport` (it reports an import).
- Tests for 16.3.4 (two-thread steppers at the model) and 16.3.7 (two weak screen pins).

## Out of scope

- Any change to the estimate, the screen's layout or the iOS rules.

**Files:** edited `…/caveguide/SkullCavernProgress.kt`, `…/farm/FarmStore.kt`, `test/…/caveguide/SkullCavernProgressTest.kt`, `test/…/caveguide/SkullCavernModelTest.kt`, `test/…/ui/caveguide/SkullCavernScreenTest.kt`. About 150 lines.

## Acceptance criteria

- [x] `SkullCavernProgressTest.aFailedLuckWriteLeavesTheOldTierAndKit`: a `FarmStore` whose `clock` throws on the last row write of a tier change (check that each row write reads `clock`; if not, inject the throw another deterministic way and record it). After the failed `setLuck`, and after a failed `setLastKit`, the stored luck and kit are the old ones. Fails on the old code (recorded).
- [x] `SkullCavernModelTest.twoStepperTapsOnTwoThreadsBothLand`: two models over separate `FarmStore`s on `Dispatchers.IO` (not `RoomTestDb.io`), gated so both taps overlap; both counts are stored. Fails with the lock removed (recorded).
- [x] `SkullCavernScreenTest`: a case asserts the drawn luck label is hidden from accessibility (fails without `hideFromAccessibility`); `theLuckPickerListsTheFiveLabelsAndStaysInTheWindow` also asserts the open list's top is above the picker button's top (authorised change of an existing test).
- [x] Existing Skull Cavern tests and goldens pass unchanged otherwise.
- [x] Validate command green (`.claude/sprint-config.json`): CI run 51410600996 on `288425a2`, pass (25m55s).

## Decisions taken by agents

| Decision | Why |
|---|---|
| A new `setCompletedNow` rather than a general batch API. | One caller; matches `setTextNow`. |
| `update` keeps its read and its `transform` outside the transaction; only the row writes are inside it. | The scope keeps the fresh read inside the lock; `aKitOnlyUpdateNeverRestoresLuckTheDayAdvanceCleared` advances the day from inside `transform`, which an open transaction would deadlock. |
| `twoStepperTapsOnTwoThreadsBothLand` gates each tap's luck read, not its kit-text read. | A query callback runs before its query, so a gate on the kit read let the released tap write before the other read: with the lock removed the test still passed. The luck read follows the kit read, so both taps have read before either writes. |
| Carry (ASV-603 review): tests that `removeCustomItem`, `resetChecks` and `writeLuck` report no check-off. `writeLuck`'s writes now go through `setCompletedNow`, which takes no `checkOff`. | Its test is proven two ways: `checkOff = false` dropped from the old `writeLuck`, and a `report` call added to `setCompletedNow`. |
| Carry (ASV-603 review): the stale "no check-off hook until S8" comments corrected in `CalendarTodoTest`, `FestivalDetailModelTest`, `PrepChecklistModelTest`, `SkullCavernModelTest`. | The hook exists since ASV-603. |
| Files outside the ticket's list: `MinesPrepChecklistTest.kt` (the two prep tests), `PrepChecklistModelTest.kt`, `CalendarTodoTest.kt`, `FestivalDetailModelTest.kt` (comments). | The two carries. |

## Close-out

Each public write of `SkullCavernProgress` now does its row writes in one `FarmStore.inTransaction`; `FarmStore.setCompletedNow` is new. No stored key or byte changed, and no production file outside those two.

Proofs (each break was made, seen to fail, and restored):

| Test | Break | Result |
|---|---|---|
| `aFailedLuckWriteLeavesTheOldTierAndKit` | the old `SkullCavernProgress` and `FarmStore` (every row write reads `clock`) | fails: "a half luck write was kept" |
| `twoStepperTapsOnTwoThreadsBothLand` | `lockFor` returns a new `Mutex` each call | fails: "a tap was lost" (`twoKitChangesOnTwoThreadsBothLand` too) |
| `theDrawnLuckLabelIsHiddenFromAccessibility` | `hideFromAccessibility` removed | fails |
| `theLuckPickerListsTheFiveLabelsAndStaysInTheWindow`, new top assertion | the drop-down always below the button, with the assertion moved ahead of the bounds loop | fails: list top 2344 vs button top 2279 (in its committed place the older bounds assertion fails first, by 3 px) |
| `noKitOrLuckWriteReportsACheckOff` | `checkOff = false` dropped from the old `writeLuck`; also a `report` added to `setCompletedNow` | fails both ways |
| `removingACheckedCustomLineReportsNoCheckOff` | `checkOff = false` dropped from `removeCustomItem` | fails |
| `resetChecksReportsNoCheckOff` | `checkOff = false` dropped from `resetChecks` | fails |

Local: the test classes above and the ones touched, the farm package, the Cave Guide screenshots (unchanged), `assembleDebug`, `lintDebug` and the four Python checks. The full validate command was not run locally (the machine is shared); CI runs it.
