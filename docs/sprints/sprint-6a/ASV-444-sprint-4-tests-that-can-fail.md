# ASV-444: Make the sprint-4 screen tests able to fail

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-443 (lane CK4 order: `BundleScreen`, museum and Community Center test files) |

**Backlog:** `docs/sprints/BACKLOG.md` 11.9.6, 11.9.10 (deleted from the backlog by the sprint-6a plan).
**Parity row:** — (tests on ticked rows)

## Scope

- **11.9.6** `test/…/ui/secretnotes/SecretNoteDetailScreenTest.kt`:
  - its three cases (`aRewardWhoseIdHasNoSprite_drawsThePlaceholder_evenWhenItsNameIsAnAsset` about line 32, `anItemInTheGraphWithNoSpriteKey_drawsThePlaceholder_evenWhenItsNameIsAnAsset` about line 44, `aRewardWithASpriteKey_drawsIt` about line 53) call `SecretNoteDetailMetric.sprite` directly, so they test the helper, not the screen: drive the secret-note page (a note whose reward is the item) and assert what the reward row draws (its sprite node / tag), keeping one helper case if useful;
  - the no-`spriteKey` case returns early (`?: return`, about line 47) when no bare item has a resolvable name: pin a concrete item instead, `(O)102` (as BACKLOG 11.9.6 names; re-check it has `spriteKey == null` and a name `SpriteResolver` resolves, else pick and record another).
- **11.9.6** `test/…/ui/checklists/fishing/FishDetailScreenTest.kt` about line 292: `compose.onNodeWithText("Test Farm").assertDoesNotExist()` can never fail on that page (no farm line is ever drawn there). Replace it with an assertion that fails if the page drew a farm line: a positive control showing the same host does draw "Test Farm" on a page that has one, or assert the bar's heading node's exact content description.
- **11.9.6** `test/…/ui/checklists/communitycenter/CommunityCenterScreenTest.kt` about line 332 (`aRemixedFarmWithAnEmptySlotTable_showsTheStandardBundles_andNoPicker`): `compose.onAllNodesWithText(CommunityCenterStrings.CHANGE).assertCountEquals(0)` passes when nothing has drawn yet; wait for the standard bundle plank first (already asserted above it) and pin that a remixed farm **with** slots does show "Change" in the same test class, so the absence is meaningful.
- **11.9.10** `test/…/ui/checklists/cooking/CookingScreenTest.kt` `tappingARow_opensItsItemScreen` (about line 275): `assertTrue(stored().isEmpty())` right after the click lets a late write pass. Wait for idle and for the item route, then assert the store is still empty after the screen's write path would have run (e.g. after `compose.waitForIdle()` and the Room io drain the `RoomTestDb` rule offers).

## Out of scope

- Production code (none changes). Goldens.

**Files:** `test/…/ui/secretnotes/SecretNoteDetailScreenTest.kt`, `test/…/ui/checklists/fishing/FishDetailScreenTest.kt`, `test/…/ui/checklists/communitycenter/CommunityCenterScreenTest.kt`, `test/…/ui/checklists/cooking/CookingScreenTest.kt`. About 120 lines.

## Acceptance criteria

- [ ] Each changed case is shown to fail on a deliberately broken screen and the close-out records the break and the failure: the secret-note reward row falling back to the name; the fish page drawing a farm line; the remixed empty-slot list drawing "Change"; a Cooking row tap that writes a completion after a delay.
- [ ] The same four test classes pass on `master`'s code; no production file in the diff (`git diff $(git merge-base HEAD origin/master)..HEAD --stat` lists only the four test files and this ticket).
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out

(Implementer fills.)
