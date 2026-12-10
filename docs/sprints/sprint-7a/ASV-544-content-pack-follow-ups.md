# ASV-544: Content-pack follow-ups: a slow pack apply never drops the first frame's farm line, one ordered applier, Today loads once on a pack change, the initials avatar under intrinsic measurement, and three stale comments (BACKLOG 13.2.1, 13.2.2, 13.2.3, 13.9.2, 13.9.3)

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | — |

**Backlog:** `docs/sprints/BACKLOG.md` 13.2.1, 13.2.2, 13.2.3, 13.9.2, 13.9.3 (deleted from the backlog by the sprint-7 plan).
**Parity row:** `docs/parity/MATRIX.md` → Content packs toggle (fixes on a ticked row); 13.9.3: Global search (a KDoc).
**iOS reference (at `034ccf35`):** `Packages/AppShell/Sources/AppShell/AppShellContentPacks.swift:7-18` (the doc: applied at launch and on every `.farmContextDidChange` "as its first subscriber"; a villager with no art gets the initials avatar), `:23-28` (`subscribeContentPacks`: `applyActivePacks()` at once, then on `.farmChanged`), `:31-35` (`applyActivePacks`: one synchronous `setActivePacks` on the main actor, then `dropContentSnapshots()`); `Packages/AppShell/Tests/AppShellTests/ContentPackWiringTests.swift:151` (`testWithFixturesShownThePackIsOfferedAndAboutListsItsAttribution`).

## Scope

- **13.2.1 the first frame and the applier.**
  - `app/src/debug/…/ui/shell/ShellActivity.kt` `firstFarmName` (`:132-152`): one `async` step makes the first farm, reads the name, runs `packs.applyCurrent()` (`:142`) and reads the viewed player, and the main thread waits for the whole step at most `FIRST_FARM_TIMEOUT_MS` (1 s, `:176`; the wait at `:152`). A slow pack discovery therefore drops the farm line **and** the viewed-player seed from the first frame, and the comment at `:141` says the apply "never throws", which is not so (below). Read the name and the viewed player first and return them to the bounded wait; run the pack apply after them in the same step, so past the bound only the packs land late (the follower, `packs.start(lifecycleScope)` at `:92`, and Today's generation reload pick them up, as the ASV-409 paragraph of its KDoc says). iOS applies synchronously before the first frame (`AppShellContentPacks.swift:23-24`); Android keeps its 1 s bound (ASV-346), so the bound must never cost the farm line.
  - `…/ui/shell/ContentPackApplier.kt`: `applyCurrent()` (`:38`) reads `farm.first()` outside `apply`'s `try` (`:48-54`), so a Room failure throws through the start step; and nothing orders the start apply against the follower (`start`, `:44-46`), so an older set can land after a newer one. Put every apply under one per-applier `Mutex` that reads the farm **inside** it (the follower applies the set its emission carries only if it is still the current farm's; `applyCurrent` reads the current farm inside the lock), and move the read inside the `try` (a failed read returns `false`, logged). Correct the KDoc (`:17-30`) and `ShellActivity.kt:141`.
- **13.2.2 `…/today/TodayViewModel.kt`.** A pack change reloads Today twice: the generation collector (`:166-172`) reloads on `packGeneration`, and the `combine(farm, viewedPlayer)` collector (`:175-187`) reloads again on the farm emission that carried the new `enabledPacks`. iOS reloads once: the applier is the day hook's first subscriber, so Today's one reload already sees the merged tables (`AppShellContentPacks.swift:9-11`). Make each load remember its key (farm id, date, viewed player, `packGeneration` at its start); a reload request whose key equals the last load's is dropped, and a farm emission whose only change from the last loaded farm is `enabledPacks` does not reload (the generation's reload follows when the set really changed; when it did not, or the apply failed, nothing the day reads changed).
- **13.2.3** `…/ui/itemdetail/ItemLovedBy.kt:17-20` KDoc ("a blank frame where there is none, until the initials avatar lands"): the avatar landed (ASV-410); say a pack villager with no portrait draws its initials avatar (`VillagerInitialsArt`), an item with no sprite stays blank (iOS `AppShellContentPacks.swift:16-17`). `…/ui/villagers/VillagerArt.kt` `VillagerInitialsArt` (`:66-72`) uses `BoxWithConstraints` (`:70`), which throws on intrinsic measurement (`SubcomposeLayout`); draw it with a plain `Layout` (or `Modifier.layout`) that sizes the avatar to `min(maxWidth, maxHeight)` of its constraints, keeping the probe (`:68-69`) and the drawing unchanged.
- **13.9.2** `test/…/ui/shell/ContentPackApplierTest.kt:38-43` (class header): say that `ContentPackWiringTests.testWithFixturesShownThePackIsOfferedAndAboutListsItsAttribution` (iOS `ContentPackWiringTests.swift:151`) has its Farm Settings half ported in `FarmSettingsScreenTest` (its header, `:68-71`) and its About half in the S7 More screen.
- **13.9.3** `…/search/providers/ProgressSearchRows.kt:16` cites ASV-008 for the host's `""` player id; the deviation is ASV-006's (`docs/sprints/sprint-1/ASV-006-farm-model-and-migration.md:17`). Cite ASV-006.

