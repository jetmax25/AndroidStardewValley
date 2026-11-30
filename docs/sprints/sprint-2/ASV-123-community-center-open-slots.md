# ASV-123: Read the farm's open Community Center bundle slots

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | ASV-120 |

**Parity row:** `docs/parity/MATRIX.md` → Today (bundle items, Traveling Cart count, forage boxes) and Universal item detail (Community Center status rows)
**iOS reference (at `034ccf35`):** `Packages/AppShell/Sources/AppShell/AppShellCoordinator.swift:1880-1957` (`ChecklistSlot`, `communityCenterChecklistSlots`, `openBundleSlots`); `Packages/CommunityCenterFeature/Sources/CommunityCenterFeature/CommunityCenterViewModel.swift:46-88` (`isRemixed`, `rooms`, `currentPlacement`); `Packages/CommunityCenterFeature/Sources/CommunityCenterFeature/CommunityCenterRemix.swift:40-80` (`CommunityCenterSlotResolver.placement`); `AppShellCoordinator.swift:696-708` (`forageCheckOff`: the standard records, a Foraging bundle's first; "A Joja farm keeps its Community Center records"); Android keys: `tools/build_v4_id_map.py:181-190` (`<bundleId>.<itemId ?? name>`, `#n` for a repeat) and `farm/ProgressScope.kt` (`ccStandard`, `ccRemixed`, `ccRemix`).

## Scope

- `farm/CommunityCenterSlots.kt` (new), over `FarmStore` + `GuideData` (`bundles()`, `bundleSlots()`, `itemGraph()`):
  - `checklistSlots(farm)`: empty on the Joja route; standard farm: the 31 standard bundles' items in table order; remixed farm: one bundle per slot from `placement` (stored choice in `ccRemix` entity `slot.<slotId>` when it is one of the slot's options and not already held in the room, else the standard bundle, else the first free option), rooms in table order. Each slot: bundle id and name, room, item name, item id (row's, else the standard table's by name), `travelingMerchant`, completed (row key in `ccStandard`, or `ccRemixed` for a remixed-only bundle), bundle completed (`needed` items done).
  - `openBundleSlots(farm)`: slots of unfinished bundles not yet done, one per graph item, first occurrence wins, items the graph lacks left out (`openBundleSlots`, lines 1947-1957).
  - `standardRecords(farm)`: every record of the **31 standard bundles** (`Bundles.json` `variant == "standard"`, the iOS `communityCenterService.rooms()` records) with its `ccStandard` key (ASV-008 form) and done flag, **whatever the remix setting or route** (a Joja or remixed farm keeps its standard records, `AppShellCoordinator.swift:696-708`). Used by Today's forage boxes and item detail's status rows (ASV-133); not by `checklistSlots`.
  - `forageRecord(farm, itemId)`: over `standardRecords`: a record in a bundle whose name contains "Foraging" first, else the item's first standard record; null when none (iOS `forageCheckOff`, `:696-708`). Always a `ccStandard` key.
  - `toggle(farm, key)` writing through `FarmStore.setCompleted` (the only write).
- Keys are the ASV-008 keys; never a new key form.

Files: `app/src/main/java/com/pickledgames/stardewvalleyguide/farm/CommunityCenterSlots.kt`, `app/src/test/java/com/pickledgames/stardewvalleyguide/farm/CommunityCenterSlotsTest.kt`.

## Out of scope

- The Community Center screen, remix "Change" menu, shopping list, Joja projects (S4). The check-off sound and review prompt (S8).

## Acceptance criteria

- [x] `CommunityCenterSlotsTest` (Robolectric + in-memory Room, real tables):
  - a new standard farm has 0 completed slots, and `openBundleSlots` lists Parsnip (`(O)24`) under "Spring Crops Bundle";
  - checking `spring-crops-bundle.(O)24` (the ASV-008 key) removes Parsnip from `openBundleSlots`; completing a bundle removes all its items;
  - the Joja route gives no slots;
  - a remixed farm with no stored choices shows each slot's standard bundle where it is an option (`CommunityCenterRemix.swift:62-66`), and a stored valid choice replaces it; an invalid stored choice is ignored;
  - `forageRecord` for Wild Horseradish (`(O)16`) is `ccStandard` / `spring-foraging-bundle.(O)16` ("Spring Foraging Bundle"); the **same** key on a remixed farm and on a Joja farm (a Joja farm keeps forage boxes);
  - `standardRecords` on a remixed farm and on a Joja farm still list Parsnip in "Spring Crops Bundle" with key `ccStandard` / `spring-crops-bundle.(O)24`, never a `ccRemixed` key;
  - the count of open slots with `travelingMerchant` on a new standard farm equals the count computed from `Bundles.json` (test computes it from the table, not a literal).
