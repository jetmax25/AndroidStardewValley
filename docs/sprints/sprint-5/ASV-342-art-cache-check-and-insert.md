# ASV-342: Make the art cache's "already decoded?" check and its in-flight insert one atomic step

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | — |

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

- [ ] New `StardewArtCacheTest` case forces a decode to finish between the check and the insert (through the seam) and asserts one decode; it fails on the old code (record how it was checked) and passes 50 runs in a row with the fix.
- [ ] `loadsOfOneDrawableAtOnceShareOneDecodeAndAllEndIdle` passes 50 runs in a row (command and result in the close-out).
- [ ] The known-flake row is gone from PROCESS.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| | |

## Close-out

(Implementer fills.) Files: `…/ui/design/StardewArt.kt`, `test/…/ui/design/StardewArtCacheTest.kt`, `docs/parity/PROCESS.md`. About 100 lines.
