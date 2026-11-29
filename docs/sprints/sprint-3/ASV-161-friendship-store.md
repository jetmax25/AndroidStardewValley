# ASV-161: Store friendship like iOS: hearts, spouse, dating, talked-to and gifts

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-160 |

**Parity row:** `docs/parity/MATRIX.md` → Friendship tracker; Gifts (+ gave today)
**iOS reference (at `034ccf35`):** `Packages/FarmStorage/Sources/FarmStorage/Friendship.swift`, `FriendshipRules.swift`, `TrackerProgress.swift` (`friendshipHearts`, `spouse`, `TrackerDailyDomains`), `Packages/FarmCalc/Sources/FarmCalc/FarmDate.swift` (`absoluteDay`, weekday); tests `Packages/FarmStorage/Tests/FarmStorageTests/Friendship*Tests.swift`

## Scope

- `…/villagers/FriendshipRules.kt`: a 1:1 port of `FriendshipRules` (status, `meterFull`, gift week, stamps text, `giftedToday`, `giftsThisWeek`, `canGiftToday`, `isBirthday`, `giftMultiplier`, `decayWarning`, `isAvailable` with Kent from day 112 and Leo with Ginger Island).
- `…/villagers/FriendshipProgress.kt`: a port of `FriendshipProgress` over `FarmStore` (suspend writes, `Flow` reads per farm): `storedHearts` (clamped, nil = not set), `setHearts`, `spouseId` / `setSpouse` (entity `current`), `cap` (14 partner, 10 else), `isDating` / `setDating` (text `on`), `talkedToday` / `setTalked` (completion flag), `giftStamps`, `logGift` (refuses when `canGiftToday` is false; keeps only this week's stamps plus today's), `status`, `meterFull`, `decayWarning`.
- `…/farm/FarmDate.kt` (or in `FarmContext.kt`): `absoluteDay` (0 = Spring 1, Year 1) and weekday from a `FarmContext`, as iOS `FarmDate`.
- `…/farm/ProgressScope.kt`: domain constants `FRIENDSHIP_HEARTS = "friendshipHearts"`, `SPOUSE = "spouse"`, `FRIENDSHIP_TALKED`, `FRIENDSHIP_GIFTS`, `FRIENDSHIP_DATING` in `TrackerDomains` (the table already classifies them per-player). `DailyDomains`: the set of domains a day advance clears, containing `friendshipTalked` (iOS `AppShellCoordinator.swift:151`); if Sprint 2 has already merged a daily-reset registry, register into it instead of adding a second one.
- JVM tests porting the iOS FarmStorage friendship tests case by case (cite each iOS test name), plus a Room-backed test proving the exact rows written (domain, entity id, slot, `playerId`).

## Out of scope

- The day-advance action itself (Sprint 2 Today owns "Next day"); heart events (ASV-162); any screen.

## Acceptance criteria

- [ ] `FriendshipRulesTest`: every iOS `FriendshipRules` test case ported and passing (list of iOS test names in the file header).
- [ ] `FriendshipProgressTest` (Room in-memory): writing hearts 8 for `Abigail` stores one `tracker_progress` row `domain=friendshipHearts, entity_id=Abigail, int_value=8`; `setSpouse("Abigail")` stores `spouse/current` text `Abigail`; hearts 14 for a non-partner reads 10, and reads 14 once that villager is spouse; `logGift` twice in one week then a third refuses; on the birthday and for the spouse the third is accepted; a stamp from last week is dropped on the next write.
- [ ] Every write in this ticket for a co-op farmhand stores that player's `playerId` (per-player domains), the host's stores `""` (test).
- [ ] `absoluteDay`: Spring 1 Y1 = 0, Winter 28 Y1 = 111, Spring 1 Y2 = 112; `giftWeek` changes exactly on a Sunday (test).
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out

