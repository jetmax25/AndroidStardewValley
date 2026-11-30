# ASV-260: Build the Raccoon Requests checklist and the request page

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-257, ASV-259 (`ExtrasRoutes.kt`) |

**Parity row:** `docs/parity/MATRIX.md` → Raccoon requests, books, fish ponds
**iOS reference (at `034ccf35`):** `Packages/ExtrasFeature/Sources/ExtrasFeature/ExtrasViews.swift:147-225` (list, pinned stump and repeat cards, request page), 27-43 (item group); `ExtrasFeature.swift:96-116`; tests `ExtrasScreenTests.swift` (raccoon).

## Scope

- `app/src/main/java/com/pickledgames/stardewvalleyguide/ui/extras/RaccoonListScreen.kt`: `StardewTrackerList` with plank "Raccoon Requests", pinned fact cards (stump note while the quest is not done; the repeat line always); rows open `raccoon/{id}`.
- `ui/extras/RaccoonRequestScreen.kt`: title; Done box or the wait note; the note card; each slot as plank + rows (item rows open the item; text-only rows static); rewards group (ASV-259's `ExtrasItemGroup`).
- `ui/extras/ExtrasRoutes.kt`: `raccoon` and `raccoon/{id}` render these.

## Out of scope

- Fish ponds (ASV-261).

## Acceptance criteria

- [ ] `RaccoonScreenTest`: on a fresh farm the stump note shows and Relevant now leaves the empty state; after `quest/the-giant-stump` is ticked the note is gone and only Request 1 has a box; Request 1's page lists its "Crab pot catch" slot items, each opening its item.
- [ ] Goldens `raccoon_list_{light,dark}` (stump not done), `raccoon_request_light` (Request 1).
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out

(Implementer fills.)

Files: `…/ui/extras/{RaccoonListScreen,RaccoonRequestScreen}.kt` (new), `…/ui/extras/ExtrasRoutes.kt`; tests `app/src/test/…/ui/extras/{RaccoonScreenTest,RaccoonScreenshotTest}.kt`, goldens. About 350 lines.
