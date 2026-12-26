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

**Sprint 8 close (2026-12-24).** All 29 sprint-8 tickets merged (#380 to #410, without #390 and #407). Done and removed, each checked in the code at `1ad5115c`: 5.9 (ASV-605), 5.10 and 17.2 (ASV-608), 8.3.6 (ASV-603), 10.5.1 (ASV-603, 606), 15.10, 15.24 and 16.4.4 (ASV-634), 15.12 and 15.13 (ASV-633), 15.17 (ASV-605; its rotation note is a cut-over device check, ASV-683), 15.20, 16.4.1 and 16.4.2 (ASV-631), 16.1.1, 16.3.4 and 16.3.7 (ASV-630), 16.4.3 (ASV-632), 17.3 (ASV-601: matches iOS). 17.1 stays open. Other rows still tagged S8 had no sprint-8 ticket ([sprint-8/BACKLOG-TRIAGE.md](sprint-8/BACKLOG-TRIAGE.md)) and carry to the next plan. Section 18 holds the sprint-8 follow-ups; ASV-693 takes them, except 18.1.2 (ASV-682), 18.1.4 (ASV-685) and 18.1.12 (later).

**Sprint 9 close (2026-12-25).** All 36 sprint-9 tickets are merged (#411 to #451; ASV-705 fixed what the exit demo found, ASV-706 moved the target to Android 16). Done and removed, from the tickets' pull requests and checked in the code or the tests at `48184b69`: 2.7, 2.8, 2.11, 3.8, 5.1, 8.1.1, 8.1.2, 8.2.4, 8.3.3, 8.4.6, 8.6.2, 8.7.1 (this close-out), 9.1.5, 9.3.8, 10.5.3, 10.5.4, 11.2.1, 11.2.4, 11.3.2, 11.4.2, 11.6.2, 11.6.3, 11.7.1, 11.8.3, 11.8.6, 13.1.4, 13.5.6 (the crop page; iOS keeps the fruit-tree name beside its frame), 14.1.11, 14.1.12, 15.4, 15.7, 15.15, 15.16, 15.28, 15.31 to 15.35, 16.1.2 to 16.1.5, 16.1.7 to 16.1.9, 17.1, 18.1.1, 18.1.3 to 18.1.11, 18.2.1 to 18.2.9, 18.2.11 and 18.3.1 to 18.3.3. Narrowed: 4.6, 10.5.2, 11.9.13, 16.1.10, 11.8.4, 16.2.3, 18.1.2, 18.2.10. Section 19 holds the sprint-9 follow-ups. Rows still tagged S2, S4, S8 or S9 had no ticket and wait for a later plan.

## 2. Components and art

| # | Follow-up | Sprint | Why |
|---|---|---|---|
| 2.2 | Art cache: art draws one frame late on first composition. | S2 | Visible pop-in on every first screen. |
| 2.4 | Art cache: `clear()` is not wired to `onTrimMemory` (the backdrop cache is, since ASV-108; the art cache is not). | S2 | The cache never shrinks under memory pressure. |
| 2.5 | Sprite export: carry the iOS "template" rendering flag (11 imagesets; an allow-list stands in meanwhile). | S2 | The allow-list drifts silently when iOS adds a template image. |
| 2.6 | Sprite export: exclude the ad and marketing imagesets. | S2 | Dead weight in the APK; Android never shows them. |
| 2.10 | ASV-009 gaps still open: the toggle row `StardewToggleRow` (`docs/design-system/ANDROID.md:197`, "Later"; its own row since sprint 7a, 15.5), and the `stats`, `leading`, `centeredLines` and `value` row variants of `StardewRow` (`ANDROID.md:162`). | S4 (as screens need them) | Each lands with the first screen that uses it. |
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

## 4. Build, CI and release

| # | Follow-up | Sprint | Why |
|---|---|---|---|
| 4.2 | Release build: turn on R8 minify (the release APK is 56 MB unminified; the debug APK is 81 MB at sprint-2 close). | S2 | Size grew with Compose; own D11 risk, so its own ticket. |
| 4.3 | Move the old dependencies to `libs.versions.toml` (33 `UseTomlInstead` warnings). | S2 | One place for versions. |
| 4.4 | Compose BOM 2026.11.01 with compileSdk 37.1. | S2 | Stay current; needs the compileSdk bump together. |
| 4.5 | Toolchain extras: a foojay resolver, the `.idea` Gradle JVM, a daemon JVM pin, the setup-gradle cache provider. | S2 | Reproducible local and CI builds (A5). |
| 4.6 | Play policy: run lint with the `PlaySdkIndex*` checks on at each sprint close, as a non-blocking report. They are off in `app/build.gradle`, and the run was not made at the sprint-9 close. | Every sprint close | Catches SDK policy flags before a release. |

## 5. Feature-area notes

| # | Follow-up | Sprint | Why |
|---|---|---|---|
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
| 8.1.3 | Community Center slots: a remixed room-order test and a real atomicity test for the toggle; the ASV-123 ticket's Scope text still names `FarmStore.kt` (#62). | S4 (Community Center port) | The S4 CC screen relies on both. |

### 8.2 Today

| # | Follow-up | Sprint | Why |
|---|---|---|---|
| 8.2.1 | `DayAdvanceTest`: a text-row case, and a registration leak between tests (#53). | S4 | Daily reset clears progress; its tests must not depend on order. |
| 8.2.2 | Tests: cards keyed by farm, in-season generation, `TodayScreen(viewModel)` wiring, name-to-face resolution for every villager, tapping a section row through the real view model, the farm-flow `inSeasonLoaded` catch (#75, #82, #88). | S4 | The screen is merged on screenshots and unit tests of parts; the wiring has no test. |
| 8.2.3 | Data source degradation: a failed hearts or `eventSeen` read should fall back to null/false rather than drop the schedule resolver; an item-graph failure should blank only the Queen of Sauce recipe name; an unreadable recipe shows a "Rerun" row (#83, #91). | S4 | One bad table today blanks more of Today than it needs to. |
| 8.2.6 | Calendar drop-rule tests (#71). | S4 | Pins the ported iOS rules. |
| 8.2.7 | Exit demo: "Jack Be Nimble, Jack Be Thick" has no sprite on Today; "Prismatic Shard" is tagged "in season". Compare both with iOS. | S4 | Either a missing sprite mapping or a parity difference; not checked against iOS yet. |
| 8.2.8 | Backdrop prewarm size should be the area above the tab strip (#91). | S4 | The first Today backdrop is made at the wrong size and re-made. |
| 8.2.9 | `TodayViewModel` failure-flag edge cases: a farm flow that fails while an in-season load runs loses `inSeasonFailed` (the job writes `false`); after the flow fails, `reload()` clears both flags though the farm is stale; one throwing forage read also zeroes the crop and fish counts (#75). | S4 | Today can show stale or zero counts with no failure message. S4 adds special orders on Today (ASV-251) and crops ready (`harvests`) joins in S6, both on the same load path. |

### 8.3 Item detail and "Report incorrect info"

| # | Follow-up | Sprint | Why |
|---|---|---|---|
| 8.3.4 | `TablePrice` museum fallback is untested; the recipe rows filter (cooking + full stats) differs from iOS (#61). | S4 | Prices and recipe rows on the item page can drift silently. |
| 8.3.5 | The item screen is blank until the first status emission (#81). | S4 | A visible empty frame on every item open. |
| 8.3.7 | Item screenshot test: document the crop; Krobus and Dwarf portraits draw blank under a 14k px shot, caught only on CI (use a shorter shot) (#87). | S4 | A flaky or misleading golden. |

### 8.4 Search

| # | Follow-up | Sprint | Why |
|---|---|---|---|
| 8.4.1 | Remove or rewire the old `SearchViewModel(guideData)` constructor (core provider only) (#93). | S4 | A second entry point that indexes only 5 of 17 providers. |
| 8.4.3 | Order tests for the world providers and the heart-event/quest order (Jodi 30, 31, 32, 33, 34, 29; Pam 63, 60 … 66); drop-rule tests (#84, #86). | S4 | Result order is part of parity and is unpinned. |
| 8.4.4 | `QuestsSearchProvider.boardKeyword` throws on an unknown board (#86). | S4 | A new board in the tables would crash search. |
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
| 8.6.3 | Unmilled Rice shows the milled-rice sprite (#55). | S4 | Wrong picture on an old screen. |

### 8.7 Docs and process

| # | Follow-up | Sprint | Why |
|---|---|---|---|
| 8.7.3 | ASV-142 PR body and ticket text went stale during review (#85). | S4 | Docs that disagree with the merged code mislead the next ticket. |

## 9. Sprint 4 follow-ups

From the sprint-4 PR reviews #98–#151 (PR number in brackets), the orchestrator's follow-up ledger and the exit demo. Each row was checked against `master` at `af8ecf8` (file:line as found there). Suggested sprint: **S5** is the next Checklists sprint (it reuses the same nav graph, tracker list and filter sheet); sprint-3 rows wait for that sprint's own close.

Already fixed by later sprint-4 merges, so not listed: the `StardewPill` icon width (2.1, ASV-218); `TrackerWayOut.apply` renamed (ASV-242); the lock on `CraftingProgress.toggleMaterial`; the fish-pond concurrent-step, farm-switch and scope-KDoc follow-ups (ASV-261); Community Center quality rows sorting by base item and one shared base-name rule (ASV-264); the bundle screen's Details button inside the row and the remixed-farm search result (ASV-265); `CommunityCenterScreenTest` and the other non-villager screen tests on `RoomTestDb` (ASV-266); the Joja header flash while the farm loads (`CommunityCenterScreen.kt:113-118` draws the bar alone); `rememberBooksSource` reading the entry on every recomposition (#142 fix); one `QuestsSource` per quests screen group and the remembered holder (ASV-252/253); `launchEdit` moved to `ui/design/StardewEdits.kt` with every importer (ASV-216); the Crafting list's `tab` parameter (ASV-247); the `MuseumModel` Kind doc; the unused `CookingModel.search`; the ASV-209 golden bullet in `ANDROID.md`, `@GraphicsMode(NATIVE)` on `StardewMenuButtonTest` and the menu button's minimum-width modifier; the saved list ids in `ListDisplayOptions.kt` (all but one, 9.3.10).

### 9.1 Routing and screens

| # | Follow-up | Sprint | Why |
|---|---|---|---|
| 9.1.7 | Parity note, not a defect: Raccoon Requests before The Giant Stump shows the stump note and "Nothing matches these filters — clear filters?" (exit demo, `raccoon-1-stump-note.png`). This matches iOS: "Relevant now" is on by default (`TrackerListState.swift:53-54`), every request has `relevantNow == false` until the stump is done (`ExtrasRows.swift:172-175`), and iOS `emptyState` then returns `.noMatches` (`TrackerListState.swift:116-125`); `RaccoonScreenshotTest.kt:34` says so. Do not change it in a parity ticket (D1). | — (product question only, if ever) | Recorded so a later ticket does not "fix" iOS behaviour. |
| 9.1.8 | iOS data gap: Chest `(BC)130`, Anvil, Wood Sign `(BC)37`, Text Sign and Blue Grass Starter draw no sprite on the Crafting list (exit demo, `crafting-1-list.png`, `crafting-3-beehouse-ticked.png`), and the Price Catalogue item page is blank for the same reason. All have `spriteKey: null` in `Items.json` (iOS data, A1); iOS `ItemSpriteLookup.sprite(id:name:)` (`AppShellDependencies.swift:51-57`) returns nil for them and `CraftingFeature.swift:25` draws a blank frame, so Android matches iOS. | S9 (D1 catch-up with iOS data) | Missing art comes from the shared data, not from Android code. Related to 8.6. |

### 9.3 Code tidy and docs (cosmetic)

All rows done at the sprint-9 close (see the note at the top).

## 10. Sprint 3 follow-ups

From the sprint-3 PR reviews (#59 to #150; PR number in brackets), the tickets' Follow-ups sections and the sprint-3 exit demo. Sprint 4 is closing at the same time, so near-term rows go to **S5**. Sprint 3 closed and removed: 2.3 (ASV-179, #131: `inFlight.remove` in a `finally`) and 8.4.2 (ASV-173, #134: heart-event results open `event/{id}`). 2.10 keeps no Sprint 3 part: Sprint 3 shipped none of its row variants (Birthdays draws a local `BirthdayRow`, row 10.5.3). Already fixed by later sprint-3 merges, so not listed: the `StardewShell.kt` KDoc on which duplicate route wins (DECISIONS A11), the "Gave as gift today" write a quick Back could cancel (ASV-170 `launchEdit`), the `VillagerDetailScreenTest` Kent flake (ASV-178), the art cache's stuck pending count (ASV-179). "Show on map" on the villager detail is 5.11 (S7), and now sits in the MATRIX "Map + pins" row.

### 10.5 Later sprints

| # | Follow-up | Sprint | Why |
|---|---|---|---|
| 10.5.2 | What is left of the row after ASV-673 (which did the layout at large text): TalkBack focus returns to the tapped Birthdays arrow, and Mark Seen exposes its toggle state. **Needs a TalkBack device check.** | later | Accessibility. |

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
| 11.2.3 | Pixellari has no U+2212: the "−10" / "−1" chips fall back to another font (`KillGoalsScreen.kt:117`; the font's cmap has U+002D only) (#178). | S9 | Mixed fonts in one chip. |
| 11.2.5 | Kill goal card accessibility (**needs a TalkBack device check**): one node with a SeekBar role (`KillGoalsScreen.kt:283-301`; the trade-off is not recorded in ASV-304); the "Reward ready at the Guild" / "Reward claimed" line is only in `stateDescription` (`:281-282`; label `KillGoalsModel.kt:86`); the chips and box are custom actions only (deliberate, ASV-303 Decisions) (#189, exit demo). | S9 | Accessibility. |

### 11.3 Skills

| # | Follow-up | Sprint | Why |
|---|---|---|---|
| 11.3.3 | The skill page's level row reads "Farming level" without the number (`SkillPageModel.kt:90`; the number is only `stateDescription`, `StardewFactCard.kt:109-110`; **needs a TalkBack device check**) (exit demo). | S9 | Accessibility. |

### 11.4 Equipment

| # | Follow-up | Sprint | Why |
|---|---|---|---|
| 11.4.3 | iOS data gap: the Galaxy Sword item page reads "Category not listed", "Sell price not listed", "No source listed in the guide yet": `Items.json` `(W)4` has `category`, `sellPrices` and `spriteKey` null and `sources` empty (A1 data; the code is right) (exit demo). | S9 (D1 catch-up) | Same family as 9.1.8. |

### 11.5 Achievements

| # | Follow-up | Sprint | Why |
|---|---|---|---|
| 11.5.2 | Parity note, not a defect: Craft Master reads x / 149 while `CraftingRecipes.json` has 150 recipes (Wedding Ring); `Achievements.json:152-160` sets 149 (iOS data). Do not change it in a parity ticket (D1) (#175). | — (iOS backlog) | Recorded so nobody "fixes" iOS data. |
| 11.5.3 | iOS data gap: Greenhorn's reward "Good Ol' Cap" draws no sprite: `Items.json` `(H)18` has `spriteKey: null` (87 hat rows do) (exit demo). | S9 (D1 catch-up) | Same family as 9.1.8. |

### 11.6 Perfection

| # | Follow-up | Sprint | Why |
|---|---|---|---|
| 11.6.4 | Copy: the row "Golden Clock on Farm" (`PerfectionCategories.json:37`, iOS data) and the footnote "the Gold Clock" (`PerfectionScreen.kt:121-122`; also `Buildings.json:308`, `NextBestStep.kt:162`) (exit demo). | S9 (copy) | Two names for one building. |

### 11.7 Villagers

All rows done at the sprint-9 close (see the note at the top).

### 11.8 Design system

| # | Follow-up | Sprint | Why |
|---|---|---|---|
| 11.8.4 | `ui/design/StardewReportButton.kt` imports `itemdetail.ItemDetailStrings` (a feature inside `ui/design`), and its only label is the full "Report incorrect info" (no short Voice Control label as on iOS) (#198). Its words are translated since ASV-662. | later | Layering; accessibility. |
| 11.8.5 | `StardewHub`: `constraints.maxWidth` under an unbounded parent (`StardewHub.kt:51`); `place`, not `placeRelative` (`:61-62`, wrong side in RTL); the height rule relies on the caller's 8 dp padding, said only in an inline comment (`:57-59`), with no one-line, no-farm catalog case (#198, #200). | S9 (RTL, D9) | Wrong layout in RTL; fragile contract. |
| 11.8.8 | 25 of 26 `component_*` light / dark golden pairs are byte-identical (24 of 25 at sprint 5; sprint 6a's `component_player_switcher_*` pair is identical too, checked at the sprint-6a close) (only the backdrop differs; `ComponentScreenshotTest.kt:40-41` says iOS keeps one palette), so the dark goldens add no coverage (#193). | S9 | Drop or justify the duplicates. |

### 11.9 Tests

| # | Follow-up | Sprint | Why |
|---|---|---|---|
| 11.9.13 | What is left of two sprint-5 exit-demo checks: that `eradication` / `claimed.*` (a claimed monster-goal reward) is still there after the app restarts. The demo unticked it before its restart. Tests check the stored row (`EradicationProgressTest`, `KillGoalsModelTest`), not a restart. The other checks closed: a best Compare weapons cell draws the word "Best" as well as its outline (`ui/equipment/WeaponComparisonTable.kt`, by reading; `CompareWeaponsScreenTest` checks its spoken label and state), and the old screens are gone. | next demo plan | Persistence after a restart never seen. |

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

### 13.2 Content packs

All rows pulled into sprint 7a (see the "Sprint 7 plan" note at the top).

### 13.3 Villagers

All rows pulled into sprint 7a (see the "Sprint 7 plan" note at the top).

### 13.4 Checklists (sprints 4 and 5)

All rows pulled into sprint 7a (see the "Sprint 7 plan" note at the top).

### 13.5 Crops

All rows done at the sprint-9 close (see the note at the top).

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
| 15.5 | Design kit: no `StardewToggleRow` in `ui/design` (the toggle-row half of 2.10; `docs/design-system/ANDROID.md` still lists it as "Later"). Screens draw iOS's toggle row (`StardewToggleRowCell`) each their own way: More's private `SoundToggleRow` (`ui/more/MoreScreen.kt:193`, ASV-518), Farm Settings' `SettingsSwitch` over `StardewSwitch` (`ui/farm/FarmSettingsScreen.kt:356`), the to-do editor's due-date `StardewSwitch` (`ui/notes/TodoEditorScreen.kt`). Fix: add `StardewToggleRow` (a port of iOS `StardewToggleRowCell` at `034ccf35`), move every `StardewSwitch` caller that ports a toggle row onto it, and take the toggle row out of 2.10 (review of #325, N1). | S9 (catch-up, with 2.10) | One iOS component, several local copies that drift. |
| 15.6 | Design kit: no card-less `StardewStepperRow`. `StardewStepperCard` (`ui/design/StardewFactCard.kt:92`) always draws its card, so two steppers are hand-built beside it: the Shops time stepper (`ShopsTimeStepper`, `ui/shops/ShopsListScreen.kt:168`, ASV-513) and the prize-shop "I have N" stepper (`PrizeShopStepperRow`, `ui/calendar/PrizeShopSection.kt:245`, ASV-509). They already differ: both rows' `setProgress` (prize `:260`, Shops `ShopsListScreen.kt:185`) returns true at a bound where nothing changes, while the card's (`StardewFactCard.kt:112`) returns false when it cannot step (S7a close-out, part 2). Sprint 7b added a fifth copy of the − / + button, the Skull Cavern's `StepButton` (`ui/caveguide/SkullCavernScreen.kt:465`, ASV-574; beside `StepperCardButton`, `PrizeShopStepButton`, `TimeStepButton` and the hearts stepper's), to be moved onto the same kit piece. Fix: split a card-less `StardewStepperRow` out of `StardewStepperCard` (the card wraps it), one `setProgress` rule for all three, and move the Shops time and prize-shop steppers onto it (review of #335). | S9 (catch-up) | The stepper copies (the card, the Shops and prize-shop rows, and the Skull Cavern button); their TalkBack actions, `setProgress` answer and never-disable rule (iOS; #335's D1) drift. |
| 15.8 | iOS's item-missing fallback is not ported: when an item page's id is not in the item table, iOS shows the detail in place (`AppShellCoordinator.swift:2433` at `034ccf35`); Android's `openItem` routes push the item page whatever the id (the crop rows' links too) (review of #329). Fix: port the fallback where `openItem` and `CropsRoutes.fruitItem` resolve the id, with a route test for an unknown id. | S8 | Latent: every shipped link carries a known id today. |
| 15.9 | Save import reads two character classes as Java does, not as Swift: `saveimport/SaveImportMapping.kt:346-347` (`QUALITY_IN_PARENS`, `QUALITY_WORDS`) use `\s`, which is ASCII-only in Java (iOS matches Unicode whitespace), and `saveimport/SaveImportPreview.kt:431` splits camel-case ids with `Character.isLetter` where iOS tests the Alphabetic property (review of #323). Fix: `(?U)` (or `\p{IsWhite_Space}`) in the two regexes and `Character.isAlphabetic` in the preview, each with a test on a non-ASCII case. The Mines prep checklist also trims an added line with Kotlin `trim()` (`caveguide/MinesPrepChecklist.kt:99`), whose whitespace set differs from Swift's (ASV-590 close-out): compare the two and match iOS. | S8 | A save string with a non-breaking space or a letter-like mark maps or reads differently from iOS. |
| 15.11 | A villager page's "Show on map" link is resolved again on every visit (`ui/villagers/VillagersNavGraph.kt:160-170`: `showOnMap` builds `MapPlaces(…).villagerMapFocus(villagerId)` on each call), while iOS resolves it once in `viewDidLoad`; it is also not keyed on the viewed player (unreachable today: the 9:00 AM place does not depend on the player) (reviews of #333). Fix: resolve it once per back-stack entry in a per-entry holder (A22), keyed on the farm and the viewed player. | S8 | Repeated table reads; a later rule that reads the player would show a stale link. |
| 15.14 | No golden for an item page's "Show on map" link under the name-beside header (a forage item whose name sits beside its frame: Spring Onion, Leek) (review of #333, optional). Fix: one golden. | S9 | The link's layout under that header is unpinned. |
| 15.18 | `farm/FarmsListModel.kt:59` combines `store.farms()` with `store.currentFarmId()`, two separate flows, so for one emission the list can mark the old current farm after a switch (review of #296). Fix: take the current id from the same `farms()` emission (one read), with a test that checks every emission, not only the last. | S8 (low) | A one-frame wrong "Current" mark; no write follows it. |
| 15.19 | Owner of PROCESS "Known CI flakes" `CommunityCenterScreenTest` (no signature captured yet). The entry cited 13.8.1, which ASV-530 closed (#296) without a captured failure (review of #296). When it next fails, capture the signature and fix the test; then drop the entry. | when it fires | A known-flake entry needs a live backlog row (PROCESS). |
| 15.21 | Perfection's stardrop input mapping is written twice: `perfection/CoopPerfection.kt:78-79` and `perfection/PerfectionListModels.kt:113` each call `StardropProgress.status(row, ticked, museum?.completed ?: 0, museum?.total ?: 0, allFishCaught)` from their own reads (review of #303). Fix: one companion function both call. | S8 | Two copies of one rule drift. |
| 15.22 | `FriendshipProgress.setSpouse` (`villagers/FriendshipProgress.kt:62`) takes the farm's lock, but no test fails without it: Room's callbacks cannot hold the write window open for a gate (review of #299). Fix: a gate seam inside the locked section (as ASV-537's hooks) and a two-writer test. | S8 | DECISIONS A14: a lock needs a test that fails without it. |
| 15.23 | Content packs and shell, from the review of #305: `ui/itemdetail/ItemLovedBy.kt:21` cites `AppShellContentPacks.swift:16-17` (the reviewer found `:17-18`); mutation M5 (the main-looper hop) is not pinned (it needs a real main looper); the `ContentPackApplierTest` race test (about `:257`) has no positive assert before `gate.complete`; `ui/villagers/VillagerArt.kt:85`'s probe fires outside `side?.let` (it reports a draw that has not happened yet); R3–R6 of ASV-544 are untested; a KDoc's W → X → Y → X ordering claim is stronger than its test; the debug `ShellActivity`'s first-farm `launch` (about `:143`) lets an `Error` crash the activity; `ContentPackApplier`'s `setActivePacks` seam (`ui/shell/ContentPackApplier.kt:44`) is not `@VisibleForTesting`. | S8 | Unpinned rules and small doc errors in the pack and shell code. |
| 15.25 | `saveimport/SaveProgressCollector.kt:67` allocates every item's `paths` map whether or not the item is kept, while the per-player kept-entry ceiling (ASV-548, 650 000) counts an item as one entry (review of #306). Fix: allocate `paths` only for a kept item, or count an item with paths as two. | S8 | A large save uses more memory than the ceiling suggests. |
| 15.26 | Steppers and switches step from the drawn value, not the model's: the to-do editor's day and year (`ui/notes/TodoEditorScreen.kt`, `onDay(form.day ± 1)`) and its `setHasDueDate`, the animal editor's count (`ui/animals/AnimalEditorScreen.kt:192`), the villager page's hearts (`ui/villagers/VillagerDetailScreen.kt`), Farm Settings' switches (`ui/farm/FarmSettingsScreen.kt`), and the harvest calculator's `latestInputs`, so two taps inside one frame land as one (reviews of #311). Also: iOS's long press on the primary farm's cell selects it; Android's does nothing. Fix: step inside the model from its current value (as ASV-539 did for the harvest calculator's quick taps) and port the long press. The Island Trader's Want stepper steps from the drawn picks too (`ui/island/IslandTraderScreen.kt`, ASV-588). Sprint 8 adds the Goal Planner's year stepper (`ui/goals/GoalPlannerScreen.kt:337` steps from the drawn year, as iOS; review of #400). | S8 | Lost taps on fast input. |
| 15.27 | Design-kit tests, from the review of #314: the `ui/design/StardewArt.kt:399` draw call has no pixel test (`drawFitted`); five screenshot classes keep an unused `options` seam; the Birthdays, Heart events and Villager detail screenshot tests still describe the old Linux / macOS threshold premise (ASV-546 removed the thresholds). | S9 | Dead seams and stale comments in tests. |
| 15.29 | Notes and roster, from the review of #316: `notes/TodosListModel.kt:194` reads the notes count through a separate `source.notes()` flow (two reads of one farm); `notes/TodoStore.kt:291`'s `IosJsonObject` KDoc names only `.sortedKeys` of the iOS encoder settings it matches; `animals/RosterEntry.kt:45`'s `encode()` builds its JSON by hand instead of through `IosJsonObject`. | S8 | One JSON writer (ASV-542's aim) still has a hand-built exception. |
| 15.30 | ASV-525's teardown lock check reads the farm and player ids from `room.db` only, so a race test that opens its own WAL databases has its locks found by the map scan, not by key (review of #322). Fix: let a test register its extra databases with `RoomTestDb`. | S8 | A held lock in such a test is reported less precisely. |
| 15.36 | When "Show on map" opens an out-of-season forage pin (Grape in spring), `MapState.pinModels` (`map/MapState.kt:118-124`) inserts it first, so it is drawn under an in-season pin at the same place ("Leek, Wild Horseradish" in the Backwoods) and its "Grape" label is obscured by that pin; `uiautomator` does not list it. iOS does the same (`MapFeatureViewController.swift:164-167` at `034ccf35`, `models.insert(…, at: 0)`), but its pin is its own accessibility element (sprint-7a exit demo, step 7). Any fix is a deliberate divergence from iOS, which is frozen at `034ccf35` (D1): draw the focused pin last (or merge it into the area's pin) on Android, with a test that the focused pin's label is shown, and record the divergence. | S9 (catch-up; deliberate divergence, D1) | The player sees the map zoom to a pin that does not name the item asked for. |

## 16. Sprint 7b follow-ups

From the sprint-7b PR reviews #344–#374 and the orchestrator's ledger, added by the sprint-7b close-out (part 1). Each was checked against that close-out's own tree (`master` `65691643` plus its test and comment edits). Layout, copy and accessibility polish is marked S9 (alpha fence). Rows 16.1.8 to 16.1.10 and 16.3.10 are added by the sprint-7b close-out (part 2), from the exit demo and the reviews. Rows 15.6, 15.7, 15.9 and 15.26 also gained sprint-7b cases. The missing sprint tags and the lock-map guard are process items.

### 16.1 Behaviour and parity

| # | Follow-up | Sprint | Why |
|---|---|---|---|
| 16.1.6 | A Skull Cavern count row is adjusted by `setProgress` only, with no Increase / Decrease custom actions (`ui/caveguide/SkullCavernScreen.kt:412`; iOS uses the adjustable trait). **Needs a TalkBack device check.** | S9 | Adjusting may be hard to discover. |
| 16.1.10 | Cold start was never measured on a slow device. The one start-up ANR of the sprint-7b exit demo (`sprint-7b/demo/step9-anr.txt`) was in `Fresco.initialize` on a heavily loaded host; Fresco is removed (ASV-686), and no measurement replaced the check. Fix: measure cold start on a real slow device, and move start-up work off the main thread only if it is slow there. | release check | A slow start on a weak device is not ruled out. |

### 16.2 Shared pieces

| # | Follow-up | Sprint | Why |
|---|---|---|---|
| 16.2.1 | `FloorList` (`ui/caveguide/FloorBrowserScreen.kt`) and `VolcanoList` (`ui/caveguide/VolcanoScreen.kt`) redraw `StardewListScreen`'s layout to get at its scroll state. Fix: an optional scroll-state parameter on `StardewListScreen` (`ui/design/StardewList.kt`) and both on it, keeping one call site across loading and loaded, as ASV-704 (#448) made `FloorList` (a second call site rebuilds the search field and drops its focus, 19.35) (reviews of #369, #373). | S8 | Two copies of the list drift. |
| 16.2.2 | Four copies of one progress bar: `PerfectionProgressBar` (`ui/perfection/PerfectionScreen.kt:382`), `IslandProgressBar` (`ui/island/IslandCounterCard.kt:64`), `MinesProgressBar` (`ui/caveguide/MinesHomeScreen.kt:320`) and `KillGoalBar` (`ui/monsters/KillGoalsScreen.kt:404`) (ASV-590 close-out). Fix: one `StardewProgressBar` in `ui/design`. | S9 (catch-up) | Copies drift. |
| 16.2.3 | "Expanded" / "Collapsed" are declared in several places (`ui/caveguide/SkullCavernScreen.kt`, `FloorBrowserScreen.kt`, `today/TodayStrings.kt`), and "Field Office" twice more as constants. Each reads one translated key; only the constants are duplicated. | later | One string, one place. |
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

All rows done at the sprint-9 close (see the note at the top).

## 18. Sprint 8 follow-ups

From the reviews of #380 to #410 and the orchestrator's ledger, each checked against `master` `1ad5115c`; line numbers are of that commit. Cut-over device checks and owner steps are in ASV-683 and the sprint-9 README, not here. The Sprint column names the owning ticket.

### 18.1 Behaviour

| # | Follow-up | Sprint | Why |
|---|---|---|---|
| 18.1.2 | The crop page's interstitial still cannot fire. ASV-682 added the assistant's links, and its fish and crop links open the item page, as iOS's do: no link reaches a crop page directly. No Android change is owed (ASV-682). | — (as iOS) | Recorded so the unreachable ad placement is not raised again. |
| 18.1.12 | The Villager Locator widget at 4×3 lists four villagers and leaves more than half its height empty (sprint-8 exit demo). iOS has one fixed medium size, so there is nothing to match. | later | Polish on tall widgets. |

### 18.2 Tests

| # | Follow-up | Sprint | Why |
|---|---|---|---|
| 18.2.10 | `FestivalScreenTest.aTabSwitchAndBackKeepTheSearchAndTheScroll` failed now and then on CI, its message "a tab switch lost the page's scroll: was at 770.0 of 782.0, 527 px high, from 51.0, now at 725.0 of 782.0 …" (position moved; maximum, height and top the same). ASV-688 reproduced that move (a view focus cleared out of touch mode scrolls a focusable into view) and runs the test in touch mode. What clears the focus on CI is not known. Drop this row and the PROCESS entry after some clean weeks. | watch | A random red CI run. |

### 18.3 Tidy and comments

All rows done at the sprint-9 close (see the note at the top).

## 19. Sprint 9 follow-ups

From the reviews of #411 to #451, the tickets' close-outs, the parity audit (ASV-699; its gap numbers G1 to G6), an audit of Android 10 to 14 and the orchestrator's ledger. Read, not reproduced, unless a row says otherwise. Rows 19.1 (ASV-700), 19.2, 19.3 and 19.8 of the audit's proposal are done (ASV-701, ASV-704), and it has no 19.6.

| # | Follow-up | Sprint | Why |
|---|---|---|---|
| 19.4 | No crash reporting; iOS ships Firebase Crashlytics (audit gap G6). Needs the owner's Firebase console. | owner decision | Only Play Console reports crashes. |
| 19.5 | Still untested after ASV-702: the banner fade's duration, the map's fling, the tab icons as drawn, the co-op chrome with the real bars. "Show all seasons" on the item page and the Mines gear card are tested at the model (and by goldens) only. | later | Unpinned behaviour. |
| 19.7 | Shared game data: a few items have no art (`spriteKey` null in `guidedata/Items.json`, among them Unmilled Rice, Chest, Big Chest, Blue Grass Starter, Ostrich Egg and Treasure Chest), and Morel is typed "Fish" with no sell price. iOS reads the same data (not seen on an iPhone). | data pipeline | Missing art; a wrong item page. |
| 19.9 | "Open with" a save file is not offered; iOS declares a save document type. Against: Android save files have no extension, so the app would be offered for every unknown file (audit gap G3). | owner decision | A save tapped in a file manager does not offer the app. |
| 19.10 | About 30 files still default `playerId` to the host (`ProgressScope.HOST`); 18.1.6 removed the default in `HeartEventProgress` only (review of #426). | later | A new caller could read the host's rows while a farmhand is viewed. |
| 19.11 | Some screens can lose their scroll place: `ui/farm/FarmsScreen.kt` (a plain `LazyColumn`), Fish ponds, the item page and the Shops list after a process death; the fish page can draw and then drop its body; the bundle and heart event pages add one late row (ASV-693 close-out, by reading; not reproduced). | later | The player may have to scroll back. |
| 19.12 | No test fails if Today goes back to the Goal Planner's loop that reads milestones: the test calls `todayGoalPlans` itself (review of #426). | later | Weak pin. |
| 19.13 | Unused `where()` and `before` in `FestivalScreenTest.aRestoredPageKeepsItsScroll`; a stale "Android has no such hook" comment in `notes/TodosListModelTest.kt`; the KDocs of `ForgeScreen.kt` and `SecretAreasScreen.kt` still say one column (ASV-672 added columns through `StardewListScreen`); a stale Swedish-then-German comment at `caveguide/CaveNameOrderTest.kt:95`; `ui/design/KeyboardOnScrollTest.kt` has its own touch-mode helper beside `useTouchMode` (`OutsideTap.kt`). | later | Tidy. |
| 19.14 | iOS indexes translated secret-note titles, heart-event titles and keyword, and building-type keywords; Android's search index is English (review of #421). | later | A player searching in their language finds less. |
| 19.15 | The wiki "Store items" passages hold house upgrade costs but rank too low to answer the question; the assistant answers it as a lost topic (ASV-681). | later | A wiki answer exists and is not shown. |
| 19.16 | The assistant has no text of its own for the topics lost with the three player-written guides (DECISIONS, D13). | later | Those questions get the no-result sentence or an unrelated passage. |
| 19.17 | `LostTopics` compares a question's words, joined by spaces, with item names, so a name with an apostrophe or a hyphen (Rabbit's Foot) never matches (review of #427). | later | "Money from <item>" can be refused for such an item. |
| 19.18 | The Villager Locator widget's note is cut at font scale 1.15 in pt-BR, fr and ja (two-line cap) (#430). | later | Lost words at large text. |
| 19.19 | Villager gift tiles drift when the column count changes (review of #430). | later | The player loses their place after a fold or rotation. |
| 19.20 | Guide-data words stay English inside translated lines ("Jahreszeit: Spring", "Route: Community Center", Perfection category names) (#430). The season in the date line matches iOS. | later | Mixed languages. |
| 19.21 | A content page under a covering detail column is still timed for the interstitial (review of #428). | later | Ad timing differs in a narrow sequence. |
| 19.22 | In columns, TalkBack may skip the hidden rows of a tall Today card beside a short one (review of #429; check on a tablet). | later | Accessibility. |
| 19.23 | `ui/design/StardewWholeWords.kt` steps the size down by 1 from the full size, so for an odd size the exact half (its floor) is never tried before it gives up (by reading). | later | A word can break where half size would have fitted. |
| 19.24 | At large text iOS stacks day and face over the name on birthday rows; Android does not (#437). | later | Layout. |
| 19.25 | A swipe that ends on a self-drawn row still taps it: the Shopping list's out-of-season toggle, `ProgressRow`, `FestivalBringRow`, `MinesFloorRow` (review of #437). | later | A swipe can act. |
| 19.26 | Farm Settings' Add Player and Rename do not focus "Name" on open; iOS's alert does (#439). | later | One more tap. |
| 19.27 | Not yet on the shared pieces: the Set kills, Farm Settings, Season Plan, Farm Layout and Pro dialogs (`StardewAlert`); the Island Trader's "I have" (likely the old cursor fault), the farm name, notes, assistant and search fields (`StardewTextField`) (#439). | later | Copies drift; a tap outside still closes some dialogs. |
| 19.28 | A pressed Calendar cell is drawn at 75 % alpha; iOS's amount is drawn by the system and was not measured (ASV-688). | later | A guess, not parity. |
| 19.29 | The tracker lists, to-dos and animals book sort with `java.text.Collator`, whose punctuation order differs from iOS (#441). | later | Order can differ. |
| 19.30 | Keyboard on drag (ASV-704): no test pins the gate for a drag that starts before the finger has moved, and a second finger or focus in the other column of a two-column list is untested (review of #445). | later | Unpinned. |
| 19.31 | `widgets/WidgetPreviewTest.kt:73` rewrites every picker WebP on a record run (review of #444). | later | Noisy diffs. |
| 19.32 | The test JVM can spin or freeze after a failing `UpgradeFrom612Test` or `LauncherTest` (seen with a key deliberately broken; ASV-685 close-out). Take a `sample` or `jstack` next time. | when it fires | A hang instead of a failure. |
| 19.33 | `androidx.work:work-runtime-ktx` is a direct dependency with no import. Keep a version floor if it is replaced: without it the version falls from 2.12.0 to 2.7.1 (#438). | later | Unused artifact. |
| 19.34 | The root `google-services` plugin line (`apply false`), `app/src/debug/google-services.json` and the JitPack repository are unused (#438). | later | Dead build config. |
| 19.35 | Eight more screens draw their loading header and loaded list from different call sites, so a focused search field loses focus when the list loads: Festivals and Buildings (two list calls each), Treasure, Prep checklist, the Ginger Island root, Parrot Unlocks, Journal Scraps and the Field Office (three each) (#448; read, not tested). | later | A tap on the field during loading loses the keyboard. |
| 19.36 | Repair damage the app can read past. Writes fail each time for a stale index entry (`REINDEX` would fix it), a damaged free-list trunk or a damaged pointer map (a rebuild of the file would). Such a file is served and backed up, and the app can crash at each such write. Also read past: the damaged last page of a long value's overflow chain (the value, and the columns stored after it, read wrong with no error). On Android 10 to 13 also: a wrong next-page number mid-chain (the same), and a damaged overflow page of a tick, which crashes each start until a backup run marks the file (with backup off, no run comes). On Android 11 (SQLite 3.28): damaged `CREATE` text in page 1 reads as a plain error, so the alert shows but the file is still backed up (ASV-700, #446; host SQLite builds, no device). | later | Crashes or wrong text on a damaged file. |
| 19.37 | Move `ui/shell/LoadFailureAlert.kt` onto `StardewAlert` (ASV-700). | later | One alert component. |
| 19.38 | Check on a real device that a failed backup keeps the earlier Google cloud copy (ASV-700: expected, not verified). | owner / device check | A lost cloud copy would be lost progress. |
| 19.39 | The villager page's scroll lands lower after a width change when wrapped cards change height (review of #428). | later | The player loses their place on rotation. |
| 19.40 | A per-app language can be chosen only on Android 13 and later; there is no in-app picker (Android 10 to 14 audit). | later | Android 10 to 12 follow the device language. |
| 19.41 | No icon is shown while the app launches on Android 10 and 11 (audit; by reading). | later | A plain backdrop at launch. |
| 19.42 | Widgets have square corners on Android 10 and 11 (audit; by reading). | later | Looks unfinished. |
| 19.43 | Check the ad banner's width near 480 dp of height on API 29 (audit; by reading). | later | A banner could be sized wrong. |
| 19.44 | The sidebar's display cutout on API 29 is unproven: its `SplitShellTest` case fails there, cause not known. | later | Possible overlap with a cutout. |
| 19.45 | A CI run at old SDKs: it needs one Gradle configuration per `android-all` jar and fixes to tests that assume API 35. | later | CI runs SDK 35 only. |
| 19.46 | On a landscape tablet in the light theme the white status icons at the right sit on mid-blue and are faint (2.9:1, measured on a picture; ASV-705). | later | Hard to read. |
| 19.47 | A hardware keyboard, and API 29 and 30, were not run for the search field, the status icons and the reminder group (ASV-705). | later / device check | Unproven there. |
| 19.48 | `utils/AndroidRegexSourceTest` gaps: it does not see string templates' contents, `.plus`, `.replace` or `.format` on a literal, `::Regex`, `String::toRegex`, `.toPattern()` or an import alias, and it accepts `\pL`, unbounded look-behind and `(?U)`, which the JVM accepts and API 35 refuses. Its `\p{java…}` rule is stricter than needed (review of #450). | later | A pattern could pass the tests and crash on a device. |
| 19.49 | No test leaves the sidebar layout in the dark theme (`ShellStatusBarTest`; review of #450). | later | Unpinned. |
| 19.50 | `ui/assistant/AssistantViewModel.kt` catches only `Exception` around an answer, so an `Error` (as the bad pattern raised) would still close the app (review of #450). | later | One bad answer path can end the app. |
| 19.51 | Assistant answers, cosmetic (seen in the exit demo repeat): the bundled text reads "They are used in crafting recipes and in the ." (a word is missing); a stray space in "Location: Ocean , Ginger Island Oceans"; "How does friendship decay work?" shows the same passage twice and does not mention decay (seen once; not compared with iOS). | later | Reads as broken. |
| 19.52 | The app has no privacy policy link or text. [Google Play requires one inside the app](https://support.google.com/googleplay/android-developer/answer/10144311) as well as in Play Console (More → Privacy shows only the ad consent options, where UMP requires them). iOS has no such link either (ASV-706). Add an always-listed "Privacy Policy" row under More → About, once the owner has published the page and its address is known. | before the Play release | Play policy. |
| 19.53 | In the light theme the system's status-bar icons are dim on Today and on Pro (about 2:1, `sprint-9/demo/ASV-706/surfaces.png`). Older than the target change (same app code). 19.46 is the tablet's landscape case. | later | Hard to read. |
| 19.54 | Phone in landscape: page content runs under a side display cutout and under the side three-button bar. Older than the target change (ASV-706). The cutout case was the same at target 35 (not visible in the picture); for the side bar this is read from the code (no layout or inset code changed, none branches on the target), and it was seen on the 36 build only. | later | Rows and buttons are partly covered. |
| 19.55 | Phone in landscape: the keyboard covers the new farm's name field while it is typed in. Older than the target change (ASV-706). | later | The player types blind. |
| 19.56 | Back leaves a form with typed text without asking, and nothing is saved. Older than the target change (ASV-706). iOS's behaviour was not checked. | later | Typed text is lost. |
| 19.57 | Still to run on Android 16: a physical device; ads (`AdActivity`) and the consent form; the Play purchase sheet and review prompt; TalkBack; split-screen, desktop windowing and a foldable; Checklists' Skills page; Back on the calendar-day, save-import-help and planting-editor sheets (not tested either); the other two widgets; languages other than English (ASV-706). Android 10 to 14 were not run on a device or emulator, by the owner's choice. | device check | Unproven there. |
| 19.58 | Replace `announceForAccessibility` in `ui/assistant/AssistantScreen.kt` with a live region (deprecated in Android 16; ASV-706). | later | Deprecated call. |
