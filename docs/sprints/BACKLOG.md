# Parity backlog

Follow-ups found during sprint reviews and close-outs, not yet in a sprint. The orchestrator moves an item into a ticket when it plans that sprint, and deletes it here in the same PR. Sorted by priority: data bugs first.

Sources: sprint 1 close-out (PR reviews #36–#45 and the sprint 1 exit demo); sprint 2 close-out (the sprint 2 exit demo and the orchestrator's follow-up ledger). Section 8 is the orchestrator's selection from the non-blocking notes of PR reviews #48–#93, not every note: a note left out was judged already fixed, cosmetic or covered by another row.

**Sprint 2 close (2026-11-30).** Done and removed: section 1 (data bugs 1.1–1.5: ASV-101 to 104, 106, 107), 2.9 (backdrop: ASV-128, 108), most of 2.10 (the plain button, switch, slider and centred row in ASV-127; tiles, the hearts and tags rows, the filter sheet and list display persistence in S3 ASV-165, 166, 177; the rest stays as a narrower 2.10), 4.1 (Robolectric download flake: ASV-109), 7.1 (reviewers no longer merge: the orchestrator merges one PR at a time, PROCESS step 6). Sprint-1 items still marked **S2** were not taken in sprint 2 and carry to the next plan (S4) unless a row says otherwise. Section 8 holds the sprint-2 follow-ups; **(S1)** marks one sprint 1's backlog already had, with its number.

## 2. Components and art

| # | Follow-up | Sprint | Why |
|---|---|---|---|
| 2.1 | `StardewPill` icon draws 0 px wide: take its width from the image's aspect ratio, and add an icon-pill golden. | S2 (before the S4 Fishing port) | Fishing uses icon pills; today the icon is invisible and no golden catches it. |
| 2.2 | Art cache: art draws one frame late on first composition. | S2 | Visible pop-in on every first screen. |
| 2.4 | Art cache: `clear()` is not wired to `onTrimMemory` (the backdrop cache is, since ASV-108; the art cache is not). | S2 | The cache never shrinks under memory pressure. |
| 2.5 | Sprite export: carry the iOS "template" rendering flag (11 imagesets; an allow-list stands in meanwhile). | S2 | The allow-list drifts silently when iOS adds a template image. |
| 2.6 | Sprite export: exclude the ad and marketing imagesets. | S2 | Dead weight in the APK; Android never shows them. |
| 2.7 | Repoint the 22 old drawables named directly in layouts (`item_gold`, `season_*`, `splash_bg` …) to `sv_*`. | S9 (cut-over) | Last old-art references; lets the old files be deleted. |
| 2.8 | Refresh the stale lint-baseline entries (about 1,516) for deleted drawables. | S2 | Stale entries hide nothing today but bloat the baseline and mask real drift. |
| 2.10 | ASV-009 gaps still open: the toggle row `StardewToggleRow` (`docs/design-system/ANDROID.md:167`, "Later"), and the `stats`, `leading`, `centeredLines` and `value` row variants of `StardewRow` (`ANDROID.md:162`). | S4 (as screens need them) | Each lands with the first screen that uses it. |
| 2.11 | Component strings into resources. | S9 | Needed for translation (D9). |
| 2.12 | (pre-existing) Old screens drawn under the action bar on API 35 (`targetSdkVersion 35` edge-to-edge, `6379f4e`): the Checklists header (farm name, arrows and section tabs) responds only below the bar, and on Edit Farms the **first farm row is hidden and cannot be tapped** to rename or delete (sprint 2 exit demo). | S4 (old-screen fix ticket; D11) | Likely live in 6.1.2 too; a player on API 35 cannot edit or delete their first farm. |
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
| 4.2 | Release build: turn on R8 minify (the release APK is 56 MB unminified; the debug APK is 81 MB at sprint-2 close). | S2 | Size grew with Compose; own D11 risk, so its own ticket. |
| 4.3 | Move the old dependencies to `libs.versions.toml` (33 `UseTomlInstead` warnings). | S2 | One place for versions. |
| 4.4 | Compose BOM 2026.11.01 with compileSdk 37.1. | S2 | Stay current; needs the compileSdk bump together. |
| 4.5 | Toolchain extras: a foojay resolver, the `.idea` Gradle JVM, a daemon JVM pin, the setup-gradle cache provider. | S2 | Reproducible local and CI builds (A5). |
| 4.6 | Play policy: run lint with the `PlaySdkIndex*` checks on at each sprint close, as a non-blocking report. | Every sprint close | Catches SDK policy flags before a release. |

## 5. Feature-area notes

| # | Follow-up | Sprint | Why |
|---|---|---|---|
| 5.1 | ASV-007: in debug builds the new shell is listed first in the launcher. | S2 | Easy to open the wrong app while testing. |
| 5.2 | ASV-007: status-bar icons are dark on the shell's dark background (still seen in the sprint 2 exit demo). | S2 | Clock and battery unreadable in the shell. |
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
| 6.1 | "v1.3.4" should read 6.1.2 (the ASV-006 ticket; the sprint-1 demo README already says 6.1.2). | S2 | Wrong version name in the ticket. |
| 6.2 | Note `farmUUID`'s omission in a code comment. | S2 | Next reader would add it back without the reason. |
| 6.3 | Document the improved comma-id behaviour. | S2 | The migration now handles fragmented comma ids; the docs still describe the old behaviour. |

## 8. Sprint 2 follow-ups

From the sprint-2 PR reviews (PR number in brackets) and the exit demo. Already fixed by later sprint-2 merges, so not listed: Next day double-tap (ASV-134/136 `isAdvancing`), co-op roster never reset, the S3 friendship test calling `registerAll`, `NonCancellable` Next day, Today's `inSeasonLoaded` and unique load-failed tags, the data source read inside `loadDay`, `TodayNavigatorHolder` cleared on dispose, the item status re-read on a farm switch, `CalendarEngine` clamping `after`, `SearchEngine` copying its entities, museum kinds in search, the keystroke-to-rows timing test, `replay_pid*.log` / `hs_err_pid*.log` in `.gitignore`, the ASV-107 probes and threading, the MATRIX Sprites note, the wiki-sprite question (DECISIONS A6), "never switch the main checkout" in the implementer prompt (now in `impl-template.md`), the Today bundle cap (DECISIONS A10), and the `StardewList` field changing call site when Clear comes and goes (#85: `GlobalSearchField` always passes `trailing`).

### 8.1 Old screens and farm data

| # | Follow-up | Sprint | Why |
|---|---|---|---|
| 8.1.1 | `FarmRepository` KDoc nits: `addFarm`/`deleteFarm` also write the row; `updateContext` saves type and context, not the name; stale comments near the old lines 34-35 and 361-363 (#48, #68). | S4 | A wrong comment on the old-screen cache invites a regression of ASV-101/104. |
| 8.1.2 | Test that a tick lands in the cache slot of the farm with that id, not the list position (#68). | S4 | Pins the ASV-102/106 fix with a direct test. |
| 8.1.3 | Community Center slots: a remixed room-order test and a real atomicity test for the toggle; the ASV-123 ticket's Scope text still names `FarmStore.kt` (#62). | S4 (Community Center port) | The S4 CC screen relies on both. |

### 8.2 Today

| # | Follow-up | Sprint | Why |
|---|---|---|---|
| 8.2.1 | `DayAdvanceTest`: a text-row case, and a registration leak between tests (#53). | S4 | Daily reset clears progress; its tests must not depend on order. |
| 8.2.2 | Tests: cards keyed by farm, in-season generation, `TodayScreen(viewModel)` wiring, name-to-face resolution for every villager, tapping a section row through the real view model, the farm-flow `inSeasonLoaded` catch (#75, #82, #88). | S4 | The screen is merged on screenshots and unit tests of parts; the wiring has no test. |
| 8.2.3 | Data source degradation: a failed hearts or `eventSeen` read should fall back to null/false rather than drop the schedule resolver; an item-graph failure should blank only the Queen of Sauce recipe name; an unreadable recipe shows a "Rerun" row (#83, #91). | S4 | One bad table today blanks more of Today than it needs to. |
| 8.2.4 | "Load failed" texts and the remaining Today strings into resources (#75). | S9 **(S1 2.11)** | Translation (D9). |
| 8.2.5 | Content-pack birthdays in the calendar (#71). | S6 | Packs ship in S6. |
| 8.2.6 | Calendar drop-rule tests (#71). | S4 | Pins the ported iOS rules. |
| 8.2.7 | Exit demo: "Jack Be Nimble, Jack Be Thick" has no sprite on Today; "Prismatic Shard" is tagged "in season". Compare both with iOS. | S4 | Either a missing sprite mapping or a parity difference; not checked against iOS yet. |
| 8.2.8 | Backdrop prewarm size should be the area above the tab strip (#91). | S4 | The first Today backdrop is made at the wrong size and re-made. |
| 8.2.9 | `TodayViewModel` failure-flag edge cases: a farm flow that fails while an in-season load runs loses `inSeasonFailed` (the job writes `false`); after the flow fails, `reload()` clears both flags though the farm is stale; one throwing forage read also zeroes the crop and fish counts (#75). | S4 | Today can show stale or zero counts with no failure message. S4 adds special orders on Today (ASV-251) and crops ready (`harvests`) joins in S6, both on the same load path. |

### 8.3 Item detail and "Report incorrect info"

| # | Follow-up | Sprint | Why |
|---|---|---|---|
| 8.3.1 | The feedback intent passes the address twice (in the `mailto:` URI and `EXTRA_EMAIL`), still true at `5554c0a` (#57). | S7 (More: feedback) | Some mail apps show the recipient twice. |
| 8.3.2 | "Email Not Available" dialog: button alignment and bold weight vs iOS (#57). | S7 | Visual parity. |
| 8.3.3 | Feedback and item strings into one strings file (#57). | S9 **(S1 2.11)** | Translation (D9). |
| 8.3.4 | `TablePrice` museum fallback is untested; the recipe rows filter (cooking + full stats) differs from iOS (#61). | S4 | Prices and recipe rows on the item page can drift silently. |
| 8.3.5 | The item screen is blank until the first status emission (#81). | S4 | A visible empty frame on every item open. |
| 8.3.6 | A check-off hook for S8 on the `ItemStatus.toggle` path; fix the ASV-133 ticket's reason text (`itemId` null) (#81). | S8 (hook), S4 (text) | The review prompt and widgets count check-offs. |
| 8.3.7 | Item screenshot test: document the crop; Krobus and Dwarf portraits draw blank under a 14k px shot, caught only on CI (use a shorter shot) (#87). | S4 | A flaky or misleading golden. |
| 8.3.8 | `ItemGraph` trusts callers to pass standard bundles only; the S6 merged content-pack graph must re-apply `STANDARD_BUNDLE_VARIANT` (#56). | S6 | S6 builds the merged pack graph; without the filter, remixed bundles would leak into "Needed for". |

### 8.4 Search

| # | Follow-up | Sprint | Why |
|---|---|---|---|
| 8.4.1 | Remove or rewire the old `SearchViewModel(guideData)` constructor (core provider only) (#93). | S4 | A second entry point that indexes only 5 of 17 providers. |
| 8.4.3 | Order tests for the world providers and the heart-event/quest order (Jodi 30, 31, 32, 33, 34, 29; Pam 63, 60 … 66); drop-rule tests (#84, #86). | S4 | Result order is part of parity and is unpinned. |
| 8.4.4 | `QuestsSearchProvider.boardKeyword` throws on an unknown board (#86). | S4 | A new board in the tables would crash search. |
| 8.4.5 | Rename the public `…SearchRow` classes internal (#84). | S5 | Keeps the search API small before S5/S6 add providers. |
| 8.4.6 | Search subtitles (kinds, "Birthday …") into resources (#67, #84). | S9 **(S1 2.11)** | Translation (D9). |
| 8.4.7 | `SearchViewModel`: log after the engine stores, inside `runCatching`; a prepare/update version race (#67). | S4 | A failing logger or a late prepare can show stale results. |
| 8.4.8 | `SearchText`: the offset-distance helper duplicates the main edit-distance loop; record the fold edge cases (ẞ, dotless ı, iota subscript) (#58, #63). | S5 | Two loops to keep in step; edge cases unrecorded. |
| 8.4.9 | No test covers system back while search is open (`StardewShell.kt` `BackHandler(enabled = active)`); NavHost registers its own handler, so the hub's wins only by registration order. Add an Explore test step: tap the field, press back, check the hub rows show, Cancel is gone and Explore is still selected (#93). | S4 | A NavHost or registration-order change could make back leave the tab instead of closing search, unnoticed. |

### 8.5 Backdrop and design system

| # | Follow-up | Sprint | Why |
|---|---|---|---|
| 8.5.1 | Backdrop: do not clear the cache at `TRIM_MEMORY_UI_HIDDEN` (it evicts at every level); guard the coroutine inside `prewarm` (the caller's `runCatching` covers only the synchronous part); the 3 coroutine probe tests; KDoc on the settle-delay idling for screenshot tests (#73). | S4 | A throw in the launched prewarm would crash the app; evicting on background makes every return re-blur. |
| 8.5.2 | `NoRippleSourceTest` regex misses the `clickable { }` trailing-lambda form and `triStateToggleable` (#85). | S4 | A ripple could slip back in unnoticed. |

### 8.6 Art and sprites (ASV-105)

| # | Follow-up | Sprint | Why |
|---|---|---|---|
| 8.6.1 | The dark crop-card carrot icon has poor contrast (#55). | S4 | Hard to see on the crop card. |
| 8.6.2 | `WIKI_SPRITE_REPLACEMENTS` takes precedence over the iOS export, so a sprite iOS adds later stays hidden (#55). | S9 (D1 catch-up pass) | The catch-up pass against later iOS would miss new sprites. |
| 8.6.3 | Unmilled Rice shows the milled-rice sprite (#55). | S4 | Wrong picture on an old screen. |

### 8.7 Docs and process

| # | Follow-up | Sprint | Why |
|---|---|---|---|
| 8.7.1 | `docs/CONTENT_AUDIT.md` line 59 still says the wiki sprites stay where iOS has none; ASV-105 replaced them (the next section says so) (#55). | S4 | Contradicts DECISIONS A6. |
| 8.7.3 | ASV-142 PR body and ticket text went stale during review (#85). | S4 | Docs that disagree with the merged code mislead the next ticket. |
| 8.7.4 | The Robolectric offline comments at `app/build.gradle:94` and `gradle/libs.versions.toml:17` quote the missing-jar failure as "unable to find"; the real text is `Path is not a file: …/android-all-instrumented-<version>.jar` (stdout `Unable to locate dependency`) (#77). | S4 (next build-file edit) | Anyone grepping a CI log for the quoted text will not find it. |

## 9. Sprint 3 follow-ups

From the sprint-3 PR reviews (#59 to #150; PR number in brackets), the tickets' Follow-ups sections and the sprint-3 exit demo. Sprint 4 is closing at the same time, so near-term rows go to **S5**. Sprint 3 closed and removed: 2.3 (ASV-179, #131: `inFlight.remove` in a `finally`) and 8.4.2 (ASV-173, #134: heart-event results open `event/{id}`). 2.10 keeps no Sprint 3 part: Sprint 3 shipped none of its row variants (Birthdays draws a local `BirthdayRow`, row 9.5.3). Already fixed by later sprint-3 merges, so not listed: the `StardewShell.kt` KDoc on which duplicate route wins (DECISIONS A11), the "Gave as gift today" write a quick Back could cancel (ASV-170 `launchEdit`), the `VillagerDetailScreenTest` Kent flake (ASV-178), the art cache's stuck pending count (ASV-179). "Show on map" on the villager detail is 5.11 (S7), and now sits in the MATRIX "Map + pins" row.

### 9.1 Player-visible

| # | Follow-up | Sprint | Why |
|---|---|---|---|
| 9.1.1 | The template gift icon is tinted white in light mode; iOS draws it black. The tint rule is shared: `ui/design/StardewArt.kt` (template images, lines 72-91) (#145). | S5 (`ui/design` fix ticket) | D3: the icon is near-invisible on light cards and differs from iOS on every screen that draws a template image. |
| 9.1.2 | "Report incorrect info" is missing on the non-item screens iOS has it on (Schedule, villager detail, heart event and the other Sprint 3 pages); today only the item detail has it (#138). | S5 | Parity gap with no owner: S2 ASV-130/131 ported it for items only. |
| 9.1.3 | Scroll position resets after Back on the new lists (Villagers grid, Gifts, and the other Sprint 3 lists: the rows start empty and the list rebuilds) (#90, #150). | S5 | Every return from a detail page loses the player's place; iOS keeps it. |
| 9.1.4 | Schedule's filters (season, weekday, weather) are lost on a tab switch or rotation: `remember`, not `rememberSaveable`; iOS keeps them (#138). | S5 | The player re-picks the filters after every tab switch. |
| 9.1.5 | The villager detail header has no "Can be married" heart after the name (`StardewDetailHeader` needs a `badge`; `ANDROID.md` lists it as later) (ASV-169). | S5 | Visible parity gap on every marriage candidate. |
| 9.1.6 | The bar's farm line appears one frame late on the new screens (also on Today) (#90). | S5 | A visible flicker on every screen open. |
| 9.1.7 | A fresh install has no `Farm` row until the old app's Checklists tab opens; meanwhile the new shell shows "Unnamed Farm", Spring 1, and the farm's writes are off with no message (seen: "Gave as gift today" disabled, nothing stored) (sprint-3 exit demo). | S6 (Farms list), at the latest the S9 cut-over | Once the new shell is the default, a new player could not record anything until a farm exists. |

### 9.2 Code and performance

| # | Follow-up | Sprint | Why |
|---|---|---|---|
| 9.2.1 | `GiftsModel.load` (`villagers/GiftModels.kt`) maps about 16k gift rows on its caller's dispatcher, and `VillagerDetailScreen` calls it from `produceState` on the main thread, on every visit; move the `withContext` into `GiftsModel.load` and keep the model across visits (#92, #150). | S5 | Main-thread work on every villager open; a jank risk on slower phones. |
| 9.2.2 | One shared item-sprite helper for Cooking, Community Center and Gifts; `GiftsListContent`'s default sprite is blank for some ids (#150). | S5 | Three copies of the id-to-sprite rule drift apart; a blank sprite is visible. |
| 9.2.3 | `StardewArt.kt`: the job body should release the pending count in its own `finally` (today `isIdle` is briefly false after a load); pass `applicationContext` to the job (line 177); strengthen `StardewArtCacheTest`'s decode-sharing test (#131). | S5 | Rare flakes in `StardewArtCacheTest` (lines 119, 125) and `StardewComponentsTest` (line 295); the job can hold an Activity context. |
| 9.2.4 | `ListDisplayOptionsMenu.refresh()`, or let `StardewFilterSheet` / `StardewSortAndFilterButton` redraw on the feature's own state, so Schedule can drop its `scheduleFilters` mirror (`ScheduleScreen.FILTERS_EXTRA`) (#138, ASV-174). | S5 (with 9.1.4) | A workaround state that can disagree with the sheet. |
| 9.2.5 | `HeartEventsModel.forFarm` opens about 70 Room observers (one per villager); fold them, and the friendship models' per-villager flows, into one read per screen; `HeartEventProgress`'s `Mutex` could use `FarmStore.toggleCompleted` (#70, #79). | S5 | Observer count grows with villagers; one read is cheaper and atomic. |
| 9.2.6 | A composite "villager, no gifts" form in `StardewTileGrid` (`StardewTileForm`), then move the Villagers grid onto `stardewTileItems`; `ANDROID.md:128` says villager tiles are always framed, which is wrong for the composite (ASV-168). | S5 | The grid keeps its own tile code beside the shared component. |
| 9.2.7 | Dead code: `ShellStrings.SCHEDULE` (only a test still reads it), `VillagerRelationshipModel.onChange` (unused); `StardewButton(icon = …)` so the Schedule button stops drawing its own look (#138, ASV-169, ASV-170). | S5 | Noise for the next reader. |

### 9.3 Tests

| # | Follow-up | Sprint | Why |
|---|---|---|---|
| 9.3.1 | `VillagerDetailScreenshotTest` (line 204) measures the gift tiles by name; it should use the `spriteKey` (#150). | S5 | A rename breaks the golden for the wrong reason. |
| 9.3.2 | `HeartEventScreenTest`'s two-taps test: its "lands on the opener" half cannot fail, because the opener is the NavHost start; put a root screen under the opener (#134). | S5 | Half of the test proves nothing. |
| 9.3.3 | `VillagerDetailNavTest` and `VillagerDetailScreenshotTest` close their database right after disposing, without the `RoomTestDb` rule (ASV-263/266) (ASV-178). | S5 | The same teardown race ASV-178 fixed in the detail test. |
| 9.3.4 | Small test gaps: the "disabled on every tile" test checks Loves only (#92); `FriendshipEditorScreenTest`'s partner case is not on screen (#145); no test runs "Next day" while the Friendship list is open (ASV-176); `VillagersNavGraphTest`'s heading check should `waitUntil` (#90). | S5 | Each lets a regression through. |

### 9.4 Docs

| # | Follow-up | Sprint | Why |
|---|---|---|---|
| 9.4.1 | `docs/design-system/ANDROID.md`'s screenshot-test list does not name the Sprint 3 goldens (`villagers_grid*`, villager detail and relationship card, `gifts_list_*`, `birthdays_*`, `heart_event*`, `schedule_*`, `friendship*`) (ASV-168, 170 to 174, 176). | S5 (docs ticket) | The list is how a reader finds which golden covers a screen. |

### 9.5 Later sprints

| # | Follow-up | Sprint | Why |
|---|---|---|---|
| 9.5.1 | "Gave as gift today" should fire the ads' `onCheckOff` quiet period first (ASV-169). | S8 (ads, with 5.9) | D8: no interstitial within 120 s of a check-off. |
| 9.5.2 | Accessibility and layout at large text: Schedule and Events buttons stack at AX sizes; the Birthdays plank arrows go one per line; TalkBack focus returns to the tapped arrow; Mark Seen exposes its toggle state; the villager detail pills wrap ("Hates" alone) (ASV-169, 172, 173, #92). | S9 | Alpha fence: layout and accessibility polish is later work. |
| 9.5.3 | Move `BirthdayRow` into `StardewRow` as the `.leading` variant (2.10) (ASV-172). | S9, or the first S5 screen that needs `.leading` | One row component, as iOS. |
| 9.5.4 | Assistant-bubble clearance under the last row of Gifts and Friendship (ASV-171, 176); iPad-width adaptive card columns on Schedule (ASV-174). | S9 (assistant, tablet) | Lands with the features they make room for. |
