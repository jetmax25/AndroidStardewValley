# ASV-261: Build Fish Ponds: the root, the two lists and the pond page

| Status | Layer | Depends on |
|--------|-------|------------|
| done | ui | ASV-240, ASV-242, ASV-243, ASV-258, ASV-259 (`ExtrasItemGroup.kt`) |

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

- [x] `FishPondsScreenTest`: Farm → Fish Ponds root reads "My ponds · No ponds yet" and "Fish · 73 fish"; Fish → Goby → "Add to my ponds" shows "Capacity 3" and the population-3 quest; the capacity stop's increment action moves to 5; back to My ponds lists Goby with "Capacity 5 · …".
- [x] Goldens `fish_ponds_root_light`, `fish_ponds_fish_list_{light,dark}`, `fish_pond_detail_light` (Goby at 3).
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Fish Ponds' routes in their own `FishPondsRoutes.kt` (Farm tab). | Lets this ticket run beside the Books/Raccoon screens, which own `ExtrasRoutes.kt`. |
| One `FishPondSource` per tab's Fish Ponds group: the three routes sit in a nested graph `<tab>/fishPondsGroup` whose entry holds `FishPondSourceHolder` (`rememberFishPondSource`, the holder itself remembered once per screen, as `rememberBooksSource` / `rememberRaccoonSource`). Page models are scoped to their page. | One lock and one progress instance for the root, both lists and every pond page; `fishPondsGroup` is a sibling of `fishPonds`, so no `fishPonds/list/{kind}` or `fishPonds/pond/{id}` pattern can match it. |
| List `{kind}`s are `myPonds` and `fish` (`FishPondsRoutes.MY_PONDS_KIND` / `FISH_KIND`); any other kind, or an unknown pond id, shows the bar "Fish Ponds" alone. | iOS's factory returns no page for an unknown id; a route string needs a stable name. |
| Add, a capacity step and Remove stay on the pond page (no `rememberToggleThenGoBack`); each write runs through `launchEdit`. | iOS `FishPondDetailContent` calls `addPond()` / `step(up:)` / `removePond()` and reloads in place (`ExtrasViews.swift:314-342`): no pop. |
| The capacity card's ends come from `FishPondDetailModel.capacities` (the snapped capacity's index): − off at the first, + off at the last. | Steps only through the fish's allowed capacities, as the model's `step(up)`. |
| Folded ASV-258's pond-only `FishPondLine` / `FishPondLineGroup` into ASV-257's `ExtrasItemLine` / `ExtrasItemGroup` (files outside Scope: `extras/FishPondModels.kt`, the KDoc of `extras/RaccoonModels.kt`). | Small (two data classes of the same shape, no other caller); lets the pond page use ASV-259's `ExtrasItemGroupView` directly, as the binding note preferred. |
| Added the scope KDoc on `FishPondSource` and two model tests in `extras/FishPondModelsTest.kt` (file outside Scope): `twoConcurrentStepsUpOnOneSourceMoveThreeToSeven` (fails without the write lock: checked by removing it, both it and `aDoubleTapActsOnAFreshRead` fail) and `aWriteAfterAFarmSwitchLandsOnTheNewFarm`. Without the lock, the steps test loses a step (5, not 7), and the double-tap test's two concurrent adds both insert the same progress row (UNIQUE `SQLiteConstraintException`); re-checked by the ASV-337 review, #181. | Asked by the ASV-258 review for this ticket. |

## Close-out

- Screens: `ui/extras/FishPondsRootScreen.kt` (root rows), `ui/extras/PondListScreen.kt` (Fish / My ponds on `StardewTrackerList`, no plank, no boxes, empty "My ponds" card), `ui/extras/FishPondScreen.kt` (title; Add row or capacity card + open quest or note + Remove; one-pond card; quest groups; produce), wired in `ui/extras/FishPondsRoutes.kt` on every tab.
- `FishPondsScreenTest` (6 tests): the criteria walk from the Farm hub (root "My ponds, No ponds yet" / "Fish, 73 fish"; Fish → Goby → Add → capacity value 3, the population-3 quest open; the card's "Increase" action → 5; back to My ponds → "Goby, Capacity 5 · …"), the empty My ponds card, the − end and Remove staying on the page, one holder shared by the group, `aPageRedrawn_afterItsGroupEntryIsDestroyed_neverReadsThatEntryAgain`, unknown kind / pond.
- Goldens: `fish_ponds_root_light`, `fish_ponds_fish_list_light`, `fish_ponds_fish_list_dark`, `fish_pond_detail_light` (Goby at 3) in `app/src/test/screenshots/`.
- Validate command: see the PR body for the result lines.

Files: `…/ui/extras/{FishPondsRootScreen,PondListScreen,FishPondScreen}.kt` (new), `…/ui/extras/FishPondsRoutes.kt`; tests `app/src/test/…/ui/extras/{FishPondsScreenTest,FishPondsScreenshotTest}.kt`, goldens. About 450 lines.
