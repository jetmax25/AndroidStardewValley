# ASV-342: Make the art cache's "already decoded?" check and its in-flight insert one atomic step

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | — |

**Backlog:** none (found on `master` after the sprint-3 close: `StardewArtCacheTest` failed once on a docs-only commit). Distinct from BACKLOG 10.2.3 (lines 119/125 and the job's `finally`, ASV-343).
**Parity row:** — (shared art cache; every screen's sprites)
**iOS reference (at `034ccf35`):** none (Android cache).

## Scope

- `ui/design/StardewArt.kt` `StardewArtCache.request` (`:230-238`): the cache check at `:235` (`bitmaps.get(key)?.let { return … }`) and the in-flight lookup at `:237` (`inFlight.computeIfAbsent(key) { decodeJob(…) }`) are two steps. A decode that finishes between them (it puts its bitmap at `:245`, then leaves `inFlight` at `:247`) lets a second caller miss both and start a second decode, so `StardewArtCacheTest.kt:143` (`loadsOfOneDrawableAtOnceShareOneDecodeAndAllEndIdle`, `assertEquals(1, decodes)`) can fail at random.
- Make the check and the insert atomic: e.g. re-check `bitmaps` inside the `computeIfAbsent` mapping (return a completed `Deferred` with the bitmap when present), or remove from `inFlight` only after the bitmap is visible under the same lock; pick the smallest change and record it.
- A test seam if needed (a hook between check and insert, test-only, like the existing `decoder` seam) so the race can be forced.
- `docs/parity/PROCESS.md` "Known CI flakes": the row for `StardewArtCacheTest.loadsOfOneDrawableAtOnceShareOneDecodeAndAllEndIdle` (added by the sprint-5 plan, owned by this ticket) is removed in this PR.

## Out of scope

- BACKLOG 10.2.3 (the job's `finally`, `applicationContext`, the decode-sharing test's strength) and 10.1.1 (template tint): ASV-343, after this.

## Acceptance criteria

- [x] New `StardewArtCacheTest` case forces a decode to finish between the check and the insert (through the seam) and asserts one decode; it fails on the old code (record how it was checked) and passes 50 runs in a row with the fix.
- [x] `loadsOfOneDrawableAtOnceShareOneDecodeAndAllEndIdle` passes 50 runs in a row (command and result in the close-out).
- [x] The known-flake row is gone from PROCESS.
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Fix: re-check `bitmaps` inside `inFlight.computeIfAbsent`'s mapping; on a hit map nothing (return null) and hand back a completed `Deferred` with the bitmap. | Smallest change: the decode already puts its bitmap before `inFlight.remove`, and the mapping runs under the map's lock for that key, so a finished decode is always seen. A completed `Deferred` is not stored in `inFlight`, so nothing needs removing. |
| `inFlight`'s value type made nullable (`Deferred<ImageBitmap?>?`). | Kotlin types `computeIfAbsent`'s mapping as non-null; a nullable value type lets it return null ("map nothing"). `ConcurrentHashMap` never stores a null. |
| Seam: `StardewArtCache.betweenCheckAndInsert` (`@VisibleForTesting`, suspend, no-op by default), called between the check and the lookup. | The new test runs a whole first load inside it, so the race is forced every run, not by timing. |

## Close-out

Files: `app/src/main/…/ui/design/StardewArt.kt` (re-check inside `computeIfAbsent`, the `betweenCheckAndInsert` seam), `app/src/test/…/ui/design/StardewArtCacheTest.kt` (new case `aDecodeFinishingBetweenTheCheckAndTheInsertIsNotDecodedAgain`; `@After` resets the seam), `docs/parity/PROCESS.md` (the `StardewArtCacheTest` known-flake row removed). About 45 lines.

- **Fails on the old code:** the seam and the new test were added first, without the fix; `./gradlew testDebugUnitTest --tests '*StardewArtCacheTest*'` → `aDecodeFinishingBetweenTheCheckAndTheInsertIsNotDecodedAgain FAILED`, `java.lang.AssertionError … expected:<1> but was:<2>` (5 tests, 1 failed). With the fix: 5 tests, 0 failures.
- **50 runs:** a loop of `./gradlew testDebugUnitTest --rerun --tests '*StardewArtCacheTest*'` 50 times, each run checked for `tests="5" skipped="0" failures="0" errors="0"` in the result XML → `runs=50 pass=50 fail=0` (covers both the new case and `loadsOfOneDrawableAtOnceShareOneDecodeAndAllEndIdle`).
- **Validate:** `BUILD SUCCESSFUL in 5m 18s`, then the four Python checks ok (`v4 id map and seed databases up to date`).
