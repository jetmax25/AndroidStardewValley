# Parity backlog

Follow-ups found during sprint reviews and close-outs, not yet in a sprint. The orchestrator moves an item into a ticket when it plans that sprint, and deletes it here in the same PR. Sorted by priority: data bugs first.

Source: sprint 1 close-out (PR reviews #36–#45 and the sprint 1 exit demo).

## 1. Data bugs (S2, priority)

From the ASV-006 review (1.5 from the ASV-006 Close-out). Tickets: ASV-101 to ASV-104 in sprint 2. Each can lose or misfile a player's progress or farm settings.

| # | Follow-up | Sprint | Why |
|---|---|---|---|
| 1.1 | Old-screen checklist ticks re-save the cached farm name and type. | S2 (before S6) | Would undo a farm-type edit made in the new UI; must be fixed before S6 farm settings ship. |
| 1.2 | (pre-existing) Deleting a farm saves the deleted farm's id as the selected farm. | S2 | `SELECTED_FARM_ID` then points at no farm; both UIs open on a missing farm. |
| 1.3 | (pre-existing) A farm added on the edit-farms screen is listed with id 0. | S2 | Its ticks are saved under farm 0 and are lost on restart (D10). |
| 1.4 | (pre-existing) A fresh install lists "Unnamed" twice. | S2 | Two default farms where there should be one; the farm list looks broken on first launch. |
| 1.5 | Old screens see `FarmStore` writes only after a restart. | S2 | Ticks made in the new shell look missing in the old screens until the app restarts. |

## 2. Components and art

| # | Follow-up | Sprint | Why |
|---|---|---|---|
| 2.1 | `StardewPill` icon draws 0 px wide: take its width from the image's aspect ratio, and add an icon-pill golden. | S2 (before the S4 Fishing port) | Fishing uses icon pills; today the icon is invisible and no golden catches it. |
| 2.2 | Art cache: art draws one frame late on first composition. | S2 | Visible pop-in on every first screen. |
| 2.3 | Art cache: `inFlight.remove` is not in a `finally`. | S2 | A failed decode leaves the key stuck in flight, so that sprite never loads. |
| 2.4 | Art cache: `clear()` is not wired to `onTrimMemory`. | S2 | The cache never shrinks under memory pressure. |
| 2.5 | Sprite export: carry the iOS "template" rendering flag (11 imagesets; an allow-list stands in meanwhile). | S2 | The allow-list drifts silently when iOS adds a template image. |
| 2.6 | Sprite export: exclude the ad and marketing imagesets. | S2 | Dead weight in the APK; Android never shows them. |
| 2.7 | Repoint the 22 old drawables named directly in layouts (`item_gold`, `season_*`, `splash_bg` …) to `sv_*`. | S9 (cut-over) | Last old-art references; lets the old files be deleted. |
| 2.8 | Refresh the stale lint-baseline entries (about 1,516) for deleted drawables. | S2 | Stale entries hide nothing today but bloat the baseline and mask real drift. |
| 2.9 | ASV-009 gap: a backdrop component (`splash_bg` with blur). | S2 | Today and the hubs use the iOS backdrop. |
| 2.10 | ASV-009 gaps: the remaining row variants, toggle row and plain button (tiles, the hearts and tags row variants, the filter sheet and list display persistence moved to S3 ASV-165, 166, 177). | S2–S4 (as screens need them) | Each lands with the first screen that uses it. |
| 2.11 | Component strings into resources. | S9 | Needed for translation (D9). |
| 2.12 | Old Checklists header (farm name and section tabs) drawn under the action bar on API 35. | S2/S9 | Likely live in 6.1.2 too; seen in the sprint-1 exit demo. |
| 2.13 | Recover the Upheaval font's original licence text (DECISIONS A7). | S9 | Provenance is recorded but the licence text is missing. |

## 3. Design system notes (ASV-003)

| # | Follow-up | Sprint | Why |
|---|---|---|---|
| 3.1 | A transparent `surfaceTint` still darkens raised `Surface`s. | S2 | Raised cards render darker than iOS. |
| 3.2 | The Material icons library is unused (280 classes). | S2 | Drop it or use it; it adds classes for nothing. |
| 3.3 | Correct the note on non-linear font scaling. | S2 | The KDoc misstates how Android scales fonts. |
| 3.4 | Test the text shadow at font scale 1.15. | S2 | Untested path in the type tokens. |
| 3.5 | Test `rememberReduceMotion`. | S2 | Untested accessibility path. |
| 3.6 | The colour-scheme test accepts transparent for every role. | S2 | A role that wrongly became transparent would pass. |
| 3.7 | An Android counterpart of iOS `StardewFont.primary`. | S2 | Screens need the same relative-size font helper as iOS. |
| 3.8 | The CJK font fallback uses the device locale, not the app locale. | S9 | Wrong glyphs when the app language differs from the device (D9). |

## 4. Build, CI and release

| # | Follow-up | Sprint | Why |
|---|---|---|---|
| 4.1 | CI: Robolectric's android-all download flakes; cache the jars or run offline. | S2 | Flaky CI slows every merge. |
| 4.2 | Release build: turn on R8 minify (the release APK is 56 MB unminified). | S2 | Size grew with Compose; own D11 risk, so its own ticket. |
| 4.3 | Move the old dependencies to `libs.versions.toml` (33 `UseTomlInstead` warnings). | S2 | One place for versions. |
| 4.4 | Compose BOM 2026.11.01 with compileSdk 37.1. | S2 | Stay current; needs the compileSdk bump together. |
| 4.5 | Toolchain extras: a foojay resolver, the `.idea` Gradle JVM, a daemon JVM pin, the setup-gradle cache provider. | S2 | Reproducible local and CI builds (A5). |
| 4.6 | Play policy: run lint with the `PlaySdkIndex*` checks on at each sprint close, as a non-blocking report. | Every sprint close | Catches SDK policy flags before a release. |

## 5. Feature-area notes

| # | Follow-up | Sprint | Why |
|---|---|---|---|
| 5.1 | ASV-007: in debug builds the new shell is listed first in the launcher. | S2 | Easy to open the wrong app while testing. |
| 5.2 | ASV-007: status-bar icons are dark on the shell's dark background. | S2 | Clock and battery unreadable in the shell. |
| 5.3 | ASV-007: collect the farm feed with lifecycle awareness. | S2 | Avoids work while the shell is in the background. |
| 5.4 | ASV-007: tighten the shell screenshot tolerance to 0.02 %. | S2 | The current tolerance can hide small regressions. |
| 5.5 | ASV-007: fix the `SpriteResolver` comment about the warm-up owner. | S2 | Comment names the wrong caller. |
| 5.6 | Content packs: hide `fixture: true` packs. | S6 | Test fixtures must never show to players. |
| 5.7 | KDoc: `StatRow` energy can be negative. | S4 (Cooking; no S3 screen reads it) | Prevents a wrong clamp when Villagers/food use it. |
| 5.8 | KDoc: `FestivalRow.endTime` wraps past midnight. | S7 | Prevents a wrong time comparison in Explore. |
| 5.9 | S8 ads: put `initializeAds()` behind UMP consent and the Pro check. | S8 | D8: consent before ads; Pro shows none. |
| 5.10 | S8 ads: remove the age-gate leftovers (`AdsService.verifyAge` / `isAgeVerified`, unused `adsService` injections, `areAdsEnabled()` always true). | S8 | Dead code left after A2. |
| 5.11 | Villager detail "Show on map (9:00 AM)": resolve the villager's place on the farm's date (S3 ASV-163 resolver) and open the map focused there; fill `VillagersDependencies.showOnMap` (S3 ASV-167). | S7 (Map) | MATRIX Villagers row; iOS `AppShellCoordinator.swift` `villagerMapFocus`, SVG-326. |

## 6. Docs (ASV-006)

| # | Follow-up | Sprint | Why |
|---|---|---|---|
| 6.1 | "v1.3.4" should read 6.1.2. | S2 | Wrong version name in the ticket. |
| 6.2 | Note `farmUUID`'s omission in a code comment. | S2 | Next reader would add it back without the reason. |
| 6.3 | Document the improved comma-id behaviour. | S2 | The migration now handles fragmented comma ids; the docs still describe the old behaviour. |

## 7. Process

| # | Follow-up | Sprint | Why |
|---|---|---|---|
| 7.1 | Two reviewers approving at about the same time can both merge (no branch protection). | S2 (process) | A stale merge can land on a moved `master`. |
| 7.2 | Pick the S9 cut-over owner for the wiki-sprite removal (DECISIONS A6). | S9 planning | The 93 sprites must leave with the old screens. |
