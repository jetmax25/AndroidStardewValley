# ASV-172: Build Birthdays: the season calendar and its list

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | ASV-164, ASV-168, ASV-177 |

**Parity row:** `docs/parity/MATRIX.md` → Birthdays
**iOS reference (at `034ccf35`):** `Packages/BirthdaysFeature/Sources/BirthdaysFeature/BirthdaysCalendarView.swift`, `BirthdaysListViewController.swift`, `BirthdaysViewModel.swift`; tests `BirthdaysCalendarTests.swift`, `BirthdaysDisplayOptionsTests.swift`

## Scope

- `…/ui/villagers/BirthdaysScreen.kt`: the calendar plank with the season and an arrow each side naming the neighbouring season (wrapping), weekday row, 4 × 7 days on the row fill, a face on each birthday (a day with a birthday is a button; content description "Spring 4, Kent's birthday"); above the calendar the List header (search field and Sort & filter, list `birthdays`; a search with no match shows the no-matches row, whose tap clears it; `BirthdaysListViewController.swift:13-16,31-33`); under the calendar the season's day-and-face rows sorted by list `birthdays` (in-game by day, A–Z). Opens on the current farm's season. Tapping a face or a row → `villager/{name}`.
- `VillagersNavGraph.kt`: the `birthdays` route renders this screen.

## Out of scope

- Reminders (Sprint 8).

## Acceptance criteria

