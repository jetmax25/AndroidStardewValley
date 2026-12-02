# ASV-260: Build the Raccoon Requests checklist and the request page

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | ASV-257, ASV-259 (`ExtrasRoutes.kt`) |

**Parity row:** `docs/parity/MATRIX.md` → Raccoon requests, books, fish ponds
**iOS reference (at `034ccf35`):** `Packages/ExtrasFeature/Sources/ExtrasFeature/ExtrasViews.swift:147-225` (list, pinned stump and repeat cards, request page), 27-43 (item group); `ExtrasFeature.swift:96-116`; tests `ExtrasScreenTests.swift` (raccoon).

## Scope

- `app/src/main/java/com/pickledgames/stardewvalleyguide/ui/extras/RaccoonListScreen.kt`: `StardewTrackerList` with plank "Raccoon Requests", pinned fact cards (stump note while the quest is not done; the repeat line always); rows open `raccoon/{id}`.
- `ui/extras/RaccoonRequestScreen.kt`: title; Done box or the wait note; the note card; each slot as plank + rows (item rows open the item; text-only rows static); rewards group (ASV-259's `ExtrasItemGroup`).
- `ui/extras/ExtrasRoutes.kt`: `raccoon` and `raccoon/{id}` render these.

## Out of scope

- Fish ponds (ASV-261).

## Acceptance criteria

- [x] `RaccoonScreenTest`: on a fresh farm the stump note shows and Relevant now leaves the empty state; after `quest/the-giant-stump` is ticked the note is gone and only Request 1 has a box; Request 1's page lists its "Crab pot catch" slot items, each opening its item.
- [x] Goldens `raccoon_list_{light,dark}` (stump not done), `raccoon_request_light` (Request 1).
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| The Raccoon list and `raccoon/{id}` share a nested graph `tab/Checklists/raccoonGroup`, whose entry holds one `RaccoonSourceHolder` (`rememberRaccoonSource`, the remembered-holder pattern of `rememberBooksSource` / `rememberQuestsSource`). Models are scoped to their page. | `RaccoonSource` documents one source per screen group (one write lock, one progress instance). The request page exists only on the Checklists tab, so it sits inside the graph, unlike the book page. |
| The group route is `raccoonGroup`, not `raccoon/group`. | The pattern `raccoon/{id}` would also match `raccoon/group`. |
| Done on the request page writes in place with `launchEdit` and stays on the page. | iOS `RaccoonRequestDetailViewModel.toggle()` only reloads; no pop (`ExtrasViewModels.swift:318-322`). |
| The request golden has The Giant Stump done, so the Done box shows; the list goldens have it not done. | The ticket names Request 1's page only; the box is the page's main control. |
| The screens draw no sprites. | iOS `ExtrasItemGroupView` and the tracker rows draw none, so the "no `spriteKey`" and `FilterQuality.None` rules do not apply here. |

## Close-out

- `RaccoonListScreen`: bar "Raccoon Requests" + farm line; `StardewTrackerList` over `RaccoonListModel` (plank "Raccoon Requests, n of 5", stump note + repeat cards as the pinned header, rows open `raccoon/{id}`, boxes via `launchEdit`). Search text in `rememberSaveable`.
- `RaccoonRequestScreen`: bar and page title; Done box or the wait note; note card; one `ExtrasItemGroupView` per slot and the rewards group (item lines open the item; text-only lines static).
- `ExtrasRoutes.kt`: the Coming soon placeholders replaced; `raccoonGroup` nested graph; `RaccoonSourceHolder` + `rememberRaccoonSource`.
- Tests: `RaccoonScreenTest` (7: the three criteria, Done in place then the list's "1 of 5" after Back, the wait note on Request 3, one shared holder, and `aPageRedrawn_afterItsGroupEntryIsDestroyed_neverReadsThatEntryAgain`); `RaccoonScreenshotTest` (3 goldens).

Files: `…/ui/extras/{RaccoonListScreen,RaccoonRequestScreen}.kt` (new), `…/ui/extras/ExtrasRoutes.kt`; tests `app/src/test/…/ui/extras/{RaccoonScreenTest,RaccoonScreenshotTest}.kt`, goldens. About 350 lines.
