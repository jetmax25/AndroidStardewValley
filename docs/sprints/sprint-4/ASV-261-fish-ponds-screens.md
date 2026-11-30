# ASV-261: Build Fish Ponds: the root, the two lists and the pond page

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-240, ASV-242, ASV-243, ASV-258, ASV-259 (`ExtrasItemGroup.kt`) |

**Parity row:** `docs/parity/MATRIX.md` → Raccoon requests, books, fish ponds
**iOS reference (at `034ccf35`):** `Packages/ExtrasFeature/Sources/ExtrasFeature/ExtrasViews.swift:229-250` (root), 252-296 (lists, empty note), 298-376 (pond page, capacity card); `ExtrasFeature.swift:118-156`; `AppShellCoordinator.swift:264` (Farm → Planning "Fish Ponds"); tests `ExtrasScreenTests.swift` (ponds).

## Scope

- `app/src/main/java/com/pickledgames/stardewvalleyguide/ui/extras/FishPondsRootScreen.kt`: "My ponds" and "Fish" rows with their subtitles.
- `ui/extras/PondListScreen.kt`: `StardewTrackerList` with no plank and no boxes, for `fish` and `myPonds` (empty note card on My ponds); rows open `fishPonds/pond/{id}`.
- `ui/extras/FishPondScreen.kt`: title; "Add to my ponds" row, or the `StardewStepperCard` (ASV-243) named "Pond capacity" + open quest group or note + "Remove from my ponds"; "One pond per fish is tracked." card; gate groups; produce group (lines open items).
- `ui/extras/FishPondsRoutes.kt` (Farm tab): `fishPonds`, `fishPonds/list/{kind}`, `fishPonds/pond/{id}` render these.

## Out of scope

- More than one pond per species.

## Acceptance criteria

- [ ] `FishPondsScreenTest`: Farm → Fish Ponds root reads "My ponds · No ponds yet" and "Fish · 73 fish"; Fish → Goby → "Add to my ponds" shows "Capacity 3" and the population-3 quest; the capacity stop's increment action moves to 5; back to My ponds lists Goby with "Capacity 5 · …".
- [ ] Goldens `fish_ponds_root_light`, `fish_ponds_fish_list_{light,dark}`, `fish_pond_detail_light` (Goby at 3).
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Fish Ponds' routes in their own `FishPondsRoutes.kt` (Farm tab). | Lets this ticket run beside the Books/Raccoon screens, which own `ExtrasRoutes.kt`. |

## Close-out

(Implementer fills.)

Files: `…/ui/extras/{FishPondsRootScreen,PondListScreen,FishPondScreen}.kt` (new), `…/ui/extras/FishPondsRoutes.kt`; tests `app/src/test/…/ui/extras/{FishPondsScreenTest,FishPondsScreenshotTest}.kt`, goldens. About 450 lines.
