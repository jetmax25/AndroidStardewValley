# ASV-315: Build the Equipment root, the five collection lists and the item page

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-300, ASV-313 |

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

- [ ] `EquipmentScreenTest` (`RoomTestDb`): root rows push their lists (`currentRoute()`); tick Galaxy Sword in Weapons → Back → root "1 / 62 owned"; Galaxy Sword's row opens `item/(W)4`, whose "Equipment details" opens `equipment/item/(W)4` with Owned ticked; a hat page's "Reward for" row pushes `achievement/<id>`; a trinket page without Combat Mastery shows "Trinkets drop once the Combat Mastery perk is claimed." and no box; a party hat (no item) row pushes `equipment/row/<slug>`.
- [ ] Goldens `equipment_root_light`, `equipment_weapons_{light,dark}`, `equipment_page_weapon_light`, `equipment_page_hat_light`.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| | |

## Close-out

(Implementer fills.) Files: `…/ui/equipment/{EquipmentRootScreen,EquipmentListScreen,EquipmentPageScreen}.kt` (new), `…/ui/equipment/EquipmentRoutes.kt`; tests `test/…/ui/equipment/{EquipmentScreenTest,EquipmentScreenshotTest}.kt`, goldens. About 500 lines.
