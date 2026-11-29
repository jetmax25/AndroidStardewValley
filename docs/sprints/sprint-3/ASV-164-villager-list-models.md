# ASV-164: Port the Villagers, Gifts and Birthdays list models

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-160 |

**Parity row:** `docs/parity/MATRIX.md` → Villagers grid + detail; Gifts (+ gave today); Birthdays
**iOS reference (at `034ccf35`):** `Packages/VillagersFeature/Sources/VillagersFeature/VillagersViewModel.swift`, `VillagersModels.swift`; `Packages/GiftsFeature/Sources/GiftsFeature/GiftsViewModel.swift`, `GiftsModels.swift`; `Packages/BirthdaysFeature/Sources/BirthdaysFeature/BirthdaysViewModel.swift`, `BirthdaysModels.swift`; CoreUI `sortedByCalendar` and `sortedInGameOrder`; tests in each package's `Tests/` (`VillagersFeatureTests`, `VillagersDisplayOptionsTests`, `GiftsFeatureTests`, `GiftsDisplayOptionsTests`, `GiftsPagingTests`, `BirthdaysFeatureTests`, `BirthdaysCalendarTests`, `BirthdaysDisplayOptionsTests`)

## Scope

- `…/villagers/VillagerListModel.kt`: `Villager` (id, name, birthday, canMarry = `marriageable`, heart event count, spouse-only count), Romance filter (`all` / `romanceable`, raw values persisted as extra `romance`), sort in-game (birthday calendar order) or A–Z.
- `…/villagers/GiftModels.kt`: `Reaction` (love 80, like 45, neutral 20, dislike −20, hate −40; plank titles "Loves +80"…; heart count and heart asset `Friendship_Icon` / `Hate_Icon`), one villager's gifts grouped by reaction and sorted (in-game = item id order with unnumbered names after, A–Z), the Gifts list's item categories (planks A–Z, "Other" last; each item once; items within sorted per the sort), the paging rule `GiftsPagingTests` covers.
- `…/villagers/BirthdayModels.kt`: entries per season, days 1…28 with entries, season previous/next wrapping, sort in-game (by day) or A–Z.
- Shared helpers `sortedByCalendar` / `sortedInGameOrder` in `…/villagers/` (or `ui/design` if Sprint 2 already merged equivalents: reuse those).
- JVM tests porting the iOS cases named above.

## Out of scope

- Screens and display-option persistence (ASV-165, ASV-168, ASV-171, ASV-172).

## Acceptance criteria

- [ ] Ported tests pass (iOS test names cited per case), including: in-game villager order begins with the earliest Spring birthday in `Villagers.json`; Romanceable keeps exactly the 12 marriage candidates; Abigail's loves include Amethyst (checked against `GiftTastes.json`); the Gifts list has each item once; Spring has the birthdays `Villagers.json` lists for Spring (count asserted).
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out

