# ASV-123: Read the farm's open Community Center bundle slots

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-120 |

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

- [ ] `CommunityCenterSlotsTest` (Robolectric + in-memory Room, real tables):
  - a new standard farm has 0 completed slots, and `openBundleSlots` lists Parsnip (`(O)24`) under "Spring Crops Bundle";
  - checking `spring-crops-bundle.(O)24` (the ASV-008 key) removes Parsnip from `openBundleSlots`; completing a bundle removes all its items;
  - the Joja route gives no slots;
  - a remixed farm with no stored choices shows each slot's standard bundle where it is an option (`CommunityCenterRemix.swift:62-66`), and a stored valid choice replaces it; an invalid stored choice is ignored;
  - `forageRecord` for Wild Horseradish (`(O)16`) is `ccStandard` / `spring-foraging-bundle.(O)16` ("Spring Foraging Bundle"); the **same** key on a remixed farm and on a Joja farm (a Joja farm keeps forage boxes);
  - `standardRecords` on a remixed farm and on a Joja farm still list Parsnip in "Spring Crops Bundle" with key `ccStandard` / `spring-crops-bundle.(O)24`, never a `ccRemixed` key;
  - the count of open slots with `travelingMerchant` on a new standard farm equals the count computed from `Bundles.json` (test computes it from the table, not a literal).
- [ ] Ports the placement cases of iOS `CommunityCenterRemixTests.swift` that test `CommunityCenterSlotResolver`.
- [ ] Validate command green; CI green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out

(Implementer fills.)
