# ASV-510: Type the Shops table and port "Open now?": the clock, the statuses and the hours rules

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-502 (`calendar/FestivalTables.kt`: the festivals that close the town's shops) |

**Parity row:** `docs/parity/MATRIX.md` → Shops
**iOS reference (at `034ccf35`):** `Packages/GuideData/Sources/GuideData/GDShop.swift:9-83` (`GDShop`: id, name, owner villager id, owner name, location, `open` / `close` HHMM, note, `stockRotates`, stock; `Stock`: kind `item` / `recipe` / `animal` / `building`, item id, ref id, name, price, currency `gold` / `qiCoins` / `item`, currency item id, seasons (empty: all year), condition), `PipelineRows.swift:1591-1633` (`ShopRow`: an unknown stock kind, currency or season drops the stock row, and any dropped stock row drops the shop), `PipelineGuideDataLoader.swift:316-331` (`shops()`; `openWeekdays(of:)`: a shop with a non-empty `RecurringEvents` row of its id opens those weekdays (the Traveling Cart: Friday, Sunday), any other every weekday but its closure row's `closedWeekdays`), `:735-736` (shops by id); `Packages/ShopsFeature/Sources/ShopsFeature/ShopHours.swift:9-37` (`ShopTime`: 600…2600 in 30-minute stops (41), default 900, never saved; `text` "9:00 AM", "12:00 PM", "12:00 AM" (2400), "2:00 AM" (2600); `stepped` clamps), `:40-49` (`ShopsCalendar`: day 1 is a Monday; weekday names), `:52-131` (`ShopStatus`: kinds open / opens at / closed (day off, festival, dated, after hours, out of season, closed for good) / weather; `badge` "Open", "Opens at 9:00 AM", "Closed", "Depends on the weather"; `text` "Open until 5:00 PM", "Closed on Wednesdays", "Closed for the Egg Festival", "Closed: <note>", "Closed at 5:00 PM", "Depends on the weather: <note>", then ". <caveat>"), `:133-185` (`ShopHours.status`: closed for good, out of season, a dated closure (or an early close), a shops-closed festival when the closure row closes for festivals, a weekly day off (with the Center rules), the hours); `ShopRules.swift:14-53` (the seven rules and the note sentence each restates). Tests: `ShopHoursTests.swift:24` `testPierresHoursOnMondayAndWednesday`, `:46` `testAFestivalDateClosesTheShopInsideItsHours`, `:68` `testTheBundledEggFestivalClosesPierres`, `:74` `testDayFiveIsFridayAndDaySevenIsSunday`, `:88` `testTheCommunityCenterRulesCompute`, `:103` `testWeatherRulesShowTheNoteAndNeverComputeClosed`, `:119` `testTheDateRulesCompute`, `:131` `testTheTravelingCartOpensOnFridayAndSunday`, `:138` `testEveryRuleIsPinnedToTheNoteItRestates`, `:158` `testTimesReadAsTheGameClockNeverAsDecimals`, `:167` `testThePickerRunsFromSixToTwoInHalfHours`; `Packages/AppShell/Tests/AppShellTests/ShopsWiringTests.swift:18` `testTheTablesComeFromTheTypedLoader`, `:31` `testTheDefaultDependenciesCarryTheBundledTables`; fixtures `ShopsTestBed.swift:8-48`.

## Scope

- `…/shops/ShopsTables.kt` (new): the typed `Shop` / `ShopStock` rows (`StockKind`, `StockCurrency` enums with iOS raws) read with `guideData.typedTable("Shops", …)` and iOS's drop rule, by id; `ShopClosure` typed from `CalendarTables.shopClosures()` (`guidedata/CalendarRows.kt:106`) with weekdays as `FarmWeekday`; `openWeekdays: Map<String, List<FarmWeekday>>` from `CalendarTables.recurringEvents()` (`:102`) and the closures, as iOS `openWeekdays(of:)`; the festivals from `FestivalTables` (ASV-502). Typed in the feature package as `buildings/BuildingsTables.kt`; `search/providers/ProgressSearchRows.kt`'s `ShopSearchRow` stays the search's.
- `…/shops/ShopHours.kt` (new): `ShopTime`, `ShopStatus` (+ `badge`, `text`), `ShopHours.status(shop, closures, weekday, time, date: FarmDate, ccRestored)`; the weekday is `FarmWeekday.ofDay` (`farm/FarmWeekday.kt:26`, the same rule as iOS `ShopsCalendar.weekday`). Minutes print as two digits (`%02d`).
- `…/shops/ShopRules.kt` (new): iOS's table, each rule above the note sentence it restates.

## Out of scope

- The rows, the catalog and the models (ASV-511, ASV-512). Whether the Center is restored (ASV-512 reads it; here it is a parameter).

**Files:** new `…/shops/{ShopsTables,ShopHours,ShopRules}.kt`; tests new `test/…/shops/{ShopsFixtures,ShopHoursTest,ShopsTablesTest}.kt`. About 480 lines.

## Acceptance criteria

- [ ] `ShopHoursTest` (the bundled tables through `GuideDataTestFiles.guideData()`, plus Kotlin copies of `ShopsFixtures`' shop, closure and festival): `pierresHoursOnMondayAndWednesday`, `aFestivalDateClosesTheShopInsideItsHours`, `theBundledEggFestivalClosesPierres`, `dayFiveIsFridayAndDaySevenIsSunday`, `theCommunityCenterRulesCompute`, `weatherRulesShowTheNoteAndNeverComputeClosed`, `theDateRulesCompute`, `theTravelingCartOpensOnFridayAndSunday`, `everyRuleIsPinnedToTheNoteItRestates`, `timesReadAsTheGameClockNeverAsDecimals`, `thePickerRunsFromSixToTwoInHalfHours` (41 stops).
- [ ] `ShopsTablesTest.theDefaultDependenciesCarryTheBundledTables`: 17 shops by id; `openWeekdays["traveling-cart"]` = [FRIDAY, SUNDAY]; Pierre's lacks WEDNESDAY; 17 entries; closures non-empty; `theTableDecodesEveryRow` (every row of `Shops.json` decodes; none is dropped).
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Re-budgeted: about 560 iOS lines (`GDShop.swift:9-83` 75, `PipelineRows.swift:1591-1633` 43, loader `:316-331,735-736` 18, `ShopHours.swift` 186, `ShopRules.swift:14-53` 40, `ShopHoursTests.swift` 176, `ShopsTestBed.swift:8-48` about 20), because `GDShop` and its decoder are field lists that port line for line. | Budget (PROCESS). |
| `ShopsWiringTests.swift:18` `testTheTablesComeFromTheTypedLoader`: not ported. | Android has one `GuideData` (no loader is injected), and a missing table throws (`FileGuideDataSource.open`), so the empty-folder contrast has no Android meaning; `theDefaultDependenciesCarryTheBundledTables` covers the tables. |
| Shops depends on ASV-502's `FestivalTables` instead of decoding festivals again. | One drop rule for festivals (iOS has one `festivals()`); the cost is that the Shops lane starts after ASV-502. |
| `theTableDecodesEveryRow` is added. | iOS's field-mapping test lives in GuideData; Android types per feature (sprint 6b). |
| `ShopsFeatureLocalizationTests.swift:38` `testItsCatalogHoldsTheKeysItsCodeAsksFor` and `:47` `testItsPluralKeysCarryOneAndOtherForms`: not ported. | Localization is D9 / S9. |
| `ShopsSearchProviderTests.swift:8` `testEveryShopIsOneEntityWithNoItem`: already ported. | Sprint 2: `search/providers/ProgressSearchProvidersTest.kt:135` `shopsMatchIos`. |

## Close-out

(Implementer fills.)
