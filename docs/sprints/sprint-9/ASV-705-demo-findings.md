# ASV-705: Fix what the exit demo found

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | — |

**Parity row:** `docs/parity/MATRIX.md` → Offline assistant; 6 languages; Tablet / foldable two-pane; Reminders (notifications)
**iOS reference (at `034ccf35`):** `AssistantEngine.swift:107` (the passages of an answer); `ShellHostViewController.swift:478-521` (`makeAssistantBubble`); `MonstersViews.swift:156-167` (the set-kills alert); `AppShellWidgets.swift:143-144`, `TodayViewModel.swift:218`, `VillagersModels.swift:34` (season names); `AppShellDependencies.swift` (`sprite(id:name:)`); `AppLaunchCoordinator.swift:289` (a chat per opening); `CalendarEngine.swift:104-106` (birthdays)

The six findings are the sprint-9 exit demo's, on the release APK, API 35.

## Scope

| # | Finding | Cause | Fix |
|---|---|---|---|
| 1 | An assistant answer ends in raw wiki tables, `imageURL:` lines, addresses, `*` bullets and cut words | The passages are the wiki's text, shown as stored and cut at 420 characters, as iOS does | `assistant/PassageText.kt`, applied only to the shown text |
| 2 | "Preguntar" / "Perguntar" cut on the Ask button; the French placeholder cut | The bubble was capped at 120 dp; the placeholder at one line | No width cap; the placeholder wraps and keeps its room while the player types |
| 3 | A tap on the bundle of reminders opens the app where it was left | No group summary of the app's own, so Android made one that opens the launcher | One group, `reminders`, with a silent summary that opens Today |
| 4a | After "Set", the keyboard comes up on the page's search field | Out of touch mode (a key press: `adb input text`, a hardware keyboard) Android gives the page's first field the focus when the dialog closes, and the `value` text field shows the keyboard on any focus | `StardewSearchField` is a `TextFieldState` field with `showKeyboardOnFocus = false`: only a tap brings the keyboard |
| 4b | Typing 250 after the prefilled 0 shows "0250" | iOS does the same (below) | None; a test pins it |
| 5 | Tablet: dark status icons over the dark sidebar | The light theme's status icons are dark | Beside the sidebar the icons are light (`ui/shell/StardewShell.kt`); tabs are unchanged |
| 6 | Season names in English; blank art; the chat gone on reopening; Kent in the Calendar in year 1 | All as iOS | None |

### Finding 1: what differs from iOS

iOS composes the same answer and shows the stored text (`AssistantEngine.swift:107`). Android keeps iOS's passages, order, citations, links and 420-character limit and changes only the text drawn:

- a table row reads "Name — Column: value, …"; header and separator rows go;
- no `imageURL` line, web address or wiki markup;
- each bullet and heading starts a line;
- a cut is at a word and ends in "…" (within the 420);
- a passage with nothing left is left out, and no other passage takes its place.

`DECISIONS.md` has no rule about a fault that iOS has too; this difference rests on the ticket.

The 85 sample questions of the assistant tests, answered before and after: 53 answers changed, 32 did not (no result, or an answer with nothing to clean), and no question's citations or links changed.

| Seen in the old answers | Questions before | After |
|---|---|---|
| table separators | 16 | 0 |
| `imageURL` or a web address | 12 | 0 |
| `File:` markup | 8 | 0 |
| `==` headings | 14 | 0 |
| `*` bullets | 12 | 0 |
| " - " inside a line | 26 | 1 |

### Finding 2: what differs from iOS

iOS gives the button no maximum width either; the 120 × 56 of `GUIDELINES` was measured with "Ask". The 56 dp height stays. iOS's field is one line; Android's placeholder wraps.

### Finding 4b: the prefilled 0

iOS's alert field is prefilled with `String(row.kills)` and nothing in the app selects a field's text on focus, so typing appends there too. The stored number is 250 on both. Read from the source, not seen on a device.

### Finding 6: checked, not changed

| Seen | iOS |
|---|---|
| "Spring 1, Jahr 1", "Fall 11", the widget's date | `season.rawValue.capitalized`, English in every language; its Calendar translates, as Android's |
| No art for Chest, Big Chest, Blue Grass Starter, Unmilled Rice | `spriteKey` is null for all four, and there is no imageset of their names |
| The chat is empty after "Open in app" and Ask | The chat is built at each opening |
| Kent in the Calendar in year 1 | `CalendarEngine` lists every villager whose birthday it is; only Today asks `FriendshipRules.isAvailable` |

