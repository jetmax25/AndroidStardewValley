# ASV-210: Add the Stardew stats block: quality rows of price, health and energy

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | ASV-209 (shared catalog files and `ANDROID.md`; file order only) |

**Parity row:** `docs/parity/MATRIX.md` → Fishing, Cooking (fish and dish details)
**iOS reference (at `034ccf35`):** `Packages/CoreUI/Sources/CoreUI/Components/StardewStats.swift:14-40` (the card plate), `:41-235` (`StardewStatsView`, `Quality`, `Row`, `StardewStatsRowView`: a quality star image handed in by the caller, then gold, health, energy each beside its icon; a missing value shows "—" and is not spoken; each row one accessibility element "Gold quality: 1125 gold, 15 energy, 35 health"; values stack under the star at accessibility sizes), `:522-597` (SwiftUI `StardewStatsBlock`, same rules); users `FishDetailViewController.swift:131-140`, `CookingDetailViewController.swift:88-90`.

## Scope

- `…/ui/design/StardewStats.kt` (new): `StardewStatsBlock(rows: List<StardewStatsRow(quality, star: String?, gold: Int?, health: Int?, energy: Int?)>)` on the `surfaceCard` plate; icons `Gold`, health and energy from the theme art; quality stars by iOS asset name (`Silver_Icon`, `Gold_Icon`, `Iridium_Icon_Icon`; normal = none); accessibility as iOS; stacking at accessibility text sizes (`isAccessibilityTextSize()`).
- Catalog entry and goldens: a fish's three quality rows, a dish's one row, and the large-text stack.
- `docs/design-system/ANDROID.md`: the component's row.

Files: `…/ui/design/StardewStats.kt`, `test/…/ui/design/StardewStatsBlockTest.kt`, `ComponentCatalog.kt`, `ComponentScreenshotTest.kt`, `docs/design-system/ANDROID.md`, goldens `component_stats_{fish,dish}_{light,dark}.png`, `component_stats_large_text_light.png`.

## Out of scope

- The growth strip and figure lines in the same iOS file (`StardewGrowthStrip`, `StardewFigureLines`: Crops, S6).

## Acceptance criteria

- [x] `StardewStatsBlockTest` (Compose UI): each row's content description reads "Gold quality: 1125 gold, 15 energy, 35 health" form; a null value draws "—" and is left out of the description.
- [x] Goldens committed and verified.
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| The fish sample has three rows, Normal, Silver and Gold (the Catfish's figures in `res/raw/fishes.json`); the dish is Fried Egg (35 gold, 50 energy, 22 health) | The ticket's "three quality rows": legacy's fish data has Common, Silver and Gold. Real figures, no invented data |
| `StardewStatsQuality` enum with the spoken titles (English constants until S9, D9), and `StardewStatsRow.star` defaults to the quality's iOS asset name (`Silver_Icon`, `Gold_Icon`, `Iridium_Icon_Icon`; none for normal) | iOS's callers pass these exact names (`FishDetailViewController.swift:133-136`); a caller may still pass its own |
| `gold` is nullable and follows the "—" rule; a row with every value missing reads just "Normal quality" | The ticket's signature (`gold: Int?`); iOS's is never nil, so this case has no iOS behaviour to copy |
| Icon sides read `StardewNamedSize.Stats.valueIcon` / `qualityIcon` (18 dp), grown with `body` with no cap, the star at the value icon's side | iOS `StatsMetric` scales by `UIFontMetrics` with no maximum and sizes the star with the value icon's scaled side |
| The large-text golden is the fish at font scale 2 (body 34 > AX1's 28), set by a `LocalDensity` override in the catalog section | No Robolectric qualifier for font scale; the override is the same density the real setting gives |
| The test reads the drawn values through `StardewStatsRow.shownValues` (internal), which the row draws from | The row clears its children's semantics (one stop, as iOS), so the drawn "—" cannot be found as a text node |
| The stats goldens compare with thresholds (dish 0.04%, large text 0.03%, fish 0.08%) instead of exactly; the sprites already draw nearest-neighbour (`drawFitted`, `FilterQuality.None`, as every `sv_*` sprite) | Review of PR #116: Linux CI samples the 48 px art drawn at 36 px differently from macOS (31, 156 and 158 px). The fish pair's noise exceeds a one-digit change, so it pins layout and art; the large-text shot and the test pin the figures |
| Out-of-ticket edits (ASV-209 review follow-ups, as dispatched): `StardewMenuButton.kt` (`Box(modifier, propagateMinConstraints = true)` so a minimum-size modifier widens the button; its goldens unchanged), `StardewMenuButtonTest.kt` (`@GraphicsMode(NATIVE)`, plus one test that a 300 dp modifier gives a 300 dp button), `ANDROID.md` (the missing ASV-209 goldens bullet) | The orchestrator's dispatch notes for this ticket; same shared files |

## Close-out

- Added `StardewStatsBlock`, `StardewStatsRow`, `StardewStatsQuality` (`app/src/main/java/com/pickledgames/stardewvalleyguide/ui/design/StardewStats.kt`), the catalog's "Stats block, fish / dish / large text" sections (`// ASV-210` blocks), five goldens `component_stats_{fish,dish}_{light,dark}.png` and `component_stats_large_text_light.png`, the `ANDROID.md` "Stats block (ASV-210)" table, its inventory row and goldens bullet.
- `StardewStatsBlockTest`: 4 tests green ("Normal quality: 750 gold, 10 energy, 25 health" and "Gold quality: 1125 gold, 15 energy, 35 health" each one node, no number its own node; a missing health reads "Silver quality: 90 gold, 20 energy", nothing reads "health" or "—", drawn values `90, —, 20`; every missing value left out; the star names).
- Validate command green (`BUILD SUCCESSFUL`, 1151 unit tests, 0 failures; the four checkers ok). `SearchKeystrokePerformanceTest` (timing) failed twice under a load average of about 30 from parallel agents, then passed alone and in the final full run. Only the five new goldens were recorded; no other golden changed.
- ASV-209 follow-ups done (see Decisions): menu button widens with a minimum-size modifier, its test has `@GraphicsMode(NATIVE)`, `ANDROID.md` has the ASV-209 goldens bullet.
