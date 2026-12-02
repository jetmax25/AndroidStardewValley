# ASV-300: Bind the sprint-5 rows, every-tab pages, search kinds and "Equipment details" in the Checklists nav graph

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | — (S4 ASV-200, ASV-240 merged) |

**Parity row:** `docs/parity/MATRIX.md` → Monsters + eradication, Perfection calculator, Skills, Achievements, Equipment (routing for all five)
**iOS reference (at `034ccf35`):** `Packages/AppShell/Sources/AppShell/AppShellCoordinator.swift` — hub rows 230 (Monsters), 235 (Perfection), 237 (Skills), 239 (Achievements), 241 (Equipment); builders 546-569 (Monsters), 917-938 (Skills), 987-1013 (Equipment; "Reward for" → achievement page 1003-1010), 1028-1056 (Achievements), 1127 and routes 1174-1193 (Perfection); `openSearchResult` 2155-2160 (`.monster` → detail, unknown id → root), 2204-2210 (`.skill` → the skill's page, a profession → its skill's page, unknown → root), 2217-2222 (`.achievement` → page, unknown → list); `domainDetail` Equipment 2400-2405 with `EquipmentFeature.swift:127-134` (`rowID(forItem:)`).

**The only S5 edit of `ui/search/SearchRouting.kt`, and the first of `ui/checklists/ChecklistsNavGraph.kt`** (ASV-330 and ASV-339 follow, LANES). No shell or `ShellHubs.kt` edit: the five hub rows already exist (`ShellHubs.kt:104-110`) and route to `tab/Checklists/<slug>` (`ChecklistsNavGraph.kt:126-132`), today Coming soon (`:164`).

## Scope

