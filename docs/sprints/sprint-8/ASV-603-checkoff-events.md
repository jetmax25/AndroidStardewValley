# ASV-603: Report check-offs from the farm store

| Status | Layer | Depends on |
|--------|-------|------------|
| done (#383) | data | — |

**Parity row:** `docs/parity/MATRIX.md` → Ads rules + UMP consent; Review prompt policy
**iOS reference (at `034ccf35`):** `Packages/AppShell/Sources/AppShell/CheckOffServices.swift`, `AppShellCoordinator.swift:1576` (gift); tests `Packages/AppShell/Tests/AppShellTests/{TrackerCheckOffTests,NotesTodosCheckOffTests}.swift`.

Paths: `…/` = `app/src/main/java/com/pickledgames/stardewvalleyguide/`; `test/…/` = `app/src/test/java/com/pickledgames/stardewvalleyguide/`.

## Scope

- `…/farm/FarmWrite.kt` and `…/farm/FarmStore.kt`: `val writes: SharedFlow<FarmWrite>`, emitted after the transaction commits (buffered, never suspends the writer):
  - `CheckOff(farmId, domain, entityId, playerId, checked, changed, completedMilestone)` from `setCompleted`, `toggleCompleted` and `toggleCompletedIf` (only when it wrote). `changed` compares with the value read in the same transaction; for the to-do domain, checked over checked counts as changed (iOS SVG-405).
  - `QuietOnly` from a new `noteCheckOff()`.
  - `Imported(farmId)` from `applyImport` (never a check-off).
- The three writers take `checkOff: Boolean = true` (edits pass false) and `completedMilestone: Boolean = false`.
- `completedMilestone`: true only for a check-on in the standard Community Center domain that newly completes its bundle (so bundles done + rooms done rises, iOS `completedMilestoneCount`). Put the pure rule next to the bundle tables (`farm/CommunityCenterSlots.kt`) and have the caller pass it; use the same "bundle complete" rule as the Community Center screen.
- Audit **every** caller of the three writers (`grep -rnE 'setCompleted|toggleCompleted' app/src/main`). Check-off unless iOS writes it past its wrapper. Edits include `caveguide/MinesPrepChecklist.kt` `removeCustomItem` and `resetChecks` and the luck writes in `caveguide/SkullCavernProgress.kt`; every site whose comment says "edit, not a check-off" or names S8 is checked against iOS. Each site gets the one-line comment (sprint-7a LANES rule 17) and a row in a Close-out table.
- `villagers/FriendshipProgress.logGift` calls `noteCheckOff()` only when it writes (BACKLOG 10.5.1). The `ItemStatus.toggle` path is covered by the writer hook (BACKLOG 8.3.6; fix the ASV-133 reason text noted there).
- The legacy adapter and save import do not report check-offs.

**Files:** new `…/farm/FarmWrite.kt`, `test/…/farm/FarmWriteTest.kt`; edited `…/farm/{FarmStore,CommunityCenterSlots}.kt`, `…/caveguide/{MinesPrepChecklist,SkullCavernProgress}.kt`, `…/villagers/FriendshipProgress.kt`, other writer call sites found by the audit (comment or flag only). About 300 lines.

## Out of scope

- Sound, ad quiet period, review record (ASV-604, 606, 607).

## Acceptance criteria

- [x] `FarmWriteTest` (`RoomTestDb`) ports: a tracker toggle reports; `setCompleted` to the stored state reports `changed = false`; values, texts and daily reset report nothing; a to-do tick over a set flag reports changed; an edit (`checkOff = false`) and an import report no check-off; a gift reports quiet only; a bundle's completing slot sets the milestone and an extra slot does not. Fails if a check-on emits nothing.
- [x] Close-out table lists every writer call site as check-off or edit, with the iOS line for each edit.
- [x] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Hook in `FarmStore`, not in each screen. | About 40 call sites; new screens are covered by default. |
| `AchievementsColumnsCheckOffTests` not ported. | Android has one column; the writer test covers the path. |
| `CheckOff.playerId` is the stored row's player (`""` for a shared domain). | It names the row written. |
| The buffer holds 256 reports and drops the oldest; no replay. | The writer must never suspend or fail; "Mark all petted" reports one per chore. |
| The store forces `completedMilestone` to false unless the write turned the flag on. | A caller's pre-write read can be stale after a quick second tap. |
| `toggleCommunityCenter` reads the ticked ids just before the write, in `NonCancellable`; a failed read means no milestone. | The rule is the caller's (ticket); the read must never block or lose the write. |
| `ItemStatus.toggle` and `CommunityCenterRooms.toggle` route Community Center ticks through that helper (`ItemStatus.kt`, `CommunityCenterRooms.kt`). | iOS computes the milestone for every Community Center toggle (`CheckOffServices.swift`). |
| Files outside Scope: `docs/sprints/sprint-2/ASV-133-item-detail-status-and-domain.md` (reason text) and comment-only edits in screens and models that named S8. | Scope asks for the ASV-133 text; stale comments said no hook existed. |

## Close-out

| Writer call site (Android) | Kind | iOS line for an edit, or note |
|---|---|---|
| `farm/CommunityCenterSlots.kt` `toggle` and `toggleCommunityCenter` (also used by `CommunityCenterRooms.toggle`, `ItemStatus.toggle` for `ccStandard`; Today forage boxes) | check-off, with milestone | |
| `itemdetail/ItemStatus.kt` `toggle` (fish, cooked, donated) | check-off | |
| `quests/QuestsProgress.kt` `toggleQuest`, `toggleOrder`, `complete` | check-off | |
| `buildings/BuildingsProgress.kt` `toggleBuilding`, `toggleRenovation` | check-off | |
| `calendar/FestivalDetailModel.kt` `toggle` | check-off | |
| `checklists/`: `fishing/FishingModel`, `cooking/CookingModel`, `museum/MuseumModel`, `communitycenter/CommunityCenterJoja` `toggle` | check-off | |
| `achievements/AchievementsProgress`, `equipment/EquipmentProgress`, `perfection/PerfectionTrackers` (stardrop, shipped), `skills/SkillsProgress.toggleMastery` | check-off | |
| `caveguide/MinesProgress` (treasure), `VolcanoProgress`, `CaveSecretAreasChecklist` | check-off | |
| `caveguide/MinesPrepChecklist.kt` `setChecked`, `toggle`, `setCustomChecked`, `toggleCustom` | check-off | |
| `caveguide/MinesPrepChecklist.kt` `removeCustomItem` | edit | `MinesPrepChecklist.swift:70-77` (`editStore`) |
| `caveguide/MinesPrepChecklist.kt` `resetChecks` | edit | `MinesPrepChecklist.swift:91` (`resetDaily`), passed through at `CheckOffServices.swift:191` |
| `caveguide/SkullCavernProgress.kt` `writeLuck` (two writes) | edit | `SkullCavernViewModel.swift:152` (`editTracker`) |
| `crops/PlantingsStore.kt` `setHarvested`, `toggleHarvested` | check-off | |
| `notes/TodoStore.kt` `toggleDone` (tick, untick) | check-off | |
| `machines/MachinesProgress.kt` `toggleOwned`, `setOwned` | check-off | |
| `animals/AnimalChoresModel.kt` `toggle`, `markAllPetted` | check-off | |
| `secretnotes/SecretNotesProgress.kt` `toggleFound`, `toggleSolved` | check-off | |
| `villagers/FriendshipProgress.kt` `setTalked`, `toggleTalked` | check-off | |
| `villagers/HeartEventProgress.kt` `setSeen`, `toggle`, `toggleIf` | check-off | |
| `crafting/CraftingProgress.kt` `setCrafted`, `setLearned` | check-off | |
| `island/IslandSource.kt` `toggle` (walnut, parrot, journal scrap, field office) | check-off | |
| `monsters/EradicationProgress.kt` `toggleClaimed` | check-off | |
| `extras/ExtrasProgress.kt` `toggleRead`, `toggleRequest` | check-off | |

Not writers of the three, so they report nothing: every `setValue` / `setText` / `updateValue` site (the "edit, not a check-off" comments), the daily reset, `LegacyChecklistAdapter` (writes the DAO), `SaveImportApplier` (`ImportWrites`, reports `Imported`).

**Commands** (JDK 21):

- `testDebugUnitTest --tests '*.farm.FarmWriteTest'`: BUILD SUCCESSFUL, 14 tests.
- Full validate run locally: `assembleDebug` done; `testDebugUnitTest` stopped by Gradle's "Timeout has been exceeded" under load (load average 40 to 140), no test reported failed before it. The four Python checks passed.
- Affected packages (`farm`, `itemdetail`, `caveguide`, `villagers`, `checklists`, `today`, `ui.checklists`, `ui.itemdetail`, `ui.caveguide`, `ui.villagers`, `ui.today`) plus `lintDebug`: BUILD SUCCESSFUL in 10m 39s.
- Full validate command: CI `build` passed on `536349c0` (18m16s, run 51367384845).

**Proven to fail** (code broken, then restored): with check-off reports dropped, `Imported` sent from a rolled-back import, `setValue` reporting and `logGift` not reporting, 12 of the 14 tests failed; with `checkOff` ignored and `Imported` dropped, the other two (`anEditReportsNoCheckOffAndStillWrites`, `anImportReportsImportedAndNoCheckOff`) failed.

