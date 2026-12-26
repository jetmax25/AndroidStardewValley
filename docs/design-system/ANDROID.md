# Android design system (Compose)

**Status:** written for ASV-003 (tokens and theme); ASV-009 added the components and their "Android" column. **Source of truth:** the iOS design system at `034ccf35` (decision D1): `docs/design-system/GUIDELINES.md`, `docs/design-system/INVENTORY.md` and `Packages/CoreUI/Sources/CoreUI/Foundation/` in `StardewValleyGuide`. This file says where each iOS piece lives on Android; the rules themselves stay in GUIDELINES.

Code: `app/src/main/java/com/pickledgames/stardewvalleyguide/ui/design/` (package `com.pickledgames.stardewvalleyguide.ui.design`). Every token carries a KDoc line naming its iOS source.

## Using it

- Wrap a Compose screen in `StardewTheme { … }`. It picks the light or dark table from the system, takes the font-style choice (`FontStyle.Pixel` by default) and the UI language (for the CJK fallback), and sets a Material 3 base in which **every one of Material 3's 48 colour roles** is a Stardew role (table below) and every type slot a Stardew face, so a stock Material widget draws no Material baseline colour (decision D3: not Material-default). `StardewMaterialSchemeTest` fails if a role is not wired to a Stardew role or keeps a Material baseline value.
- Read tokens through the object: `StardewTheme.colors.surfaceRow`, `StardewTheme.textStyle(StardewTextRole.RowTitle)`, `StardewSpace.l`, `StardewRadius.card`, `StardewMotion.standard.spec(reduceMotion)`.
- Units: one iOS point is one dp, and one iOS text point is one sp. Text grows with the system font scale, as iOS text grows with Dynamic Type. iOS scales each role by its own text style (`UIFontMetrics`); Android has one font scale for all text, so a role's `textStyle` is kept as its iOS reference only.
- Text: `StardewTheme.textStyle(role)` is the role's face and size, in `textPrimary`, with the hard shadow (`elevation.textHard`) when the pixel face is drawn. The shadow's 1 or 2 dp offset follows the drawn size, as on iOS; the drawn size is the role's sp converted by the screen's `Density`, so it follows Android 14+'s non-linear font scaling. A place of fixed height passes `maximumSize` (bars: `StardewTypography.BAR_TITLE_MAXIMUM` 28, `BAR_BUTTON_MAXIMUM` 22).
- Reduce Motion is Android's "Remove animations" (animator duration scale 0): `StardewMotion.rememberReduceMotion()`, which follows a change of the setting while the screen is open. Tokens return 0 ms and `ambient` never starts, as on iOS.
- Icons: `material-icons-core` is on the classpath (Material 3 no longer brings it). It has no "open in new" glyph, so the external-link mark is drawn as its own `ImageVector`, `StardewExternalMark` (`StardewExternalMark.kt`), tinted `textPrimary`.
- CJK fallback: the language is the configuration's first locale, which is the app's own language where one is chosen (Android 13 and later). iOS keys on the app's resolved localization, which differs for a locale the app does not ship (for example `ko`): there the words are English and Android draws them in the system font where iOS draws Pixellari.

## Material 3 base

`stardewMaterialColorScheme` (`StardewTheme.kt`) builds the scheme with the full constructor, one table for both appearances:

| Stardew role | Material 3 roles |
|---|---|
| `fillButton` | `primary`, `primaryFixed`, `primaryFixedDim`, `surfaceContainerHigh` (search bar: iOS search fields are `fillButton`) |
| `textOnFill` | `onPrimary`, `onSecondary`, `onTertiary`, `onTertiaryContainer`, every `on*Fixed` and `on*FixedVariant` |
| `surfaceCard` | `primaryContainer`, `surfaceContainer`, `surfaceContainerHighest` (Card, Switch off track, TextField), `surfaceContainerLow` (bottom sheet: `chrome.sheet`) |
| `surfaceRow` | `surfaceVariant`, `surfaceContainerLowest`, `scrim` |
| `surfaceScreen` | `background`, `surface`, `surfaceDim`, `inverseOnSurface` |
| `surfaceOnArt` | `surfaceBright` |
| `textPrimary` | `onPrimaryContainer`, `onSecondaryContainer`, `onBackground`, `onSurface`, `onError`, `onErrorContainer` |
| `textSecondary` | `onSurfaceVariant` |
| `wood` | `secondary`, `secondaryFixed`, `secondaryFixedDim` |
| `progressTrack` | `secondaryContainer` (progress track, chips) |
| `fillPromo` | `tertiary`, `tertiaryFixed`, `tertiaryFixedDim` |
| `assistant` | `tertiaryContainer` |
| `messageError` | `error`, `errorContainer` |
| `separator` | `outline`, `outlineVariant` |
| `tabTitle` | `inverseSurface` |
| `tabSelectedTitle` | `inversePrimary` |
| transparent (no colour) | `surfaceTint`: tonal elevation adds no tint; Stardew surfaces are flat |

Stock widgets still pick their own *combination* of roles (for example a Switch's off track is `surfaceContainerHighest`, not `controlOff`). The components below set the Stardew role a place needs explicitly, and never draw a Material `Surface` (whose tonal elevation would darken it); this base only guarantees no Material colour shows when they do not.

## Light and dark

iOS keeps **one palette for both appearances** (GUIDELINES "Colour roles", 3a's Q1): white text on dark glass over the art in both. `StardewColors.light` and `StardewColors.dark` are therefore the same table today, and the light and dark token goldens are the same picture. What follows the appearance on iOS is the blur over the backdrop art (`art.backdrop`), which the backdrop component will draw (later: no ASV-009 component draws the backdrop; the screens' host does). `StardewTheme.isDark` tells it which.

## Fonts

| Face | File | Use | Source |
|---|---|---|---|
| Pixellari | `app/src/main/res/font/pixellari.ttf` | Primary pixel face, every role and text style | Already in the app; byte-identical to iOS `StardewValleyGuide/StardewValleyGuide/Fonts/Pixellari.ttf` (sha256 `fd608a26…`) |
| Upheaval TT (BRK) | `app/src/main/res/font/upheaval.ttf` | Display face, capitals only: `VillagerName`, `VillagerTileName`, `DisplayTitle` (GUIDELINES rule 10) | Copied from iOS `StardewValleyGuide/StardewValleyGuide/Fonts/upheavtt.ttf` at `034ccf35` (sha256 `60ddb78d…`); licence: [fonts/UPHEAVAL-LICENSE.md](fonts/UPHEAVAL-LICENSE.md) |

With `FontStyle.System`, or with the pixel style in Chinese, Japanese or Korean (`StardewTypography.pixelFaceDraws`), every role draws the system font and no hard shadow, as on iOS.

## iOS token files

Every file in iOS `Packages/CoreUI/Sources/CoreUI/Foundation/` at `034ccf35`:

| iOS file | Android | Notes |
|---|---|---|
| `StardewColorRoles.swift` | `StardewColors.kt` | All 26 roles, values unchanged; `light` and `dark` tables (identical, see above). |
| `StardewTheme.swift` | `StardewTheme.kt`, `StardewTypography.kt` | `Configuration` → the composable's parameters and composition locals; `FontStyle`, `StardewTextRole`, `primaryFont(textStyle:)` (`StardewTextStyle`), `hardShadowOffset`, `BarFontLimit`, `pixelFaceDraws`. UIKit appearance proxies (`UINavigationBar`, `UISearchBar`) have no Compose equivalent: the bar title and search field are components (`StardewBarTitle`, `StardewSearchField`). |
| `StardewTheme+SwiftUI.swift` | `StardewTheme.kt` | `StardewPalette` → `StardewTheme.colors`; `StardewFont` → `StardewTheme.textStyle`; `StardewBackground` → `StardewBackground.kt` (ASV-128). |
| `StardewFontBindings.swift` | `StardewTheme.kt` (by design of Compose) | UIKit views re-reading the font on a style or size change. Compose recomposes on a theme change by itself; nothing to port. The table helpers in it (`stardewHeaderFooter`, `keepLastRowClearOfAssistantBubble`) are components: `stardewHeaderFooter` is `StardewHeaderFooter`; `keepLastRowClearOfAssistantBubble` is `StardewBubbleClearance.kt` (`clearOfAskBubble`, `askBubblePadding`; the shell provides `LocalBubbleClearance` while the bubble shows). |
| `StardewSpacing.swift` | `StardewSpacing.kt` (`StardewSpace`) | `hairline` 2 … `xl` 24, dp. |
| `StardewRadius.swift` | `StardewRadius.kt` | `field` 4, `plate` 10, `promo` 12.5, `card` 15, `capsule` (height ÷ 2, or `capsuleShape`). |
| `StardewElevation.swift` | `StardewElevation.kt` | `TextHard` (offset rule, blur 0), `floating`, `promo`. |
| `StardewMotion.swift` | `StardewMotion.kt` | `press`, `standard`, `ambient`, `reveal`; Core Animation curves as cubic béziers; Reduce Motion rule. |
| `StardewNamedSizes.swift` | `StardewNamedSizes.kt` | `Tile`, `Detail`, `Button`, plus the GUIDELINES "Named sizes" and multipliers the iOS metric enums keep (`Plank`, `Stats`, `PromoButton`, `Row`). |
| `StardewArtTokens.swift` | `StardewArtTokens.kt` | Art named by iOS asset name; `HubIcon` sizes, aspect-fit, nearest-neighbour. The SF Symbol external mark is `StardewExternalMark`; art is drawn through `StardewArtImage` / `rememberStardewBitmap` (`StardewArt.kt`). |
| `StardewArt.swift` | `StardewArtTokens.kt` (`PlankCaps`) | The host-supplied art struct is not needed: drawables are in the app (ASV-005). The plank's stretch caps are kept. |
| `StardewChrome.swift` | `StardewChrome.kt` | Android takes the iOS 18–25 fallback column for every platform token (no system glass). |
| `UIColorExtensions.swift` | Not ported | A hex-string `UIColor` initializer; Compose has `Color(0xAARRGGBB)`. |
| `NibFileOwnerLoadable.swift` | Not ported | UIKit nib loading. |

## Components (ASV-009)

Code: `ui/design/` beside the tokens. Every component reads tokens only, sets the Stardew colour role each place needs, and takes its art by iOS asset name through `SpriteResolver` (`StardewArt.kt`): a name with no exported sprite draws a blank of the same size, never the placeholder sprite. Art is decoded off the main thread into `StardewArtCache`, shared by every component: one decode per drawable and sample size, in a least-recently-used cache of an eighth of the heap; art drawn far below its own size decodes downsampled (`clock` is 2000 × 2000); a failed decode draws the blank and is retried next time. Art state is keyed by its name and drawn size, so a toggled box or a changed sprite redraws at once. The 11 iOS imagesets marked `"template-rendering-intent": "template"` at `034ccf35` (`StardewArt.TEMPLATE_IMAGES`: `calandar_icon`, `Map_Icon`, `Museum_Icon`, `CommunityCenter_Icon`, `Gift_Icon`, `clock`, …) draw as a silhouette, matched by the drawable they resolve to (so `"Clock"` tints too); the sprite export does not carry that intent. By default the silhouette is `tint` (white), as UIKit draws them; a row tag's icon (the Friendship list's `Gift_Icon`) draws in `rowTagTemplateColor` instead, black in Light and white in Dark, as SwiftUI's default `.primary` draws it (ASV-343, `StardewRow.swift:1035-1037, 1182-1188`). `SpriteResolver.warmUp()` is still called by no ticket: the first art lookup parses the manifest on the main thread until the app shell calls it. None draws a Material `Surface` or uses Material's ripple: rows, cards and planks are flat, as on iOS.

