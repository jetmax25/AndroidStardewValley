# ASV-140: Add monsters, festivals, machines, animals, crafting and buildings to search

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | data | ASV-139 |

**Parity row:** `docs/parity/MATRIX.md` → Global search
**iOS reference (at `034ccf35`):** `Packages/MonstersFeature/Sources/MonstersFeature/MonsterSearchProvider.swift` (30 lines) and the `MonsterText.areas` it calls; `Packages/CalendarFeature/Sources/CalendarFeature/FestivalSearchProvider.swift` (30); `Packages/ArtisanFeature/Sources/ArtisanFeature/MachineSearchProvider.swift` (30); `Packages/AnimalsFeature/Sources/AnimalsFeature/AnimalSearchProvider.swift` (35); `Packages/CraftingFeature/Sources/CraftingFeature/CraftingSearchProvider.swift` (30); `Packages/BuildingsFeature/Sources/BuildingsFeature/BuildingsSearchProvider.swift` (40); registration `AppShellCoordinator.swift:2089-2102`.

## Scope

- `search/providers/{Monster,Festival,Machine,Animal,Crafting,Buildings}SearchProvider.kt`: one provider each, ids, titles, subtitles and keywords exactly as iOS (port each subtitle helper the provider calls, in the provider file), item id null as iOS; each with a `xxxId(fromEntityId)` parser.
- Minimal row types for `Monsters`, `Machines`, `Animals`, `AnimalBuildings`, `Buildings`, `ToolUpgrades`, `Renovations` (only the fields these providers read) in `search/providers/WorldSearchRows.kt`, loaded with `typedTable`. Crafting uses the typed `CraftingRecipes`, festivals the typed `Festivals`.
- `search/providers/SearchProviders.kt` is **not** created here (ASV-143 gathers).

Files: `app/src/main/java/com/pickledgames/stardewvalleyguide/search/providers/{MonsterSearchProvider,FestivalSearchProvider,MachineSearchProvider,AnimalSearchProvider,CraftingSearchProvider,BuildingsSearchProvider,WorldSearchRows}.kt`, test `app/src/test/.../search/providers/WorldSearchProvidersTest.kt`.

## Out of scope

- The screens these kinds open (S5 Monsters, S6 Machines/Animals/Buildings, S4 Crafting, S7 Calendar): ASV-143 opens Coming soon for them.

## Acceptance criteria

- [x] `WorldSearchProvidersTest`: each provider's entity count equals its table's row count (computed from the asset in the test; tool upgrades + renovations + buildings summed); every id has the right prefix and parses back; for one row per provider the subtitle equals the iOS helper's output (expected string written in the test with the iOS file:line it ports).
- [x] With these providers added to the core index, "keg" finds the Keg machine before the Keg item (kind specificity) and "slime" finds a monster.
- [x] Validate command green; CI green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Each row type also carries the fields the iOS loader drops or orders a row by (enum values such as a monster's drop condition, an animal product's tool, a tool upgrade's level; `inGameOrder`; an animal building's housing and capacity), and `WorldSearchRows.kt` ports those drop and order rules (`PipelineRows.swift` `dto`, `PipelineGuideDataLoader.swift:607-689`). | The iOS providers receive the loader's lists, not raw rows, so the entity set and order equal iOS only with those rules. Today no row drops. |
| Providers take `GuideData` and read on `searchEntities()`, with a pure `entities(...)` in the companion, as `CoreSearchEntities` does. | iOS passes closures that read only when search reads; the same laziness, and testable without assets. |
| Subtitle words are English only (no string resources). | The index is English, as in ASV-139 (`CoreSearchEntities.museumLabel`); translation of search subtitles is S9's language work. |
| `machineId` returns the item id as a `String`. | Android has no `GDItemID` type; item ids are strings everywhere else. |

## Close-out

- 6 providers + `WorldSearchRows.kt` under `app/src/main/java/com/pickledgames/stardewvalleyguide/search/providers/`; test `WorldSearchProvidersTest` (6 tests, all pass).
- Entity output diffed against an independent Python port of the six iOS providers over the same JSON: 315 entities (52 monsters, 11 festivals, 30 machines, 14 animals, 150 crafting, 26 + 23 + 9 upgrades), identical ids, kinds, titles, subtitles, keywords and item ids, in the same order.
- "keg": the Keg machine ranks before the Keg item; "slime": Green Slime (monster) is found.
- Validate command: `BUILD SUCCESSFUL`; `Reference data ok.`; `missing 0`; `guidedata check ok: 79 files match MANIFEST.json`; `v4 id map and seed databases up to date`.
