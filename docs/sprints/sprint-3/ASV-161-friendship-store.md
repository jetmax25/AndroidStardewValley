# ASV-161: Store friendship like iOS: hearts, spouse, dating, talked-to and gifts

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-160, S2 ASV-121 |

**Parity row:** `docs/parity/MATRIX.md` → Friendship tracker; Gifts (+ gave today)
**iOS reference (at `034ccf35`):** `Packages/FarmStorage/Sources/FarmStorage/Friendship.swift`, `FriendshipRules.swift`, `TrackerProgress.swift` (`friendshipHearts`, `spouse`, `TrackerDailyDomains`), `Packages/FarmCalc/Sources/FarmCalc/FarmDate.swift` (`absoluteDay`, `adding`), `Packages/FarmStorage/Sources/FarmStorage/FarmContext.swift:8,77` (`FarmWeekday`); tests `Packages/FarmStorage/Tests/FarmStorageTests/Friendship*Tests.swift`

## Scope

- `…/villagers/FriendshipRules.kt`: a 1:1 port of `FriendshipRules` (status, `meterFull`, gift week, stamps text, `giftedToday`, `giftsThisWeek`, `canGiftToday`, `isBirthday`, `giftMultiplier`, `decayWarning`, `isAvailable` with Kent from day 112 and Leo with Ginger Island).
- `…/villagers/FriendshipProgress.kt`: a port of `FriendshipProgress` over `FarmStore` (suspend writes, `Flow` reads per farm): `storedHearts` (clamped, nil = not set), `setHearts`, `spouseId` / `setSpouse` (entity `current`), `cap` (14 partner, 10 else), `isDating` / `setDating` (text `on`), `talkedToday` / `setTalked` (completion flag), `giftStamps`, `logGift` (refuses when `canGiftToday` is false; keeps only this week's stamps plus today's), `status`, `meterFull`, `decayWarning`.
- `…/farm/FarmDate.kt` (new file; not `FarmContext.kt`): the cross-sprint date API Sprint 2 ASV-122/124/126 build on, as iOS `Packages/FarmCalc/Sources/FarmCalc/FarmDate.swift`: `data class FarmDate(val season: Season, val day: Int, val year: Int) : Comparable<FarmDate>`, `FarmDate(absoluteDay)` (0 = Spring 1, Year 1), `absoluteDay`, `adding(days)`, `FarmDate.of(FarmContext)`; `weekday` returns ASV-160's `FarmWeekday` (`farm/FarmWeekday.kt`; iOS `FarmStorage/FarmContext.swift:8,77`).
- `…/farm/ProgressScope.kt`: domain constants `FRIENDSHIP_HEARTS = "friendshipHearts"`, `SPOUSE = "spouse"`, `FRIENDSHIP_TALKED`, `FRIENDSHIP_GIFTS`, `FRIENDSHIP_DATING` in `TrackerDomains` (the table already classifies them per-player).
- Daily reset: Sprint 2 ASV-121 owns `DailyDomains`, `FarmStore.advanceDay` and the app-start list `farm/DailyDomainRegistrations.kt`. This ticket adds `TrackerDomains.FRIENDSHIP_TALKED` to `DailyDomainRegistrations.DOMAINS` (one line; iOS `AppShellCoordinator.swift:151`). No other set, no TODO.
- JVM tests porting the iOS FarmStorage friendship tests case by case (cite each iOS test name), plus a Room-backed test proving the exact rows written (domain, entity id, slot, `playerId`).

## Out of scope

- The day-advance action and the daily registry (Sprint 2 ASV-121); heart events (ASV-162); any screen.

## Acceptance criteria

- [ ] `FriendshipRulesTest`: every iOS `FriendshipRules` test case ported and passing (list of iOS test names in the file header).
- [ ] `FriendshipProgressTest` (Room in-memory): writing hearts 8 for `Abigail` stores one `tracker_progress` row `domain=friendshipHearts, entityId=Abigail, intValue=8`; `setSpouse("Abigail")` stores `spouse/current` text `Abigail`; as iOS clamps on write (`Friendship.swift:55-57`), `setHearts(14)` for a non-partner stores 10; with Abigail as spouse `setHearts(14)` stores 14, which reads 10 after the spouse changes to Haley and 14 again after it changes back (iOS cases cited); `logGift` twice in one week then a third refuses; on the birthday and for the spouse the third is accepted; a stamp from last week is dropped on the next write.
- [ ] Every write in this ticket for a co-op farmhand stores that player's `playerId` (per-player domains), the host's stores `""` (test).
- [ ] `DailyResetFriendshipTest` (Room in-memory): with talked-to, gifts and dating rows stored for Abigail, `FarmStore.advanceDay` clears the `friendshipTalked` row and keeps the `friendshipGifts` and `friendshipDating` rows; `DailyDomainRegistrations.DOMAINS` contains `friendshipTalked`.
- [ ] `absoluteDay`: Spring 1 Y1 = 0, Winter 28 Y1 = 111, Spring 1 Y2 = 112; `giftWeek` changes exactly on a Sunday (test).
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out

