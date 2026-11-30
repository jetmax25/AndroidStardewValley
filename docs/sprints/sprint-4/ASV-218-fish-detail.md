# ASV-218: Build the fish detail and open it from item detail

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-206, ASV-210, ASV-217 (shared `FishingRoutes.kt`) |

**Parity row:** `docs/parity/MATRIX.md` → Fishing
**iOS reference (at `034ccf35`):** `Packages/FishingFeature/Sources/FishingFeature/FishDetailViewController.swift:1-306` (header with sprite, name and seasons in words; weather icons beside the stats block; catch windows on glass, one line each, spoken "Time: 6:00 AM to 11:00 AM"; Locations plank over a row per place; a legendary fish's `Map_<Name>` and `<Name>_Location` pictures; Fishing Level, Behavior, Difficulty, XP value rows; Description plank; "Mark Caught" / "Mark Not Caught"), `:308-352` (picture cell, one image element); `FishingFeature.swift:49-62`; `AppShellCoordinator.swift:2384-2386` (item detail "Fishing details").

## Scope

- `…/ui/checklists/fishing/FishDetailScreen.kt` (new): `StardewDetailHeader`; weather icons (`Sunny`, `Rainy`) beside ASV-210's `StardewStatsBlock` (qualities with all three values, star `Silver_Icon`/`Gold_Icon`/`Iridium_Icon_Icon`); catch windows on a `StardewCenteredRow`; "Locations" plank, rows, then for a legendary fish the two pictures full width at their own aspect; value rows for the four facts; "Description" plank; `StardewButton` toggle on `fish`.
- `FishingRoutes.kt`: `tab/<key>/fish/{id}` renders it on every tab (unknown id → the Fishing list).

Files: `…/ui/checklists/fishing/FishDetailScreen.kt`, `…/ui/checklists/fishing/FishingRoutes.kt`, `…/ui/checklists/fishing/FishingStrings.kt`, `test/…/ui/checklists/fishing/FishDetailScreenTest.kt`, `test/…/ui/checklists/fishing/FishingScreenshotTest.kt`, goldens `fish_detail_*`.

## Out of scope

- The item screen's own button and route (ASV-200).

## Acceptance criteria

- [ ] `FishDetailScreenTest`: Pufferfish shows its windows, locations and facts from `Fish.json` (asserted against the row); "Mark Caught" stores `fish` / `(O)128`; from item detail of Pufferfish "Fishing details" opens this screen on the same tab; Angler shows both pictures and their content descriptions; a fish with two windows (Albacore) shows two lines.
- [ ] Goldens `fish_detail_{light,dark}`, `fish_detail_legendary_light`.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out

(Implementer fills.)
