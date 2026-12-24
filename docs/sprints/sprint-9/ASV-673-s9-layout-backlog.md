# ASV-673: Fix the layout and copy rows tagged S9 that longer text and wide screens expose

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-669, ASV-671 (`ui/shell/StardewShell.kt`: edited there first), ASV-672, ASV-693 (`ui/design/StardewFactCard.kt`: edited there first) |

**Parity row:** `docs/parity/MATRIX.md` → 6 languages
**iOS reference (at `034ccf35`):** `FestivalViews.swift:227-240` (`Packages/CalendarFeature`); `CalendarIconFlow`; `ProfessionCard` sizing in `Packages/SkillsFeature`; `Packages/CoreUI/Sources/CoreUI/Components` detail header `nameAbove`; `Packages/SaveImportFeature` help text

## Scope

`docs/sprints/BACKLOG.md` rows, each with the fix it states (read the row; cite by content):

| Row | Fix |
|---|---|
| 10.5.2 | At large text: Schedule/Events buttons stack, Birthdays plank arrows one per line, villager pills do not strand one word (layout only; no TalkBack focus work) |
| 11.2.4 | `StardewSpace.m` between Monster list sections |
| 11.3.2 | Profession cards size each; stack threshold at font scale 1.65 |
| 11.4.2 | Fact card line gap as iOS |
| 11.6.3 | Perfection overall card type 17 / 12 / 28 |
| 11.7.1 | A long name in the detail header never breaks mid-word; test with a long name |
| 11.8.3 | Hub "Cancel" styled like the Report button (22 cap, pressed alpha) |
| 11.8.6 | Museum detail bar 44 dp; long bundle title clips as iOS |
| 13.5.6 | `StardewDetailHeader` name-above layout for crop and fruit-tree pages |
| 14.1.12 | Import help says the Android wording, not "iPhone" (`saveimport/SaveImportPreview.kt`) |
| 15.15 | Calendar day icons wrap as `CalendarIconFlow` |
| 15.35 | Prize shop "I have" row: currency takes at most half |
| 16.1.5 | `StardewPill` minimum width 44 dp |

Not taken: 11.2.3 (U+2212 is a fallback glyph, as on iOS), 11.6.4 (iOS has both names), 11.8.5 (no right-to-left language in D9), 11.1.7 (Greek), 14.1.6 (iOS the same), accessibility and interaction rows. Do not edit BACKLOG: the PR body lists the rows.

**Files:** under `app/src/main/java/com/pickledgames/stardewvalleyguide/`: `ui/villagers/{ScheduleScreen,HeartEventsScreen,BirthdaysScreen,VillagerDetailScreen}.kt`, `ui/monsters/MonsterListScreen.kt`, `ui/skills/ProfessionCard.kt`, `ui/design/{StardewFactCard,StardewDetailHeader,StardewList}.kt`, `ui/perfection/PerfectionScreen.kt`, `ui/shell/StardewShell.kt`, `ui/checklists/museum/MuseumDetailScreen.kt`, `ui/checklists/communitycenter/BundleScreen.kt`, `ui/crops/{CropPageScreen,FruitTreePageScreen}.kt`, `saveimport/SaveImportPreview.kt`, `ui/calendar/{CalendarScreen,PrizeShopSection}.kt`; `assets/i18n/android/saveimport.json`; their tests and goldens.

## Out of scope

- New behaviour; TalkBack checks on a device.

## Acceptance criteria

- [ ] Each row has a named test or re-recorded golden that shows the fix (close-out table row → evidence).
- [ ] Goldens change only for screens a row names (list them in the PR).
- [ ] The `de` goldens of ASV-669 show no mid-word break in a title or button.
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| One ticket for all rows, after coverage | They edit screens the migration and columns tickets also edit. |

## Close-out

(Implementer fills: commands run with their result lines, tests added, screenshots, anything left.)
