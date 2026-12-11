# ASV-509: Draw the festival page's prize shop: "I have N", its stepper and the marked rows

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | ASV-508 (`ui/calendar/FestivalDetailScreen.kt`), ASV-503 (`calendar/PrizeShopModel.kt`), ASV-500 (`ui/calendar/CalendarRoutes.kt` `festival/{id}` on every tab) |

**Parity row:** `docs/parity/MATRIX.md` → Calendar + festivals
**iOS reference (at `034ccf35`):** `Packages/CalendarFeature/Sources/CalendarFeature/FestivalViews.swift:209-259` (`PrizeShopSection`: the plank titled "<currency> shop" / "<currency> prizes", the explanation, the "I have" field and stepper, a row per prize read "<title>, <subtitle>[, Affordable / Reached]", a tap opens the item), `:261-289` (`PrizeShopHaveField`: number pad, digits only, at least 44 pt), `:291-326` (`PrizeShopStepperRow`: an adjustable stop named "I have", value "N <currency plural>", ± 1 within 0…999); `FestivalViews.swift:66-112` (the section sits between "Bring this" and "Shop"). Tests: `FestivalScreenTests.swift:119` `testThePrizeShopDrawsItsFieldStepperAndMarks`, `:152` `testTheHaveFieldsBoxIsAtLeast44Points`; `Packages/AppShell/Tests/AppShellTests/FestivalsWiringTests.swift:55` `testShopAndPrizeRowsOpenTheSharedItemDetail`.

## Scope

