# ASV-315: Build the Equipment root, the five collection lists and the item page

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | ASV-300, ASV-313 |

**Parity row:** `docs/parity/MATRIX.md` → Equipment (+ compare weapons)
**iOS reference (at `034ccf35`):** `Packages/EquipmentFeature/Sources/EquipmentFeature/EquipmentFeature.swift:77-110` (root "Equipment"; rows push; a list row with no item pushes its page), 191 (list title = collection name); `EquipmentViews.swift:58-65` (tracker list), 225-255 (page); `AppShellCoordinator.swift:1003-1010` ("Reward for" → achievement page), 2400-2405 (item page "Equipment details" → the page); tests `EquipmentScreenTests.swift` (root rows push, root draws counts, rendered collection acts, hat page reward rows route, trinket page says why it has no box), AppShell `EquipmentWiringTests.swift:20-110`.

## Scope

- `ui/equipment/EquipmentRootScreen.kt`: bar "Equipment" + farm line; five rows "Weapons" … "Trinkets" with "N / M owned"; "Compare weapons" row (pushes `equipment/compare`, still ASV-300's Coming soon until ASV-316).
- `ui/equipment/EquipmentListScreen.kt`: `StardewTrackerList` per collection (sections, badges, Relevant now); box → `launchEdit { toggle }` (stays); row → item page (`deps.openItem`) or `equipment/row/{rowId}`.
- `ui/equipment/EquipmentPageScreen.kt`: title, Owned row (toggles in place, iOS reloads) or the why-no-box card, Achievement plank (rows push `achievement/{id}` on the same tab), Stats card, Where to find.
- `ui/equipment/EquipmentRoutes.kt` (ASV-300's): `equipment`, `equipment/list/{collection}`, `equipment/row/{rowId}` (Checklists), `equipment/item/{itemId}` (every tab) render these; group holder remembered (A14).

## Out of scope

- Compare weapons (ASV-316, same route file, after this). Adaptive columns (S9).

## Acceptance criteria

- [x] `EquipmentScreenTest` (`RoomTestDb`): root rows push their lists (`currentRoute()`); tick Galaxy Sword in Weapons → Back → root "1 / 62 owned"; Galaxy Sword's row opens `item/(W)4`, whose "Equipment details" opens `equipment/item/(W)4` with Owned ticked; a hat page's "Reward for" row pushes `achievement/<id>`; a trinket page without Combat Mastery shows "Trinkets drop once the Combat Mastery perk is claimed." and no box; a party hat (no item) row pushes `equipment/row/<slug>`.
- [x] Goldens `equipment_root_light`, `equipment_weapons_{light,dark}`, `equipment_page_weapon_light`, `equipment_page_hat_light`.
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| The root, the lists, `equipment/row/{rowId}` and `equipment/compare` sit in a nested graph `tab/Checklists/equipmentGroup`, whose entry holds `EquipmentSourceHolder`. `rememberEquipmentSource` remembers the **holder** once per screen. `equipment/item/{itemId}` (every tab) stays outside the graph: it reads the group's holder when the group is on the back stack, else its own. | A14, the same shape as Books and Raccoon. The name `equipmentGroup` is not `equipment/group`, so no `{…}` pattern can match it. Each route string is registered once. |
| The holder's source is `EquipmentScreenSource.forCurrentFarm`, which makes one `EquipmentProgress` per farm id (`map { id }.distinctUntilChanged()`). Test `EquipmentModelsTest.theSourceKeepsOneProgressPerFarmId`: a day change and a context edit keep the instance; a farm switch makes a new one. | The orchestrator asked for one per farm id. This is the ASV-302 and ASV-306 amendment shape. |
| Destinations map through `EquipmentRoutes.route(EquipmentDestination)`: a Collection goes to `equipment/list/<raw>`, the Comparison to `equipment/compare`. A list row goes to `deps.openItem` (an item) or `equipment/row/<rowId>`. A "Reward for" row goes to `AchievementsRoutes.achievement(tab, id)` on the page's own tab. | Routing rule (backlog 9.1.1): an every-tab page (`equipment/item`) never pushes a Checklists-only route. The root and the lists are only on Checklists. |
| An unknown item or row id shows the bar "Equipment" over the backdrop alone. An unknown collection does the same. | iOS `makeDetail` returns nil, so nothing is pushed. This is the same empty state as Books' page (`anUnknownIdOrCollection_showsTheBarAlone`). |
| Carry-overs from the ASV-313 review (#166) were added to `EquipmentModelsTest.kt`. That file is outside this ticket's Files line; the orchestrator asked for these changes. (a) `weapons.toggle("small-glow-ring")` writes nothing. The test first asserts the ring has a box, so the case fails without the collection guard. (b) `aFreshFarmsTrinkets_showNothingMatches_andShowAllResolvesIt`, at model level and also at screen level in `EquipmentScreenTest`. (c) `theCollectionKeysAreStableLiterals` uses reflection to set each `title` backing field to a stand-in translation, then checks the keys and the root rows' keys, then restores the titles. A mutation check with `key = title` makes it fail. | Review of #166, non-blocking findings 1–3. The orchestrator asked for these. |
| The page's Stats and Where to find are each one `StardewFactCard`, read aloud as the lines joined by "\n". | iOS `EquipmentFactCard(text: joined("\n"))` is one VoiceOver stop. |
| A box is ticked in screen tests through the row's "Mark done" accessibility action. | That is the row's box action, as TalkBack exposes it. A row's tap opens its item, so a tap cannot tick the box. |

## Close-out

Files: `…/ui/equipment/{EquipmentRootScreen,EquipmentListScreen,EquipmentPageScreen}.kt` (new) and `…/ui/equipment/EquipmentRoutes.kt` (nested group, holder, destination mapping, farm line). Tests: `test/…/ui/equipment/{EquipmentScreenTest,EquipmentScreenshotTest}.kt` (new) and `test/…/equipment/EquipmentModelsTest.kt` (carry-overs: the collection guard, Show all, the stable keys, one progress per farm id). There are five goldens. None draws a sprite, so nothing is scaled.

`EquipmentScreenTest` has 8 cases. (1) Each root row pushes its route (`currentRoute()`), five lists plus `equipment/compare`. (2) Ticking Galaxy Sword keeps the list; Back shows the root "Weapons, 1 / 62 owned". The row then opens `tab/Checklists/item/(W)4`, whose "Equipment details" opens `equipment/item/(W)4` with Owned ticked, and Owned toggles in place. (3) Official Cap's "Reward for: Ol' Mariner" pushes `tab/Checklists/achievement/ol-mariner` from the row page, and `tab/Explore/achievement/ol-mariner` from the Explore item page. (4) The fairy-box page shows the Combat Mastery note and no box; with mastery set, the box appears. (5) The `party-hat-red` row pushes `equipment/row/party-hat-red`. (6) On a fresh farm, Trinkets shows "Nothing matches", and its tap (Show all) brings the rows back with nothing written. (7) An unknown id or collection shows the bar alone. (8) The root, a list and an item page above them share one holder, and the page makes none.

The validate command passed locally: `BUILD SUCCESSFUL in 5m 59s`, then the four checks: `guidedata check ok: 79 files match MANIFEST.json`, `v4 id map and seed databases up to date`, `exit 0`.