- [x] `BirthdaysScreenTest`: opens on the farm's season (farm set to Fall → Fall); the left arrow from Spring names and shows Winter; a birthday day's content description names the villager; tapping it routes to that villager; a search with no match shows the no-matches row and its tap clears the search.
- [x] Goldens: `birthdays_{light,dark}`, `birthdays_winter_light`.
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| A day is its number over a **square** face box the cell's width less a hairline each side; the cell's height follows (number + face + insets), not iOS's fixed 1.35 aspect with the face taking what is left. | At default text size the two are within a dp of each other (52 dp day: 2 + 18 + 48 + 2 ≈ 1.35 × 52); a square box keeps the face's drawn size predictable, which the exact goldens need (below). At large text the cell grows instead of the face shrinking. |
| The list row is a local `BirthdayRow` (in `BirthdaysScreen.kt`) drawing iOS `StardewRowContent.leading(day, accessibilityLabel:)`: day in `rowTitle` at least 36 dp (grown with `title2`), the 48 dp face, the name, the arrow; one TalkBack button "Kent, Spring 4". | `StardewRow` has no `.leading` variant yet (ANDROID.md: "later") and `StardewRow.kt` is not claimed. Follow-up: move it into `StardewRow`. |
| The calendar is a hand-built plank (`SeasonPlank`: `sign` through the design system's `drawSign`, `Left`/`Right` arrows 28 dp grown with `body`, capped at 44), not `StardewPlank`. | `StardewPlank` takes no buttons; iOS `SeasonPlankView` is its own view too. |
| At accessibility text sizes the arrows go under the season name, side by side (Previous leading, Next trailing). iOS's further step (a line each when both do not fit) is not ported. | Out of the alpha's polish scope (accessibility fenced as later work); recorded as a follow-up. |
| Arrows: TalkBack reads "Previous season" / "Next season" with the target season as the state description (iOS `accessibilityValue`). Plain days are TalkBack stops reading their date, not buttons; birthdays are buttons opening the first villager. | iOS `BirthdayDayCell` / `SeasonPlankView`. |
| The season is `rememberSaveable`, set once from `FarmStore.currentFarm().first()` (Spring with no farm), so a stepped-to season survives a trip to a villager and back. | iOS reads `currentSeason()` once in `init`. |
| One `LazyColumn`: header item, calendar item, then rows or the no-matches row. `StardewListScreen` is not used. | `StardewListScreen` replaces everything under the header with the empty state; iOS never filters the calendar. |
| Goldens at `w392dp-h1040dp-xxxhdpi`: the 48 dp row face and the 48 dp calendar face are both 192 px = 3 × 64, so every 64 px-tall face is tie-free; the winter golden allows 0.006 % (Harvey's 2 tied columns, 384 px). | Tie-free rule (ComponentCatalog.kt). At xhdpi 96/64 = 3/2 ties a third of every face's rows; a brute-force search over 120–640 dpi found no density where Winter is fully tie-free, and only 4× (or tvdpi, whose 28 dp arrow is 37 px and ties) puts both the faces and the 90 px arrows tie-free. |
| `VillagersNavGraphTest`: the Birthdays row now asserts the screen (and a face opening Kent on the Villagers tab), and the content is disposed before `db.close()`. | Ticket note: fixes the "connection pool has been closed" flake, the ASV-170 way. |

## Close-out

- `ui/villagers/BirthdaysScreen.kt` (new): `BirthdaysScreen(deps, onOpenVillager)` (farm line, season read once from `FarmStore.currentFarm()`, Spring with no farm) and `Birthdays(...)`: bar "Birthdays" over the farm line, then one `LazyColumn` of `StardewListHeader` ("Search villagers", Sort & filter on list `birthdays` through `ListDisplayOptionsMenu.saved` + `StardewFilterSheet`), the calendar, and `BirthdayRow`s from ASV-164's `BirthdaysModel.rows(season, sort)` filtered by `StardewListSearch`, or the no-matches row whose tap clears the search.
- `ui/villagers/BirthdaysCalendar.kt` (new): `BirthdaysCalendar`, `SeasonPlank` (arrows naming `previousSeason` / `nextSeason`), weekday row, `BirthdayDayCell` (content description from `BirthdayDay.accessibilityLabel`, a button on a birthday).
- `ui/villagers/VillagersNavGraph.kt`: the Birthdays hub route renders `BirthdaysScreen`, a face or row calling `ShellNavigator.openVillager(tab, name)`.
- Tests: `BirthdaysScreenTest` (8): `opensOnTheFarmsSeason_fallForAFarmInFall`, `withNoFarm_opensOnSpring_andTheBarShowsTheFarmLine`, `theLeftArrowFromSpring_namesWinter_andShowsWinter_andTheRightArrowWrapsBack`, `aBirthdaysContentDescription_namesTheVillager_andATapOpensThem_whileAPlainDayIsNotAButton`, `theRows_areTheSeasonsBirthdays_inGameByDay`, `aToZSavedForListBirthdays_sortsTheRowsByName`, `aSearchWithNoMatch_showsTheNoMatchesRow_andItsTapClearsTheSearch_keepingTheSeason`, `aSearch_narrowsTheRowsByName`. `BirthdaysScreenshotTest` (4): the three goldens and `everySprite_isDrawnAtATieFreeSize`. `VillagersNavGraphTest` (7): new `theBirthdaysRow_opensBirthdays_andAFaceOpensThatVillager_andBackReturnsToBirthdays`; Birthdays left the Coming-soon loop.
- Goldens (`app/src/test/screenshots/`, 1568 × 4160): `birthdays_light.png`, `birthdays_dark.png` (Spring, exact), `birthdays_winter_light.png` (Winter, threshold 0.00006 for Harvey's 2 tied columns, 384 px).
- Flake fix: `VillagersNavGraphTest` hosts its content behind a `composed` flag; `@After` disposes it, waits for idle, then closes the database. `./gradlew testDebugUnitTest --tests '*VillagersNavGraphTest' --rerun-tasks` ran 10 times in a row: 10 × (7 tests, 0 failures, 0 errors).
- CI fix (first push red on Linux: 909 tests, 4 failed, every `VillagersGridScreenshotTest` case `AppNotIdleException` at line 114, its art idling resource busy for 60 s). Cause: `BirthdaysScreenTest` did not wait for the art, so on a slow machine a face was still decoding when `@After` disposed the screen; that load never finished its bookkeeping, `StardewArtCache.isIdle` stayed false for the rest of the JVM, and the next test that waits on it timed out. Fix, in the tests only: `BirthdaysScreenTest.show()` registers the art idling resource (as `VillagersGridScreenshotTest` does) and its `@After` waits up to 10 s for `StardewArtCache.isIdle` before disposing; `BirthdaysScreenshotTest` gains an `@After` with the same wait; `VillagersNavGraphTest`'s `@After` waits the same way before disposing. Evidence (local, one JVM, Gradle's order): a throwaway test that kept every `Dispatchers.IO` thread busy for 40 s ran first, then the Birthdays tests, a probe reading the cache's pending count, then `VillagersGridScreenshotTest`. Before the fix: probe `pending=624`, `BirthdaysScreenshotTest` 4 failed and `VillagersGridScreenshotTest.grid_light` failed, both with the CI's `AppNotIdleException`. After: probe `pending=0`; `BirthdaysScreenTest` 8, `BirthdaysScreenshotTest` 4, `VillagersGridScreenshotTest` 5, `VillagersNavGraphTest` 7, 0 failures. The throwaway tests are not committed. After the fix and a merge of `origin/master` (`19fb2a6`), the validate command again: `BUILD SUCCESSFUL in 3m 47s` (909 unit tests, 0 failed), the four scripts ok, exit 0. `StardewArt.kt` is unchanged (not claimed); see Follow-ups.
- Flake fix (Sprint 4 report): `VillagerRelationshipCardTest` (ASV-170) still failed now and then with "connection pool has been closed", although its `@After` already disposed the page and waited for idle before `db.close()`: a query or an edit (`launchEdit` runs to the end) could still be on Room's background thread. Its database now runs queries and writes on one test-owned thread; `@After` waits for `StardewArtCache.isIdle` (10 s), disposes, waits for idle, then repeats "run everything already on Room's thread, wait for idle" until nothing new was handed to it, and only then closes the database. `./gradlew testDebugUnitTest --tests '*.ui.villagers.VillagerRelationshipCardTest' --rerun` ran 10 times in a row: 10 × (13 tests, 0 failures, 0 errors). After a merge of `origin/master` (`228d356`), the validate command: `BUILD SUCCESSFUL in 3m 8s` (944 unit tests, 0 failed), the four scripts ok, exit 0. The run before it failed once in `VillagerDetailScreenTest.gaveAsGiftToday_isDisabledForKent_inYearOne` (ASV-169, not claimed; see Follow-ups).
- Validate command: `BUILD SUCCESSFUL in 2m 7s` (909 unit tests, 0 failed; 5 performance tests, 0 failed), then "Reference data ok. 830 image names checked, 38 use the placeholder (38 of them expected…)", "missing 0", "guidedata check ok: 79 files match MANIFEST.json", "v4 id map and seed databases up to date"; exit 0.

## Follow-ups

- Move `BirthdayRow` into `StardewRow` as the `.leading` variant (ANDROID.md "later"; `StardewRow.kt` not claimed here).
- Plank at accessibility sizes: iOS puts the two arrows on a line each when they do not fit side by side; Android keeps them side by side under the name.
- TalkBack focus after an arrow tap stays where Compose leaves it; iOS moves VoiceOver back onto the tapped arrow (`postLayoutChanged`).
- `StardewArtCache`'s pending count can stay above zero for good when a test's composition is torn down while a decode is still queued; every art-drawing test must wait for `StardewArtCache.isIdle` before it ends. Making the cache itself immune would remove that rule (`ui/design/StardewArt.kt`, not claimed).
- `VillagerDetailScreenTest.gaveAsGiftToday_isDisabledForKent_inYearOne` (ASV-169) flakes: run alone with `--rerun` 5 times it failed once, "could not find any node" with text "Gave as gift today" right after the long press (line 272). Not claimed here.
- `docs/design-system/ANDROID.md`'s screenshot list does not name the `birthdays_*` goldens (not claimed).
