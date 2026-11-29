# ASV-007: Build the five-tab Compose shell behind a debug switch

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-005, ASV-006, ASV-009 |

**Parity row:** `docs/parity/MATRIX.md` → 5-tab shell behind debug switch (decision D11)
**iOS reference (at `034ccf35`):** `Packages/AppShell/Sources/AppShell/AppShellCoordinator.swift` (hub wiring ~178–272), `Packages/CoreUI/Sources/CoreUI/Patterns/Hub/`, `TabIcons.xcassets` and `Icons.xcassets` (Today and Farm icons, see `TabBarAppearance.swift:66-72`)

## Scope

- `ShellActivity` (Compose, Navigation Compose) with the wooden tab strip: **Today | Villagers | Checklists | Farm | Explore**, tab icons from the exported iOS sprites the iOS tab bar uses (`TabBarAppearance.swift`).
- Each hub tab shows its hub screen with every row iOS has, in iOS order, grouped and iconed as iOS. Rows whose feature is not built yet open a shared "Coming soon" placeholder screen naming the feature. Today shows a placeholder.
- A current-farm header bound to `FarmStore` (ASV-006).
- Entry: debug builds only — a "Try the new app" row in the old app's Purchases/More area or a launcher shortcut, gated by `BuildConfig.DEBUG`. Release builds never reach `ShellActivity`.
- Robolectric/Roborazzi screenshots: each of the 5 hubs, light and dark.

## Out of scope

- Any real feature screen (S2+). Tablet two-pane (S9).

## Acceptance criteria

- [ ] Screenshot tests for the 5 hubs pass with committed goldens.
- [ ] A test asserts each hub's row titles equal the iOS hub's rows (list transcribed in the test with the iOS file:line cited).
- [ ] Release build: `ShellActivity` unreachable (manifest/source-set check quoted).
- [ ] Validate command green; CI green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out
