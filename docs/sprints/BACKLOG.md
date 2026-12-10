# Parity backlog

Follow-ups found during sprint reviews and close-outs, not yet in a sprint. The orchestrator moves an item into a ticket when it plans that sprint, and deletes it here in the same PR. Sorted by priority: data bugs first.

Sources: sprint 1 close-out (PR reviews #36–#45 and the sprint 1 exit demo); sprint 2 close-out (the sprint 2 exit demo and the orchestrator's follow-up ledger). Section 8 is the orchestrator's selection from the non-blocking notes of PR reviews #48–#93, not every note: a note left out was judged already fixed, cosmetic or covered by another row.

**Sprint 2 close (2026-11-30).** Done and removed: section 1 (data bugs 1.1–1.5: ASV-101 to 104, 106, 107), 2.9 (backdrop: ASV-128, 108), most of 2.10 (the plain button, switch, slider and centred row in ASV-127; tiles, the hearts and tags rows, the filter sheet and list display persistence in S3 ASV-165, 166, 177; the rest stays as a narrower 2.10), 4.1 (Robolectric download flake: ASV-109), 7.1 (reviewers no longer merge: the orchestrator merges one PR at a time, PROCESS step 6). Sprint-1 items still marked **S2** were not taken in sprint 2 and carry to the next plan (S4) unless a row says otherwise. Section 8 holds the sprint-2 follow-ups; **(S1)** marks one sprint 1's backlog already had, with its number.

**Sprint 4 close (2026-12-02).** Done and removed: 2.1 (the `StardewPill` icon takes its width from the art's aspect, ASV-218 `ui/design/StardewList.kt:321-328`, pinned by `fishing_sheet_light.png`). Sprint 4 took no other backlog row: every row still marked **S2** or **S4** (2.2–2.8, 2.10, **2.12**, 3.x, 4.x, 5.x, section 8's S4 rows) carries to the next plan (S5) unless its row says otherwise. 2.12 (on API 35 the first farm on the old Edit Farms is hidden and cannot be edited) was flagged in the sprint-2 close-out review for a sprint-4 old-screen ticket and was not planned; it is the most player-visible carried row. Section 9 holds the sprint-4 follow-ups.

**Sprint 5 plan (2026-12-02).** Pulled into sprint-5 tickets and removed here: 2.12 (ASV-341), 8.4.5 and 8.4.8 (ASV-340), 8.7.4 (ASV-335), 9.1.1 (ASV-330), 9.1.2 (ASV-331), 9.1.3, 9.1.4, 9.1.10, 9.1.11, 9.1.12, 9.3.2 (ASV-334), the first half of 9.1.5 (ASV-300; its S9 half stays), 9.1.6 and 10.1.7 (ASV-333), 9.1.9 and 10.1.3 (ASV-332), 9.2.1, 9.2.6, 9.2.8 (ASV-335), 9.2.2, 9.2.3, 10.3.2 and 10.3.3 (ASV-336), 9.2.4, 9.2.5, 9.2.7 (ASV-337), 9.3.1 (ASV-338), 9.3.3 to 9.3.7 and 9.3.10 (ASV-339), 10.1.1 and 10.2.3 (ASV-343, after the new art-cache race ticket ASV-342), 10.1.4 and 10.2.4 (ASV-344), 10.1.5 (ASV-345), 10.1.6 (ASV-346: the mechanism and Today; the other screens are the new 10.1.8), 10.2.1 and the heart-events half of 10.2.5 (ASV-347; the friendship half is the new 10.2.8), 10.2.2 (ASV-348), 10.2.6 (ASV-349), 10.2.7, 10.3.1, 10.3.4 and 10.4.1 (ASV-350), 10.1.2 widened to the S4 detail pages (ASV-351: the bar's Report button and the villager, schedule and event pages; iOS's gift detail has no route; ASV-352: the fish, museum, dish and bundle pages; iOS installs it on every pushed `ReportableScreen`, `AppShellCoordinator.swift:2822-2825, 2855`). Every row whose Sprint column said S5 is taken; none is deferred (10.5.3 says "S9, or the first S5 screen that needs `.leading`": no S5 screen does, so it stays for S9). Rows still marked **S2** or **S4** (carried by the sprint-4 close note, not tagged S5) were not pulled, apart from 2.12, and carry to the S6 plan.

**Sprint 5 close (2026-12-02).** All 46 sprint-5 tickets merged (#155–#203; ASV-332, the last, as #203). Every row the sprint-5 plan pulled is done. Rows still marked **S2**, **S4** or **S6** carry to the S6 plan. Section 11 holds the sprint-5 follow-ups (58 rows, each checked against `master` `4de440f9`; 35 ledger notes found already fixed are listed in one line there), including one product question awaiting The Developer's decision (11.0.1).

**Sprint 6 plan (2026-12-03).** Sprint 6 is split into 6a and 6b (`docs/sprints/sprint-6a/README.md`, decision 1). Every row marked **S6** is pulled into sprint-6a tickets and removed here: 5.6 and 8.3.8 (ASV-408), 8.2.5 (ASV-409), 9.3.9 (ASV-447), 10.1.8 (ASV-411, 412, 413, each for its screens; 11.1.4 with ASV-413), 10.2.8 (ASV-411), 11.1.2 (ASV-402), 11.1.3 (ASV-443), 11.1.5 (ASV-451), 11.1.6 (ASV-401), 11.1.8 (ASV-441, its importers ASV-442), 11.1.9 (ASV-440), the first half of 11.2.1 and 11.2.2 (ASV-445; the focus half of 11.2.1 stays for S9), 11.3.1 (ASV-446), 11.4.1 and 11.5.1 (ASV-447), 11.6.1 (ASV-448), the second half of 11.6.2 (ASV-448; the labels half stays for S9), 11.6.5 (ASV-441), 11.7.2 (ASV-449), 11.8.1 (ASV-442), 11.8.2 (ASV-443), 11.8.7 (ASV-449), 11.8.9 (ASV-443), 11.9.1 (ASV-445), 11.9.2 (ASV-446), 11.9.3 (ASV-447 the equipment half, ASV-444 the Books half), 11.9.4 (ASV-448), 11.9.5 and 11.9.7 (ASV-440), 11.9.6 and 11.9.10 (ASV-444), 11.9.8 (ASV-450), 11.9.11 (ASV-441), 11.9.12 (ASV-449), 11.10.1 (ASV-449), 11.10.2 (ASV-440, 443, 448, each for its files), 11.10.3 (ASV-442), 11.10.4 (ASV-450), 11.10.5 and 11.10.6 (ASV-443). 11.0.1 stays: it awaits The Developer. Rows still marked **S2** or **S4** are not pulled and carry to the S7 plan. Section 12 holds one new row found while planning.

**Sprint 6a close (2026-12-04).** All 47 sprint-6a tickets merged (#205–#251: ASV-400–431, ASV-440–451 and the mid-sprint ASV-452–454). Every row the sprint-6 plan pulled into 6a is done. 11.0.1 is resolved (The Developer chose Match iOS on 2026-12-03; ASV-448, #217). 11.9.9 is removed (ASV-452, #241, took the Fishing threshold out). 12.1 is narrowed (ASV-413, #245, moved `EquipmentScreenSource` onto a process-wide lock). Section 13 holds the sprint-6a follow-ups (45 rows, each checked against `master` `4a8b4969`); 13.0 is the two rows that must land before sprint 6b's ASV-462, 466, 470, 473 and 481: sprint-6b ASV-496 owns 13.0.1 and 13.9.1, ASV-497 owns 13.0.2 (split from ASV-496 at the review of #256, round 3). 13.1.2 is done (ASV-495, #257).

**Sprint 6b close (2026-12-10).** All 39 sprint-6b tickets merged (#252–#291 except #256: ASV-460–498). 13.0.1 and 13.9.1 are done (ASV-496, #260: one viewed-player helper, DECISIONS A20), 13.0.2 is done (ASV-497, #264: `SkillsProgress.flipToggle`), and 13.8.6's `CoopSprintFiveTest` timeouts are done (ASV-496). Section 14 holds the sprint-6b follow-ups (28 rows, each checked against `master` `4a4f3a81`; source PR in brackets).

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

## 10. Sprint 3 follow-ups

From the sprint-3 PR reviews (#59 to #150; PR number in brackets), the tickets' Follow-ups sections and the sprint-3 exit demo. Sprint 4 is closing at the same time, so near-term rows go to **S5**. Sprint 3 closed and removed: 2.3 (ASV-179, #131: `inFlight.remove` in a `finally`) and 8.4.2 (ASV-173, #134: heart-event results open `event/{id}`). 2.10 keeps no Sprint 3 part: Sprint 3 shipped none of its row variants (Birthdays draws a local `BirthdayRow`, row 10.5.3). Already fixed by later sprint-3 merges, so not listed: the `StardewShell.kt` KDoc on which duplicate route wins (DECISIONS A11), the "Gave as gift today" write a quick Back could cancel (ASV-170 `launchEdit`), the `VillagerDetailScreenTest` Kent flake (ASV-178), the art cache's stuck pending count (ASV-179). "Show on map" on the villager detail is 5.11 (S7), and now sits in the MATRIX "Map + pins" row.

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
| 11.0.1 | **Resolved: The Developer chose Match iOS, 2026-12-03; fixed in ASV-448** (the row now counts the standard set on every farm; `PerfectionCalculatorTest.aRemixedFarmCountsTheStandardBundleSet` replaces the test named below). Was: on a remixed farm, Perfection's "Community Center Bundles" row counts the farm's own (remixed) bundle set on Android (`perfection/PerfectionCalculator.kt:176-198`; goal built at `:210-213`; pinned by `PerfectionCalculatorTest.kt:288` `aRemixedFarmCountsItsRemixedBundleSet`). iOS counts the standard set only (`PerfectionProgress.swift:232`, `SDCommunityCenterService.swift:24-28`, `ContentFarmSeeder.swift:47-48`). Evidence: iOS's own Community Center screen and Goal Planner are remix-aware, so iOS disagrees with itself; the row sits under "Other Checklists (not part of Perfection)", so the Perfection percent is the same either way; Android's behaviour came from a misreading of iOS in ASV-318's ticket. A 3-agent jury split 2–1 for matching iOS, each juror 65 % sure: under the 70 % bar, so it is The Developer's call (PROCESS "Escalation"). Options: match iOS (standard set), or keep the farm's own set and record it in DECISIONS as a deliberate difference. | Done (ASV-448) | Product decision: what a remixed-farm player sees. |

### 11.1 Shell

| # | Follow-up | Sprint | Why |
|---|---|---|---|
| 11.1.7 | `search/SearchText.kt:83`: a lone U+0345 after only marks does not drop (`hasBase` is set only for non-mark scalars); KDoc `:69-71` and the "full case folding" wording at `:58` (#169). | S9 (D9) | Matters only for Greek input. |

### 11.2 Monsters

| # | Follow-up | Sprint | Why |
|---|---|---|---|
| 11.2.1 | The Set kills prompt's field is not focused on open as on iOS (deferred as polish, ASV-303 Decisions; `KillGoalsScreen.kt` about `:465-478`) (#178). (Its first half, the tab strip live under the prompt, is ASV-445.) | S9 (focus) | Polish. |
| 11.2.3 | Pixellari has no U+2212: the "−10" / "−1" chips fall back to another font (`KillGoalsScreen.kt:117`; the font's cmap has U+002D only) (#178). | S9 | Mixed fonts in one chip. |
| 11.2.4 | The Monster list has no gap between sections (`MonsterListScreen.kt:101-112`; iOS `StardewSpace.m`) (#189). | S9 | Layout. |
| 11.2.5 | Kill goal card accessibility (**needs a TalkBack device check**): one node with a SeekBar role (`KillGoalsScreen.kt:283-301`; the trade-off is not recorded in ASV-304); the "Reward ready at the Guild" / "Reward claimed" line is only in `stateDescription` (`:281-282`; label `KillGoalsModel.kt:86`); the chips and box are custom actions only (deliberate, ASV-303 Decisions) (#189, exit demo). | S9 | Accessibility. |

### 11.3 Skills

| # | Follow-up | Sprint | Why |
|---|---|---|---|
| 11.3.2 | Profession cards are forced to equal height (`ProfessionCard.kt:65-68`; iOS sizes each), and stack at font scale 1.3 (`:41`; iOS's mapping is about 1.65) (#180). | S9 | Layout. |
| 11.3.3 | The skill page's level row reads "Farming level" without the number (`SkillPageModel.kt:90`; the number is only `stateDescription`, `StardewFactCard.kt:109-110`; **needs a TalkBack device check**) (exit demo). | S9 | Accessibility. |

### 11.4 Equipment

| # | Follow-up | Sprint | Why |
|---|---|---|---|
| 11.4.2 | The fact card's line gap is 6 dp (`StardewFactCard.kt:46`, `StardewSpace.xs`), not iOS's (#177). | S9 | Layout. |
| 11.4.3 | iOS data gap: the Galaxy Sword item page reads "Category not listed", "Sell price not listed", "No source listed in the guide yet": `Items.json` `(W)4` has `category`, `sellPrices` and `spriteKey` null and `sources` empty (A1 data; the code is right) (exit demo). | S9 (D1 catch-up) | Same family as 9.1.8. |

### 11.5 Achievements

| # | Follow-up | Sprint | Why |
|---|---|---|---|
| 11.5.2 | Parity note, not a defect: Craft Master reads x / 149 while `CraftingRecipes.json` has 150 recipes (Wedding Ring); `Achievements.json:152-160` sets 149 (iOS data). Do not change it in a parity ticket (D1) (#175). | — (iOS backlog) | Recorded so nobody "fixes" iOS data. |
| 11.5.3 | iOS data gap: Greenhorn's reward "Good Ol' Cap" draws no sprite: `Items.json` `(H)18` has `spriteKey: null` (87 hat rows do) (exit demo). | S9 (D1 catch-up) | Same family as 9.1.8. |

### 11.6 Perfection

| # | Follow-up | Sprint | Why |
|---|---|---|---|
| 11.6.2 | Next best step: labels are inline literals (`NextBestStep.kt:147-167`), not in `PerfectionText` (#183). (Its second half, the 7 live queries, is ASV-448.) | S9 (2.11) | Translation. |
| 11.6.3 | The overall card uses 24 / 17 type (`PerfectionScreen.kt:253, 272`), not iOS's 17 / 12 / 28 (#194). | S9 | Layout. |
| 11.6.4 | Copy: the row "Golden Clock on Farm" (`PerfectionCategories.json:37`, iOS data) and the footnote "the Gold Clock" (`PerfectionScreen.kt:121-122`; also `Buildings.json:308`, `NextBestStep.kt:162`) (exit demo). | S9 (copy) | Two names for one building. |

### 11.7 Villagers

| # | Follow-up | Sprint | Why |
|---|---|---|---|
| 11.7.1 | The detail header breaks a long name mid-word (Sebastian; iOS does the same) and has no long-name test (`StardewDetailHeader.kt:133-137`) (#195). | S9 | Polish. |

### 11.8 Design system

| # | Follow-up | Sprint | Why |
|---|---|---|---|
| 11.8.3 | The hub's Cancel (`StardewShell.kt:305-323`) uses Body text with no 22 cap and no pressed alpha, unlike the Report button (`StardewReportButton.kt:61-63`) (#198). | S9 | Two bar buttons, two styles. |
| 11.8.4 | `StardewReportButton.kt:23, 88` imports `itemdetail.ItemDetailStrings` (a feature inside `ui/design`); its only label is the full "Report incorrect info" (no short Voice Control label as on iOS) (#198). | S9 (2.11) | Layering; accessibility. |
| 11.8.5 | `StardewHub`: `constraints.maxWidth` under an unbounded parent (`StardewHub.kt:51`); `place`, not `placeRelative` (`:61-62`, wrong side in RTL); the height rule relies on the caller's 8 dp padding, said only in an inline comment (`:57-59`), with no one-line, no-farm catalog case (#198, #200). | S9 (RTL, D9) | Wrong layout in RTL; fragile contract. |
| 11.8.6 | The museum detail bar is about 60 dp, not 44 (`MuseumDetailScreen.kt:146-151`); a long bundle title wraps where iOS clips (`BundleScreen.kt:171`; `StardewHub.kt:79` sets no `maxLines`) (#200). | S9 | Layout. |
| 11.8.8 | 25 of 26 `component_*` light / dark golden pairs are byte-identical (24 of 25 at sprint 5; sprint 6a's `component_player_switcher_*` pair is identical too, checked at the sprint-6a close) (only the backdrop differs; `ComponentScreenshotTest.kt:40-41` says iOS keeps one palette), so the dark goldens add no coverage (#193). | S9 | Drop or justify the duplicates. |

### 11.9 Tests

| # | Follow-up | Sprint | Why |
|---|---|---|---|
| 11.9.13 | Two sprint-5 exit-demo checks need a human on a device (agents fenced them, not asked): step 4, no Compare weapons cell is marked by colour alone (the screenshot `equipment-3-compare-galaxy-vs-lava.png` already shows the word "Best" and an outline on each best cell); step 9, the old app's screens are unchanged overall (D11). Also: step 7 could not show `eradication`/`claimed.*` persisting, because step 5 unticks it before the restart; a later demo plan should restart before unticking. **Sprint 6a (added at the close):** step 9's whole-screen judgement that the old app is unchanged (D11) also needs a human on a device; the emulator run checked only the named parts (old Crops and Edit Farms signs, the shared current farm; `docs/sprints/sprint-6a/demo/README.md`). The same human check stands for every later sprint's D11 step until S9 removes the old screens. | S9 (manual release check) / next demo plan | Evidence an agent cannot give. |

## 12. Sprint 6 plan

Found while planning sprint 6 (`grep "Mutex()" app/src/main/java` on `master` `83825602`).

| # | Follow-up | Sprint | Why |
|---|---|---|---|
| 12.1 | Write locks held per instance, not process-wide per farm and player (sprint-5 lesson): `quests/QuestsListModel.kt` (`writes`), `secretnotes/SecretNotesListModel.kt` (`writes`), `extras/BooksModels.kt`, `extras/RaccoonModels.kt`, `extras/FishPondModels.kt` (`writes`), `ui/villagers/FriendshipEdits.kt` (`FriendshipEditorEdits`' lock; see the sprint-6a note below). Move each onto a process-wide map keyed by farm id (and player id for a per-player domain), reading fresh inside it, with a two-thread test that fails without it. `monsters/EradicationProgress.kt` is ASV-445. **Sprint-6a close:** `equipment/EquipmentScreenSource.kt` was fixed by ASV-413 (#245, `lockFor` at `:107`); `perfection/PerfectionListModels.kt`'s `toggleLock` (`:215`) sits on an `object`, so it is already process-wide (one lock for every farm, coarse but not lossy) and is off this row; of the two `FriendshipEdits.kt` locks, `FriendshipTalkedToggles`' (`:29`) is redundant (`toggleTalked` is one Room transaction) and is removed by 13.3.2, not moved; only `FriendshipEditorEdits`' (`:55`) stays on this row. | S7 | Two screens of one farm on two tabs (each its own per-entry source, DECISIONS A18) can each take their own lock and lose a write. |

## 13. Sprint 6a follow-ups

From the sprint-6a PR reviews #205–#251 (PR number in brackets), the orchestrator's follow-up ledger and the sprint-6a close-out (headless exit demo, CI history). Every row was checked against `master` at `4a8b4969` (file:line as found there). Paths shorten `app/src/main/java/com/pickledgames/stardewvalleyguide/` to nothing and `app/src/test/java/com/pickledgames/stardewvalleyguide/` to `test/`. **S6b** rows land during sprint 6b; **S7** is the next plan; layout, copy, accessibility and polish rows wait for **S9** (alpha fence).

Already fixed by later sprint-6a merges, so not listed: the MasteryListScreenTest:149 flake (ASV-446); `SkillsScreenTest` null-safe reads and the `SkillPageScreen` KDoc (ASV-413); `VillagersFarmLineTest`, `NotesScreenTest:398` and the Villager detail golden wait (ASV-454); `CoopChromeTest`'s deadlock (ASV-453); `CropsText.goldPerDay` rounding to iOS's printf (ASV-423); the `setToggle` stored-value lock test and the calculator half of `testTheChipsAndThePlantingRowOpenTheirItems` (ASV-423); vanilla GuideData reads skipping `mergeLock` (`GuideData.kt:185`, ASV-409); iOS `testWithFixturesShownThePackIsOffered…` (ported in `FarmSettingsScreenTest.kt:68-71`, ASV-403); the `AppShellCoordinator:3017` citation in code and the `QuestsRows.kt:9` comment (ASV-412); `EquipmentScreenSource.toggle`'s per-source lock (ASV-413); the Fishing and crop-page golden thresholds (ASV-452; 11.9.9 removed). Fixed in the sprint-6a close-out PR itself: README decisions 8, 9 and 14, `MATRIX.md:36`, `docs/progress/LOG.md:45`, the DECISIONS A12 caller list, the ASV-443 ticket's citation, the ASV-447 ticket's ASV-006 citation, LANES' to-do link formats, and the ticket statuses and boxes (and `Layer: test` → `logic` in ASV-453 and ASV-454).

### 13.0 Before sprint 6b's ASV-462, 466, 470, 473 and 481 (high priority; owners: sprint-6b ASV-496 and ASV-497)

| # | Follow-up | Sprint | Why |
|---|---|---|---|
| 13.0.1 | **Done (ASV-496, #260; DECISIONS A20).** **Owner: sprint-6b ASV-496** (a Depends on of ASV-462, 466, 470, 473 and 481). Converge the viewed-player mechanisms into one, preferring the process-lived cold flow `coop.viewedPlayer(farmId)` for reads and `CoopPlayers.viewedPlayerId(farmId)` at write time: ASV-412's `ChecklistPlayer` (`checklists/ChecklistPlayer.kt:35`, `viewedOn` `:62`, `forWrite` `:65`); ASV-413's `CoopViewer` / `HeldCoopViewer` (`ui/shell/CoopViewer.kt:36, 57`); ASV-411's `VillagersDependencies` (`ui/villagers/VillagersNavGraph.kt:71`, `viewedPlayer` `:80`, `writePlayer` `:87`) and `TodayNavigatorHolder` (`ui/today/TodayRoute.kt:108-113`); the harvest calculator's private pair (`ui/crops/HarvestCalculatorScreen.kt:248-263`). All four already follow the rule on `4a8b4969` (pinned by `CoopChecklistsTest:377`, `CoopVillagersTest:336, 380`, `CoopSprintFiveTest:229`); ASV-496 converges them on one helper (`ChecklistPlayer`, generalised) and drops every read of the activity-scoped `ShellEnvironment.viewedPlayer` flow outside the switcher and the tab-pop watch (`TodayNavigatorHolder` stays for Today's navigator; only its viewed-player field goes). Fix with it the comments that still tell screens to re-key on the shell's `StateFlow` (`ui/shell/ShellEnvironment.kt:37`, `farm/CoopPlayers.kt:76-78`, `ui/shell/CoopScreens.kt:97`, `ui/checklists/ChecklistsCoop.kt:9-10`, `buildings/BuildingsProgress.kt:144`) (#244, #245, #246). The villager `= { playerId }` defaults moved to 13.3.4 (S7) at the review of #256, round 3. | Done (#260) | Not a live bug: the cost is four mechanisms for sprint 6b's screens to copy, two of which are right only because each route hands the activity-scoped flow in again (a holder keyed on that flow froze after recreation, #244's blocking finding), and comments that teach the old way. |
| 13.0.2 | **Done (ASV-497, #264).** **Owner: sprint-6b ASV-497** (`SkillsProgress.flipToggle`; ASV-462 and 466 depend on it; split from ASV-496 at the review of #256, round 3). Artisan and Tiller flip outside the lock: the harvest calculator's switches send `on = !state.artisan` / `!state.tiller` from the drawn state (`ui/crops/HarvestCalculatorScreen.kt:438-449` → `crops/HarvestCalculatorModel.kt:292, 295`), and `SkillsProgress.setToggle` writes that absolute value under `lockFor` (`skills/SkillsProgress.kt:128-134`). Two quick taps both send `on = true`, so the second is lost. Add a flip that reads the stored toggle under `lockFor` (as `SkillsProgress.toggle`, `:116`) with a two-thread test (#249). | Done (#264) | 6b's chain calculator and animal page write the same toggles (README decision 6); fix the one writer before it gains callers. |

### 13.1 Farms and shell

| # | Follow-up | Sprint | Why |
|---|---|---|---|
| 13.1.1 | Old screens are not told about farms made or deleted in the new shell: `repositories/FarmRepository.kt:366-393` `apply()` only updates farms already in its cache (`:370-371`); `farm/FarmStore.kt` `createFarm` (`:68-76`) and `deleteFarm` (`:96-104`) do not notify it. A tick on the old screens can then write under a deleted farm id (#209). | S7 | Old screens ship until S9 (D11); stray rows never cleaned up. |
| 13.1.2 | **Done (ASV-495, #257):** `FarmStore.deleteFarm` (`farm/FarmStore.kt:108-116` on `ad0a8318`) now hands the selection to the first remaining farm by name, then id (`FarmsListModel.ORDER`), as iOS. Was: deleting the current farm selected the primary farm (lowest id); iOS selects the first farm by name (#223). | Done | Parity (D1): a different farm is current after a delete. |
| 13.1.3 | Farm editor: Cancel calls `onBackPressed()` with no once-per-visit guard (`ui/farm/FarmEditorScreen.kt:78, 84`; only Submit uses `rememberToggleThenGoBack`, `:79`), so two quick taps leave the Farms list (the same plain pop on Import from Save is 14.2.1); the primary farm row offers TalkBack a long-press that does nothing (`ui/farm/FarmsScreen.kt:210-218`) (#223). | S7 | A double back; a dead accessibility action. |
| 13.1.4 | The farm-type menu uses `StardewMenuButton`'s fill look (`ui/farm/FarmEditorScreen.kt:175-183`), not iOS's leading-aligned row-glass button (#223). | S9 | Polish. |
| 13.1.5 | `FarmSettingsScreen.kt:641` builds the season name by hand (`season.raw.replaceFirstChar { … }`, used at `:271`) next to the `Season.displayName` member (`farm/FarmContext.kt:11`) (#248). | S7 | Copies of one rule drift (the 11.1.8 lesson). |
| 13.1.6 | Co-op roster: `PlayerRecord.progressPlayerId` maps only `host-<farmId>` to the host (`farm/PlayerRecord.kt:67-68`), where iOS treats any `isHost` record as the host and refuses a second host on rename; `FarmStore.toggleCompletedIf` returns `false` for a tombstoned row that stays completed (`farm/FarmStore.kt:199-214`, guard at `:228-230`; no caller today) (#214). | S7 (no 6b ticket owns `PlayerRecord.kt`; ASV-480 imports farmhands, not hosts) | Latent parity gap and a wrong return value. |
| 13.1.7 | The shell's tab-pop watch keys on the shell's `StateFlow` (`ui/shell/StardewShell.kt:286-287`), not `coop.viewedPlayer(farmId)`: a missed seed pops the other tabs on the first host-to-farmhand change, and a farm switch can emit up to three pairs; `ShellProgressKeys.onRead` (`:295-299`) is a public test hook (#237). | S7 (ASV-496 leaves the watch on the shell's flow) | A needless pop; test API in the module's surface. |
| 13.1.8 | `StardewShell.kt:603-610` (test route read-back) fills argument values before turning the first `&` into `?`, so a value containing `&` reads back wrong (#207). | S7 | Latent: no route asserts such a value today. |
| 13.1.9 | The three hand-written iOS JSON writers: `CoopRoster` keeps its own escaper (`farm/CoopRoster.kt:160-175`, `encode` `:42-46`) beside `IosJson.quote` (`notes/TrackerDomainIndex.kt:94-114`), and `Planting.encode` (`crops/Planting.kt:67-79`) builds its object by hand beside `IosJsonObject` (`notes/TodoStore.kt:294-298`) (#206, #208, #213). | S7 | A fix to escaping or key order in one copy misses the others and breaks byte parity with iOS (D10). |

### 13.2 Content packs

| # | Follow-up | Sprint | Why |
|---|---|---|---|
| 13.2.1 | Pack applier: `packs.applyCurrent()` runs inline in `ShellActivity`'s 1 s all-or-nothing start bound (`app/src/debug/…/ui/shell/ShellActivity.kt:140-152`), so a slow discovery drops the farm line and viewed-player seed from the first frame; `ContentPackApplier` has no lock and reads `farm.first()` outside its try (`ui/shell/ContentPackApplier.kt:38, 44-54`), so the start apply and the follower can land out of order and a Room failure throws through the step (the comment at `ShellActivity.kt:141` says it never throws); no test pins `applyCurrent` or `packs.start` (`:92, 142`) (#225). | S7 | Inert today (the only bundled pack is a hidden fixture); wrong once a real pack ships. |
| 13.2.2 | Today loads twice on a pack change: `today/TodayViewModel.kt:166-168` reloads on `packGeneration` and `:175` again on `combine(farm, viewedPlayer)` (#225). | S7 | Double work; the end state is right. |
| 13.2.3 | `ui/itemdetail/ItemLovedBy.kt:19-20` KDoc still says a pack villager draws a blank frame "until the initials avatar lands" (it has landed); `VillagerInitialsArt` uses `BoxWithConstraints` (`ui/villagers/VillagerArt.kt:70`), which throws on intrinsic measurement at a future unsized call site (#243). | S7 | A stale comment; a latent crash. |

### 13.3 Villagers

| # | Follow-up | Sprint | Why |
|---|---|---|---|
| 13.3.1 | `HeartEventsModel.toggle` decides the spouse-only rule from the drawn player (`villagers/HeartEventsModel.kt:213-216`) while it writes for the write player (#246). | S7 | Just after a player switch, a spouse-only event can be ticked for a player who is not that villager's spouse. |
| 13.3.2 | `FriendshipProgress.togglePartner` reads `currentSpouseId` then writes with no lock or transaction (`villagers/FriendshipProgress.kt:59-64`); `FriendshipTalkedToggles`' `Mutex` and KDoc are now redundant (`ui/villagers/FriendshipEdits.kt:22-33`; `toggleTalked` is one Room transaction) (#246). | S7 (with 12.1) | A double tap can leave a partner where iOS ends with none; dead lock code (LANES rule 2). |
| 13.3.3 | Perfection's Villagers grid builds `VillagersDependencies` without `farmName` (`ui/perfection/PerfectionRoutes.kt:107-114`), so its farm line draws one frame late (#246). | S7 | The 10.1.8 regression on that path. |
| 13.3.4 | Make the villager write player required: drop the `writePlayer = { playerId }` defaults at `villagers/FriendshipProgress.kt:39`, `HeartEventProgress.kt:25`, `FriendshipListModel.kt:383` and `HeartEventsModel.kt:278`, so a new caller cannot write for the player captured when the source was built. The screens already pass the write-time lookup (`ui/villagers/VillagersNavGraph.kt:94`, `FriendshipListModel.kt:385`, `HeartEventsModel.kt:280`). The read-only callers that would have to pass one too: `ui/villagers/ScheduleScreen.kt:112, 115`, `today/FarmTodayDataSource.kt:86-87`, `perfection/PerfectionTrackers.kt:215`, `perfection/PerfectionListModels.kt:130`, and about 70 test call sites (76 constructor calls in 23 test files on `ad0a8318`). Moved out of sprint-6b ASV-496 at the review of #256, round 3. | S7 | Latent, not live. Too large for ASV-496 (about 70 test edits), and `PerfectionTrackers.kt` is ASV-473's file in 6b (a cross-lane edit); a read-only caller could take a non-defaulted read-only constructor instead. |

### 13.4 Checklists (sprints 4 and 5)

| # | Follow-up | Sprint | Why |
|---|---|---|---|
| 13.4.1 | The Skills, Equipment and Achievements roots build their model in `remember(source, …)` on a `rememberCoroutineScope()` (`ui/skills/SkillsRootScreen.kt:80-81`, `ui/equipment/EquipmentRootScreen.kt:74-75`, `ui/achievements/AchievementsListScreen.kt:76-78`), so each player switch leaves the old model collecting until the root leaves (#245). | S7 | Leaked collectors per switch. |
| 13.4.2 | Writes read the source's own shared farm flow inside `NonCancellable` (`monsters/MonstersSource.kt:118`, `skills/SkillsSource.kt:123`, `equipment/EquipmentScreenSource.kt:85`, `perfection/PerfectionSource.kt:98, 104`, `achievements/AchievementsModels.kt:152`): a source cancelled before its first emission suspends the write for ever, and in Perfection it holds the global `toggleLock` (#245). | S7 | Low-probability hang that blocks every later Perfection tick. |
| 13.4.3 | The Achievements, Equipment and Monsters holders pass no `onFailure` to `CoopViewer.sourcePerPlayer` (`AchievementsRoutes.kt:115`, `EquipmentRoutes.kt:164`, `MonstersRoutes.kt` about `:117`), so a table that fails to load crashes through `viewModelScope` (`ui/shell/CoopViewer.kt:101`) instead of showing a failure row; no test pins Perfection's failure row for a lazily read table (#217, #245). | S7 | A crash where Perfection shows an error. |
| 13.4.4 | `rememberPerfectionSource` (`ui/perfection/PerfectionRoutes.kt:252-254`) has no caller, while KDocs (`:80`, `PerfectionScreen.kt:155`) still call it the read path; the stardrop status rule is written twice (`perfection/NextBestStep.kt:213-216`, `perfection/PerfectionCalculator.kt:316-318`) (#217). | S7 | Dead code that misleads; the suggestion and the count can disagree. |
| 13.4.5 | `ChecklistsNavGraph.kt:177` still calls the shopping list Checklists-only, and the ASV-330 bullet (`:220-223`) omits the per-tab `communityCenter/shopping` (`CommunityCenterRoutes.kt:42, 77`) (#224). | S7 | A KDoc that misleads the next routing change (A11). |
| 13.4.6 | Quest page "Add to to-do" reads `freshCatalog()` before its `try` (`quests/QuestDetailModel.kt:131`, try `:133-139`), so a failed read escapes where the bundle and item pages swallow it; `currentFarmTodoLink` lives in `itemdetail/ItemDetailViewModel.kt:387` (parameter `itemId`), so bundles (`BundleScreen.kt:127`) and quests (`QuestDetailScreen.kt:91`) import the item page's ViewModel (#240). | S7 | An uncaught failure; a feature depending on another's ViewModel. |
| 13.4.7 | `skills/SkillsProgress.kt:86` says "Returns the level now stored", wrong when the stored value is out of range (#218). | S7 | A comment that misleads. |

### 13.5 Crops

| # | Follow-up | Sprint | Why |
|---|---|---|---|
| 13.5.1 | The harvest calculator's steppers and the Agriculturist / Paddy switches compute from the drawn value (`ui/crops/HarvestCalculatorScreen.kt:549`, copied in at `:341, 355, 375`; switches `:379, 386`), so two quick taps give +1 instead of +2 or set one value twice; compute inside `actions.update { … }` (#249). | S7 | A lost second tap. |
| 13.5.2 | My plantings has a swipe-to-Remove iOS lacks (`ui/crops/PlantingsScreen.kt:218-247`, `SWIPE_REMOVE_TAG` `:303`); `ui.crops` imports the notes-internal `NotesPopupMenu` (`PlantingsScreen.kt:68`; defined `ui/notes/TodosScreen.kt:319`) and copies `NotesDeletable` (`TodosScreen.kt:244`) as `PlantingRemovable` (`:225`); move both into `ui/design` in one single-writer ticket (#251). | S7 | Parity (D1) and duplicated components. |
| 13.5.3 | A Crops fruit-tree row opens the tree page directly (`ui/crops/CropsScreen.kt:123`; KDoc `:78` notes the difference); iOS opens the fruit's item page with the tree as its "Crops details" (`CropsListViewController.swift:348-358`); needs an optional domain route on `item/{id}` (#229, #236). | S7 | Parity (D1): a different page order. |
| 13.5.4 | Latent data rules: `CropRow.sellPrice` (`crops/CropsRows.kt:50-51`) shows a quality's price even when its energy or health is missing, where iOS drops that quality (`PipelineRows.swift:43-44`); a fruit tree with no known season stays under All seasons (`crops/CropsListModel.kt:469-486`), where iOS drops the row (`PipelineRows.swift:237`), and `knownSeasons` re-sorts the table's order (`CropsRows.kt:33, 39`) (#216, #229). | S7 | Nothing shows wrong with the bundled tables today; a future table would. |
| 13.5.5 | The harvest calculator's route tests run only on the Farm tab (`test/ui/crops/HarvestCalculatorScreenTest.kt:129` default and every case) (#249). | S7 | A hard-coded tab would pass (LANES rule 5). |
| 13.5.6 | `StardewDetailHeader` has no name-above layout (iOS `nameAbove: true`, `ui/design/StardewDetailHeader.kt:97-118`), so the crop and fruit-tree pages keep the name beside the frame and long names (Sunflower, Powdermelon, Pomegranate) break mid-word at 360–412 dp (recorded as a deviation in ASV-421, line 38) (#236). | S9 | Layout. |

### 13.6 Notes and to-dos

| # | Follow-up | Sprint | Why |
|---|---|---|---|
| 13.6.1 | `TodosListModel` takes `today` straight from the farm (`notes/TodosListModel.kt:65`) while the rows wait on a re-query (`:60-62, 71, 74`), so the `combine` at `:185-188` can pair the old farm's to-dos with the new farm's day for one emission (hidden today because a farm switch pops the tab); `TrackerDomainIndex.ids()` has no `distinctUntilChanged` (`notes/TrackerDomainIndex.kt:36`; only `.first()` reads it today) (#215, #227). | S7 | A one-frame wrong grouping; needless redraws for a future collector (LANES rule 3). |

### 13.7 Design system

| # | Follow-up | Sprint | Why |
|---|---|---|---|
| 13.7.1 | `TrackerListRules.emptyState` returns null for a list with no rows and no plank (`ui/design/TrackerList.kt:113-127`), so `StardewTrackerList` (`:66, 85-91`) draws its header alone when it loads empty, against LANES rule 6; its KDoc (`:18-39`) does not warn. No screen hits it today (#221). | S7 | A future caller shows a bare header. |
| 13.7.2 | `StardewArt.kt:403-409` (`IDENTITY_FILTER` KDoc) says only tie pixels change, while 20 of ASV-452's 45 goldens moved ±1 at non-tie edges; every pre-scaled sprite now draws through a colour filter on devices (`:399`), off the GPU's draw-texture fast path, with no frame-time trace and no test that pins the filter (#241). | S7 | A wrong comment; an unmeasured device cost. |
| 13.7.3 | `ui/design/ItemSprite.kt:5-7` KDoc names 3 callers (Cooking, Community Center, Gifts); `ItemSprite` has 15 caller files across 8 features on `4a8b4969` (#248). | S7 | A stale comment. |

### 13.8 Tests and CI

| # | Follow-up | Sprint | Why |
|---|---|---|---|
| 13.8.1 | Fix the remaining known CI flakes (PROCESS "Known CI flakes"): `FarmsListModelTest` (`:123`, `:229`; three CI failures), `EquipmentScreenTest.tickingGalaxySword…` (`state()` at `:172` calls `fetchSemanticsNode()` inside `waitUntil` at `:223`; scroll timing under load), `FishPondsScreenTest.theCriteriaWalk…` (asserts `label(MY_PONDS_ROW)` at once, `:179`; `label()` at `:151-153`), `CommunityCenterScreenTest` (capture a signature first). Use null-safe reads and waits, as ASV-413 and ASV-454 did. | S7 (no 6b ticket owns these tests) | Each rerun hides a real race and costs a CI run. |
| 13.8.2 | `RoomTestDb` (`test/testing/RoomTestDb.kt:77-98`) does not check at teardown that the process-wide store locks are free (`TodoStore.lockFor`, `CoopPlayers.lockFor`, `PlantingsStore`, `SkillsProgress`, `EradicationProgress`, `EquipmentScreenSource`, `FarmSettingsModel.addLockFor`, and the global Perfection, gift and crafting locks); seven test classes wait by hand. Add an `after()` check over every `lockFor` map, failing the test that left one held (#227). | S7 | A test that leaves a lock held deadlocks a later test in the same JVM (#227 hung CI for 45 minutes). |
| 13.8.3 | No per-test or per-task timeout: no JUnit `Timeout` rule or `@Test(timeout)` anywhere, no `Test.timeout` in `app/build.gradle`; the only bound is the job's `timeout-minutes: 45` (`.github/workflows/android.yml:20`). Add a project-wide JUnit `Timeout` rule (base class or shared rule) and a Gradle `Test.timeout`. | S7 | One deadlocked test burns the whole CI job instead of failing with a stack trace. |
| 13.8.4 | `SearchPerformanceTest` holds wall-clock times to 100 ms (`test/search/SearchPerformanceTest.kt:163, 186, 195`; budgets `:250, 256`) and failed 1 of 3 local runs under load (#233); measure thread CPU time as ASV-335 did, or bound only on CI. | S7 | A timing test that flakes on a loaded machine. |
| 13.8.5 | Golden thresholds that predate ASV-452's deterministic scaling and are probably removable (each justified as nearest-neighbour ties): `TodayScreenshotTest.kt:173`, `TodaySectionsScreenshotTest.kt:172`, `CookingScreenshotTest.kt:145`, `MuseumScreenshotTest.kt:148`, `SearchResultsScreenshotTest.kt:53`, `ItemDetailScreenshotTest.kt:160, 167`, `HeartEventScreenshotTest.kt:120`, `VillagerDetailScreenshotTest.kt:307`, `BirthdaysScreenshotTest.kt:171`, `HeartEventsScreenshotTest.kt:181`, `ShellScreenshotTest.kt:168`, and `ComponentScreenshotTest.kt:250, 257, 260, 267` (the stats shots). Remove each and let Linux CI decide; plank art (`StardewPlank.kt:195-215`) is not pre-scaled and may still need slack (#241). | S7 | 16 thresholds across 12 files, each able to hide a small real change (LANES rule 4). |
| 13.8.6 | Co-op tests: `CoopSprintFiveTest` blocks without timeouts (`:134-136, 139-141, 156, 159`); `FarmSettingsScreenTest`'s `@After` (`:100-103`) does not wait for the co-op lock after "Remove Sam" (`:260`); `CoopChromeTest`'s roster-edits test removes Ben before reading rows (`:251-266`), so a stray completion under Ben's id is invisible, and `choose()` (`:151-158`) has no precondition and a default `viewing = id` that is wrong for the host; `ItemDetailScreenTest`'s bare `runBlocking` calls (`:356, 391, 426`) (#227, #245, #247). | `CoopSprintFiveTest`'s timeouts: done (ASV-496, #260; `withTimeout` at `test/ui/shell/CoopSprintFiveTest.kt:134-145` on `4a4f3a81`); the rest S7 (with 13.8.2) | A regression hangs instead of failing (ASV-453's lesson), or passes unseen. |
| 13.8.7 | Two test-shell helpers do one job: `test/ui/shell/ShellTestEnvironment.kt` (`:31, 55, 68`) and `test/ui/checklists/ChecklistsTestShell.kt` (`:29, 45`) (#245). | S7 | They drift. |

### 13.9 Docs

| # | Follow-up | Sprint | Why |
|---|---|---|---|
| 13.9.1 | **Done (ASV-496, #260: DECISIONS A20).** The co-op write rule is binding in README decision 9 (fixed at the close) but not in `docs/parity/DECISIONS.md`: record "reads key on `coop.viewedPlayer(farmId)`; writes call `CoopPlayers.viewedPlayerId(farmId)` at write time" as a DECISIONS row (#244). **Owner: sprint-6b ASV-496**, whose PR adds the row with the helper it ships (the 6b plan has merged, #204). | Done (#260) | The rule binds 6b's switcher tickets; DECISIONS is frozen outside planning. |
| 13.9.2 | `ui/shell/ContentPackApplierTest.kt:39-41` header does not say the iOS fixture-pack test is ported in `FarmSettingsScreenTest.kt:68-71` (#225). | S7 | Tidy. |
| 13.9.3 | `search/providers/ProgressSearchRows.kt:16` cites ASV-008 for the host's `""` player id; it is ASV-006 (`docs/sprints/sprint-1/ASV-006-farm-model-and-migration.md:17`) (#228). | S7 | A citation that sends the reader to the wrong ticket. |

## 14. Sprint 6b follow-ups

From the sprint-6b PR reviews #252–#291 (PR number in brackets), the orchestrator's follow-up ledger, the tickets' close-out notes and the sprint-6b close-out (emulator exit demo, CI history). Every row was checked against `master` at `4a4f3a81` (file:line as found there). Paths shorten as in section 13. **S7** is the next plan; layout, copy, accessibility and polish rows wait for **S9** (alpha fence). No code was changed for any row in the close-out PR.

Already fixed by later sprint-6b merges or in the close-out PR, so not listed: the "Coming soon until ASV-464" KDoc in `ui/machines/MachinesRootScreen.kt` (ASV-481); checked and accurate, so not listed: `ui/machines/MachineListScreen.kt:65` and `ChainCalculatorScreen.kt:74` ("no co-op item (ASV-481)": none, by design); the `SaveImportApplierTest.testAnApplyFiresNoCheckOffHooks` second-boundary flake (ASV-480, #289); ASV-487's iOS cites (`:252-265`, #291); ASV-472's AC wording, its "no co-op planner test" Decisions row and "over the list"; ASV-487's warnings line; the ticket statuses (`in review`, `review`, `done` set by ASV-494's implementer, all now `done`) and the two "Validate command green" boxes of ASV-469 and ASV-495 (CI evidence).

### 14.1 Save import

| # | Follow-up | Sprint | Why |
|---|---|---|---|
| 14.1.1 | No ceiling on a picked save's file size or item count: the reader bounds names, attributes and processing-instruction targets (`saveimport/SaveXmlReader.kt:24-25, 74, 107, 131, 136, 160-162`) and the collector's leaf depth (ASV-488), but not the bytes or the number of items, and heap grows about 5 to 21 times per byte of save in the reviews' measurements; an `OutOfMemoryError` is not caught as "Couldn't read the save" (#267, #286). Add a size and item ceiling with its own message, measured on the 10 MB fixture. | S7 | A very large or crafted file can crash the app instead of showing an error. |
| 14.1.2 | Android's Expat before 2.6.0 re-parses a large unfinished token on every buffer fill (CVE-2023-52425, quadratic time); the reader's threat-model KDoc (`saveimport/SaveXmlReader.kt`) does not name it, and no test times a single multi-megabyte attribute value or text node on device (#267). Record the Android versions affected and bound or time it. | S7 | A crafted save can stall the read on older Android versions. |
| 14.1.3 | The import's kill write does not take `EradicationProgress`'s process-wide lock (`monsters/EradicationProgress.kt:20, 33`; the import writes kills in `saveimport/SaveImportApplier.kt:248-252, 270` inside Room's transaction): a +1 step that read before the apply and writes after it can overwrite the imported count (recorded in ASV-485's Decisions; the apply's block cannot suspend to take the `Mutex`) (#287). | S7 | A kill count can be lost in a narrow race; the next import restores it (save is truth). |
| 14.1.4 | `CoopPlayers.addPlayer` checks the roster under its own `lockFor(farmId)` but outside Room's transaction (`farm/CoopPlayers.kt:139-143`, `rosterWrite` `:198-199`), while the import adds farmhands inside the transaction without that lock (`saveimport/SaveImportApplier.kt:168-187`, `CoopRoster.checkAdd` at `:183`); an Add Player racing an import can leave `CoopRoster.ROW_LIMIT` + 1 farmhands (`farm/CoopRoster.kt:24, 155`) (#289). | S7 | The roster can exceed its limit by one; reads cap at `ROW_LIMIT + 1` so nothing crashes. |
| 14.1.5 | Nine `ShippingCollection.json` rows carry `(UNSOURCED)…` ids (Carrot, Broccoli, Summer Squash, Powdermelon, Moss, Mystic Syrup, Dried Fruit, Dried Mushrooms, Smoked Fish), so no save id maps to them and shipping them never imports (`saveimport/SaveImportMapping.kt:252-253`); iOS has the same gap (ASV-477 close-out) (#281). | S7 (data) | Shipped progress for those nine items is never imported. |
| 14.1.6 | Farmhands are written whatever the category switches say (each farmhand has only its own switch; iOS the same), and the preview does not say so (#289). | S9 (copy) | A player who turns Fish off still gets each farmhand's fish. |
| 14.1.7 | Kotlin's `toIntOrNull` / `toLongOrNull` accept non-ASCII digits where Swift's `Int(_:)` does not: `saveimport/SaveFolderReader.kt:185, 225, 227`, `SaveProgressValues.kt:26, 127, 134-135`, `SaveImportMapping.kt:89, 343` (the collector's `swiftInt`, `SaveProgressCollector.kt:373`, is guarded by a regex); `trim()` also differs from Swift's on U+0085 (#262, #263). | S7 | A crafted save can be read where iOS refuses it. |
| 14.1.8 | Untested mapping rules: `resolvedItemId` over the merged (pack) item graph, and the cache reading `packGeneration` before the build (`saveimport/SaveImportMapping.kt`; ASV-477 Decisions) (#281). | S7 | A regression in either passes CI. |
| 14.1.9 | Unpinned save rules: the journal scrap cut-off (`saveimport/TrackerImportDiff.kt:85, 154`; the test uses 1004, `test/saveimport/FarmImportDiffTest.kt:607`; pin 999 and 1000, the `< 1000` cut-off); "the first `goldenWalnutsFound` wins" (`saveimport/SaveProgressCollector.kt:125`; mutation M12 survives; iOS the same gap) (#279, #280). | S7 | An off-by-one or a later-wins change passes CI. |
| 14.1.10 | Test tidy: the 10 MB generator is copied in `test/saveimport/SaveSnapshotPerformanceTest.kt:27-50` and `SaveImportHeaderPerformanceTest.kt:27-51` (move to `SaveFixtures.tenMegabyteFarm`); `SaveImportHeaderTest.kt:26` keeps its own `folderName` beside `SaveFixtures`' (#279). | S7 | Two copies drift. |
| 14.1.11 | `SECRET_NOTE_UNMAPPED_PREFIX` (`saveimport/TrackerImportDiff.kt:91`) and `REMIXED_BUNDLES_NOTE` (`CommunityCenterImportDiff.kt:12`) are English text that `SaveImportPreview` matches by prefix; when strings move into resources (2.11, D9) the match must move with them (#280). | S9 (with 2.11) | A translation would break the preview's matching. |
| 14.1.12 | The help text says "iPhone" on Android (`saveimport/SaveImportPreview.kt:460-484`: "Copy it to your iPhone…", "Files → On My iPhone → Stardew Valley"; `ui/saveimport/SaveImportHelpSheet.kt:33` notes it), ported verbatim under the alpha fence (#284, #290). | S9 (copy) | Wrong platform words in the help. |
| 14.1.13 | `SaveMonsterName.slug` (`saveimport/TrackerImportDiff.kt:56-74`) ports Swift's `isLetter || isNumber` as Java's categories (L*, Nd, Nl, No); the two can disagree on a few code points; record the divergence in its KDoc or a test (#280). | S7 | A monster name with an unusual character could slug differently from iOS. |
| 14.1.14 | Stale words: `saveimport/SaveFolderReader.kt:46, 82, 110` say the read takes "the host player's progress" (farmhands too since ASV-482); `test/saveimport/SaveImportModelTest.kt:221, 285` assert "no farmhands until ASV-487"; ASV-489's ticket (`:36, :52`) says only its own test pins the farmhand walnut rule (`CoopSaveRulesTest` pins it too) (#279, #282 notes). | S7 | Comments that mislead. |

### 14.2 Screens and navigation

| # | Follow-up | Sprint | Why |
|---|---|---|---|
| 14.2.1 | Import from Save's Cancel and Done pop with no once-per-visit guard: the model's `onFinished` (`saveimport/SaveImportModel.kt:541-551`) calls the route's plain `rememberGoBack` (`ui/saveimport/SaveImportRoutes.kt:45, 135-137`), as the farm editor's Cancel (13.1.3); a double tap during the exit fade pops twice (ASV-486 Decisions) (#290). The note and to-do editors' save and Delete are already guarded (`ui/notes/NoteEditorScreen.kt:43`, `TodoEditorScreen.kt:92`, `rememberToggleThenGoBack`). Route Cancel and Done through `rememberToggleThenGoBack` or one guarded go-back in `ui/design`. | S7 | A double tap leaves the screen beneath too. |
| 14.2.2 | `NotesEditorFrame` (`ui/notes/TodoEditorScreen.kt:184`, scroll at `:198`), shared by the to-do, note and animal editors, was reported to reset its scroll on rotation (review of #276); confirm on device and fix in the one frame. | S7 | A long form jumps to the top on rotation. |

### 14.3 Machines, animals and buildings

| # | Follow-up | Sprint | Why |
|---|---|---|---|
| 14.3.1 | Of the 67 `(BC)` items in `Items.json`, only Keg (`(BC)12`) has a `spriteKey`, so every other machine row and page draws no art; iOS has the same data gap (#261). | S7 (data) | Missing art on the Machines screens. |
| 14.3.2 | `buildings/BuildingsListModel.kt:62` calls its `scope` "the screen's own scope (A14)"; the list's model is built on the holder's `viewModelScope` (`ui/buildings/BuildingsRoutes.kt:126`) (#282 note). | S7 | A comment that misleads. |
| 14.3.3 | Stale KDocs after ASV-481 and ASV-468: `ui/animals/AnimalPageScreen.kt:75, 129` ("No co-op item until ASV-481": none, by design); `ui/animals/AnimalRosterScreen.kt:73` (the reason is iOS's root-only `coopScoped`, not only A20); `animals/AnimalEditorModel.kt:13` and `animals/AnimalDetailModel.kt:111` (the models no longer "leave": the screens go back through `rememberToggleThenGoBack`, `onDone` / `onRemoved` are test-only); `test/ui/crops/HarvestCalculatorScreenTest.kt:363` and `test/ui/animals/AnimalsScreenTest.kt:330` ("Coming soon until ASV-464 / ASV-468") (#276, #282). | S7 | Comments that mislead. |
| 14.3.4 | `secretnotes/SecretNotesProgress.kt:37` says "the only writers are the two boxes"; the import writes `secretNote` too (ASV-485 close-out) (#287). | S7 | A comment that misleads the next lock change. |
| 14.3.5 | Perfection's Buildings rows: `perfection/PerfectionCalculator.kt:105` KDoc still says "8 of 11 categories" (now 10 of 11); `PerfectionTrackersTest` has no `completed = false` building row case and names `bigCoop` / `coop` loosely; no `nextStep` test for the Golden Clock route (`perfection/NextBestStep.kt:90, 162`); `ui/buildings/BuildingsRoutes.kt:42` does not say Perfection pushes the list (#273). | S7 | Gaps that let a regression through; a stale count. |
| 14.3.6 | Upgrade planner tests: pin the per-visit model scope (the holder's job children), a screen-level LANES rule-6 test with a blocked `room.io`, and a material opened off the Farm tab (#272). | S7 | Untested screen rules. |
| 14.3.7 | Upgrade planner polish: the planner's private `PlannerFactCard` and the upgrade page's facts card are two copies (ASV-472 Decisions); the planner's list rebuilds with a flash on Back (#272). | S9 | Polish and one shared card. |
| 14.3.8 | `AnimalsScreenTest` hardening: a tap test for the chores "nothing matches" state; the 44 dp checks on three rows and the chores sheet; the wait before `label(entryRow(hen))` (`test/ui/animals/AnimalsScreenTest.kt:488-489`) must wait for the label itself (#275). | S7 | A flaky or missing check. |

### 14.8 Tests and CI

| # | Follow-up | Sprint | Why |
|---|---|---|---|
| 14.8.1 | `MachinesScreenTest.theRenderedPageShowsOwnedAndTheRecipes` taps `MachinePageMetric.OPEN_TAG` at once after `back()` (`test/ui/machines/MachinesScreenTest.kt:369-370`); wait for the node first. Listed in PROCESS "Known CI flakes" (#274). | S7 | A cold-run flake. |
| 14.8.2 | `test/ui/checklists/CoopChecklistsTest.kt` blocks with bare `runBlocking` and no timeout (`:135, 138, 143, 146`) (ledger, after #244). | S7 (with 13.8.3) | A regression hangs instead of failing. |
| 14.8.3 | `test/ui/shell/CoopSprintFiveTest.kt:234` (`aSwitchAfterTheShellIsRebuilt_followsTheNewShellsViewedPlayer`) checks only a read after the shell is rebuilt; add a write after the rebuild that lands on the viewed player (#260). | S7 | The write half of A20 after recreation is unpinned. |

### 14.9 Docs

| # | Follow-up | Sprint | Why |
|---|---|---|---|
| 14.9.1 | DECISIONS A12's caller list lacks the animal editor's Save (`ui/animals/AnimalEditorScreen.kt:108`) and the entry page's "Remove animal" (`ui/animals/AnimalPageScreen.kt:158`), both through `rememberToggleThenGoBack` (ASV-468 close-out) (#276). | S7 | The binding list is incomplete. |
