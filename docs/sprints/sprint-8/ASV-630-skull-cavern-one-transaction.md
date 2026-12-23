# ASV-630: Write the Skull Cavern kit and luck in one transaction, and pin its race and luck picker (BACKLOG 16.1.1, 16.3.4, 16.3.7)

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-603 (edits `caveguide/SkullCavernProgress.kt` and `farm/FarmStore.kt`) |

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

- [ ] `SkullCavernProgressTest.aFailedLuckWriteLeavesTheOldTierAndKit`: a `FarmStore` whose `clock` throws on the last row write of a tier change (check that each row write reads `clock`; if not, inject the throw another deterministic way and record it). After the failed `setLuck`, and after a failed `setLastKit`, the stored luck and kit are the old ones. Fails on the old code (recorded).
- [ ] `SkullCavernModelTest.twoStepperTapsOnTwoThreadsBothLand`: two models over separate `FarmStore`s on `Dispatchers.IO` (not `RoomTestDb.io`), gated so both taps overlap; both counts are stored. Fails with the lock removed (recorded).
- [ ] `SkullCavernScreenTest`: a case asserts the drawn luck label is hidden from accessibility (fails without `hideFromAccessibility`); `theLuckPickerListsTheFiveLabelsAndStaysInTheWindow` also asserts the open list's top is above the picker button's top (authorised change of an existing test).
- [ ] Existing Skull Cavern tests and goldens pass unchanged otherwise.
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| A new `setCompletedNow` rather than a general batch API. | One caller; matches `setTextNow`. |

## Close-out

(Implementer fills.)
