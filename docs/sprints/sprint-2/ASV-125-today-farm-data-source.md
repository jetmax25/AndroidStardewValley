# ASV-125: Feed Today from the farm and the tables

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-120, ASV-122, ASV-123, ASV-124, ASV-161 (S3), ASV-162 (S3), ASV-163 (S3) |

**Parity row:** `docs/parity/MATRIX.md` → Today
**iOS reference (at `034ccf35`):** `Packages/AppShell/Sources/AppShell/AppShellTodayDataSource.swift:13-280` (every answer, `gather`, `build`, `emptyInputs`); `AppShellCoordinator.swift:1792-1826` (`todayFacts`, `todayCalendarEngine`, `availableVillagers`), `:1947-1968` (`openBundleSlots`, `farmContext(on:)`), `:2652-2702` (`scheduleProgress`, `scheduleVariant(on:)`).

## Scope

- `today/FarmTodayDataSource.kt` (new), implementing ASV-124's `TodayDataSource` for the current farm:
  - villagers and loved gifts from `ItemGraph.lovedGiftItems` with each gift's seasons (seasons with a source; empty = none);
  - `canGift` = S3 ASV-161 `FriendshipRules.canGiftToday(stamps, today, isBirthday, isPartner)` with stamps and partner read through S3 `FriendshipProgress` (`giftStamps`, `spouseId`);
  - calendar from ASV-122: festivals (name from `Festivals.json`), shop closures, cart on its rows **and** on the Night Market and the Desert Festival (`desert-festival`), Queen of Sauce (recipe name from the graph), Bookseller; birthdays and Krobus ignored;
  - cart count and bundle items from ASV-123 `openBundleSlots`;
  - where is everyone: every villager `isAvailable` on the day, variant from S3 ASV-163's resolver with the farm's defaults plus `married` for the spouse, hearts from S3 `FriendshipProgress.storedHearts`, event seen from S3 ASV-162; location nil before the first entry; read for all 121 slider times;
  - `gather` reads the stores once (suspend), `build` is pure and runs on `Dispatchers.Default`; the result is a `TodayDay`.
- Sections whose stores ship later return empty in S2, each with a `// joins in <ticket area>` note: crops ready (S6 Crops "my plantings"), special orders (S4 Quests), to-dos (S6 Notes & to-dos), goal items (S8 Goal planner, Pro).

Files: `app/src/main/java/com/pickledgames/stardewvalleyguide/today/FarmTodayDataSource.kt`, `app/src/test/java/com/pickledgames/stardewvalleyguide/today/FarmTodayDataSourceTest.kt`.

## Out of scope

- Plantings, quests, to-dos and goals stores (see above). Co-op player scoping of Today (S6).

## Acceptance criteria

- [ ] `FarmTodayDataSourceTest` (Robolectric + in-memory Room, real tables):
  - Summer 13 Year 1: Birthdays lists Alex (Villagers.json `birthday {summer 13}`, iOS `TodayViewModelTests.swift:107-112`), with his loved gifts, in-season first;
  - Spring 4 Year 1: no Kent; Spring 4 Year 2: Kent;
  - Spring 13 Year 1: festival "Egg Festival" and the ten closures ASV-122 lists; Spring 5 Year 1 has the Traveling Cart; Winter 15 (Night Market) has the cart; Spring 7 Year 1 Queen of Sauce names Stir Fry;
  - Spring 1 Year 1 at 900: Pierre at "Pierre's General Store"; at 600 Abigail reads "Not out yet" and is still listed;
  - Spring 1 on a new standard farm: bundle items include Parsnip under "Spring Crops Bundle"; after checking it (ASV-123 key) it is gone;
  - `build` ran off the main thread (probe, as iOS `build(_:date:probe:)`).
- [ ] Validate command green; CI green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Crops ready, special orders, to-dos and goal items are empty until their stores exist. | Their iOS stores (`PlantingsStore`, `QuestsProgress`, `TodoStore`, goals) are S4/S6/S8 rows; the aggregator and the rows already handle them (ASV-124, ASV-135). |

## Close-out

(Implementer fills.)