## Out of scope

- The tap targets of the reminders: a tap still opens Today.
- Fields other than the lists' search field.
- The notification left after a reminder is opened: the other reminders stay.

## Acceptance criteria

- [x] No sample answer shows a table separator, an `imageURL`, an address or a passage cut mid-word; sources, links and the length limit are iOS's (`PassageTextTest`, `RetrievalEngineTest`).
- [x] The Ask button and the placeholder show whole words in all seven languages at font scale 1.0 and 1.3 (`AskBubbleTest`, `AssistantScreenTest`; emulator es, fr, pt-BR).
- [x] The bundle and each reminder open Today, with one sound and the same count (`ReminderReceiversTest`; emulator).
- [x] No keyboard after "Set"; a tap on the search field brings it (`SearchFieldKeyboardTest`; emulator).
- [x] Both halves of the tablet's status bar read in light and dark; a phone's icons are as before (`ShellStatusBarTest`; emulator).
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Clean the shown passage, not the bundle | Retrieval, ranking and citations stay iOS's |
| A table row is kept as one line, not dropped | It often is the answer (a fish's price, season, place) |
| The summary alerts nothing (`GROUP_ALERT_CHILDREN`) | One sound per reminder, as before |
| The summary is posted for one reminder too | Android shows the single notification alone; no second case to keep |
| Tapping the bundle clears its reminders | The summary auto-cancels, and Android clears its group with it |
| The search field changes type rather than hiding the keyboard after the fact | The option that keeps the keyboard down on focus exists only on `TextFieldState` fields |
| The field asks to be brought into view when its words change | The `value` field did that itself; the Resource Finder relies on it |
| Light icons beside the sidebar in both themes | Both halves under the bar are dark enough for white; dark icons fail on the sidebar |

## Close-out

Run locally:
- `testDebugUnitTest -Proborazzi.test.verify=true` for `ui.*`, `l10n`, `assistant`, `reminders`, with `assembleDebug lintDebug`.
- `check_sprites.py`, `sync_ios_content.py --check`, `build_v4_id_map.py --check`, `sync_ios_strings.py --check`: ok.
- One golden changed and was recorded again: `assistant_chat_de_large`, where the German placeholder was cut ("Frag etwas…") and is now whole.
- `i18n/allow/assistant.txt` lists `PassageText`'s patterns and its column name as never drawn.
- The full validate command was not run locally; CI runs it.

New tests, each seen to fail with its fix removed:

| Broken by | Failed |
|---|---|
| `PassageText.clean` returns the stored text | five `PassageTextTest` tests, `RetrievalEngineTest`'s 420-character test |
| the summary not posted | `theRemindersAreOneGroupWhoseSilentSummaryOpensToday` and two count tests |
| `maxWidth = 120.dp` back on the bubble | the three whole-word tests of `AskBubbleTest` |
| `maxLines = 1` on the placeholder | `thePlaceholderIsWholeInEveryLanguage`, both scales |
| `showKeyboardOnFocus = true` | `focusAloneBringsUpNoKeyboard` |
| the light-icon call removed | `besideTheSidebar_theIconsAreLight` |
| the set-kills field not prefilled | `setKills_typingAfterThePrefill_appendsAsOnIos` |

`FestivalScreenTest.aRestoredListKeepsItsSearch` failed once while the field was being changed, then passed in two runs of its class and alone.

Emulator (API 35, airplane mode, debug build, demo data), pictures in `demo/ASV-705/`:

| Finding | Before | After |
|---|---|---|
| 2 | `before-ask-es`, `before-ask-fr`, `before-field-fr` | `after-ask-es`, `after-ask-fr`, `after-field-fr` |
| 3 | `before-group`, `before-group-tap` (stays on Checklists) | `after-group`, `after-group-tap` (Today) |
| 4 | `before-kg-after-set` | `after-kg-after-set` |
| 5 | `before-tablet-light` | `after-tablet-light`, `after-tablet-dark` |

Not proven: iOS's behaviour on a device or simulator (read from its source); a physical device or a hardware keyboard; API 29 and 30; TalkBack on the changed search field; the release APK; the sound itself (the emulator ran with no audio).
