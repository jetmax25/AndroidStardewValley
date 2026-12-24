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

**Sprint 7 plan (2026-12-10).** Sprint 7 is split into 7a and 7b (`docs/sprints/sprint-7a/README.md`, decision 1). Every row marked **S7** is pulled into a sprint-7a ticket and removed here: 5.8 (ASV-501), 5.11 (ASV-524), 8.3.1 (ASV-517), 8.3.2 (ASV-517), 12.1 (ASV-533, 535), 13.1.1 (ASV-532), 13.1.3 (ASV-543), 13.1.5 (ASV-532), 13.1.6 (ASV-532), 13.1.7 (ASV-547), 13.1.8 (ASV-547), 13.1.9 (ASV-542), 13.2.1 (ASV-544), 13.2.2 (ASV-544), 13.2.3 (ASV-544), 13.3.1 (ASV-533), 13.3.2 (ASV-533), 13.3.3 (ASV-536), 13.3.4 (ASV-534), 13.4.1 (ASV-537), 13.4.2 (ASV-537), 13.4.3 (ASV-537, 536), 13.4.4 (ASV-536), 13.4.5 (ASV-538), 13.4.6 (ASV-538), 13.4.7 (ASV-537), 13.5.1 (ASV-539), 13.5.2 (ASV-541), 13.5.3 (ASV-540), 13.5.4 (ASV-540), 13.5.5 (ASV-539), 13.6.1 (ASV-542), 13.7.1 (ASV-546), 13.7.2 (ASV-546), 13.7.3 (ASV-546), 13.8.1 (ASV-530), 13.8.2 (ASV-525, split from ASV-531 at the gate review), 13.8.3 (ASV-531), 13.8.4 (ASV-530), 13.8.5 (ASV-546), 13.8.6 (ASV-531), 13.8.7 (ASV-531), 13.9.2 (ASV-544), 13.9.3 (ASV-544), 14.1.1 (ASV-548), 14.1.2 (ASV-548), 14.1.3 (ASV-549), 14.1.4 (ASV-549), 14.1.7 (ASV-549), 14.1.8 (ASV-549), 14.1.9 (ASV-549), 14.1.10 (ASV-548), 14.1.13 (ASV-549), 14.1.14 (ASV-549), 14.2.1 (ASV-543), 14.2.2 (ASV-541), 14.3.2 (ASV-545), 14.3.3 (ASV-545, 539), 14.3.4 (ASV-535), 14.3.5 (ASV-536, 545), 14.3.6 (ASV-545), 14.3.8 (ASV-545), 14.8.1 (ASV-530), 14.8.2 (ASV-531), 14.8.3 (ASV-547), 14.9.1 (ASV-545). 14.1.5 and 14.3.1 stay, re-targeted to the S9 catch-up pass: iOS at `034ccf35` has the same data, and the tables are never hand-edited (DECISIONS A1; sprint-7a README decision 9). Rows still marked **S2** or **S4** (carried since sprints 1–4) are not pulled and carry to the S8 plan.

