# ASV-343: Draw a row tag's template icon black in Light and white in Dark, as iOS does, and tidy the art cache's job

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | ASV-342 (`StardewArt.kt`, `StardewArtCacheTest.kt`), ASV-348 (lane V order; `StardewRow.kt` after ASV-339 through it) |

**Backlog:** `docs/sprints/BACKLOG.md` 10.1.1, 10.2.3 (deleted from the backlog by the sprint-5 plan).
**Parity row:** — (shared art; D3 look)
**iOS reference (at `034ccf35`):** `Packages/CoreUI/Sources/CoreUI/Components/StardewRow.swift:1035-1037` (a row tag's **text** has `.foregroundStyle(StardewPalette.textColor)`, set on the `Text` only) and `:1182-1188` (its icon, `artImage`, sets no style, so a template icon draws in SwiftUI's default `.primary`: **black in Light, white in Dark**: the black Gift icon of #145); `Packages/CoreUI/Sources/CoreUI/Foundation/StardewColorRoles.swift:63` and `SceneDelegate.swift:32` (`tint` is white in both appearances and is the window tint, so UIKit template images such as the wood strip's `calandar_icon` and `Map_Icon`, `TabBarAppearance.swift:166`, draw white).

## Scope

- 10.1.1: the row-tag path only. `ui/design/StardewRow.kt` (the tag's icon, `:410-430`) passes `StardewArtImage` an explicit colour for a template image: black in Light, white in Dark (the scheme's primary label colour, iOS `.primary`), chosen locally in that path (no `StardewColors` role added or changed). Everywhere else a template image keeps the default `StardewColors.tint` (white): the wood tab strip (`ui/design/StardewWoodTabStrip.kt:54, 58`) and the bar are unchanged. On Android `Gift_Icon` is drawn only by the Friendship list's row tags (`ui/villagers/FriendshipScreen.kt:200`, through `StardewRow.kt:430`), so the goldens that change are `friendship*`.
- 10.2.3: the job body releases the pending count in its own `finally` (today `isIdle` is briefly false after a load); pass `applicationContext` to the job (`StardewArt.kt:177`); strengthen `StardewArtCacheTest`'s decode-sharing test (the flaky lines 119/125 and `StardewComponentsTest.kt:295`).

## Out of scope

- The check-and-insert race (ASV-342). Any `StardewColors` role change. Row tag text (stays white, as iOS's `textColor`).

## Acceptance criteria

- [x] `StardewRowTagIconTest`: `Gift_Icon` in a row tag draws black in Light and white in Dark (sample the drawn pixels or the `ColorFilter`); it fails on the old code in Light; the same image with no caller colour (e.g. in the tab strip) draws white in both; a non-template image in a tag is not tinted.
- [x] `StardewArtCacheTest`: `isIdle` is true right after `load` returns (fails on the old code); the job's context is the application's.
- [x] Re-recorded goldens: the `friendship*` light goldens with a gift tag (listed); every `shell_*` golden and the tab-strip goldens unchanged.
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| The colour is chosen in the row-tag path, black in Light and white in Dark. | iOS draws the tag icon with SwiftUI's default `.primary`, not the tint and not the tag text's colour (plan review of #154, rounds 1 and 2). |
| `StardewArtImage` gains `templateColor: Color = StardewTheme.colors.tint`; `TagsLine` passes `rowTagTemplateColor(isDark)` (internal, in `StardewRow.kt`). Every other caller keeps the default. | Smallest change that keeps the tab strip, bar and hub on the white tint; no `StardewColors` role added. |
| Re-recorded `row_tags_light.png` (component catalog's "Row, tags" golden) besides `friendship_light.png`. **Outside the Files line.** | The catalog row draws `Gift_Icon` in a tag, so the scoped change re-colours it; leaving it would fail `verifyRoborazziDebug`. ASV-352 does not touch it. No other golden changed (full verify run: only these two failed before recording). |
| Added a test seam `StardewArtCache.atLoadBodyEnd` (`@VisibleForTesting`), run as the job's last step after its release. | The old race (release in a completion handler, after the result is visible) is a ~100 ns window: 4 × 20 000 loads, with and without CPU load, never hit it on the Mac, so a timing test cannot fail on the old code. The seam checks `isIdle` where the result is about to be published; with the release moved back to the completion handler (old shape) the test fails (`[false, false]`). |
| The job-context test wraps the caller's context and asserts the job never touches it (no `getApplicationContext` off the caller's thread, no `getResources`), and that the decode used the application's resources. | Fails on the old code (`applicationContext on DefaultDispatcher-worker-1`). |
| Decode-sharing test strengthened: the decode is held until all three loads have reached `betweenCheckAndInsert` (each missed the cache), then each load must return the same bitmap instance, with one decode. | Before, the second and third loads could start after the decode finished and pass by hitting the cache. |
| Carry-over (ASV-342 review): the `betweenCheckAndInsert` KDoc now says the re-check must stay inside the `computeIfAbsent` mapping and nothing may run between the seam and the lookup. | Binding carry-over. |
| Carry-over (ASV-342 review): line references re-located by content (`StardewArt.kt:177` → the `load` call, then `:183`; `StardewArtCacheTest` 119/125 → the `isIdle` asserts at 120/126 of the exception test). | Binding carry-over; those asserts and `StardewComponentsTest.kt:295` are fixed by the release-in-body change and left as they were. |

## Close-out

Files: `ui/design/StardewRow.kt` (`rowTagTemplateColor`, `TagsLine`), `ui/design/StardewArt.kt` (`templateColor`, `load` passes the application context, `counted` releases in the body's `finally`, `atLoadBodyEnd` seam, carry-over KDoc), `test/…/ui/design/StardewRowTagIconTest.kt` (new, 7 tests), `test/…/ui/design/StardewArtCacheTest.kt` (2 new tests, sharing test strengthened), goldens `friendship_light.png` and `row_tags_light.png` (recorded above).

Evidence:
- `StardewRowTagIconTest`: gift in a row tag is ≥ 20 pure-black pixels and 0 white in Light, the reverse in Dark; with no caller colour it is white in both; `Friendship_Icon` in a tag keeps its colours. On the old row path the Light test fails ("0 black, 108 white").
- `StardewArtCacheTest`: `isIdleIsTrueRightAfterALoadReturns` fails on the old release shape (`[false, false]`); `theLoadsJobUsesTheApplicationContext` fails on the old `load`.
- Goldens: full `verifyRoborazziDebug` before recording failed only `FriendshipGoldenScreenTest.list_light` and `ComponentScreenshotTest.rowTags_light`; `friendship_dark`, the editor goldens, every `shell_*` and tab-strip golden are unchanged.
