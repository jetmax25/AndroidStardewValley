# Sprint 9: languages, wide screens, assistant, cut-over, catch-up

**Status: planned** (23 December 2026). Status lives in each ticket; this file is updated only by the orchestrator at sprint close.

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
| [ASV-660](ASV-660-localization-mechanism.md) | Add the translation mechanism: iOS catalogs, a run-time lookup keyed by the English text, and the coverage checks | infra | every Sprint 8 ticket merged | todo | |
| [ASV-661](ASV-661-translate-shell-search-today.md) | Translate the shell, the hubs, search and Today | ui | ASV-660; every Sprint 8 ticket merged | todo | |
| [ASV-662](ASV-662-translate-villagers-items-calendar.md) | Translate Villagers, item pages, Calendar, Map and Shops | ui | ASV-660; every Sprint 8 ticket merged | todo | |
| [ASV-663](ASV-663-translate-checklists-quests-extras.md) | Translate the checklists, Crafting, Quests, Secret notes and Extras | ui | ASV-660; every Sprint 8 ticket merged | todo | |
| [ASV-664](ASV-664-translate-farm-screens.md) | Translate Farm settings, Crops, Machines, Animals, Buildings and Notes | ui | ASV-660; every Sprint 8 ticket merged | todo | |
| [ASV-665](ASV-665-translate-progress-and-more.md) | Translate Skills, Perfection, Achievements, Equipment, Monsters and More | ui | ASV-660; every Sprint 8 ticket merged | todo | |
| [ASV-666](ASV-666-translate-cave-guide-island.md) | Translate the Cave Guide and Ginger Island | ui | ASV-660; every Sprint 8 ticket merged | todo | |
| [ASV-667](ASV-667-translate-save-import.md) | Translate Import from Save | ui | ASV-660; every Sprint 8 ticket merged | todo | |
| [ASV-668](ASV-668-translate-sprint-8-surfaces.md) | Translate the Sprint 8 surfaces: paywall, ads, planners, reminders and widgets | ui | ASV-660; every Sprint 8 ticket merged | todo | |
| [ASV-669](ASV-669-language-coverage-gate-and-goldens.md) | Close the languages row: whole-app coverage, per-language goldens and a live language change | ui | ASV-661, ASV-662, ASV-663, ASV-664, ASV-665, ASV-666, ASV-667, ASV-668 | todo | |
| [ASV-670](ASV-670-split-shell-sidebar.md) | Port the split shell: a sidebar on wide windows, the tab strip on narrow ones | ui | ASV-661; every Sprint 8 ticket merged | todo | |
| [ASV-671](ASV-671-split-detail-column.md) | Open villager, item and bundle pages beside the list on wide windows | ui | ASV-670, ASV-662, ASV-663 | todo | |
| [ASV-672](ASV-672-wide-list-columns.md) | Lay rows out in columns on wide windows | ui | ASV-670, ASV-661, ASV-662, ASV-663, ASV-664, ASV-665, ASV-666 | todo | |
| [ASV-673](ASV-673-s9-layout-backlog.md) | Fix the layout and copy rows tagged S9 that longer text and wide screens expose | ui | ASV-669, ASV-671 (`ui/shell/StardewShell.kt`: edited there first), ASV-672, ASV-693 (`ui/design/StardewFactCard.kt`: edited there first) | todo | |
| [ASV-680](ASV-680.md) | Bundle the iOS guide knowledge and search it | data | ASV-660 | todo | |
| [ASV-681](ASV-681.md) | Answer assistant questions offline | logic | ASV-680 (and through it ASV-660) | todo | |
| [ASV-682](ASV-682.md) | Build the Guide Assistant screen and the Ask bubble | ui | ASV-681, ASV-625, ASV-673 (last Sprint 9 writer of `StardewShell.kt`) | todo | |
| [ASV-683](ASV-683.md) | Make the new shell the app's launcher in every build | infra | ASV-682, every Sprint 8 ticket (`../sprint-8/`), ASV-660 to ASV-673, ASV-693 | todo | |
| [ASV-684](ASV-684.md) | Delete the old View screens | ui | ASV-683 | todo | |
| [ASV-685](ASV-685.md) | Delete the old data layer and unused managers | data | ASV-684 | todo | |
| [ASV-686](ASV-686.md) | Delete old resources and unused libraries | infra | ASV-685 | todo | |
| [ASV-687](ASV-687.md) | Share one alert and one text field | ui | ASV-686 | todo | |
| [ASV-688](ASV-688.md) | Fix the Calendar and festival page details | ui | ASV-687 | todo | |
| [ASV-689](ASV-689.md) | Fix row swipes, the birthday row and the farm-type menu | ui | ASV-686 (ASV-673 merged before it) | todo | |
| [ASV-690](ASV-690.md) | Fix the Cave Guide differences from iOS | ui | ASV-686, ASV-687 (shared prep-checklist tests and goldens) | todo | |
| [ASV-692](ASV-692.md) | Catch up with iOS master after the pin | infra | ASV-686 | todo | |
| [ASV-693](ASV-693.md) | Fix the small follow-ups from the Sprint 8 reviews | ui | ASV-661, ASV-662, ASV-663, ASV-664, ASV-666, ASV-667, ASV-668 | todo | |
| [ASV-699](ASV-699.md) | Audit the finished app against iOS | infra | every other Sprint 8 and Sprint 9 ticket | todo | |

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

## Exit demo (orchestrator, emulator, release APK signed with a throwaway key)

1. Upgrade a seeded 6.1.2 install: the same farms and ticks show and the selected farm is current.
2. The launcher opens Today, Villagers, Checklists, Farm, Explore; no "Try the new app" entry.
3. **Ask** → "Guide Assistant"; in airplane mode `plan my day` → **Send** gives birthdays, to-dos and bundle items; `what is the best cave level to find gold at` names floors 101-109 with "Open in app" links that work.
4. `stardewguide://perfection` opens Perfection. No Explore row opens "Coming soon".
5. App language Deutsch: tabs `Heute`, `Dorfbewohner`, `Checklisten`, `Farm`, `Erkunden`; 日本語 and 简体中文 show no empty boxes.
6. `adb shell wm size 2388x1668`, `wm density 320`: a sidebar lists the five sections; Villagers → `Abigail` opens beside the grid. Reset both: Abigail fills the screen, Back returns to the grid.

## Owner steps (nothing here blocks a ticket)

- Signing key, Play upload and staged rollout; the Play Data safety form checked against the SDKs that ship.
- Optional: native speakers review the translations, which ship as `needs_review` as on iOS.
- Carried from [sprint 8](../sprint-8/README.md) "Owner steps": the AdMob GDPR and US-states consent messages; Play product `pro_update` active and licence testers; buy, restore and a pending purchase on a signed test-track build; Play's review dialog on an internal-testing build.
