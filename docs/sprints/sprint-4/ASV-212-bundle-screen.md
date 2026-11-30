# ASV-212: Build the bundle screen: one bundle's items with seasons, Traveling Cart and Details

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-211 (shared `CommunityCenterRoutes.kt`; also needs ASV-201, ASV-202) |

**Parity row:** `docs/parity/MATRIX.md` → Community Center (remixed, Joja, shopping list, slots)
**iOS reference (at `034ccf35`):** `Packages/CommunityCenterFeature/Sources/CommunityCenterFeature/ItemInfoDetailViewController.swift:1-46` (layout; row tap and box both check off; own list header, same list id), `:142-200` (apply, search, repaint from the store, plank header, pick-note footer), `:196-260` (row: box, sprite, `displayLabel`, tags = a season icon per season then `Traveling_Cart`, each named for TalkBack; Details button opens the item, none for money rows; a quality row opens its base item), `:262-293` (Details button: visible "Details", label "Details for <name>"); `CommunityCenterFeature.swift:83-93` (`makeBundleDetail(name:)`: by name in the farm's rooms); `AppShellCoordinator.swift:2236-2244` (unknown name → the Community Center screen).

## Scope

- `…/ui/checklists/communitycenter/BundleScreen.kt` (new): bar = the bundle's name with the farm line; `StardewListScreen` (placeholder "Search bundle items", Season and Missing | All pills, list id `communityCenter.items` shared with the list); the bundle's `Progress` plank; rows: checkbox, sprite, `displayLabel`, tags (season icons in season order, then `Traveling_Cart`), a "Details" `StardewButton` opening the item on this tab (none for money rows); row tap checks off; pick-note footer; "No results for …" row when the search alone empties it.
- `CommunityCenterRoutes.kt`: `tab/<key>/bundle/{name}` renders it on every tab; a name not in the farm's rooms shows the Community Center screen instead (iOS `2236-2244`).

Files: `…/ui/checklists/communitycenter/BundleScreen.kt`, `…/ui/checklists/communitycenter/CommunityCenterRoutes.kt`, `…/ui/checklists/communitycenter/CommunityCenterStrings.kt`, `test/…/ui/checklists/communitycenter/BundleScreenTest.kt`, `test/…/ui/checklists/communitycenter/BundleScreenshotTest.kt`, goldens `cc_bundle_*`.

## Out of scope

- "Add to to-do" (iOS SVG-414: needs Notes & to-dos, S6; hidden here as iOS hides it with no host link). Beside-the-list on tablets (S9).

## Acceptance criteria

- [ ] `BundleScreenTest`: Spring Crops Bundle lists its 4 rows (from `Bundles.json`), Parsnip tagged Spring; a row tap and its box both toggle `ccStandard` / `spring-crops-bundle.(O)24`; "Details" on Parsnip opens `item/(O)24` on the same tab; a Vault money row has no Details; a search result `bundle:spring-crops-bundle` from the Explore hub opens this screen on Explore; `bundle/Nope` shows the Community Center screen.
- [ ] Goldens `cc_bundle_{light,dark}`, `cc_bundle_remixed_pick_note_light`.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out

(Implementer fills.)
