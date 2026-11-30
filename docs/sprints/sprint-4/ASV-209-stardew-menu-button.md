# ASV-209: Add the Stardew menu button: a button whose drop-down marks the chosen option

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | ASV-208 (shared `ANDROID.md`; file order only) |

**Parity row:** `docs/parity/MATRIX.md` → Community Center (remixed, Joja, shopping list, slots): the slot "Change" picker
**iOS reference (at `034ccf35`):** `Packages/CommunityCenterFeature/Sources/CommunityCenterFeature/CommunityCenterSlotHeader.swift:1-65` (`UIButton.stardew(title: "Change")` with a `UIMenu` of `UIAction`s, the chosen one `.on`; VoiceOver reads "Change" with the shown bundle as its value); `Packages/CoreUI/Sources/CoreUI/Components/StardewButton.swift` (the button's look).

## Scope

- `…/ui/design/StardewMenuButton.kt` (new): `StardewMenuButton(title, options: List<StardewMenuOption(id, title, isChosen)>, value: String?, onChoose: (id) -> Unit)`: the existing `StardewButton` look; a tap opens a drop-down listing the options in order, the chosen one with a check mark; picking one calls `onChoose` and closes it. Semantics: role Button, label `title`, state description `value`. No Material ripple (D3); menu surface in `StardewTheme` colours.
- Catalog entry (`ComponentCatalog.kt`) and goldens (`ComponentScreenshotTest.kt`): closed, and open with the second option chosen, light and dark.
- `docs/design-system/ANDROID.md`: the component's row.

Files: `…/ui/design/StardewMenuButton.kt`, `test/…/ui/design/StardewMenuButtonTest.kt`, `app/src/debug/.../ui/design/catalog/ComponentCatalog.kt`, `app/src/testDebug/.../ui/design/catalog/ComponentScreenshotTest.kt`, `docs/design-system/ANDROID.md`, goldens `component_menu_button_{closed,open}_{light,dark}.png`.

## Out of scope

- Its use in the Community Center slot header (ASV-211).

## Acceptance criteria

- [x] `StardewMenuButtonTest` (Compose UI): tapping opens the options; the chosen option is marked (semantics `selected`); picking an option calls `onChoose(id)` once and closes; TalkBack label "Change", state description the value.
- [x] Goldens `component_menu_button_{closed,open}_{light,dark}` committed and verified.
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| The button is as wide as its title, not full width as `StardewButton` | iOS's "Change" sits in a horizontal stack beside a spacer, so it takes its intrinsic width; a caller can still widen it with `modifier` |
| The drop-down reuses `StardewTileMenu`'s plate (`surfaceOnArt`, `radius.card`, `body`, 44 dp entries, under the anchor or above) | The one drawn menu the design system already has; iOS draws the system menu, which Android has no non-Material equivalent of |
| The check mark is drawn (a `Canvas` tick in the body colour) in a 16 dp leading slot, every option keeping the slot | No font glyph dependence (Pixellari has no check); titles stay aligned, as iOS's menu aligns them |
| Options are `selectable` (semantics `selected`) with `Role.Button`; the button clears its child text and sets label `title`, state description `value` | The ticket's TalkBack contract; one stop for the button |
| The drop-down opens from a button tap only (no long-press), and is closed by a pick, a tap outside or Back | iOS `showsMenuAsPrimaryAction` |

## Close-out

- Added `StardewMenuButton` / `StardewMenuOption` (`app/src/main/java/com/pickledgames/stardewvalleyguide/ui/design/StardewMenuButton.kt`), the catalog's "Menu button" section (`MenuButtonSection`), four goldens `component_menu_button_{closed,open}_{light,dark}.png` (the open shots are screen shots, as the tile menu's, since the drop-down is a popup) and the `ANDROID.md` "Menu button (ASV-209)" table.
- `StardewMenuButtonTest`: 4 tests green (closed shows no options; tap opens them in order with the second `selected`; a pick calls `onChoose("sticky")` once, closes, and the state description follows; role Button, label "Change", state description the value). `NoRippleSourceTest` green.
- Validate command green (known flakes on earlier runs, each failing once under load and then passing on the next run: `VillagerDetailScreenTest` (assertion), `VillagersGridScreenshotTest` (`AppNotIdleException`, load average about 14), `SearchKeystrokePerformanceTest` (timing)). No other golden changed.