- `ui/checklists/ChecklistsNavGraph.kt`:
  - `checklistsTabDestinations`: Monsters, Perfection, Skills, Achievements and Equipment call their route files; the `else -> ComingSoonScreen` branch goes (the `when` becomes exhaustive).
  - `checklistDestinations(tab, …)` also calls the every-tab registrations below.
  - `ChecklistsRoutes.searchRoute`: `MONSTER` → `monster/{id}` (id from `MonsterSearchProvider`'s entity id, `search/providers/MonsterSearchProvider.kt:13-42`), `SKILL` → `skill/{id}` with the entity id's tail as is (`farming` or `profession.tiller`; the page resolves a profession to its skill, because `SkillsSearchProvider.skillId()` is `suspend`), `ACHIEVEMENT` → `achievement/{id}`.
  - `ChecklistsRoutes.domainRoute`: `ItemDetailStrings.DOMAIN_EQUIPMENT` (`itemdetail/ItemDetailStrings.kt:76`) → `equipment/item/{itemId}`; the page resolves the item to its row (iOS `rowID(forItem:)`).
- New route files, each registering its routes with `ComingSoonScreen` naming the feature until its screen ticket (which then edits only that file). Each file has two functions, as the S4 route files: `<feature>TabDestinations(deps)` (Checklists tab only) and `<feature>Destinations(tab, deps)` (every tab). Builders tab-prefixed, arguments `Uri.encode`d, pushed with `ChecklistsDependencies.push(route)`:
  - `ui/monsters/MonstersRoutes.kt`: `monstersTabDestinations`: `monsters`, `monsters/goals`, `monsters/list`; `monstersDestinations`: `monster/{id}`.
  - `ui/skills/SkillsRoutes.kt`: `skillsTabDestinations`: `skills`, `skills/mastery`; `skillsDestinations`: `skill/{id}`.
  - `ui/achievements/AchievementsRoutes.kt`: `achievementsTabDestinations`: `achievements`; `achievementsDestinations`: `achievement/{id}`.
  - `ui/equipment/EquipmentRoutes.kt`: `equipmentTabDestinations`: `equipment`, `equipment/list/{collection}`, `equipment/row/{rowId}`, `equipment/compare`; `equipmentDestinations`: `equipment/item/{itemId}`.
  - `ui/perfection/PerfectionRoutes.kt`: `perfectionTabDestinations`: `perfection`, `perfection/stardrops`, `perfection/shipping` (ASV-320 wraps them in the group graph); no every-tab route.
- `ui/search/SearchRouting.kt` `comingSoonFeature`: BUNDLE and MUSEUM (dead since ASV-200, BACKLOG 9.1.5 first half) and MONSTER, SKILL, ACHIEVEMENT (dead once `searchRoute` routes them) return `null` with the item kinds; the `when` stays exhaustive. The English domain-name match (9.1.5 second half) stays for S9.
- Existing tests S5 would break, moved off the features S5 ships (LANES "Routing tests"):
  - `test/…/ui/checklists/ChecklistsNavGraphTest.kt:224-225`: "Equipment details" now maps to `equipment/item/(O)24`; the case asserts it, and keeps "Crops", "Crops details", "Books details" (an item that is no book) null.
  - `test/…/ui/search/SearchRoutingTest.kt:76-85` (`…_andAMonsterStillOpensComingSoon`): the Coming soon half uses SHOP (`ComingSoon("Shops")`, still Coming soon after S5); renamed `…_andAShopStillOpensComingSoon`; MONSTER, SKILL, ACHIEVEMENT get `Route` rows in the kind table.
  - `app/src/testDebug/…/ui/shell/ShellActivityTest.kt:152-157` (`hubRow_opensComingSoonNamingTheFeature_andBackReturnsToTheHub`): uses a hub row still Coming soon after S5 (the Farm hub's "Notes & To-dos"), so ASV-315 never breaks it.

## Out of scope

- Screens (ASV-303…321). Checklists-only routes stay off other tabs: every page a screen on another tab can push is in the every-tab list above (PROCESS screen rules; 9.1.1). The S4 pages of 9.1.1 are ASV-330.
- Cave Guide floor links from the monster page (S7).

## Acceptance criteria

- [x] New `test/…/ui/checklists/SprintFiveRoutesTest.kt` (Robolectric, `RoomTestDb`): the five hub rows open `tab/Checklists/{monsters,perfection,skills,achievements,equipment}`, asserted with `ShellNavigator.currentRoute()` and never screen text (so no screen ticket edits it); `monster/green-slime`, `skill/farming`, `achievement/greenhorn`, `equipment/item/(W)4` (Galaxy Sword's item id, read from `Weapons.json`) push on the Today, Explore and Farm tabs, and each lands on its own destination pattern (`currentBackStackEntry.destination.route`), not on a Checklists-only one.
- [x] Same test: search results `monster:green-slime`, `skill:farming`, `skill:profession.tiller`, `achievement:greenhorn` open `monster/green-slime`, `skill/farming`, `skill/profession.tiller`, `achievement/greenhorn` on the searched tab; the item page of Galaxy Sword → "Equipment details" opens `equipment/item/(W)4`.
- [x] `SearchRoutingTest`: `comingSoonFeature` is null for BUNDLE, MUSEUM, MONSTER, SKILL, ACHIEVEMENT; SHOP still opens Coming soon "Shops".
- [x] `ChecklistsNavGraphTest` and `ShellActivityTest` changed only in the two cases above; `PartBChecklistsRoutesTest`, `ShellHubsTest` and every `shell_*` golden green and unchanged.
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Equipment's item route takes the item id and resolves the row in the page (not in `domainRoute`). | `domainRoute` is synchronous and table-free (ASV-240's Books note); iOS resolves by table lookup (`EquipmentFeature.swift:127-134`). |
| `skill/{id}` accepts a `profession.<id>` tail. | Same reason: `SkillsSearchProvider.skillId()` is `suspend`; iOS opens the profession's skill page (2204-2210). |
| The three existing cases move to features still Coming soon after S5 (Shops, Notes & To-dos) or assert the new route. | A screen ticket must never break a routing test it does not own (S4 ASV-200 review, round 2; plan review of #154). |
| (Implementer) `searchRoute` passes the entity id with its kind's prefix dropped (`removePrefix`, a no-op when absent): an id without the prefix goes to the page whole, never to Coming soon. | `comingSoonFeature` is null for these kinds (the ticket), so `destination` must never get null from `searchRoute` for them; the every-tab page shows its own empty state for an id the tables do not hold (iOS falls back to the root, `2155-2160`, `2204-2222`, but the root is Checklists-only here; ASV-304), as `heartEventRoute` sends an unparsed id to its page. |
| (Implementer) Placeholders name the feature with `ChecklistsHubRoute.<row>.title` (no `<Feature>Strings` object). | The hub row's own words, one source; each screen ticket brings its own strings. |
| (Implementer) `PerfectionRoutes.kt` has only `perfectionTabDestinations` (no every-tab function). | The ticket lists no every-tab Perfection route; an empty function would be dead code. |
| (Implementer) `SearchRoutingTest` gains one case (`theRoutedChecklistsKinds_haveNoComingSoon`) for the acceptance box "null for BUNDLE, MUSEUM, MONSTER, SKILL, ACHIEVEMENT; SHOP still Shops". | The box needs direct evidence; the kind table only proves routing, not the null. |

## Close-out

Done. `SprintFiveRoutesTest` 6/6, `SearchRoutingTest` 8/8, `ChecklistsNavGraphTest` 8/8, `ShellActivityTest` 17/17, `PartBChecklistsRoutesTest` 7/7, `ShellHubsTest` 10/10 locally; validate command result in the PR. `ChecklistsNavGraph.kt`'s `else -> ComingSoonScreen` branch is gone (the `when` is exhaustive) and its `ComingSoonScreen` / `composable` imports with it; `comingSoonFeature` returns null for the five routed kinds. Files: `…/ui/checklists/ChecklistsNavGraph.kt`, `…/ui/search/SearchRouting.kt`; new `…/ui/{monsters/MonstersRoutes,skills/SkillsRoutes,achievements/AchievementsRoutes,equipment/EquipmentRoutes,perfection/PerfectionRoutes}.kt`; tests new `test/…/ui/checklists/SprintFiveRoutesTest.kt`, updated `test/…/ui/search/SearchRoutingTest.kt`, `test/…/ui/checklists/ChecklistsNavGraphTest.kt`, `app/src/testDebug/…/ui/shell/ShellActivityTest.kt`. About 450 lines.
