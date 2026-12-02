# ASV-179: Keep the art cache's pending count balanced

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | — |

**Parity row:** none (stability; `docs/sprints/BACKLOG.md` item 2.3)
**iOS reference (at `034ccf35`):** none (Android-only: the decode cache and its test idling count)

## Scope

- `app/src/main/java/com/pickledgames/stardewvalleyguide/ui/design/StardewArt.kt`, `StardewArtCache`:
  - The pending count behind `isIdle` is balanced whatever scope or dispatcher the caller uses. Today a load is counted, and uncounted in a `finally` that runs on the caller's dispatcher (`load`, `tracked`); a cancelled load whose dispatcher is gone (a test's main looper after the test) never runs that `finally`, so the count stays up for the rest of the JVM and every later test that waits for the art times out (seen: 2 to 82 counted loads after the first `VillagersNavGraphTest` test; Sprint 3's ASV-172 and ASV-178 worked around it in their own tests).
  - `inFlight.remove` runs in a `finally`: a decode that throws anything but `OutOfMemoryError` (`StardewArt.kt:191-205` on `master`) leaves its key in flight, and that sprite never loads (BACKLOG 2.3).
  - Public API unchanged: `isIdle`, `load`, `preload`, `cached`, `clear`, `sampleSize`, `rememberStardewBitmap`, `StardewArtImage`. Art output unchanged (no golden changes).
- JVM tests: `app/src/test/java/com/pickledgames/stardewvalleyguide/ui/design/StardewArtCacheTest.kt` (new).

## Out of scope

- Removing the workarounds in other test classes (`VillagersNavGraphTest`, the villager detail tests): the S3 and S4 tickets that own those files.
- `StardewBackground.kt` (not claimed): it keeps calling `StardewArtCache.tracked`, whose new release on cancel covers it.
- Wiring `clear()` to `onTrimMemory` (BACKLOG 2.4).

## Acceptance criteria

- [x] A JVM test cancels a load mid-decode, and one disposes its composition, each with the caller's dispatcher gone, and asserts the count returns to 0 and `isIdle` becomes true (`StardewArtCacheTest.aLoadCancelledMidDecodeWithItsDispatcherGoneLeavesTheCacheIdle`, `aDisposedCompositionWithItsDispatcherGoneLeavesTheCacheIdle`).
- [x] A test that an exception in decode leaves no stale in-flight entry, so a retry loads (`StardewArtCacheTest.anExceptionInDecodeLeavesNothingInFlightSoARetryLoads`).
- [x] The full unit suite passes 3 times in a row with no art-idle timeout (Close-out).
- [x] Validate command green (`.claude/sprint-config.json`).
- [x] CI green (PR checks).

## Decisions taken by agents

| Decision | Why |
|---|---|
| `load` runs its whole request (bounds, decode) in a job of the cache's own scope (never cancelled, IO pool) and counts that job until it completes (`invokeOnCompletion`); the caller only awaits it. | The count no longer needs the caller's dispatcher: cancelling the caller only stops its wait. |
| `tracked` (used by `rememberStardewBitmap` and the backdrop in `StardewBackground.kt`) keeps running its block on the caller's dispatcher, but its mark is released at most once, by its `finally` or by a child `Job` of the caller that is cancelled on the cancelling thread. | Composition disposal or recomposer cancellation releases the mark at once, without the `finally` being dispatched. The block's threading is unchanged, so `StardewBackground.kt` (not claimed) needs no edit and art timing on screens is as before. |
| Rejected: writing `rememberStardewBitmap`'s state from the cache's scope (IO thread). | Tried first: it also covers a composition that is never cancelled, but it moved the state write off the main thread and `VillagerDetailScreenTest.gaveAsGiftToday_isDisabledForKent_inYearOne` (which does not wait for the art) failed in 2 of 4 full runs; with the kept design 0 of 4. Residual: a composition never cancelled whose dispatcher is gone still holds its mark; Compose cancels effects on dispose and on recomposer cancel, which every test teardown does. |
| The decode job is created `LAZY` and started after `computeIfAbsent` stores it; it removes itself with `inFlight.remove(key, job)` in a `finally`. | The removal can never run before the entry exists, and only removes its own entry. |
| A decode that throws any `Exception` (not only `OutOfMemoryError`) is a failed decode: null, not cached, retried next time. | The documented contract ("a failed decode draws the blank and is retried"); before, the exception reached `load`'s caller (crashing a `LaunchedEffect`) and the key stayed in flight. |
| `StardewArtCache.decoder` is an `internal` `@VisibleForTesting` seam over `BitmapFactory.decodeResource`. | The tests hold a decode mid-way and make one throw; nothing else changes it. |

## Close-out

- `ui/design/StardewArt.kt`: `StardewArtCache` counts through a one-shot `Mark`; `load` counted in the cache's scope; `tracked` released on caller cancel; decode job removes itself from `inFlight` in a `finally`; any decode exception is a failed decode. Public API and art output unchanged (no golden touched).
- `ui/design/StardewArtCacheTest.kt` (new, 4 tests): cancelled load with its dispatcher gone; disposed composition (a `Composition` on a `Recomposer` whose dispatcher is never run again); exception then retry; three loads at once share one decode and end idle. Against the old `StardewArt.kt` (with only the seam added) all 4 fail: the first leaves the count up and the rest fail "the art cache was busy before the test", the reported cascade; the exception test alone fails with `IllegalStateException: decode failed`.
- Full unit suite 3 times in a row (`./gradlew cleanTestDebugUnitTest testDebugUnitTest`): 1383 tests, 0 failures, 0 errors each run; no `ComposeTimeoutException`.
- Validate command: `BUILD SUCCESSFUL in 2m 28s`; `Reference data ok.`; `missing 0`; `guidedata check ok: 79 files match MANIFEST.json`; `v4 id map and seed databases up to date`.
- Left: the ASV-172 / ASV-178 workarounds in `VillagersNavGraphTest` and the villager detail tests can now be dropped by the tickets that own those files.