| Ticket item | Compose | iOS source (at `034ccf35`) | Notes |
|---|---|---|---|
| Wooden tab strip | `StardewWoodTabStrip(tabs, selectedIndex, onSelect)` | `TabBarAppearance.swift` (`WoodTabStrip`) | `sign` stretched whole over `wood`; icons by tab key (`calandar_icon`, `Friendship_Icon`, `Check_Icon`, `single_farm_icon`, `Map_Icon`); 49 dp buttons above the navigation bar. Its two fills are iOS's own literals (black 30%, `UIColor.blue` 70%), which iOS keeps outside the role table too. The Today and Explore icons are template images, drawn white. Titles white in `tile`, capped at 18; a long title widens its button and narrows the others (`allocateTabWidths`), and shrinks only when the titles cannot all fit. Test tags `wood_tab_strip`, `wood_tab_<key>` |
| Hub screen + hub row | `StardewHubScreen(title, rows, search)`, `HubRow`, `StardewHubRow`, `StardewHubRowAction` | `Patterns/Hub/`, `Components/StardewHubRow.swift` | Bar title and search slot pinned above the list; a plank per group only with two or more groups, sticking to the top while its rows scroll (iOS's plain table); rows in registration order. The accessory follows the action |
| List screen | `StardewListScreen`, `StardewListHeader`, `StardewSearchField`, `StardewSortAndFilterButton`, `StardewPill` | `Patterns/List/StardewListScreen.swift`, `Components/StardewListHeader.swift`, `StardewFilterSheet.swift` (`StardewPill`) | Controls row (search, then "Sort & filter · n"), at most two pill rows (the display toggles: Season, Missing \| All), then rows or the empty state. The choices persist and feed the pill rows through `ListDisplayOptionsMenu` (ASV-165, below); every other section is in the filter sheet (`StardewFilterSheet`, ASV-177, below) |
| Row with sprite lead | `StardewRow(title, sprite = …)`, `StardewRowAccessory` | `Components/StardewRow.swift` | One TalkBack stop; `Opens` draws `Arrow`, `LeavesApp` the external mark and its hint, `Value` a trailing figure |
| Detail header | `StardewDetailHeader(name, art, line, lineIcon, nameRole, badge)`, `StardewDetailArt`, `StardewDetailBadge` | `Components/StardewDetailHeader.swift` | `Item-Frame` over a `surfaceCard` fill; name and line on one `surfaceCard` plate; an optional badge (image + spoken label) after the name at the line icon's size, read after the name (ASV-345: a marriage candidate's heart, "Can be married") |
| Section header | `StardewPlank(form, role)`, `StardewHeaderFooter(text)` | `Components/StardewPlankHeader.swift`; `stardewHeaderFooter` | Plank forms `Plain`, `Progress` (Check when complete), `Reaction`, `Columns`; the `sign` caps are `PlankCaps`, squeezed in a short band. Footers on opaque `surfaceOnArt` |
| Check-off row | `StardewRow(isChecked, onToggle)`, `StardewCheckbox` | `Components/StardewRow.swift` (`StardewCheckbox`) | `Check` / `Uncheck` art, 44 dp minimum; the row says "Done" / "Not done" and carries "Mark done" as a custom action |
| Empty state | `ListEmptyState`, `StardewListEmptyState` | `Components/ListEmptyState.swift` | One button in `tint`; `StardewListSearch.noResultsMessage` for a search that leaves nothing |
| Pro badge | `StardewProGate`, `StardewPromoButton`, `StardewCard` | `Components/ProGateView.swift`, `StardewButtonStyles.swift`, `StardewCard.swift` | iOS has no separate Pro badge: its one Pro marker in CoreUI is the Pro gate (a card naming the feature, then "Unlock Pro"). The promo button's sparkle (`BG_FX_sparkle`) runs on `motion.ambient` and never starts under Reduce Motion, where it holds at `sparkleStart` |

Words the components say themselves ("Done", "Sort & filter", the empty-state messages, "Unlock Pro") are in `StardewComponentStrings`, translated when read through `tr` (the iOS catalogs, ASV-660; D9).

## List display options (ASV-165)

Code: `ui/design/ListDisplayOptions.kt` and `ui/design/ListDisplayOptionsMenu.kt`. No drawing of its own: the menu feeds the existing `StardewListHeader`.

