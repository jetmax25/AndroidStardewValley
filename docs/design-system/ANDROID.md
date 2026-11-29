# Android design system (Compose)

**Status:** written for ASV-003 (tokens and theme). ASV-009 adds components and updates the "Android" column of the component table. **Source of truth:** the iOS design system at `034ccf35` (decision D1): `docs/design-system/GUIDELINES.md`, `docs/design-system/INVENTORY.md` and `Packages/CoreUI/Sources/CoreUI/Foundation/` in `StardewValleyGuide`. This file says where each iOS piece lives on Android; the rules themselves stay in GUIDELINES.

Code: `app/src/main/java/com/pickledgames/stardewvalleyguide/ui/design/` (package `com.pickledgames.stardewvalleyguide.ui.design`). Every token carries a KDoc line naming its iOS source.

## Using it

- Wrap a Compose screen in `StardewTheme { … }`. It picks the light or dark table from the system, takes the font-style choice (`FontStyle.Pixel` by default) and the UI language (for the CJK fallback), and sets a Material 3 base in which **every one of Material 3's 48 colour roles** is a Stardew role (table below) and every type slot a Stardew face, so a stock Material widget draws no Material baseline colour (decision D3: not Material-default). `StardewMaterialSchemeTest` fails if a role is not wired to a Stardew role or keeps a Material baseline value.
- Read tokens through the object: `StardewTheme.colors.surfaceRow`, `StardewTheme.textStyle(StardewTextRole.RowTitle)`, `StardewSpace.l`, `StardewRadius.card`, `StardewMotion.standard.spec(reduceMotion)`.
- Units: one iOS point is one dp, and one iOS text point is one sp. Text grows with the system font scale, as iOS text grows with Dynamic Type. iOS scales each role by its own text style (`UIFontMetrics`); Android has one font scale for all text, so a role's `textStyle` is kept as its iOS reference only.
- Text: `StardewTheme.textStyle(role)` is the role's face and size, in `textPrimary`, with the hard shadow (`elevation.textHard`) when the pixel face is drawn. The shadow's 1 or 2 dp offset follows the drawn size, as on iOS; the drawn size is the role's sp converted by the screen's `Density`, so it follows Android 14+'s non-linear font scaling. A place of fixed height passes `maximumSize` (bars: `StardewTypography.BAR_TITLE_MAXIMUM` 28, `BAR_BUTTON_MAXIMUM` 22).
- Reduce Motion is Android's "Remove animations" (animator duration scale 0): `StardewMotion.rememberReduceMotion()`, which follows a change of the setting while the screen is open. Tokens return 0 ms and `ambient` never starts, as on iOS.
- Icons: `material-icons-core` is on the classpath (Material 3 no longer brings it). It has no "open in new" glyph, so the external-link mark is drawn as its own `ImageVector` (ASV-009).
- CJK fallback: the language is the device's first locale. iOS keys on the app's resolved localization, which differs for a locale the app does not ship (for example `ko`): there Android draws the system font where iOS draws Pixellari. To revisit with the S9 languages ticket.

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