- [x] Ports the placement cases of iOS `CommunityCenterRemixTests.swift` that test `CommunityCenterSlotResolver`.
- [x] Validate command green; CI green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Standard records, and a standard farm's checklist, are in iOS record order: room name, then bundle name, then item name (`SDCommunityCenterService.swift:28-36` at `034ccf35`), each key (with its `#n`) computed from table position before sorting. A remixed farm's rooms follow that room order, then any room only `BundleSlots.json` has; each room's slots in `inGameOrder`; a placed standard bundle's rows in record order, a remixed-only bundle's in table order. | Matches iOS, which lists its records sorted by name and builds the remixed rooms from the records' order (`CommunityCenterViewModel.rooms`); it decides which bundle Today shows an item under (Apple → Fodder, Pomegranate → Enchanter's, Purple Mushroom → Field Research). Corrected on review: the first cut used `Bundles.json` order. |
| A remixed-only bundle is complete at `min(needed, itemPickCount ?: needed)` checked slots, an `alternativeGroup` counting once; a standard bundle at `needed`. | iOS `CommunityCenterBundle.init(remixed:)` and `numItemsCompleted` (SVG-497). |
| `ccRemixed` keys use the same ASV-008 key function as `ccStandard` (`#n` for a repeat). | The ticket's "never a new key form"; the v4 id map writes `ccRemixed` rows with `cc_key`. No remixed bundle repeats a key today, so it equals iOS `CommunityCenterRemixKeys.item`. |
| A standard record's item id is the graph's item for the row's name, else the row's id; `forageRecord` matches on it. | iOS `forageCheckOff` matches `item(named: record.name)`; on the shipped table both give the same id for every standard row. |
| `ccRemix` is a constant on `CommunityCenterSlots` (`CC_REMIX`), not on `TrackerDomains`; a test pins it and `slot.<id>` as literals. | Only the ticket's files may change; the raw value is the one `ProgressScope` already classifies. |
| `toggle` flips the flag through a new `FarmStore.toggleCompleted`, which reads and writes in the DAO's one `writeSlots` transaction. Adds `farm/FarmStore.kt` to the ticket's files. | Review note 4: a separate read and write could lose a concurrent toggle; `FarmStore`'s write path is private, so the atomic flip has to live there. |
| The read functions take the farm's settings from the `StoredFarm` at call time; callers re-subscribe with `flatMapLatest` over `FarmStore.currentFarm()` (KDoc). | Review note 5; matches `FarmStore`'s snapshot `StoredFarm`. |
| API is Flow-based (`checklistSlots`, `openBundleSlots`, `standardRecords`, `forageRecord` take a `StoredFarm`); the placement resolver is a public pure `CommunityCenterSlotResolver` in the same file. | Matches `FarmStore`'s Flow API so Today and item detail update on a check-off; the resolver is reused by the S4 Community Center screen. |

## Close-out

- `farm/CommunityCenterSlots.kt`: `checklistSlots`, `openBundleSlots`, `standardRecords`, `forageRecord`, `toggle` (the only write, through `FarmStore.toggleCompleted`, one transaction), `CommunityCenterSlotResolver.placement`, and `recordKeys` (the ASV-008 key form).
- `CommunityCenterSlotsTest`: 18 tests (12 first cut, 6 added on review: iOS record order, Today's first bundle per item, frozen literals, remixed alternative groups, pick-count cap, atomic toggle) (Robolectric, in-memory Room, real `guidedata/` tables), all green; 4 are ports of iOS `CommunityCenterRemixTests` placement cases (unset default, saved choice moving a sibling, stale/duplicate choice, the real table never sharing a bundle in a room).
- Validate command green locally.
