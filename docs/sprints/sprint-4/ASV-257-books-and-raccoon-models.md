# ASV-257: Port the books and raccoon request models

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-241, ASV-248 (`quest` domain constant), ASV-256 |

**Parity row:** `docs/parity/MATRIX.md` → Raccoon requests, books, fish ponds
**iOS reference (at `034ccf35`):** `Packages/ExtrasFeature/Sources/ExtrasFeature/ExtrasRows.swift:35-100` (`BookRow`, `BooksCatalog`, `booksellerLine` 88-99), 105-195 (`RaccoonRow`, `RaccoonCatalog`: next 157-159, gate 151-154, toggleable 178-182, rows 185-194); `ExtrasViewModels.swift:19-97` (books list: id `extras.books`, Kind section 23-26, 90-96), 102-152 (book page), 167-224 (raccoon list: id `extras.raccoon`, stump note 170), 227-240 (`ExtrasItemLine`/`Group`), 245-329 (request page); `AppShellCoordinator.swift:972-975` (stump gate reads the Quests flag); tests `ExtrasViewModelTests.swift`.

## Scope

Under `app/src/main/java/com/pickledgames/stardewvalleyguide/extras/`:

- `BooksModels.kt`: rows (title = item graph name else the row's, subtitle = effect, sections "Power books"/"Skill books", Relevant now = unread); list id `extras.books`, "Search books", session Kind filter (pill key `Kind`: All / Power / Skill, not saved; the plank counts the kind shown); row opens the book's item (`openItem(itemId)`); book page model: Read box, "Power book"/"Skill book", effect, sources, and for a Bookseller-sold book the farm season's line ("Bookseller in Spring: possible days 11, 12, 21, 22 and 25. He comes on 2 of them; the days change each year.").
- `RaccoonModels.kt`: requests 1–5 (the repeat row is a pinned card "After request 5: <note>", never a row); Giant Stump gate = `quest/the-giant-stump` completed on the farm (`quest` domain, ASV-248); next = lowest-numbered not done; relevant only the next once the stump is done; box on the next and on done requests; badge "After The Giant Stump" while it is not done; list id `extras.raccoon`, "Search requests"; request page model: slots ("<label>: one of" when several lines; option lines with seasons subtitle), rewards group "Reward: one of", Done box or wait note ("Finish the earlier requests first." / the stump note).

## Out of scope

- Screens (ASV-259, 260). Co-op "any player has done the quest" (iOS 972-975, gate B1): S6; here the viewing player's flag.

## Acceptance criteria

- [ ] `BooksModelsTest` (against `Books.json`, `BooksellerVisits.json`): plank "Books, 0 of 26"; Kind = Skill leaves 7 rows and "Books, 0 of 7"; a read book drops out under Relevant now; Spring line equals the sentence above; a book with no `bookseller` source has no line.
- [ ] `RaccoonModelsTest`: before `the-giant-stump` is ticked no request has a box and each carries the badge; after, only request 1 has a box; ticking 1 then 2, then unticking 2, makes 2 the next again; the repeat line starts "After request 5"; every iOS `ExtrasViewModelTests` books/raccoon case ported (cite names).
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out

(Implementer fills.)

Files: `…/extras/{BooksModels,RaccoonModels}.kt` (new); tests `app/src/test/…/extras/{BooksModelsTest,RaccoonModelsTest}.kt`. About 550 lines.
