# Parity backlog

Follow-ups found during sprint reviews and close-outs, not yet in a sprint. The orchestrator moves an item into a ticket when it plans that sprint, and deletes it here in the same PR. Sorted by priority: data bugs first.

Sources: sprint 1 close-out (PR reviews #36–#45 and the sprint 1 exit demo); sprint 2 close-out (the sprint 2 exit demo and the orchestrator's follow-up ledger). Section 8 is the orchestrator's selection from the non-blocking notes of PR reviews #48–#93, not every note: a note left out was judged already fixed, cosmetic or covered by another row.

**Sprint 2 close (2026-11-30).** Done and removed: section 1 (data bugs 1.1–1.5: ASV-101 to 104, 106, 107), 2.9 (backdrop: ASV-128, 108), most of 2.10 (the plain button, switch, slider and centred row in ASV-127; tiles, the hearts and tags rows, the filter sheet and list display persistence in S3 ASV-165, 166, 177; the rest stays as a narrower 2.10), 4.1 (Robolectric download flake: ASV-109), 7.1 (reviewers no longer merge: the orchestrator merges one PR at a time, PROCESS step 6). Sprint-1 items still marked **S2** were not taken in sprint 2 and carry to the next plan (S4) unless a row says otherwise. Section 8 holds the sprint-2 follow-ups; **(S1)** marks one sprint 1's backlog already had, with its number.

**Sprint 4 close (2026-12-02).** Done and removed: 2.1 (the `StardewPill` icon takes its width from the art's aspect, ASV-218 `ui/design/StardewList.kt:321-328`, pinned by `fishing_sheet_light.png`). Sprint 4 took no other backlog row: every row still marked **S2** or **S4** (2.2–2.8, 2.10, **2.12**, 3.x, 4.x, 5.x, section 8's S4 rows) carries to the next plan (S5) unless its row says otherwise. 2.12 (on API 35 the first farm on the old Edit Farms is hidden and cannot be edited) was flagged in the sprint-2 close-out review for a sprint-4 old-screen ticket and was not planned; it is the most player-visible carried row. Section 9 holds the sprint-4 follow-ups.

**Sprint 5 plan (2026-12-02).** Pulled into sprint-5 tickets and removed here: 2.12 (ASV-341), 8.4.5 and 8.4.8 (ASV-340), 8.7.4 (ASV-335), 9.1.1 (ASV-330), 9.1.2 (ASV-331), 9.1.3, 9.1.4, 9.1.10, 9.1.11, 9.1.12, 9.3.2 (ASV-334), the first half of 9.1.5 (ASV-300; its S9 half stays), 9.1.6 and 10.1.7 (ASV-333), 9.1.9 and 10.1.3 (ASV-332), 9.2.1, 9.2.6, 9.2.8 (ASV-335), 9.2.2, 9.2.3, 10.3.2 and 10.3.3 (ASV-336), 9.2.4, 9.2.5, 9.2.7 (ASV-337), 9.3.1 (ASV-338), 9.3.3 to 9.3.7 and 9.3.10 (ASV-339), 10.1.1 and 10.2.3 (ASV-343, after the new art-cache race ticket ASV-342), 10.1.4 and 10.2.4 (ASV-344), 10.1.5 (ASV-345), 10.1.6 (ASV-346: the mechanism and Today; the other screens are the new 10.1.8), 10.2.1 and the heart-events half of 10.2.5 (ASV-347; the friendship half is the new 10.2.8), 10.2.2 (ASV-348), 10.2.6 (ASV-349), 10.2.7, 10.3.1, 10.3.4 and 10.4.1 (ASV-350), 10.1.2 widened to the S4 detail pages (ASV-351: the bar's Report button and the villager, schedule and event pages; iOS's gift detail has no route; ASV-352: the fish, museum, dish and bundle pages; iOS installs it on every pushed `ReportableScreen`, `AppShellCoordinator.swift:2822-2825, 2855`). Every row whose Sprint column said S5 is taken; none is deferred (10.5.3 says "S9, or the first S5 screen that needs `.leading`": no S5 screen does, so it stays for S9). Rows still marked **S2** or **S4** (carried by the sprint-4 close note, not tagged S5) were not pulled, apart from 2.12, and carry to the S6 plan.

**Sprint 5 close (2026-12-02).** All 46 sprint-5 tickets merged (#155–#203; ASV-332, the last, as #203). Every row the sprint-5 plan pulled is done. Rows still marked **S2**, **S4** or **S6** carry to the S6 plan. Section 11 holds the sprint-5 follow-ups (58 rows, each checked against `master` `4de440f9`; 35 ledger notes found already fixed are listed in one line there), including one product question awaiting The Developer's decision (11.0.1).

## 2. Components and art

| # | Follow-up | Sprint | Why |
|---|---|---|---|
| 2.2 | Art cache: art draws one frame late on first composition. | S2 | Visible pop-in on every first screen. |
| 2.4 | Art cache: `clear()` is not wired to `onTrimMemory` (the backdrop cache is, since ASV-108; the art cache is not). | S2 | The cache never shrinks under memory pressure. |
| 2.5 | Sprite export: carry the iOS "template" rendering flag (11 imagesets; an allow-list stands in meanwhile). | S2 | The allow-list drifts silently when iOS adds a template image. |
| 2.6 | Sprite export: exclude the ad and marketing imagesets. | S2 | Dead weight in the APK; Android never shows them. |
| 2.7 | Repoint the 22 old drawables named directly in layouts (`item_gold`, `season_*`, `splash_bg` …) to `sv_*`. | S9 (cut-over) | Last old-art references; lets the old files be deleted. |
| 2.8 | Refresh the stale lint-baseline entries (about 1,516) for deleted drawables. | S2 | Stale entries hide nothing today but bloat the baseline and mask real drift. |
| 2.10 | ASV-009 gaps still open: the toggle row `StardewToggleRow` (`docs/design-system/ANDROID.md:167`, "Later"), and the `stats`, `leading`, `centeredLines` and `value` row variants of `StardewRow` (`ANDROID.md:162`). | S4 (as screens need them) | Each lands with the first screen that uses it. |
| 2.11 | Component strings into resources. | S9 | Needed for translation (D9). |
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
| 8.4.6 | Search subtitles (kinds, "Birthday …") into resources (#67, #84). | S9 **(S1 2.11)** | Translation (D9). |
| 8.4.7 | `SearchViewModel`: log after the engine stores, inside `runCatching`; a prepare/update version race (#67). | S4 | A failing logger or a late prepare can show stale results. |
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

## 9. Sprint 4 follow-ups

From the sprint-4 PR reviews #98–#151 (PR number in brackets), the orchestrator's follow-up ledger and the exit demo. Each row was checked against `master` at `af8ecf8` (file:line as found there). Suggested sprint: **S5** is the next Checklists sprint (it reuses the same nav graph, tracker list and filter sheet); sprint-3 rows wait for that sprint's own close.

Already fixed by later sprint-4 merges, so not listed: the `StardewPill` icon width (2.1, ASV-218); `TrackerWayOut.apply` renamed (ASV-242); the lock on `CraftingProgress.toggleMaterial`; the fish-pond concurrent-step, farm-switch and scope-KDoc follow-ups (ASV-261); Community Center quality rows sorting by base item and one shared base-name rule (ASV-264); the bundle screen's Details button inside the row and the remixed-farm search result (ASV-265); `CommunityCenterScreenTest` and the other non-villager screen tests on `RoomTestDb` (ASV-266); the Joja header flash while the farm loads (`CommunityCenterScreen.kt:113-118` draws the bar alone); `rememberBooksSource` reading the entry on every recomposition (#142 fix); one `QuestsSource` per quests screen group and the remembered holder (ASV-252/253); `launchEdit` moved to `ui/design/StardewEdits.kt` with every importer (ASV-216); the Crafting list's `tab` parameter (ASV-247); the `MuseumModel` Kind doc; the unused `CookingModel.search`; the ASV-209 golden bullet in `ANDROID.md`, `@GraphicsMode(NATIVE)` on `StardewMenuButtonTest` and the menu button's minimum-width modifier; the saved list ids in `ListDisplayOptions.kt` (all but one, 9.3.10).

### 9.1 Routing and screens

| # | Follow-up | Sprint | Why |
|---|---|---|---|
| 9.1.5 | The domain-button match in item detail compares English names (#100). (Its first half, the dead `BUNDLE` / `MUSEUM` branches of `SearchRouting.comingSoonFeature`, is ASV-300.) | S9 (D9) | The name match breaks under translation. |
| 9.1.7 | Parity note, not a defect: Raccoon Requests before The Giant Stump shows the stump note and "Nothing matches these filters — clear filters?" (exit demo, `raccoon-1-stump-note.png`). This matches iOS: "Relevant now" is on by default (`TrackerListState.swift:53-54`), every request has `relevantNow == false` until the stump is done (`ExtrasRows.swift:172-175`), and iOS `emptyState` then returns `.noMatches` (`TrackerListState.swift:116-125`); `RaccoonScreenshotTest.kt:34` says so. Do not change it in a parity ticket (D1). | — (product question only, if ever) | Recorded so a later ticket does not "fix" iOS behaviour. |
| 9.1.8 | iOS data gap: Chest `(BC)130`, Anvil, Wood Sign `(BC)37`, Text Sign and Blue Grass Starter draw no sprite on the Crafting list (exit demo, `crafting-1-list.png`, `crafting-3-beehouse-ticked.png`), and the Price Catalogue item page is blank for the same reason. All have `spriteKey: null` in `Items.json` (iOS data, A1); iOS `ItemSpriteLookup.sprite(id:name:)` (`AppShellDependencies.swift:51-57`) returns nil for them and `CraftingFeature.swift:25` draws a blank frame, so Android matches iOS. | S9 (D1 catch-up with iOS data) | Missing art comes from the shared data, not from Android code. Related to 8.6. |

### 9.3 Code tidy and docs (cosmetic)

| # | Follow-up | Sprint | Why |
|---|---|---|---|
| 9.3.8 | `QuestsStrings.daysLeft(1)` reads "1 days left" (`QuestsStrings.kt:20`); the quests strings and the other new screen strings are English constants (#102, #112). | S9 **(2.11)** | Plurals and translation (D9). |
| 9.3.9 | `ProgressSearchRows` filters fewer rows than the screens' loaders; the host player id is stored as `""` where iOS uses nil (#102). | S6 (co-op, sync) | Matters once co-op players and backups read these rows. |

## 10. Sprint 3 follow-ups

From the sprint-3 PR reviews (#59 to #150; PR number in brackets), the tickets' Follow-ups sections and the sprint-3 exit demo. Sprint 4 is closing at the same time, so near-term rows go to **S5**. Sprint 3 closed and removed: 2.3 (ASV-179, #131: `inFlight.remove` in a `finally`) and 8.4.2 (ASV-173, #134: heart-event results open `event/{id}`). 2.10 keeps no Sprint 3 part: Sprint 3 shipped none of its row variants (Birthdays draws a local `BirthdayRow`, row 10.5.3). Already fixed by later sprint-3 merges, so not listed: the `StardewShell.kt` KDoc on which duplicate route wins (DECISIONS A11), the "Gave as gift today" write a quick Back could cancel (ASV-170 `launchEdit`), the `VillagerDetailScreenTest` Kent flake (ASV-178), the art cache's stuck pending count (ASV-179). "Show on map" on the villager detail is 5.11 (S7), and now sits in the MATRIX "Map + pins" row.

### 10.1 Player-visible

| # | Follow-up | Sprint | Why |
|---|---|---|---|
| 10.1.8 | Move the remaining new screens (about 27: every list and page that starts its farm line with `produceState(null) { currentFarm().collect … }`, e.g. `CookingScreen.kt:61-63`, `FishingScreen.kt:68`, `CraftingListScreen.kt:68`, `VillagersGridScreen.kt:75-77`, and S5's screens) onto ASV-346's `rememberShellFarmName()`, so their bar's farm line draws in the first frame (10.1.6's remainder, plan review of #154). | S6 (first sprint after S5's lanes free those files) | A one-frame flicker on every screen open; ASV-346 fixed Today and the mechanism only. |

### 10.2 Code and performance

| # | Follow-up | Sprint | Why |
|---|---|---|---|
| 10.2.8 | Fold the friendship models' per-villager flows (`villagers/FriendshipListModel.kt`, `FriendshipProgress.kt`) into one read per screen (the second half of 10.2.5; ASV-347 takes the heart-events half) (#70, #79). | S6 | Observer count grows with villagers; one read is cheaper and atomic. |

### 10.5 Later sprints

| # | Follow-up | Sprint | Why |
|---|---|---|---|
| 10.5.1 | "Gave as gift today" should fire the ads' `onCheckOff` quiet period first (ASV-169). | S8 (ads, with 5.9) | D8: no interstitial within 120 s of a check-off. |
| 10.5.2 | Accessibility and layout at large text: Schedule and Events buttons stack at AX sizes; the Birthdays plank arrows go one per line; TalkBack focus returns to the tapped arrow; Mark Seen exposes its toggle state; the villager detail pills wrap ("Hates" alone) (ASV-169, 172, 173, #92). | S9 | Alpha fence: layout and accessibility polish is later work. |
| 10.5.3 | Move `BirthdayRow` into `StardewRow` as the `.leading` variant (2.10) (ASV-172). | S9, or the first S5 screen that needs `.leading` | One row component, as iOS. |
| 10.5.4 | Assistant-bubble clearance under the last row of Gifts and Friendship (ASV-171, 176); iPad-width adaptive card columns on Schedule (ASV-174). | S9 (assistant, tablet) | Lands with the features they make room for. |

## 11. Sprint 5 follow-ups

From the sprint-5 PR reviews #155–#203 (PR number in brackets), the orchestrator's follow-up ledger and the sprint-5 exit demo (`docs/sprints/sprint-5/demo/README.md`). Every row was checked against `master` at `4de440f9` (file:line as found there); 11.1.9 against `276decea`. **S6** is the next sprint; layout, copy, accessibility and polish rows wait for **S9** (alpha fence).

Already fixed by later sprint-5 merges, so not listed (35 notes): every ASV-302 dispatch note (the `setKills` lock, one `EradicationProgress` per farm id, the 0.125 Decisions row and its `"0.12%"` test, the `MonsterText` doc, the re-emit test); `MonstersSource` reach in the same `flatMapLatest` as kills and claims (ASV-304, `aFarmSwitchNeverMixesTwoFarms`); Set kills above `Int.MAX_VALUE` (clamped and recorded, ASV-303 Decisions); every ASV-306 dispatch note (the per farm and player lock, `toggle` under it, four comments); the S5 saved list ids in `ListDisplayOptions.kt:76-85` (ASV-339); the `RoomTestDb.kt` comment (ASV-339); the `StardewArtImage` KDoc (ASV-343); every ASV-313/314 dispatch note (`EquipmentRow : TrackerRow`, `EquipmentScreenSource`, the gated-row tests, the English row key, one damage text through `WeaponComparison`); the page facts on `WeaponComparison` and the shared Compare weapons title and key; the "Swords" / Galaxy Sword "60–80 damage" test; an unknown achievement id from search (list) and from a list row (nothing), and the `ChecklistsNavGraph.kt` comment (ASV-311); an empty achievements table counting 0 and Craft Master's crafted figure (ASV-310); every ASV-318 dispatch note (`ProgressCount.counted`, the fixture weights test, the `PerfectionRowsTest` citation, hearts read once); the hearts re-emit test (ASV-321). Fixed in the sprint-5 close-out PR itself: `LANES.md:148` (`ccRemixed`) and ASV-303's superseded TalkBack row. Dropped on purpose: "museum Report timing" (#200 non-blocking 4: the fish, dish and bundle pages show Report from the first frame, while the museum page shows it only once its entry resolves, `MuseumDetailScreen.kt:109-112`; that matches iOS, which installs the button with the loaded item).

### 11.0 Awaiting The Developer's decision

| # | Follow-up | Sprint | Why |
|---|---|---|---|
| 11.0.1 | **Awaiting The Developer's decision; no code change until answered.** On a remixed farm, Perfection's "Community Center Bundles" row counts the farm's own (remixed) bundle set on Android (`perfection/PerfectionCalculator.kt:176-198`; goal built at `:210-213`; pinned by `PerfectionCalculatorTest.kt:288` `aRemixedFarmCountsItsRemixedBundleSet`). iOS counts the standard set only (`PerfectionProgress.swift:232`, `SDCommunityCenterService.swift:24-28`, `ContentFarmSeeder.swift:47-48`). Evidence: iOS's own Community Center screen and Goal Planner are remix-aware, so iOS disagrees with itself; the row sits under "Other Checklists (not part of Perfection)", so the Perfection percent is the same either way; Android's behaviour came from a misreading of iOS in ASV-318's ticket. A 3-agent jury split 2–1 for matching iOS, each juror 65 % sure: under the 70 % bar, so it is The Developer's call (PROCESS "Escalation"). Options: match iOS (standard set), or keep the farm's own set and record it in DECISIONS as a deliberate difference. | — (decision first, then S6) | Product decision: what a remixed-farm player sees. |

### 11.1 Shell

| # | Follow-up | Sprint | Why |
|---|---|---|---|
| 11.1.2 | A farm switch does not pop the other tabs to their roots (iOS `popOtherTabsToRoot`): Schedule restores farm A's filters and date over farm B (`ui/villagers/ScheduleScreen.kt:77` keys only on the villager name; `StardewShell.kt:180` pops only on reselect) (#186). | S6 (farms list) | A stale screen from another farm. |
| 11.1.3 | A fourth Checklists-only push (like 9.1.1): the bundle screen's unknown-bundle fallback hosts the Community Center list on any tab, and its shopping row pushes `tab/Checklists/communityCenter/shopping` (`CommunityCenterScreen.kt:148`, `CommunityCenterRoutes.kt:27, 50`, `BundleScreen.kt:102`) (#172). | S6 | A route not registered on that tab. |
| 11.1.4 | Pushed pages show the group title until the model loads, then their own: `MonsterDetailScreen.kt:91-93`, `SkillPageScreen.kt:71-72` (#180, #189). Stardrops and Shipping start their farm line with `produceState` (`PerfectionRoutes.kt:218-222`; part of **10.1.8**) (#194). | S6 (with 10.1.8) | One-frame title / farm-line flash. |
| 11.1.5 | Old screens: `views/SignTextView.kt:19-20` inflates with `attachToRoot = false` and never adds the view, so the sign header is empty in 8 old layouts (`information_museum_item`, `information_fish`, `fragment_crop`, `fragment_museum_item`, `fragment_edit_farms`, `fragment_community_center_item`, `information_crop`, `fragment_fish`) since `f366ee26` (February 2024, before the parity effort) (#163). | S6 (old-screen fix) | A pre-existing old-screen bug (since `f366ee26`), not a parity regression; the old screens still ship until S9 (D11). |
| 11.1.6 | `database/FarmDao.kt:33-34`: the suspend `@Transaction insertFirstFarmIfEmpty` calls the blocking `insertFarm`, which works only through Room's compatibility mode; its doc (`:36-38`) has no WAL caveat (#173). | S6 | Breaks silently if Room drops the compat path. |
| 11.1.7 | `search/SearchText.kt:83`: a lone U+0345 after only marks does not drop (`hasBase` is set only for non-mark scalars); KDoc `:69-71` and the "full case folding" wording at `:58` (#169). | S9 (D9) | Matters only for Greek input. |
| 11.1.8 | Shared helpers: `Season.displayName` lives in `villagers/CalendarSort.kt:35`, not beside `Season` (`farm/FarmContext.kt:7`), and two places capitalise the season by hand (`CoreSearchEntities.kt:72`, `PerfectionListModels.kt:268`) (#171). | S6 | Copies of one rule drift. |
| 11.1.9 | Scroll restore (ASV-332, #203 round-3 review): a finished list that draws only its header and later grows with no scroll can still jump to the restored row (`StardewList.kt:471` treats a header-only measure as still loading). No caller reaches it today: every loaded state draws something past the header. Fix the docs: add "and a loaded list never draws its header alone: with no rows it draws its empty-state row" to the KDoc rule at `StardewList.kt:448`; narrow "never jumps" in the ASV-332 ticket's Decisions row 4 to the two rule breaks it names; correct the `rowsArrive` KDoc at `ListScrollRestoreTest.kt:56` ("the header and the plank": `LateList` now draws the header alone while it loads). | S6 | A future caller that breaks the unwritten rule would jump; the rule must be in the KDoc. |

### 11.2 Monsters

| # | Follow-up | Sprint | Why |
|---|---|---|---|
| 11.2.1 | The Set kills prompt: the shell's tab strip stays live under it (the scrim covers only the screen, `KillGoalsScreen.kt:201-213`), and the field is not focused on open as on iOS (deferred as polish, ASV-303 Decisions; `:465-478`) (#178). | S6 (tab strip), S9 (focus) | A tab switch with the prompt open. |
| 11.2.2 | The Monsters root draws a farm line iOS does not (`MonstersRootScreen.kt:50-53`; a spec error in ASV-303) (#178). | S6 | Parity (D1). |
| 11.2.3 | Pixellari has no U+2212: the "−10" / "−1" chips fall back to another font (`KillGoalsScreen.kt:117`; the font's cmap has U+002D only) (#178). | S9 | Mixed fonts in one chip. |
| 11.2.4 | The Monster list has no gap between sections (`MonsterListScreen.kt:101-112`; iOS `StardewSpace.m`) (#189). | S9 | Layout. |
| 11.2.5 | Kill goal card accessibility (**needs a TalkBack device check**): one node with a SeekBar role (`KillGoalsScreen.kt:283-301`; the trade-off is not recorded in ASV-304); the "Reward ready at the Guild" / "Reward claimed" line is only in `stateDescription` (`:281-282`; label `KillGoalsModel.kt:86`); the chips and box are custom actions only (deliberate, ASV-303 Decisions) (#189, exit demo). | S9 | Accessibility. |

### 11.3 Skills

| # | Follow-up | Sprint | Why |
|---|---|---|---|
| 11.3.1 | The skill stepper's read-then-write is serialised only per page model (`SkillPageModel.kt:102, 116-124`, its own `Mutex`), not by `SkillsProgress.lockFor`, so two pages (two tabs) can race; `setLevel` is still public (`:105`); `SkillsSource.kt:79-81` says the source has no read-then-write (#190). | S6 | A lost level step; the comment hides the race. |
| 11.3.2 | Profession cards are forced to equal height (`ProfessionCard.kt:65-68`; iOS sizes each), and stack at font scale 1.3 (`:41`; iOS's mapping is about 1.65) (#180). | S9 | Layout. |
| 11.3.3 | The skill page's level row reads "Farming level" without the number (`SkillPageModel.kt:90`; the number is only `stateDescription`, `StardewFactCard.kt:109-110`; **needs a TalkBack device check**) (exit demo). | S9 | Accessibility. |

### 11.4 Equipment

| # | Follow-up | Sprint | Why |
|---|---|---|---|
| 11.4.1 | The equipment page's "Reward for" row pushes `AchievementsRoutes.achievement` (`EquipmentPageScreen.kt:96`), not `.page`, so an unknown id would push an empty page where iOS pushes nothing (no test); `EquipmentCatalog` decodes its own `AchievementJson` (`EquipmentCatalog.kt:237-238, 279`) instead of `AchievementsTables` (#184; ASV-311 deferred it here). | S6 | Two decoders of one table; differs from iOS. |
| 11.4.2 | The fact card's line gap is 6 dp (`StardewFactCard.kt:46`, `StardewSpace.xs`), not iOS's (#177). | S9 | Layout. |
| 11.4.3 | iOS data gap: the Galaxy Sword item page reads "Category not listed", "Sell price not listed", "No source listed in the guide yet": `Items.json` `(W)4` has `category`, `sellPrices` and `spriteKey` null and `sources` empty (A1 data; the code is right) (exit demo). | S9 (D1 catch-up) | Same family as 9.1.8. |

### 11.5 Achievements

| # | Follow-up | Sprint | Why |
|---|---|---|---|
| 11.5.1 | Search keeps an achievement whose metric kind is unknown (`ProgressSearchRows.kt:66-72, 114-117`); the list drops it (`AchievementsRows.kt:68`), as iOS does (#175). | S6 | A search result with no list row. |
| 11.5.2 | Parity note, not a defect: Craft Master reads x / 149 while `CraftingRecipes.json` has 150 recipes (Wedding Ring); `Achievements.json:152-160` sets 149 (iOS data). Do not change it in a parity ticket (D1) (#175). | — (iOS backlog) | Recorded so nobody "fixes" iOS data. |
| 11.5.3 | iOS data gap: Greenhorn's reward "Good Ol' Cap" draws no sprite: `Items.json` `(H)18` has `spriteKey: null` (87 hat rows do) (exit demo). | S9 (D1 catch-up) | Same family as 9.1.8. |

### 11.6 Perfection

| # | Follow-up | Sprint | Why |
|---|---|---|---|
| 11.6.1 | The Perfection holder's load has no `catch` (`PerfectionRoutes.kt:118-120`): a failed load ends the flow and the group shows nothing (#194). | S6 | A blank screen on any load error. |
| 11.6.2 | Next best step: labels are inline literals (`NextBestStep.kt:147-167`), not in `PerfectionText`; the feed keeps 7 live queries (`:195-209`) (#183). | S9 (2.11) / S6 | Translation; cost per screen. |
| 11.6.3 | The overall card uses 24 / 17 type (`PerfectionScreen.kt:253, 272`), not iOS's 17 / 12 / 28 (#194). | S9 | Layout. |
| 11.6.4 | Copy: the row "Golden Clock on Farm" (`PerfectionCategories.json:37`, iOS data) and the footnote "the Gold Clock" (`PerfectionScreen.kt:121-122`; also `Buildings.json:308`, `NextBestStep.kt:162`) (exit demo). | S9 (copy) | Two names for one building. |
| 11.6.5 | `PerfectionCounting.kt:88-90` copies the Museum row filter instead of sharing it with `MuseumModel.kt:203` (#171). | S6 | Copies of one rule drift. |

### 11.7 Villagers

| # | Follow-up | Sprint | Why |
|---|---|---|---|
| 11.7.1 | The detail header breaks a long name mid-word (Sebastian; iOS does the same) and has no long-name test (`StardewDetailHeader.kt:133-137`) (#195). | S9 | Polish. |
| 11.7.2 | Tile grid: `VillagerComposite` has no aspect guard (`StardewTileGrid.kt:99-103`, used at `:403`); a taller row's slack goes above the art (`:402`), unlike iOS; lazy keys are by position (`:453`), not by tile (#196). | S6 | A zero aspect throws; position keys redraw on reorder. |

### 11.8 Design system

| # | Follow-up | Sprint | Why |
|---|---|---|---|
| 11.8.1 | Item-sprite lookups left outside `ItemSprite`: `TodayRoute.kt:170-172`, `ShoppingListScreen.kt:252-255`, `MuseumScreen.kt:194-198`, and `QuestsListScreen.kt:156-159`, which falls back to the name where iOS draws a blank (#199). | S6 | Parity bug (Quests); copies drift. |
| 11.8.2 | `BooksModels.setKind` (`extras/BooksModels.kt:271-273`) does not call `menu.refresh()` (iOS `ExtrasViewModels.swift:85-88`; Crafting does, `CraftingListModel.kt:162`) (#162, #186). | S6 | The sheet can show the previous kind's choices. |
| 11.8.3 | The hub's Cancel (`StardewShell.kt:305-323`) uses Body text with no 22 cap and no pressed alpha, unlike the Report button (`StardewReportButton.kt:61-63`) (#198). | S9 | Two bar buttons, two styles. |
| 11.8.4 | `StardewReportButton.kt:23, 88` imports `itemdetail.ItemDetailStrings` (a feature inside `ui/design`); its only label is the full "Report incorrect info" (no short Voice Control label as on iOS) (#198). | S9 (2.11) | Layering; accessibility. |
| 11.8.5 | `StardewHub`: `constraints.maxWidth` under an unbounded parent (`StardewHub.kt:51`); `place`, not `placeRelative` (`:61-62`, wrong side in RTL); the height rule relies on the caller's 8 dp padding, said only in an inline comment (`:57-59`), with no one-line, no-farm catalog case (#198, #200). | S9 (RTL, D9) | Wrong layout in RTL; fragile contract. |
| 11.8.6 | The museum detail bar is about 60 dp, not 44 (`MuseumDetailScreen.kt:146-151`); a long bundle title wraps where iOS clips (`BundleScreen.kt:171`; `StardewHub.kt:79` sets no `maxLines`) (#200). | S9 | Layout. |
| 11.8.7 | The `StardewButton` icon form (`StardewButton.kt:94-105`) has no catalog entry, golden or unit test (#197). | S6 | Untested component path. |
| 11.8.8 | 24 of 25 `component_*` light / dark golden pairs are byte-identical (only the backdrop differs; `ComponentScreenshotTest.kt:40-41` says iOS keeps one palette), so the dark goldens add no coverage (#193). | S9 | Drop or justify the duplicates. |
| 11.8.9 | The museum detail page has no bar title: iOS sets `title = item.name` (`MuseumDetailViewController.swift:65`); Android's bar holds only the Report button (`MuseumDetailScreen.kt:143-151`, its own comment says "no bar title yet"; ASV-352 ticket line 43) (#200). | S6 | Parity (D1). |

### 11.9 Tests

| # | Follow-up | Sprint | Why |
|---|---|---|---|
| 11.9.1 | Monsters: `MonsterDetailModelTest.kt:110-115` and `KillGoalsModelTest.kt:191-201, 220-221` are weak; the unknown-monster test waits on the bar, which also shows while loading (`MonsterDetailScreenTest.kt:193-200`); no A14 test that `monster/{id}` shares the group source; Kill goals has no custom-action order, TalkBack double-tap tick or real Back-from-reward-item test (`KillGoalsScreenTest.kt:249, 311-315`) (#168, #178, #189). | S6 | Tests that cannot fail. |
| 11.9.2 | Skills: the unknown-skill test does not assert "not root" (`SkillsScreenTest.kt:266-277`); `MasteryListScreenTest` has no shared-source (`holderIn`) test; no stepper-at-ends (1, 10) tests (#190). | S6 | Gaps. |
| 11.9.3 | Equipment: no trinket "Stats" label test; `EquipmentModelsTest.kt:429-450` sets `title` by reflection; the second holder test (`EquipmentScreenTest.kt:365`; Books has the same) never checks the holder is not read; the recreation test (`CompareWeaponsScreenTest.kt:275`) never types a search (#177, #185). | S6 | Vacuous or brittle tests. |
| 11.9.4 | Perfection: `PerfectionCalculatorTest.kt:261-284` says "a dish" but cooks none; no day-change-no-rebuild test; Next best step has no farm-switch pairing, day-change re-pick or `Locale.ROOT` test (#176, #183). | S6 | Gaps. |
| 11.9.5 | Shell: `ShellActivityTest` has no `create(Bundle())` case on a farmless database and no destroy-without-recreate case (`:503` is the only farmless case) (#182). | S6 | ASV-346's two paths unpinned. |
| 11.9.6 | Sprint-4 tests: `SecretNoteDetailScreenTest.kt:32, 44, 53` test the sprite helper, not the screen, and the no-`spriteKey` case (`:44-50`) can return without testing (pin `(O)102`); `FishDetailScreenTest.kt:292` and `CommunityCenterScreenTest.kt:332` assertions can never fail (#164). | S6 | Tests that cannot fail. |
| 11.9.7 | `ListDisplayOptionsMenuTest` has no `refresh()` test (no `onChange`, no write, as `ListDisplayOptionsMenu.kt:56-62` promises) (#162). | S6 | Unpinned contract. |
| 11.9.8 | Search: `SearchTextTest.kt:150-155` `aSliceScoresAsTheWholeWord` compares a value with itself (#169); `SearchKeystrokePerformanceTest.kt:84` checks CPU time is supported, not enabled, with no median > 0 check and no wall-time backstop (`:115-122`) (#170). | S6 | A timing test that can pass on zero. |
| 11.9.9 | `FishingScreenshotTest.kt:104-110, 158`: the stats block's small sprites still scale off whole numbers, so the 0.05 % threshold stays (#170). | S9 | Golden slack. |
| 11.9.10 | `CookingScreenTest.kt:275` checks the store is empty right after the click, so a late write passes (#170). | S6 | Cannot catch the bug it names. |
| 11.9.11 | In-game order tests are spread outside `InGameOrderTest` (`TrackerListRulesTest.kt:155, 165, 211, 232`, `QuestsCatalogTest.kt:259`, `AchievementsModelsTest.kt:201`); no `ShoppingListMetric` money-sprite test (#171). | S6 | One rule, one test file. |
| 11.9.12 | Design-system tests: `StardewTileGridTest.kt:148` uses a plain Kotlin `assert` (off by default on the JVM); `StardewReportButtonTest.kt:39` says the font scale is linear, compares widths with each other (`:52-57`) and never with 22 dp, and has no `PRESSED_ALPHA` test; `ItemSpriteTest.kt:88` hard-codes 49 blanks (breaks at the S9 data catch-up) (#196, #198, #199). | S6 | Tests that cannot fail, or fail for the wrong reason. |
| 11.9.13 | Two sprint-5 exit-demo checks need a human on a device (agents fenced them, not asked): step 4, no Compare weapons cell is marked by colour alone (the screenshot `equipment-3-compare-galaxy-vs-lava.png` already shows the word "Best" and an outline on each best cell); step 9, the old app's screens are unchanged overall (D11). Also: step 7 could not show `eradication`/`claimed.*` persisting, because step 5 unticks it before the restart; a later demo plan should restart before unticking. | S9 (manual release check) / next demo plan | Evidence an agent cannot give. |

### 11.10 Docs

| # | Follow-up | Sprint | Why |
|---|---|---|---|
| 11.10.1 | `docs/design-system/ANDROID.md:79` says template icons draw white (row tags now draw primary); `rowTagTemplateColor` (`StardewRow.kt:416-424`) has no warning for UIKit-style callers; the ASV-343 ticket (`:42`) says 7 tests where `StardewRowTagIconTest` has 6 (#201); `ANDROID.md:128` phrases the tile aspect loosely (#196). | S6 | Docs that disagree with the code. |
| 11.10.2 | Stale KDoc and comments: `CraftingListScreen.kt:114-117` (the sheet redraws through `menu.refresh()`), `StardewFilterSheet.kt:90` (over-long line), `StardewTrackerList.kt:17-36` (no `refresh()` note) (#162, #186); `QuestsRoutes.kt:146-151` (#172); `FarmRepositoryRefreshTest.kt:378` (#173); `app/build.gradle:142-146` says the timing tests assert wall-clock (#170); `PerfectionSource.kt:22-25` (the lists go through `PerfectionSourceListTrackers`) (#194). | S6 | Comments that mislead the next ticket. |
| 11.10.3 | The ASV-348 ticket's criterion 2 says its grep finds nothing; `TodayBirthdays.kt:62` and `TodaySections.kt:151` still match (a deviation noted at `:34`, box left ticked) (#199). | S6 | A ticked box that is not literally true. |
| 11.10.4 | `.claude/sprint-config.json:23`: the `ui` layer check assumes a Compose screen with a Roborazzi shot, which does not fit old-View fixes such as ASV-341 (#163). | S6 (planning) | Old-screen tickets cannot meet their layer's check. |
| 11.10.5 | Stale iOS citation: `CommunityCenterScreen.kt:99-100` cites `CommunityCenterFeature.swift:22-23` (a doc comment) for the remixed rule; the rule's code is `CommunityCenterViewModel.swift:48-51` (`isRemixed`), as `CommunityCenterRooms.kt:74` already cites (#164). | S6 | A citation that sends the next reader to a comment. |
| 11.10.6 | Small comment and format nits: `FishDetailScreen.kt:71` is 145 columns (#164); `CookingScreen.kt:191` says `itemSprite` is "kept for the dish detail's callers", but the list's own `sprite(dish, graph)` at `:189` calls it too (#199). | S6 | Tidy. |
