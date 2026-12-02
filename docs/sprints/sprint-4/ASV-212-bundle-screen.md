# ASV-212: Build the bundle screen: one bundle's items with seasons, Traveling Cart and Details

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | ASV-211 (shared `CommunityCenterRoutes.kt`; also needs ASV-201, ASV-202) |

**Parity row:** `docs/parity/MATRIX.md` → Community Center (remixed, Joja, shopping list, slots)
**iOS reference (at `034ccf35`):** `Packages/CommunityCenterFeature/Sources/CommunityCenterFeature/ItemInfoDetailViewController.swift:1-46` (layout; row tap and box both check off; own list header, same list id), `:142-200` (apply, search, repaint from the store, plank header, pick-note footer), `:196-260` (row: box, sprite, `displayLabel`, tags = a season icon per season then `Traveling_Cart`, each named for TalkBack; Details button opens the item, none for money rows; a quality row opens its base item), `:262-293` (Details button: visible "Details", label "Details for <name>"); `CommunityCenterFeature.swift:83-93` (`makeBundleDetail(name:)`: by name in the farm's rooms); `AppShellCoordinator.swift:2236-2244` (unknown name → the Community Center screen).

## Scope

- `…/ui/checklists/communitycenter/BundleScreen.kt` (new): bar = the bundle's name with the farm line; `StardewListScreen` (placeholder "Search bundle items", Season and Missing | All pills, list id `communityCenter.items` shared with the list); the bundle's `Progress` plank; rows: checkbox, sprite, `displayLabel`, tags (season icons in season order, then `Traveling_Cart`), a "Details" `StardewButton` opening the item on this tab (none for money rows); row tap checks off; pick-note footer; "No results for …" row when the search alone empties it.
- `CommunityCenterRoutes.kt`: `tab/<key>/bundle/{name}` renders it on every tab; a name not in the farm's rooms shows the Community Center screen instead (iOS `2236-2244`).

Files: `…/ui/checklists/communitycenter/BundleScreen.kt`, `…/ui/checklists/communitycenter/CommunityCenterRoutes.kt`, `…/ui/checklists/communitycenter/CommunityCenterStrings.kt`, `test/…/ui/checklists/communitycenter/BundleScreenTest.kt`, `test/…/ui/checklists/communitycenter/BundleScreenshotTest.kt`, goldens `cc_bundle_*`.

## Out of scope

- "Add to to-do" (iOS SVG-414: needs Notes & to-dos, S6; hidden here as iOS hides it with no host link). Beside-the-list on tablets (S9).

## Acceptance criteria

- [x] `BundleScreenTest`: Spring Crops Bundle lists its 4 rows (from `Bundles.json`), Parsnip tagged Spring; a row tap and its box both toggle `ccStandard` / `spring-crops-bundle.(O)24`; "Details" on Parsnip opens `item/(O)24` on the same tab; a Vault money row has no Details; a search result `bundle:spring-crops-bundle` from the Explore hub opens this screen on Explore; `bundle/Nope` shows the Community Center screen.
- [x] Goldens `cc_bundle_{light,dark}`, `cc_bundle_remixed_pick_note_light`.
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| The "Details" `StardewButton` sits beside the row's glass, not inside it; the row also carries a TalkBack custom action "Details". This differs from iOS, where Details is a plain (unfilled) button inside the glass, in `StardewRowCell.accessory` (`StardewRow.swift:400-405`, SVG-174; under the title at the accessibility sizes, SVG-150), the row stays the one VoiceOver stop (`StardewRow.swift:419-423`), and Details is reached through the row's custom action "Details" (`ItemInfoDetailViewController.swift:220-231`). **Superseded by ASV-265**, which adds the slot and moves Details into it. | `StardewRow` had no slot inside its glass, and adding one meant editing `ui/design/StardewRow.kt`, outside this ticket's Files (follow-up ASV-265). |
| The plank and the pick-note footer stay drawn over the empty state and the "No results" row, so the empty state is drawn inside `StardewListScreen`'s rows, not through its `emptyState` parameter. | iOS draws the section header/footer in every state (`viewForHeaderInSection`, `titleForFooterInSection`); `StardewListScreen` replaces the whole row block with its empty state. |
| From the Community Center list, the bundle is looked up by name in the farm's rooms (first match), Standard or Remixed as the farm shows them, keyed on farm id and the Remixed setting, as the list. From a search result it is the standard record on every farm (ASV-265: route `bundle-record/{name}`), as iOS. | iOS's list pushes the bundle it shows (`CommunityCenterListViewController.swift:309`), so on a Remixed farm "Spring Crops Bundle" from the list is the remixed one. iOS `makeBundleDetail(name:)` (`CommunityCenterFeature.swift:84-93`), which search uses, builds its view model over the service's records only ("search lists standard bundles alone", SVG-206), so a search opens the standard Spring Crops on a Remixed farm too. This row first said search opened the remixed bundle; ASV-265 corrected it and made Android match. |
| A tag's icon names are the iOS art names `Spring`/`Summer`/`Fall`/`Winter`/`Traveling_Cart`, in season order; TalkBack reads "Spring"… and "Traveling Merchant". | iOS `AppLaunchCoordinator.stardewArt` and `tags(for:)`; ticket "season icons in season order". |
| With no farm the screen draws the bar and header only. | Nowhere to store a check-off; same as the list. |

## Close-out

- `ui/checklists/communitycenter/BundleScreen.kt` (new): `BundleScreen` (farm by id + Remixed, rooms Flow, by-name lookup, unknown name renders `CommunityCenterScreen` on the tab, check-offs via `launchEdit` from `ui.design`) and `BundleContent` (`StardewBarTitle` with farm line, `StardewListScreen` with "Search bundle items" and Season / Missing | All pills under `communityCenter.items`, sticky `Progress` plank, rows with box, sprite, `displayLabel`, season and cart tags, "Details" button (TalkBack "Details for <name>") opening the row's item (base item for a quality row; none for money rows), row tap and box both toggle, "No results for “…”" centred row with no action, filter empty state with its way out, pick-note footer). `BundleScreenMetric` holds tags and test tags.
- `CommunityCenterRoutes.kt`: `tab/<key>/bundle/{name}` renders `BundleScreen` (registered once per graph); Coming soon removed for it. `CommunityCenterStrings.kt`: `DETAILS`, `detailsFor`, `TRAVELING_MERCHANT`.
- Tests: `BundleScreenTest` (14: the six criteria, plus quality row opens base item and stores its own slot, no-results row, search ignores the bundle's name, All done way-out, Season pill saved under the list id, remixed pick note, standard has none). `BundleScreenshotTest`: `cc_bundle_light`, `cc_bundle_dark`, `cc_bundle_remixed_pick_note_light`.