| Compose | iOS name (at `034ccf35`) | Notes |
|---|---|---|
| `ListDisplayOptions(sort, showCompleted, extras)`, `ListSort` | `ListDisplayOptions`, `ListDisplayOptions.Sort` (`Components/ListDisplayOptions.swift`) | A device view preference, never progress. `ListSort.raw` is the persisted `inGame` / `alphabetical`; `villagers.ListSort` is a typealias of it. `withExtra(key, null)` removes an extra |
| `ListDisplayOptionsStore` | `ListDisplayOptionsStore` | `SharedPreferences` file `list_display_options`, one JSON value per list id in iOS's `JSONEncoder` form (`{"sort":"inGame","showCompleted":true,"extras":{…}}`). A missing or undecodable entry reads as the list's `fallback`; a save keeps the old entry's unknown keys. `observe(listId)` is a `Flow` that emits on saves to that list only |
| `ListDisplayOptionsMenu` (`saved(listId, store, …)`, `sessionOnly(…)`) | `ListDisplayOptionsMenu` (`Components/ListDisplayOptionsMenu.swift`) | Sections Sort, Completed, then the feature's `extraSections`; each `Choice` marks its section's fallback with `isDefault`. `options` is a `StateFlow`. `sessionOnly` (no list id) starts at `fallback` and writes nothing (Schedule). `customSorts: List<CustomSort>` (ASV-208) adds entries to the sort section after in-game and A–Z: picking one stores `ListDisplayOptions.customSort` (extra `listDisplayOptions.customSort`, iOS JSON unchanged), picking a standard sort clears it, and a saved key the list no longer offers marks the fallback sort. `Section.highLow(isHighFirst, select)` is the shared "Order" section ("Low to high", the default, then "High to low"; `toggleTitle` "High / Low") |
| `ListDisplayOptionsMenu.InGameSort` (`STANDARD`, `HEARTS`) | `InGameSort` (`.standard`; Heart Events' "Hearts", after A–Z) | The stored value stays `inGame` whatever it is called |
| `ListDisplayOptionsMenu.Layout` (`layout(pillKeys)`) | `ListDisplayOptionsMenu.Layout` | At most `MAXIMUM_PILL_ROWS` (2) pill rows by section key, "Completed" as "Missing \| All"; the rest in `sheet`. `changedCount` counts sheet sections off their default, never pill rows (iOS `ListDisplayOptionsMenu.swift:161`). `pillSections()` feeds `StardewListHeader(pills = …)`; `select(section, choice)` is its `onSelectPill` |
| `TrackerListState` (`RELEVANT_NOW_EXTRA` = `relevantNow`, `RELEVANT_NOW_OFF` = `off`, `relevantNowSection(menu)`) | `TrackerListState.relevantNowExtra`, `relevantNowOff` (`Patterns/List/Tracker/TrackerListState.swift`) | The extra is `off` when off and absent when on (the default) |

Saved list ids (sprint 3): `villagers` (extra `romance`), `gifts`, `gifts.villager`, `events` (extra `relevantNow`), `birthdays`, `friendship` (extras `relevantNow`, `needsAttention`).

## Filter sheet (ASV-177)

Code: `ui/design/StardewFilterSheet.kt`. Drawn from ASV-165's `ListDisplayOptionsMenu`: the sheet shows `menu.layout(pills).sheet`, and a pill calls the same `Choice.select` as the inline pills, so it saves the list's entry (`saved`) or changes only this session's options (`sessionOnly`, which writes nothing).

| Compose | iOS name (at `034ccf35`) | Notes |
|---|---|---|
| `StardewFilterSheet(menu, onDismiss, pills)` | `StardewFilterSheet.present` (`Components/StardewFilterSheet.swift`), `StardewChrome.sheet` | A Material `ModalBottomSheet` at half the window's height only (iOS's one `.medium` detent), sections scrolling inside. No switch, title, Done or close button, or drag handle: a swipe down, a tap on the scrim, or Back calls `onDismiss`. Top corners `radius.plate` (10). Its colour (`StardewFilterSheetMetric.containerColor()`) is `surfaceCard` over the iOS system sheet's own background, which Android lacks: white in light, `#1C1C1E` in dark |
| `StardewFilterSheetContent(menu, modifier, pills)` | `StardewFilterSheetContent` (lines 64-81) | Each section's title in `body` as a heading, `space.s` over its pills (a `FlowRow`, `space.xs` apart); `space.xl` between sections, `space.l` around. A pill shows the menu's words ("Hide completed"), not the pill row's ("Missing"). Test tag `list_display_options_sheet` |
| `StardewSortAndFilterButton(menu, modifier, pills)` | `ListDisplayOptionsButton` | The existing button with `layout.changedCount` (sheet sections off their default) as its count; a tap opens the sheet. Not drawn while the sheet would be empty |

A screen whose header is `StardewListHeader` / `StardewListScreen` opens the sheet from the header's button instead: `var sheetOpen by rememberSaveable { mutableStateOf(false) }`, `onOpenSheet = { sheetOpen = true }`, `changedCount = layout.changedCount`, and `if (sheetOpen) StardewFilterSheet(menu, onDismiss = { sheetOpen = false }, pills = pillKeys)`.

## Tiles, hearts (ASV-166)

Code: `ui/design/StardewTileGrid.kt`, `StardewHeartMeter.kt`, `StardewHeartsStepper.kt`, and the `hearts` / `tags` parameters of `StardewRow` (`StardewRow.kt`).

