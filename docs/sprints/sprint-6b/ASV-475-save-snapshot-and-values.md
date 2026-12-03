# ASV-475: Type a save's snapshot and port its value rules: item ids, hearts, statuses, bundle definitions

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-474 (`SaveHeader.kt`'s types, which the snapshot embeds) |

**Parity row:** `docs/parity/MATRIX.md` → Save import (file picker)
**iOS reference (at `034ccf35`):** `Packages/SaveImport/Sources/SaveImport/SaveSnapshot.swift:7-125` (`SaveSnapshot`: the header, the host's per-player sections, the world sections, `warnings`, `unmappedKeys`; the farmhand types `SaveFarmhand` about 95 and `SaveSkippedFarmhand.Reason` about 110-119); `SaveProgressValues.swift` (`SaveItemID.normalise` 4-23 → `(O)<id>`, `SaveFriendshipStatus` 26-44, `SaveFriendship.hearts(points:)` 59-62 = points / 250 floored and clamped 0–14, `SaveBundleSlot` 65, `SaveBundleDefinition` 80-130 with `isComplete(flags:)` 124); tests `Packages/SaveImport/Tests/SaveImportTests/SaveProgressRulesTests.swift` (the five cases that call these types directly: 40-52, 70-75, 77-84, 86-112, 114-120).

## Scope

Under `…/saveimport/`:

- `SaveSnapshot.kt`: `SaveSnapshot` (the header from ASV-474; the host's per-player sections: fish caught, recipes cooked, crafting recipes, basic shipped, secret notes seen, friendship data, monsters killed, mail received, mastery experience (nullable: nil on a 1.5 save), achievements; the world sections read once: bundle data, bundle flags, museum pieces, golden walnuts found, collected nut tracker; `warnings`; `unmappedKeys` as `field:raw`), plus the farmhand types `SaveFarmhand` and `SaveSkippedFarmhand` with the four reasons (`blankCabin`, `noUniqueMultiplayerID`, `duplicateID`, `overLimit`), filled by ASV-482. Plain data, no reading.
- `SaveProgressValues.kt`: `SaveItemId.normalise` (bare ids and word ids qualify to `(O)`; qualified ids kept; `Moss Soup`, `-5`, `-1`, `""`, `()` are nil), `SaveFriendshipStatus` (an unknown status kept as written, `Other(raw)`), `SaveFriendship.hearts(points)`, `SaveBundleSlot`, `SaveBundleDefinition(key, value)` (slots as whole id / quantity / quality triples, the required count; nil on a key without an index, not whole triples, an unreadable id), `isComplete(flags)`.

## Out of scope

- Reading a save into the snapshot (ASV-488, the collector), the fixture tests (ASV-489), farmhands (ASV-482). Comparing with the farm (ASV-476).

**Files:** new `…/saveimport/{SaveSnapshot,SaveProgressValues}.kt`; new `test/…/saveimport/SaveProgressValuesTest.kt`. About 350 lines.

## Acceptance criteria

- [ ] `SaveProgressValuesTest` ports the five `SaveProgressRulesTests` cases that test these types directly, by name: `testBareIdsQualifyAndQualifiedIdsAreKept`, `testHeartsAreQuarterThousandPointsFlooredAndClamped`, `testAnUnknownStatusIsKeptAsWritten`, `testABundleDefinitionParsesSlotsAndRequiredCount`, `testFourSlotsRequiredThreeCompleteWithThreeFlagsNotTwo` (the other seven, which read a save, are ASV-488's).
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| (Planning) The snapshot types and value rules are split from the collector (ASV-488) and the fixture tests (ASV-489); the farmhand types live in `SaveSnapshot.kt` here so ASV-482 edits only the collector. | Plan review of #204 (round 2, finding 3): the snapshot ticket still ported about 1,050 iOS lines. This ticket ports about 330 (127 + 128 + about 75 of tests). |

## Close-out

(Implementer fills.)
