# ASV-423: Build the harvest calculator

| Status | Layer | Depends on |
|--------|-------|------------|
| done | ui | ASV-421 (`CropsRoutes.kt`), ASV-422 |

**Parity row:** `docs/parity/MATRIX.md` → Crops (profit, best use)
**iOS reference (at `034ccf35`):** `Packages/CropsFeature/Sources/CropsFeature/HarvestCalculatorView.swift` (entry plank; steppers "Planted: Season D" :40, "Year N" 1…99 :46, "How many: N" 1…999 :54; pickers Season :43, Fertilizer ("No fertilizer") :48, Where :51; toggles "Agriculturist" :58, "Paddy near water" :60 for a paddy crop; "Harvest N: …" lines :73; plank "Profit per day" :84 with the Quality / Raw / Keg / Jar table; toggles "Artisan" :104, "Tiller" :105; best use with its Quality picker :122-139 and "See all"; "Add planting" and its confirmation; the "My plantings" row), `CropDetailViewController.swift:189-220` (bar "Harvest calculator" with the farm line); tests `CropsPlanningTests.swift` (`testTheCropDetailsCalculatorRowPushesTheCalculatorAndItsPlantingsRow`, `testTheCalculatorScreenComposesEveryPartAndItsControlsAct`), `CropsBestUseTests.swift` (`testTheSectionIsDrawnAndSeeAllActs`).

## Scope

- `ui/crops/HarvestCalculatorScreen.kt`: every part above over `HarvestCalculatorModel` (ASV-422). Toggle rows are `StardewRow` with a `StardewSwitch` (`ui/design/StardewControls.kt:54`) control, steppers `StardewStepperCard` (`ui/design/StardewFactCard.kt:92`) or the feature's own row; no new `ui/design` component (BACKLOG 2.10's toggle row stays later). Writes go through `launchEdit` (`ui/design/StardewEdits.kt`) and the page stays open (iOS reloads in place, A12). Inputs are `rememberSaveable` (A13).
- "See all" pushes `machines/calculator?input={itemId}` on the same tab (ASV-400 registers it on every tab: Coming soon until sprint 6b ASV-464). "My plantings" pushes `crops/plantings` (ASV-424).
- `ui/crops/CropsRoutes.kt`: `crop/{itemId}/calculator` renders it; its model is the page's own (`rememberCoroutineScope`, A14 "a page's own model").

## Out of scope

- The chain calculator screen (sprint 6b). My plantings (ASV-424).

**Files:** new `ui/crops/HarvestCalculatorScreen.kt`, `ui/crops/CropsRoutes.kt`; tests `test/…/ui/crops/{HarvestCalculatorScreenTest,HarvestCalculatorScreenshotTest}.kt`, goldens `harvest_calculator_{light,dark}.png`. About 500 lines.

## Acceptance criteria

- [x] `HarvestCalculatorScreenTest` (`RoomTestDb`): ports `testTheCropDetailsCalculatorRowPushesTheCalculatorAndItsPlantingsRow`, `testTheCalculatorScreenComposesEveryPartAndItsControlsAct`, `testTheSectionIsDrawnAndSeeAllActs`; choosing Speed-Gro changes the "Harvest 1" line; Artisan on persists `professionToggles/artisan = on` for the host and Tiller stays off; **Add planting** shows the confirmation and one `plantings` row; "See all" lands on `tab/Farm/machines/calculator?input=…` (`ShellNavigator.currentRoute()`).
- [x] Goldens `harvest_calculator_light`, `harvest_calculator_dark` (Blueberry, Summer 1).
- [x] Validate command green. **Close-out:** CI `build` green on PR #249's head `63cc1cc9` (the full validate command on Linux).

## Decisions taken by agents

