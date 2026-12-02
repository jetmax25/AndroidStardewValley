# ASV-343: Draw a template icon in its row's text colour where iOS does, and tidy the art cache's job

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-342 (`StardewArt.kt`, `StardewArtCacheTest.kt`), ASV-348 (gifts, villager detail and grid goldens: after lane V) |

**Backlog:** `docs/sprints/BACKLOG.md` 10.1.1, 10.2.3 (deleted from the backlog by the sprint-5 plan).
**Parity row:** — (shared art; D3 look)
**iOS reference (at `034ccf35`):** `Packages/CoreUI/Sources/CoreUI/Foundation/StardewColorRoles.swift:63` (`tint` is white in both appearances) and `SceneDelegate.swift:32` (it is the window tint), so a UIKit template image such as the wood strip's `calandar_icon` and `Map_Icon` (`TabBarAppearance.swift:166`) draws white; the black Gift icon on a light row comes from SwiftUI's foreground style where a row tag draws it (`Packages/CoreUI/Sources/CoreUI/Components/StardewRow.swift:1031-1032`), not from a tint role. `docs/design-system/ANDROID.md:45` records one palette for both appearances.

## Scope

- 10.1.1: `ui/design/StardewArt.kt` (`TEMPLATE_IMAGES`, `:72-91`, and `StardewArtImage`'s tint) takes the tint **from its caller**: a default of `StardewColors.tint` (white, unchanged), and the row-tag / stat path passes that context's text colour, as iOS's foreground style. List every call site of a template image in the PR and the colour each takes: the wood tab strip (`ui/design/StardewWoodTabStrip.kt:54, 58`) and the bar keep white; the row tags (gift icon on the gifts list and villager detail) take the row's text colour.
- 10.2.3: the job body releases the pending count in its own `finally` (today `isIdle` is briefly false after a load); pass `applicationContext` to the job (`:177`); strengthen `StardewArtCacheTest`'s decode-sharing test (the flaky lines 119/125 and `StardewComponentsTest.kt:295`).

## Out of scope

- The check-and-insert race (ASV-342). Any colour role change in `StardewColors.kt`.

## Acceptance criteria

- [ ] `StardewArtTest`: `Gift_Icon` in a row tag draws in the row's text colour in light mode and in dark mode; the same image with no caller colour draws white; a non-template image is not tinted.
- [ ] `StardewArtCacheTest`: `isIdle` is true right after `load` returns (fails on the old code); the job's context is the application's.
- [ ] Every `shell_*` golden and the tab-strip goldens unchanged; the re-recorded row goldens (gifts, villager detail) listed in the PR.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Colour per place it is drawn, not per colour scheme. | iOS's tint is white everywhere; the dark icon is the row's foreground (plan review of #154, finding 6). |

## Close-out

(Implementer fills.) Files: `…/ui/design/StardewArt.kt`, the template call sites it changes, tests, goldens. About 200 lines.
