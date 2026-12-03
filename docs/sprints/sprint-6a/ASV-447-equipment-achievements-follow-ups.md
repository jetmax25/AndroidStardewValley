# ASV-447: Equipment and achievements follow-ups: the reward route, one achievements decoder, the search rows and the equipment tests

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | — |

**Backlog:** `docs/sprints/BACKLOG.md` 11.4.1, 11.5.1, 9.3.9, 11.9.3 (deleted from the backlog by the sprint-6a plan).
**Parity row:** Equipment, Achievements (fixes on ticked rows)
**iOS reference (at `034ccf35`):** `Packages/AppShell/Sources/AppShell/AppShellCoordinator.swift:1003-1010` (the equipment page's "Reward for" pushes the achievement page only when `makeDetail` returns one; nothing for an unknown id); `PipelineGuideDataLoader` `achievements()` (drops a row with an unknown platform or metric kind; Android `achievements/AchievementsRows.kt` `AchievementsTables.achievements` KDoc).

## Scope

- **11.4.1** reward route and decoder:
  - `ui/equipment/EquipmentPageScreen.kt:96` sets `model.openAchievement = { id -> deps.push(AchievementsRoutes.achievement(tab, id)) }`, which pushes for any id. Push only an id the achievements table holds and nothing otherwise, as iOS and as the list's `AchievementsRoutes.page(tab, id, source)` already does (`ui/achievements/AchievementsRoutes.kt:56`; the equipment page has no `AchievementsSource`, so check the id against the rows read once through the shared decoder below, or add a source-free `page` overload; record which). Update the `achievement(tab, id)` KDoc (about lines 44–49, "Equipment's 'Reward for' pushes this route directly").
  - `equipment/EquipmentCatalog.kt` decodes its own `AchievementJson` (about lines 238 and 279: `guideData.typedTable("Achievements", AchievementJson::class.java)`): read `AchievementsTables(guideData).achievements()` (`achievements/AchievementsRows.kt:65-71`) instead and delete the private copy.
- **11.5.1** and **9.3.9** (first half) search rows that keep what the screens drop:
  - `search/providers/ProgressSearchRows.kt` `achievementSearchRows` (about lines 114–117) filters the platform only, so an achievement with an unknown metric kind is a search result with no list row (`AchievementsRows.kt` `toRow` drops it, about lines 88–95). Apply the same drop (share the rule, or filter on `AchievementMetricKind.fromRaw`).
  - Compare each other filter in that file with its screen's loader (`questSearchRows` `kind in QUEST_KINDS`, `specialOrderSearchRows` `board in SPECIAL_ORDER_BOARDS`, `secretNoteSearchRows`, `skillSearchRows`, `professionSearchRows` `level == 5 || level == 10`) and align any that keeps a row its screen drops; record each comparison in Decisions, even when it already matches.
- **9.3.9** (second half) the host player id stored as `""` where iOS uses nil: no change. Add one sentence to `ProgressSearchRows.kt`'s file KDoc (or the provider that reads per-player rows) that rows are read for the host, `ProgressScope.HOST` (`""`), which is Android's stored form of iOS's nil host (ASV-008), so the co-op work (ASV-405) is not misled.
- **11.9.3** equipment tests:
  - a trinket page's "Stats" label test (a trinket row shows its stats plank);
  - `test/…/equipment/EquipmentModelsTest.kt` about lines 429–450 set `EquipmentCollection.title` by reflection (`getDeclaredField("title")`, line 430): replace with a test that does not reach into the enum (e.g. a fixture collection list or asserting the shipped titles);
  - `test/…/ui/equipment/EquipmentScreenTest.kt` `openedFromTheRoot_thenTheGroupPopped_theHolderIsNotReadAgain` (about line 365) never checks the holder is not read: count holder reads (or assert `holderIn` is not called after the pop) so the test fails when the screen reads the destroyed entry;
  - `test/…/ui/equipment/CompareWeaponsScreenTest.kt` `aRecreation_keepsThePicksTheTypeAndTheSearch` (about line 275) never types a search: type one before the recreation and assert it after.

## Out of scope

- The fact card's line gap (11.4.2, S9); Galaxy Sword item data (11.4.3, S9). The co-op switcher on these screens (ASV-413).

**Files:** `…/ui/equipment/EquipmentPageScreen.kt`, `…/equipment/EquipmentCatalog.kt`, `…/achievements/AchievementsRows.kt` (only if the drop rule is shared from there), `…/ui/achievements/AchievementsRoutes.kt` (KDoc, or the overload; before ASV-413), `…/search/providers/ProgressSearchRows.kt`, tests `test/…/equipment/EquipmentModelsTest.kt`, `test/…/ui/equipment/{EquipmentScreenTest,CompareWeaponsScreenTest}.kt`, `test/…/search/providers/ProgressSearchProvidersTest.kt`, an equipment page test for the reward push. About 220 lines.

## Acceptance criteria

- [ ] `EquipmentScreenTest.aRewardForAnUnknownAchievement_pushesNothing` (an injected unknown id): the route stays the equipment page's; fails on the old push (recorded). The known "Reward for" still opens `…/achievement/<id>`.
- [ ] `grep -n "AchievementJson" app/src/main/java/com/pickledgames/stardewvalleyguide/equipment/EquipmentCatalog.kt` finds nothing; `EquipmentModelsTest` rewards cases green.
- [ ] `ProgressSearchProvidersTest.anAchievementWithAnUnknownMetricKind_isNotAResult` (fixture table); fails without the drop (recorded).
- [ ] The four 11.9.3 tests pass and are each shown to fail on a broken screen or model (recorded): `EquipmentScreenTest.aTrinketPage_showsItsStatsPlank`, `EquipmentModelsTest.theShippedCollectionTitles` (replacing the reflection case at about line 429), `EquipmentScreenTest.openedFromTheRoot_thenTheGroupPopped_theHolderIsNotReadAgain` (now counting holder reads after the pop), `CompareWeaponsScreenTest.aRecreation_keepsThePicksTheTypeAndTheSearch` (now typing a search before the recreation).
- [ ] No golden changes. Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| (Plan) Layer `logic`: no golden changes and no new shot; the screen changes are one push guard, pinned by `EquipmentScreenTest`. | The `ui` layer check asks for a Roborazzi shot (`.claude/sprint-config.json`). |
| (Plan) The host keeps `""`; 9.3.9's second half is a KDoc note, not a migration. | ASV-008 persisted format; DECISIONS D10 (never change a stored format); README decision 8 keeps the host's `playerId = ""`. |

## Close-out

(Implementer fills.)
