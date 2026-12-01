# ASV-211: Build the Community Center screen: bundles, season pills and the remixed slot picker

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | ASV-200, ASV-201, ASV-202, ASV-209 |

**Parity row:** `docs/parity/MATRIX.md` → Community Center (remixed, Joja, shopping list, slots)
**iOS reference (at `034ccf35`):** `Packages/CommunityCenterFeature/Sources/CommunityCenterFeature/CommunityCenterListViewController.swift:1-63` (layout and decisions SVG-174/206/207), `:64-68, 83-94` (Remixed line "Remixed bundles — change in Farm Settings"; the `.opens` row "What can I fill this season" over the controls row), `:113-170` (load, header, apply), `:172-261` (repaint, sections, plank header with "Change", "The game uses N of these" footer, `choose`), `:262-316` (row: box, sprite, `displayLabel`; box toggles; row opens its bundle), `:358-431` (`CommunityCenterOpensRow`; money rows draw the gold coin; sprite by resolved id); `CommunityCenterSlotHeader.swift:1-65`.

## Scope

- `…/ui/checklists/communitycenter/CommunityCenterScreen.kt` (new): bar "Community Center" with the farm's display name; `stardewBackground()`; `StardewListScreen` with placeholder "Search bundle items", Sort & filter (`StardewFilterSheet`), pill rows Season and Missing | All (ASV-202's menu); above the header's controls the opens row "What can I fill this season" → `communityCenter/shopping` (Coming soon until ASV-214); with Remixed on, a leading header line "Remixed bundles — change in Farm Settings".
- One section per bundle (ASV-202 `sections`): a `StardewPlank` `Progress` header (name, `n / needed`); on a remixed slot with options a `StardewMenuButton` "Change" under the plank (ASV-209; options from `changeOptions`, value = shown bundle) calling `choose`; rows `StardewRow` with checkbox (toggles through ASV-201), sprite (item id's `spriteKey`; money rows `Gold`), title `displayLabel`; a row tap opens `bundle/{name}`; the pick note as the section footer (`StardewHeaderFooter`).
- Empty state row and its way out (search first, then season); re-reads progress on return (Flows).
- `…/ui/checklists/communitycenter/CommunityCenterRoutes.kt`: `tab/Checklists/communityCenter` renders this screen.

Files: `…/ui/checklists/communitycenter/CommunityCenterScreen.kt`, `…/ui/checklists/communitycenter/CommunityCenterStrings.kt`, `…/ui/checklists/communitycenter/CommunityCenterRoutes.kt`, `test/…/ui/checklists/communitycenter/CommunityCenterScreenTest.kt`, `test/…/ui/checklists/communitycenter/CommunityCenterScreenshotTest.kt`, goldens `cc_list_*`.

## Out of scope

- The Joja state (ASV-213), the bundle screen (ASV-212), the shopping list (ASV-214). Add to to-do (S6). Check-off sound, review prompt, ad quiet period (S8). Co-op player chip (S6).

## Acceptance criteria

- [x] `CommunityCenterScreenTest` (Robolectric + Compose): the Checklists hub's "Community Center" row opens this screen; ticking Parsnip's box stores `ccStandard` / `spring-crops-bundle.(O)24` and the plank reads `1 / 4` (Spring Crops `needed` from `Bundles.json`); Spring pill hides a Summer-only row; Missing hides a finished bundle; on a remixed farm the Remixed line shows, "Change" on `bulletin-board-1` lists its options with the shown one marked, and choosing Spirit's Eve stores `ccRemix` / `slot.bulletin-board-1` = `spirits-eve-bundle` and redraws; a row tap opens `tab/Checklists/bundle/Spring Crops Bundle`.
- [x] Goldens `cc_list_{light,dark}`, `cc_list_remixed_light`, `cc_list_spring_missing_light` at a tie-free size (as ASV-168).
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| `CommunityCenterStrings` moves out of `CommunityCenterRoutes.kt` into its own `CommunityCenterStrings.kt` (both on the Files line); the screen's words are there, English constants. | One home for the feature's words, as Museum/Fishing/Cooking; S9 (D9) moves them to string resources with the rest (ASV-009 precedent: no `res/values` edits before S9). |
| The pick footer is `CommunityCenterStrings.pickNote(itemPickCount)`, built from the bundle's `itemPickCount`, not ASV-201's English `CcBundle.pickNote`. | Orchestrator's binding note; keeps the words in the feature's strings file for S9. |
| The header is composed from `StardewListHeader` + `StardewListEmptyState` in the screen's own `LazyColumn`, in `StardewListScreen`'s order, rather than through `StardewListScreen`. | `StardewListScreen` has no top slot (iOS `StardewListHeader.topView`) for "What can I fill this season" over the controls row, and iOS keeps the Remixed line (a leading section) above the empty state's row; `ui/design/` is outside the Files line. |
| The rooms reload keyed on the farm's id **and** its Remixed flag. | `CommunityCenterRooms.rooms` snapshots the Remixed setting; keying on the id alone would keep the old set after Farm Settings switches it. A day or season change still keeps the list. |
| Row sprite follows iOS `deps.sprite(itemID ?? bundleItemIDForName(name), name)`: money rows `Gold`; a quality row ("Ancient Fruit (Gold Quality)") its base item (iOS `baseName(ofQualityRow:)`); an id draws its `spriteKey` or nothing; no id, its name. | Parity with the iOS host's lookup (`AppShellCoordinator.swift:2328-2341`, `AppShellDependencies.swift:51-58`); binding note "no-`spriteKey` item draws nothing". |
| The Remixed line and the pick footer are `StardewHeaderFooter(inset = false)` (full width), the line in `subheadline`. | iOS's list is a plain table: its section header/footer surfaces span the width. |
| The two iOS `CommunityCenterRemixTests` left by ASV-202 are ported in `CommunityCenterScreenTest` on the real tables (remixed Spring Crops: 6 rows, Carrot `(UNSOURCED)` last in-game; open bundle = remixed Summer Crops, 5 rows). | iOS's fixture bundles differ; the real table is what ships. Hide-completed asserts through `sections()` and `emptyState()` over the flattened rooms, as the list reads them. |
| `launchEdit` comes from `ui/villagers` (PR #122, which moves it to `ui/design/StardewEdits.kt`, is still open). | Orchestrator's binding note. |
| Goldens at `w410dp-h1000dp-xhdpi`, no threshold. | The Museum list's size: same row sprites, planks and coin, exact on Linux CI. |

## Close-out

- `CommunityCenterScreen.kt` (new): bar + farm line, shopping row over `StardewListHeader` ("Search bundle items", Sort & filter, Season and Missing | All pills from ASV-202's menu), Remixed line, per bundle a sticky plank (+ "Change" `StardewMenuButton` on a Remixed slot with options), check-off rows, pick footer; empty state clears the search first, then the season / shows completed. Rows open `bundle/{name}`; the shopping row `communityCenter/shopping` (still Coming soon).
- `CommunityCenterRoutes.kt`: `tab/Checklists/communityCenter` renders the screen; `CommunityCenterStrings` moved to `CommunityCenterStrings.kt`.
- `CommunityCenterScreenTest` (14 tests: every criterion through the shell from the hub row, plus shopping row, pick footer, search, sprites, and the two iOS `CommunityCenterRemixTests` ports). `CommunityCenterScreenshotTest`: goldens `cc_list_light`, `cc_list_dark`, `cc_list_remixed_light`, `cc_list_spring_missing_light` at `w410dp-h1000dp-xhdpi`, no threshold.
- Validate command: `BUILD SUCCESSFUL`, reference data ok, `missing 0`, `guidedata check ok: 79 files match MANIFEST.json`, `v4 id map and seed databases up to date`.
- Follow-ups: the screen's words to string resources with S9 (D9); `launchEdit` import to `ui/design/StardewEdits.kt` once PR #122 merges.
