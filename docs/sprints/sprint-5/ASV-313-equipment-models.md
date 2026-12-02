# ASV-313: Port the Equipment root, collection list and item page models

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-312 |

**Parity row:** `docs/parity/MATRIX.md` → Equipment (+ compare weapons)
**iOS reference (at `034ccf35`):** `Packages/EquipmentFeature/Sources/EquipmentFeature/EquipmentViewModels.swift:38-42` (root: five collections + "Compare weapons" with no subtitle), 54-56 (saved: sort, show-completed, `relevantNow`), 106-120 (box toggles owned; row opens the item when it resolves, else the row's page), 275-280 and 331 (page: "Owned" row, or a card "Can be had once Ginger Island is unlocked." / "Trinkets drop once the Combat Mastery perk is claimed."), 341-364 (plank "Achievement" with "Reward for: X" rows; plank "Stats": weapon summary + 6 stats + Knockback when non-zero + special, ring effect, boots "Defense: n" / "Immunity: n", trinket "Re-forging changes: x" / "Best: y", hats none; plank "Where to find"); `EquipmentFeature.swift:137-151, 173-177` (reload on appear and farm change); `EquipmentViews.swift:225-255` (page order); tests `EquipmentViewModelTests.swift`.

## Scope

Under `…/equipment/`:

- `EquipmentSource.kt`: one source per screen group (A14) over `EquipmentProgress`, `FarmContext.gingerIslandUnlocked` and the `combat` mastery flag; follows a farm switch.
- `EquipmentRootModel.kt`: rows (title, "N / M owned"), then "Compare weapons"; opens `equipment/list/{collection}` and `equipment/compare`.
- `EquipmentListModel.kt`: tracker rows per collection (sections for weapons, badges, relevant, toggleable), list id and placeholder, plank "Owned"; row tap → `openItem(itemId)` when the item resolves, else `equipment/row/{rowId}`.
- `EquipmentPageModel.kt`: by row id or by item id (`rowId(forItem)`, ASV-300's `equipment/item/{itemId}`): title, Owned row or the why-no-box card, Achievement plank (opens `achievement/{id}`), Stats, Where to find; `null` when nothing resolves.

## Out of scope

- Comparison (ASV-314). Screens (ASV-315).

## Acceptance criteria

- [ ] `EquipmentModelsTest`: ports `testAHatNamedByAnAchievementHasARewardRowThatRoutesToIt`, `testAHatNamedByTwoAchievementsHasTwoRows`, `testAHatNamedByNoAchievementHasNoRow`, `testARowOpensItsItemThroughOpenItemAndARowWithNoItemItsPage`, `testThePageStatesTheWeaponsStatsAndSources` (cite names); a trinket page on a farm without Combat Mastery has the card and no Owned row.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| | |

## Close-out

(Implementer fills.) Files: `…/equipment/{EquipmentSource,EquipmentRootModel,EquipmentListModel,EquipmentPageModel}.kt` (new); tests under `test/…/equipment/`. About 450 lines.
