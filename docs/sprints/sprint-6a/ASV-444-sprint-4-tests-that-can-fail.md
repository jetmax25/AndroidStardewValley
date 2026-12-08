# ASV-444: Make the sprint-4 screen tests able to fail

| Status | Layer | Depends on |
|--------|-------|------------|
| done | logic | ASV-443 (lane CK4 order: `BundleScreen`, museum and Community Center test files) |

**Backlog:** `docs/sprints/BACKLOG.md` 11.9.6, 11.9.10, and the Books half of 11.9.3 ("Books has the same"; ASV-447 takes the equipment half) (deleted from the backlog by the sprint-6a plan).
**Parity row:** — (tests on ticked rows)

## Scope

- **11.9.6** `test/…/ui/secretnotes/SecretNoteDetailScreenTest.kt`:
  - its three cases (`aRewardWhoseIdHasNoSprite_drawsThePlaceholder_evenWhenItsNameIsAnAsset` about line 32, `anItemInTheGraphWithNoSpriteKey_drawsThePlaceholder_evenWhenItsNameIsAnAsset` about line 44, `aRewardWithASpriteKey_drawsIt` about line 53) call `SecretNoteDetailMetric.sprite` directly, so they test the helper, not the screen: drive the secret-note page (a note whose reward is the item) and assert what the reward row draws (its sprite node / tag), keeping one helper case if useful;
  - the no-`spriteKey` case returns early (`?: return`, about line 47) when no bare item has a resolvable name: pin a concrete item instead, `(O)102` (as BACKLOG 11.9.6 names; re-check it has `spriteKey == null` and a name `SpriteResolver` resolves, else pick and record another).
- **11.9.6** `test/…/ui/checklists/fishing/FishDetailScreenTest.kt` about line 292: `compose.onNodeWithText("Test Farm").assertDoesNotExist()` can never fail on that page (no farm line is ever drawn there). Replace it with an assertion that fails if the page drew a farm line: a positive control showing the same host does draw "Test Farm" on a page that has one, or assert the bar's heading node's exact content description.
- **11.9.6** `test/…/ui/checklists/communitycenter/CommunityCenterScreenTest.kt` about line 332 (`aRemixedFarmWithAnEmptySlotTable_showsTheStandardBundles_andNoPicker`): `compose.onAllNodesWithText(CommunityCenterStrings.CHANGE).assertCountEquals(0)` passes when nothing has drawn yet; wait for the standard bundle plank first (already asserted above it) and pin that a remixed farm **with** slots does show "Change" in the same test class, so the absence is meaningful.
- **11.9.10** `test/…/ui/checklists/cooking/CookingScreenTest.kt` `tappingARow_opensItsItemScreen` (about line 275): `assertTrue(stored().isEmpty())` right after the click lets a late write pass. Wait for idle and for the item route, then assert the store is still empty after the screen's write path would have run (e.g. after `compose.waitForIdle()` and the Room io drain the `RoomTestDb` rule offers).
- **11.9.3 (Books half)** `test/…/ui/extras/BooksScreenTest.kt` `openedFromTheList_thenTheGroupPopped_theHolderIsNotReadAgain` (about line 223): its name promises the holder is not read after the pop, but it asserts only the root route and that `ExtrasRoutes.booksGroup` is gone, so it passes whether or not the fading page reads the destroyed entry (the fix is pinned by the next test, `aPageRedrawn_afterItsGroupEntryIsDestroyed_neverReadsThatEntryAgain`, about line 252). Make it able to fail: count the page's reads of the group entry (wrap `ChecklistsDependencies.backStackEntry`, as the `DestroyableOwner` test does) and assert no read after the pop; if the real shell gives no seam for that, rename it to what it asserts (`…_endsOnTheRootWithTheGroupGone`) and say in its KDoc which test pins the fix.
- **Same shape** `test/…/ui/quests/QuestDetailScreenTest.kt` `openedFromTheList_thenTheGroupPopped_theHolderIsNotReadAgain` (about line 232): checked on `83825602`, its KDoc already says it is a smoke test that "does not tell the #135 fix from the code before it" and names the pinning test, but its name still claims the read check. Apply the same choice as the Books test (count the reads, or rename to what it asserts), so neither name promises an assertion it does not make.

## Out of scope

- Production code (none changes). Goldens.

**Files:** `test/…/ui/secretnotes/SecretNoteDetailScreenTest.kt`, `test/…/ui/checklists/fishing/FishDetailScreenTest.kt`, `test/…/ui/checklists/communitycenter/CommunityCenterScreenTest.kt`, `test/…/ui/checklists/cooking/CookingScreenTest.kt`, `test/…/ui/extras/BooksScreenTest.kt`, `test/…/ui/quests/QuestDetailScreenTest.kt`. About 160 lines.

## Acceptance criteria

