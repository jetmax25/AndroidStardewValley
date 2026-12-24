# ASV-621: Port the reminder planner and the reminder settings

| Status | Layer | Depends on |
|--------|-------|------------|
| done (#381) | logic | — |

**Parity row:** `docs/parity/MATRIX.md` → Reminders (notifications)
**iOS reference (at `034ccf35`):** `Packages/TodayFeature/Sources/TodayFeature/ReminderPlanner.swift` (whole file, 169 lines); plural forms in `Packages/TodayFeature/Sources/TodayFeature/Resources/Localizable.xcstrings`; tests `Packages/TodayFeature/Tests/TodayFeatureTests/ReminderPlannerTests.swift`.

Paths: `…/` = `app/src/main/java/com/pickledgames/stardewvalleyguide/`; `test/…/` = `app/src/test/java/com/pickledgames/stardewvalleyguide/`.

## Scope

`…/reminders/ReminderPlanner.kt`, pure (no `Context`, no Pro check, no clock):
- `ReminderCategory` in this order, `raw` persisted: `birthdays` ("Birthdays"), `festivals` ("Festivals"), `travelingCart` ("Traveling Cart"), `queenOfSauce` ("Queen of Sauce"), `todos` ("To-dos due"). `requestId` = `reminder.<raw>`.
- `ReminderSettings(isEnabled, disabled, minutesAfterMidnight)`: default off, nothing disabled, 1140 (19:00); minutes clamped to 0…1439.
- `ReminderPlanner.plan(tomorrow: TodaySnapshot, settings)`: empty when disabled; otherwise one `ReminderRequest(category, title, body)` per enabled category with something to say, in category order. Snapshot type: `…/today/TodaySnapshot.kt`.

| Category | Title | Body |
|---|---|---|
| birthdays | "Birthday" (one) / "Birthdays" | "Tomorrow: " + parts joined "; ", a part being "Abigail's birthday — loves Amethyst" (first of `lovedGifts`; no " — loves …" when none) |
| festivals | "Festival" | "Tomorrow: " + names joined " and " |
| travelingCart | "Traveling Cart" | count 0: "Traveling Cart tomorrow"; 1: "Traveling Cart tomorrow — 1 bundle item you still need may be in stock"; n: "… — n bundle items you still need may be in stock" (`TodayCart.STOCK_LABEL`) |
| queenOfSauce | "Queen of Sauce" | "Queen of Sauce tomorrow: " + the first row's recipe name, else "a rerun" (rerun) or "a new recipe" |
| todos | "To-dos" | those with `isDueToday && !isOverdue`: one: "To-do due tomorrow: <title>"; more: "<n> to-dos due tomorrow: <first title>, and more" |

- `ReminderPlanner.deliveryTime(now: Instant, zone: ZoneId, minutesAfterMidnight): LocalDateTime`: today's time while its moment in `zone` is strictly after `now`, else tomorrow's.

`…/reminders/ReminderPreferences.kt`: reads and writes the settings in `StardewApp.PREFS` under iOS's keys, never renamed: `reminders.enabled` (Boolean, absent = false), `reminders.time` (Int, absent = 1140), `reminders.<raw>` (Boolean, absent = on). `save` writes all of them.

**Files:** new `…/reminders/{ReminderPlanner,ReminderPreferences}.kt`; tests `test/…/reminders/{ReminderPlannerTest,ReminderPreferencesTest}.kt`. About 350 lines.

## Out of scope

- Scheduling, permission, notifications (ASV-622). Screens (ASV-623). Translations (S9, D9).

## Acceptance criteria

- [x] `ReminderPlannerTest` ports by name, with iOS's inputs and expected strings: `aFarmOnFall12GetsABirthdayReminderNamingAbigailAndALovedGift`, `spring4GetsATravelingCartReminderWithTheStillNeededCount`, `theCartBodySaysMayBeInStockAndNeverHas` (counts 0, 1, 2, 7), `aCategoryToggledOffProducesNoRequestAndRemindersOffProduceNone`, `festivalQueenOfSauceAndToDoBodies`, `aQuietDayPlansNothingAndIdsAreReminderDotCategory`, `deliveryIsTheNextOccurrenceOfTheChosenTime` (16 Nov 2026: 20:00 → 17th 19:00; 18:00 → 16th 19:00; 19:00 → 17th; 09:14 with 09:15 → 09:15 same day). Snapshots come from `TodayAggregator` over a stub `TodayDataSource`. Fails if a reminder body or category rule is wrong.
- [x] `ReminderPreferencesTest.preferencesUseTheRemindersPrefixAndDefaultToOffAt1900WithEveryCategoryOn` (iOS `testPreferencesUseTheRemindersPrefix…`: saved `festivals` off, enabled, 480, under the exact keys).
- [x] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| The choices live in `PREFS`, so Auto Backup carries them (ASV-620). | User preferences, not device state; the permission is re-checked on each device (ASV-623). |
| English constants in one object; no string resources. | D9 is S9, as `TodayStrings`. |
| Delivery time is a `LocalDateTime`, resolved to an instant only when the alarm is set. | iOS's calendar trigger stores year/month/day/hour/minute, so it follows the zone. |
| A planned reminder is facts: `ReminderRequest(facts)`, with `ReminderFacts` per category (villager ids and gift items, festival ids, cart count, recipe or rerun, to-do count, first id and title). `category`, `id`, `title` and `body` derive from it; `ReminderStrings.render(facts)` is the one place that writes text. **ASV-622 stores these facts in `plan.json`, not finished strings.** | Plans are stored before they are shown and S9 translates the app, so the text must be rendered at delivery. English output is the ticket's. |
| `ReminderSettings` is a plain class with its own `copy`/`equals`, not a `data class`. | A data class cannot clamp a constructor property. |
| Wrong-typed stored values read as the defaults. | As `AppSettings`; iOS casts with `as?`. |

## Close-out

- Tests added: `ReminderPlannerTest` (8: the seven ported names plus `twoBirthdaysShareOneReminderAndOneWithoutAGiftIsOnlyNamed`), `ReminderPreferencesTest` (2). All pass.
- Proven to fail: one run with the code broken (birthday "loves" wording, cart "still", the disabled-category filter, rerun wording, request id prefix, `deliveryTime` non-strict, clamp upper bound, category keys always saved on) failed all 10 tests; code restored.
- `assembleDebug testDebugUnitTest --tests '*.reminders.*' --tests '*.today.*' lintDebug`: `BUILD SUCCESSFUL in 12m 13s`.
- The full Gradle validate run was stopped by the `testDebugUnitTest` 16-minute task timeout on a loaded machine (no test had failed).
- CI (the validate command) passed on `18102615` in 22m17s: run 51366217204.
- The four Python checks pass.
- Local builds used `-Dorg.gradle.jvmargs=-Xmx6g -Pkotlin.compiler.execution.strategy=in-process`: with the 4g settings `compileDebugKotlin` ran out of memory twice.
