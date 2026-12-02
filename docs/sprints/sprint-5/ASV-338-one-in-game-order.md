# ASV-338: One in-game order, one season title and one money pattern

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-334 (`FishingModel.kt`) |

**Backlog:** `docs/sprints/BACKLOG.md` 9.3.1 (deleted from the backlog by the sprint-5 plan).
**Parity row:** — (code tidy on ticked rows)
**iOS reference (at `034ccf35`):** `Packages/CoreKit/Sources/CoreKit/` (grep `inGameOrder` sort helper and the season title): iOS keeps one of each.

## Scope

- One `sortedInGameOrder` in a new shared file (`…/guidedata/InGameOrder.kt` or `…/ui/design/` if it sorts display rows; pick and record), used by `checklists/museum/MuseumModel.kt:184`, `checklists/fishing/FishingModel.kt:418`, `villagers/CalendarSort.kt:51`; the copies go.
- `FishingModel.seasonTitle` (`:370`) calls the existing season title helper.
- One money pattern for `ui/checklists/communitycenter/CommunityCenterScreen.kt:338` and `ShoppingListScreen.kt:246`.
- Behaviour unchanged: every existing test and golden passes untouched.

## Out of scope

- The S5 features (they call the shared helper once it lands; until then they may sort locally).

## Acceptance criteria

- [ ] `InGameOrderTest`: the shared sort on museum, fish and villager rows equals the old orders (rows from the bundled tables).
- [ ] `grep -rn "fun sortedInGameOrder" app/src/main` finds one definition.
- [ ] Validate command green with no golden change.

## Decisions taken by agents

| Decision | Why |
|---|---|
| | |

## Close-out

(Implementer fills.) Files: the new helper file, `MuseumModel.kt`, `FishingModel.kt`, `villagers/CalendarSort.kt`, `CommunityCenterScreen.kt`, `ShoppingListScreen.kt`; a test. About 150 lines.
