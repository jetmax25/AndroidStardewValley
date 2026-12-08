# ASV-475: Type a save's snapshot and port its value rules: item ids, hearts, statuses, bundle definitions

| Status | Layer | Depends on |
|--------|-------|------------|
| review | logic | ASV-474 (`SaveHeader.kt`'s types, which the snapshot embeds) |

**Parity row:** `docs/parity/MATRIX.md` → Save import (file picker)
**iOS reference (at `034ccf35`):** `Packages/SaveImport/Sources/SaveImport/SaveSnapshot.swift:7-125` (`SaveSnapshot`: the header, the host's per-player sections, the world sections, `warnings`, `unmappedKeys`; the farmhand types `SaveFarmhand` about 95 and `SaveSkippedFarmhand.Reason` about 110-119); `SaveProgressValues.swift` (`SaveItemID.normalise` 4-23 → `(O)<id>`, `SaveFriendshipStatus` 25-42, `SaveFriendship.hearts(points:)` 59-62 = points / 250 floored and clamped 0–14, `SaveBundleSlot` 65, `SaveBundleDefinition` 78-127 with `isComplete(flags:)` 124); tests `Packages/SaveImport/Tests/SaveImportTests/SaveProgressRulesTests.swift` (the five cases that call these types directly: 40-52, 70-75, 77-84, 86-112, 114-120).

## Scope

Under `…/saveimport/`:

- `SaveSnapshot.kt`: `SaveSnapshot` (the header from ASV-474; the host's per-player sections: fish caught, recipes cooked, crafting recipes, basic shipped, secret notes seen, friendship data, monsters killed, mail received, mastery experience (nullable: nil on a 1.5 save), achievements; the world sections read once: bundle data, bundle flags, museum pieces, golden walnuts found, collected nut tracker; `warnings`; `unmappedKeys` as `field:raw`), plus the farmhand types `SaveFarmhand` and `SaveSkippedFarmhand` with the four reasons (`blankCabin`, `noUniqueMultiplayerID`, `duplicateID`, `overLimit`), filled by ASV-482. Plain data, no reading.
- `SaveProgressValues.kt`: `SaveItemId.normalise` (bare ids and word ids qualify to `(O)`; qualified ids kept; `Moss Soup`, `-5`, `-1`, `""`, `()` are nil), `SaveFriendshipStatus` (an unknown status kept as written, `Other(raw)`), `SaveFriendship.hearts(points)`, `SaveBundleSlot`, `SaveBundleDefinition(key, value)` (slots as whole id / quantity / quality triples, the required count; nil on a key without an index, not whole triples, an unreadable id), `isComplete(flags)`.

## Out of scope

- Reading a save into the snapshot (ASV-488, the collector), the fixture tests (ASV-489), farmhands (ASV-482). Comparing with the farm (ASV-476).

**Files:** new `…/saveimport/{SaveSnapshot,SaveProgressValues}.kt`; new `test/…/saveimport/SaveProgressValuesTest.kt`. About 350 lines.

## Acceptance criteria

- [x] `SaveProgressValuesTest` ports the five `SaveProgressRulesTests` cases that test these types directly, by name: `testBareIdsQualifyAndQualifiedIdsAreKept`, `testHeartsAreQuarterThousandPointsFlooredAndClamped`, `testAnUnknownStatusIsKeptAsWritten`, `testABundleDefinitionParsesSlotsAndRequiredCount`, `testFourSlotsRequiredThreeCompleteWithThreeFlagsNotTwo` (the other seven, which read a save, are ASV-488's). Evidence: `TEST-…SaveProgressValuesTest.xml` 10 tests, 0 failures (the five by name plus five Android-only edges).
- [x] Validate command green. Evidence: `./gradlew testDebugUnitTest --tests '*.saveimport.*' lintDebug` BUILD SUCCESSFUL locally; full validate on CI.

## Decisions taken by agents

| Decision | Why |
|---|---|
| (Planning) The snapshot types and value rules are split from the collector (ASV-488) and the fixture tests (ASV-489); the farmhand types live in `SaveSnapshot.kt` here so ASV-482 edits only the collector. | Plan review of #204 (round 2, finding 3): the snapshot ticket still ported about 1,050 iOS lines. This ticket ports about 330 (127 + 128 + about 75 of tests). |
| `SaveBundleDefinition(key, value)` is `SaveBundleDefinition.parse(key, value)`, and `SaveFriendshipStatus(raw:)` is `SaveFriendshipStatus.fromRaw(raw)`. | A data class's constructor cannot return null; `fromRaw` matches ASV-474's `SaveSeason.fromRaw`. |
| `SaveSnapshot` is an immutable data class whose fields all default to empty (`SaveSnapshot(header)` is iOS `init(header:)`); the collector builds it with named arguments or `copy`. | iOS mutates a `var` struct; Kotlin data with `val` is the project's style and keeps structural equality. |
| `farmhandLimit` lives on `SaveSnapshot` as `FARMHAND_LIMIT = 64`; iOS keeps the value on `SaveProgressCollector` and forwards. ASV-482 reads (or aliases) this one. | The collector does not exist yet (ASV-488); one source for the bound. |
| The skip reasons are `SaveSkippedFarmhand.Reason.{BLANK_CABIN, NO_UNIQUE_MULTIPLAYER_ID, DUPLICATE_ID, OVER_LIMIT}`. | Kotlin enum naming, as `SaveSeason` / `SaveFarmType`. |
| The ticket's "mail received" section is iOS's `isJojaMember` (the only fact iOS keeps from `mailReceived`); "recipes cooked" is `cookingKnown` plus `cooked`. Field names and types follow `SaveSnapshot.swift`, including its `completedBundles` (`SaveSnapshot.swift:84`). | Parity with the pinned iOS file. |
| Counts, points, quantities, qualities and bundle indexes are `Int`; a number past `Int` is unreadable on Android where iOS's 64-bit `Int` reads it. `SaveItemId.normalise` reads numbers as `Long`, as Swift does. | No in-game count, quantity or index reaches 2^31; money (`Long`) is in the header. |
| The item list is split on spaces with empty words dropped (`doubledSpacesInTheItemListAreIgnored`). | Swift's `split(separator:)` omits empty subsequences; Kotlin's `split` keeps them. |
| Five Android-only cases follow the five iOS cases in `SaveProgressValuesTest`. | Edges the iOS cases leave implicit (short values, bracket ids, `completedBundles`); `normalise`'s `Long` read is pinned by `testBareIdsQualifyAndQualifiedIdsAreKept`'s two Android-only asserts (`-3000000000` is null, which fails with `toIntOrNull`; `-99999999999999999999`, past `Long`, qualifies as Swift's `Int(text) ?? 0`, and passes with either). |

## Close-out

Done. New files:

- `…/saveimport/SaveSnapshot.kt`: `SaveSnapshot` (header, host and world sections, `warnings`, `unmappedKeys`, `farmhands`, `skippedFarmhands`, `completedBundles`, `FARMHAND_LIMIT`), `SaveFarmhand`, `SaveSkippedFarmhand` with its four reasons.
- `…/saveimport/SaveProgressValues.kt`: `SaveItemId.normalise`, `SaveFriendshipStatus` (`Other(raw)`), `SaveFriendship.hearts`, `SaveBundleSlot`, `SaveBundleDefinition.parse` and `isComplete`.
- `test/…/saveimport/SaveProgressValuesTest.kt`: the five iOS cases by name plus five Android-only edges, 10/10 green.
