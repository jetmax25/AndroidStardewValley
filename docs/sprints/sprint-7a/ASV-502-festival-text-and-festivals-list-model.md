# ASV-502: Port the festival words, the next occurrence and the Festivals list model

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-501 (`calendar/CalendarText.kt` season names) |

**Parity row:** `docs/parity/MATRIX.md` → Calendar + festivals
**iOS reference (at `034ccf35`):** `Packages/CalendarFeature/Sources/CalendarFeature/FestivalText.swift:9-40` (`FestivalOccurrence`: `daysUntil` 0 on any of its days, `year` this year or next once it has ended, `isPastThisYear`; `daysPerYear` 112; `index` 0-based day of year), `:44-49` (`dates`: "Summer 11", "Spring 15–17" with an en dash), `:52-61` (`countdown`: "Today", "Tomorrow", "in N days", "Next year, " + the first letter lowered), `:64-73` (`clock`: "9am", "11:50pm", "6:10am", "midnight", "noon"; `String(format: "%d:%02d%@")`), `:76-80` (`hours`: "9am–2pm"; " (next day)" when `endTime < startTime` as strings and `endTime != "00:00"`), `:83-90` (bring headings), `:93-95` (`plural`: add "s" unless it ends in "s"); `FestivalViewModels.swift:16-131` (`FestivalListRow`; `FestivalsViewModel`: list id `calendar.festivals`, placeholder "Search festivals", title "Festivals", extra `hidePast` = `"on"` (absent: shown), section key "Past festivals" with "Show past festivals" / "Hide past festivals" (pills "Show" / "Hide"), in-game sort titled "Next first" (pill "Next"), no Completed section; `reload` :78-103: next first by (`daysUntil`, `inGameOrder`), A–Z by (`name`, `inGameOrder`), search on the name, subtitle "<dates> · <countdown>", empty state `ListEmptyState.resolve(false, false, search active or hiding past)`; `open` :105-108; `resolve` :110-115 clears the search and shows past again; `setHidesPast` :117-119); `Packages/GuideData/Sources/GuideData/PipelineRows.swift:1039-1057` (`FestivalRow.dto`: an unknown season, stock kind or bring purpose drops the festival), `PipelineGuideDataLoader.swift:638-639` (by `inGameOrder`). Tests: `FestivalViewModelTests.swift:14` `testTheNextFestivalComesFirstWithItsCountdown`, `:31` `testTheCountdownCrossesASeasonAndTheYear`, `:48` `testAFestivalOfSeveralDaysIsTodayOnEachOfThem`, `:57` `testHidePastDropsThisYearsEndedFestivalsAndIsSavedDeviceWide`, `:76` `testAToZAndSearchAndTheNoMatchesWayOut`, `:93` `testARowOpensItsFestival`, `:164` `testTheClock`; fixtures `FestivalFixtures.swift` (the five fixture festivals the cases read).

## Scope

- `…/calendar/FestivalTables.kt` (new): `class FestivalTables(festivals: List<FestivalRow>)` with `companion suspend fun load(guideData)`: `guideData.festivals()` (`GuideData.kt:126`) with iOS's drop rule (unknown season, stock kind or bring purpose drops the row) by `inGameOrder`; `festival(id)`. Typed in the feature package, as `buildings/BuildingsTables.kt` (sprint 6b); `search/providers/WorldSearchRows.kt`'s own `festivalRows()` stays the search's.
- `…/calendar/FestivalText.kt` (new): `FestivalOccurrence.of(festival, today: FarmContext)`, `dates`, `countdown`, `clock` (minutes as two digits, as `%02d`), `hours` (the next-day rule compares the `"HH:MM"` strings, as iOS; see `FestivalRow.endTime`'s KDoc from ASV-501), `purposeHeading`, `plural`.
- `…/calendar/FestivalsListModel.kt` (new): iOS `FestivalsViewModel` over `FestivalTables`, the farm's `FarmContext` and `ListDisplayOptionsStore` (list id `calendar.festivals`): `rows: StateFlow<List<FestivalListRow>>`, `emptyState`, `search`, `menu` (`ListDisplayOptionsMenu` with the "Next first" in-game sort, no Completed section, the "Past festivals" section), `hidesPast`, `setHidesPast`, `resolve`, `open(id)` through an `openFestival` callback. The A–Z sort compares names as iOS's tuple `<` does (plain string order, then `inGameOrder`). Loads keyed on the farm id (A13); the farm's date re-read on every farm change.

## Out of scope

- The festival detail and prize shop models, the `festivalBring` domain (ASV-503). The Calendar's "Festivals" row subtitle (ASV-504 reads `FestivalText`). The screens (ASV-508).

**Files:** new `…/calendar/{FestivalTables,FestivalText,FestivalsListModel}.kt`; tests new `test/…/calendar/{FestivalFixtures,FestivalTextTest,FestivalsListModelTest}.kt`. About 380 lines.

## Acceptance criteria

- [ ] `FestivalsListModelTest` (the five fixture festivals as Kotlin values in `FestivalFixtures.kt`, copied from iOS `FestivalFixtures.swift`; `ListDisplayOptionsStore` over Robolectric prefs): `theNextFestivalComesFirstWithItsCountdown` (Spring 1: "Spring 13 · in 12 days", …; Summer 12: last row "Summer 11 · Next year, in 111 days"), `theCountdownCrossesASeasonAndTheYear`, `aFestivalOfSeveralDaysIsTodayOnEachOfThem`, `hidePastDropsThisYearsEndedFestivalsAndIsSavedDeviceWide` (saved extras of `calendar.festivals` = `{"hidePast": "on"}`, then `{}` once shown), `aToZAndSearchAndTheNoMatchesWayOut`, `aRowOpensItsFestival`.
- [ ] `FestivalTextTest`: `theClock` (the six iOS cases); `theHoursWrapPastMidnight` ("10:00"–"02:00" reads "10am–2am (next day)"; "09:00"–"00:00" has no " (next day)"); `theRealTablesDecodeEveryFestival` (`FestivalTables.load` over `GuideDataTestFiles.guideData()` holds every row of `Festivals.json`, by `inGameOrder`).
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Ports about 440 iOS lines: `FestivalText.swift` 96, `FestivalViewModels.swift:16-131` 116, `PipelineRows.swift:1039-1057` 19, `FestivalFixtures.swift` 102, `FestivalViewModelTests.swift:14-99,164-174` about 97. | Budget (PROCESS). |
| `theHoursWrapPastMidnight` and `theRealTablesDecodeEveryFestival` are added. | BACKLOG 5.8's rule needs a test where it is used; iOS's own field-mapping test lives in GuideData (`PipelineRows` decoders), which Android types per feature (sprint 6b). |
| `FestivalViewModelTests.swift:268` `testFestivalsAreSearchEntitiesThatNameTheirDetail`: already ported. | Sprint 2: `search/providers/WorldSearchProvidersTest.kt` (`everyIdHasItsPrefixAndParsesBack` and the festival rows). |
| The other `FestivalViewModelTests` cases are ASV-503's (`:102`, `:128`, `:136`, `:151`, `:175`, `:187`, `:207`, `:224`, `:255`) and ASV-504's (`:242`). | One owner per case; each is listed there. |

## Close-out

(Implementer fills.)
