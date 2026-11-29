# ASV-127: Port the plain button, centred row, switch, slider and screen message

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | — |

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

- [x] Goldens above committed and verifying.
- [x] `StardewComponentsTest`: the button is a TalkBack button and does not fire when disabled; the switch toggles and reads on/off; the slider snaps to integer steps and reports its value text; the centred row has no click action and is a heading when asked.
- [x] `ANDROID.md`: "Button" and the centred row marked ported with their Compose names; new rows for switch, slider and message.
- [x] Validate command green; CI green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| The centred form is its own composable, `StardewCenteredRow(text, isHeading)`, appended to `StardewRow.kt`, not a `form` parameter on `StardewRow`. | It takes none of `StardewRow`'s other parameters (iOS drops image, box, detail and accessory for `.centered`); a separate function keeps `StardewRow`'s signature untouched for S3-166, which edits the file next. |
| `StardewSwitch` is the whole card row (title + switch on a `StardewCard`); the whole card toggles and is one TalkBack stop with role Switch. The inner Material `Switch` only draws (`onCheckedChange = null`). | The ticket's one use is "Show all seasons" in a card; one stop that says title and On/Off matches iOS's `Toggle` as a single VoiceOver element. A larger hit target than iOS's switch alone. |
| Switch thumb is white and full size in both states (`thumbContent = {}`), off track `controlOff`, no border. | iOS draws a same-size white thumb; Material 3 shrinks it when off. `controlOff` is the role for an off track where one can be coloured. |
| `StardewSlider` draws its own thumb (28 dp white disc, `shadowSoft`) and track (4 dp, `progressFill` then `progressTrack`) through Material's `thumb` and `track` slots. | Material 3's default slider draws a bar thumb, a gap, and a stop dot: Material-default look (D3). iOS's system slider is a round thumb on one continuous track. |
| The slider does not include the value text line or its card; callers (ASV-135's time slider) place those. | The ticket's slider is the control with a TalkBack label and value text; iOS's card and text line belong to `TodayTimeSlider`. |
| `StardewMessage` uses the `title3` and `body` text styles (no hard shadow), via `StardewTheme.textStyle(StardewTextStyle)`. | iOS `stardewMessage` sets `primaryFont(textStyle:)` fonts directly, not a role, so no text shadow. |
| Switch, slider and screen message are listed in ANDROID.md's inventory table as extra rows marked "Not an INVENTORY row", and the count line says so. | The ticket asks for new rows; iOS INVENTORY at `034ccf35` has no row for them, so the 82-row INVENTORY count is kept and the 3 extra rows are counted separately. |
| All six new goldens compare exactly (no threshold). | None draws a sprite, so the ASV-009 Linux/macOS sprite-sampling exception does not apply. |

## Close-out

- Added `StardewButton.kt`, `StardewControls.kt` (`StardewSwitch`, `StardewSlider`), `StardewMessage.kt`; appended `StardewCenteredRow` to `StardewRow.kt`.
- Catalog: six sections appended to `ComponentCatalog.kt` ("Button", "Button, disabled", "Centred row", "Switch", "Slider", "Screen message"); `ComponentScreenshotTest` captures each light and dark (12 goldens).
- `StardewComponentsTest`: five new tests (button role and disabled, switch toggle and On/Off, slider snap and value text, centred row no click and heading, message one stop).
- `ANDROID.md`: Button and the centred row marked ported with their Compose names; switch, slider and screen message rows added; count line updated.
- No existing golden changed.