Stock widgets still pick their own *combination* of roles (for example a Switch's off track is `surfaceContainerHighest`, not `controlOff`). ASV-009's components set the Stardew role a place needs explicitly; this base only guarantees no Material colour shows when they do not.

## Light and dark

iOS keeps **one palette for both appearances** (GUIDELINES "Colour roles", 3a's Q1): white text on dark glass over the art in both. `StardewColors.light` and `StardewColors.dark` are therefore the same table today, and the light and dark token goldens are the same picture. What follows the appearance on iOS is the blur over the backdrop art (`art.backdrop`), which the backdrop component draws (ASV-009). `StardewTheme.isDark` tells it which.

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
| `StardewTheme.swift` | `StardewTheme.kt`, `StardewTypography.kt` | `Configuration` → the composable's parameters and composition locals; `FontStyle`, `StardewTextRole`, `primaryFont(textStyle:)` (`StardewTextStyle`), `hardShadowOffset`, `BarFontLimit`, `pixelFaceDraws`. UIKit appearance proxies (`UINavigationBar`, `UISearchBar`) have no Compose equivalent: bars are ASV-009 components. |
| `StardewTheme+SwiftUI.swift` | `StardewTheme.kt` | `StardewPalette` → `StardewTheme.colors`; `StardewFont` → `StardewTheme.textStyle`; `StardewBackground` → ASV-009 / later. |
| `StardewFontBindings.swift` | `StardewTheme.kt` (by design of Compose) | UIKit views re-reading the font on a style or size change. Compose recomposes on a theme change by itself; nothing to port. The table helpers in it (`stardewHeaderFooter`, `keepLastRowClearOfAssistantBubble`) are components: ASV-009 / later. |
| `StardewSpacing.swift` | `StardewSpacing.kt` (`StardewSpace`) | `hairline` 2 … `xl` 24, dp. |
| `StardewRadius.swift` | `StardewRadius.kt` | `field` 4, `plate` 10, `promo` 12.5, `card` 15, `capsule` (height ÷ 2, or `capsuleShape`). |
| `StardewElevation.swift` | `StardewElevation.kt` | `TextHard` (offset rule, blur 0), `floating`, `promo`. |
| `StardewMotion.swift` | `StardewMotion.kt` | `press`, `standard`, `ambient`, `reveal`; Core Animation curves as cubic béziers; Reduce Motion rule. |
| `StardewNamedSizes.swift` | `StardewNamedSizes.kt` | `Tile`, `Detail`, `Button`, plus the GUIDELINES "Named sizes" and multipliers the iOS metric enums keep (`Plank`, `Stats`, `PromoButton`, `Row`). |
| `StardewArtTokens.swift` | `StardewArtTokens.kt` | Art named by iOS asset name; `HubIcon` sizes, aspect-fit, nearest-neighbour. The SF Symbol external mark gets a Material glyph in ASV-009. |
| `StardewArt.swift` | `StardewArtTokens.kt` (`PlankCaps`) | The host-supplied art struct is not needed: drawables are in the app (ASV-005). The plank's stretch caps are kept. |
| `StardewChrome.swift` | `StardewChrome.kt` | Android takes the iOS 18–25 fallback column for every platform token (no system glass). |
| `UIColorExtensions.swift` | Not ported | A hex-string `UIColor` initializer; Compose has `Color(0xAARRGGBB)`. |
| `NibFileOwnerLoadable.swift` | Not ported | UIKit nib loading. |

## Components and patterns

Every row of iOS `docs/design-system/INVENTORY.md` ("Rows") at `034ccf35`, in its order. Foundation rows map to the files above (except `StardewBackground`, a component in all but name); every component and pattern is **ASV-009 / later** until ASV-009 ports it and changes its cell to the Compose name (ported) or leaves it for a later sprint.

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
| `StardewBackground` | Foundation | — | `StardewBackground` | ASV-009 / later (the backdrop component) |
| `NibFileOwnerLoadable` | Foundation | — | — | Not ported: UIKit nib loading has no Compose equivalent. |
| `StardewHostedScreen` | Foundation | — | — | Not ported: UIKit-in-SwiftUI hosting marker; Compose screens need none. |
| `StardewRowContent` | Component | `StardewRowCell` | `StardewRow` | ASV-009 / later |
| `StardewRowContent.Accessory` | Component | `StardewRowCell` | `StardewRow` | ASV-009 / later |
| `StardewRowStat` | Component | — | — | ASV-009 / later |
| Checkbox | Component | `StardewCheckbox` | `StardewCheckboxView` | ASV-009 / later |
| `StardewHubRowContent` | Component | `StardewHubRowCell` | `StardewHubRow` | ASV-009 / later |
| Toggle row | Component | `StardewToggleRowCell` | `StardewToggleRow` | ASV-009 / later |
| Section header/footer on art | Component | `stardewHeaderFooter` | `StardewPlank` | ASV-009 / later |
| `StardewPlankForm` | Component | `StardewPlankHeader` | `StardewPlank` | ASV-009 / later |
| `StardewPlankView` | Component | `StardewPlankView` | — | ASV-009 / later |
| `StardewPlankTextRole` | Component | — | — | ASV-009 / later |
| `StardewPlankForm.progress` | Component | `StardewPlankHeader` | `StardewPlank` | ASV-009 / later |
| `StardewTileItem` | Component | `StardewTileView` | `StardewTile` | ASV-009 / later |
| `StardewTileForm` | Component | — | — | ASV-009 / later |
| `StardewTileSection` | Component | — | — | ASV-009 / later |
| `StardewTileColumns` | Component | `StardewTileView` | `StardewTile` | ASV-009 / later |
| Tile row | Component | `StardewTileRow` | — | ASV-009 / later |
| `StardewTileMenuAction` | Component | `StardewTileView` | `StardewTile` | ASV-009 / later |
| `StardewInitialsAvatar` | Component | `StardewInitialsAvatar` | — | ASV-009 / later |
| `StardewPlayerSwitcherChip` | Component | `StardewPlayerSwitcherChip` | — | ASV-009 / later |
| `StardewSharedBadge` | Component | `StardewSharedBadge` | — | ASV-009 / later |
| Tile row cell | Component | `StardewTileRowCell` | — | ASV-009 / later |
| Tile stack | Component | `StardewTileStack` | — | ASV-009 / later |
| `StardewTileSource` | Component | — | — | ASV-009 / later |
| `StardewTilePaging` | Component | — | — | ASV-009 / later |
| Tile grid (SwiftUI) | Component | — | `StardewTileGridView` | ASV-009 / later |
| `StardewDetailArt` | Component | `StardewDetailHeader` | `StardewDetailHeaderView` | ASV-009 / later |
| Card | Component | — | `StardewCard` | ASV-009 / later |
| Glass list row | Component | — | `StardewListRowModifier` | ASV-009 / later |
| Button | Component | — | `StardewButtonStyle` | ASV-009 / later |
| Promo button | Component | — | `StardewPromoButtonStyle` | ASV-009 / later |
| Filter pills | Component | `StardewFilterBar` | — | ASV-009 / later |
| `StardewListSearch` | Component | `StardewListHeader` | `StardewListHeaderView` | ASV-009 / later |
| Searchable list | Component | `StardewSearchableList` | — | ASV-009 / later |
| Filter sheet | Component | — | `StardewFilterSheet` | ASV-009 / later |
| Display options menu | Component | `ListDisplayOptionsMenu` | — | ASV-009 / later |
| Sort & filter button | Component | `ListDisplayOptionsButton` | — | ASV-009 / later |
| `ListDisplayOptions` | Component | — | — | ASV-009 / later |
| `ListDisplayOptionsStore` | Component | — | — | ASV-009 / later |
| `ListEmptyState` | Component | `ListEmptyStateCell` | `ListEmptyStateView` | ASV-009 / later |
| Stats block | Component | `StardewStatsView` | `StardewStatsBlock` | ASV-009 / later |
| Growth strip | Component | `StardewGrowthStrip` | `StardewGrowthStripView` | ASV-009 / later |
| Figure lines | Component | `StardewFigureLines` | — | ASV-009 / later |
| Bar title | Component | `StardewBarTitleView` | `StardewBarTitle` | ASV-009 / later |
| `ItemHeaderConfiguration` | Component | `ItemHeaderCell` | — | ASV-009 / later |
| List pattern | Pattern | `StardewListScreenRenderer` | `StardewListScreen` | ASV-009 / later |
| `TrackerListState` | Pattern | — | `TrackerListView` | ASV-009 / later |
| `TrackerRow` | Pattern | — | — | ASV-009 / later |
| `TrackerSection` | Pattern | — | — | ASV-009 / later |
| `StardewListColumns` | Pattern | `StardewListColumnsAdapter` | `StardewAdaptiveColumns` | ASV-009 / later |
| Packed-row activation | Pattern | `StardewListColumnsActivatable` | — | ASV-009 / later |
| `HubRow` | Pattern | `StardewHubViewController` | — | ASV-009 / later |
| Split shell / sidebar | Pattern | `StardewSidebarViewController` | — | ASV-009 / later |
| Table screen base | Pattern | `StardewTableViewController` | — | ASV-009 / later |
| Tile table screen base | Pattern | `StardewTileTableViewController` | — | ASV-009 / later |
| Reportable screen | Pattern | `ReportableScreen` | — | ASV-009 / later |
| Tracking screen | Pattern | `TrackingScreen` | — | ASV-009 / later |
| Dwell reporting screen | Pattern | `DwellReportingScreen` | — | ASV-009 / later |
| `ChecklistItem` | Pattern | — | — | ASV-009 / later |
| `ChecklistDataSource` | Pattern | — | — | ASV-009 / later |
| Checklist screen base | Pattern | `ChecklistViewControllerBase` | — | ASV-009 / later |
| Wood tab strip | Component | `WoodTabStrip` | — | ASV-009 / later |
| Ask bubble | Component | `makeAssistantBubble()` | — | ASV-009 / later |
| Pro gate | Component | — | `ProGateView` | ASV-009 / later |
| `PlanGridCell` | Component | — | `StardewPlanGrid` | ASV-009 / later |
| `PlanGridGlyph` | Component | — | `StardewPlanGridSample` | ASV-009 / later |
| Calendar | Component | — | gap | ASV-009 / later |
| Adaptive multi-column container | Pattern | — | gap | ASV-009 / later |

82 rows: 15 Foundation (14 mapped to a Kotlin file or not ported with a reason, 1 — `StardewBackground` — ASV-009 / later), 67 components and patterns (ASV-009 / later).

## Debug catalog

`DesignSystemCatalogActivity` (`app/src/debug/java/com/pickledgames/stardewvalleyguide/ui/design/catalog/`) shows every token family, with buttons to switch light/dark and Pixel/System. It is declared in `app/src/debug/AndroidManifest.xml`, so a release APK does not contain it. Open it on a device or emulator with a debug build installed:

```
adb shell am start -n com.pickledgames.stardewvalleyguide.debug/com.pickledgames.stardewvalleyguide.ui.design.catalog.DesignSystemCatalogActivity
```

ASV-009 adds a section per component to `DesignSystemCatalog.kt`.

## Screenshot tests

Robolectric + Compose UI test + Roborazzi (decision A4), JVM only. Goldens are committed in `app/src/test/screenshots/`.

- `./gradlew recordRoborazziDebug` writes the goldens; `./gradlew verifyRoborazziDebug` fails on any difference. The validate command and CI run it with the unit tests.
- Tests that capture debug-only code (the catalog) live in `app/src/testDebug/`; token logic tests live in `app/src/test/`.
- Token goldens (`TokenScreenshotTest`): colour roles and type ramp, light and dark, plus the type ramp in the System font.
- A test that hosts content uses `@Config(application = Application::class)` so the real `StardewApp` (ads, billing, Dagger) does not start, and `@GraphicsMode(NATIVE)`.
