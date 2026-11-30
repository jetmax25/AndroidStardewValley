# ASV-201: Build the Community Center rooms, bundles and slot choices over the farm's progress

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | — (S2 ASV-123 merged) |

**Parity row:** `docs/parity/MATRIX.md` → Community Center (remixed, Joja, shopping list, slots)
**iOS reference (at `034ccf35`):** `Packages/CommunityCenterFeature/Sources/CommunityCenterFeature/CommunityCenterModels.swift:9-229` (`Room`, `CommunityCenterBundle`, `BundleItem`, `numItemsCompleted`, `pickNote`, `init(remixed:)`, `init(standard:)`); `CommunityCenterViewModel.swift:46-121` (`isRemixed`, `rooms`, `currentPlacement`, `changeOptions`, `choose`, `itemID(of:)`, `bundle(id:)`), `:211-219` (`toggleItem`); `CommunityCenterRemix.swift:9-101` (`ccRemix`, `ccRemixed`, `CommunityCenterRemixKeys`, `CommunityCenterSlotResolver.changeOptions` `83-89`); tests `CommunityCenterRemixTests.swift`, `CommunityCenterRemixCompletionTests.swift`, `CommunityCenterFeatureTests.swift`.

## Scope

- `…/checklists/communitycenter/CommunityCenterRooms.kt` (new), over `FarmStore`, `GuideData` and ASV-123's `CommunityCenterSlots` helpers:
  - `rooms(farm): Flow<List<CcRoom>>`: standard farm = the 31 standard bundles in ASV-123's record order, grouped by room; remixed farm (`FarmContext.remixedBundles` and `BundleSlots.json` not empty) = one bundle per slot from `CommunityCenterSlotResolver.placement` over `ccRemix` `slot.<slotId>`, rooms in record order then any only `BundleSlots.json` has, each room's bundles in slot order, an empty room left out, reward from the record or the table's `roomReward` (iOS `rooms`, `58-84`). Empty on the Joja route is **not** applied here (ASV-203/213 switch the screen).
  - `CcBundle`: id (stable across re-reads), name, `bundleId`, `slotId` (null on standard), `needed` (standard `needed`; remixed-only `min(needed, itemPickCount ?: needed)`), `itemPickCount`, items, `completedCount` (an `alternativeGroup` counts once), `isCompleted`, `pickNote` ("The game uses N of these" when `itemPickCount` is set).
  - `CcItem`: name, quantity, `displayLabel` ("Parsnip ×5" when quantity > 1), item id (row's, else by name through the item graph; null for money rows), seasons, guide (non-empty lines joined by newline), `travelingMerchant`, `alternativeGroup`, `key: CcKey` (ASV-123's: `ccStandard` for a standard bundle's row, `ccRemixed` for a remixed-only bundle's row, `<bundleId>.<itemId ?: name>` with `#n` for a repeat), `isCompleted`.
  - `changeOptions(farm, slotId)`: the slot's options in table order less those a sibling slot holds, each `(bundleId, name, isChosen)`; empty on a standard farm and for a slot with one option (iOS `92-98`, resolver `83-89`). Add `changeOptions(slotId, placement)` to `CommunityCenterSlotResolver` in `farm/CommunityCenterSlots.kt`.
  - `choose(farm, slotId, bundleId): Boolean`: writes `ccRemix` / `slot.<slotId>` = bundle id through `FarmStore.setText`, only when it is one of `changeOptions`; check-offs untouched (iOS `100-110`).
  - `toggle(farm, item)`: `FarmStore.toggleCompleted(item.key)` (ASV-123's one-transaction flip).
- Persisted names unchanged: `ccStandard`, `ccRemixed`, `ccRemix` (`slot.<slotId>`), ASV-008 keys.

Files: `…/checklists/communitycenter/CommunityCenterRooms.kt`, `…/farm/CommunityCenterSlots.kt` (resolver `changeOptions` only), `test/…/checklists/communitycenter/CommunityCenterRoomsTest.kt`.

## Out of scope

- Sort, season filter, search, display options (ASV-202). Joja (ASV-203). Shopping list (ASV-204). Any UI. The check-off sound and review prompt (S8).

## Acceptance criteria

- [ ] `CommunityCenterRoomsTest` (Robolectric, in-memory Room, real `guidedata/` tables):
  - a standard farm lists 31 bundles over the standard rooms; Spring Crops Bundle holds Parsnip `(O)24` with key `ccStandard` / `spring-crops-bundle.(O)24`; `construction-bundle.(O)388#2` ("More Wood") is its own row;
  - a remixed farm with no choices shows `chefs-bundle` in `bulletin-board-1` (its `standardBundleId`); `changeOptions` for that slot is its 11 `remixOptionIds` less any a sibling slot holds (computed from `BundleSlots.json`, not a literal); `choose(…, "spirits-eve-bundle")` writes `ccRemix` / `slot.bulletin-board-1` = `spirits-eve-bundle` and the room now shows it; choosing an id not in the options writes nothing and returns false;
  - toggling a row of a remixed-only bundle writes `ccRemixed` / `<bundleId>.<itemId>`; switching the slot back and forth keeps that check;
  - alternative groups: two checked rows of one `alternativeGroup` count as one; `remixed-adventurers-bundle` needs `min(2, 4)` = 2 (from `Bundles.json`);
  - `pickNote` is set exactly for bundles with `itemPickCount` (count from the table).
- [ ] Ports the iOS cases of `CommunityCenterRemixTests` / `CommunityCenterRemixCompletionTests` that test `rooms`, `changeOptions`, `choose` and completion (names listed in Close-out).
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Built beside `CommunityCenterSlots` (ASV-123) rather than inside it; only the resolver gains `changeOptions`. | ASV-123 is merged and used by Today and item detail; the screen model needs more fields (quantity, seasons, guide, slot id) than its `ChecklistSlot`. |
| A standard bundle missing from the farm's records (iOS `init(standard:)`) does not arise on Android: `ccStandard` rows are keyed from the table, so every standard bundle always has its rows. | Android has no per-farm record copy (ASV-006/008). |

## Close-out

(Implementer fills.)
