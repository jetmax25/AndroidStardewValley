# ASV-704: Close the keyboard when the player scrolls

| Status | Layer | Depends on |
|--------|-------|------------|
| done | ui | — |

**Parity row:** `docs/parity/MATRIX.md` → Lists with a search field: keyboard closes on scroll (BACKLOG 19.8; ASV-699 gap G2)
**iOS reference (at `034ccf35`):** `keyboardDismissMode = .onDrag` (`StardewListHeader.swift:43`, `SearchResultsViewController.swift:69`, `BirthdaysListViewController.swift:68`, `VillagerDetailViewController.swift:261`); `.scrollDismissesKeyboard(.immediately)` (`AnimalsViews.swift:207`, `ArtisanViews.swift:145`, `FestivalViews.swift:55`, `MinesFinderViews.swift:42`, `CraftingViews.swift:90`, `IslandTraderViews.swift:17`, `NotesViews.swift:178,245`); SwiftUI's default for the other scrolling content, the assistant chat included (`AssistantChatView.swift`; Apple's documentation of `scrollDismissesKeyboard(_:)`, not observed)

## Scope

- One modifier, `Modifier.closesKeyboardOnDrag` (`ui/design/StardewKeyboardDismiss.kt`): the finger's drag of a scroll takes the focus from the field, which keeps its text.
- The shared list's `LazyColumn` (`ui/design/StardewColumns.kt`) carries it, so every `StardewListScreen` / `StardewTrackerList` screen and the other users of `StardewColumnsLazyColumn` do.
- Screens with a list or column of their own, one by one (table below). The festival page and the global search results move to it.
- Extra: the KDoc of `L10n.playerLocale` and ASV-690's first Decisions row.

## Out of scope

- The farm creator (`ui/farm/FarmEditorScreen.kt`): iOS's is UIKit with no dismiss mode, so its keyboard stays.
- Fields in dialogs (farm settings' player names, set kills, add prep item): they do not scroll.
- The assistant sheet's size and the Ask bubble.

## Screens

| Screens | How |
|---|---|
| Villagers, Gifts, Heart Events, Friendship, Schedule, bundle, shopping list, Museum, Fishing, Cooking, Crafting, Quests, Special Orders, Secret Notes, Raccoon Requests, Monsters, Kill Goals, Books, Shipping, Stardrops, Mastery, Achievements, Equipment list, Compare Weapons, Crops, Plantings, Machines, animal chores, animal roster, Buildings, Fish Ponds, Notes, To-dos, Golden Walnuts, Parrot Unlocks, Journal Scraps, Field Office, Forge, secret areas, Skull Cavern, Treasure, prep checklist, Festivals, Shops, shop stock | `StardewListScreen` |
| Birthdays, Community Center, Joja projects, Volcano | `StardewColumnsLazyColumn` |
| Mine floors, Resource Finder, Chain Calculator, materials picker, villager page, Island Trader | own `LazyColumn` |
| Animal, to-do and note editors | `NotesEditorFrame` |
| Festival page (the prize shop's field) | own column |
| Global search results and their message | `ui/search/SearchResults.kt` |
| Assistant chat (messages) | own `LazyColumn` |

## Acceptance criteria

- [x] A finger's drag on each screen above closes the keyboard and keeps the text; a tap opens it again (`KeyboardOnScrollTest`; `FestivalScreenTest.aDragOnThePageClosesTheKeyboardAndNothingElseDoes`).
- [x] The app's own scrolls, a restored position, a sideways swipe, a tap, and a touch that stops an animated scroll leave it (`KeyboardOnScrollTest`).
- [x] A new file with a text field fails the build until it says how it is covered (`KeyboardOnScrollSourceTest`).
- [x] Validate command green (`.claude/sprint-config.json`): CI `build` passed on the final head `85543e2b` of #445 (run 51790030384).

## Decisions taken by agents

| Decision | Why |
|---|---|
| A modifier that needs both the scroll's `DragInteraction` and the finger past the touch slop, not ASV-688's `DragInteraction.Start` alone | A touch that stops an animated scroll starts a drag without moving. Movement alone would also close on a text selection drag, which starts no scroll drag |
| The global search results now drop the focus, not only hide the keyboard | UIKit's `.onDrag` resigns the first responder; a cursor left blinking is not that |
| The search's prompt and "No results" message take the drag too | iOS draws them in its table, which still drags |
| The assistant's messages close the keyboard | iOS's chat is a SwiftUI `ScrollView`, whose default is to dismiss. The sheet's sizing is untouched |
| TalkBack's scroll actions and a mouse wheel leave the keyboard open | As ASV-688: they are not drags |

## Close-out

Run locally:
- `testDebugUnitTest -Proborazzi.test.verify=true` for `ui.{design,search,assistant,calendar,caveguide,crafting,island,machines,notes,animals,villagers,checklists}` and `l10n`, with `assembleDebug lintDebug`: `BUILD SUCCESSFUL`. No golden changed.
- `sync_ios_content.py --check`, `build_v4_id_map.py --check`: ok.
- The full validate command was not run locally; CI runs it.

Tests added, each seen to fail with its behaviour removed:
| Broken by | Failed |
|---|---|
| the modifier does nothing | the drag test, the walk of every screen, the stopped-scroll test (13) |
| closing on `DragInteraction.Start` alone | the stopped-scroll test |
| closing on any touch | the sideways swipe and tap test, the stopped-scroll test |
| the test hosts also closing on any scroll of the list | the app-scrolls, restored-position and stopped-scroll tests |
| the modifier taken off the floor browser | its walk, and `KeyboardOnScrollSourceTest` |

Emulator (API 35, airplane mode): the Villagers list, the note editor and global search: a drag hides the keyboard, the text stays, the field loses focus; a tap opens it again (checked on the first two).

Not proven: iOS's behaviour on a device or simulator (read from its source and Apple's documentation); the assistant sheet and the other screens on a device; TalkBack.

Follow-up, the flaky `KeyboardOnScrollTest.theFloorBrowser` (CI run 51795404146, `focusAndType`'s `assertIsFocused`): an app fault. The floor browser and the resource finder drew their loading header and their loaded list from different call sites, so when the farm's rows arrived the list was replaced and the field lost its focus, keeping its text. The test taps as soon as the field exists, so it raced that load. Each screen now has one list. `theFloorBrowsersLoadLeavesIt` and `theResourceFindersLoadLeavesIt` hold Room's thread while the field is focused; both failed with that same assertion before the fix.