**Sprint 8 close (2026-12-24).** All 29 sprint-8 tickets merged (#380 to #410, without #390 and #407). Done and removed, each checked in the code at `1ad5115c`: 5.9 (ASV-605), 5.10 and 17.2 (ASV-608), 8.3.6 (ASV-603), 10.5.1 (ASV-603, 606), 15.10, 15.24 and 16.4.4 (ASV-634), 15.12 and 15.13 (ASV-633), 15.17 (ASV-605; its rotation note is a cut-over device check, ASV-683), 15.20, 16.4.1 and 16.4.2 (ASV-631), 16.1.1, 16.3.4 and 16.3.7 (ASV-630), 16.4.3 (ASV-632), 17.3 (ASV-601: matches iOS). 17.1 stays open. Other rows still tagged S8 had no sprint-8 ticket ([sprint-8/BACKLOG-TRIAGE.md](sprint-8/BACKLOG-TRIAGE.md)) and carry to the next plan. Section 18 holds the sprint-8 follow-ups; ASV-693 takes them, except 18.1.2 (ASV-682) and 18.1.4 (ASV-685).

## 2. Components and art

| # | Follow-up | Sprint | Why |
|---|---|---|---|
| 2.2 | Art cache: art draws one frame late on first composition. | S2 | Visible pop-in on every first screen. |
| 2.4 | Art cache: `clear()` is not wired to `onTrimMemory` (the backdrop cache is, since ASV-108; the art cache is not). | S2 | The cache never shrinks under memory pressure. |
| 2.5 | Sprite export: carry the iOS "template" rendering flag (11 imagesets; an allow-list stands in meanwhile). | S2 | The allow-list drifts silently when iOS adds a template image. |
| 2.6 | Sprite export: exclude the ad and marketing imagesets. | S2 | Dead weight in the APK; Android never shows them. |
| 2.7 | Repoint the 22 old drawables named directly in layouts (`item_gold`, `season_*`, `splash_bg` …) to `sv_*`. | S9 (cut-over) | Last old-art references; lets the old files be deleted. |
| 2.8 | Refresh the stale lint-baseline entries (about 1,516) for deleted drawables. | S2 | Stale entries hide nothing today but bloat the baseline and mask real drift. |
| 2.10 | ASV-009 gaps still open: the toggle row `StardewToggleRow` (`docs/design-system/ANDROID.md:197`, "Later"; its own row since sprint 7a, 15.5), and the `stats`, `leading`, `centeredLines` and `value` row variants of `StardewRow` (`ANDROID.md:162`). | S4 (as screens need them) | Each lands with the first screen that uses it. |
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
| 8.3.3 | Feedback and item strings into one strings file (#57). | S9 **(S1 2.11)** | Translation (D9). |
| 8.3.4 | `TablePrice` museum fallback is untested; the recipe rows filter (cooking + full stats) differs from iOS (#61). | S4 | Prices and recipe rows on the item page can drift silently. |
| 8.3.5 | The item screen is blank until the first status emission (#81). | S4 | A visible empty frame on every item open. |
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

All rows pulled into sprint 7a (see the "Sprint 7 plan" note at the top).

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
| 13.1.2 | **Done (ASV-495, #257):** `FarmStore.deleteFarm` (`farm/FarmStore.kt:108-116` on `ad0a8318`) now hands the selection to the first remaining farm by name, then id (`FarmsListModel.ORDER`), as iOS. Was: deleting the current farm selected the primary farm (lowest id); iOS selects the first farm by name (#223). | Done | Parity (D1): a different farm is current after a delete. |
| 13.1.4 | The farm-type menu uses `StardewMenuButton`'s fill look (`ui/farm/FarmEditorScreen.kt:175-183`), not iOS's leading-aligned row-glass button (#223). | S9 | Polish. |

### 13.2 Content packs

All rows pulled into sprint 7a (see the "Sprint 7 plan" note at the top).

### 13.3 Villagers

All rows pulled into sprint 7a (see the "Sprint 7 plan" note at the top).

### 13.4 Checklists (sprints 4 and 5)

All rows pulled into sprint 7a (see the "Sprint 7 plan" note at the top).

### 13.5 Crops

| # | Follow-up | Sprint | Why |
|---|---|---|---|
| 13.5.6 | `StardewDetailHeader` has no name-above layout (iOS `nameAbove: true`, `ui/design/StardewDetailHeader.kt:97-118`), so the crop and fruit-tree pages keep the name beside the frame and long names (Sunflower, Powdermelon, Pomegranate) break mid-word at 360–412 dp (recorded as a deviation in ASV-421, line 38) (#236). | S9 | Layout. |

### 13.6 Notes and to-dos

All rows pulled into sprint 7a (see the "Sprint 7 plan" note at the top).

### 13.7 Design system

All rows pulled into sprint 7a (see the "Sprint 7 plan" note at the top).

### 13.8 Tests and CI

All rows pulled into sprint 7a (see the "Sprint 7 plan" note at the top).

### 13.9 Docs

| # | Follow-up | Sprint | Why |
|---|---|---|---|
| 13.9.1 | **Done (ASV-496, #260: DECISIONS A20).** The co-op write rule is binding in README decision 9 (fixed at the close) but not in `docs/parity/DECISIONS.md`: record "reads key on `coop.viewedPlayer(farmId)`; writes call `CoopPlayers.viewedPlayerId(farmId)` at write time" as a DECISIONS row (#244). **Owner: sprint-6b ASV-496**, whose PR adds the row with the helper it ships (the 6b plan has merged, #204). | Done (#260) | The rule binds 6b's switcher tickets; DECISIONS is frozen outside planning. |

## 14. Sprint 6b follow-ups

From the sprint-6b PR reviews #252–#291 (PR number in brackets), the orchestrator's follow-up ledger, the tickets' close-out notes and the sprint-6b close-out (emulator exit demo, CI history). Every row was checked against `master` at `4a4f3a81` (file:line as found there). Paths shorten as in section 13. **S7** is the next plan; layout, copy, accessibility and polish rows wait for **S9** (alpha fence). No code was changed for any row in the close-out PR.

Already fixed by later sprint-6b merges or in the close-out PR, so not listed: the "Coming soon until ASV-464" KDoc in `ui/machines/MachinesRootScreen.kt` (ASV-481); checked and accurate, so not listed: `ui/machines/MachineListScreen.kt:65` and `ChainCalculatorScreen.kt:74` ("no co-op item (ASV-481)": none, by design); the `SaveImportApplierTest.testAnApplyFiresNoCheckOffHooks` second-boundary flake (ASV-480, #289); ASV-487's iOS cites (`:252-265`, #291); ASV-472's AC wording, its "no co-op planner test" Decisions row and "over the list"; ASV-487's warnings line; the ticket statuses (`in review`, `review`, `done` set by ASV-494's implementer, all now `done`) and the two "Validate command green" boxes of ASV-469 and ASV-495 (CI evidence).

### 14.1 Save import

| # | Follow-up | Sprint | Why |
|---|---|---|---|
| 14.1.5 | Nine `ShippingCollection.json` rows carry `(UNSOURCED)…` ids (Carrot, Broccoli, Summer Squash, Powdermelon, Moss, Mystic Syrup, Dried Fruit, Dried Mushrooms, Smoked Fish), so no save id maps to them and shipping them never imports (`saveimport/SaveImportMapping.kt:252-253`); iOS has the same gap (ASV-477 close-out) (#281). | S9 (catch-up; iOS `034ccf35` has the same data byte for byte, sprint-7a README decision 9) | Shipped progress for those nine items is never imported. |
| 14.1.6 | Farmhands are written whatever the category switches say (each farmhand has only its own switch; iOS the same), and the preview does not say so (#289). | S9 (copy) | A player who turns Fish off still gets each farmhand's fish. |
| 14.1.11 | `SECRET_NOTE_UNMAPPED_PREFIX` (`saveimport/TrackerImportDiff.kt:91`) and `REMIXED_BUNDLES_NOTE` (`CommunityCenterImportDiff.kt:12`) are English text that `SaveImportPreview` matches by prefix; when strings move into resources (2.11, D9) the match must move with them (#280). | S9 (with 2.11) | A translation would break the preview's matching. |
| 14.1.12 | The help text says "iPhone" on Android (`saveimport/SaveImportPreview.kt:460-484`: "Copy it to your iPhone…", "Files → On My iPhone → Stardew Valley"; `ui/saveimport/SaveImportHelpSheet.kt:33` notes it), ported verbatim under the alpha fence (#284, #290). | S9 (copy) | Wrong platform words in the help. |

### 14.2 Screens and navigation

All rows pulled into sprint 7a (see the "Sprint 7 plan" note at the top).

### 14.3 Machines, animals and buildings

| # | Follow-up | Sprint | Why |
|---|---|---|---|
| 14.3.1 | Of the 67 `(BC)` items in `Items.json`, only Keg (`(BC)12`) has a `spriteKey`, so every other machine row and page draws no art; iOS has the same data gap (#261). | S9 (catch-up; iOS `034ccf35` has the same data byte for byte, sprint-7a README decision 9) | Missing art on the Machines screens. |
| 14.3.7 | Upgrade planner polish: the planner's private `PlannerFactCard` and the upgrade page's facts card are two copies (ASV-472 Decisions); the planner's list rebuilds with a flash on Back (#272). | S9 | Polish and one shared card. |

### 14.8 Tests and CI

All rows pulled into sprint 7a (see the "Sprint 7 plan" note at the top).

### 14.9 Docs

All rows pulled into sprint 7a (see the "Sprint 7 plan" note at the top).

## 15. Sprint 7 plan rows

Rows found while planning and gating sprint 7. ASV-531 added 15.2 and 15.3; ASV-525 adds its teardown allow-list rows here (one per entry, from the next free number, 15.4 onward; it added none); ASV-550 added 15.4. 15.5–15.30 are sprint-7a follow-ups from the PR reviews #294–#336 and the orchestrator's ledger, added by the sprint-7a close-out (part 1), each checked against `master` `65544625` (source PR in brackets). 15.31–15.35 are added by the sprint-7a close-out (part 2); their line numbers, and 15.6's `PrizeShopSection.kt` ones, are as of that close-out's own tree (PR #342), not `master` `61fb1fa8`. 15.36 is from the sprint-7a exit demo, checked against `e764b9e3`. Layout, copy, accessibility and polish rows wait for **S9** (alpha fence).

| # | Item | Sprint | Why |
|---|---|---|---|
| 15.1 | Today and the Map each build the schedule variant and resolver from the same inputs (`today/FarmTodayDataSource.kt` `scheduleResolver` / `scheduledVillagers`; sprint-7a ASV-522's `map/MapPlaces.kt`). iOS keeps one helper, `scheduleVariant(on:)` (defined at `AppShellCoordinator.swift:2693`; Today calls it at `AppShellTodayDataSource.swift:107`; SVG-412 G5). Extract one shared helper and call it from both. | S9 (catch-up) | Two copies of one rule drift; extracting it in sprint 7 would edit `FarmTodayDataSource.kt` outside the Map lane while the lanes run in parallel (ASV-522 Decisions). |
| 15.2 | Test files still build a `ShellEnvironment` directly. ASV-531 made one builder (`buildTestShellEnvironment`, `test/…/ui/shell/ShellTestEnvironment.kt`) the only construction in the two test-shell helpers, but `grep -rnE "(^\|[^A-Za-z_])ShellEnvironment\(" app/src/test` finds 59 direct constructions in 41 other test files besides it (on ASV-531's head), 9 of them in files ASV-531 edited for other reasons (`CoopChromeTest`, `CoopChecklistsTest` ×3, `FarmSettingsScreenTest`, `ItemDetailScreenTest` ×4), left as they were so its scope stayed the helpers. Still duplicated across those sites: the viewed-player default (`coop?.viewedPlayer() ?: MutableStateFlow(ProgressScope.HOST)`), the fixed `MutableStateFlow(HOST)` flow, two `CompositionLocalProvider(LocalShellEnvironment …)` wrappers (`WithShellEnvironment`, `WithTestShell`) and two no-op feedback composers (`FeedbackComposer(NoMail)`, `TestShell.composer`). Move each file onto `shellTestEnvironment`, `liveShellEnvironment` or the builder when its owning ticket next edits it, then fold the duplicates into the builder. | S9 (catch-up) | ASV-531's fixed file list and "no call site changes" left the other files to their owners; editing 41 test files would collide with most sprint-7 tickets. |
| 15.3 | When `testDebugUnitTest` fails on Gradle's task `timeout` (16 min, `app/build.gradle`, ASV-531) and no test's system-err holds a `TestWatchdog:` dump, the suite has simply grown: re-measure the task's duration on three recent master CI runs and raise the bound to about 1.5 × the slowest (and keep it under the job's 45 minutes). A timeout **with** a dump is a hang: fix that test. | when it fires | ASV-531 set the bound from today's durations (9m15s to 10m37s); the suite grows every sprint. |
| 15.4 | `FarmRepository.getSelectedFarm()` reads the cache off the main thread (ASV-550, review of #330). `CommunityCenterFragment.kt:142-148`, `FishingFragment.kt:200-206` and `MuseumFragment.kt:142-148` run `Single.zip(farmRepository.getSelectedFarm(), …).subscribeOn(Schedulers.io())`, so its indexed lookup (`repositories/FarmRepository.kt:183-200`) reads the live `farms` list and `selectedFarmIndex` on io while an ASV-532 refresh changes them on the main thread (`apply` appends, `:436`; re-indexes, `:442`; `removeDeleted` removes, `:478`). Also `getFarms()` hands out the live mutable cache (`:312`, `:317`). Fix: do the lookup on the main scheduler, or snapshot the index and the list together on main; and return `farms.toList()` from `getFarms()`, or document that the list may be read only on the main thread. With a two-thread gated test. | S8 | A rare `IndexOutOfBoundsException` (no error handler) or the wrong farm on the old checklist screens; reachable from the debug `ShellActivity` only today. Not the cause of the ASV-550 flake. |
| 15.5 | Design kit: no `StardewToggleRow` in `ui/design` (the toggle-row half of 2.10; `docs/design-system/ANDROID.md` still lists it as "Later"). Screens draw iOS's toggle row (`StardewToggleRowCell`) each their own way: More's private `SoundToggleRow` (`ui/more/MoreScreen.kt:193`, ASV-518), Farm Settings' `SettingsSwitch` over `StardewSwitch` (`ui/farm/FarmSettingsScreen.kt:356`), the to-do editor's due-date `StardewSwitch` (`ui/notes/TodoEditorScreen.kt`). Fix: add `StardewToggleRow` (a port of iOS `StardewToggleRowCell` at `034ccf35`), move every `StardewSwitch` caller that ports a toggle row onto it, and take the toggle row out of 2.10 (review of #325, N1). | S9 (catch-up, with 2.10) | One iOS component, several local copies that drift. |
| 15.6 | Design kit: no card-less `StardewStepperRow`. `StardewStepperCard` (`ui/design/StardewFactCard.kt:92`) always draws its card, so two steppers are hand-built beside it: the Shops time stepper (`ShopsTimeStepper`, `ui/shops/ShopsListScreen.kt:168`, ASV-513) and the prize-shop "I have N" stepper (`PrizeShopStepperRow`, `ui/calendar/PrizeShopSection.kt:245`, ASV-509). They already differ: both rows' `setProgress` (prize `:260`, Shops `ShopsListScreen.kt:185`) returns true at a bound where nothing changes, while the card's (`StardewFactCard.kt:112`) returns false when it cannot step (S7a close-out, part 2). Sprint 7b added a fifth copy of the − / + button, the Skull Cavern's `StepButton` (`ui/caveguide/SkullCavernScreen.kt:465`, ASV-574; beside `StepperCardButton`, `PrizeShopStepButton`, `TimeStepButton` and the hearts stepper's), to be moved onto the same kit piece. Fix: split a card-less `StardewStepperRow` out of `StardewStepperCard` (the card wraps it), one `setProgress` rule for all three, and move the Shops time and prize-shop steppers onto it (review of #335). | S9 (catch-up) | The stepper copies (the card, the Shops and prize-shop rows, and the Skull Cavern button); their TalkBack actions, `setProgress` answer and never-disable rule (iOS; #335's D1) drift. |
| 15.7 | Design kit: no opaque `StardewAlert`. The feedback "Email Not Available" alert (`FeedbackAlertHost`, `feedback/FeedbackComposer.kt:163`, ASV-517) and More's "Privacy Options Unavailable" alert (`PrivacyAlert`, `ui/more/MoreScreen.kt:266`, ASV-519) are each a dialog of their own; a tap outside dismisses them, which iOS's `.alert` (`UIAlertController`) never does (logged at the delta review of #313). The Mines prep checklist's "add a line" prompt (`ui/caveguide/PrepChecklistScreen.kt:374`, ASV-571) is another of the five hand-built `Dialog(` sites (also `ui/farm/FarmSettingsScreen.kt:508`, `ui/monsters/KillGoalsScreen.kt:437`); its field is not focused on open and the dialog has no `imePadding`. Also: neither alert scrolls when large text in landscape makes it taller than the window; `test/…/feedback/FeedbackAlertScreenshotTest.kt:21` says "hairline separators" (check against the drawn separators when this moves); and the exit demo has no step for the alert's mail case (Gmail's To shows the address once) (reviews of #313, #331). Fix: one `StardewAlert` in `ui/design` (opaque, title, message, stacked actions, no outside-tap dismiss, scrolls when taller than the window), and both alerts on it. | S9 (catch-up; polish) | Two alert copies, and both close on a stray tap where iOS's stay open. |
| 15.8 | iOS's item-missing fallback is not ported: when an item page's id is not in the item table, iOS shows the detail in place (`AppShellCoordinator.swift:2433` at `034ccf35`); Android's `openItem` routes push the item page whatever the id (the crop rows' links too) (review of #329). Fix: port the fallback where `openItem` and `CropsRoutes.fruitItem` resolve the id, with a route test for an unknown id. | S8 | Latent: every shipped link carries a known id today. |
| 15.9 | Save import reads two character classes as Java does, not as Swift: `saveimport/SaveImportMapping.kt:346-347` (`QUALITY_IN_PARENS`, `QUALITY_WORDS`) use `\s`, which is ASCII-only in Java (iOS matches Unicode whitespace), and `saveimport/SaveImportPreview.kt:431` splits camel-case ids with `Character.isLetter` where iOS tests the Alphabetic property (review of #323). Fix: `(?U)` (or `\p{IsWhite_Space}`) in the two regexes and `Character.isAlphabetic` in the preview, each with a test on a non-ASCII case. The Mines prep checklist also trims an added line with Kotlin `trim()` (`caveguide/MinesPrepChecklist.kt:99`), whose whitespace set differs from Swift's (ASV-590 close-out): compare the two and match iOS. | S8 | A save string with a non-breaking space or a letter-like mark maps or reads differently from iOS. |
| 15.11 | A villager page's "Show on map" link is resolved again on every visit (`ui/villagers/VillagersNavGraph.kt:160-170`: `showOnMap` builds `MapPlaces(…).villagerMapFocus(villagerId)` on each call), while iOS resolves it once in `viewDidLoad`; it is also not keyed on the viewed player (unreachable today: the 9:00 AM place does not depend on the player) (reviews of #333). Fix: resolve it once per back-stack entry in a per-entry holder (A22), keyed on the farm and the viewed player. | S8 | Repeated table reads; a later rule that reads the player would show a stale link. |
| 15.14 | No golden for an item page's "Show on map" link under the name-beside header (a forage item whose name sits beside its frame: Spring Onion, Leek) (review of #333, optional). Fix: one golden. | S9 | The link's layout under that header is unpinned. |
| 15.15 | Calendar: a day cell's icon flow starts each wrapped line at the cell's leading edge, where iOS `CalendarIconFlow` aligns a wrapped line's start differently (review of #334). Fix: compare with `CalendarIconFlow` at `034ccf35`, match it, and add a golden of a day with more icons than fit on one line. | S9 (polish) | A crowded day's icons sit differently from iOS. |
| 15.16 | Calendar: a day cell does not dim while pressed, as iOS's cell does (review of #334). Fix: the pressed alpha on the cell. | S9 (polish) | Missing press feedback. |
| 15.18 | `farm/FarmsListModel.kt:59` combines `store.farms()` with `store.currentFarmId()`, two separate flows, so for one emission the list can mark the old current farm after a switch (review of #296). Fix: take the current id from the same `farms()` emission (one read), with a test that checks every emission, not only the last. | S8 (low) | A one-frame wrong "Current" mark; no write follows it. |
| 15.19 | Owner of PROCESS "Known CI flakes" `CommunityCenterScreenTest` (no signature captured yet). The entry cited 13.8.1, which ASV-530 closed (#296) without a captured failure (review of #296). When it next fails, capture the signature and fix the test; then drop the entry. | when it fires | A known-flake entry needs a live backlog row (PROCESS). |
| 15.21 | Perfection's stardrop input mapping is written twice: `perfection/CoopPerfection.kt:78-79` and `perfection/PerfectionListModels.kt:113` each call `StardropProgress.status(row, ticked, museum?.completed ?: 0, museum?.total ?: 0, allFishCaught)` from their own reads (review of #303). Fix: one companion function both call. | S8 | Two copies of one rule drift. |
| 15.22 | `FriendshipProgress.setSpouse` (`villagers/FriendshipProgress.kt:62`) takes the farm's lock, but no test fails without it: Room's callbacks cannot hold the write window open for a gate (review of #299). Fix: a gate seam inside the locked section (as ASV-537's hooks) and a two-writer test. | S8 | DECISIONS A14: a lock needs a test that fails without it. |
| 15.23 | Content packs and shell, from the review of #305: `ui/itemdetail/ItemLovedBy.kt:21` cites `AppShellContentPacks.swift:16-17` (the reviewer found `:17-18`); mutation M5 (the main-looper hop) is not pinned (it needs a real main looper); the `ContentPackApplierTest` race test (about `:257`) has no positive assert before `gate.complete`; `ui/villagers/VillagerArt.kt:85`'s probe fires outside `side?.let` (it reports a draw that has not happened yet); R3–R6 of ASV-544 are untested; a KDoc's W → X → Y → X ordering claim is stronger than its test; the debug `ShellActivity`'s first-farm `launch` (about `:143`) lets an `Error` crash the activity; `ContentPackApplier`'s `setActivePacks` seam (`ui/shell/ContentPackApplier.kt:44`) is not `@VisibleForTesting`. | S8 | Unpinned rules and small doc errors in the pack and shell code. |
| 15.25 | `saveimport/SaveProgressCollector.kt:67` allocates every item's `paths` map whether or not the item is kept, while the per-player kept-entry ceiling (ASV-548, 650 000) counts an item as one entry (review of #306). Fix: allocate `paths` only for a kept item, or count an item with paths as two. | S8 | A large save uses more memory than the ceiling suggests. |
| 15.26 | Steppers and switches step from the drawn value, not the model's: the to-do editor's day and year (`ui/notes/TodoEditorScreen.kt`, `onDay(form.day ± 1)`) and its `setHasDueDate`, the animal editor's count (`ui/animals/AnimalEditorScreen.kt:192`), the villager page's hearts (`ui/villagers/VillagerDetailScreen.kt`), Farm Settings' switches (`ui/farm/FarmSettingsScreen.kt`), and the harvest calculator's `latestInputs`, so two taps inside one frame land as one (reviews of #311). Also: iOS's long press on the primary farm's cell selects it; Android's does nothing. Fix: step inside the model from its current value (as ASV-539 did for the harvest calculator's quick taps) and port the long press. The Island Trader's Want stepper steps from the drawn picks too (`ui/island/IslandTraderScreen.kt`, ASV-588). Sprint 8 adds the Goal Planner's year stepper (`ui/goals/GoalPlannerScreen.kt:337` steps from the drawn year, as iOS; review of #400). | S8 | Lost taps on fast input. |
| 15.27 | Design-kit tests, from the review of #314: the `ui/design/StardewArt.kt:399` draw call has no pixel test (`drawFitted`); five screenshot classes keep an unused `options` seam; the Birthdays, Heart events and Villager detail screenshot tests still describe the old Linux / macOS threshold premise (ASV-546 removed the thresholds). | S9 | Dead seams and stale comments in tests. |
| 15.28 | From the review of #315: "a drag never taps" is not an app-wide rule: `StardewRow`'s `onOpen` fires after a swipe that ends on the row; and `docs/design-system/ANDROID.md`'s catalogue has no rows for `StardewRemovableRow` and `StardewPopupMenu` (ASV-541). Fix: drop the tap after a drag past touch slop in `StardewRow`, and add the two catalogue rows. | S9 | A swipe can open a page. |
| 15.29 | Notes and roster, from the review of #316: `notes/TodosListModel.kt:194` reads the notes count through a separate `source.notes()` flow (two reads of one farm); `notes/TodoStore.kt:291`'s `IosJsonObject` KDoc names only `.sortedKeys` of the iOS encoder settings it matches; `animals/RosterEntry.kt:45`'s `encode()` builds its JSON by hand instead of through `IosJsonObject`. | S8 | One JSON writer (ASV-542's aim) still has a hand-built exception. |
| 15.30 | ASV-525's teardown lock check reads the farm and player ids from `room.db` only, so a race test that opens its own WAL databases has its locks found by the map scan, not by key (review of #322). Fix: let a test register its extra databases with `RoomTestDb`. | S8 | A held lock in such a test is reported less precisely. |
| 15.31 | Design kit: no shared text field. Three screens hand-build a `BasicTextField` in a box on the button fill: Kill goals' number field (`ui/monsters/KillGoalsScreen.kt:500`), Farm Settings' "Name" field (`ui/farm/FarmSettingsScreen.kt:583`, which copies Kill goals' look) and the prize shop's "I have" number field (`PrizeShopHaveField`, `ui/calendar/PrizeShopSection.kt:203`) (S7a close-out, part 2). Fix: one `StardewTextField` in `ui/design` (placeholder, TalkBack name, keyboard options, 44 dp box, a tap anywhere in the box focuses) and the three on it. | S9 (catch-up) | Three copies of one field; their box size, colours and focus rule drift. |
| 15.32 | The prize shop's "I have" field does not put the cursor at the end after a step: a − / + tap or a TalkBack step while the field is focused sets the text to the new count (`ui/calendar/PrizeShopSection.kt`, `text = "$have"`), and the `String` `BasicTextField` keeps the old selection, coerced, where iOS's `TextField` shows the cursor after the new text (S7a close-out, part 2). Fix: hold a `TextFieldValue` and put the selection at the end when a step sets the text, with a test that steps a focused field and reads the selection. | S9 (polish) | Typing after a step can land inside the number. |
| 15.33 | iOS's festival page dismisses the keyboard as soon as the page scrolls (`.scrollDismissesKeyboard(.immediately)`, `FestivalViews.swift:55` at `034ccf35`); Android's `FestivalDetailScreen` does not, so the number keyboard of the prize shop's "I have" field stays up while the page scrolls (S7a close-out, part 2). Fix: clear focus when the page's scroll starts (a `NestedScrollConnection` or the scroll state's `isScrollInProgress`), with a test. | S9 (polish) | The keyboard covers the prize rows while scrolling. |
| 15.34 | No test pins the Calendar day sheet's insets: its backdrop runs under the system bars and its content pads by `BottomSheetDefaults.windowInsets` (`ui/calendar/CalendarDaySheet.kt:104`), so "Done" clears the navigation bar (S7a close-out, part 2; optional). Fix: a `CalendarScreenTest` case with a navigation-bar inset that asserts "Done"'s bottom is above it. | S9 (optional) | A change to the insets could hide "Done" behind the navigation bar unnoticed. |
| 15.35 | The prize shop's "I have" row shares space unlike iOS's `HStack` at a large font: iOS (`FestivalViews.swift:227-240` at `034ccf35`) gives the currency at most half of the width left after the words, while Android's `PrizeShopHaveRow` (`ui/calendar/PrizeShopSection.kt:164`) lets the words and the currency take all but the field's 88 dp minimum, so at a large font the field is narrower on Android and the currency wraps later. Also no test lays the row out right to left (S7a close-out, part 2; review of #342). Fix: match the `HStack` split (offer the currency at most half the leftover), with a width test at font scale 2, and an RTL case that asserts the order words, field, currency from the right. | S9 (polish) | The field and the currency sit differently from iOS at large fonts; an RTL regression would pass. |
| 15.36 | When "Show on map" opens an out-of-season forage pin (Grape in spring), `MapState.pinModels` (`map/MapState.kt:118-124`) inserts it first, so it is drawn under an in-season pin at the same place ("Leek, Wild Horseradish" in the Backwoods) and its "Grape" label is obscured by that pin; `uiautomator` does not list it. iOS does the same (`MapFeatureViewController.swift:164-167` at `034ccf35`, `models.insert(…, at: 0)`), but its pin is its own accessibility element (sprint-7a exit demo, step 7). Any fix is a deliberate divergence from iOS, which is frozen at `034ccf35` (D1): draw the focused pin last (or merge it into the area's pin) on Android, with a test that the focused pin's label is shown, and record the divergence. | S9 (catch-up; deliberate divergence, D1) | The player sees the map zoom to a pin that does not name the item asked for. |

## 16. Sprint 7b follow-ups

From the sprint-7b PR reviews #344–#374 and the orchestrator's ledger, added by the sprint-7b close-out (part 1). Each was checked against that close-out's own tree (`master` `65691643` plus its test and comment edits). Layout, copy and accessibility polish is marked S9 (alpha fence). Rows 16.1.8 to 16.1.10 and 16.3.10 are added by the sprint-7b close-out (part 2), from the exit demo and the reviews. Rows 15.6, 15.7, 15.9 and 15.26 also gained sprint-7b cases. The missing sprint tags and the lock-map guard are process items.

### 16.1 Behaviour and parity

| # | Follow-up | Sprint | Why |
|---|---|---|---|
| 16.1.2 | The Cave Guide's A–Z differs by list: the Forge and secret areas collate in `Locale.US` (`caveguide/ForgeBrowser.kt:50`), the prep checklist in the device locale (`caveguide/PrepChecklistModel.kt:269`), and `java.text.Collator` is ICU-backed on a device but is the JDK's own collator in the JVM tests, so the device order is unpinned (review of #353). Fix: one rule, matched to iOS's `localizedCaseInsensitiveCompare`, with a device check of the order. | S9 (D9) | Order can differ from iOS for non-ASCII or punctuated names. |
| 16.1.3 | The resource finder keeps one scroll state for its result list and the picked item's detail (`ui/caveguide/ResourceFinderScreen.kt:150`) (review of #371). | S9 | The detail can open part-way down. |
| 16.1.4 | The prep prompt's `TextButton`s show a Material ripple (`ui/caveguide/PrepChecklistScreen.kt:446, 449`) (review of #371). | S9 (with 15.7) | DECISIONS D3: no ripple. |
| 16.1.5 | `StardewPill` sets only a minimum height (`ui/design/StardewList.kt:315`), so the Forge's "All" pill is 43.6 dp wide (review of #374). Fix: a minimum width too, then re-record goldens. | S9 | Under the 44 pt target. |
| 16.1.6 | A Skull Cavern count row is adjusted by `setProgress` only, with no Increase / Decrease custom actions (`ui/caveguide/SkullCavernScreen.kt:412`; iOS uses the adjustable trait). **Needs a TalkBack device check.** | S9 | Adjusting may be hard to discover. |
| 16.1.7 | The Cave Guide screens draw one column; iOS's `StardewAdaptiveColumns` adds a second on regular width (`ui/caveguide/ForgeScreen.kt:48`, `SecretAreasScreen.kt:48`; the treasure list the same) (reviews of #369, #374). | S9 (D5) | Tablet layout differs from iOS. |
| 16.1.8 | An item button with no art draws an empty gap (`MinesItemIconButton`, `ui/caveguide/MinesFloorRow.kt:133`, whose KDoc records the choice), where iOS's draws a card-background square (`StardewPalette.cardBackground`, `MinesViews.swift` at `034ccf35`). Seen on Mines floor 40's treasure, "Slingshot" (sprint-7b exit demo). Fix: draw the card square. | S9 (polish) | The treasure is tappable but invisible. |
| 16.1.9 | `CaveAreaRow` (Volcano floors, secret areas) writes `selected = isChecked` (`ui/caveguide/CaveAreaRow.kt:91`), so an unticked row carries `selected = false`; iOS adds the `.isSelected` trait only when ticked (`CaveAreasViews.swift:353` at `034ccf35`), as do the walnut (`ui/island/WalnutRow.kt:88`), Journal Scraps (`ui/island/IslandRoutes.kt:267`) and `StardewRow` rows. In a `uiautomator` dump the unticked Volcano and secret-area rows therefore read `checkable="true"` and the others `checkable="false"`; every one still states "Not done". `FishDetailScreen.kt:209` and `CookingDetailScreen.kt:214` assign `selected` the same way (iOS not compared). TalkBack's speech was not checked. Fix: `if (isChecked) selected = true`. | S9 (accessibility) | TalkBack may announce these rows differently from the other check-off rows. |
| 16.1.10 | One start-up ANR ("failed to complete startup") in the sprint-7b exit demo: the main thread was running in `Fresco.initialize` (`StardewApp.kt:31`) on the emulator with the host's one-minute load average at 235 about two minutes later; the next cold start took 8.7 s at about 35 (`sprint-7b/demo/step9-anr.txt`). Fix: measure cold start on a real slow device, and move start-up work off the main thread only if it is slow there. | S9 (release check) | A slow start on a weak device is not ruled out. |

### 16.2 Shared pieces

| # | Follow-up | Sprint | Why |
|---|---|---|---|
| 16.2.1 | `FloorList` (`ui/caveguide/FloorBrowserScreen.kt:259`) and `VolcanoList` (`ui/caveguide/VolcanoScreen.kt:257`) redraw `StardewListScreen`'s layout to get at its scroll state. Fix: an optional scroll-state parameter on `StardewListScreen` (`ui/design/StardewList.kt:399`) and both on it, keeping the header at one call site across loading and loaded (today the swap rebuilds the floor browser's search field) (reviews of #369, #373). | S8 | Two copies of the list drift. |
| 16.2.2 | Four copies of one progress bar: `PerfectionProgressBar` (`ui/perfection/PerfectionScreen.kt:382`), `IslandProgressBar` (`ui/island/IslandCounterCard.kt:64`), `MinesProgressBar` (`ui/caveguide/MinesHomeScreen.kt:320`) and `KillGoalBar` (`ui/monsters/KillGoalsScreen.kt:404`) (ASV-590 close-out). Fix: one `StardewProgressBar` in `ui/design`. | S9 (catch-up) | Copies drift. |
| 16.2.3 | "Expanded" / "Collapsed" are declared three times (`ui/caveguide/SkullCavernScreen.kt:133`, `FloorBrowserScreen.kt:68`, `today/TodayStrings.kt:30`), and "Field Office" twice more as constants (`island/WalnutTrackerModel.kt:295` `FIELD_OFFICE_TITLE`, `FieldOfficeModel.SCREEN_NAME`). | S9 (with 2.11) | One string, one place. |
| 16.2.4 | `IslandMenuRow` (`ui/island/IslandTraderScreen.kt:217`) is a picker row private to the island; move it to `ui/design` when a second screen needs it, and check its `Popup(alignment = Alignment.TopEnd)` position (`:254`) on a device (review of #370). | S9 | The popup's position is unproven outside Robolectric. |
| 16.2.5 | `PerfectionData.load` parses all five island tables to get the walnuts (`perfection/PerfectionCalculator.kt:181`) (review of #366). | S8 (widget) | Extra parsing on each load. |

### 16.3 Tests

| # | Follow-up | Sprint | Why |
|---|---|---|---|
| 16.3.1 | Island pages (`ui/island/IslandChecklistScreensTest.kt`): no one-model-per-visit case (the root and trader have one); the not-loaded header case covers Parrot unlocks only (`:694`); the all-done row's tap is untested on the three pages and no-matches on two; rewards-above-planks is unpinned (reviews of #368). | S8 | A regression on two or three pages would pass. |
| 16.3.2 | Island Trader (`ui/island/IslandTraderScreenTest.kt`): the pickers' scroll, contents and order, the Want buttons' dimming at 1 and 999, and the loading branch with a source but no snapshot are unasserted; `noTraderControlWritesAnything` (`:431`) checks no farm context or saved choice (review of #370). | S8 | Trader behaviour can drift silently. |
| 16.3.3 | No co-op test ticks a walnut while Perfection is open (`perfection/PerfectionCalculatorTest.kt:694` covers other domains only) (review of #366). | S8 | The live path under co-op is unpinned. |
| 16.3.5 | `ResourceFinderModelTest` (`:407, :447`) and `SkullCavernModelTest` (`:588`) each build their own `REAL` / fixture tables (review of #367). | S9 | Duplicate test setup. |
| 16.3.6 | Floor browser and treasure: the identity check in `onDispose` is unpinned (`ui/caveguide/FloorBrowserAndTreasureScreenTest.kt:389` pins only the clear), `hostBoth` (`:153`) gives the second screen no height, and the route tests cover the Explore and Villagers tabs only (review of #369). | S8 | A stale opener or a tab-specific route bug would pass. |
| 16.3.8 | The Volcano goldens (`ui/caveguide/CaveGuideScreenshotTest.kt:163`) end at Floor 6, so the dwarf shop is unpinned visually; the prep goldens show no header (reviews of #371, #373). | S9 | Visual regressions there would pass. |
| 16.3.9 | No test restores the Cave Guide root or the Mines home to pin Back's scroll (`ui/caveguide/MinesHomeScreenTest.kt` has no `StateRestorationTester` case), and the `caveguide_root_{light,dark}.png` goldens are 0.5 to 0.7 MB each (review of #367). | S9 | An unpinned restore; heavy goldens. |
| 16.3.10 | The `holdRoomOnceBuilt` helper is copied into four test files (`ui/caveguide/SkullCavernScreenTest.kt:577`, `FinderAndPrepScreenTest.kt:675`, `VolcanoScreenTest.kt:596`, `ForgeAndSecretAreasScreenTest.kt:735`). Fix: one test helper. | S9 | Copies drift. |

### 16.4 CI flakes and process

| # | Follow-up | Sprint | Why |
|---|---|---|---|
| 16.4.5 | The sprint-start tags `asv-sprint-6a-start`, `6b`, `7a` and `7b` were never pushed (`git ls-remote --tags origin` lists `asv-sprint-1-start` to `5`), though PROCESS "Sprint exit" asks for them. | process | The sprint's starting point has no tag. |

## 17. Pro and ads on the old screens (review of #377)

| # | Follow-up | Sprint | Why |
|---|---|---|---|
| 17.1 | The banner ad never shows for free players: `activity_main.xml` starts it `gone`, and `MainActivity.setup` shows it only when `isProSubject` emits `false`, which only the debug toggle does. The app still requests an ad for the hidden view. Also in 6.1.2 (cause: `502683b2`). | S9 (cut-over; ASV-608 keeps it hidden) | D8 lists a banner; turning it on changes what free players see. |

## 18. Sprint 8 follow-ups

From the reviews of #380 to #410 and the orchestrator's ledger, each checked against `master` `1ad5115c`; line numbers are of that commit. Cut-over device checks and owner steps are in ASV-683 and the sprint-9 README, not here. The Sprint column names the owning ticket.

### 18.1 Behaviour

| # | Follow-up | Sprint | Why |
|---|---|---|---|
| 18.1.1 | The review prompt holds back for Import from Save only while it is the screen on top (`ui/shell/ShellServices.kt:140`); iOS holds while it is on any stack. Fix: hold until `SaveImportModelHolder` is cleared (review of #410). | S9 (ASV-693) | A prompt can appear over an unfinished import. |
| 18.1.2 | The crop page's interstitial cannot fire: `ads/DetailDwellTracker.kt:121` times the page, but its only route is an item page's "Crops details" (`ui/checklists/ChecklistsNavGraph.kt:270`), and a pop onto an item page shows no ad. No code change until ASV-682's crop links; then check it (review of #409). | S9 (ASV-682) | One of iOS's ad placements never runs. |
| 18.1.3 | `ReviewPrompter.paused` (`review/ReviewPrompter.kt:164`) does not mark a request still being prepared as stale: a player who leaves and returns before Play answers is asked anyway (review of #410). | S9 (ASV-693) | The ask can arrive long after the check-on. |
| 18.1.4 | `managers/AdsManager.kt:83`: a late `onAdLoaded` can call `show` on a destroyed Activity on the old screens (as before sprint 8; review of #408). | S9 (ASV-685) | Old screens only. |
| 18.1.5 | Menus outside the planners read their value twice in TalkBack (the title holds it and `value =` repeats it): `ui/farm/FarmEditorScreen.kt:185`, `ui/farm/FarmSettingsScreen.kt:380`, `ui/machines/ChainCalculatorScreen.kt:216`, `ui/crops/HarvestCalculatorScreen.kt:550` and `:580`, `ui/map/MapScreen.kt:346`. Fix as #407 did for the planners (`value = null`). | S9 (ASV-693) | Accessibility. |
| 18.1.6 | `villagers/HeartEventProgress.kt:26` and `:77` still default the player to the host (latent; review of #392). | S9 (ASV-693) | A new caller could read the host's rows while a farmhand is viewed. |
| 18.1.7 | Today plans goals with the screen's loop, so each day load also reads the milestones Today does not draw (`goals/GoalPlannerModel.kt:64`; #397). | S9 (ASV-693) | Wasted reads on every load. |
| 18.1.8 | After a reboot each of the three widget receivers refreshes on its own (`widgets/WidgetReceivers.kt:40`), loading the guide tables three times, and `redraw()` runs inside the process lock (`widgets/WidgetRefresher.kt:66`) (review of #399). | S9 (ASV-693) | Start-up work. |
| 18.1.9 | The Villager Locator's last row clips at the widget's minimum size at font scale 1.3; `widgets/WidgetSizeTest.kt:43` pins 1.15 (review of #404). | S9 (ASV-693) | Large-font users lose a row. |
| 18.1.10 | Farm Layout's scarecrow letters (C, D) are small on tiles under 16 dp (`ui/design/StardewPlanGrid.kt:201`, `:257`) (review of #405). | S9 (ASV-693) | Polish. |
| 18.1.11 | The planting editor's steppers do not repeat on press-and-hold, as iOS's do (`ui/planner/PlantingEditorSheet.kt:84`, `:97`): 200 plants is 199 taps (review of #406). | S9 (ASV-693) | Slow entry for large plots. |
| 18.1.12 | After a backup is restored on a new install, Reminders reads on while the notification permission was never asked there: Pro settings shows "Notifications are off: allow them in Settings" and no screen visited asked again (sprint-8 exit demo). Confirm what iOS does first; if it asks, ask once. | S9 (ASV-693) | A restored player gets no reminders until they find the note. |
| 18.1.13 | The Villager Locator widget at 4×3 lists four villagers and leaves more than half its height empty (sprint-8 exit demo). iOS has one fixed medium size, so there is nothing to match. | later | Polish on tall widgets. |

### 18.2 Tests

| # | Follow-up | Sprint | Why |
|---|---|---|---|
| 18.2.1 | `testing/RoomTestDb.kt:433`: the lock check finds only fields typed `ConcurrentHashMap`; a `MutableMap`-typed lock map is seen by the coverage scan but not released (#402). None exists. | S9 (ASV-693) | A latent hole in the teardown check. |
| 18.2.2 | `test/…/reminders/LatestOnlyTest.kt:34`: "nothing runs beside the first" is read right after launching onto `Dispatchers.Default`, so it can pass before the later jobs run (review of #409). | S9 (ASV-693) | Weak pin. |
| 18.2.3 | `test/…/ads/InterstitialAdsTest.kt:355`: the rotation case's coverage was questioned (review of #409); also unpinned: `DetailDwellTracker` dropping a pending report on each change of top (`ads/DetailDwellTracker.kt:46`, `:79`), and that rotating a detail page restarts its dwell. | S9 (ASV-693) | Ad timing can drift. |
| 18.2.4 | `test/…/review/PerfectionMilestonesTest.kt:311` (`aPercentReadBeforeAnImport…`) passes without the guard: no pass at 0 % runs first (review of #410). `ui/shell/ShellServices.kt:104`'s rotation guard is untested. | S9 (ASV-693) | Vacuous test. |
| 18.2.5 | `test/…/widgets/WidgetContentTest.kt:283`: the KDoc's explanation of the empty first frame was disputed (review of #407, also in ASV-625's close-out). Suggested: run both sessions on `Dispatchers.Default.limitedParallelism(1)`, drop `firstFrame`, reword. | S9 (ASV-693) | A wrong explanation can hide a race. |
| 18.2.6 | `test/…/widgets/WidgetRefreshTest.kt:376` and `:381`: a 5 s hold and a 30 s wait on real time; `WidgetRefresher.create`'s co-op wiring (`widgets/WidgetRefresher.kt:186`) has no test (late review of #399). | S9 (ASV-693) | Load-sensitive; unwired co-op would pass. |
| 18.2.7 | `test/…/goals/GoalPlannerModelTest.kt:60`: `broken` lacks the `@Volatile` its neighbours have (late review of #399). | S9 (ASV-693) | A test can read a stale value. |
| 18.2.8 | `CheckSound.Check`'s 100 ms window (`checkoff/CheckSoundPlayer.kt:23`) is tested only through `playingMillis`, so changing the value fails nothing (late review of #399). | S9 (ASV-693) | The window is unpinned. |
| 18.2.9 | `test/…/caveguide/SkullCavernProgressTest.kt:232` gates the read before the query runs, so without the lock it can pass by timing; `SkullCavernScreenTest`'s "list opens above the picker" assert cannot fail alone (#391). | S9 (ASV-693) | Weak pins (the model-level race test is sound). |
| 18.2.10 | `FestivalScreenTest.aTabSwitchAndBackKeepTheSearchAndTheScroll` (`test/…/ui/calendar/FestivalScreenTest.kt:1107`) failed once on `master` (run 51493925575, `d94c5325`, `FestivalScreenTest.kt:173`, the `waitFor` helper). Cause unknown: capture the message at the next failure. On PROCESS's known-flakes list. | S9 (ASV-693) | A random red CI run. |
| 18.2.11 | `test/…/widgets/WidgetRefreshTest.kt` `theReceiverHoldsItsBroadcastUntilTheRefreshEnds` can pass with the receiver's hold removed (`refresh.join()`, `widgets/WidgetReceivers.kt:49`): it reads `finished.isDone` at once. Fix: expect `TimeoutException` from `finished.get(500, MILLISECONDS)` while the gate is shut (late review of #399). | S9 (ASV-693) | The hold that keeps the process alive is unpinned. |

### 18.3 Tidy and comments

| # | Follow-up | Sprint | Why |
|---|---|---|---|
| 18.3.1 | `goals/GoalStore.kt:122` and `notes/NotesStore.kt:95` each keep the ISO-8601 regex and its writer: one date helper (#382). | S9 (ASV-693) | Two copies of one stored format. |
| 18.3.2 | Test comments still say Android has no check-off hook: `test/…/saveimport/CoopSaveImportTest.kt:368`, `SaveImportApplierTest.kt:295`, `SaveImportWiringTest.kt:51`, `secretnotes/SecretNotesModelsTest.kt:177`, `ui/shell/CoopChromeTest.kt:249` (#402). | S9 (ASV-693) | Stale since ASV-603. |
| 18.3.3 | `review/PlayReviewRequester.kt:31`'s KDoc says the class cannot be built under Robolectric; it is the `init` check that refuses (review of #410). | S9 (ASV-693) | Misleading comment. |
