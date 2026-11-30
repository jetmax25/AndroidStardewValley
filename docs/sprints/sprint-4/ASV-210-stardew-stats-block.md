# ASV-210: Add the Stardew stats block: quality rows of price, health and energy

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-209 (shared catalog files and `ANDROID.md`; file order only) |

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

- [ ] `StardewStatsBlockTest` (Compose UI): each row's content description reads "Gold quality: 1125 gold, 15 energy, 35 health" form; a null value draws "—" and is left out of the description.
- [ ] Goldens committed and verified.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out

(Implementer fills.)
