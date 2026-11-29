# ASV-140: Add monsters, festivals, machines, animals, crafting and buildings to search

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | data | ASV-139 |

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

- [ ] `WorldSearchProvidersTest`: each provider's entity count equals its table's row count (computed from the asset in the test; tool upgrades + renovations + buildings summed); every id has the right prefix and parses back; for one row per provider the subtitle equals the iOS helper's output (expected string written in the test with the iOS file:line it ports).
- [ ] With these providers added to the core index, "keg" finds the Keg machine before the Keg item (kind specificity) and "slime" finds a monster.
- [ ] Validate command green; CI green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out

(Implementer fills.)