- `ui/calendar/PrizeShopSection.kt` (new): the plank, the explanation, an "I have" text field (`KeyboardType.Number`, its text through `PrizeShopModel.setHave(text)`), a stepper (`StardewStepperCard`, `ui/design/StardewFactCard.kt:92`, or the shared stepper row) with content description "I have" and state "N Calico Eggs", the rows with their "Affordable" / "Reached" word; each row opens its item page. The count is `rememberSaveable` (A13); it is never saved to the farm (iOS keeps it in memory).
- `ui/calendar/FestivalDetailScreen.kt` (ASV-508's file, edit): draws the section where iOS does, when the festival has a prize shop.

## Out of scope

- Any saved state for "I have N" (iOS has none).

**Files:** new `ui/calendar/PrizeShopSection.kt`; edit `ui/calendar/FestivalDetailScreen.kt`; tests edit `test/…/ui/calendar/{FestivalScreenTest,FestivalScreenshotTest}.kt`; goldens `calendar_festival_prize_shop_light.png` and `calendar_festival_prize_shop_dark.png` (the dark one added at ASV-508's note). About 220 lines.

## Acceptance criteria

- [x] `FestivalScreenTest`: `thePrizeShopDrawsItsFieldStepperAndMarks` (the fixture desert festival with N = 20: the plank and the explanation; the field is a number field; the stepper's state "20 Calico Eggs", + gives 21, − gives 20; every row's node "<title>, <subtitle>[, <state>]" opens its item; "Cheap Thing, 10 Calico Eggs, Affordable" present), `theHaveFieldsBoxIsAtLeast44Dp`. **Evidence:** both pass (`FestivalScreenTest` 28/28); the field's number keyboard is read from the focused editor's `EditorInfo.inputType` (`TYPE_CLASS_NUMBER`); killed by mutations M1–M4, M7, M8.
- [x] Same test: `shopAndPrizeRowsOpenTheSharedItemDetail` (real tables: the Egg Festival's first stock row → `tab/Explore/item/<id>`; the Desert Festival's prize shop currency `(O)CalicoEgg` reads "Calico Eggs", its first prize row → its item route). **Evidence:** passes; killed by M3 (with `aPrizeRowPushStaysOnItsTabAndIHaveSurvivesBack`, the Farm and Today pushes).
- [x] Golden `calendar_festival_prize_shop_light.png` (Desert Festival, "I have 100"), exact on Linux. **Evidence:** recorded and looked at (with `_dark`): the facts, "Calico Egg shop", the card with "I have [100] Calico Eggs" and "I have 100 Calico Eggs − +", the 11 rows with every row costing 100 or less "Affordable" (Mummy Mask, 120, unmarked), Tips; no threshold (no scaled sprite); CI's `verifyRoborazziDebug` on Linux is the exactness check. The six `calendar_festival*` goldens of ASV-508 are unchanged.
- [x] Validate command green (`.claude/sprint-config.json`). **Evidence:** see Close-out.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Ports about 180 iOS lines: `FestivalViews.swift:209-326` 118, `FestivalScreenTests.swift:119-158` 40, `FestivalsWiringTests.swift:54-72` 19. | Budget (PROCESS); split from ASV-508 to keep that ticket in budget. |
| The count survives rotation (`rememberSaveable`) but not leaving the page. | iOS `PrizeShopViewModel.have` lives with the page's model (`FestivalViewModels.swift:289`); A13. |
| The "I have" edits write nothing to the tracker. | iOS: an edit, not a check-off (`FestivalsWiringTests.swift:75`), asserted in ASV-503. |
| The stepper is a row built in `PrizeShopSection.kt` (`PrizeShopStepperRow`), not `StardewStepperCard`. | iOS's stepper sits inside the shop's one card; the kit's card always draws its own (BACKLOG 15.6). The buttons repeat the kit's look (44 dp, no ripple, hidden from TalkBack); the TalkBack name / value / `setProgress` / Increase–Decrease follow the kit's card. |
| Neither stepper button is ever disabled; a step past 0 or 999 changes nothing. | iOS `Stepper(onIncrement:onDecrement:)` keeps both ends enabled; the model clamps (D1). |
| TalkBack's slider steps by one: a `setProgress` target above N adds one, below takes one; the range is the real 0…999. | iOS `accessibilityAdjustableAction` steps by one; the kit's card uses the same one-step rule. |
| "I have N" survives a tab switch, Back from an item and a process death (`rememberSaveable`, the field's text too). | A13; iOS keeps it with the page's view model, which lives as long as the pushed page. |
| `FestivalDetailScreen` and `PrizeShopSection` take a starting count (`prizeShopHave` / `initialHave`, 0 in the app). | The golden shows "I have 100" without typing into a focused field (a cursor in a golden); iOS's test sets the model's `have`. |
| The field shows the count back after each edit or step (`"1x0"` → `10`, a step → its count, cleared → empty with the "0" placeholder). | iOS `PrizeShopSection`'s `changed` closure and the stepper's `text = "\(have)"`. |
| A dark golden `calendar_festival_prize_shop_dark.png` is recorded too. | ASV-508's note for this ticket. |

## Close-out

- **Done.** `ui/calendar/PrizeShopSection.kt` (new): `PrizeShopMetric` (tags, "I have", field name, stepper value, the field's 88 dp least width), `PrizeShopSection` (plank `shop.title`; one card with the explanation, "I have" + field + currency, and the stepper row; a `StardewRow` per prize with `detail = stateText`, opening `shop.open(row)`), `PrizeShopHaveField` (`BasicTextField`, `KeyboardType.Number`, the button fill, at least 88 × 44 dp, TalkBack "I have, <currency>"), `PrizeShopStepperRow` (one stop "I have", value "N <currency>", `setProgress` and Increase / Decrease, − / + 44 dp never disabled). `ui/calendar/FestivalDetailScreen.kt`: draws the section between "Bring this" and "Shop" when `model.prizeShop` is set; `prizeShopHave` parameter. The rows push through `model.openItem` (ASV-508's `DisposableEffect`), so no new wiring.
- **Tests** (`FestivalScreenTest` 20 → 28): `thePrizeShopDrawsItsFieldStepperAndMarks`, `theHaveFieldsBoxIsAtLeast44Dp`, `theStepperStepsByOneWithinItsBoundsAndTheFieldReadsDigits` (touch, slider and actions; both bounds; digits only; cleared field), `anIHaveEditWritesNothingToTheFarm` (no tracker row after steps and typing: an edit of nothing saved, LANES rule 17), `theDerbysPrizesAreMarkedReached`, `shopAndPrizeRowsOpenTheSharedItemDetail` (Explore), `aPrizeRowPushStaysOnItsTabAndIHaveSurvivesBack` (Farm and Today, `ShellNavigator.currentRoute()`), `aRestoredPageKeepsIHave` (`StateRestorationTester`, swapped `ViewModelStoreOwner`). `FestivalScreenshotTest` 6 → 8 goldens.
- **Mutations** (10 of 10 killed, each against `FestivalScreenTest`; table in the PR body): slider target above N steps down; the row's state word dropped; a prize row opening nothing; a text keyboard; "I have" in `remember`; the section not drawn; the field's least width dropped; a step not shown back in the field; the field keeping raw text; − disabled at 0.
- **Validate.** `assembleDebug lintDebug performanceTest` BUILD SUCCESSFUL (no lint issue in the new file); `testDebugUnitTest verifyRoborazziDebug` BUILD SUCCESSFUL (409 classes, 4022 tests, 0 failures); the four Python checks print ok.
- **Locks.** None: nothing is written.

### Notes for the close-out (part 2)

- BACKLOG 15.6 now has its second caller (`PrizeShopStepperRow`, `ui/calendar/PrizeShopSection.kt`); the split of a card-less `StardewStepperRow` should move it and the Shops time stepper onto the kit's row.
- The field is the third hand-built number `BasicTextField` (Kill goals, farm settings); a kit `StardewNumberField` would be a design-kit follow-up, not parity.
