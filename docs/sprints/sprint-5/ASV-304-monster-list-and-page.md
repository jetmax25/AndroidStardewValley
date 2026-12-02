# ASV-304: Build the Monster list and the monster page

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | ASV-303 (`MonstersRoutes.kt`; also needs ASV-300, ASV-302) |

**Parity row:** `docs/parity/MATRIX.md` → Monsters + eradication
**iOS reference (at `034ccf35`):** `Packages/MonstersFeature/Sources/MonstersFeature/MonstersFeature.swift:103-106` (row → page), 183 (page title = monster name); `MonstersViews.swift:328-350` (facts card, goal line), 354-391 ("Where it spawns", "Drops" planks; Mines rows tappable only with a Cave Guide); `AppShellCoordinator.swift:2155-2160` (search → page, unknown → root); tests `MonstersScreenTests.swift` (list renders, detail renders, drop chips, 44 pt targets), `MonsterSearchProviderTests.swift` (`ShippedAllSearchable`).

## Scope

- `ui/monsters/MonsterListScreen.kt`: `StardewListScreen`, planks per area (The Mines … Elsewhere), rows with subtitle and "Not reached yet" badge, saved sort, session search, no-matches empty state; a row pushes `monster/{id}` on the same tab.
- `ui/monsters/MonsterDetailScreen.kt`: bar = monster name + farm line; optional "Not reached yet" centred row; fact card (stats, description, goal line); "Where it spawns" plank (rows with no action); "Drops" plank of chips (sprite by item id, "Name 9.5%", condition note) each opening the item on the same tab. Read-only page: nothing written. Unknown id → the bar "Monsters" over the backdrop (iOS falls back to the root; here the every-tab page cannot push the Checklists-only root, so it shows the empty page, as `book/{id}` does).
- `ui/monsters/MonstersRoutes.kt`: `monsters/list` and `monster/{id}` render these (the page works on every tab; inside the Monsters group it uses the group's source, otherwise its own, as `book/{id}`).

## Out of scope

- Cave Guide floor pushes (S7). Monster search provider changes (exists: `search/providers/MonsterSearchProvider.kt`).

## Acceptance criteria

- [x] `MonsterListScreenTest` (`RoomTestDb`): The Mines plank first; Green Slime's row pushes `monster/green-slime`; search `slime` then Back from the page keeps the text; a fresh farm shows "Not reached yet" on Mines-only monsters (no `mines` row: iOS's fresh-farm state).
- [x] `MonsterDetailScreenTest`: opened from search on the Explore tab, the page shows "HP", "Where it spawns", "Drops"; a drop chip opens `item/<id>` on Explore (`currentRoute()`); no spawn row has a click action.
- [x] Goldens `monster_list_{light,dark}`, `monster_detail_light` (Green Slime).
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| **Amendment (a), binding (reviews of #168 and #178).** `…/monsters/MonstersSource.kt` added to Files: the farm's progress and its reach are built together per farm id (one shared `Farm` value), and `snapshots()` reads kills, claims **and** reach inside one `flatMapLatest`. The primary constructor is now `internal` and takes `farmId`, `progressFor`, `reachFor` (so a test can drive the switch); `progress` is a `Flow` derived from the one shared farm (still one `EradicationProgress` per farm id). Test `MonstersSourceTest.aFarmSwitchNeverMixesTwoFarms`. | A farm switch showed one mixed frame (farm B's goal line with farm A's "Not reached yet"). The test is deterministic: it holds Room's one thread while the farm id switches, so B's kills cannot answer before B's reach, and records every snapshot through an unconfined collector. With the reach switched apart from the kills it failed 3 runs of 3 (`(1, reach A), (1, reach B), (2, reach B)`); with the fold it passes. |
| **Amendment (b), binding.** The drop chips reuse `MonstersChip`; it gains an optional `note` (iOS `MonstersChip.note`), drawn under the title in `body`. | iOS draws the condition note inside the chip. The Kill goals goldens are unchanged (pixel-equal). |
| **Amendment (c), binding.** Adding `note` touches `KillGoalsScreen.kt`, so both fixes are in: the Set kills scrim now has `clearAndSetSemantics {}` before `.clickable` (its tap is no TalkBack stop; tagged `monsters.setKills.scrim`), and the goal card takes the `StardewStepperCard` adjustable pattern (`progressBarRangeInfo` three places + `setProgress`: up = +1, down = −1, no step below 0). Tests `KillGoalsScreenTest.theSetKillsScrim_isNoTalkBackStop` (fails with the old order, checked) and `theCardAdjustsByOneKill_withTalkBacksSliderGestures`. | iOS `accessibilityAdjustableAction` on the card (swipe ±1); ASV-303's "no adjustable" decision is superseded by the stepper card's three-place slider, which needs no top end. |
| **Amendment (d), binding.** An unknown id on the every-tab page shows the bar "Monsters" over the backdrop and stays on `…/monster/{id}`; it never pushes the Checklists-only root. Test `MonsterDetailScreenTest.anUnknownId_showsTheEmptyPage_andNeverTheRoot`. | The ASV-304:13 rule, as `book/{id}`. |
| The drop chips draw no sprite. | iOS at `034ccf35` draws none: `MonstersChip` is title + note only, and `MonstersFeatureDependencies.sprite` is never read by a view. Parity over the ticket's "sprite by item id". |
| A list row has no separate "Not reached yet" badge: the words end the row's subtitle. | iOS `MonsterListRows` draws `StardewRow(name, subtitle:)` with "Not reached yet" in the subtitle (ASV-302 model); the ticket's "badge" is that text. |
| The drops are one TalkBack stop ("Drops: Amethyst 1.5%, …, Mahogany Seed 10% (Only in the Secret Woods), …") with an "Open <item>" action per chip (`semantics(mergeDescendants = true)`; the chips stay for touch, hidden from TalkBack). The facts card's three lines stay separate TalkBack stops. | iOS `MonsterDropsRowView` (`accessibilityElement(children: .ignore)` + actions); iOS's facts card is a plain `StardewCard` with no `.ignore`. |
| The page's bar shows the farm line under the monster's name. | The ticket ("bar = monster name + farm line") and the `book/{id}` page; iOS's detail sets only `title`. |
| A list row pushes `monster/{id}` on the Checklists tab. | The list is a Checklists-only route, so "the same tab" is always Checklists. |

## Close-out

Done. Tests: `MonsterListScreenTest` 4/4 (`theMinesPlankComesFirst`, `greenSlimesRow_pushesItsPageOnTheChecklistsTab` → `tab/Checklists/monster/green-slime`, `searchSlime_thenBackFromThePage_keepsTheText`, `aFreshFarm_saysNotReachedYet_onMinesOnlyMonsters`: Bug's row reads "Not reached yet", Green Slime's does not). `MonsterDetailScreenTest` 5/5 (`openedFromSearchOnExplore_showsTheFactsSpawnsAndDrops`: bar "Green Slime, Test Farm", "HP", "Where it spawns", "Drops", "Slimes: 120 / 1000 kills"; `aDropChip_opensItsItemOnExplore` → `tab/Explore/item/(O)66`; `theDropsRow_isOneStop_whoseActionsOpenEachItem` → `tab/Explore/item/(O)766`; `noSpawnRowHasAClickAction` (3 rows, none with `OnClick`); `anUnknownId_showsTheEmptyPage_andNeverTheRoot`). `MonstersSourceTest` 3/3 with `aFarmSwitchNeverMixesTwoFarms`. `KillGoalsScreenTest` 11/11 with the two amendment (c) tests. `MonstersScreenshotTest` 7/7: new goldens `monster_list_{light,dark}` and `monster_detail_light` (Green Slime), the four ASV-303 goldens unchanged. No sprite is scaled (box and plank art only).

Files: `…/ui/monsters/{MonsterListScreen,MonsterDetailScreen}.kt` (new), `…/ui/monsters/MonstersRoutes.kt` (list and page on their routes; Coming soon gone); out of the Files line by amendment: `…/monsters/MonstersSource.kt` (a), `…/ui/monsters/KillGoalsScreen.kt` (b, c); tests `test/…/ui/monsters/{MonsterListScreenTest,MonsterDetailScreenTest}.kt` (new), `test/…/ui/monsters/{KillGoalsScreenTest,MonstersScreenshotTest}.kt`, `test/…/monsters/MonstersSourceTest.kt`; goldens `monster_list_{light,dark}.png`, `monster_detail_light.png`.
