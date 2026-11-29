# ASV-127: Port the plain button, centred row, switch, slider and screen message

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | — |

**Parity row:** component gaps for Today, item detail and search (`docs/sprints/BACKLOG.md` 2.10: "plain button"; ANDROID.md "Button", centred row)
**iOS reference (at `034ccf35`):** `Packages/CoreUI/Sources/CoreUI/Components/StardewButtonStyles.swift:7-52` (`StardewButtonStyle`: `rowTitle` text, `onFilledText`, padding 20/12, `StardewButtonMetric` min height and radius, `buttonBackground`, pressed 0.85, disabled text alpha) and `StardewButton.swift` (metrics); `StardewRow.swift:204-205` (`.centered`: centred text on glass, no accessory); `Foundation/StardewTheme+SwiftUI.swift:284-305` (`toggleTint` = `controlOn`) and the slider tint iOS `StardewPalette.progressTint` = Android `StardewColors.progressFill` (`TodayView.swift:368-375`); `Foundation/StardewFontBindings.swift:238-251` (`stardewMessage`: title3 text, body detail, `textColor`).

## Scope

- `ui/design/StardewButton.kt`: `StardewButton(title, onClick, enabled)` = iOS `.stardew`.
- `ui/design/StardewRow.kt`: a centred form (`StardewCenteredRow(text)` or `form = Centered`): centred text on the row glass, no accessory, optional heading semantics (item detail's "Needed for" group titles).
- `ui/design/StardewControls.kt`: `StardewSwitch` (on track `controlOn`) inside a `StardewCard` row with its title (`Show all seasons` use); `StardewSlider` over integer steps with `progressFill`, a TalkBack label and value text.
- `ui/design/StardewMessage.kt`: a screen message (title + detail) for a list's empty or prompt state.
- Each in the debug catalog (`ComponentCatalog.kt`), in `docs/design-system/ANDROID.md` (mark ported), with goldens.

Files: `app/src/main/java/com/pickledgames/stardewvalleyguide/ui/design/{StardewButton,StardewRow,StardewControls,StardewMessage}.kt`, `app/src/debug/.../ui/design/catalog/ComponentCatalog.kt`, `app/src/testDebug/.../ui/design/catalog/ComponentScreenshotTest.kt`, `app/src/test/.../ui/design/StardewComponentsTest.kt`, `docs/design-system/ANDROID.md`, goldens `app/src/test/screenshots/component_{button,button_disabled,row_centered,switch,slider,message}_{light,dark}.png`.

## Out of scope

- The toggle row (`StardewToggleRow.swift`), list display options and filter sheet (S3 ASV-165), tiles (S3 ASV-166).

## Acceptance criteria

- [ ] Goldens above committed and verifying.
- [ ] `StardewComponentsTest`: the button is a TalkBack button and does not fire when disabled; the switch toggles and reads on/off; the slider snaps to integer steps and reports its value text; the centred row has no click action and is a heading when asked.
- [ ] `ANDROID.md`: "Button" and the centred row marked ported with their Compose names; new rows for switch, slider and message.
- [ ] Validate command green; CI green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out

(Implementer fills.)
