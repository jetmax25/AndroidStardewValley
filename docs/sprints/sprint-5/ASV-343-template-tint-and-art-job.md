# ASV-343: Draw a row tag's template icon black in Light and white in Dark, as iOS does, and tidy the art cache's job

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-342 (`StardewArt.kt`, `StardewArtCacheTest.kt`), ASV-348 (lane V order; `StardewRow.kt` after ASV-339 through it) |

**Backlog:** `docs/sprints/BACKLOG.md` 10.1.1, 10.2.3 (deleted from the backlog by the sprint-5 plan).
**Parity row:** — (shared art; D3 look)
**iOS reference (at `034ccf35`):** `Packages/CoreUI/Sources/CoreUI/Components/StardewRow.swift:1035-1037` (a row tag's **text** has `.foregroundStyle(StardewPalette.textColor)`, set on the `Text` only) and `:1182-1188` (its icon, `artImage`, sets no style, so a template icon draws in SwiftUI's default `.primary`: **black in Light, white in Dark**: the black Gift icon of #145); `Packages/CoreUI/Sources/CoreUI/Foundation/StardewColorRoles.swift:63` and `SceneDelegate.swift:32` (`tint` is white in both appearances and is the window tint, so UIKit template images such as the wood strip's `calandar_icon` and `Map_Icon`, `TabBarAppearance.swift:166`, draw white).

## Scope

- 10.1.1: the row-tag path only. `ui/design/StardewRow.kt` (the tag's icon, `:410-430`) passes `StardewArtImage` an explicit colour for a template image: black in Light, white in Dark (the scheme's primary label colour, iOS `.primary`), chosen locally in that path (no `StardewColors` role added or changed). Everywhere else a template image keeps the default `StardewColors.tint` (white): the wood tab strip (`ui/design/StardewWoodTabStrip.kt:54, 58`) and the bar are unchanged. On Android `Gift_Icon` is drawn only by the Friendship list's row tags (`ui/villagers/FriendshipScreen.kt:200`, through `StardewRow.kt:430`), so the goldens that change are `friendship*`.
- 10.2.3: the job body releases the pending count in its own `finally` (today `isIdle` is briefly false after a load); pass `applicationContext` to the job (`StardewArt.kt:177`); strengthen `StardewArtCacheTest`'s decode-sharing test (the flaky lines 119/125 and `StardewComponentsTest.kt:295`).

## Out of scope

- The check-and-insert race (ASV-342). Any `StardewColors` role change. Row tag text (stays white, as iOS's `textColor`).

## Acceptance criteria

- [ ] `StardewRowTagIconTest`: `Gift_Icon` in a row tag draws black in Light and white in Dark (sample the drawn pixels or the `ColorFilter`); it fails on the old code in Light; the same image with no caller colour (e.g. in the tab strip) draws white in both; a non-template image in a tag is not tinted.
- [ ] `StardewArtCacheTest`: `isIdle` is true right after `load` returns (fails on the old code); the job's context is the application's.
- [ ] Re-recorded goldens: the `friendship*` light goldens with a gift tag (listed); every `shell_*` golden and the tab-strip goldens unchanged.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| The colour is chosen in the row-tag path, black in Light and white in Dark. | iOS draws the tag icon with SwiftUI's default `.primary`, not the tint and not the tag text's colour (plan review of #154, rounds 1 and 2). |

## Close-out

(Implementer fills.) Files: `…/ui/design/StardewRow.kt` (tag icon path), `…/ui/design/StardewArt.kt`, tests, `friendship*` goldens. About 200 lines.
