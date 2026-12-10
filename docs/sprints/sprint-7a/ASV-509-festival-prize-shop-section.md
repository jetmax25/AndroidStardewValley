# ASV-509: Draw the festival page's prize shop: "I have N", its stepper and the marked rows

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-508 (`ui/calendar/FestivalDetailScreen.kt`), ASV-503 (`calendar/PrizeShopModel.kt`), ASV-500 (`ui/calendar/CalendarRoutes.kt` `festival/{id}` on every tab) |

**Parity row:** `docs/parity/MATRIX.md` → Calendar + festivals
**iOS reference (at `034ccf35`):** `Packages/CalendarFeature/Sources/CalendarFeature/FestivalViews.swift:209-259` (`PrizeShopSection`: the plank titled "<currency> shop" / "<currency> prizes", the explanation, the "I have" field and stepper, a row per prize read "<title>, <subtitle>[, Affordable / Reached]", a tap opens the item), `:261-289` (`PrizeShopHaveField`: number pad, digits only, at least 44 pt), `:291-326` (`PrizeShopStepperRow`: an adjustable stop named "I have", value "N <currency plural>", ± 1 within 0…999); `FestivalViews.swift:66-112` (the section sits between "Bring this" and "Shop"). Tests: `FestivalScreenTests.swift:119` `testThePrizeShopDrawsItsFieldStepperAndMarks`, `:152` `testTheHaveFieldsBoxIsAtLeast44Points`; `Packages/AppShell/Tests/AppShellTests/FestivalsWiringTests.swift:55` `testShopAndPrizeRowsOpenTheSharedItemDetail`.

## Scope

- `ui/calendar/PrizeShopSection.kt` (new): the plank, the explanation, an "I have" text field (`KeyboardType.Number`, its text through `PrizeShopModel.setHave(text)`), a stepper (`StardewStepperCard`, `ui/design/StardewFactCard.kt:92`, or the shared stepper row) with content description "I have" and state "N Calico Eggs", the rows with their "Affordable" / "Reached" word; each row opens its item page. The count is `rememberSaveable` (A13); it is never saved to the farm (iOS keeps it in memory).
- `ui/calendar/FestivalDetailScreen.kt` (ASV-508's file, edit): draws the section where iOS does, when the festival has a prize shop.

## Out of scope

- Any saved state for "I have N" (iOS has none).

**Files:** new `ui/calendar/PrizeShopSection.kt`; edit `ui/calendar/FestivalDetailScreen.kt`; tests edit `test/…/ui/calendar/{FestivalScreenTest,FestivalScreenshotTest}.kt`; golden `calendar_festival_prize_shop_light.png`. About 220 lines.

## Acceptance criteria

- [ ] `FestivalScreenTest`: `thePrizeShopDrawsItsFieldStepperAndMarks` (the fixture desert festival with N = 20: the plank and the explanation; the field is a number field; the stepper's state "20 Calico Eggs", + gives 21, − gives 20; every row's node "<title>, <subtitle>[, <state>]" opens its item; "Cheap Thing, 10 Calico Eggs, Affordable" present), `theHaveFieldsBoxIsAtLeast44Dp`.
- [ ] Same test: `shopAndPrizeRowsOpenTheSharedItemDetail` (real tables: the Egg Festival's first stock row → `tab/Explore/item/<id>`; the Desert Festival's prize shop currency `(O)CalicoEgg` reads "Calico Eggs", its first prize row → its item route).
- [ ] Golden `calendar_festival_prize_shop_light.png` (Desert Festival, "I have 100"), exact on Linux.
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Ports about 180 iOS lines: `FestivalViews.swift:209-326` 118, `FestivalScreenTests.swift:119-158` 40, `FestivalsWiringTests.swift:54-72` 19. | Budget (PROCESS); split from ASV-508 to keep that ticket in budget. |
| The count survives rotation (`rememberSaveable`) but not leaving the page. | iOS `PrizeShopViewModel.have` lives with the page's model (`FestivalViewModels.swift:289`); A13. |
| The "I have" edits write nothing to the tracker. | iOS: an edit, not a check-off (`FestivalsWiringTests.swift:75`), asserted in ASV-503. |

## Close-out

(Implementer fills.)
