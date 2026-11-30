# ASV-255: Build the Secret Notes checklist and the note page

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-240, ASV-242, ASV-243, ASV-254 |

**Parity row:** `docs/parity/MATRIX.md` → Secret notes + lost books
**iOS reference (at `034ccf35`):** `Packages/SecretNotesFeature/Sources/SecretNotesFeature/SecretNotesViews.swift:34-71` (list, Lost Books header), 89-146 (note page); `SecretNotesFeature.swift:118-170`; `AppShellCoordinator.swift:867-870` (Museum row pushes the Museum on the same stack), 2198-2203 (search: unknown id → the list); tests `SecretNotesScreenTests.swift`.

## Scope

- `app/src/main/java/com/pickledgames/stardewvalleyguide/ui/secretnotes/SecretNotesListScreen.kt`: `StardewTrackerList` with plank "Found", pinned header = `StardewPlank(Progress("Lost Books", …))` and the "Museum" row (subtitle "Lost Books are ticked in the Museum", pushes part A's Museum list route (`MuseumRoutes`, ASV-200; ASV-215 renders it)); rows open `secretNote/{id}`; filter sheet carries "Solutions".
- `ui/secretnotes/SecretNoteDetailScreen.kt`: title; Found box, Solved box once found; plank "Hint" + fact card; plank "Solution" + fact card or a "Reveal solution" `StardewButton`; plank "Rewards" + item rows (open the item); plank "Villagers" + fact card.
- `ui/secretnotes/SecretNotesRoutes.kt`: `secretNotes` and `secretNote/{id}` render these; an unknown id shows the list.

## Out of scope

- The Museum screen (part A ASV-215); until it lands the route shows ASV-200's Coming soon "Museum".

## Acceptance criteria

- [ ] `SecretNotesScreenTest`: header reads "Lost Books, 0 of 21" then the Museum row; ticking Secret Note #1's box writes `secretNote/note-1`; its page shows "Reveal solution" and no solution text; tapping it shows the solution; back and reopen hides it again; with "Show solutions" on in the sheet the solution shows at once.
- [ ] Goldens `secret_notes_list_{light,dark}`, `secret_note_detail_hidden_light`, `secret_note_detail_revealed_light`.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out

(Implementer fills.)

Files: `…/ui/secretnotes/{SecretNotesListScreen,SecretNoteDetailScreen}.kt` (new), `…/ui/secretnotes/SecretNotesRoutes.kt`; tests `app/src/test/…/ui/secretnotes/{SecretNotesScreenTest,SecretNotesScreenshotTest}.kt`, goldens. About 450 lines.
