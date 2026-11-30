# ASV-164: Port the Villagers, Gifts and Birthdays list models

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | ASV-160 |

**Parity row:** `docs/parity/MATRIX.md` → Villagers grid + detail; Gifts (+ gave today); Birthdays
**iOS reference (at `034ccf35`):** `Packages/VillagersFeature/Sources/VillagersFeature/VillagersViewModel.swift`, `VillagersModels.swift`; `Packages/GiftsFeature/Sources/GiftsFeature/GiftsViewModel.swift`, `GiftsModels.swift`; `Packages/BirthdaysFeature/Sources/BirthdaysFeature/BirthdaysViewModel.swift`, `BirthdaysModels.swift`; GuideData `sortedByCalendar` (`Packages/GuideData/Sources/GuideData/Primitives.swift:104`) and `sortedInGameOrder` (`ItemGraph.swift:36`); tests in each package's `Tests/` (`VillagersFeatureTests`, `VillagersDisplayOptionsTests`, `GiftsFeatureTests`, `GiftsDisplayOptionsTests`, `BirthdaysFeatureTests`, `BirthdaysCalendarTests`, `BirthdaysDisplayOptionsTests`)

## Scope

- `…/villagers/VillagerListModel.kt`: `Villager` (id, name, birthday, canMarry = `marriageable`, heart event count, spouse-only count), Romance filter (`all` / `romanceable`, raw values persisted as extra `romance`), sort in-game (birthday calendar order) or A–Z.
- `…/villagers/GiftModels.kt`: `Reaction` (love 80, like 45, neutral 20, dislike −20, hate −40; plank titles "Loves +80"…; heart count and heart asset `Friendship_Icon` / `Hate_Icon`), one villager's gifts grouped by reaction and sorted (in-game = item id order with unnumbered names after, A–Z), the Gifts list's item categories (planks A–Z, "Other" last; each item once; items within sorted per the sort). No paging (decision below).
- `…/villagers/BirthdayModels.kt`: entries per season, days 1…28 with entries, season previous/next wrapping, sort in-game (by day) or A–Z.
- Shared helpers `sortedByCalendar` / `sortedInGameOrder` in `…/villagers/`; in-game item order uses ASV-120's `ItemGraph.gameOrder` if merged (reuse, do not port twice).
- JVM tests porting the iOS cases named above.

## Out of scope

- Screens and display-option persistence (ASV-165, ASV-168, ASV-171, ASV-172).

## Acceptance criteria

- [x] Ported tests pass (iOS test names cited per case), including: in-game villager order begins with the earliest Spring birthday in `Villagers.json`; Romanceable keeps exactly the 12 marriage candidates; Abigail's loves include Amethyst (checked against `GiftTastes.json`); the Gifts list has each item once; Spring has the birthdays `Villagers.json` lists for Spring (count asserted).
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| No paging of gift grids on Android: a Compose lazy grid replaces iOS's UIKit paging (`StardewTilePaging`, `GiftsPagingTests` are view-controller tests). | iOS pages to keep a table of up to 472 gift tiles responsive; a lazy grid composes only what is on screen. (Orchestrator, planning.) |
| A local `ListSort` (`IN_GAME` / `ALPHABETICAL`, raw `inGame` / `alphabetical`, iOS `ListDisplayOptions.Sort`) in `CalendarSort.kt`. | ASV-165's `ListDisplayOptions` is not on `master` and this ticket does not depend on it; same raw values, so ASV-165 can adopt or map it. |
| `StardewDate` (iOS `GDStardewDate`, `calendarOrder`) in `CalendarSort.kt`, built from a `Villagers.json` birthday; no or unknown season = no date. | iOS `VillagerRow.dto` drops the date the same way; no such type was on `master`. |
| Models are pure functions of their inputs (sort, filter, season passed in) instead of iOS's mutable view-model properties. | Compose screens hold the state; the results match iOS case for case. |
| In-game gift order resolves the item id by name through `ItemGraph.itemNamed`, not the `GiftTastes.json` row's `itemId`. | iOS passes `guideData.item(named:)?.id` as `itemIDForName`; keeps "Stardrop Tea" etc. ordered exactly as iOS. |
| `gifts(villagerName, sort)` returns a map ordered love → hate with empty reactions left out. | iOS returns an unordered dictionary and the detail draws reactions in `allCases` order; the ordered map gives that directly. |
| English strings (`Loves +80`, `Romanceable`, `Other`, the day label) are Kotlin constants; heart art is the iOS imageset name (`Friendship_Icon`, `Hate_Icon`) for `SpriteIndex`. | Same precedent as `StardewComponentStrings` (D9 languages move them to resources in S9). |
| Season wrap helpers are named `previousSeason` / `nextSeason`. | Avoids clashing with any `previous`/`next` ASV-161 may add on `Season`. |
| Gifts' own villager list (iOS `GiftsViewModel.villagers`) is not ported separately. | The Gifts list is items since SVG-486; `VillagerListModel` gives the same birthday-calendar order if a screen needs it. |

## Close-out

- Files: `…/villagers/CalendarSort.kt` (`ListSort`, `StardewDate`, `Season.displayName`, `sortedByCalendar`, `sortedInGameOrder` over ASV-120's `ItemGraph.gameOrder`), `…/villagers/VillagerListModel.kt` (`Villager`, `VillagerRomanceFilter`, `VillagerListModel`), `…/villagers/GiftModels.kt` (`Reaction`, `GiftReaction`, `Gift`, `GiftItem`, `GiftCategory`, `GiftsModel`), `…/villagers/BirthdayModels.kt` (`BirthdayEntry`, `BirthdayDay`, `previousSeason`/`nextSeason`, `BirthdaysModel`). No edit to `GuideData.kt`, `Rows.kt`, `ItemGraph.kt`, `VillagerTables.kt` or ASV-161's files.
- Tests (`test/…/villagers/`, bundled assets via `GuideDataTestFiles` / `FileGuideDataSource`): `VillagerListModelTest` 8, `GiftModelsTest` 12, `BirthdayModelsTest` 8, `CalendarSortTest` 4; all pass. Each case's KDoc names the iOS test it ports. `GiftsPagingTests` not ported (decision above).
- Real-data checks: in-game order starts Kent (earliest Spring birthday, Spring 4) and ends Evelyn, Leah, Clint (34 villagers); Romanceable = the 12 `Marriage.json` spouse rows; Abigail's 14 loves in iOS order, Amethyst first; Gifts list = 472 distinct item names, each once, under either sort; Spring = 8 birthdays, the set `Villagers.json` lists.
- Validate command green: `BUILD SUCCESSFUL in 1m 15s`, `Reference data ok.`, `missing 0`, `guidedata check ok: 79 files match MANIFEST.json`, `v4 id map and seed databases up to date`.
