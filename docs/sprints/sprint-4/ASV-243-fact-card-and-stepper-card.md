# ASV-243: Add the fact card and the stepper card components

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-242 (shared catalog files only) |

**Parity row:** `docs/parity/MATRIX.md` → Crafting; Quests; Secret notes; Raccoon requests, books, fish ponds (shared components)
**iOS reference (at `034ccf35`):** fact cards `Packages/QuestsFeature/Sources/QuestsFeature/QuestsViews.swift:16-35` (lines + spoken label), `CraftingViews.swift:16-29`, `SecretNotesViews.swift:16-30`, `ExtrasViews.swift:10-24`; stepper `Packages/ExtrasFeature/Sources/ExtrasFeature/ExtrasViews.swift:345-376` (`PondCapacityCard`), `Packages/CoreUI/Sources/CoreUI/Foundation/StardewTheme+SwiftUI.swift:308` (`stardewStepperTint`).

**Shared files:** `ANDROID.md`, `ComponentCatalog.kt`, `ComponentScreenshotTest.kt` (after ASV-242, which is after part A's ASV-210).

## Scope

- New `app/src/main/java/com/pickledgames/stardewvalleyguide/ui/design/StardewFactCard.kt`:
  - `StardewFactCard(lines: List<String>, spokenLabel: String? = null)`: the existing `StardewCard`, each line in `body` (`space.xs` apart), one TalkBack stop whose label is `spokenLabel` or the lines joined ", ".
  - `StardewStepperCard(text, name, value, canDecrement, canIncrement, onStep(up: Boolean))`: text in `body` on a `StardewCard`, − and + at the trailing end (the `StardewHeartsStepper` button look, 44 dp, dimmed at the ends), 44 dp tall; one TalkBack stop named `name`, value `value`, adjusted with `setProgress`/custom actions; the buttons hidden from TalkBack.
- Catalog entries and ANDROID.md rows.

## Out of scope

- Changing `StardewHeartsStepper` (left as is). A stats block: part A's `StardewStatsBlock` (ASV-210) is reused where a page needs one.

## Acceptance criteria

- [ ] `StardewFactCardTest`: three lines give one semantics node labelled "a, b, c"; `spokenLabel` wins when set.
- [ ] `StardewStepperCardTest`: one node named "Pond capacity" with value "5"; increment action calls `onStep(true)`; at the top end + is disabled and the increment action does nothing.
- [ ] Goldens `component_fact_card_{light,dark}`, `component_stepper_card_{light,dark}`.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| One shared fact card instead of four per-feature copies (iOS has one per package). | Same look and one TalkBack rule; Android has one module. |

## Close-out

(Implementer fills.)

Files: `…/ui/design/StardewFactCard.kt` (new), `ComponentCatalog.kt`, `ComponentScreenshotTest.kt`, `docs/design-system/ANDROID.md`, goldens; tests `app/src/test/…/ui/design/{StardewFactCardTest,StardewStepperCardTest}.kt`. About 300 lines.
