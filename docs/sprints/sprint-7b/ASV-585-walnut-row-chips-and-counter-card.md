# ASV-585: Draw the walnut row, the item chips, the chip flow and the counter card

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | ASV-581 |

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

- [x] `WalnutRowTest` ports by name: `theCounterCardDrawsQisRoomStates` (`:102`; "Qi's Walnut Room: 99 / 100" at 99, "Qi's Walnut Room: Unlocked" at 100), `aWalnutRowWithChipsIsOneStopNamingRevealAndEachChip` (`:117`; one merged node whose custom actions are named "Reveal solution", "Open Banana", "Open Mango", and each acts), `everyDrawnControlIsAButtonThatActs` (`:151`; the solution replaces "Reveal solution" once revealed), `theChipsBoxesAndRowsAre44PointTargets` (`:219`, walnut half; asserted at 48 dp, the Android minimum touch target, for the chip, the box and the row; the parrot half is ASV-587's), `atTheLargestTextSizeAWalnutRowWithChipsFitsTheScreen` (`:242`; the golden-coconut row at font scale 2.0 in a 402 dp wide host fits its width and its title wraps; the `fontScale` pattern of `StardewRowControlTest`). **Evidence:** the five cases pass (5 / 5); mutations 1–9 below each fail a named case.
- [x] `IslandRowsScreenshotTest`: the two golden pairs above recorded on the Mac, matched on Linux CI, and listed in the PR. **Evidence:** `island_counter_card_{light,dark}.png`, `island_walnut_row_{light,dark}.png` recorded with `recordRoborazziDebug` (this ticket's test only), each viewed; CI's Linux `verifyRoborazziDebug` compares them exactly (no threshold). Light and dark are byte-identical: the Stardew palette is one table for both appearances (`StardewColors.light` = `dark`), and the shots draw on `surfaceScreen`, not the backdrop art.
- [x] Validate command green (`.claude/sprint-config.json`). **Evidence:** Close-out "Validate".

## Decisions taken by agents

| Decision | Why |
|---|---|
| Ports about 303 iOS lines: `IslandViews.swift:10-16, 88-240, 337-374` (about 200) and the five cases (about 103). | PROCESS ticket size. |
| iOS's 44 pt targets are asserted as 48 dp of touch bounds, beside a laid-out 44 dp. | The ticket asks for the platform's 48 dp minimum touch target. Correction (review of #358): the earlier ports ASV-486 / 487 assert the laid-out 44 dp (`assertHeightIsAtLeast(44.dp)`, e.g. `SaveImportScreenTest.kt:158`), not 48; this ticket asserts both. |
| iOS's largest text size is ported as font scale 2.0 in a 402 dp wide host. | `StardewRowControlTest`'s precedent; 402 is the iOS width the case measures (`IslandScreenTests.swift:535-536`). |
| The chip draws its name only, no sprite (Scope said "sprite and name"). | D1: iOS `IslandChip` (`IslandViews.swift:202-217`) is a `.stardew` button around `Text(title)`; no sprite is drawn on either island screen. |
| The walnut row is its own `Row` on the row's glass (`StardewRowMetric.gap`, `surfaceRow`, `StardewCheckbox`), not a `StardewRow` call. | iOS `WalnutRowView` is its own `HStack`, not `StardewRow`: `StardewRow` has no slot for the detail, "Needs" badge, solution and chip flow under the title (its `control` goes under the title only at the accessibility sizes). Same metrics and surface, no new design component. |
| The chip is `StardewButton` with `width(IntrinsicSize.Max)` and a minimum of 84 × 68 dp. | iOS frames the text at least 44 pt each way inside `.stardew`'s 20 / 12 pt padding (`IslandViews.swift:208-213`, `StardewButtonStyles.swift:39-43`); `IntrinsicSize.Max` is iOS `IslandChipWidth`: the one-line width, capped by the width offered, so the text wraps. |
| `IslandFlow` is Compose `FlowRow` with `xs` between chips and lines. | iOS `IslandFlow` (`:337-374`) is a left-to-right wrapping layout with one spacing; `FlowRow` is the same, already used by `StardewRow`'s tags line. |
| The 44 pt case asserts both the laid-out size (≥ 44 dp, iOS) and the touch bounds (≥ 48 dp, Android); the box is hosted with a tap (`onToggle`). | The box is 44 dp by design (`StardewNamedSize.Row.boxSide`); Compose expands a clickable's touch bounds to 48 dp, which is the Android rule. Touch bounds alone passed a chip drawn as bare text (mutation 7), so the laid-out 44 dp half keeps the case honest. |
| `atTheLargestTextSize…` adds one check beyond iOS: "Golden Coconut" offered a 160 dp line wraps inside it. | At font scale 2.0 the Android chip is 281 dp on one line, inside iOS's 282 dp column, so the ported check alone passed an uncapped chip (mutation 8). |
| The title's line count is exposed as a test-only semantics property (`WalnutRowTitleLines`). | The row clears its children's semantics (one stop), so a test cannot read the title's layout; precedent `StardewSparkleRunning` (`StardewProGate.kt`). |
| `WalnutRowTest` runs in Robolectric's native graphics mode and on a `w420dp-h3000dp-mdpi` screen. | Legacy graphics measures text as zero-height, so font scale never reached the row; the default 320 dp screen is narrower than iOS's 402. |
| Test rows come from `WalnutTrackerModel.state(...)` (pure) over `IslandFixtures` or the shipped tables; no database. | The cases test drawing; the model's writes are ASV-581's. The shared helper `WalnutRowFixtures` lives in `WalnutRowTest.kt` (no new file). |

## Close-out

- **Done.** `ui/island/IslandChip.kt`: `IslandMetric` (`rowInset`, `target`), `IslandChip(title, modifier, onClick)`, `IslandFlow(modifier, spacing, content)`. `ui/island/WalnutRow.kt`: `WalnutRowView(row, toggle, perform, modifier)` (one TalkBack stop: label `row.accessibilityLabel`, state "Done" / "Not done", a button, selected once found, `onClick` = toggle; custom actions "Mark done" / "Mark not done" then `row.actions`), `WalnutControls(row, perform, modifier)`, `walnutRowTag(id)` (`island.walnut.<id>`), `WalnutRowTitleLines`. `ui/island/IslandCounterCard.kt`: `IslandCounterCard(counter, modifier, hint)` (`ISLAND_COUNTER_TAG` = `island.counter`; the found, balance and hint lines each a stop, the Qi line and its 4 dp bar one stop with a progress range).
- **Tests** (12 new): `WalnutRowTest` 8 (the five iOS cases by name, plus three from the review of #358: `aFoundRowIsSelectedAndOffersMarkNotDone`, `tappingTheBoxInAWalnutRowTicksIt`, `chipsThatDoNotFitWrapOntoTheNextLine`; `theCounterCardDrawsQisRoomStates` also asserts the Qi line and bar are one node with its progress), `IslandRowsScreenshotTest` 4 (two golden pairs).
- **Goldens:** `island_counter_card_light.png`, `island_counter_card_dark.png` (0 found; then 100 found, "Qi's Walnut Room: Unlocked", with the Field Office hint), `island_walnut_row_light.png`, `island_walnut_row_dark.png` (the shipped golden-coconut row hidden, its "Reveal solution" and "Golden Coconut" chips; the fixture's "A lion plays a memory game." revealed with "Needs: Island West").
- **Mutations** (11 of 11 killed; table in the PR body): (1) found and balance merged into one stop → `theCounterCardDrawsQisRoomStates`; (2) the row's `clearAndSetSemantics` made `semantics` (children kept) → `aWalnutRowWithChips…`; (3) the row's actions built from the chips only (no "Reveal solution") → `aWalnutRowWithChips…`; (4) the box's action put last → `aWalnutRowWithChips…`; (5) "Reveal solution" drawn even when revealed → `everyDrawnControl…`; (6) a chip's tap reveals instead of opening its item → `everyDrawnControl…`; (7) the chip drawn as bare text with a button role → `theChipsBoxesAndRows…`, `atTheLargestTextSize…`; (8) the chip's width uncapped (`wrapContentWidth(unbounded = true)`) → `atTheLargestTextSize…`; (9) the title on one line (`maxLines = 1`) → `atTheLargestTextSize…`; review of #358: (10) the row's box drawn with `onToggle = null` → `tappingTheBoxInAWalnutRowTicksIt`; (11) `IslandFlow` as a `Row` instead of a `FlowRow` → `chipsThatDoNotFitWrapOntoTheNextLine`.
- **Validate.** `assembleDebug lintDebug performanceTest` BUILD SUCCESSFUL; `testDebugUnitTest verifyRoborazziDebug` BUILD SUCCESSFUL (423 classes, 4146 tests, 0 failures; the first run hit the known JDK 21.0.2 C2 crash in `SQLiteOpenHelper.getDatabaseLocked` and passed with it and `rawQueryWithFactory` excluded through `JAVA_TOOL_OPTIONS` in this agent's shell only); the four Python checks print ok.
- **Locks.** None: nothing here writes.

### Notes for dependent tickets

- ASV-586: draw `IslandCounterCard(state.counter, hint = state.fieldOfficeHint)` under the locked banner; each row `WalnutRowView(row, toggle = { launchEdit { model.toggle(row.id) } }, perform = { model.perform(it, row.id) })` (A13), inside `Modifier.stardewRowInset()` (iOS `IslandMetric.rowInset`). Test tags: `island.counter`, `island.walnut.<id>`.
- ASV-587: the parrot row's 44 pt half of `theChipsBoxesAndRowsAre44PointTargets` can follow `WalnutRowTest`'s pattern (laid out ≥ 44 dp, touch ≥ 48 dp); `IslandMetric.target` is the row's minimum height.
- ASV-588: `IslandChip(chip.name) { model.open(chip.itemId) }` inside `IslandFlow { … }`; the chip is a button named by its visible text; the trade row's custom action label is `chip.actionName`. Host tests need `@GraphicsMode(NATIVE)` for any text-size check.
