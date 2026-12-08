# ASV-447: Equipment and achievements follow-ups: the reward route, one achievements decoder, the search rows and the equipment tests

| Status | Layer | Depends on |
|--------|-------|------------|
| done | logic | — |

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

- [x] `EquipmentScreenTest.aRewardForAnUnknownAchievement_pushesNothing` (an injected unknown id): the route stays the equipment page's; fails on the old push (recorded). The known "Reward for" still opens `…/achievement/<id>`.
- [x] `grep -n "AchievementJson" app/src/main/java/com/pickledgames/stardewvalleyguide/equipment/EquipmentCatalog.kt` finds nothing; `EquipmentModelsTest` rewards cases green.
- [x] `ProgressSearchProvidersTest.anAchievementWithAnUnknownMetricKind_isNotAResult` (fixture table); fails without the drop (recorded).
- [x] The four 11.9.3 tests pass and are each shown to fail on a broken screen or model (recorded): `EquipmentScreenTest.aTrinketPage_showsItsStatsPlank`, `EquipmentModelsTest.theShippedCollectionTitles` (replacing the reflection case at about line 429), `EquipmentScreenTest.openedFromTheRoot_thenTheGroupPopped_theHolderIsNotReadAgain` (now counting holder reads after the pop), `CompareWeaponsScreenTest.aRecreation_keepsThePicksTheTypeAndTheSearch` (now typing a search before the recreation).
- [x] No golden changes. Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| (Plan) Layer `logic`: no golden changes and no new shot; the screen changes are one push guard, pinned by `EquipmentScreenTest`. | The `ui` layer check asks for a Roborazzi shot (`.claude/sprint-config.json`). |
| (Plan) The host keeps `""`; 9.3.9's second half is a KDoc note, not a migration. | ASV-006 persisted format (corrected from ASV-008 at the sprint close); DECISIONS D10 (never change a stored format); README decision 8 keeps the host's `playerId = ""`. |
| The reward guard checks the id against the equipment catalog's achievement rows (`EquipmentCatalog.hasAchievement`), read once through `AchievementsTables`; no source-free `AchievementsRoutes.page` overload. | The catalog already holds the table's rows (it builds the "Reward for" rows from them); an overload would read the table a second time or need a source the page does not have. `AchievementsRoutes.achievement` KDoc now names the guard. |
| The guard is an `internal fun openReward(achievementId, tab, catalog, push)` in `EquipmentPageScreen.kt`, which the screen's `openAchievement` calls; the unknown-id test calls it with the page's own catalog. | With one decoder, every reward row names an id the table holds, so no data reaches the guard with an unknown id: the test injects the id at the guard. The known row's tap in the same test goes through the screen's wiring. |
| The catalog's achievements now drop an unknown platform or metric kind (the shared decoder), where the private copy kept every row. | iOS's equipment reads `achievements()`, which drops them; a hat's "Reward for" row can no longer name an achievement the Achievements screens do not show. |
| Search filters compared with each screen's loader: quests (`questRows`: also drops an unknown farm type or trigger season) and special orders (`specialOrderRows`: also an unknown anchor, requirements mode or season) kept rows their screen drops, so `questSearchRows` / `specialOrderSearchRows` now map the screen's rows; achievements likewise map `AchievementsTables.achievements()`. Secret notes (both by number, no filter), skills (both by `inGameOrder`, no filter) and professions (both `level == 5 || level == 10`) already matched: unchanged. | Ticket scope: align any filter that keeps a row its screen drops; sharing the loader makes them equal by construction. `QuestsRowsTest`'s search-vs-screen id comparison now holds by construction. |
| 9.3.9 second half: the sentence went in `ProgressSearchRows.kt`'s file comment. | It is the file the ticket names; the progress providers' row types live there. |
| `theShippedCollectionTitles` pins raw, title, placeholder, list id and key of each collection as literals, and the root rows' keys and titles. | Without reflection a key built from `title` cannot be told apart while both are the same English word; the test pins the shipped values instead, and the key KDoc keeps R51's rule. |
| The holder test forces a redraw of the fading list screen with a farm rename (its bar's farm line), then checks the list's own entry holds no holder while that entry is still `CREATED`. | The owned-flag write alone redraws only the list's child, not the screen function that looks the holder up: a screen re-reading on every composition still passed. The rename recomposes that function; a re-read then finds the group popped and creates a holder in the fading entry, which the check sees. |

## Close-out

**Changes.** `EquipmentCatalog.load` reads `AchievementsTables(guideData).achievements()`; its private `AchievementJson` is gone; new `hasAchievement(id)`. `EquipmentPageScreen`: a "Reward for" tap goes through `openReward`, which pushes `achievement/<id>` on the page's tab only for an id the catalog holds. `AchievementsRoutes.achievement` KDoc updated. `ProgressSearchRows.kt`: quest, special-order and achievement search rows map the screens' loaders (`questRows`, `specialOrderRows`, `AchievementsTables.achievements`); the file comment says per-player reads are the host's `ProgressScope.HOST` (`""`, iOS nil, ASV-006; the code comment still says ASV-008, BACKLOG 13.9.3). Tests: `EquipmentScreenTest` (`aRewardForAnUnknownAchievement_pushesNothing`, `aTrinketPage_showsItsStatsPlank`, the holder test now checks for a second holder), `EquipmentModelsTest.theShippedCollectionTitles` (replaces the reflection case), `CompareWeaponsScreenTest.aRecreation_keepsThePicksTheTypeAndTheSearch` (types `galaxy` before the recreation), `ProgressSearchProvidersTest.anAchievementWithAnUnknownMetricKind_isNotAResult` (fixture table).

**How each new or changed test fails on a broken version** (all breaks applied together, the four test classes run, then reverted; 8 failures):

| Break | Test | Failure |
|---|---|---|
| `openReward` pushes any id (the old push) | `aRewardForAnUnknownAchievement_pushesNothing` | `expected:<tab/Checklists/[equipment/row/official-cap]> but was:<tab/Checklists/[achievement/no-such-achievement]>` |
| The page draws Stats only for more than two lines (a trinket has two) | `aTrinketPage_showsItsStatsPlank` | `ComposeTimeoutException` waiting for the Stats card |
| `achievementSearchRows` filters the platform only (the old loader) | `anAchievementWithAnUnknownMetricKind_isNotAResult` | `expected:<[achievement:summit, achievement:fish]> but was:<[achievement:summit, achievement:walnuts, achievement:fish]>` |
| `rememberEquipmentSource` looks the holder up on every composition (`remember(deps, local)` → `run`) | `openedFromTheRoot_thenTheGroupPopped_theHolderIsNotReadAgain` | `the fading list read its holder again expected null, but was:<EquipmentSourceHolder@…>` (the old version of the test passed on this break; the existing `aListRedrawn_afterItsGroupEntryIsDestroyed_neverReadsThatEntryAgain` failed `expected:<1> but was:<4>`) |
| `HATS` titled "Hat" | `theShippedCollectionTitles` | the literal table differs at `hats` (also `theRootListsTheCollectionsThenCompareWeapons`) |
| The compare saver restores the search as `""` | `aRecreation_keepsThePicksTheTypeAndTheSearch` | `the search was lost expected:<[galaxy]> but was:<[]>` (also `theSessionSaver_roundTripsPicksTypeAndSearch`) |

**Grep.** `grep -n "AchievementJson" app/src/main/java/com/pickledgames/stardewvalleyguide/equipment/EquipmentCatalog.kt` finds nothing. `EquipmentModelsTest` and `EquipmentCatalogTest` reward cases green.

**Locks.** No read-modify-write is added by this ticket. Seen, not changed (outside the Files line): `EquipmentScreenSource.toggle` guards its read-then-write with a per-source `Mutex`, not a process-wide one per farm and player (LANES rule 2); two Equipment groups on two tabs would not share it.

**Goldens.** None changed; no new shot.

**Validate.** With `-Dorg.gradle.jvmargs=-Xmx4g -Pkotlin.daemon.jvmargs=-Xmx4g`: the ticket's test classes (`EquipmentScreenTest`, `CompareWeaponsScreenTest`, `EquipmentModelsTest`, `EquipmentCatalogTest`, `ProgressSearchProvidersTest`, `QuestsRowsTest`, `AchievementsRowsTest`, `*Search*`) green; then `verifyRoborazziDebug lintDebug` ended `BUILD SUCCESSFUL in 12m 21s`.
