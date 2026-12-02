# ASV-347: Load the villager gifts off the main thread and read heart events in one query

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-344 (`ui/villagers` lane order) |

**Backlog:** `docs/sprints/BACKLOG.md` 10.2.1 and the heart-events half of 10.2.5 (deleted from the backlog by the sprint-5 plan); the friendship models' per-villager flows (10.2.5's other half) stay in BACKLOG as 10.2.8.
**Parity row:** — (performance on ticked Villagers rows)
**iOS reference (at `034ccf35`):** none needed (no behaviour change).

## Scope

- 10.2.1: `villagers/GiftModels.kt` `GiftsModel.load` maps about 16k gift rows on its caller's dispatcher, and `ui/villagers/VillagerDetailScreen.kt:128` calls it from `produceState` on the main thread on every visit: move the `withContext(Dispatchers.Default)` into `GiftsModel.load` and keep the loaded model across visits (one per `GuideData`, e.g. memoised in the loader's scope).
- 10.2.5: `villagers/HeartEventsModel.kt:239` `forFarm` opens about 70 Room observers (one per villager); read every villager's hearts and seen events with one query per screen, and let `HeartEventProgress` write through `FarmStore.toggleCompleted` instead of its own `Mutex` if that keeps the lock test meaningful (A14: if the lock stays, its test stays).

## Out of scope

- Behaviour changes: every villager test and golden stays as is.

## Acceptance criteria

- [ ] `GiftsModelTest`: `load` called on `Dispatchers.Main` (Robolectric main looper) does its mapping off it (assert the thread inside the mapping seam); a second visit reuses the model.
- [ ] `HeartEventsModelTest`: opening the Heart Events list registers one Room observer (count through `InvalidationTracker`), not one per villager; results unchanged.
- [ ] Validate command green; no golden changes.

## Decisions taken by agents

| Decision | Why |
|---|---|
| | |

## Close-out

(Implementer fills.) Files: `…/villagers/{GiftModels,HeartEventsModel,HeartEventProgress}.kt`, `…/ui/villagers/VillagerDetailScreen.kt`; tests. About 250 lines.
