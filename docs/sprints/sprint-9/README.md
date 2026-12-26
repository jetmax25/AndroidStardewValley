# Sprint 9: languages, wide screens, assistant, cut-over, catch-up

**Status: closed** (25 December 2026). All 36 tickets are merged and the exit demo is recorded below. Status lives in each ticket; this file is updated only by the orchestrator at sprint close.

## Goal

The parity effort is finished (D2): six more languages, the two-pane layout on tablets and foldables, the offline Guide Assistant, the new shell as the release app with the old screens deleted and every 6.1.2 farm carried over, and nothing outstanding against the latest iOS `master`.

## Rules for every ticket

- Binding: `docs/parity/DECISIONS.md`, `docs/parity/PROCESS.md`, and "Rules every sprint-7 ticket follows" in [sprint 7a's LANES](../sprint-7a/LANES.md).
- At most 5 implementers and 3 Gradle builds at once on the machine; every implementer and reviewer runs on Sonnet.
- **Shared status files.** No ticket edits `docs/sprints/BACKLOG.md`, this README, `docs/parity/MATRIX.md`, `docs/parity/PROCESS.md` or `docs/progress/LOG.md`, even where its Files line or a criterion says so: the PR body lists the rows it closes or adds ("BACKLOG: closes …; adds …") and the orchestrator applies them in the sprint-close PR. Exceptions in PROCESS.md: the "Known CI flakes" rows of ASV-631 and ASV-632, and the validate command in ASV-683.
- A new `ConcurrentHashMap<…, Mutex>` map gets its line in `RoomTestDb.processLocks` in the same PR.
- Tests never touch the network, Google Play, AdMob or a real purchase.
- `Depends on` already orders tickets that edit the same existing file. A file found necessary while building is recorded in the ticket and claimed by the orchestrator.
- **Sprint 8 first.** Every sprint-9 ticket starts after all sprint-8 tickets are merged, except where a ticket says otherwise.

## Tickets

| Ticket | Title | Layer | Depends on | Status | PR |
|---|---|---|---|---|---|
| [ASV-660](ASV-660-localization-mechanism.md) | Add the translation mechanism: iOS catalogs, a run-time lookup keyed by the English text, and the coverage checks | infra | every Sprint 8 ticket merged | done | #411 |
| [ASV-661](ASV-661-translate-shell-search-today.md) | Translate the shell, the hubs, search and Today | ui | ASV-660; every Sprint 8 ticket merged | done | #413 |
| [ASV-662](ASV-662-translate-villagers-items-calendar.md) | Translate Villagers, item pages, Calendar, Map and Shops | ui | ASV-660; every Sprint 8 ticket merged | done | #415 |
| [ASV-663](ASV-663-translate-checklists-quests-extras.md) | Translate the checklists, Crafting, Quests, Secret notes and Extras | ui | ASV-660; every Sprint 8 ticket merged | done | #417 |
| [ASV-664](ASV-664-translate-farm-screens.md) | Translate Farm settings, Crops, Machines, Animals, Buildings and Notes | ui | ASV-660; every Sprint 8 ticket merged | done | #414 |
| [ASV-665](ASV-665-translate-progress-and-more.md) | Translate Skills, Perfection, Achievements, Equipment, Monsters and More | ui | ASV-660; every Sprint 8 ticket merged | done | #418 |
| [ASV-666](ASV-666-translate-cave-guide-island.md) | Translate the Cave Guide and Ginger Island | ui | ASV-660; every Sprint 8 ticket merged | done | #420 |
| [ASV-667](ASV-667-translate-save-import.md) | Translate Import from Save | ui | ASV-660; every Sprint 8 ticket merged | done | #419 |
| [ASV-668](ASV-668-translate-sprint-8-surfaces.md) | Translate the Sprint 8 surfaces: paywall, ads, planners, reminders and widgets | ui | ASV-660; every Sprint 8 ticket merged | done | #421 |
| [ASV-669](ASV-669-language-coverage-gate-and-goldens.md) | Close the languages row: whole-app coverage, per-language goldens and a live language change | ui | ASV-661, ASV-662, ASV-663, ASV-664, ASV-665, ASV-666, ASV-667, ASV-668 | done | #423 |
| [ASV-670](ASV-670-split-shell-sidebar.md) | Port the split shell: a sidebar on wide windows, the tab strip on narrow ones | ui | ASV-661; every Sprint 8 ticket merged | done | #422 |
| [ASV-671](ASV-671-split-detail-column.md) | Open villager, item and bundle pages beside the list on wide windows | ui | ASV-670, ASV-662, ASV-663 | done | #428 |
| [ASV-672](ASV-672-wide-list-columns.md) | Lay rows out in columns on wide windows | ui | ASV-670, ASV-661, ASV-662, ASV-663, ASV-664, ASV-665, ASV-666 | done | #429 |
| [ASV-673](ASV-673-s9-layout-backlog.md) | Fix the layout and copy rows tagged S9 that longer text and wide screens expose | ui | ASV-669, ASV-671 (`ui/shell/StardewShell.kt`: edited there first), ASV-672, ASV-693 (`ui/design/StardewFactCard.kt`: edited there first) | done | #430 |
| [ASV-674](ASV-674-translation-review-followups.md) | Fix the review follow-ups of the translation tickets (added mid-sprint) | ui | ASV-660, ASV-661, ASV-662, ASV-663, ASV-664, ASV-665, ASV-666, ASV-667, ASV-668 | done | #424 |
| [ASV-675](ASV-675-widget-refresh-hang.md) | Fix the widget refresh test that fails now and then (added mid-sprint) | logic | ASV-693 | done | #432 |
| [ASV-680](ASV-680.md) | Bundle the iOS guide knowledge and search it | data | ASV-660 | done | #425 |
| [ASV-681](ASV-681.md) | Answer assistant questions offline | logic | ASV-680 (and through it ASV-660) | done | #427 |
| [ASV-682](ASV-682.md) | Build the Guide Assistant screen and the Ask bubble | ui | ASV-681, ASV-625, ASV-673 (last Sprint 9 writer of `StardewShell.kt`) | done | #431 |
| [ASV-683](ASV-683.md) | Make the new shell the app's launcher in every build | infra | ASV-682, every Sprint 8 ticket (`../sprint-8/`), ASV-660 to ASV-673, ASV-693 | done | #433 |
| [ASV-684](ASV-684.md) | Delete the old View screens | ui | ASV-683 | done | #434 |
| [ASV-685](ASV-685.md) | Delete the old data layer and unused managers | data | ASV-684 | done | #435 |
| [ASV-686](ASV-686.md) | Delete old resources and unused libraries | infra | ASV-685 | done | #438 |
| [ASV-687](ASV-687.md) | Share one alert and one text field | ui | ASV-686 | done | #439 |
| [ASV-688](ASV-688.md) | Fix the Calendar and festival page details | ui | ASV-687 | done | #440 |
| [ASV-689](ASV-689.md) | Fix row swipes, the birthday row and the farm-type menu | ui | ASV-686 (ASV-673 merged before it) | done | #437 |
| [ASV-690](ASV-690.md) | Fix the Cave Guide differences from iOS | ui | ASV-686, ASV-687 (shared prep-checklist tests and goldens) | done | #441 |
| [ASV-692](ASV-692.md) | Catch up with iOS master after the pin | infra | ASV-686 | done | #436 |
| [ASV-693](ASV-693.md) | Fix the small follow-ups from the Sprint 8 reviews | ui | ASV-661, ASV-662, ASV-663, ASV-664, ASV-666, ASV-667, ASV-668 | done | #426 |
| [ASV-699](ASV-699.md) | Audit the finished app against iOS | infra | every other Sprint 8 and Sprint 9 ticket | done | #442 |
| [ASV-700](ASV-700-load-failure.md) | Keep and report saved progress that cannot be loaded (added from the audit) | data / ui | ASV-686 | done | #446 |
| [ASV-701](ASV-701-widget-previews-footnote.md) | Widget picker previews and the Pro footnote (added from the audit) | ui | ASV-625, ASV-668, ASV-699 | done | #444 |
| [ASV-702](ASV-702-missing-tests.md) | Test what the parity audit found untested (added from the audit) | test | ASV-699 | done | #443 |
| [ASV-704](ASV-704-keyboard-on-scroll.md) | Close the keyboard when the player scrolls (added from the audit) | ui | — | done | #445 |
| [ASV-705](ASV-705-demo-findings.md) | Fix what the exit demo found (added from the demo) | ui | the exit demo | done | #450 |
| [ASV-706](ASV-706-target-android-16.md) | Target Android 16 (API 36): [Google Play has required it](https://developer.android.com/google/play/requirements/target-sdk) for app updates since 31 August 2026 (extensions ran to 1 November 2026), and `master` targeted 35, so build 615 could not be uploaded | ui | — | done | #451 |

[BACKLOG-TRIAGE.md](BACKLOG-TRIAGE.md) sorts every backlog row tagged S9.

## Build order

| Wave | Tickets |
|---|---|
| 1 | ASV-660 |
| 2 | ASV-661, ASV-662, ASV-663, ASV-664, ASV-665, ASV-666, ASV-667, ASV-668, ASV-680 |
| 3 | ASV-669, ASV-670, ASV-681, ASV-693 |
| 4 | ASV-671, ASV-672 |
| 5 | ASV-673 |
| 6 | ASV-682 |
| 7 | ASV-683 |
| 8 | ASV-684 |
| 9 | ASV-685 |
| 10 | ASV-686 |
| 11 | ASV-687, ASV-689, ASV-692 |
| 12 | ASV-688, ASV-690 |
| last | ASV-699 (needs every other ticket) |

Added mid-sprint and in no wave: ASV-674, 675, 700, 701, 702, 704, 705 and 706 (700, 701, 702 and 704 from ASV-699's audit, 705 from the exit demo, 706 from Play's target API requirement).

## Exit demo (orchestrator, emulator, release APK signed with a throwaway key)

1. Upgrade a seeded 6.1.2 install: the same farms and ticks show and the selected farm is current.
2. The launcher opens Today, Villagers, Checklists, Farm, Explore; no "Try the new app" entry.
3. **Ask** → "Guide Assistant"; in airplane mode `plan my day` → **Send** gives birthdays, to-dos and bundle items; `What does Abigail love?` names her loved gifts with "Open in app" links that work. (The question planned first, about the best cave level for gold, gives no link on iOS either.)
4. `stardewguide://perfection` opens Perfection. No Explore row opens "Coming soon".
5. App language Deutsch: tabs `Heute`, `Dorfbewohner`, `Checklisten`, `Farm`, `Erkunden`; 日本語 and 简体中文 show no empty boxes.
6. `adb shell wm size 2388x1668`, `wm density 320`: a sidebar lists the five sections; Villagers → `Abigail` opens beside the grid. Reset both: Abigail fills the screen, Back returns to the grid.
7. A reminder arrives and tapping it opens Today.
8. More → feedback: with a mail app, its "To" shows the address once; with none, "Email Not Available" stays up after a tap outside it.
9. The system kills the app in the background; reopening it returns to the screen left.

### Results

**Step 1: pass** (25 December 2026), at `master` `39bdfd68`, on an API 35 emulator in airplane mode: a real 6.1.2 build (from `2c68e862`) updated to 7.0.0 with `adb install -r`, both release APKs signed with the same throwaway key. Run A (Pro, 3 farms, 37 ticks) and run B (free, 1 farm, 7 ticks): everything carried over, nothing left unmapped, no crash. Read from the two apps' data, not tapped: all 300 ids the old app can save map one to one. Also seen on the release APK: widgets placed and tapped, a deep link with the app closed and open, rotation, a force stop. The demo's files are not committed.

- **Not covered:** a pinned shortcut (6.1.2 has none); a reminder tap; process death (only a force stop); a real update through Play; other API levels.
- Seen: 6.1.2 saves a farm added and then edited in one visit as "Unnamed / Standard" (a fault of the old app, carried over as saved). The farm list is now in name order. The exported `.activities.MainActivity` is gone, so only hand-made shortcuts to it would break.

**Steps 2 to 9** (25 December 2026), at `master` `460e0311` (before ASV-700 merged), on the release APK on an API 35 emulator in airplane mode. No crash and no "not responding" dialog.

| Step | Result |
|---|---|
| 2 | Pass |
| 3 | Pass; answers showed raw wiki markup (ASV-705) |
| 4 | Pass |
| 5 | Pass for the three languages named; the **Ask** label was cut in Spanish, French and Brazilian Portuguese (ASV-705) |
| 6 | Pass; the status bar icons were unreadable on the tablet size (ASV-705) |
| 7 | **Fail** for a bundle of reminders: tapping it opened the last screen, not Today (ASV-705). Fixed by ASV-705; **pass** in the repeat below |
| 8 | Partly checked: the "Email Not Available" alert showed, with its three buttons stacked (correct, by ruling). The "To" field with a mail app was not checked |
| 9 | Pass |

Also found, outside the steps: the keyboard came up after **Set kills** → **Set**, and typing after a prefilled 0 read "0250" (ASV-705). Not checked in this run: the Perfection and Villager Locator widgets (seen in step 1), the widget picker in other languages, other API levels, a physical device.

| Step 3: Abigail, from the assistant's link | Step 5: 日本語 | Step 6: tablet size |
|---|---|---|
| ![Abigail's page](demo/03-link-abigail.png) | ![Today in Japanese](demo/05-ja-JP-today.png) | ![Sidebar, grid and Abigail's page](demo/06-tablet-abigail-detail.png) |

**Repeat: pass** (25 December 2026), on the release APK built from `master` `b4238f7d` (the first 35 tickets; before ASV-706, so at target API 35), on an API 35 emulator in airplane mode, signed with a throwaway key.

| Part | Result |
|---|---|
| A. Upgrade from the real 6.1.2 (`adb install -r`) | 3 farms and 19 ticks carried, the current farm kept, `legacy_unmapped` 0, no crash; a new tick survived a force stop. To set up three farms, Pro was turned on in the settings of a debuggable 6.1.2 (no purchase); all ticking and the upgrade ran on the release build |
| B. Damaged save file (database overwritten with random bytes; a debuggable build of the release variant) | No crash, the alert showed, the file was unchanged by checksum, the alert showed again after process death, and every row was the same once the good copy was back |
| C. What ASV-705 fixed | Assistant: four English questions and one with the app in Spanish, no wiki markup, no crash. **Ask** label and placeholder whole in es, fr and pt-BR at font scale 1.0. A bundle of three reminders and a single one open Today (step 7). No keyboard after **Set**. Tablet status icons readable; in landscape with the light theme they are fainter at the right (known, BACKLOG 19.46) |
| D. Smoke | The five tabs and every hub opened; a deep link with the app closed and open; the Perfection widget placed and tapped. No fatal exception, no "not responding"; the database errors in the log are those of the deliberate damage in B |
| Step 6 again | Pass |

| A: the farms after the upgrade | B: a damaged database |
|---|---|
| ![Three farms after the upgrade](demo/repeat-farms.png) | ![The alert over Today](demo/repeat-damaged-alert.png) |

C: the **Ask** label and the placeholder in Spanish, French and Brazilian Portuguese.

![Ask labels and placeholders](demo/repeat-ask-labels.png)

**Not covered by either run:** a real update delivered by Play; a physical device or a hardware keyboard; any API level but 35; the reminder sound; the "To" field in a mail app (step 8). **Not in the repeat:** languages other than es, fr and pt-BR (the first run covered all seven); the Birthdays and Villager Locator widgets; anything on a hub beyond opening it; demo steps 8 and 9; step 3's `plan my day` question; following an "Open in app" link; in B, a failed migration, a newer database version, a full disk and a backup.

Before the exit demo, single tickets saw parts of these steps on an emulator (ASV-683, 686 and the ASV-699 walk); those runs are not the exit demo.

## Deferred (named so the MATRIX rows tick only for what ships)

| Item | Where | Why |
|---|---|---|
| Small gaps left by ASV-705 (faint status icons on a landscape tablet in the light theme; API 29 and 30 and a hardware keyboard not run; test gaps) | BACKLOG 19.46 to 19.50 | Found in review, none blocks. |
| Repair of damage the app can read past | BACKLOG 19.36 | ASV-700 keeps and reports the file; it repairs nothing. |
| Android 10 to 14 | BACKLOG 19.40 to 19.45 | Not run on a device or emulator, by the owner's choice. |
| Android 16 on a physical device, ads, Play purchase and review, TalkBack, split-screen, a foldable | BACKLOG 19.57 | Android 16 was run on an emulator only. |
| Phone landscape cover-ups, no prompt before Back drops typed text, dim status icons | BACKLOG 19.53 to 19.56 | Found by ASV-706; older than the target change. For the side button bar that is read from the code (no layout or inset code changed, none branches on the target); it was seen on the 36 build only. |
| "Open with" for a save file (audit G3) | Owner decision (BACKLOG 19.9) | Android save files have no extension. |
| Crash reporting (audit G6) | Owner decision (BACKLOG 19.4) | Needs the Firebase console. |
| The three player-written guides in the assistant | Not planned (DECISIONS D13) | No licence or permission found. |
| The "To" field of a feedback mail (exit demo step 8) | Owner steps | Not checked on a device or emulator. |
| Siri / App Intents | Not ported (D5) | No Android counterpart planned. |
| Layout, accessibility and test follow-ups | BACKLOG section 19 | |

## Close-out

The sprint closed on 25 December 2026. It shipped the six languages, the wide-screen layouts, the offline Guide Assistant, the cut-over to the new app (version 7.0.0), the iOS catch-up pass and the parity audit, with eight tickets added along the way. The upgrade from 6.1.2 is shown on an emulator with a throwaway key; it is not a Play-delivered update.

36 tickets are merged; the PR column maps each to its own PR. Two flaky tests got their own PRs: #448 (a fault in the app: a search field lost focus when its list loaded, on the mine floors and the Resource Finder) and #449 (a fault in the widget language test's own threading). This close-out adds the ticket statuses and text corrections, the MATRIX ticks, the BACKLOG, DECISIONS, PROCESS and LOG rows, the demo record, two small test edits and one code comment (and the demo pictures). MATRIX ticks the two S8 rows left open and the five S9 rows. Follow-ups: `docs/sprints/BACKLOG.md` section 19.

The parity audit (ASV-699) is not a claim that the apps match: it was made at `051c7fe4`, its gaps G3 and G6 are open (table above), and it was not re-run after the fixes. Some behaviour is proven by unit tests and goldens only; no physical device was used in the sprint.

**Android 16** (ASV-706, after the exit demo): the release APK at the new target was run on an API 36 emulator: a clean install, an update over build 615 at target 35 that kept progress, back navigation, rotation and tablet size, reminders, a widget and links. Nothing was found that comes from the target. It was run on an emulator only; the 6.1.2 upgrade was not repeated there. What else was not run is in the ticket.

**Android 10 to 14** (an audit of `master` `61589db7`, outside the tickets): the unit tests under Robolectric at SDK 29, 31 and 33 ran 4637 tests with 25 failures, none shown to be a fault of the app (24 assume API 35; one, a sidebar cutout case in `SplitShellTest` at API 29, is unexplained). The app's 42 SQL statements and the database migrations 1 to 5 ran on SQLite 3.22, 3.28 and 3.32. Android 10 to 14 were not run on a device or emulator, by the owner's choice.

## Owner steps (nothing here blocks a ticket)

Release:

- Sign with the real key, upload to Play and roll out in stages. Check the Play Data safety form against what now ships (the old Firebase analytics library is gone).
- AdMob: publish the GDPR and US-states consent messages.
- Publish a privacy policy page and enter its address in Play Console. [Play also requires](https://support.google.com/googleplay/android-developer/answer/10144311) a link or the text inside the app, which has none yet (BACKLOG 19.52).
- Play Console: check that product `pro_update` is active; add licence testers.
- On a signed test-track build: buy, restore, and a pending purchase.
- On a phone with a mail app: More → feedback shows the address once in "To".
- On an internal-testing build: Play's review dialog appears (subject to Play's quota).
- On a real device with Google backup: after a backup fails on a damaged database, the earlier cloud copy is still there (expected, not verified).

Rights and privacy:

- Decide about the wiki text: its licence (CC BY-NC-SA 3.0, `docs/CONTENT_AUDIT.md`) does not allow commercial use, and the app has ads and a paid upgrade.

Decisions:

- Crash reporting (Firebase Crashlytics, as iOS has): yes or no.
- Offer the app for "Open with" on a save file: yes or no.

For information:

- The old "buy Pro" sheet that opened 3 seconds after every launch for free players is gone; iOS has none. Bringing it back would be a product decision.

Optional:

- Try the app on an Android 10 to 14 phone: it was not run there, by the owner's choice.
- Native speakers review the translations, which ship as `needs_review`, as on iOS.
- On an iPhone, look at how much a pressed Calendar day dims; Android uses a guess (BACKLOG 19.28).

## Open product questions

The two decisions under "Owner steps".

## Decisions taken by agents

| Decision | Why |
|---|---|
| The assistant refuses a few topics lost with the guides (ASV-681; DECISIONS A25). | 3-agent jury, 3 of 3. |
| Farm type names stay English on the farm list, editor and settings (ASV-674). | iOS does. |
| Version 7.0.0 (615); the old launcher component name is kept as an alias (ASV-683). | Pinned shortcuts name the component. |
| `singleTop` with a duplicate-launcher guard, not `singleTask` (ASV-683). | `singleTask` would clear the purchase sheet or the file picker. |
| A player who declined or completed the old review dialog is never asked again (ASV-683). | Never nag. |
| The old launch purchase sheet is not ported (ASV-684). | iOS has none (D1, D8). |
| Two alert buttons sit side by side; a tap outside an alert does nothing (ASV-687). | As iOS. |
| Saved progress that can be read is always served; only a real failure to open, migrate or read it shows the alert, and nothing is repaired (ASV-700). | A check that fails on harmless damage would lock the player out. |
| The assistant's shown text is cleaned of wiki markup, the **Ask** button has no width cap and its placeholder wraps (ASV-705; DECISIONS A26). | Unreadable answers and cut words. |
| ASV-674, 675, 700, 701, 702, 704, 705 and 706 were added mid-sprint. | Review findings, a CI failure, the audit, the exit demo and Play's target API requirement. |
| ASV-706's run used an API 36 emulator outside the exit demo (DECISIONS A27). | The target change is what the emulator had to prove; the owner approved the Android 16 image. |
| A4 widened: tickets used the emulator under the lock (DECISIONS A24). | The JVM cannot show these. |