| Compose | iOS name (at `034ccf35`) | Notes |
|---|---|---|
| `StardewTile(item)` | `StardewTile` (`Components/StardewTiles.swift`) | `Item-Frame` through the existing `StardewTileFrame`. One TalkBack stop named by the caption (an ingredient's count is its state), a button when `onClick` is set; enabled menu entries are its custom actions; `testTag` (Android only) tags that stop. `Villager` tiles draw as iOS's SwiftUI tile: the frame always shows, with or without gifts. `VillagerComposite(name, art, aspect)` (ASV-349) is iOS UIKit's `.villager` with no gifts (`StardewTiles.swift:517-537`, SVG-170): the name in `villagerTileName`, one hairline, then the one-piece art (legacy's `Villager_<Name>`, its own frame and gifts baked in) filling the width at `aspect` (width over height, `DEFAULT_ASPECT` = 2 by default, iOS's 0.5 tall without art; an aspect of 0, a negative or a non-finite one draws at `DEFAULT_ASPECT`, `drawnAspect`, ASV-449), with **no** frame or fill of the tile's. The art is pinned to the tile's bottom at its own height; in a taller row the name takes the slack, its text centred in it, so the pictures line up along the row's bottom (iOS pins the frame to the tile's bottom and stretches the name label, `StardewTiles.swift:524, 536, 587-594`; the row is `.fill`, `:710-711`). The Villagers grid draws it; golden `component_tile_villager_light`. `StardewTileItem.key` (ASV-449, Android only) is the tile's id: when every tile of a section has one, the ids are distinct and none holds `\|`, `stardewTileItems` keys each row by its tiles' ids, else by position. A row is one lazy item, so a tile's state moves with it only when its whole row moves unchanged |
| `StardewTileMenu` | `StardewTileMenuModifier`, `UIContextMenuInteraction` | Opened by a long press when the item has entries. Entries on an opaque `surfaceOnArt` plate (`radius.card`), `body`, 44 dp each, under the tile (above when no room). A disabled entry shows at 70% (`Button.DISABLED_TEXT_ALPHA`) and does nothing; a tap on an enabled one runs it and closes the menu |
| `StardewTileColumns`, `rememberStardewTileColumns(forms, width)` | `StardewTileColumns` (lines 102-194) | At most 3; the most at which every caption's widest word (split on spaces, measured in the form's own font, rounded up) fits its tile's text width; else 1. Row = width − 2 × `space.s`; tile = (row − (n − 1) × `space.s`) ÷ n; text width = tile − the form's inset (name: 6 + 2 + sprite + 4 + 6; ingredient: 12; villager: 0). Width 0: 3, 2 from iOS AX1's text size, 1 from AX3's |
| `StardewTileGrid(sections)` | `StardewTileGridView` | A self-scrolling `LazyColumn` measuring its own width; planks stick |
| `LazyListScope.stardewTileItems(sections, columns, stickyHeaders, keyPrefix)` | `StardewTileTableViewController` rows, `StardewTileRowCell` | For a screen whose whole content is one lazy list (Villager detail): the caller measures the list's width once (`BoxWithConstraints`), counts with `rememberStardewTileColumns` over every tile, and emits planks and rows as items of its own list |
| `StardewTileStack(sections)`, `StardewTileRow(items, columns)` | `StardewTileStack`, `StardewTileRow` | Non-lazy, for a plain scrolling column. A row shares one height (the tallest caption); a short row keeps the column width |
| `StardewHeartMeter(hearts, cap)`, `StardewHeartMeter.stat(hearts, cap)` | Friendship row's heart tag (`FriendshipRows.swift:55-62`, `FriendshipArt.heart`) | `Friendship_Icon` then "6/10" or "Not set" in `body`; cap `CAP` 10 or `PARTNER_CAP` 14. TalkBack: "6 of 10 hearts" / "Hearts not set". `stat` is the same meter as a row tag |
| `StardewHeartsStepper(hearts, cap, spokenName, onChange, text)` | `heartsCard` (`VillagerRelationshipViews.swift`, `FriendshipViews.swift`), `stepperRange`, `setStepper` | Range "not set" (−1), then 0…cap: + from "not set" gives 0 and stops at the cap; − at 0 gives "not set". "Hearts: 4 of 10" / "Hearts: not set" on a `StardewCard`; − and + are white `rowTitle` signs on `fillButton`, 44 dp, dimmed at the range's ends. One TalkBack stop named "Hearts with <name>", value "4 of 10" / "not set", adjusted with `setProgress`; the buttons are hidden from TalkBack |
| `StardewRow(hearts = n, heartIcon)` | `StardewRowContent.Variant.hearts` | Heart, number (`rowTitle`), heart at the trailing end before the mark; under the title from iOS AX1's text size (body 28). TalkBack adds "n hearts" |
| `StardewRow(tags = …)`, `StardewRowStat(icon, text, spokenLabel)` | `Variant.tags`, `StardewRowStat`, `StardewTagsFlowLayout` | Under the title: icon (24 dp, growing with `body` to 40) and figure in `body`, wrapping by whole tag; one a line from AX1. TalkBack adds each tag's spoken label |
| `StardewRow(control = StardewRowControl.button(title) { … })`, `StardewRowControl(actionLabel, onAction, content)` | `StardewRowCell.accessory` (SVG-174, SVG-150) | ASV-265. A control inside the glass, after any figure and before the mark; on its own line under the title from AX1. `button` is a plain titled button (no fill, `body`, 44 dp minimum). The row stays the one TalkBack stop: the control is its last custom action (`actionLabel`), after "Mark done". None by default |

The words these say ("Hearts: 4 of 10", "6 of 10 hearts", "Not set") come from `StardewHeartMeter` and `StardewHeartsStepper`, translated when read through `tr` (D9).

## Menu button (ASV-209)

Code: `ui/design/StardewMenuButton.kt`.

| Compose | iOS name (at `034ccf35`) | Notes |
|---|---|---|
| `StardewMenuButton(title, options, value, onChoose)`, `StardewMenuOption(id, title, isChosen)` | `UIButton.stardew(title:)` with `showsMenuAsPrimaryAction` and a `UIMenu` of `UIAction`s (`CommunityCenterSlotHeader.swift:1-65`, `Components/StardewButton.swift`) | `StardewButton`'s look (`StardewButtonMetric`), as wide as its title; `look = StardewMenuButtonLook.Row` (ASV-689) is iOS's leading-aligned row-glass button (`surfaceRow`, `rowTitleCompact` in `textPrimary`, `radius.field`, `FarmCreatorViewController.typeButton`). A tap opens a drop-down under it (above when no room): the options in order on an opaque `surfaceOnArt` plate (`radius.card`), `body`, 44 dp each, the chosen one with a check mark (drawn, in the body colour) in a 16 dp leading slot. Picking one closes it and calls `onChoose(id)`; a tap outside or Back closes it. TalkBack: a button named `title`, `value` as its state description; each option a stop, the chosen one `selected`. No ripple (D3). First use: the Community Center slot's "Change" (ASV-211) |

## Stats block (ASV-210)

Code: `ui/design/StardewStats.kt`.

| Compose | iOS name (at `034ccf35`) | Notes |
|---|---|---|
| `StardewStatsBlock(rows)`, `StardewStatsRow(quality, star, gold, health, energy)`, `StardewStatsQuality` (`Normal`, `Silver`, `Gold`, `Iridium`) | `StardewStatsView`, `StardewStatsView.Row`, `.Quality`, SwiftUI `StardewStatsBlock` (`Components/StardewStats.swift:14-235, 522-597`) | On the `surfaceCard` plate (`radius.card`, 8/12 padding, 4 between rows). Each row: the quality star (an iOS asset name: `Silver_Icon`, `Gold_Icon`, `Iridium_Icon_Icon`, by default from the quality; none for normal), then gold, health and energy beside `Gold`, `Health`, `Energy` in `body`, in equal columns. Icons 18 dp (`StardewNamedSize.Stats`) grown with `body`. A null value draws "—". At the accessibility text sizes (`isAccessibilityTextSize()`) a row's values stack under its star. TalkBack: each row one stop, "Gold quality: 1125 gold, 15 energy, 35 health" (spoken gold, energy, health; a missing value left out); the icons are hidden. `gold` is nullable here (never nil on iOS), under the same "—" rule. Users: the fish and dish details |

<!-- ASV-243 -->
## Fact card, stepper card (ASV-243)

Code: `ui/design/StardewFactCard.kt`.

| Compose | iOS name (at `034ccf35`) | Notes |
|---|---|---|
| `StardewFactCard(lines, spokenLabel)` | `QuestsFactCard` (`QuestsViews.swift:16-35`), and its copies in `CraftingViews.swift`, `SecretNotesViews.swift`, `ExtrasViews.swift` | One shared card for all four features. The lines in `body`, `space.xs` apart, on a `StardewCard`. One TalkBack stop labelled `spokenLabel`, or the lines joined ", " |
| `StardewStepperCard(text, name, value, canDecrement, canIncrement, onStep)` | `PondCapacityCard` (`ExtrasViews.swift:345-376`), `stardewStepperTint` (`StardewTheme+SwiftUI.swift:308`) | `text` in `body` on a `StardewCard`, at least 44 dp tall; − and + at the trailing end in `StardewHeartsStepper`'s look (white `rowTitle` signs on `fillButton`, 44 dp), dimmed and inert when `canDecrement` / `canIncrement` is false. `onStep(true)` for +, `onStep(false)` for −; the caller owns the value and its writes. One TalkBack stop named `name`, value `value`, adjusted with TalkBack's slider gestures (`setProgress` over three places: bottom end, between, top end; `StardewStepperCard.place`) or its "Increase" / "Decrease" actions, which do nothing at an end; the buttons are hidden from TalkBack |

The action names ("Increase", "Decrease") come from `StardewStepperCard`, translated when read through `tr` (D9).
<!-- /ASV-243 -->

## Components and patterns

Every row of iOS `docs/design-system/INVENTORY.md` ("Rows") at `034ccf35`, in its order. Foundation rows map to the files above (except `StardewBackground`, a component in all but name); each component and pattern shows its Compose name where ASV-009 ported it, "Not ported" with a reason, or **Later** where a later ticket ports it with the screen that first needs it.

| iOS name | Layer | iOS UIKit type | iOS SwiftUI type | Android |
|---|---|---|---|---|
| `CoreUIInfo` | Foundation | — | — | Not ported: a package version constant; Android has one module. |
| `StardewColorRoles` | Foundation | `StardewColors` | `StardewPalette` | `StardewColors` (`StardewColors.kt`) |
| `StardewTheme` | Foundation | — | — | `StardewTheme {}` composable and `StardewTheme` object (`StardewTheme.kt`) |
| `FontStyle` | Foundation | — | — | `FontStyle` (`StardewTypography.kt`) |
| `StardewTextRole` | Foundation | — | `StardewFont` | `StardewTextRole`, `StardewTypography` (`StardewTypography.kt`) |
| `StardewSpace` | Foundation | — | — | `StardewSpace` (`StardewSpacing.kt`) |
| `StardewRadius` | Foundation | — | — | `StardewRadius` (`StardewRadius.kt`) |
| `StardewElevation` | Foundation | — | — | `StardewElevation` (`StardewElevation.kt`) |
| `StardewMotion` | Foundation | — | — | `StardewMotion` (`StardewMotion.kt`) |
| `StardewArtToken` | Foundation | — | — | `StardewArtTokens` (`StardewArtTokens.kt`) |
| `StardewArt` | Foundation | — | — | `StardewArtTokens` names the art; drawables are ASV-005's |
| `StardewChrome` | Foundation | — | — | `StardewChrome` (`StardewChrome.kt`) |
| `StardewBackground` | Foundation | — | `StardewBackground` | `StardewBackground { }` / `Modifier.stardewBackground()` (`StardewBackground.kt`, ASV-128): `surfaceScreen`, `splash_bg` aspect-fill through `StardewArtCache`, then the `.regular` blur at `StardewArtTokens.Backdrop.BLUR_ALPHA` (90%), following the appearance; a software blur made once off the main thread on every API level (minSdk 29); no TalkBack node |
| `NibFileOwnerLoadable` | Foundation | — | — | Not ported: UIKit nib loading has no Compose equivalent. |
| `StardewHostedScreen` | Foundation | — | — | Not ported: UIKit-in-SwiftUI hosting marker; Compose screens need none. |
| `StardewRowContent` | Component | `StardewRowCell` | `StardewRow` | `StardewRow` (`StardewRow.kt`): the sprite-lead (`.checklist`) and `.subtitled` forms, the box, the trailing figure. `.centered` is `StardewCenteredRow(text, isHeading)` (`StardewRow.kt`, ASV-127): centred `rowTitleCompact` on the row glass, no accessory or tap, a heading when asked. `hearts` is `StardewRow(hearts = n, heartIcon)` and `tags` is `StardewRow(tags = listOf(StardewRowStat(…)))` (ASV-166). `leading` is `StardewRow(leading = StardewRowLeading(text, spokenLabel))` (ASV-689, Birthdays). A finger that moved past touch slop opens and toggles nothing (ASV-689). The `stats`, `centeredLines` and `value` variants: later, with the lists that use them |
| `StardewRowContent.Accessory` | Component | `StardewRowCell` | `StardewRow` | `StardewRowAccessory` (`StardewRow.kt`) |
| `StardewRowStat` | Component | — | — | `StardewRowStat(icon, text, spokenLabel)` (`StardewRow.kt`, ASV-166): a `tags` row's tag |
| Checkbox | Component | `StardewCheckbox` | `StardewCheckboxView` | `StardewCheckbox` (`StardewRow.kt`); the check-off row is `StardewRow(isChecked = …, onToggle = …)` |
| `StardewHubRowContent` | Component | `StardewHubRowCell` | `StardewHubRow` | `StardewHubRow`, `StardewHubRowAction` (`StardewHub.kt`) |
| Toggle row | Component | `StardewToggleRowCell` | `StardewToggleRow` | Later |
| Section header/footer on art | Component | `stardewHeaderFooter` | `StardewPlank` | `StardewHeaderFooter` (`StardewPlank.kt`) |
| `StardewPlankForm` | Component | `StardewPlankHeader` | `StardewPlank` | `StardewPlankForm` (`StardewPlank.kt`) |
| `StardewPlankView` | Component | `StardewPlankView` | — | `StardewPlank` (`StardewPlank.kt`): one renderer for both iOS views |
| `StardewPlankTextRole` | Component | — | — | `StardewPlankTextRole` (`StardewPlank.kt`) |
| `StardewPlankForm.progress` | Component | `StardewPlankHeader` | `StardewPlank` | `StardewPlankForm.Progress` (`StardewPlank.kt`) |
| `StardewTileItem` | Component | `StardewTileView` | `StardewTile` | `StardewTileItem(form, onClick, menuActions, testTag)`, drawn by `StardewTile` (`StardewTileGrid.kt`, ASV-166; `testTag` ASV-349) |
| `StardewTileForm` | Component | — | — | `StardewTileForm.Name`, `.Villager`, `.Ingredient` (`StardewTileGrid.kt`, ASV-166), `.VillagerComposite` (ASV-349: iOS's `.villager` with no gifts in the UIKit tile, unframed) |
| `StardewTileSection` | Component | — | — | `StardewTileSection(items, header)` (`StardewTileGrid.kt`, ASV-166) |
| `StardewTileColumns` | Component | `StardewTileView` | `StardewTile` | `StardewTileColumns`, `rememberStardewTileColumns(forms, width)` (`StardewTileGrid.kt`, ASV-166) |
| Tile row | Component | `StardewTileRow` | — | `StardewTileRow(items, columns)` (`StardewTileGrid.kt`, ASV-166) |
| `StardewTileMenuAction` | Component | `StardewTileView` | `StardewTile` | `StardewTileMenuAction(title, enabled, onClick)`, the menu `StardewTileMenu` (`StardewTileGrid.kt`, ASV-166) |
| `StardewInitialsAvatar` | Component | `StardewInitialsAvatar` | — | `StardewInitialsAvatar(name, side, shape)` (`StardewInitialsAvatar.kt`, ASV-407): `StardewInitialsAvatar.initials(name)` (the first letter of each of the first two words that have one, upper-cased; "?" with none) in the primary face, 0.42 of `side` and fixed to it, `textPrimary` on `wood`; round by default (the switcher chip), any `shape` for a portrait (ASV-410's pack villager). Not a TalkBack node; golden `component_initials_avatar_light` |
| `StardewArtFallback` | Foundation | — (iOS features hand CoreUI an image) | — | `LocalStardewArtFallback` (`StardewArtFallback.kt`, ASV-410): a feature's stand-in for a portrait or row sprite whose name has no exported sprite, read by the tile's villager portrait and composite art, the detail header's art and `StardewRow`'s sprite (`StardewPortraitArt`); null by default, so every other place keeps the blank. The villager-aware lookup `VillagerArt` (`ui/villagers/VillagerArt.kt`, iOS `villagerAwareSprite` / `villagerPortrait`) provides it on the Villagers grid, the villager page's header, search rows with no item id and item detail's "Loved by": a listed villager with no art (a content pack's) draws `StardewInitialsAvatar` square in the art's frame; an item id never does; golden `villagers_grid_pack_light` |
| `StardewPlayerSwitcherChip` | Component | `StardewPlayerSwitcherChip` | — | `StardewPlayerSwitcherChip(players, currentId, onSelect)`, `StardewSwitcherPlayer`, `CoopChrome.Switcher` (`StardewPlayerSwitcher.kt`, ASV-407): the viewed player's initials (`StardewInitialsAvatar`, round, 24 dp growing with the text size to the bar's cap, 28) and an up-and-down chevron in `tint`, 44 dp to hit, no ripple. A tap opens a drop-down titled "Viewing" (`footnote`, `textSecondary`, a heading) on an opaque `surfaceOnArt` plate (`radius.card`), lined up with the chip's trailing edge: one 44 dp row per player in order, check mark, 24 dp avatar and name in `body`, the viewed one checked and `selected`. Choosing the viewed player or an unknown id calls nothing; another calls `onSelect(id)` once. TalkBack: a button "Player. Chooses whose progress this screen shows", the viewed name as its state. Tags `coop.playerSwitcher`, `coop.playerSwitcher.<id>`. Drawn in a bar through `StardewBarTitle(coop = …)`; the shell builds it (`rememberCoopChrome`, `ui/shell/CoopScreens.kt`); golden `component_player_switcher_{light,dark}` |
| `StardewSharedBadge` | Component | `StardewSharedBadge` | — | `StardewSharedBadge()`, `CoopChrome.SharedBadge` (`StardewSharedBadge.kt`, ASV-407): "Shared" in `tile` (capped at 28) and `textPrimary` on a `wood` pill (`radius.plate`, `space.s` × `space.xxs`), one palette in both appearances. Not a control: TalkBack reads "Shared. Every player on this farm shares this progress". Tag `coop.sharedBadge`; golden `component_shared_badge_light` |
| Tile row cell | Component | `StardewTileRowCell` | — | `LazyListScope.stardewTileItems(sections, columns)` (`StardewTileGrid.kt`, ASV-166): one lazy item per row |
| Tile stack | Component | `StardewTileStack` | — | `StardewTileStack(sections)` (`StardewTileGrid.kt`, ASV-166) |
| `StardewTileSource` | Component | — | — | Not ported: paging's lazy source; a lazy list composes only the rows on screen (ASV-166) |
| `StardewTilePaging` | Component | — | — | Not ported: no paging (ASV-166), as above |
| Tile grid (SwiftUI) | Component | — | `StardewTileGridView` | `StardewTileGrid(sections)` (`StardewTileGrid.kt`, ASV-166) |
| `StardewDetailArt` | Component | `StardewDetailHeader` | `StardewDetailHeaderView` | `StardewDetailHeader`, `StardewDetailArt`, `StardewTileFrame`, `StardewDetailBadge` (`StardewDetailHeader.kt`). The name's `badge` (UIKit only on iOS): built (ASV-345), used by the villager page for a marriage candidate; golden `component_detail_header_badge_light` |
| Card | Component | — | `StardewCard` | `StardewCard` (`StardewProGate.kt`) |
| Glass list row | Component | — | `StardewListRowModifier` | Later |
| Button | Component | — | `StardewButtonStyle` | `StardewButton(title, onClick, enabled, icon)` (`StardewButton.kt`, ASV-127): `rowTitle` in `textOnFill` on `fillButton`, `radius.card`, 20/12 padding, 44 dp minimum, 85% when pressed, text at 70% when disabled. With an `icon` (ASV-350, iOS `UIButton.stardew` with an image placed `.top`): the icon over the title 4 dp apart, `space.s` all round, as wide as its content, one TalkBack button named by the title, its icon dimmed to 70% when disabled as the title is; the villager page's Schedule button (calendar over "Schedule"); golden `component_button_icon_light` (ASV-449) |
| Promo button | Component | — | `StardewPromoButtonStyle` | `StardewPromoButton` (`StardewProGate.kt`) |
| Filter pills | Component | `StardewFilterBar` | — | `StardewPill`, `StardewPillSection`, `StardewPillChoice`; the inline rows of `StardewListHeader` (`StardewList.kt`) |
| `StardewListSearch` | Component | `StardewListHeader` | `StardewListHeaderView` | `StardewListSearch`, `StardewSearchField`, `StardewListHeader` (`StardewList.kt`) |
| Searchable list | Component | `StardewSearchableList` | — | Not ported: a UIKit table protocol. A Compose list filters its own rows with `StardewListSearch.matches` |
| Filter sheet | Component | — | `StardewFilterSheet` | `StardewFilterSheet(menu, onDismiss, pills)`, `StardewFilterSheetContent` (`StardewFilterSheet.kt`, ASV-177): every section the header does not show inline, each a heading over its choices as `StardewPill`s, in a half-height sheet with no switch, title, Done or close button or drag handle |
| Display options menu | Component | `ListDisplayOptionsMenu` | — | `ListDisplayOptionsMenu` (`ListDisplayOptionsMenu.kt`, ASV-165): the choice model only (sections, `InGameSort`, `Layout`, `changedCount`, session-only mode); the UIKit button is `StardewSortAndFilterButton`, the sheet is `StardewFilterSheet` (ASV-177) |
| Sort & filter button | Component | `ListDisplayOptionsButton` | — | `StardewSortAndFilterButton` (`StardewList.kt`); `StardewSortAndFilterButton(menu, pills)` (`StardewFilterSheet.kt`, ASV-177) counts the sheet sections off their default and opens the sheet |
| `ListDisplayOptions` | Component | — | — | `ListDisplayOptions`, `ListSort` (`ListDisplayOptions.kt`, ASV-165) |
| `ListDisplayOptionsStore` | Component | — | — | `ListDisplayOptionsStore` (`ListDisplayOptions.kt`, ASV-165) |
| `ListEmptyState` | Component | `ListEmptyStateCell` | `ListEmptyStateView` | `ListEmptyState`, `StardewListEmptyState` (`StardewList.kt`) |
| Stats block | Component | `StardewStatsView` | `StardewStatsBlock` | `StardewStatsBlock` (`StardewStats.kt`, ASV-210) |
| Growth strip | Component | `StardewGrowthStrip` | `StardewGrowthStripView` | Later |
| Figure lines | Component | `StardewFigureLines` | — | Later |
| Bar title | Component | `StardewBarTitleView` | `StardewBarTitle` | `StardewBarTitle(screen, modifier, farm, onReport, coop)` (`StardewHub.kt`). With `coop` (ASV-407, iOS `installCoopChrome`) the bar carries `CoopChromeItem` (the player switcher or the Shared badge) at its trailing edge, outermost, Report to its left (iOS's `rightBarButtonItems` with the co-op item inserted first); the title stays centred between two margins as wide as the trailing items; null draws the bar exactly as before. With `onReport` (ASV-351, iOS `installReportIncorrectInfoButton` on a `ReportableScreen`) the bar carries `StardewReportButton` (`StardewReportButton.kt`) at its trailing edge: "Report" as iOS draws a bar button's title, `callout` (16) capped at `BAR_BUTTON_MAXIMUM` (22) with no shadow, in `tint`, 60% while pressed, 44 dp to hit, no ripple, TalkBack "Report incorrect info", test tag `report_incorrect_info`; the title stays centred between two button-wide margins and is read first. `onReport` runs on each tap: the page reads its context then ("Villager: Abigail") and calls `feedback.present(FeedbackKind.DATA_ISSUE, context)`, hosting the composer's `FeedbackAlertHost`. A page whose bar is not a `StardewBarTitle` places `StardewReportButton` at its bar's trailing edge itself. Users: the villager, schedule and heart event pages (ASV-351); the fish, dish and bundle pages and, through `StardewReportButton` alone in a bar strip over its page (it has no bar title yet), the museum page (ASV-352: `stardewReport(feedback, context)` in `StardewReportButton.kt` is the shared action; `ChecklistsDependencies.feedback` carries the shell's composer). The bar keeps the title's height: a one-line title shorter than the 44 dp hit box lets the box reach into the bar's padding (ASV-352). The item page keeps its in-body button (iOS's item screen is not a `ReportableScreen`) |
| `ItemHeaderConfiguration` | Component | `ItemHeaderCell` | — | Later |
| List pattern | Pattern | `StardewListScreenRenderer` | `StardewListScreen` | `StardewListScreen` (`StardewList.kt`) |
| `TrackerListState` | Pattern | — | `TrackerListView` | `StardewTrackerList(listId, rows, menu, placeholder, search, onSearchChange, progressTitle, onToggle, …)` (`StardewTrackerList.kt`, ASV-242): progress plank, pinned header slot, plain section planks over check-off rows, or the empty state through `trackerResolve`; rows tagged `tracker.<listId>.<rowId>`, "Open <title>" custom action for a linked item. Rules, menu and way out are `TrackerList.kt` (ASV-241); the persisted constants and "Relevant now" section `TrackerListState` (`ListDisplayOptions.kt`, ASV-165). A screen wires `search` / `onSearchChange` to its model's `search` and passes the rows its plank counts (Books: the kind shown, `kindRows`); the empty state's way out is the component's, so a model's own `resolve(empty)` is not called. Two-column regular width later (S9) |
| `TrackerRow` | Pattern | — | — | `TrackerRow` (`TrackerList.kt`, ASV-241) |
| `TrackerSection` | Pattern | — | — | `TrackerSection` (`TrackerList.kt`, ASV-241) |
| `StardewListColumns` | Pattern | `StardewListColumnsAdapter` | `StardewAdaptiveColumns` | `StardewColumnsLazyColumn` and the row containers (`StardewColumns.kt`, ASV-672) |
| Packed-row activation | Pattern | `StardewListColumnsActivatable` | — | Later |
| `HubRow` | Pattern | `StardewHubViewController` | — | `HubRow`, `StardewHubScreen`, `hubSections` (`StardewHub.kt`) |
| Split shell / sidebar | Pattern | `StardewSidebarViewController` | — | `StardewSidebar` (`ui/shell/StardewSidebar.kt`), `ShellLayout.kt`, `StardewShell` (ASV-670) |
| Table screen base | Pattern | `StardewTableViewController` | — | Later |
| Tile table screen base | Pattern | `StardewTileTableViewController` | — | Later |
| Reportable screen | Pattern | `ReportableScreen` | — | Later |
| Tracking screen | Pattern | `TrackingScreen` | — | Later |
| Dwell reporting screen | Pattern | `DwellReportingScreen` | — | Later |
| `ChecklistItem` | Pattern | — | — | Later |
| `ChecklistDataSource` | Pattern | — | — | Later |
| Checklist screen base | Pattern | `ChecklistViewControllerBase` | — | Later |
| Wood tab strip | Component | `WoodTabStrip` | — | `StardewWoodTabStrip`, `StardewTab` (`StardewWoodTabStrip.kt`) |
| Ask bubble | Component | `makeAssistantBubble()` | — | `AskBubble` (`ui/assistant/AskBubble.kt`, ASV-682; no width cap, ASV-705) |
| Pro gate | Component | — | `ProGateView` | `StardewProGate` (`StardewProGate.kt`) |
| `PlanGridCell` | Component | — | `StardewPlanGrid` | `PlanGridCell`, `StardewPlanGrid` (`StardewPlanGrid.kt`, ASV-617) |
| `PlanGridGlyph` | Component | — | `StardewPlanGridSample` | `PlanGridGlyph`, `planGridGlyphs` (`StardewPlanGrid.kt`, ASV-617) |
| Calendar | Component | — | gap | Later |
| Adaptive multi-column container | Pattern | — | gap | Later |
| Switch (`toggleTint`) | Component | — | `Toggle` + `stardewToggleTint()` | `StardewSwitch(title, checked, onCheckedChange)` (`StardewControls.kt`, ASV-127): the title and a switch on a `StardewCard`, on track `controlOn`, off track `controlOff`, white thumb the same size on and off; the whole card is one TalkBack switch. Not an INVENTORY row: the tint is `StardewTheme+SwiftUI.swift`'s |
| Slider (`progressTint`) | Component | — | `Slider` + `.tint(progressTint)` | `StardewSlider(value, onValueChange, range, label, valueText)` (`StardewControls.kt`, ASV-127): whole steps, filled track `progressFill`, rest `controlOff` (the system grey iOS keeps), white thumb with `elevation.floating`, TalkBack label and value text. Not an INVENTORY row: Today's time slider (`TodayView.swift`) |
| Screen message | Component | `UIContentUnavailableConfiguration.stardewMessage` | — | `StardewMessage(title, detail)` (`StardewMessage.kt`, ASV-127): `title3` then `body`, centred, `textPrimary`. Not an INVENTORY row: `StardewFontBindings.swift`'s |
| Heart meter | Component | — | Friendship row's heart tag | `StardewHeartMeter(hearts, cap)` (`StardewHeartMeter.kt`, ASV-166). Not an INVENTORY row: `FriendshipRows.swift` / `FriendshipViews.swift`'s |
| Hearts stepper | Component | — | `heartsCard` (`Stepper` + `stardewStepperTint()`) | `StardewHeartsStepper(hearts, cap, spokenName, onChange)` (`StardewHeartsStepper.kt`, ASV-166). Not an INVENTORY row: `VillagerRelationshipViews.swift` / `FriendshipViews.swift`'s |
| Removable row | Component | — | `.contextMenu`, `NotesSwipeToDelete` | `StardewRemovableRow(actionName, onRemove, swipe, swipeTag) { actions -> … }` (`StardewRowMenus.kt`, ASV-541): a row's one removing action, as the TalkBack action handed to the row, a long press that opens a `StardewPopupMenu`, and with `swipe` a leftward swipe past 50 dp that shows the button beside the row. No confirmation. Not an INVENTORY row: `NotesViews.swift`'s |
| Popup menu | Component | — | `Menu` | `StardewPopupMenu(options, onDismiss)` (`StardewRowMenus.kt`, ASV-541): a drop-down of (words, action) over its anchor's trailing end on `surfaceOnArt` (`radius.card`), 44 dp each in `body`; a tap outside or Back closes it. The rows' long-press menu and the editors' pickers. Not an INVENTORY row: the system `Menu` |
| Alert | Component | — | `.alert` | `StardewAlert(title, actions, onDismissRequest, modifier, message, content)`, `StardewAlertAction(title, isCancel, testTag, onClick)` (`StardewAlert.kt`, ASV-687): an opaque `surfaceOnArt` card (270 dp at most) over a 32% scrim; title and message centred (one TalkBack stop, pane title = title), an optional field, then actions under hairlines: two side by side, the cancel one leading, stacked when a title does not fit half the card; one, three or more stacked. 48 dp at least, no ripple. A tap outside does nothing; Back and a deep link call `onDismissRequest`. Scrolls when taller than the window; clear of the keyboard. Not an INVENTORY row: iOS uses the system alert |
| Text field | Component | — | `TextField` | `StardewTextField(value, onValueChange, placeholder, …, focusOnOpen)`, `rememberStardewFocusOnOpen()` (`StardewTextField.kt`, ASV-687): `body` on a `fillButton` box, 44 dp at least. A text the caller sets puts the cursor at its end. `focusOnOpen` focuses once (not after rotation); create it outside any `Dialog`, as the prompts do. Not an INVENTORY row: iOS uses the system text field |

82 rows: 15 Foundation (14 mapped to a Kotlin file or not ported with a reason, 1 — `StardewBackground` — ported by ASV-128), 67 components and patterns (21 ported by ASV-009, 1 ported by ASV-127 (Button), 3 ported by ASV-165 (display options menu, `ListDisplayOptions`, `ListDisplayOptionsStore`), 10 ported by ASV-166 (`StardewRowStat`, the tile item, form, section, columns, row, menu action, row cell, stack and grid), 1 ported by ASV-177 (filter sheet), 2 ported by ASV-241 (`TrackerRow`, `TrackerSection`), 1 ported by ASV-242 (tracker list), 1 ported by ASV-210 and 3 by ASV-407 (the stats block, initials avatar, player switcher chip and shared badge), 2 ported by ASV-617 (the plan grid cell and glyph), 1 by ASV-670 (split shell), 1 by ASV-672 (list columns), 1 by ASV-682 (Ask bubble), 3 not ported, 16 marked later). ASV-127 adds 3 rows that are not INVENTORY rows (switch, slider, screen message), ASV-166 2 (heart meter, hearts stepper), ASV-410 1 (`StardewArtFallback`) and ASV-689 2 (removable row, popup menu) and ASV-687 2 (alert, text field), all ported, so the table has 92.

## Debug catalog

`DesignSystemCatalogActivity` (`app/src/debug/java/com/pickledgames/stardewvalleyguide/ui/design/catalog/`) shows every token family, with buttons to switch light/dark and Pixel/System. It is declared in `app/src/debug/AndroidManifest.xml`, so a release APK does not contain it. Open it on a device or emulator with a debug build installed:

```
adb shell am start -n com.pickledgames.stardewvalleyguide.debug/com.pickledgames.stardewvalleyguide.ui.design.catalog.DesignSystemCatalogActivity
```

Below the tokens, one section per ASV-009 component (`ComponentCatalog.kt`), with sample content that responds to taps.

## Screenshot tests

Robolectric + Compose UI test + Roborazzi (decision A4), JVM only. Goldens are committed in `app/src/test/screenshots/`.

- `./gradlew recordRoborazziDebug` writes the goldens; `./gradlew verifyRoborazziDebug` fails on any difference. The validate command and CI run it with the unit tests.
- Tests that capture debug-only code (the catalog) live in `app/src/testDebug/`; token logic tests live in `app/src/test/`.
- Token goldens (`TokenScreenshotTest`): colour roles and type ramp, light and dark, plus the type ramp in the System font.
- Component goldens (`ComponentScreenshotTest`): one per ASV-009 component, light and dark (`component_*_light.png`, `component_*_dark.png`), each the catalog's own section on `surfaceScreen`. Light and dark are the same picture, as the token goldens are. They compare exactly, except the two that draw the `Map` sprite (`hub_row`, `row_sprite`), which allow 0.02% of their pixels: Linux CI samples one row of that sprite differently from macOS (53 pixels). The test waits for `StardewArtCache` to finish decoding before each shot.
- Component behaviour (`StardewComponentsTest`, `app/src/test/`): what each says to TalkBack, what a tap does, and Reduce Motion (the promo sparkle never starts with animations removed).
- A test that hosts content uses `@Config(application = Application::class)` so the real `StardewApp` (ads, billing, Dagger) does not start, and `@GraphicsMode(NATIVE)`.
- ASV-127 goldens: `component_{button,button_disabled,row_centered,switch,slider,message}_{light,dark}.png`, all exact (none draws a sprite).
- ASV-165 golden: `list_header_pills_light.png` (`ListDisplayOptionsScreenshotTest`, `app/src/test/`), exact: `StardewListHeader` fed by a `ListDisplayOptionsMenu` with two pill rows and one sheet section off its default ("Sort & filter · 1"). `ListDisplayOptionsStoreTest` and `ListDisplayOptionsMenuTest` beside it.
- ASV-128 goldens: `component_backdrop_{light,dark}.png`, exact. `StardewBackgroundTest` (`app/src/test/`): the backdrop adds no TalkBack node, and the blur's maths (box radii, the 90% composite in each appearance).
- ASV-166 goldens (`ComponentScreenshotTest`), all exact: `tile_grid_{light,dark}.png`, `tile_menu_light.png` (the whole window, `captureScreenRoboImage`, as the menu is a popup; 420 × 504 dp), `heart_meter_{10,14}_light.png`, `heart_meter_dark.png`, `hearts_stepper_{light,dark}.png`, `row_hearts_light.png`, `row_tags_light.png`. `StardewTileGridTest` and `StardewHeartsStepperTest` (`app/src/test/`): tap, long press, disabled entry, TalkBack actions, the column rule at 360 dp, and the stepper's range.
- ASV-177 goldens (`ComponentScreenshotTest`), all exact (no sprite): `filter_sheet_{light,dark}.png` (a saved Villagers-like menu, two sections off their default, "Sort & filter · 2") and `filter_sheet_session_light.png` (Heart Events' session-only menu), each the button over the sheet's sections on the sheet's colour. `StardewFilterSheetTest` (`app/src/test/`) opens the real sheet: a pill saves a saved list's entry and writes nothing in session mode; the badge counts sheet sections off their default, never a pill row; the sheet is headings over pills, with no switch and no Done or close button.
- ASV-209 goldens (`ComponentScreenshotTest`), all exact (no sprite): `component_menu_button_closed_{light,dark}.png` (the "Change" button over three bundles) and `component_menu_button_open_{light,dark}.png` (the whole window, `captureScreenRoboImage`, as the drop-down is a popup; 420 × 400 dp, the second option checked). `StardewMenuButtonTest` (`app/src/test/`): a tap opens the options in order with the chosen one `selected`, a pick calls `onChoose` once and closes, TalkBack reads a button named by its title with the value as its state, and a minimum-width modifier widens the button.
- ASV-210 goldens (`ComponentScreenshotTest`), each with a threshold, as they draw the 48 px `Gold` / `Health` / `Energy` art (and the stars) at 36 px, which Linux CI samples differently from macOS: `component_stats_fish_{light,dark}.png` (a fish's Normal, Silver and Gold rows), `component_stats_dish_{light,dark}.png` (a dish's one row) and `component_stats_large_text_light.png` (the fish at twice the font scale, its values stacked under each star). Thresholds: dish 0.04%, large text 0.03% (both still fail on one changed digit), fish 0.08%, which pins layout and art only (CI noise, 158 px, exceeds a one-digit change; the large-text shot and the test pin the figures). `StardewStatsBlockTest` (`app/src/test/`): each row's one content description, a missing value drawn as "—" and left out of it, the stars' asset names.
- ASV-242 goldens (`ComponentScreenshotTest`), all exact (no sprite; the plank, box and arrow art draw at whole multiples, as `component_list_screen_*`): `component_tracker_list_{light,dark}.png` (iOS `TrackerListView`'s preview rows: "Buildings, 3 of 10", then Buildings, Tools, Achievements and Renovations, Deluxe Coop hidden by "Relevant now") and `tracker_list_empty_light.png` (a search matching nothing: the empty state under the progress plank). `StardewTrackerListTest` (`app/src/test/`): the plank counts every row, a non-toggleable row has no box and no "Mark done", "Open <title>" follows "Mark done", a row tap goes to `onOpen`, else `onOpenItem`, else the toggle, and the empty state turns "Relevant now" off with no search or clears the search.
- ASV-243 goldens (`ComponentScreenshotTest`), all exact (no sprite): `component_fact_card_{light,dark}.png` (three quest-like lines) and `component_stepper_card_{light,dark}.png` ("Capacity: 5 fish", both buttons live). `StardewFactCardTest` and `StardewStepperCardTest` (`app/src/test/`): one TalkBack node per card, its label or name and value, the Increase action and `setProgress` calling `onStep`, and nothing at the top end.
- ASV-265 goldens (`ComponentScreenshotTest`), all exact (the sprites and box draw at whole multiples, as `component_checkoff_row_*`; the large-text row has no art): `component_row_control_{light,dark}.png` (two check-off rows, "Details" at the trailing end in the glass) and `component_row_control_large_text_light.png` (a title-only row at twice the font scale, "Details" under the title). `StardewRowControlTest` (`app/src/test/`): one TalkBack stop with "Mark done" then the control's action, no node of the control's own, a tap on the control runs it and not the row, beside the title by default and on a line of its own at AX sizes.
- Sprint 3 villager goldens (`app/src/test/.../ui/villagers/`; where a page draws sprites, its test's class comment gives their sizes and a tie-free test in the class (`everySprite…`, `everySmallSprite…`, `everyTilesArt…`, `everyComposedSprite…`) checks them; `ScheduleScreenshotTest` and `ChildrenScreenTest` draw none):
  - `villagers_grid_{light,dark}.png`, `villagers_grid_romanceable_light.png` (`VillagersGridScreenshotTest`, ASV-168), exact.
  - `villager_detail_{light,dark}.png` (`VillagerDetailScreenshotTest`, ASV-169): the top of Abigail's page, header, Schedule and Events, the Friendship cards; 0.005% allowed for the season icon's one tied row. `villager_detail_gift_menu_light.png` (a gift tile's long-press menu, the whole window) and the relationship card, `villager_detail_marriage_{light,dark}.png` (ASV-170: stepper, spouse status, Marriage facts, item rows, Children), exact.
  - `children_light.png` (`ChildrenScreenTest`, ASV-170), exact.
  - `gifts_list_{light,dark}.png` (`GiftsListGoldenScreenTest`, ASV-171), exact.
  - `birthdays_{light,dark}.png` (Spring, exact) and `birthdays_winter_light.png` (0.006% for Harvey's two tied columns) (`BirthdaysScreenshotTest`, ASV-172).
  - `heart_events_{light,dark}.png` (0.003% for Abigail's one tied column) and `heart_events_one_villager_light.png` (exact) (`HeartEventsScreenshotTest`, ASV-173); `heart_event_detail_{light,dark}.png` (`HeartEventScreenshotTest`, 0.005% for the season icon's row).
  - `schedule_{light,dark}.png`, `schedule_alternatives_light.png` (Rain), `schedule_sheet_light.png` (the open sheet, the whole window) (`ScheduleScreenshotTest`, ASV-174), exact.
  - `friendship_{light,dark}.png` (the list) and `friendship_editor_{light,dark}.png` (one villager's editor) (`FriendshipGoldenScreenTest`, ASV-176), exact.
- ASV-349 golden (`ComponentScreenshotTest`), exact: `component_tile_villager_light.png` (catalog section "Tile, villager composite": Abigail and George as `VillagerComposite` tiles, 126 dp wide, so each 300 × 152 `Villager_<Name>` draws 252 × 128 px at xhdpi, 21/25 and 16/19, no nearest-neighbour ties). `StardewTileGridTest` (`app/src/test/`): the composite is one tagged TalkBack button named by the villager, its name and art hidden, in `villagerTileName` with no text inset.
- ASV-351 golden (`ComponentScreenshotTest`), exact (text only): `component_report_button_light.png` (catalog section "Report button": "Abigail" over "Sunny Farm" with Report at the trailing edge, then a title long enough to wrap inside the button-wide margins). `ReportButtonTest` (`app/src/test/.../ui/villagers/`): in the shell, Abigail's page, her schedule and her 2-heart event each carry one Report, a button announced "Report incorrect info", whose tap sends "Villager: Abigail", "Schedule: Abigail", "Event: Abigail 2-heart" as a data issue, and her Heart Events list carries none. `StardewReportButtonTest` (`app/src/test/`): the word is capped at 22 (same width at 2x and 3x as at 22 / 16). Re-recorded for the bar's button: `villager_detail_{light,dark}`, `villager_detail_marriage_{light,dark}`, `villager_detail_gift_menu_light`, `schedule_{light,dark}`, `schedule_alternatives_light`, `schedule_sheet_light`, `heart_event_detail_{light,dark}`.
- ASV-352: `ReportButtonS4Test` (`app/src/test/.../ui/checklists/`): in the shell, the fish, museum, dish and bundle pages each carry one Report whose tap sends "Fish: Albacore", "Museum: Quartz", "Dish: Fried Egg", "Community Center: Spring Crops Bundle" (and "Community Center: 2,500 Bundle") as a data issue, with iOS's subject and body. Re-recorded for the bar's button (only the word's box changes): `fish_detail_{light,dark}`, `fish_detail_legendary_light`, `cooking_detail_{light,dark}`, `cooking_detail_sashimi_light`, `cc_bundle_{light,dark}`, `cc_bundle_remixed_pick_note_light`; and, with the new bar strip moving the page down, `museum_detail_{light,dark}`, `museum_detail_lost_book_light`.
- ASV-407 goldens (`ComponentScreenshotTest`), all exact (text and shapes, no sprite): `component_player_switcher_{light,dark}.png` (catalog section "Player switcher": "Abigail" with Report and the switcher, Ben viewed, then "Friendship" with the switcher alone), `component_shared_badge_light.png` (the badge alone, then on "Community Center"'s bar) and `component_initials_avatar_light.png` (five names at 24 dp, then "Pack Fixture" square at 48 dp). `StardewPlayerSwitcherTest` (`app/src/test/`): the menu titled "Viewing" lists the players in order with the viewed one `selected`, choosing it again calls nothing, another calls `onSelect` once, TalkBack's label and state, the avatar's growth to the cap, the badge's words and the initials rule. `CoopChromeTest` and `CoopScreensTest` (`app/src/test/.../ui/shell/`) cover the mount table and the shell's switch.
