# ASV-300: Bind the sprint-5 rows, every-tab pages, search kinds and "Equipment details" in the Checklists nav graph

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | — (S4 ASV-200, ASV-240 merged) |

**Parity row:** `docs/parity/MATRIX.md` → Monsters + eradication, Perfection calculator, Skills, Achievements, Equipment (routing for all five)
**iOS reference (at `034ccf35`):** `Packages/AppShell/Sources/AppShell/AppShellCoordinator.swift` — hub rows 230 (Monsters), 235 (Perfection), 237 (Skills), 239 (Achievements), 241 (Equipment); builders 546-569 (Monsters), 917-938 (Skills), 987-1013 (Equipment; "Reward for" → achievement page 1003-1010), 1028-1056 (Achievements), 1127 and routes 1174-1193 (Perfection); `openSearchResult` 2155-2160 (`.monster` → detail, unknown id → root), 2204-2210 (`.skill` → the skill's page, a profession → its skill's page, unknown → root), 2217-2222 (`.achievement` → page, unknown → list); `domainDetail` Equipment 2400-2405 with `EquipmentFeature.swift:127-134` (`rowID(forItem:)`).

**The only S5 edit of `ui/checklists/ChecklistsNavGraph.kt` and `ui/search/SearchRouting.kt`** (ASV-330 and ASV-339 follow, LANES). No shell or `ShellHubs.kt` edit: the five hub rows already exist (`ShellHubs.kt:104-110`) and route to `tab/Checklists/<slug>` (`ChecklistsNavGraph.kt:126-132`), today Coming soon (`:164`).

## Scope

- `ui/checklists/ChecklistsNavGraph.kt`:
  - `checklistsTabDestinations`: Monsters, Perfection, Skills, Achievements and Equipment call their route files; the `else -> ComingSoonScreen` branch goes (the `when` becomes exhaustive).
  - `checklistDestinations(tab, …)` also calls the every-tab registrations below.
  - `ChecklistsRoutes.searchRoute`: `MONSTER` → `monster/{id}` (id from `MonsterSearchProvider`'s entity id, `search/providers/MonsterSearchProvider.kt:13-42`), `SKILL` → `skill/{id}` with the entity id's tail as is (`farming` or `profession.tiller`; the page resolves a profession to its skill, because `SkillsSearchProvider.skillId()` is `suspend`), `ACHIEVEMENT` → `achievement/{id}`.
  - `ChecklistsRoutes.domainRoute`: `ItemDetailStrings.DOMAIN_EQUIPMENT` (`itemdetail/ItemDetailStrings.kt:76`) → `equipment/item/{itemId}`; the page resolves the item to its row (iOS `rowID(forItem:)`).
- New route files, each registering its routes with `ComingSoonScreen` naming the feature until its screen ticket (which then edits only that file); builders tab-prefixed, arguments `Uri.encode`d, pushed with `ChecklistsDependencies.push(route)`:
  - `ui/monsters/MonstersRoutes.kt`: Checklists-only `monsters`, `monsters/goals`, `monsters/list`; every-tab `monster/{id}`.
  - `ui/skills/SkillsRoutes.kt`: Checklists-only `skills`, `skills/mastery`; every-tab `skill/{id}`.
  - `ui/achievements/AchievementsRoutes.kt`: Checklists-only `achievements`; every-tab `achievement/{id}`.
  - `ui/equipment/EquipmentRoutes.kt`: Checklists-only `equipment`, `equipment/list/{collection}`, `equipment/row/{rowId}`, `equipment/compare`; every-tab `equipment/item/{itemId}`.
  - `ui/perfection/PerfectionRoutes.kt`: Checklists-only `perfection`, `perfection/stardrops`, `perfection/shipping`.
- `ui/search/SearchRouting.kt`: remove the dead `BUNDLE` and `MUSEUM` Coming soon branches of `comingSoonFeature` (BACKLOG 9.1.5 first half: no result reaches them since ASV-200; they become `null` with the item kinds), keeping the `when` exhaustive. The English domain-name match (9.1.5 second half) stays for S9.
- `test/…/ui/search/SearchRoutingTest.kt`: only the MONSTER, SKILL, ACHIEVEMENT, BUNDLE and MUSEUM rows of its kind table change.

## Out of scope

- Screens (ASV-303…321). Checklists-only routes stay off other tabs: every page a screen on another tab can push is in the every-tab list above (PROCESS screen rules; 9.1.1). The S4 pages of 9.1.1 are ASV-330.
- Cave Guide floor links from the monster page (S7).

## Acceptance criteria

- [ ] New `test/…/ui/checklists/SprintFiveRoutesTest.kt` (Robolectric, `RoomTestDb`): the five hub rows open `tab/Checklists/{monsters,perfection,skills,achievements,equipment}`, asserted with `ShellNavigator.currentRoute()` and never screen text (so no screen ticket edits it); `monster/green-slime`, `skill/farming`, `achievement/greenhorn`, `equipment/item/(W)4` (Galaxy Sword's item id, read from `Weapons.json`) push on the Today, Explore and Farm tabs.
- [ ] Same test: search results `monster:green-slime`, `skill:farming`, `skill:profession.tiller`, `achievement:greenhorn` open `monster/green-slime`, `skill/farming`, `skill/profession.tiller`, `achievement/greenhorn` on the searched tab; the item page of Galaxy Sword → "Equipment details" opens `equipment/item/(W)4`.
- [ ] `SearchRoutingTest` changed only in the five kind rows above; `ChecklistsNavGraphTest`, `PartBChecklistsRoutesTest`, `ShellHubsTest`, `ShellActivityTest` and every `shell_*` golden green and unchanged.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Equipment's item route takes the item id and resolves the row in the page (not in `domainRoute`). | `domainRoute` is synchronous and table-free (ASV-240's Books note); iOS resolves by table lookup (`EquipmentFeature.swift:127-134`). |
| `skill/{id}` accepts a `profession.<id>` tail. | Same reason: `SkillsSearchProvider.skillId()` is `suspend`; iOS opens the profession's skill page (2204-2210). |

## Close-out

(Implementer fills.) Files: `…/ui/checklists/ChecklistsNavGraph.kt`, `…/ui/search/SearchRouting.kt`; new `…/ui/{monsters/MonstersRoutes,skills/SkillsRoutes,achievements/AchievementsRoutes,equipment/EquipmentRoutes,perfection/PerfectionRoutes}.kt`; tests new `test/…/ui/checklists/SprintFiveRoutesTest.kt`, updated `test/…/ui/search/SearchRoutingTest.kt`. About 400 lines.
