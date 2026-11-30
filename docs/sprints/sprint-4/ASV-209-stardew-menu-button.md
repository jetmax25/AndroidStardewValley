# ASV-209: Add the Stardew menu button: a button whose drop-down marks the chosen option

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-208 (shared `ANDROID.md`; file order only) |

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

- [ ] `StardewMenuButtonTest` (Compose UI): tapping opens the options; the chosen option is marked (semantics `selected`); picking an option calls `onChoose(id)` once and closes; TalkBack label "Change", state description the value.
- [ ] Goldens `component_menu_button_{closed,open}_{light,dark}` committed and verified.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out

(Implementer fills.)
