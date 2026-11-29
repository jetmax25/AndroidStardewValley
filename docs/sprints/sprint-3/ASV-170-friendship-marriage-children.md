# ASV-170: Add the friendship and marriage cards and the Children screen to the villager detail

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-169 |

**Parity row:** `docs/parity/MATRIX.md` → Villagers grid + detail (marriage, children)
**iOS reference (at `034ccf35`):** `Packages/VillagersFeature/Sources/VillagersFeature/VillagerRelationshipModel.swift`, `VillagerRelationshipViews.swift`, `VillagersFeature.swift` (`makeChildren`); tests `VillagerRelationshipTests.swift`

## Scope

- Under the Schedule/Events buttons: the **Friendship** card (hearts stepper with "not set", "Hearts: 4 of 10"/"of 14") for every villager; for the 13 marriage rows, the spouse or roommate selector ("Set as spouse" / "Clear spouse", "roommate" for Krobus; status line naming the current partner when it is someone else), then the marriage facts from `Marriage.json` (dating and proposal hearts and items as chips, move-in days, required building name, patio, daily behaviour, children yes/no) and a **Children** row.
- `…/ui/villagers/ChildrenScreen.kt`: the wait and stages 1–4 from `Children.json`, read-only cards, at route `children`.
- Item chips open the item as in ASV-169 (Sprint 2 item detail if merged, else the hook).
- Writes are edits only (`setValue`/`setText`).

## Out of scope

- The Friendship tracker list (ASV-175).

## Acceptance criteria

- [ ] `VillagerRelationshipTest` ports iOS `VillagerRelationshipTests` cases (names cited): stepper writes `friendshipHearts`; − from 0 clears it; setting Abigail then Haley as spouse leaves one `spouse/current` row = `Haley`; Krobus's button says "Set as roommate".
- [ ] Marriage facts for Abigail match `Marriage.json` (dating 8 hearts, proposal 10, item names resolved) in a test.
- [ ] Goldens: `villager_detail_marriage_{light,dark}`, `children_light`.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out

