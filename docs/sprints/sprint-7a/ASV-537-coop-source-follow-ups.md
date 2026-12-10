# ASV-537: Co-op source follow-ups: one root model per player, writes that never wait on a cancelled source, failure rows instead of crashes (BACKLOG 13.4.1, 13.4.2, 13.4.3, 13.4.7)

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | — |

**Backlog:** `docs/sprints/BACKLOG.md` 13.4.1, 13.4.2, 13.4.3 (the holders' half; the Perfection failure-row test is ASV-536), 13.4.7 (deleted from the backlog by the sprint-7 plan).
**Parity row:** `docs/parity/MATRIX.md` → Skills, Equipment, Achievements, Monsters + eradication, Perfection calculator (co-op fixes on ticked rows)
**iOS reference (at `034ccf35`):** none ported. iOS rebuilds a co-op screen on a switch (`Packages/AppShell/Sources/AppShell/AppShellCoop.swift:214`, `reloadForPlayerSwitch`), so the old screen and its model are released; nothing on iOS waits on a stream. The Android rules here are the A14/A20 holder rules (DECISIONS A14, A20, A22).

**Feature-lane files (order):** this ticket edits `monsters/MonstersSource.kt`, `ui/monsters/MonstersRoutes.kt` and `ui/monsters/MonstersRootScreen.kt`, which the Cave lane edits in sprint 7b (the monster page's Mines rows). It lands in sprint 7a, before them.

## Scope

- **13.4.1** The Skills, Equipment and Achievements roots build their model in `remember(source, …)` on the screen's `rememberCoroutineScope()`: `…/ui/skills/SkillsRootScreen.kt:79-81` (`SkillsRootModel(source, scope)`), `…/ui/equipment/EquipmentRootScreen.kt:74-76` (`EquipmentRootModel(source, scope)`), `…/ui/achievements/AchievementsListScreen.kt:76-79` (`AchievementsListModel(source, deps.listDisplayOptions, scope)`). A player switch hands the screen a new source (`sourcePerPlayer`), `remember` builds a new model, and the old one keeps collecting on the screen's scope until the root leaves. Add one helper, `rememberKeyedScope(vararg keys)` (new `…/ui/design/RememberKeyedScope.kt`): a child scope of the composition's, cancelled when its keys change or when it leaves the composition (a `RememberObserver`); the three roots build their model on `rememberKeyedScope(source)`. Writes still go through `launchEdit` on the screen's scope (A13), so a switch never cancels a write.
- **13.4.2** Each write reads the source's own shared farm flow, `…first()`, inside `launchEdit`'s `NonCancellable`: `…/monsters/MonstersSource.kt:118` (`farm.first()?.id`), `…/skills/SkillsSource.kt:123`, `…/equipment/EquipmentScreenSource.kt:85`, `…/perfection/PerfectionSource.kt:98` and `:104` (`toggleStardrop`, `toggleShipped`), `…/achievements/AchievementsModels.kt:152` (`progress.first()?.farmId`). A source whose scope was cancelled before its first emission (a player switch or a pop just after the tap) never replays, so the write suspends for ever; in Perfection the caller holds `PerfectionListModels.toggleLock` (`…/perfection/PerfectionListModels.kt:215`), which then blocks every later Perfection tick. Read the farm from the shared flow's `replayCache` (never suspending); with no farm yet replayed the write does nothing, as with no farm. `EquipmentScreenSource.toggle`'s `context.first()` (`:92`) gets the same treatment if `context` is the source's shared flow (record).
- **13.4.3** The holders pass no `onFailure` to `CoopViewer.sourcePerPlayer` (`…/ui/shell/CoopViewer.kt:67-80`, whose `catch` rethrows without one, `:79`), so a table that fails to load crashes through the holder's `viewModelScope`: `…/ui/achievements/AchievementsRoutes.kt:114` (row said `:115`), `…/ui/equipment/EquipmentRoutes.kt:163` (row said `:164`), `…/ui/monsters/MonstersRoutes.kt:124`, and also `…/ui/skills/SkillsRoutes.kt:101` (found at planning; the row named three). Each holder takes Perfection's shape (`…/ui/perfection/PerfectionRoutes.kt:135-149`: a `loadFailed: StateFlow<Boolean>`, `onFailure` logs and sets it), and the group's root draws a failure row under its bar when it is true, as `PerfectionScreen` does (`…/ui/perfection/PerfectionScreen.kt:194-200`, `StardewCenteredRow(…LOAD_FAILED…)` with a test tag): `SkillsRootScreen`, `EquipmentRootScreen`, `AchievementsListScreen`, `…/ui/monsters/MonstersRootScreen.kt`. Strings: "Skills could not be loaded.", "Equipment could not be loaded.", "Achievements could not be loaded.", "Monsters could not be loaded." (the Perfection string's shape, `PerfectionScreen.kt:131`; English only until S9, D9).
- **13.4.7** `…/skills/SkillsProgress.kt:86` KDoc "Returns the level now stored": wrong when the stored value is out of range (`step`, `:88-93`, returns `next = clamp(current ± 1)`, computed from a read of `levels()`, and writes only when `next != current`). Say what it returns: the clamped level it computed, which is what is stored after the call except where `setLevel` stores it differently (0 stored as no value); the implementer checks an out-of-range stored value (e.g. 12) and records the case in the KDoc.

## Out of scope

- Perfection's failure-row test for a lazily read table (ASV-536). The pushed pages of each group (lists, detail pages) keep drawing nothing while their source is null; only the roots draw the failure row.
- Localising the four failure strings (S9, D9).
- `EquipmentScreenTest` (ASV-530 owns it for 13.8.1): the tests below are in new files.

**Files:** `…/ui/design/RememberKeyedScope.kt` (new), `…/ui/skills/SkillsRootScreen.kt`, `…/ui/equipment/EquipmentRootScreen.kt`, `…/ui/achievements/AchievementsListScreen.kt`, `…/ui/monsters/MonstersRootScreen.kt`, `…/ui/skills/SkillsRoutes.kt`, `…/ui/equipment/EquipmentRoutes.kt`, `…/ui/achievements/AchievementsRoutes.kt`, `…/ui/monsters/MonstersRoutes.kt`, `…/monsters/MonstersSource.kt`, `…/skills/SkillsSource.kt`, `…/skills/SkillsProgress.kt` (KDoc), `…/equipment/EquipmentScreenSource.kt`, `…/perfection/PerfectionSource.kt`, `…/achievements/AchievementsModels.kt`; tests `test/…/ui/design/RememberKeyedScopeTest.kt` (new), `test/…/ui/checklists/CoopRootModelsTest.kt` (new), `test/…/ui/checklists/CoopSourceFailureTest.kt` (new), `test/…/checklists/CancelledSourceWriteTest.kt` (new). No golden (the failure rows have screen tests, as ASV-448's did). About 450 lines (about 150 main, 300 tests).

## Acceptance criteria

- [ ] `RememberKeyedScopeTest.aKeyChange_cancelsTheOldScope` and `RememberKeyedScopeTest.leavingTheComposition_cancelsTheScope`: the scope from the old key is inactive after the key changes and the new one is active; both scopes are inactive after the content is removed.
- [ ] `CoopRootModelsTest.aPlayerSwitch_cancelsTheOldRootModel` (three cases: `…_skills`, `…_equipment`, `…_achievements`): on a co-op farm, the root drawn for the host, then the viewed player switched to the farmhand through `CoopPlayers` (the write that lands, A20); the first model's scope is inactive and exactly one model collects (a counting `snapshots` / `progress` collector, or the model scope's `Job` children). On the old code the first model's scope is still active (recorded).
- [ ] `CancelledSourceWriteTest.aWriteOnASourceCancelledBeforeItsFirstEmission_returns` (six cases: Monsters `write`, Skills `write`, Equipment `toggle`, Achievements `write`, Perfection `toggleStardrop`, `toggleShipped`): each source built on a scope cancelled before it emits; the write returns within `withTimeout(5_000)` and writes no row. On the old code each times out (recorded). The Perfection cases run the write as `PerfectionSourceListTrackers` does, under `PerfectionListModels.toggleLock`, and assert the lock is free after.
- [ ] `CoopSourceFailureTest.aTableThatFailsToLoad_showsTheFailureRow` (four cases: Skills, Equipment, Achievements, Monsters): a `GuideData` whose table for that group throws (the `GuideDataSource` stand-in of `PerfectionScreenTest.aLoadThatThrows_showsTheFailureNotABlankGroup`, `test/…/ui/perfection/PerfectionScreenTest.kt:368`); the root shows its failure row with the string above and the test process does not crash. Without `onFailure` each case crashes (recorded).
- [ ] Every existing Skills, Equipment, Achievements, Monsters and Perfection test green and unchanged; no golden changes.
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| (Plan) Ports no iOS code (backlog follow-up). | Android holder and coroutine rules (A14, A20, A22). |
| (Plan) The write reads the shared flow's `replayCache`, and does nothing with nothing replayed. | A row cannot be tapped before the source emitted the state that drew it; never suspending is what removes the hang. A fresh Room read would need each source to keep its `FarmStore` (none does after its factory). |
| (Plan) Skills' holder is included in 13.4.3. | Same defect on `SkillsRoutes.kt:101` (found at planning); one rule, one ticket. |
| (Plan) The failure rows use the Perfection shape and an English string per group. | ASV-448's precedent (11.6.1); iOS has no failure state for a table that fails to load (its tables load synchronously or crash), so this is Android error handling, not parity. |
| (Plan) Lands in sprint 7a, before the Cave lane edits `monsters/MonstersSource.kt` and `ui/monsters/**`. | Sprint-7 brief, feature-lane file list. |
| (Plan) Tests in new files, none in `EquipmentScreenTest` or the Perfection test files. | ASV-530 owns `EquipmentScreenTest`; ASV-536 owns `PerfectionScreenTest`, `NextBestStepTest`, `PerfectionTrackersTest`. |

## Close-out

(Implementer fills.)