| Decision | Why |
|---|---|
| **Recorded extra (orchestrator note 1):** `crops/CropsText.kt` holds the calculator's words ("Harvest calculator", "Fertilizer", "Where", "Quality", "Agriculturist", "Paddy near water", "Profit per day", "Artisan", "Tiller", "Planted: Season D", "Year N", "How many: N", "Harvest N: …", "1. Keg", the profit row's spoken line). | One words object for Crops (ASV-419, ASV-422); the screen file keeps only tags and sizes. |
| **Orchestrator note 2:** `CropsText.goldPerDay` now rounds through the same printf rounding as `figure` (exact `BigDecimal`, `HALF_EVEN`, a negative zero kept), shared as a private `printf(value, scale)`. | iOS `String(format: "%.2f")` is C printf: 0.125 gives "0.12"; Java's `String.format` rounds HALF_UP and gave "0.13". New `test/…/crops/CropsTextTest.kt` pins 0.125 → "0.12", 0.375 → "0.38", 2.625 → "2.62", 1.005 → "1", -0.001 → "-0", and shows Java's "0.13". No crop in `Crops.json` changes its shown text (the crop page and list tests are unchanged and pass). |
| **Orchestrator note 3:** `CropsText.seasonTitle` returns `Season.displayName` (ASV-441). | Same text ("Spring"): both are `raw` with the first letter upper case. `CropsTextTest.seasonTitle_isTheSeasonsDisplayName`. The function stays because ASV-421's crop page calls it. |
| **Orchestrator note 4:** the page's source collects `HarvestCalculatorModel.state()` with `flowOn(Dispatchers.Default)`, so FarmCalc's work never runs on the main thread. | The model's `state()` computes on its collector's thread. |
| **Orchestrator note 5:** the calculator half of iOS `testTheChipsAndThePlantingRowOpenTheirItems` is ported (`testTheChipsAndThePlantingRowOpenTheirItems_theCalculatorsChips`): with Speed-Gro the chips are the item, the seed and the fertilizer ("Open Cauliflower", "Open Cauliflower Seeds", "Open Speed-Gro"), opening `(O)190`, `(O)474`, `(O)465`. | ASV-421 ported the fruit tree half; the planting row's half is My plantings' (ASV-424). |
| **Orchestrator note 6 (recorded extra):** `test/…/skills/SkillsProgressTest.kt` gains `aToggleFromAStoredValue_readsInsideTheLock`: Artisan stored on, one writer turns it off (its read held by a query-callback gate), a second turns it on. | The ASV-422 lock test started from no stored toggles. Own database, store on `Dispatchers.IO`, writers on a two-thread pool, each `runBlocking` in `withTimeout`. Proof: with `setToggle`'s read moved outside the lock the test failed ("the later write decided from a stale read expected:<on> but was:<null>"); the code was restored. |
| **Orchestrator note 7:** the bar ("Harvest calculator" and the shell's farm line) is drawn from the first frame. Only the body waits for the tables. `theFirstFrame_hasThePagesOwnTitle` holds the clock (ASV-413's pattern). | The bar's words do not depend on the crop. Proof: with the bar moved inside the loaded branch the test failed (no "Harvest calculator" heading in the first frame); the code was restored. |
| Co-op: the source builds one model per current farm id and that farm's viewed player (`CoopPlayers.viewedPlayer(farmId)`, distinct), never the activity's `viewedPlayer` flow. Artisan and Tiller look up `CoopPlayers.viewedPlayerId(farmId)` when the write runs: they write through the model when that is the player it draws, else through a one-off `SkillsProgress` for that player (same process-wide lock). The inputs carry over a player switch. | Dispatch rules; `HarvestCalculatorModel` (ASV-422, not this ticket's file) fixes its player at construction, so the write-time lookup is the screen source's. `coop_artisanLandsOnThePlayerViewedAtWriteTime`. |
| The page's model is held by a remembered `HarvestCalculatorSource` in a child scope of the page's `rememberCoroutineScope`, cancelled on dispose, not a `ViewModel`. | Ticket: "its model is the page's own (`rememberCoroutineScope`, A14)". The inputs survive recreation through `rememberSaveable` with `HarvestCalculatorMetric.inputsSaver` (the model's `saved()` / `restore()`). |
| The pickers (Season, Fertilizer, Where, Best use Quality) are `StardewMenuButton`s titled "Season: Spring", as Farm Settings' menus. | iOS `CropMenuPicker` is a row with the title and the value on the trailing side; no `ui/design` menu row exists, and the ticket adds no `ui/design` component. TalkBack reads "Season: Spring" with the value as its state. |
| The steppers are separate `StardewStepperCard`s, and the toggles are `StardewSwitch` cards, not rows inside one card as on iOS. TalkBack names the steppers "Planted" / "Year" / "How many", with the value as the state. | `StardewStepperCard` and `StardewSwitch` are cards themselves; alpha first (no layout polish). |
| No Report button on the calculator. | Only the crop page is a `ReportableScreen` (LANES rule 7). |
| An id `Crops.json` does not hold, or no farm: the bar alone. | As ASV-421's unknown id; `anUnknownId_showsTheBarAlone`. |
| Goldens: Blueberry, Summer 1, year 1 at `w410dp-h1900dp-xhdpi` (the whole page). The page draws no sprites (the chips are buttons of words, as iOS's). | Exact with no threshold (LANES rule 4). |

## Close-out

Done. New `…/ui/crops/HarvestCalculatorScreen.kt` (the screen, `HarvestCalculatorSource`, `HarvestCalculatorMetric`). `…/ui/crops/CropsRoutes.kt` renders it on `crop/{itemId}/calculator` on every tab. New tests `test/…/ui/crops/{HarvestCalculatorScreenTest,HarvestCalculatorScreenshotTest}.kt`. Goldens `harvest_calculator_light`, `harvest_calculator_dark`. Recorded extras: `crops/CropsText.kt` (labels, `goldPerDay` rounding, `seasonTitle`), new `test/…/crops/CropsTextTest.kt`, and `test/…/skills/SkillsProgressTest.kt` (one gated race case).

- `HarvestCalculatorScreenTest` 13/13 (`RoomTestDb`), covering:
  - the three iOS ports;
  - the chips half of `testTheChipsAndThePlantingRowOpenTheirItems`;
  - Speed-Gro moves "Harvest 1" from Spring 13 to Spring 11 (12 → 10 days);
  - the steppers;
  - Artisan on stores `professionToggles/artisan = on` for the host, with Tiller absent and no completion flag;
  - **Add planting** shows "Added 1 Cauliflower, planted Spring 1, year 1" and stores one planting plus the index;
  - "See all" lands on `tab/Farm/machines/calculator?input=(O)258` (`currentRoute()`);
  - the crop page's row → `tab/Farm/crop/(O)190/calculator` → "My plantings" → `tab/Farm/crops/plantings`;
  - the first-frame bar;
  - an unknown id;
  - co-op write-time player;
  - the saved-state round trip.
- UI waits use the plural `fetchSemanticsNodes()` only.
- `HarvestCalculatorScreenshotTest` 2/2, exact, no threshold.
- `CropsTextTest` 4/4. `SkillsProgressTest` with the new stored-toggle race passes; it failed with the read moved out of the lock (Decisions).
- `ui.crops.*`, `crops.*`, `farmcalc.*`, `skills.*` (244 tests, 0 failures) and `lintDebug` green with a 4 GB heap.
