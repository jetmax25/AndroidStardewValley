# ASV-444: Make the sprint-4 screen tests able to fail

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-443 (lane CK4 order: `BundleScreen`, museum and Community Center test files) |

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

- [ ] Each changed case is shown to fail on a deliberately broken screen and the close-out records the break and the failure:
  - `SecretNoteDetailScreenTest`: the reward row cases (the page's reward row, not the helper) fail when the row falls back to the name; the `(O)102` case runs (no early return);
  - `FishDetailScreenTest`'s farm-line case fails when the fish page draws a farm line;
  - `CommunityCenterScreenTest.aRemixedFarmWithAnEmptySlotTable_showsTheStandardBundles_andNoPicker` fails when the empty-slot list draws "Change";
  - `CookingScreenTest.tappingARow_opensItsItemScreen` fails on a row tap that writes a completion after a delay;
  - `BooksScreenTest` and `QuestDetailScreenTest` `openedFromTheList_thenTheGroupPopped_…`: either a read-count assertion that fails when the page reads the popped group entry (recorded), or the rename with the KDoc naming the pinning test.
- [ ] The same six test classes pass on `master`'s code; no production file in the diff (`git diff $(git merge-base HEAD origin/master)..HEAD --stat` lists only the six test files and this ticket).
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| (Plan) Layer `logic`: tests only, no golden and no production file. | The `ui` layer's check asks for a Roborazzi shot (`.claude/sprint-config.json`); this ticket draws none. |

## Close-out

(Implementer fills.)
