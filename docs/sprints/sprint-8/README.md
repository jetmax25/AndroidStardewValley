# Sprint 8: Pro, ads, planners, reminders, widgets, Auto Backup

**Status: closed** (24 December 2026; see "Closed" below). Status lives in each ticket; this file is updated only by the orchestrator at sprint close.

## Goal

On the new shell (debug builds until the sprint 9 cut-over, D11): a working Pro page over Google Play with past buyers kept, ads by the iOS rules behind consent, the review prompt, the Goal Planner, the Crop Planner with Season Plan and Farm Layout, reminders, three home-screen widgets and Auto Backup. Release builds keep the old screens, with the late ad (BACKLOG 17.2) fixed. Pro is only ever granted, never taken away, as on iOS.

## Rules for every ticket

- Binding: `docs/parity/DECISIONS.md`, `docs/parity/PROCESS.md`, and "Rules every sprint-7 ticket follows" in [sprint 7a's LANES](../sprint-7a/LANES.md).
- At most 5 implementers and 3 Gradle builds at once on the machine; every implementer and reviewer runs on Sonnet.
- **Shared status files.** No ticket edits `docs/sprints/BACKLOG.md`, this README, `docs/parity/MATRIX.md`, `docs/parity/PROCESS.md` or `docs/progress/LOG.md`, even where its Files line or a criterion says so: the PR body lists the rows it closes or adds ("BACKLOG: closes …; adds …") and the orchestrator applies them in the sprint-close PR. Exceptions in PROCESS.md: the "Known CI flakes" rows of ASV-631 and ASV-632, and the validate command in ASV-683.
- A new `ConcurrentHashMap<…, Mutex>` map gets its line in `RoomTestDb.processLocks` in the same PR.
- Tests never touch the network, Google Play, AdMob or a real purchase.
- `Depends on` already orders tickets that edit the same existing file. A file found necessary while building is recorded in the ticket and claimed by the orchestrator.

## Tickets

| Ticket | Title | Layer | Depends on | Status | PR |
|---|---|---|---|---|---|
| [ASV-600](ASV-600-pro-entitlement.md) | Add the one Pro entitlement flow | logic | — | done | #380 |
| [ASV-601](ASV-601-billing-gateway.md) | Put billing behind a seam, count both SKUs, and never take Pro away | ads-iap | ASV-600 (`pro/ProEntitlement.kt`: the flag this writes) | done | #386 |
| [ASV-602](ASV-602-pro-page.md) | Build the Pro page | ui | ASV-601 (`pro/ProPurchases.kt`), ASV-600 | done | #394 |
| [ASV-603](ASV-603-checkoff-events.md) | Report check-offs from the farm store | data | — | done | #383 |
| [ASV-604](ASV-604-checkoff-feedback.md) | Play the check-off sounds and start the shell's services | logic | ASV-603 (`farm/FarmWrite.kt`), ASV-622 (edits `ShellActivity.kt` first) | done | #398 |
| [ASV-605](ASV-605-consent-banner-privacy.md) | Ask consent with UMP, then show the banner, with privacy options in More | ads-iap | ASV-604 (`ui/shell/ShellServices.kt`), ASV-601 (`ProPurchases.refresh`), ASV-620 (`app/build.gradle`, `gradle/libs.versions.toml`), ASV-623 (`ui/more/MoreRoutes.kt`) | done | #403 |
| [ASV-606](ASV-606-interstitials.md) | Show interstitials under the iOS frequency rules | ads-iap | ASV-605 (`ads/AdHost.kt`, `ui/shell/ShellServices.kt`), ASV-602 (`openPro()`), ASV-603, ASV-604 (`LaunchCounter`) | done | #409 |
| [ASV-607](ASV-607-review-prompt.md) | Ask for a Play review under the iOS policy | logic | ASV-606 (`ShellServices.kt`, ad suppression), ASV-605 (`app/build.gradle`, version catalog), ASV-603, ASV-604, ASV-602 (Pro route), ASV-624 (`day/FarmDayFollow.kt`, the Perfection percent) | done | #410 |
| [ASV-608](ASV-608-old-screen-ad-fixes.md) | Fix the old screens' late interstitial and remove the age-gate leftovers | ads-iap | ASV-605 (`activities/MainActivity.kt`), ASV-601 (`dagger/AppModule.kt`) | done | #408 |
| [ASV-610](ASV-610-goal-planner-engine-and-goal-store.md) | Port the goal planner engine and the goal store | logic | — | done | #382 |
| [ASV-611](ASV-611-goal-requirements-check-offs-and-screen-model.md) | Read goal requirements from the trackers and build the Goal Planner screen model | logic | ASV-610, ASV-603 (`farm/FarmStore.kt`: `completedMilestone`) | done | #393 |
| [ASV-612](ASV-612-goal-planner-screen-and-planner-routes.md) | Build the Goal Planner screen and open both planner hub rows | ui | ASV-600, ASV-611, ASV-602 (`ShellNavigator.openPro()`; `ShellHubsTest.kt`, `ShellActivityTest.kt`) | done | #400 |
| [ASV-613](ASV-613-goals-on-today.md) | Show today's goal items on Today for Pro farms | logic | ASV-600, ASV-611 | done | #397 |
| [ASV-614](ASV-614-season-plan-engine-and-model.md) | Port the season planner engine, its screen model and Commit to farm | logic | — | done | #385 |
| [ASV-615](ASV-615-layout-coverage-store-and-model.md) | Port farm layout coverage, its stored grid and the layout model | logic | — | done | #388 |
| [ASV-616](ASV-616-crop-planner-root-and-season-plan-screen.md) | Build the Crop Planner and Season Plan screens | ui | ASV-612, ASV-614 | done | #406 |
| [ASV-617](ASV-617-farm-layout-screen-and-plan-grid.md) | Build the Farm Layout screen and its tile grid | ui | ASV-612, ASV-615 | done | #405 |
| [ASV-620](ASV-620-reminder-widget-build-manifest-and-auto-backup.md) | Add the reminder and widget build and manifest entries, and set the Auto Backup rules | infra | — | done | #384 |
| [ASV-621](ASV-621-reminder-planner-and-settings.md) | Port the reminder planner and the reminder settings | logic | — | done | #381 |
| [ASV-622](ASV-622-reminder-scheduling-and-farm-day-hook.md) | Schedule the reminders as notifications and follow the farm day | logic | ASV-620 (receiver entries and stubs, `ic_reminder`, permissions), ASV-621 (`ReminderPlanner`, `ReminderPreferences`), ASV-600 (the Pro entitlement `StateFlow<Boolean>`) | done | #395 |
| [ASV-623](ASV-623-pro-settings-reminders-screen.md) | Build the Pro settings screen with the Reminders rows and the notification permission | ui | ASV-622 (`ReminderRefresher`, `FarmDayHook`), ASV-621 (`ReminderPreferences`), ASV-600 (Pro entitlement `StateFlow<Boolean>`), ASV-602 (`ShellNavigator.openPro()`) | done | #401 |
| [ASV-624](ASV-624-widget-snapshot-writer-and-refresh.md) | Write the widget snapshot and refresh it with the farm and Pro | logic | ASV-620 (receiver stubs), ASV-622 (`day/FarmDayHook`, `FarmDayFollow`), ASV-600 (Pro entitlement `StateFlow<Boolean>`) | done | #399 |
| [ASV-625](ASV-625-glance-widgets-and-widget-taps.md) | Draw the three Glance widgets and open the right screen from a tap | ui | ASV-620 (provider XML, intent filter), ASV-624 (snapshot, store, `WidgetTimelineLogic`, `WidgetDeepLink`; `WidgetReceivers.kt`), ASV-622 and ASV-604 (`ShellActivity.kt`, edited there first), ASV-602 (`openPro()`) | done | #404 |
| [ASV-630](ASV-630-skull-cavern-one-transaction.md) | Write the Skull Cavern kit and luck in one transaction, and pin its race and luck picker (BACKLOG 16.1.1, 16.3.4, 16.3.7) | logic | ASV-603 (edits `caveguide/SkullCavernProgress.kt` and `farm/FarmStore.kt`) | done | #391 |
| [ASV-631](ASV-631-ci-flakes.md) | Fix three known test flakes: Achievements' database-closed error, the added-player read and the focused-map route (BACKLOG 15.20, 16.4.1, 16.4.2) | infra | — | done | #389 |
| [ASV-632](ASV-632-first-farm-startup-flake.md) | Give the debug shell's one-second first-farm wait a test seam (BACKLOG 16.4.3) | infra | ASV-604 (last of the `ShellActivity.kt` chain 622 → 625 → 604), ASV-631 (`docs/parity/PROCESS.md`) | done | #402 |
| [ASV-633](ASV-633-friendship-write-player-pins.md) | Pin that the Friendship and Heart events lists write the player viewed at tap time, and require the read player (BACKLOG 15.12, 15.13) | logic | ASV-603 (edits `villagers/FriendshipProgress.kt`) | done | #392 |
| [ASV-634](ASV-634-safety-net-pins.md) | Add the missing safety-net tests: lock maps, the to-do link and More's loading bar (BACKLOG 16.4.4, 15.24, 15.10) | logic | — | done | #387 |
| [ASV-635](ASV-635-item-page-viewed-player.md) | The item page reads and writes the viewed player's status, and Back cannot cancel its write (added mid-sprint from the review of ASV-633) | logic | ASV-611 (`goals/GoalData.kt` tests), ASV-633 | done | #396 |

[BACKLOG-TRIAGE.md](BACKLOG-TRIAGE.md) sorts every backlog row tagged S8.

## Build order

A ticket starts when its `Depends on` is merged; the waves only show the earliest start.

| Wave | Tickets |
|---|---|
| 1 | ASV-600, ASV-603, ASV-610, ASV-614, ASV-615, ASV-620, ASV-621, ASV-631, ASV-634 |
| 2 | ASV-601, ASV-611, ASV-622, ASV-630, ASV-633 |
| 3 | ASV-602, ASV-604, ASV-613, ASV-624 |
| 4 | ASV-612, ASV-623, ASV-625, ASV-632 |
| 5 | ASV-605, ASV-616, ASV-617 |
| 6 | ASV-606, ASV-608 |
| 7 | ASV-607 |

ASV-635 was added mid-sprint and is in no wave.

## Exit demo (orchestrator, emulator, debug build, "Try the new app", fresh install)

1. Explore → **Pro**: "Stardew Guide Pro", the test price, **Purchase**, **Restore**.
2. Set the farm date to Spring 7 (Lewis's birthday). With Pro off, Goal Planner, Season Plan and Farm Layout show the lock; the Crop Planner root opens. Widgets: **Today's Birthdays** shows the day's birthdays; **Villager Locator** and **Perfection** show "Unlock Pro to see this widget."
3. Explore → Pro → **Purchase** → "You have Pro. Thanks for supporting the guide."; a banner that was showing is gone; both locked widgets fill in.
4. Farm → **Goal Planner** → "Community Center" → **Plan it** → season planks appear; Today shows "Goal: today"; ticking a row there removes it from the plan.
5. **Crop Planner** → **Season Plan** → **Add planting** → Parsnip, 10 → **Add to plan** → **Commit to farm** → "Added 1 planting to My plantings."
6. **Farm Layout** → tap a tile → "24 tiles watered, 0 protected".
7. Farm date Spring 6. Explore → More → **Pro settings** → **Reminders** on → Allow; the time one quarter hour ahead → a birthday reminder arrives (inexact alarm: allow 15 minutes); tapping it opens Today.
8. Tapping the Perfection widget opens Perfection.
9. A checklist tick plays its sound; with sound muted it is silent.
10. With the local backup transport, `adb shell bmgr backupnow com.pickledgames.stardewvalleyguide.debug`, uninstall, reinstall: farm date and reminder settings are back; Pro is not restored from the backup.

The ads themselves (test ids) and the review prompt depend on Google's servers: seen in the demo if they load, otherwise proven by tests.

**Result (24 December 2026): pass, 10 of 10 steps**, on `Medium_Phone_API_35` (API 35, headless, read-only) with the debug APK from `1ad5115c` on a fresh install ([demo/demo.md](demo/demo.md)). The run took two emulator sessions, because the emulator process itself crashed on a loaded host; the first session's logcat was lost, so only the second was scanned for crashes and ANRs of the app (none). Not seen: the consent form, an interstitial, the review prompt. Sound was read from the system's player events, not heard. No physical device.

## Deferred (named so the MATRIX rows tick only for what ships)

| Item | Where | Why |
|---|---|---|
| The crop page's interstitial: wired, but no route today can leave a crop page without landing on an item page | S9 (ASV-682's crop links) | iOS reaches it from item links (`openItemRoute`), which Android gets with the assistant. |
| Import from Save on another tab does not hold the review prompt (MATRIX "Review prompt policy" stays open) | S9 (ASV-693) | BACKLOG 18.1.1. |
| Release builds: the new shell, widgets, reminder receivers and deep links (`new_app_surfaces_enabled` is false) | S9 (ASV-683) | D11. |
| The banner on the old screens stays hidden (BACKLOG 17.1) | S9 (cut-over) | ASV-608 decision. |
| Buy, restore and a pending purchase on Google Play (`PlayBillingGateway` has no test) | Owner steps | Needs a signed test-track build. |
| A real consent form, ad and Play review dialog | Owner steps, ASV-683 | They depend on Google's servers. |
| Translations of the Sprint 8 surfaces | S9 (ASV-668) | D9. |
| iOS's lock-screen widget families | — (not ported) | Android widgets are home-screen only (ASV-625). |
| Layout, copy, accessibility polish | S9 | Alpha fence. |

## Closed

Every ticket above is merged: 29 tickets, 29 PRs (#380 to #389 and #391 to #410, without #407; the PR column maps each). Also merged: #390 (CI: 4 GB for Gradle, two test JVMs, a 25-minute test limit) and #407 (small fixes from the reviews). This close-out adds the ticket statuses, the MATRIX ticks, the BACKLOG and PROCESS rows and this section. MATRIX ticks six of the eight S8 rows. Ads rules + UMP consent stays open for the crop page's interstitial (ASV-682), and Review prompt policy for the Import from Save hold (BACKLOG 18.1.1, ASV-693). Sprint 9's ASV-693 takes the small follow-ups. Follow-ups: `docs/sprints/BACKLOG.md` section 18.

Process: #399 and #402 were merged on the orchestrator's own check of the fix after REQUEST CHANGES, against DECISIONS A16; independent late reviews then approved both with nothing blocking (LOG).

## Owner steps (nothing here blocks a ticket)

- AdMob: publish the GDPR and US-states consent messages.
- Play Console: check that product `pro_update` is active; add licence testers.
- On a signed test-track build: buy, restore, and a pending purchase.
- Internal-testing track, after the cut-over: Play's review dialog appears (subject to Play's quota).

## Open product questions

None. Every choice follows iOS at `034ccf35` (D1) or is engineering recorded in the tickets' Decisions tables.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Pro is only ever granted, never revoked; a refunded buyer keeps it (ASV-601; BACKLOG 17.3 closed as "matches iOS"). | D1, D7. |
| Reminders use exact alarms below API 31 only, inexact from 31 (ASV-622 review ruling). | No exact-alarm permission is declared. |
| `NoRippleSourceTest` has a narrow exemption for Glance's `clickable` (ASV-625). | Glance has no indication parameter. |
| ASV-635 added mid-sprint. | The item page wrote the host's row while a farmhand was viewed. |
