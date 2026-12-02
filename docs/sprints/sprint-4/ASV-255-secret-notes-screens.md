# ASV-255: Build the Secret Notes checklist and the note page

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | ASV-240, ASV-242, ASV-243, ASV-254 |

**Parity row:** `docs/parity/MATRIX.md` → Secret notes + lost books
**iOS reference (at `034ccf35`):** `Packages/SecretNotesFeature/Sources/SecretNotesFeature/SecretNotesViews.swift:34-71` (list, Lost Books header), 89-146 (note page); `SecretNotesFeature.swift:118-170`; `AppShellCoordinator.swift:867-870` (Museum row pushes the Museum on the same stack), 2198-2203 (search: unknown id → the list); tests `SecretNotesScreenTests.swift`.

## Scope

- `app/src/main/java/com/pickledgames/stardewvalleyguide/ui/secretnotes/SecretNotesListScreen.kt`: `StardewTrackerList` with plank "Found", pinned header = `StardewPlank(Progress("Lost Books", …))` and the "Museum" row (subtitle "Lost Books are ticked in the Museum", pushes part A's Museum list route (`MuseumRoutes`, ASV-200; ASV-215 renders it)); rows open `secretNote/{id}`; filter sheet carries "Solutions".
- `ui/secretnotes/SecretNoteDetailScreen.kt`: title; Found box, Solved box once found; plank "Hint" + fact card; plank "Solution" + fact card or a "Reveal solution" `StardewButton`; plank "Rewards" + item rows (open the item); plank "Villagers" + fact card.
- `ui/secretnotes/SecretNotesRoutes.kt`: `secretNotes` and `secretNote/{id}` render these; an unknown id shows the list.

## Out of scope

- The Museum screen (part A ASV-215); until it lands the route shows ASV-200's Coming soon "Museum".

## Acceptance criteria

- [x] `SecretNotesScreenTest`: header reads "Lost Books, 0 of 21" then the Museum row; ticking Secret Note #1's box writes `secretNote/note-1`; its page shows "Reveal solution" and no solution text; tapping it shows the solution; back and reopen hides it again; with "Show solutions" on in the sheet the solution shows at once.
- [x] Goldens `secret_notes_list_{light,dark}`, `secret_note_detail_hidden_light`, `secret_note_detail_revealed_light`.
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| The hub route sits in a nested graph `tab/Checklists/secretNotes/group`; its back-stack entry holds a `SecretNotesSourceHolder` ViewModel whose `viewModelScope` is the one shared `SecretNotesSource`'s scope (`rememberSecretNotesSource`). A note's page opened from the list finds that entry through `ChecklistsDependencies.backStackEntry` and shares the source; opened elsewhere (search, Today, another tab) it uses its own entry. The **holder** is remembered (looked up once per screen), not the entry. | Binding scope note (#119 review, ASV-252 pattern): one source for list and pages; a screen animating out after the group is popped never touches the popped entry's store again. |
| Each page's `SecretNoteDetailModel` lives in a `SecretNoteDetailHolder` ViewModel in the page's own back-stack entry (key `secretNotes/detail/<id>`); its `viewModelScope` is the model's scope. | The scope ends when the page is popped (the next visit is a new model, so the reveal is gone: never stored), and outlives a reward's item pushed over the page, so Back from the item keeps this visit's reveal (as iOS, whose hosting controller stays on the stack). |
| The list model is per visit (`remember` + `rememberCoroutineScope`); the search text is `rememberSaveable`. | Same as ASV-252: each appearance re-reads the saved choices, as iOS `viewWillAppear` reloads the menu. |
| The page's title is drawn once, as the bar (`StardewBarTitle`), not again as a screen title in the content. | iOS shows it in the navigation bar and again in the content; Android has no system bar, so the bar title is the screen title (as the heart event page). |
| The page's boxes write in place (`launchEdit`) and never leave the page; no `rememberToggleThenGoBack`. | iOS `SecretNoteDetailContent` toggles in place and does not pop. |
| `SOURCE_KEY` is `internal` (not private). | The screen test checks the group's entry already holds the source without creating one. |
| An unknown id renders `SecretNotesListScreen` in place on the opener's tab; its Museum row then pushes `tab/Checklists/museum` (the one Museum list route), as from the Checklists list. | Ticket Scope; iOS `openSearchResult` falls back to the list, and the Museum list exists only on the Checklists graph (ASV-200). |

## Close-out

- New: `ui/secretnotes/SecretNotesListScreen.kt` (bar + farm line, `StardewTrackerList` "Found", pinned Lost Books plank + "Museum" row, filter sheet with the model's "Solutions" section), `ui/secretnotes/SecretNoteDetailScreen.kt` (Found / Solved boxes, Hint, Solution or "Reveal solution", Rewards rows opening the item, Villagers; per-page model holder).
- `ui/secretnotes/SecretNotesRoutes.kt`: nested group graph for the hub, `secretNote/{id}` renders the page (unknown id: the list), shared source holder.
- Tests: `SecretNotesScreenTest` (9 tests: header order and Museum route, box writes `secretNote/note-1`, reveal / back / reopen hides, "Show solutions" shows at once, page's Found box, one shared source in the group entry cleared with the list, page on another tab, unknown id → list, reward opens its item and Back keeps the reveal); `SecretNotesScreenshotTest` with goldens `secret_notes_list_{light,dark}`, `secret_note_detail_hidden_light`, `secret_note_detail_revealed_light`.
- No files outside the ticket's Files line.

Files: `…/ui/secretnotes/{SecretNotesListScreen,SecretNoteDetailScreen}.kt` (new), `…/ui/secretnotes/SecretNotesRoutes.kt`; tests `app/src/test/…/ui/secretnotes/{SecretNotesScreenTest,SecretNotesScreenshotTest}.kt`, goldens. About 450 lines.