## Out of scope

- A real bundled pack, the widget (S8), the More screen's About rows (More lane). Any change to `GuideData.setActivePacks`.
- `TodayRoute.kt` (ASV-500's file): Today's dependencies are unchanged.

**Files:** `app/src/debug/…/ui/shell/ShellActivity.kt`, `…/ui/shell/ContentPackApplier.kt`, `…/today/TodayViewModel.kt`, `…/ui/itemdetail/ItemLovedBy.kt` (KDoc), `…/ui/villagers/VillagerArt.kt`, `…/search/providers/ProgressSearchRows.kt` (KDoc); tests `test/…/ui/shell/ContentPackApplierTest.kt`, `app/src/testDebug/…/ui/shell/ShellActivityStartTest.kt`, `test/…/today/TodayViewModelTest.kt`, `test/…/ui/villagers/VillagerArtTest.kt`. About 280 lines (Kotlin main about 80, tests about 200). No golden.

## Acceptance criteria

- [x] `ShellActivityStartTest.aSlowPackApply_keepsTheFarmLineAndTheViewedPlayerOnTheFirstFrame`: with a `guideDataProvider` whose pack apply blocks past the bound (a gate), `onCreate` returns within the bound and the shell's farm name and viewed-player seed are set before `setContent`; the packs land after the gate opens. It fails on the old single step (recorded).
- [x] `ContentPackApplierTest.applyCurrent_aFarmReadThatThrows_returnsFalse`: a farm flow that throws makes `applyCurrent()` return `false` and leaves the active packs unchanged.
- [x] `ContentPackApplierTest.theStartApplyAndTheFollower_landInTheFarmsOrder`: on two real threads (`Dispatchers.IO`, a gate holding the first apply's `setActivePacks` until the follower has read a newer set), the active packs end as the current farm's last set; it fails without the lock (recorded).
- [x] `TodayViewModelTest.aPackChange_loadsTheDayOnce`: turning the fixture pack on for the current farm (the applier following it) runs `loadDay` exactly once after the change (a counting `loadDay`), and the day then lists the pack villager; it counts two on the old model (recorded). `TodayViewModelTest.aFarmSwitch_stillLoadsTheNewFarm` (a switch to a farm with other packs loads that farm's day): green.
- [x] `VillagerArtTest.theInitialsArt_measuresUnderIntrinsicSize`: `VillagerInitialsArt` inside a `Row(Modifier.height(IntrinsicSize.Min))` composes without throwing and draws its avatar (the probe is told); it throws on the old `BoxWithConstraints` (recorded). The existing `VillagerArtTest` cases and every golden unchanged.
- [x] The three KDoc/citation fixes are in (`ItemLovedBy.kt`, `ContentPackApplierTest.kt` header, `ProgressSearchRows.kt` cites ASV-006).
- [x] No golden changes.
- [x] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| (Plan) Keep Android's 1 s first-frame bound and move the pack apply after the name and the viewed player in the step, rather than applying packs synchronously as iOS does. | ASV-346's bound protects the first frame from a slow database open; iOS has no such bound. Parity of outcome: the packs still land before any table read that follows the generation. |
| (Plan) Today's double load is fixed in `TodayViewModel` alone (a load key and an "only packs changed" rule), not by handing Today the applier's state. | Handing Today the applier would edit `ui/today/TodayRoute.kt`, ASV-500's file. The rule never skips a load whose inputs changed: when only `enabledPacks` changed and the apply failed, nothing the day reads changed. |
| (Plan) `ShellActivity.kt` is a debug-source file no sprint-7 lane names; if ASV-500 edits it (Explore dependencies), this ticket follows ASV-500. | One owner per file (LANES rule 1). The orchestrator checks ASV-500's Files at dispatch. |
| (Plan) Ports about 70 iOS lines (`AppShellContentPacks.swift` `:1-35`, the rule only; its tests were ported by ASV-409). | Budget rule. |
| The start step's wait still waits for the whole step (the pack apply included) up to the 1 s bound, and returns the name and viewed player read before the apply (an `AtomicReference`), rather than returning as soon as they are read. | Within the bound the first frame's reads keep the packs (ASV-409's promise, iOS applies before the first frame); past it only the packs land late, as the Scope asks. Returning early would make every start load Today twice (vanilla, then the generation). |
| `ContentPackApplier` takes a third constructor parameter, `setActivePacks` (default `guideData::setActivePacks`), a test seam for the race test's gate. | `GuideData` is a final class, and gating its pack discovery (`GuideDataSource.list`) would also hold the follower's apply (one cached discovery), so the old code could not fail. No production caller passes it. |
| The race test's gate opens when the follower has read the newer set and either its own apply has returned or 1 s has passed. | With the lock the follower waits behind the gated apply and cannot return, so the 1 s grace is the only way the gate opens; without the lock the follower's apply returns at once and the gate opens right after, so the old code fails every time (the old set lands last). |
| The follower, when its read of the current farm fails, applies the set its emission carried. | It is the newest set it knows; skipping it would leave the packs stale until the next change. `applyCurrent` has no emission, so a failed read returns false there (Scope). |
| The load key drops only the generation's reload requests; the public `reload()` (the screen's resume, a write's re-read) always loads, and a farm emission always loads unless only `enabledPacks` changed. | A resume or a write must re-read the day even when the key is the same (to-dos, forage boxes, a rename). |
| The season's tables (`SeasonGuide`) are kept per pack generation instead of being dropped by the generation collector. | The generation collector may now drop its request (the key), so the drop moved to where the tables are read: a load under a new generation re-reads them. |
| `VillagerInitialsArt` measures with a plain `Layout` whose measure sets the side into a state the avatar is composed with (one frame later when the side changes); intrinsics answer a square on the given side. | `StardewInitialsAvatar` needs its side in composition (the letter size), and a plain `Layout` composes before it measures. Goldens are taken after idle, so they are unchanged (verified). |

## Close-out

**Commands** (worktree, `ANDROID_HOME=… ./gradlew --no-daemon …`, split as the dispatch asked):

- `assembleDebug lintDebug performanceTest`: BUILD SUCCESSFUL (lint: no new error).
- `testDebugUnitTest verifyRoborazziDebug`: BUILD SUCCESSFUL, 3532 tests, 0 failures, 0 errors; no golden file changed.
- `python3 tools/check_reference_data.py`, `scripts/check_item_images.py`, `tools/sync_ios_content.py --check`, `tools/build_v4_id_map.py --check`: all exit 0.

**Tests added** (all green): `ShellActivityStartTest.aSlowPackApply_keepsTheFarmLineAndTheViewedPlayerOnTheFirstFrame` (onCreate 1021 ms with the apply held; the farm line "Sunny Farm" and Ben's id seeded; packs `[]` until the gate, then `[test]`), `ContentPackApplierTest.applyCurrent_aFarmReadThatThrows_returnsFalse`, `ContentPackApplierTest.theStartApplyAndTheFollower_landInTheFarmsOrder`, `TodayViewModelTest.aPackChange_loadsTheDayOnce`, `TodayViewModelTest.aFarmSwitch_stillLoadsTheNewFarm`, `VillagerArtTest.theInitialsArt_measuresUnderIntrinsicSize`.

**Mutations** (each applied to the new code, run, reverted):

| # | Mutation | Result |
|---|---|---|
| M1 | Old single step: `packs.applyCurrent()` before the viewed-player read | `aSlowPackApply…` fails: "the farm line expected:<Sunny Farm> but was:<null>" (onCreate 1023 ms) |
| M2 | Farm read failure not caught (`catch (e: IllegalStateException)` only) | `applyCurrent_aFarmReadThatThrows_returnsFalse` fails: `IOException: database closed` |
| M3 | No lock (`lock.withLock` → `run`) | `theStartApplyAndTheFollower_landInTheFarmsOrder` fails: "the current farm's last set expected:<[]> but was:<[test]>" |
| M4 | A farm emission that changes only the packs reloads | `aPackChange_loadsTheDayOnce` fails: "one load for the pack change expected:<1> but was:<2>" |
| M5 | No key drop on the generation's reload | Survives (all green): in the JVM harness the generation collector always runs before the superseded load starts, so the extra reload cancels an unstarted load and costs no `loadDay`. The rule matters on the device, where the generation arrives from the IO thread as a later main-thread message after the farm's load has started. |
| M6 | Old `BoxWithConstraints` | `theInitialsArt_measuresUnderIntrinsicSize` fails: "Asking for intrinsic measurements of SubcomposeLayout layouts is not supported" |

**Notes for ASV-515** (checked against this branch's `ShellActivity.kt`):

- `StardewTheme {` (the wrapper ASV-515 replaces with `ShellTheme(settings) {`) is now at `ShellActivity.kt:113`, inside `setContent` (was about 106).
- The seams are in the companion: `farmStoreProvider` (`:209`), `guideDataProvider` (`:215`); `settingsProvider` goes beside them. Three test classes start the real activity and set these seams (`ShellActivityStartTest`, `ShellActivityTest`, `ShellPlayerSwitchTest`, all in `app/src/testDebug/…/ui/shell/`), each restoring them in its `@After` or rule: the pattern to copy for `settingsProvider`.
- The app's `PREFS` file is read at `ShellActivity.kt:89` (the co-op preference); `AppSettings.create(context)` can open the same file.
- New test-only property `shellViewedPlayer` (beside `shellFarmName`, set before `setContent`); the start step (`firstFarmName`, `:141`) now waits for the whole step up to the bound and returns what it read before the pack apply. A theme read on the first frame (`currentFontStyle()`) is synchronous and needs nothing from that step.

