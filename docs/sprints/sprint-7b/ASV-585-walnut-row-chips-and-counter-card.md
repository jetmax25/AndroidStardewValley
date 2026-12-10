# ASV-585: Draw the walnut row, the item chips, the chip flow and the counter card

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-581 |

**Parity row:** `docs/parity/MATRIX.md` → Ginger Island (+ Perfection's Golden Walnuts count and its "Ginger Island" route, deferred by S5 ASV-318 / ASV-320)
**iOS reference (at `034ccf35`):** `Packages/IslandFeature/Sources/IslandFeature/IslandViews.swift:10-16` (`IslandMetric`), `:88-119` (`IslandCounterCard`: found line, balance line, Qi's Walnut Room line with its bar, the Field Office hint when given), `:121-174` (`WalnutRowView`: box, title, detail, "Needs: …" badge, solution or "Reveal solution", chips; one accessibility stop whose actions are the box's, "Reveal solution" and "Open <item>" per chip), `:176-200` (`WalnutControls`), `:202-240` (`IslandChip`, `IslandChipWidth`: a chip never wider than the row), `:337-374` (`IslandFlow`: chips wrap); tests `Packages/IslandFeature/Tests/IslandFeatureTests/IslandScreenTests.swift:102`, `:117`, `:151`, `:219`, `:242`.

## Scope

- `…/ui/island/IslandCounterCard.kt` (new): the card over ASV-581's counter (and the hint, when non-null), from `StardewCard` / `StardewFactCard` parts.
- `…/ui/island/WalnutRow.kt` (new): the walnut row over `StardewRow` and `StardewCheckbox`; one semantics node merging the row with custom actions (the box's toggle, "Reveal solution" while hidden, "Open <item>" per chip), as iOS's one stop.
- `…/ui/island/IslandChip.kt` (new): the item chip (sprite and name, a button of at least 48 dp, never wider than the row, its text wraps) and `IslandFlow` (chips wrap onto lines).
- Goldens through the project's Roborazzi pattern: `island_counter_card_{light,dark}.png` (0 found; then 100 found: "Qi's Walnut Room: Unlocked"), `island_walnut_row_{light,dark}.png` (the bundled golden-coconut row, hidden; and a revealed row with a "Needs: Island West" badge).

## Out of scope

- The screens and routes (ASV-586, 587, 588). The parrot row (ASV-587).

**Files:** `…/ui/island/IslandCounterCard.kt`, `…/ui/island/WalnutRow.kt`, `…/ui/island/IslandChip.kt` (new); tests `test/…/ui/island/WalnutRowTest.kt`, `test/…/ui/island/IslandRowsScreenshotTest.kt` (new) and the two golden pairs above. About 320 lines. No existing file is edited.

## Acceptance criteria

- [ ] `WalnutRowTest` ports by name: `theCounterCardDrawsQisRoomStates` (`:102`; "Qi's Walnut Room: 99 / 100" at 99, "Qi's Walnut Room: Unlocked" at 100), `aWalnutRowWithChipsIsOneStopNamingRevealAndEachChip` (`:117`; one merged node whose custom actions are named "Reveal solution", "Open Banana", "Open Mango", and each acts), `everyDrawnControlIsAButtonThatActs` (`:151`; the solution replaces "Reveal solution" once revealed), `theChipsBoxesAndRowsAre44PointTargets` (`:219`, walnut half; asserted at 48 dp, the Android minimum touch target, for the chip, the box and the row; the parrot half is ASV-587's), `atTheLargestTextSizeAWalnutRowWithChipsFitsTheScreen` (`:242`; the golden-coconut row at font scale 2.0 in a 402 dp wide host fits its width and its title wraps; the `fontScale` pattern of `StardewRowControlTest`).
- [ ] `IslandRowsScreenshotTest`: the two golden pairs above recorded on Linux and listed in the PR.
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Ports about 303 iOS lines: `IslandViews.swift:10-16, 88-240, 337-374` (about 200) and the five cases (about 103). | PROCESS ticket size. |
| iOS's 44 pt targets are asserted as 48 dp. | Earlier Android ports of 44 pt cases (ASV-486, 487) use the platform's 48 dp. |
| iOS's largest text size is ported as font scale 2.0 in a 402 dp wide host. | `StardewRowControlTest`'s precedent; 402 is the iOS width the case measures (`IslandScreenTests.swift:535-536`). |

## Close-out

(filled at close)
