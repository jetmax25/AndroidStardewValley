# ASV-256: Read the books, raccoon request and fish pond tables, and store their progress

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | data | — |

**Parity row:** `docs/parity/MATRIX.md` → Raccoon requests, books, fish ponds
**iOS reference (at `034ccf35`):** `Packages/ExtrasFeature/Sources/ExtrasFeature/ExtrasProgress.swift:5-55`; `ExtrasRows.swift:9-30` (`ExtrasText`); `Packages/GuideData/Sources/GuideData/GDExtras.swift` (`GDBook` 7, `GDRaccoonRequest` 88, `GDFishPond` 169-242, `gate(atCapacity:)` 239); `PipelineRows.swift:2032-2178` (`BookRow`, `RaccoonRequestRow`, `FishPondRow` `dto`); `PipelineGuideDataLoader.swift:650-652` (Bookseller visits by season), 698-704 (books, requests by `inGameOrder`; ponds by `inGameOrder`).

## Scope

Under `app/src/main/java/com/pickledgames/stardewvalleyguide/extras/`:

- `ExtrasRows.kt`: `BookRow` (`id`, `itemId`, `name`, `kind` power/skill, `effect`, `inGameOrder`, `sources` [{kind, text, …}]), `RaccoonRequestRow` (`id`, `kind` request/repeat, `number`, `questId`, `note`, `slots` [{label, choose, quantity, options [{baseItemIds, label, quantity, seasons}]}], `rewards` [{itemIds, label, quantity}], `inGameOrder`), `FishPondRow` (`id`, `fishItemId`, `name`, `legendary`, `initialCapacity`, `maxCapacity`, `gates` [{population, options [{itemId, minQuantity, maxQuantity}]}], `produce` [{itemId, minPopulation, minQuantity, maxQuantity, fallback}], `inGameOrder`), loaded with `typedTable` in iOS order, dropping rows iOS `dto` rejects. Bookseller visits reuse the existing `BooksellerVisitRow` (`guidedata/CalendarRows.kt`), ordered spring→winter.
- `ExtrasProgress.kt`: domains `BOOK_READ = "bookRead"` (completion per `Books.json` id, never an item id; per-player), `RACCOON_REQUEST = "raccoonRequest"` (completion per `"1"`…`"5"`; shared), `FISH_POND = "fishPond"` (int = capacity per `FishPonds.json` id; null = no pond; shared); `toggleRead`, `toggleRequest`, `capacity`, `setCapacity`.
- `ExtrasStrings.kt`: seasons, "a, b and c" joining, quantity ("Coral ×3", "Sea Urchin ×1–2", none for one).

## Out of scope

- Models (ASV-257, 258) and screens.

## Acceptance criteria

- [ ] `ExtrasRowsTest` (against the bundled JSON): 26 books (19 power, 7 skill); 6 raccoon rows (requests `1`…`5`, request 1's `questId` `the-giant-stump`, one `repeat`); 73 ponds, 10 legendary; Goby `initialCapacity` 3, `maxCapacity` 10, gates 3/5/7; 4 Bookseller rows in season order.
- [ ] `ExtrasProgressTest`: `toggleRead("price-catalogue")` writes `bookRead/price-catalogue`; `setCapacity("goby", 5)` writes intValue 5, `null` clears it and no completion is ever written for `fishPond`; `ProgressScope.of` is per-player for `bookRead`, shared for `raccoonRequest` and `fishPond`.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Reuse `BooksellerVisitRow` from `CalendarRows.kt` (read only). | iOS has one Bookseller table (R27); S2-122 already typed it. |

## Close-out

(Implementer fills.)

Files: `…/extras/{ExtrasRows,ExtrasProgress,ExtrasStrings}.kt` (new); tests `app/src/test/…/extras/{ExtrasRowsTest,ExtrasProgressTest}.kt`. About 400 lines.
