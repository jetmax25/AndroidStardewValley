# ASV-122: Port the season calendar engine and type its tables

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-120, ASV-121, ASV-161 (S3) |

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

- [ ] `CalendarEngineTest` ports the cases of iOS `CalendarEngineTests.swift` (fixture rows) and adds real-table cases (expected values read from the pinned tables with the iOS rule):
  - Spring 13 Year 1 (Saturday): festival `egg-festival`; shops closed, in table order: Adventurer's Guild, Blacksmith, Carpenter's Shop, Fish Shop, Harvey's Clinic, JojaMart, Marnie's Ranch, Pierre's General Store, The Stardrop Saloon, Wizard's Tower.
  - Spring 5 Year 1 (Friday): closure Blacksmith; `travelingCart`; `krobusSpecial`. Spring 6 (Saturday): no cart.
  - Spring 7 Year 1 (Sunday): Queen of Sauce new recipe `(O)` id of Stir Fry, not a rerun; `travelingCart`.
  - Spring 3 Year 1 (Wednesday): no Queen of Sauce entry (no earlier airing). Spring 10 Year 1 (Wednesday): one rerun with no recipe.
  - Bookseller on Spring 11, 12, 21, 22, 25; not on Spring 7.
  - Winter 15 Year 1: `nightMarket`.
  - Summer 28 Year 1: festival `dance-of-the-moonlight-jellies`, Queen of Sauce Bread.
- [ ] `next(festival, after = Winter 28 Year 1)` is Spring 13 Year 2 with `egg-festival` (`CalendarRealDataTests.swift:73`).
- [ ] Validate command green; CI green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out

(Implementer fills.)
