# ASV-533: Decide the spouse-only heart event from the write player, and put the friendship writes under a process-wide lock (BACKLOG 13.3.1, 13.3.2, 12.1 part)

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | — |

**Backlog:** `docs/sprints/BACKLOG.md` 13.3.1, 13.3.2, and the `ui/villagers/FriendshipEdits.kt` (`FriendshipEditorEdits`) part of 12.1 (deleted from the backlog by the sprint-7 plan; 12.1's other five files are ASV-535).
**Parity row:** `docs/parity/MATRIX.md` → Villagers (friendship, heart events): fixes on ticked rows
**iOS reference (at `034ccf35`):**
- `Packages/EventsFeature/Sources/EventsFeature/EventsViewModel.swift:77-78` (`reload()` reads `spouseID` through the co-op-scoped tracker: the viewed player's `spouse` row), `:121-127` (`lockReason`: a `spouseOnly` event is locked unless `event.villagerID == spouseID`), `:129-131` (`canTick`), `:180-184` (`toggle`: `guard canTick(event)`, then `progress.toggleVillagerEvent(id:)`, then `reload()`), the class on `@MainActor` (`:6`).
- `StardewValleyGuide/StardewValleyGuide/SwiftData/SDTrackerProgressService.swift:174-189` (`farmhandID()`: the player every read and every write of the store resolves when it runs) and `:192-194` (`rowPlayer`, per-player domains); `Packages/FarmStorage/Sources/FarmStorage/ProgressScope.swift:63` (`"spouse": .perPlayer`). On iOS the spouse the gate reads and the row the tick writes are therefore the same player's, read in one main-actor turn; `Packages/AppShell/Sources/AppShell/AppShellCoop.swift:214` (`reloadForPlayerSwitch`) rebuilds the screen on a switch before any later tap.
- `Packages/VillagersFeature/Sources/VillagersFeature/VillagerRelationshipModel.swift:96-101` (`togglePartner`: `friendship.setSpouse(isPartner ? nil : villagerID)`, read and write in one main-actor turn); `Packages/FarmStorage/Sources/FarmStorage/Friendship.swift:36-38` (`setSpouse`).
- iOS test whose rule this keeps: `Packages/EventsFeature/Tests/EventsFeatureTests/HeartEventGatingTests.swift:74` (`testAFourteenHeartEventIsTickableOnlyForThePartnerUnlessTicked`, ported by S3; it stays green unchanged and is re-pinned over Room below).

## Scope

- **13.3.1** `…/villagers/HeartEventsModel.kt` `toggle` (`:213-217` on `c3204d5b`: `val now = state.first()`, then `toggleSeen(current.id) { seen -> now.canTick(current.copy(isSeen = seen)) }`) decides the G2 spouse gate from `now.spouseId`, the **drawn** player's spouse, while `HeartEventProgress.toggleIf` (`…/villagers/HeartEventProgress.kt:47-48`) writes for `writePlayer()`, the player viewed when the write runs. Just after a host-to-farmhand switch a 14-heart event can be ticked for a farmhand who is not that villager's spouse. Port iOS's rule (the gate and the write are the same player's):
  - `HeartEventProgress.toggleIf` resolves the write player once, reads that player's `spouse` row (`TrackerDomains.SPOUSE`, entity `FriendshipProgress.SPOUSE_ENTRY_ID`) fresh, and hands both the stored seen flag and that spouse id to `allow` (`allow: (seen: Boolean, spouseId: String?) -> Boolean`). The spouse read and the toggle run under `FriendshipProgress.lockFor(farmId, player)` (below), so a partner change made on another screen cannot land between them.
  - `HeartEventsModel.toggle` checks `canTick` against a state whose `spouseId` is the one handed in (`now.copy(spouseId = spouse).canTick(current.copy(isSeen = seen))`), never the drawn one. The island gate (G3) stays the farm's (`gingerIslandUnlocked` is per farm). The `@VisibleForTesting` seam constructor (`:162-178`) reads `spouseId.first()` for its `allow` call, so `HeartEventsModelTest` keeps its cases unchanged.
- **13.3.2** `…/villagers/FriendshipProgress.kt` `togglePartner` (`:59-64`: `currentSpouseId(player)` then `store.setText(…)`, no lock, no transaction). Add a process-wide lock map in the companion, `internal fun lockFor(farmId: Long, playerId: String): Mutex` (the `SkillsProgress.lockFor` shape, `…/skills/SkillsProgress.kt:193-196`), and run `togglePartner`, `setSpouse` (`:52-53`), `setHearts` (`:78-82`, reads the spouse for the cap) and `setDating` (`:91-96`, reads the spouse for its gate) under `lockFor(farmId, player)`, each deciding from a read inside it. A double tap from "no partner" ends with no partner, as iOS's two main-actor toggles do. `logGift` keeps its own `giftLock` (`:191`).
- **13.3.2** `…/ui/villagers/FriendshipEdits.kt:22-33`: delete `FriendshipTalkedToggles` and its KDoc. Its `Mutex` (`:29`) is redundant: `FriendshipListModel.toggleTalked` (`…/villagers/FriendshipListModel.kt:248-254`) ends in `FriendshipProgress.toggleTalked` (`:107-108`), one `FarmStore.toggleCompleted` whose read and write are one Room transaction (`…/farm/FarmStore.kt:204-205`). `…/ui/villagers/FriendshipScreen.kt:83, 95` call `model.toggleTalked(id)` inside `launchEdit` directly; the KDoc at `:56` drops the class name.
- **12.1 (this part)** `…/ui/villagers/FriendshipEdits.kt` `FriendshipEditorEdits` (`:50-118`): its tap-order lock (`private val lock = Mutex()`, `:55`) is per instance, so a villager page open on two tabs (two instances, DECISIONS A18) orders its writes separately. Move it to a process-wide map in the class's companion keyed by farm id and villager id (`editLockFor(farmId, villagerId)`; `FriendshipEditorModel` exposes both), keeping the FIFO order and the KDoc's rules (`:35-49`) otherwise. The editor lock is always taken outside `FriendshipProgress.lockFor`, never the other way round, so the two never deadlock; the KDoc says so.

## Out of scope

- Making the villager write player required (13.3.4): ASV-534, after this ticket in the same files.
- `giftLock` per farm and player (on no row: one lock for every farm, coarse but not lossy). Checked at the sprint-7a gate review: a `logGift` and a `togglePartner` on the same farm and player do not commute (`logGift` reads the spouse row, `FriendshipProgress.kt:131` `canGift(isPartner)`), but every interleaving equals one serial order: `togglePartner` reads no gift row, and `logGift`'s read and write both run under `giftLock`, so an interleaving is `logGift` then `togglePartner`. The one global lock loses nothing. No ticket and no BACKLOG row.
- Adding the new lock maps to `RoomTestDb`'s teardown check: ASV-525 adds the check, ASV-534 adds these maps to it.

**Files:** `…/villagers/HeartEventsModel.kt`, `…/villagers/HeartEventProgress.kt`, `…/villagers/FriendshipProgress.kt`, `…/ui/villagers/FriendshipEdits.kt`, `…/ui/villagers/FriendshipScreen.kt`; tests `test/…/villagers/HeartEventsModelRoomTest.kt`, `test/…/villagers/FriendshipProgressTest.kt`, `test/…/villagers/FriendshipListModelTest.kt`, `test/…/ui/villagers/FriendshipEditsTest.kt` (new). No golden. About 330 lines (about 90 main, 240 tests).

## Acceptance criteria

- [ ] `HeartEventsModelRoomTest.aSpouseOnlyEvent_afterASwitch_isDecidedForTheWritePlayer` (deterministic, no timing): the host's spouse is Abigail, the farmhand Sam has none; the model is built for the host and its state drawn, then the `writePlayer` lambda is switched to return Sam (the switch lands); `toggle(Abigail's 14-heart event)` returns false, Sam's `villagerEventIds` row for it is absent and the host's rows are untouched. A second case first sets Sam's spouse to Abigail: the tick lands on Sam's row. On the old `toggle` (drawn spouse) the first case writes Sam's row (recorded).
- [ ] `HeartEventsModelRoomTest.aSpouseOnlyEvent_followsTheSpouseOfOneFarm` (no co-op): iOS `testAFourteenHeartEventIsTickableOnlyForThePartnerUnlessTicked` over Room: locked with no spouse and with another spouse, tickable once Abigail is the spouse, untickable after the spouse is cleared. Every existing `HeartEventsModelTest` case green and unchanged.
- [ ] `FriendshipProgressTest.twoPartnerTogglesOnTwoThreads_endWithNoPartner`: two `FriendshipProgress` instances of one farm and player over a `FarmStore` built with `io = Dispatchers.IO` on a database the test opens itself, each `togglePartner("Abigail")` once on its own thread; a Room query callback holds each spouse read until both have read (the gate of `HeartEventsModelRoomTest.twoTogglesOnTwoThreadsEndWhereTheyBegan`, `:176`); the stored spouse ends null. With the lock removed it ends `"Abigail"` (recorded).
- [ ] `FriendshipProgressTest.aPartnerClearAndASpouseOnlyTick_onTwoThreads_neverLeaveTheEventSeenWithNoSpouse`: one thread clears Abigail as partner while the other ticks her 14-heart event through `HeartEventProgress.toggleIf`, gated so both have started; repeated 50 times, the event is never left seen while the spouse is null after a run in which the clear's read came first (recorded with the lock removed).
- [ ] `FriendshipListModelTest.twoTalkedTogglesOnTwoThreads_endWhereTheyBegan`: two `FriendshipListModel`s of one farm toggle one villager's talked-to box once each on two real threads with a gate; the box ends unticked with `FriendshipTalkedToggles` deleted (the Room transaction is the lock).
- [ ] `FriendshipEditsTest.twoEditorsOfOneVillager_writeInTapOrder`: two `FriendshipEditorEdits` over two `FriendshipEditorModel`s of one farm and villager, each on its own scope over `Dispatchers.IO`; the first one's write is held by a gate while the second taps; the store ends on the second (last) tap's hearts. With the per-instance lock it ends on the first (recorded).
- [ ] `grep -rn "FriendshipTalkedToggles" app/src` finds nothing.
- [ ] Every race test runs its writers on two real threads, never on `RoomTestDb.io` (one thread; sprint-6a LANES rule 2).
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| (Plan) Ports no iOS code line for line (backlog follow-up); the rule kept is iOS's, about 30 iOS lines read (`EventsViewModel.swift:77-78, 121-131, 180-184`, `VillagerRelationshipModel.swift:96-101`). No iOS test is newly ported: `HeartEventGatingTests.swift` was ported by S3 and stays green. | Budget (PROCESS practice): far under 500. |
| (Plan) The spouse gate reads the write player's spouse in `HeartEventProgress.toggleIf` under `FriendshipProgress.lockFor`, not inside `FarmStore.toggleCompletedIf`'s transaction. | `FarmStore.toggleCompletedIf` is ASV-532's in sprint 7a (13.1.6); the lock makes the spouse read and the toggle one step for every Android writer of `spouse` except the save import, which writes inside its own transaction and is truth (6b README decision 11). |
| (Plan) `FriendshipEditorEdits`' lock is keyed by farm and villager, not by player. | The write player is resolved inside the write (DECISIONS A20), after the lock is taken; keying on the farm is coarser but never lossy (the argument of BACKLOG 12.1's note on `PerfectionListModels.toggleLock`). |
| (Plan) `FriendshipTalkedToggles` is deleted, not moved. | BACKLOG 12.1 sprint-6a note and 13.3.2: `toggleTalked` is one Room transaction; LANES rule 2 (no dead lock code). |

## Close-out

(Implementer fills.)
