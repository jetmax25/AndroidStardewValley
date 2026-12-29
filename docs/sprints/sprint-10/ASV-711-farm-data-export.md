# ASV-711: Export all farms for a feedback submission

| Status | Layer | Depends on |
|--------|-------|------------|
| done (not merged) | data | — |

**Parity row:** `docs/parity/MATRIX.md` → More (feedback, privacy, sound, about/credits)
**iOS reference:** `sprint/12-feedback-and-usage` in the iOS repo, tickets SVG-567 (read only; not on iOS `master` yet)

## Scope

- `feedback/FarmDataExport.kt`: every farm with its settings, every `tracker_progress` row (progress, player names, notes, to-dos, the save's game id) and every `legacy_unmapped` row, as compact JSON compressed with raw DEFLATE.
- At most 700,000 bytes: over it, farms other than the current one are left out, last first, and listed in `omittedFarmIDs`.
- `FarmStore.exportFarmData()` reads it in one transaction, off the main thread. It changes nothing.

## Out of scope

- Reading an export back into the app.

## Acceptance criteria

- [x] An export holds every farm and every row, players' and old unmapped ones too.
- [x] The bytes inflate with the reader's own method (`zlib.decompressobj(-15)`).
- [x] Over the limit the current farm stays; a current farm too large alone, or an unreadable database, gives empty farm data and never blocks a message.
- [x] When the app runs on a throwaway database because the saved one could not be opened (ASV-700), the export says so.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Field names follow the iPhone export (`version`, `currentFarmID`, `farms`, `entries`, `omittedFarmIDs`) | One reader and one runbook serve both apps |
| No separate fish, dish, bundle and museum lists | On Android those are tracker rows already |

## Close-out

`FarmDataExportTest`. On an Android emulator the iPhone reader unpacked three submissions' farm data.
