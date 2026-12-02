# ASV-216: Build the museum detail and open it from item detail and search

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | ASV-215 (shared `MuseumRoutes.kt`; also needs ASV-205) |

**Parity row:** `docs/parity/MATRIX.md` → Museum
**iOS reference (at `034ccf35`):** `Packages/MuseumFeature/Sources/MuseumFeature/MuseumDetailViewController.swift:1-168` (framed header with sprite, name and "Mineral · 200g"; a Locations plank over a centred row per place, "—" with none; a Description plank; "Mark Donated" / "Mark Not Donated" at the foot, state read afresh); `MuseumFeature.swift:45-58` (`makeDetail`); `AppShellCoordinator.swift:2246-2254` (search: a museum result with no item is a lost book, opens this), `:2396-2398` (item detail "Museum details").

## Scope

- `…/ui/checklists/museum/MuseumDetailScreen.kt` (new): `StardewDetailHeader` (sprite, name, line from ASV-205 `detail`); `Plain` plank "Locations" over `StardewCenteredRow`s; plank "Description" over the text on glass (none when empty); `StardewButton` "Mark Donated" / "Mark Not Donated" toggling `museum`, state from the store's Flow.
- `MuseumRoutes.kt`: `tab/<key>/museum/{id}` renders it on every tab (row id or item id, ASV-200's contract; unknown → the Museum list).

Files: `…/ui/checklists/museum/MuseumDetailScreen.kt`, `…/ui/checklists/museum/MuseumRoutes.kt`, `…/ui/checklists/museum/MuseumStrings.kt`, `test/…/ui/checklists/museum/MuseumDetailScreenTest.kt`, `test/…/ui/checklists/museum/MuseumScreenshotTest.kt`, goldens `museum_detail_*`.

## Out of scope

- Anything on the item screen itself (its button and route are ASV-200's).

## Acceptance criteria

- [x] `MuseumDetailScreenTest`: `museum/lostbook:1` shows the book with no price and its locations from `Museum.json`; "Mark Donated" stores `museum` / `lostbook:1` and the button reads "Mark Not Donated"; from item detail of an artifact's item, "Museum details" opens this screen for that row; a `museum:lostbook:1` search result on the Farm tab opens it on Farm.
- [x] Goldens `museum_detail_{light,dark}`, `museum_detail_lost_book_light`.
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| "Mark Donated" writes, then goes back (the activity's back dispatcher, which pops the tab's stack; `onDone` overrides it in tests); reopened, the title is read afresh from the store's Flow. | iOS `MuseumDetailViewController.swift:84-88` (`onToggle` then `popViewController`), D1; PR #122 review finding 1. |
| The write-then-go-back acts once per visit, through a shared helper `rememberToggleThenGoBack` (new `ui/design/StardewEdits.kt`): a remembered one-shot flag, and no action unless the lifecycle is `RESUMED`. | Navigation keeps a popped page tappable through its 700 ms exit fade; a second tap undid the donation and went back past the opener (PR #122 round-2 finding 1). Shared so ASV-218, ASV-220 and the Event detail use the same guard. |
| Out-of-ticket edits: `launchEdit` moved from `ui/villagers/VillagerRelationshipCards.kt` to `ui/design/StardewEdits.kt` (same body, still `internal`); import lines updated in `ui/villagers/VillagerDetailScreen.kt`, `test/.../ui/villagers/VillagerRelationshipCardTest.kt`, `ui/checklists/museum/MuseumScreen.kt` and (after merging master) `ui/checklists/fishing/FishingScreen.kt` (ASV-217) , `ui/checklists/communitycenter/CommunityCenterScreen.kt` (ASV-211), `ui/crafting/CraftingListScreen.kt` (ASV-246), `ui/checklists/cooking/CookingScreen.kt` (ASV-219/220), `ui/quests/QuestsListScreen.kt` and `ui/quests/SpecialOrdersListScreen.kt` (ASV-252); and an added import line (nothing else changed) in `ui/villagers/HeartEventScreen.kt` and `ui/villagers/HeartEventsScreen.kt` (S3 ASV-173, which called `launchEdit` from the `ui.villagers` package without an import). After merging master (ASV-220): `ui/checklists/cooking/CookingDetailScreen.kt` now uses `rememberToggleThenGoBack` in place of its local `dropUnlessResumed` + flag guard, and `docs/sprints/sprint-4/ASV-220-cooking-detail.md` Decisions row says so (the orchestrator asked for both). After merging master (ASV-218): `ui/checklists/fishing/FishDetailScreen.kt` now uses `rememberToggleThenGoBack` in place of its local lifecycle / `AtomicBoolean` guard (the orchestrator asked for this; `farmId != null` stays outside the helper). | The shared helper lives in `ui/design` and must not depend on a feature package; the review asked for this move with minimal import updates. No behaviour change. |
| The button's TalkBack state reads "Donated" / "Not donated". | iOS `exposeToggleState("Donated", isOn:)` (`:136`); PR #122 review non-blocking 3. |
| The Ruby detail goldens use `MuseumScreenshotTest.SPRITES` (0.05%, the same value as `ItemDetailScreenshotTest.SPRITES`); the lost-book golden stays exact. | Linux CI resamples one column of the Ruby sprite (about 105 px); the book matched exactly. |
| `MuseumDetailScreenTest` and `MuseumScreenshotTest` use ASV-263's `RoomTestDb` rule (database closed after every reader stops; `FarmStore` writes on `room.io`). | ASV-263 (merged while this PR was open) lists both files as #122 follow-ups; both are on this ticket's Files line. |
| An id with no `Museum.json` row (and no item mapping to one) renders the Museum list in place, on the same tab. | iOS `makeMuseumRecordScreen` returns `makeMuseumScreen(on: nav)`; ticket: "unknown → the Museum list". |
| With no farm yet the detail draws only the backdrop. | `MuseumModel.snapshot` needs a farm, and the list (ASV-215) draws no rows without one; there is nowhere to store a donation. |
| The detail's sprite reuses `MuseumListMetric.sprite` (lost book → "Lost Book", item → its `spriteKey` or the blank frame). | Same rule as the list and iOS `deps.sprite(id, name)`; one source. |
| Out-of-ticket edit: `checklists/museum/MuseumModel.kt` class doc (Kind choice) corrected to say Kind lasts while the Museum screen stays open (saved state) and starts at "All" when opened fresh. | Stale since the PR #113 review; the orchestrator's ASV-216 brief allowed and asked for it. Doc only. |

## Close-out

- `ui/checklists/museum/MuseumDetailScreen.kt` (new): `MuseumDetailScreen` (farm keyed on id, snapshot from `MuseumModel.snapshot`, `MuseumSnapshot.detail(id)`, writes via `rememberToggleThenGoBack`, once per visit, then goes back; TalkBack state "Donated" / "Not donated") and `MuseumDetailContent` (`StardewDetailHeader`, `Plain` planks "Locations" / "Description" over `StardewCenteredRow`s, `StardewButton` "Mark Donated" / "Mark Not Donated").
- `MuseumRoutes.kt`: `tab/<key>/museum/{id}` renders the detail on every tab (registered once, in `museumDestinations`); the Coming soon placeholder is gone. `MuseumStrings.kt`: the six detail strings (Locations, Description, Mark Donated, Mark Not Donated, Donated, Not donated) and `donatedState`. `ui/design/StardewEdits.kt` (new): `launchEdit` (moved) and `rememberToggleThenGoBack`.
- Tests: `MuseumDetailScreenTest` (10: the 4 criteria — the donate one in the shell: tap, back on the opener, row stored, reopened reads "Mark Not Donated" — the button acts once per visit, a second tap during the exit fade (clock paused, 200 ms) leaves one donated row and the route on the opener, a tap during the exit fade after Back does nothing, a mineral's price and 7 places, a write elsewhere retitles the button, unknown id shows the list). `MuseumScreenshotTest`: `museum_detail_light`, `museum_detail_dark` (donated Ruby), `museum_detail_lost_book_light` (`lostbook:1`). Only these three goldens recorded.
- Out-of-ticket: `MuseumModel.kt` doc fix; the `launchEdit` move and its import updates (see Decisions).
