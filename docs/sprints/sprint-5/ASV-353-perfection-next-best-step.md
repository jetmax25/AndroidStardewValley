# ASV-353: Port the Perfection next best step

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-318 |

**Parity row:** `docs/parity/MATRIX.md` → Perfection calculator
**iOS reference (at `034ccf35`):** `Packages/PerfectionFeature/Sources/PerfectionFeature/NextBestStep.swift:47-72` (gain per unit = weight / total; all-or-nothing kinds gain their whole weight only when exactly one unit is left; Obelisks and Clock only when nothing else is left; nil-count categories dropped, 50-51; highest gain wins, ties to tracker order; "Label (+0.14%)" / "Label (N left for +W%)"); `PerfectionFeature.swift:204-252` (candidates: the first doable stardrop, shipping row or fish; walnuts only with Ginger Island; fixed labels such as "Befriend another villager"); tests `NextBestStepTests.swift` (20 cases; `suggest` is pure over a summary of injected counts, 11-18, 44-49).

## Scope

- `…/perfection/NextBestStep.kt`: `suggest(summary, candidates)`, pure over a summary of counts; the gain rules, candidate order and labels above; a suggestion names what it opens (item id, list, category kind). ASV-318's `PerfectionSource` exposes the suggestion for the current farm.

## Out of scope

- The gates themselves (ASV-317 ports the seven gate tests). The screen (ASV-320).

## Acceptance criteria

- [ ] `NextBestStepTest`: ports every `NextBestStepTests` case ASV-317 did not port, by name, the Clock-only case included (counts are injected, so no building writer is needed); a fresh farm suggests "Befriend another villager (+0.32%)" (`NextBestStepTests.swift:29-41`).
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| | |

## Close-out

(Implementer fills.) Files: `…/perfection/NextBestStep.kt` (new), the suggestion hook in `…/perfection/PerfectionSource.kt`; `test/…/perfection/NextBestStepTest.kt`. About 350 lines.
