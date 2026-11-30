# ASV-122: Port the season calendar engine and type its tables

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | ASV-120, ASV-121, ASV-161 (S3) |

**Parity row:** `docs/parity/MATRIX.md` → Today (the engine is reused by S7 Calendar + festivals)
**iOS reference (at `034ccf35`):** `Packages/CalendarFeature/Sources/CalendarFeature/CalendarEngine.swift:5-174`; `Packages/CalendarFeature/Sources/CalendarFeature/CalendarEntry.swift` (entry cases and order); row decoders for `QueenOfSauce`, `QueenOfSauceRules`, `BooksellerVisits`, `RecurringEvents`, `ShopClosures` in `Packages/GuideData/Sources/GuideData/` (the loader's accessors are `PipelineGuideDataLoader.swift:476-501`; the row decoders are the GuideData `Pipeline*Rows` types they return); tests `Packages/CalendarFeature/Tests/CalendarFeatureTests/CalendarEngineTests.swift`, `CalendarRealDataTests.swift`.

## Scope

- `guidedata/CalendarRows.kt` (new): row types for the five tables, nullability as the iOS decoders, loaded with `GuideData.typedTable` (ASV-120).
- `calendar/CalendarEntry.kt`, `calendar/CalendarEngine.kt` (new): `CalendarEntry` (`birthday`, `festival`, `shopClosure`, `queenOfSauce(recipeItemId?, isRerun)`, `bookseller`, `travelingCart`, `krobusSpecial`, `nightMarket`) and `CalendarEngine(villagers, festivals, airings, rules, bookseller, recurring, closures)` with `day(season, day, year)`, `month`, `days(after, count)`, `next(kind, after)`. Every rule as `CalendarEngine.swift:99-173`: festivals by `inGameOrder`; closures = weekly day off, `shopsClosed` festival × `closedOnFestivals`, dated extra closures, once per shop in table order; Queen of Sauce schedule year `(y - 1) % scheduleYears + 1`; rerun on `rerunWeekday` only after an earlier airing; Bookseller by season days; recurring kinds `travelingCart`, `krobusSpecial`, `nightMarket` (`other` never shown).
- `CalendarEngine.from(guideData)` suspend factory.
- The weekday is read from S3 ASV-161's `FarmDate`/`FarmContext` weekday (never derived here); `days(after)` and `next` step with ASV-121's `advancedOneDay()`.

Files: `app/src/main/java/com/pickledgames/stardewvalleyguide/guidedata/CalendarRows.kt`, `app/src/main/java/com/pickledgames/stardewvalleyguide/calendar/{CalendarEntry,CalendarEngine}.kt`, `app/src/test/java/com/pickledgames/stardewvalleyguide/calendar/CalendarEngineTest.kt`.

## Out of scope

- Calendar filters and the Calendar screen (S7). To-do entries (the engine never makes one, `AppShellTodayDataSource.swift:87-90`).

## Acceptance criteria

- [x] `CalendarEngineTest` ports the cases of iOS `CalendarEngineTests.swift` (fixture rows) and adds real-table cases (expected values read from the pinned tables with the iOS rule):
  - Spring 13 Year 1 (Saturday): festival `egg-festival`; shops closed, in table order: Adventurer's Guild, Blacksmith, Carpenter's Shop, Fish Shop, Harvey's Clinic, JojaMart, Marnie's Ranch, Pierre's General Store, The Stardrop Saloon, Wizard's Tower.
  - Spring 5 Year 1 (Friday): closure Blacksmith; `travelingCart`; `krobusSpecial`. Spring 6 (Saturday): no cart.
  - Spring 7 Year 1 (Sunday): Queen of Sauce new recipe `(O)` id of Stir Fry, not a rerun; `travelingCart`.
  - Spring 3 Year 1 (Wednesday): no Queen of Sauce entry (no earlier airing). Spring 10 Year 1 (Wednesday): one rerun with no recipe.
  - Bookseller on Spring 11, 12, 21, 22, 25; not on Spring 7.
  - Winter 15 Year 1: `nightMarket`.
  - Summer 28 Year 1: festival `dance-of-the-moonlight-jellies`, Queen of Sauce Bread.
- [x] `next(festival, after = Winter 28 Year 1)` is Spring 13 Year 2 with `egg-festival` (`CalendarRealDataTests.swift:73`).
- [x] Validate command green; CI green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Row types keep seasons, weekdays and kinds as strings (as `Rows.kt`); the engine decodes them and drops a row with an unknown value, as the iOS row `dto` returns nil. A festival also drops on an unknown shop-stock kind or bring-list purpose (iOS `FestivalRow.dto`). | One place for the iOS drop rule; fixture rows stay easy to write. |
| `CalendarTables` (in `CalendarRows.kt`) applies the iOS loader's order: QueenOfSauce by year/season/day, Bookseller by season, RecurringEvents and ShopClosures by id, rules = first row. The engine keeps closures in the order given, as iOS. | "Table order" of closed shops on iOS is the loader's id order (`PipelineGuideDataLoader.swift:644-656`). |
| `CalendarEntryKind` has no `todo` kind; `raw` keeps the iOS `rawValue` spelling. | To-do entries are out of scope (S7 adds the kind with its filter key). |
| The birthday entry carries the villager's `name`, as iOS `GDVillager.id` is `name`. | Parity; equal to `VillagerRow.id` in every pinned row. |
| `day(context)` clamps the context (day 1-28, year at least 1) and the weekday is `FarmDate.of(context).weekday`. | iOS clamps through `FarmContext`; weekday never derived in the engine. |

## Close-out

- `guidedata/CalendarRows.kt`: five row types + `CalendarTables` loader over `GuideData.typedTable`.
- `calendar/CalendarEntry.kt`, `calendar/CalendarEngine.kt`: entries, `CalendarDay`, engine with `day`, `month`, `days(after,count)`, `next(kind, after)`, `CalendarEngine.from(guideData)`.
- `CalendarEngineTest`: 27 tests, 0 failures: every iOS `CalendarEngineTests` case on the iOS fixture rows, every `CalendarRealDataTests` case, the ticket's real-table cases, plus a drop-rule test.
- Ticket game facts re-checked against the bundled JSON with the iOS rule (script outside the repo): all match (Egg Festival closes the ten listed shops in id order; Stir Fry is `(O)606`, Bread `(O)216`).
- Validate command: `BUILD SUCCESSFUL`, `guidedata check ok: 79 files match MANIFEST.json`, `v4 id map and seed databases up to date`.
