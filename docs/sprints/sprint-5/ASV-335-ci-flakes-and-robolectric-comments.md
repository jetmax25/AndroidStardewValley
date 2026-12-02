# ASV-335: Fix the two known CI flakes, tighten the legendary-fish golden, and correct the Robolectric comments

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | infra | ASV-334 (`fish_detail_legendary_light.png`: 334 re-records it first), ASV-342 (`PROCESS.md`, file order) |

**Backlog:** `docs/sprints/BACKLOG.md` 9.2.1, 9.2.6, 9.2.8, 8.7.4 (deleted from the backlog by the sprint-5 plan).
**Parity row:** — (test infrastructure)
**iOS reference (at `034ccf35`):** `Packages/SearchFeature/Tests/` keystroke timing limit (grep the performance test; the limit stays recorded).

## Scope

- 9.2.1: `test/…/ui/checklists/cooking/CookingScreenTest.kt:237-253` (`tickingFriedEgg_storesEventIds28_andMissingHidesIt`): wait until the Fried Egg row is gone from the screen, not on `stored()`.
- 9.2.8: `test/…/ui/search/SearchKeystrokePerformanceTest.kt:101`: keep the iOS limit recorded; measure the median of N runs after a warm-up, or widen the margin under load with the reason in a comment, so a loaded CI runner does not fail it.
- 9.2.6: `test/…/ui/checklists/fishing/FishingScreenshotTest.kt:153`: drop `changeThreshold = 0.006` for an exact 1:1 `@Config`; re-record the legendary goldens if needed.
- 8.7.4: `app/build.gradle:94` and `gradle/libs.versions.toml:17`: quote the real failure text (`Path is not a file: …/android-all-instrumented-<version>.jar`, stdout `Unable to locate dependency`). Comment lines only (single-writer hotspots: no other edit).
- `docs/parity/PROCESS.md` "Known CI flakes": remove the two fixed rows (Cooking, keystroke timing).

## Out of scope

- The `RoomTestDb` flake row (villager tests: ASV-336).

## Acceptance criteria

- [ ] `CookingScreenTest` and `SearchKeystrokePerformanceTest` each pass 20 runs in a row locally under `stress -c <cores>` or an equivalent parallel load (command and result in the close-out).
- [ ] `FishingScreenshotTest` passes with no `changeThreshold`.
- [ ] `grep -n "unable to find" app/build.gradle gradle/libs.versions.toml` finds nothing.
- [ ] Validate command green; CI green on the PR head.

## Decisions taken by agents

| Decision | Why |
|---|---|
| | |

## Close-out

(Implementer fills.) Files: the three tests, legendary goldens, `app/build.gradle`, `gradle/libs.versions.toml` (comments), `docs/parity/PROCESS.md`. About 150 lines.