- [x] Each changed case is shown to fail on a deliberately broken screen and the close-out records the break and the failure:
  - `SecretNoteDetailScreenTest`: the reward row cases (the page's reward row, not the helper) fail when the row falls back to the name; the `(O)102` case runs (no early return);
  - `FishDetailScreenTest`'s farm-line case fails when the fish page draws a farm line;
  - `CommunityCenterScreenTest.aRemixedFarmWithAnEmptySlotTable_showsTheStandardBundles_andNoPicker` fails when the empty-slot list draws "Change";
  - `CookingScreenTest.tappingARow_opensItsItemScreen` fails on a row tap that writes a completion after a delay;
  - `BooksScreenTest` and `QuestDetailScreenTest` `openedFromTheList_thenTheGroupPopped_…`: either a read-count assertion that fails when the page reads the popped group entry (recorded), or the rename with the KDoc naming the pinning test.
- [x] The same six test classes pass on `master`'s code; no production file in the diff (`git diff $(git merge-base HEAD origin/master)..HEAD --stat` lists only the six test files and this ticket).
- [x] Validate command green. (Locally: the six classes and `lintDebug`; the full suite, Roborazzi and the data checks run on CI.) **Close-out:** CI `build` green on PR #231's head `487ea7e2` (the full validate command on Linux).

## Decisions taken by agents

| Decision | Why |
|---|---|
| (Plan) Layer `logic`: tests only, no golden and no production file. | The `ui` layer's check asks for a Roborazzi shot (`.claude/sprint-config.json`); this ticket draws none. |
| What the reward row "draws" is read as the art the page asks `StardewArtCache` to decode (its `@VisibleForTesting` `decoder` recorded, the cache cleared first). | No semantics carry a row's sprite and no production edit is allowed; the decoder seam names the drawable exactly, without a pixel-diff over textured glass. |
| The bare-id case uses reward id `Parsnip` (not in the graph, so the page names it `Parsnip`, an asset). | The page names a reward through the graph, so an unknown id named "Parsnip" cannot reach the screen; an id that is itself an asset name is the screen-level form of the old helper case. |
| `(O)102` kept: in the graph, `spriteKey == null`, named "Lost Book", which `SpriteResolver` resolves (asserted as the premise). | BACKLOG 11.9.6. |
| Books and Quest `openedFromTheList_…`: renamed to `…_endsOnTheRootWithTheGroupGone`, KDoc naming the pinning test. | The shell builds its own `ChecklistsDependencies.backStackEntry` (`rememberChecklistsDependencies`), so a test has no seam to count the page's reads there. |
| `BooksScreenTest.state` and `QuestDetailScreenTest.doneState` read through `onAllNodes(…).fetchSemanticsNodes()` (null while not drawn). | Both are polled inside `waitUntil`; the sprint's rule bans a throwing `fetchSemanticsNode()` there. |

## Close-out

Done. Files: the six test files in Scope and this ticket. No production file.

Each changed case was run against a deliberately broken screen (sources restored after the run, `git diff app/src/main` empty):
- `SecretNoteDetailScreenTest` (now drives `SecretNoteDetailScreen` over `SecretNotes.json`'s `note-13` rewarding the items under test, the solution revealed):
  - break: the page's sprite lambda falls back to the name (`SecretNoteDetailMetric.sprite(row, source.items) ?: row.name`) → `aRewardWhoseIdHasNoSprite_…` fails ("Parsnip's art is 2131231760", in the decoded list) and `anItemInTheGraphWithNoSpriteKey_…` fails ("Lost Book's art is 2131231682", decoded); the `(O)102` case runs with no early return.
  - break: the lambda returns null for every row → `aRewardWithASpriteKey_drawsIt` fails (`ComposeTimeoutException`, Parsnip's art never decoded).
  - `beforeTheGraphIsRead_theHelperDrawsNoSprite` keeps one helper case (null graph → no sprite).
- `FishDetailScreenTest.theBar_isTheFishsNameAlone_withNoFarmLine`: break `StardewBarTitle(name, …, farm = "Test Farm", …)` on the fish page → fails ("headings [Pufferfish, Test Farm, …] expected [Pufferfish] but was [Pufferfish, Test Farm]"). Positive control in the same host: switched to `FishingScreen`, the headings hold "Fishing, Test Farm". The old `onNodeWithText("Test Farm")` could never match: the bar clears its children's text.
- `CommunityCenterScreenTest.aRemixedFarmWithAnEmptySlotTable_…`: waits for the Spring Crops plank, then counts "Change" by content description (the menu button clears its text, so the old `onAllNodesWithText` count was always 0). Break `SlotHeader` drawing "Change" for every bundle → fails ("expected 0 but was 31"). New control `aRemixedFarmWithSlots_showsChange` (real slot table) finds the buttons by the same lookup.
- `CookingScreenTest.tappingARow_opensItsItemScreen`: waits for the item route, runs the clock 5 s, waits for idle, drains Room's thread (`withContext(room.io) {}`), then reads the store. Break: the row tap also runs `launchEdit { delay(1_000); model.toggle(farm, dish) }` → fails ("expected [] but was [eventIds/28 true]").
- `BooksScreenTest` / `QuestDetailScreenTest` `openedFromTheList_thenTheGroupPopped_…`: renamed to `…_endsOnTheRootWithTheGroupGone`; KDoc names `aPageRedrawn_afterItsGroupEntryIsDestroyed_neverReadsThatEntryAgain` as the pinning test (no seam in the real shell; see Decisions).

On `master`'s code: the six classes pass (CommunityCenterScreenTest 16, CookingScreenTest 9, FishDetailScreenTest 9, QuestDetailScreenTest 8, BooksScreenTest 7, SecretNoteDetailScreenTest 4; 0 failures); `lintDebug` green (4 GB heap).
