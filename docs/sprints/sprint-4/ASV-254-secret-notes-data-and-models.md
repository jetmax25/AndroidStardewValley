# ASV-254: Store found and solved notes, count Lost Books from the Museum, and port the notes models

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | ASV-241 |

**Parity row:** `docs/parity/MATRIX.md` → Secret notes + lost books
**iOS reference (at `034ccf35`):** `Packages/SecretNotesFeature/Sources/SecretNotesFeature/SecretNotesProgress.swift:4-46`; `SecretNotesRows.swift:7-60` (relevance 42-45, rows 48-54); `SecretNotesText.swift:4-13`; `SecretNotesFeature.swift:15-23` (`SecretNotesLostBooks`); `SecretNotesViewModels.swift:24-122` (list: id 26, `spoilers.showAll` 29-30, planks 32-41, `reload` 72-77, "Solutions" section 112-121), 133-232 (detail and spoiler guard 199-208); `AppShellCoordinator.swift:863-866` (Lost Books = the Museum's lost-book records); tests `SecretNotesListViewModelTests.swift`, `SecretNoteDetailViewModelTests.swift`.

## Scope

Under `app/src/main/java/com/pickledgames/stardewvalleyguide/secretnotes/`:

- `SecretNotesData.kt`: full `SecretNoteRow` (`id` `note-<n>`, `number`, `hint`, `solution`, `requiresGingerIsland`, `rewardItemIds`, `villagerIds`) by number (same order as `secretNoteSearchRows()`; title reuses `SecretNoteSearchRow.title`'s "Secret Note #N" rule).
- `SecretNotesProgress.kt`: domains `SECRET_NOTE = "secretNote"`, `SECRET_NOTE_SOLVED = "secretNoteSolved"` (completion per note id, per-player); solved reads found **and** solved; "Solved" toggles only while found; un-finding writes nothing else.
- `LostBooks.kt`: the Lost Books count **from the existing `museum` domain** (ASV-008: entity id = `Museum.json` row id; Lost Books = rows with `kind == "lostBook"`, ids `lostbook:<n>`): found = completed ids among them, total = their count. Read only; no new domain, no write.
- `SecretNotesListModel.kt`: list id `secretNotes`, "Search notes", plank "Found"; row subtitle = hint, badge "Solved"; Relevant now only for Ginger Island notes (none in the bundled table, so no section); extra `spoilers.showAll` = `on` (absent = off) as section `Solutions` ("Hide solutions" default / "Show solutions"), a display choice only; Lost Books plank "Lost Books" + Museum row words.
- `SecretNoteDetailModel.kt`: hint; solution, rewards and villager names ("Abigail", "Haley and Emily", "Sam, Sebastian and Penny") visible only while Show solutions is on, the note is solved, or `reveal()` was called on this model (never stored); Found / Solved boxes.

## Out of scope

- Screens (ASV-255). The Museum's own ticking (part A). Save import (S6).

## Acceptance criteria

- [x] `SecretNotesModelsTest` (against `SecretNotes.json`, `Museum.json`): 27 rows by number; plank "Found, 0 of 27"; no "Relevant now" section (no note needs Ginger Island); Lost Books "0 of 21", and after `museum/lostbook:1` is completed (as the Museum ticks it) "1 of 21" with no `tracker_progress` row written by this feature; "Show solutions" saves extras `{"spoilers.showAll":"on"}` under `secretNotes` and writes no tracker row.
- [x] `SecretNoteDetailModelTest`: note-1's solution is null until `reveal()`, a new model for note-1 hides it again; solving (found + solved) shows it; un-finding keeps the `secretNoteSolved` row but reads unsolved; every iOS detail/list test case ported (cite names).
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Lost Books are counted from `museum` (ASV-008), never a second domain. | iOS counts the Museum's own records (`AppShellCoordinator.swift:863-866`); one source of truth. |
| A full note row separate from `SecretNoteSearchRow`. | ASV-141 keeps the solution out of search on purpose. |
| The list's tracker row is `SecretNoteListRow` (iOS calls it `SecretNoteRow`). | The ticket gives the name `SecretNoteRow` to the full data row; Kotlin cannot have both in one package. |
| `SecretNotesSource` (table, current farm's progress, context, Lost Books; one write lock) and `SecretNotesCatalog` live in `SecretNotesListModel.kt`; `SecretNotesText.list` is `SecretNoteDetailModel.villagerList`. | Same shape as ASV-250's `QuestsSource`, kept inside the ticket's five files. |
| `LostBooks` reuses `MuseumModel.snapshot` + `MuseumCategory.LOST_BOOK` (no own domain constant, no own key parsing). | One source of truth for the Museum's persisted keys (ASV-205). |
| Writes: `toggleSolved` re-reads `secretNote` before writing (nothing unless found); both boxes run under the source's lock and bump a re-read after the write. | Double-tap safety, as ASV-250's `QuestsSource`. |
| Un-finding a note leaves no `secretNote` row (the store drops a row with no slot left) and keeps the `secretNoteSolved` row. | `FarmStore` behaviour; the ticket asks only that the solved row stay. |
| The detail follows "Show solutions" live (`ListDisplayOptionsStore.observe`) as well as on `reload()`. | iOS re-reads it on every appearance; a live read gives the same result without a screen hook. |
| iOS check-off hook assertions are ported as assertions on the stored tracker rows. | Android has no check-off hook for this feature yet. |

## Close-out

- Five files under `app/src/main/java/com/pickledgames/stardewvalleyguide/secretnotes/`; tests `SecretNotesModelsTest` (16) and `SecretNoteDetailModelTest` (8), both green.
- iOS cases ported, by name: list `testTheListIDPlaceholderAndExtraAreFixed`, `testRowsAreInNoteOrderWithTheirHintAndNeverTheirSolution`, `testTheBoxIsTheFoundFlagAndSolvedReadsAsABadge`, `testOnlyAGingerIslandNoteWaitsForTheIsland`, `testFarmAIsNotShownOnFarmB`, `testShowSolutionsIsADeviceWideExtraAndNeverAStoreWrite`, `testTheLostBooksPlankIsTheInjectedCountAndTheMuseumRowOpensTheMuseum`, `testTheFactoryPushesANotesPage` (model level), `testTheSearchProviderListsEveryNoteAndNeverItsSolution`, `testTheBundledTableMakesEveryRowAndNamesEveryReward`; detail `testTheSolutionIsHiddenUntilRevealAndHiddenAgainOnTheNextVisit`, `testShowSolutionsShowsItWithoutReveal`, `testASolvedNoteShowsItsSolutionAndSolvedWaitsForFound`, `testRevealAndTheSpoilerSwitchFireNoCheckOff`, `testARewardOpensItsItemAndTheVillagersReadAsNames`.
- `ProgressScope` already classified `secretNote` / `secretNoteSolved` as per-player: no edit outside the Files line.

Files: `…/secretnotes/{SecretNotesData,SecretNotesProgress,LostBooks,SecretNotesListModel,SecretNoteDetailModel}.kt` (new); tests `app/src/test/…/secretnotes/{SecretNotesModelsTest,SecretNoteDetailModelTest}.kt`. About 550 lines.
