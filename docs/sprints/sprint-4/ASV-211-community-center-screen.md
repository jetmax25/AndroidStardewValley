# ASV-211: Build the Community Center screen: bundles, season pills and the remixed slot picker

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-200, ASV-201, ASV-202, ASV-209 |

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

- [ ] `CommunityCenterScreenTest` (Robolectric + Compose): the Checklists hub's "Community Center" row opens this screen; ticking Parsnip's box stores `ccStandard` / `spring-crops-bundle.(O)24` and the plank reads `1 / 4` (Spring Crops `needed` from `Bundles.json`); Spring pill hides a Summer-only row; Missing hides a finished bundle; on a remixed farm the Remixed line shows, "Change" on `bulletin-board-1` lists its options with the shown one marked, and choosing Spirit's Eve stores `ccRemix` / `slot.bulletin-board-1` = `spirits-eve-bundle` and redraws; a row tap opens `tab/Checklists/bundle/Spring Crops Bundle`.
- [ ] Goldens `cc_list_{light,dark}`, `cc_list_remixed_light`, `cc_list_spring_missing_light` at a tie-free size (as ASV-168).
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out

(Implementer fills.)
