# ASV-218: Build the fish detail and open it from item detail

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | ASV-206, ASV-210, ASV-217 (shared `FishingRoutes.kt`) |

**Parity row:** `docs/parity/MATRIX.md` → Fishing
**iOS reference (at `034ccf35`):** `Packages/FishingFeature/Sources/FishingFeature/FishDetailViewController.swift:1-306` (header with sprite, name and seasons in words; weather icons beside the stats block; catch windows on glass, one line each, spoken "Time: 6:00 AM to 11:00 AM"; Locations plank over a row per place; a legendary fish's `Map_<Name>` and `<Name>_Location` pictures; Fishing Level, Behavior, Difficulty, XP value rows; Description plank; "Mark Caught" / "Mark Not Caught"), `:308-352` (picture cell, one image element); `FishingFeature.swift:49-62`; `AppShellCoordinator.swift:2384-2386` (item detail "Fishing details").

## Scope

- `…/ui/checklists/fishing/FishDetailScreen.kt` (new): `StardewDetailHeader`; weather icons (`Sunny`, `Rainy`) beside ASV-210's `StardewStatsBlock` (qualities with all three values, star `Silver_Icon`/`Gold_Icon`/`Iridium_Icon_Icon`); catch windows on a `StardewCenteredRow`; "Locations" plank, rows, then for a legendary fish the two pictures full width at their own aspect; value rows for the four facts; "Description" plank; `StardewButton` toggle on `fish`.
- `FishingRoutes.kt`: `tab/<key>/fish/{id}` renders it on every tab (unknown id → the Fishing list).

Files: `…/ui/checklists/fishing/FishDetailScreen.kt`, `…/ui/checklists/fishing/FishingRoutes.kt`, `…/ui/checklists/fishing/FishingStrings.kt`, `test/…/ui/checklists/fishing/FishDetailScreenTest.kt`, `test/…/ui/checklists/fishing/FishingScreenshotTest.kt`, goldens `fish_detail_*`.

## Out of scope

- The item screen's own button and route (ASV-200).

## Acceptance criteria

- [x] `FishDetailScreenTest`: Pufferfish shows its windows, locations and facts from `Fish.json` (asserted against the row); "Mark Caught" stores `fish` / `(O)128`; from item detail of Pufferfish "Fishing details" opens this screen on the same tab; Angler shows both pictures and their content descriptions; a fish with two windows (Albacore) shows two lines.
- [x] Goldens `fish_detail_{light,dark}`, `fish_detail_legendary_light`.
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| After "Mark Caught" / "Mark Not Caught" the detail writes through `launchEdit` (so leaving cannot cancel the write) and then goes back through `LocalOnBackPressedDispatcherOwner`'s dispatcher. | Parity rule from review: iOS calls `onToggle` then `popViewController`. |
| The toggle acts once per visit: a remembered one-shot flag plus a `RESUMED` lifecycle check (a popped page in its exit fade is no longer resumed). Pinned by `twoQuickTaps_storeOneRow_andLandOnTheOpener` (paused clock, taps 200 ms apart; fails without the guard). To switch to the shared `ui/design` helper from PR #122 (ASV-216) once it merges. | Binding update from the ASV-216 round-2 review: a second tap during the 700 ms fade undid the write and popped past the opener. |
| The toggle exposes its state to TalkBack as iOS `exposeToggleState("Caught", isOn:)`: state "Caught, checked" / "Caught, not checked", selected when caught. | iOS parity; TalkBack has no other way to tell the state. |
| The catch is read live from the store, keyed on the farm id; no `rememberSaveable` state is needed (the screen holds no choice of its own). | iOS `retitleToggle` in `viewWillAppear`; a live read retitles on every return. |
| An id `Fish.json` does not have renders the Fishing list (`FishingScreen`) on that route; a legendary picture whose art is missing is left out, as iOS adds it only when the art exists. | Ticket Scope; iOS `locationRows`. |
| The time row's TalkBack text is the spoken label ("Time: … to …"): the centred row is wrapped in one stop that replaces its drawn text. | iOS sets `row.accessibilityLabel = timeAccessibilityLabel`; no design-system edit needed. |
| The toggle is as wide as its words and centred (`width(IntrinsicSize.Max)`), padded `l`. | iOS footer: centred, leading ≥ `l`. |
| Files outside Scope: `ui/design/StardewList.kt` (pill icon drawn at line height × the art's aspect, iOS ≈ 22×15 pt; `fishing_sheet_light` re-recorded, no other golden changed; adds `rememberStardewArtAspect`, also used for the legendary pictures' aspect), `ui/checklists/ChecklistsNavGraph.kt` (route doc adds the per-tab `fishing`), `checklists/fishing/FishingModel.kt` (class doc: the screen keeps its own search). | Allowed by the orchestrator's review notes on ASV-217. |

## Close-out

- `FishDetailScreen.kt` (new) on `tab/<key>/fish/{id}` for every tab (`FishingRoutes.kt`, registered once per tab); strings in `FishingStrings.kt`.
- `FishDetailScreenTest` (7 tests, including two quick taps → one row, on the opener): Pufferfish content against its `Fish.json` row; through the shell, item detail → "Fishing details" → `tab/Checklists/fish/(O)128` → "Mark Caught" stores `fish` / `(O)128` and returns to `tab/Checklists/item/(O)128` → reopened, "Mark Not Caught" with state "Caught, checked"; Angler's two pictures with their words; Albacore's two windows (spoken label and a taller row); unknown id shows the list; the detail opens on every tab.
- Goldens `fish_detail_light`, `fish_detail_dark`, `fish_detail_legendary_light` (scrolled to the pictures); `fishing_sheet_light` re-recorded for the pill icon size.
