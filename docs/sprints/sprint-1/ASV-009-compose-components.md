# ASV-009: Port the iOS components and screen patterns to Compose

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-003, ASV-005 |

**Parity row:** `docs/parity/MATRIX.md` → Compose + design system (decision D3)
**iOS reference (at `034ccf35`):** `docs/design-system/INVENTORY.md`, `docs/design-system/GUIDELINES.md`, `Packages/CoreUI/Sources/CoreUI/Components/`, `Packages/CoreUI/Sources/CoreUI/Patterns/` (Hub, List, Detail, Offer), the wood tab strip source (`TabBarAppearance.swift` and the art it uses)

## Scope

- In `com.pickledgames.stardewvalleyguide.ui.design` (tokens and theme from ASV-003): wooden tab strip, hub screen + `HubRow`, list screen (search, controls row, display toggles), standard row with sprite lead, detail header, section header, check-off row, empty state, Pro badge.
- Add each to ASV-003's debug catalog and to `docs/design-system/ANDROID.md` (ported / later).
- Roborazzi screenshot per component, light and dark.

Files: only `ui/design/**`, the debug catalog, its screenshot tests and `docs/design-system/ANDROID.md` — never build files, the manifest or the database (so it can run beside ASV-006).

## Out of scope

- Feature screens; the app shell (ASV-007).

## Acceptance criteria

- [ ] Screenshot goldens committed and verifying for every component listed, light and dark.
- [ ] `ANDROID.md` marks each listed component ported with its Compose name.
- [ ] Validate command green; CI green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out
