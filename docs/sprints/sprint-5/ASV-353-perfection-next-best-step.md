# ASV-353: Port the Perfection next best step

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | ASV-318 |

**Parity row:** `docs/parity/MATRIX.md` → Perfection calculator
**iOS reference (at `034ccf35`):** `Packages/PerfectionFeature/Sources/PerfectionFeature/NextBestStep.swift:47-72` (gain per unit = weight / total; all-or-nothing kinds gain their whole weight only when exactly one unit is left; Obelisks and Clock only when nothing else is left; nil-count categories dropped, 50-51; highest gain wins, ties to tracker order; "Label (+0.14%)" / "Label (N left for +W%)"); `PerfectionFeature.swift:204-252` (candidates: the first doable stardrop, shipping row or fish; walnuts only with Ginger Island; fixed labels such as "Befriend another villager"); tests `NextBestStepTests.swift` (20 cases; `suggest` is pure over a summary of injected counts, 11-18, 44-49).

## Scope

- `…/perfection/NextBestStep.kt`: `suggest(summary, candidates)`, pure over a summary of counts; the gain rules, candidate order and labels above; a suggestion names what it opens (item id, list, category kind). ASV-318's `PerfectionSource` exposes the suggestion for the current farm.

## Out of scope

- The gates themselves (ASV-317 ports the seven gate tests). The screen (ASV-320).

## Acceptance criteria

- [x] `NextBestStepTest`: ports every `NextBestStepTests` case ASV-317 did not port, by name, the Clock-only case included (counts are injected, so no building writer is needed); a fresh farm suggests "Befriend another villager (+0.32%)" (`NextBestStepTests.swift:29-41`).
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| The fish gate (iOS `PerfectionDoableNow.isDoable(fish)` / `isIslandOnly`, `PerfectionTrackers.swift:71-89`; the amendment's `PerfectionFeature.swift:71-89` names the same lines in `PerfectionTrackers.swift`) is ported here, in `perfection/PerfectionTrackers.kt`, with `testIslandOnlyFishNeedGingerIsland` and `testTheFishCandidateIsInSeason`. | Binding amendment from the ASV-317 review (#161): ASV-317 left the fish gate out; this ticket owns it and `PerfectionTrackers.kt` is added to its Files only for it. |
| The 13 ported tests drop iOS's `test` prefix (`islandOnlyFishNeedGingerIsland`), each with a KDoc naming the iOS test. | ASV-317's `PerfectionTrackersTest` convention for the other seven `NextBestStepTests` cases. |
| The candidates are a pure `NextBestStep.candidates(data, state, context)` over a `NextBestStepState` (stardrop statuses, shipped ids, caught fish, spouse, museum donations, `Fish.json`, `Festivals.json`); `NextBestStepFeed` (in `NextBestStep.kt`) reads that state per farm id. | Keeps the rule testable without Room; the feed is keyed on the farm id and the date/island come from every farm emission (DECISIONS A13). |
| `PerfectionSource` takes the feed as a constructor parameter (wired in `forCurrentFarm`) and exposes `nextBestStep: SharedFlow<NextBestStepSuggestion?>`. Its summary is now held with the farm id (`keyedSummary`; `summary` maps it), so the step never pairs one farm's summary with another farm's trackers during a farm switch. | The ticket's "PerfectionSource exposes the suggestion for the current farm"; the pairing guard avoids a one-frame wrong step on a switch. |
| Fish completion is read by `FishRow.id` in domain `fish`, not by name as iOS's `isFishCompleted(name:)`. | The Android Fish list and `PerfectionCounting.fishCaught` key that domain by id (ASV-008). |
| The "+x%" suffix is formatted with `Locale.ROOT`. | iOS `String(format:)` is locale-independent ("0.32", never "0,32"). |
| A fish target's item id is null when `FishRow.itemId` is blank. | iOS `GDFish.itemID` is optional; Android's row field is a non-null string. |
| No lock test. | `NextBestStep` and the source's new flow only read; no new writes. |

## Close-out

Files: `perfection/NextBestStep.kt` (new: `NextBestStep.suggest` / `gain` / `candidates`, the target, candidate, suggestion and state types, `NextBestStepFeed`), `perfection/PerfectionSource.kt` (`nextBestStep`, the feed parameter, `keyedSummary`), `perfection/PerfectionTrackers.kt` (the fish gate: `PerfectionDoableNow.isDoable(FishRow)`, `isIslandOnly`, per the ASV-317 amendment), `test/…/perfection/NextBestStepTest.kt` (13 tests: every `NextBestStepTests` case ASV-317 did not port, by name, the Clock-only case included; the fresh farm suggests "Befriend another villager (+0.32%)" through `PerfectionSource.nextBestStep`). Perfection suite: 70 tests, 0 failures. Validate command green locally (`BUILD SUCCESSFUL in 5m 42s`, then every check script ok).

Planned: Files: `…/perfection/NextBestStep.kt` (new), the suggestion hook in `…/perfection/PerfectionSource.kt`; `test/…/perfection/NextBestStepTest.kt`. About 350 lines.
