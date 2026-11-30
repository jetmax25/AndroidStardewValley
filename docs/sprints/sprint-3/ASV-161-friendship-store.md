# ASV-161: Store friendship like iOS: hearts, spouse, dating, talked-to and gifts

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | ASV-160, S2 ASV-121 |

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

- [x] `FriendshipRulesTest`: every iOS `FriendshipRules` test case ported and passing (list of iOS test names in the file header).
- [x] `FriendshipProgressTest` (Room in-memory): writing hearts 8 for `Abigail` stores one `tracker_progress` row `domain=friendshipHearts, entityId=Abigail, intValue=8`; `setSpouse("Abigail")` stores `spouse/current` text `Abigail`; as iOS clamps on write (`Friendship.swift:55-57`), `setHearts(14)` for a non-partner stores 10; with Abigail as spouse `setHearts(14)` stores 14, which reads 10 after the spouse changes to Haley and 14 again after it changes back (iOS cases cited); `logGift` twice in one week then a third refuses; on the birthday and for the spouse the third is accepted; a stamp from last week is dropped on the next write.
- [x] Every write in this ticket for a co-op farmhand stores that player's `playerId` (per-player domains), the host's stores `""` (test).
- [x] `DailyResetFriendshipTest` (Room in-memory): with talked-to, gifts and dating rows stored for Abigail, `FarmStore.advanceDay` clears the `friendshipTalked` row and keeps the `friendshipGifts` and `friendshipDating` rows; `DailyDomainRegistrations.DOMAINS` contains `friendshipTalked`.
- [x] `absoluteDay`: Spring 1 Y1 = 0, Winter 28 Y1 = 111, Spring 1 Y2 = 112; `giftWeek` changes exactly on a Sunday (test).
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| `FarmDate`'s fields are in iOS order, `FarmDate(day, season, year = 1)`, not the Scope's `(season, day, year)`; callers use named arguments. | The dispatch brief asks for iOS `FarmDate.swift` ported faithfully, field order included; no merged code calls it yet, and named arguments make either order read the same. |
| `FarmDate(absoluteDay)` is a secondary constructor; iOS `days(until:)` is `daysUntil(other)`; `description` is `toString()` (`"fall 13, year 2"`); `DAYS_PER_SEASON` / `DAYS_PER_YEAR` are companion constants. | Idiomatic Kotlin for the same API. |
| `FarmDate` range checks throw `IllegalArgumentException` (`require`) where iOS traps (`precondition`): day 1…28, year ≥ 1, absolute day ≥ 0; `adding` past Spring 1 Y1 throws too. | Same contract; so `weekday` never calls `FarmWeekday.ofDay(0)`. |
| `FarmDate.of(FarmContext)` clamps the context first (`FarmContext.clamped()`). | `FarmStore` stores clamped contexts; a hand-built out-of-range context must not throw. |
| `FriendshipProgress(store, farmId, playerId = "")` is bound to one farm and player; reads are `Flow`s, writes suspend. `logGift` and `setHearts` read the current slots with `FarmStore.slots` before writing. | "Suspend writes, `Flow` reads per farm" (Scope); the per-player domains route through `ProgressScope.storedPlayerId`. |
| `logGift` runs under a process-wide `Mutex`. | iOS runs it on the main actor; the lock keeps its read-check-write from interleaving across coroutines. |
| Villagers are `guidedata.VillagerRow` (`marriageable` = iOS `canMarry`), birthdays `guidedata.Birthday` (season string; a null season never matches), marriage kind `MarriageKind` from ASV-160. | Existing Android types for the same rows; no new villager type. |
| iOS's `RecordingTrackerStore` write counts are ported by counting `FarmStore` clock reads (one per write) plus the rows' `completed` flags. | `FarmStore` is a final class; the clock is its one per-write hook. |
| `ProgressScope.TABLE` keeps its string literals; only the five `TrackerDomains` constants were added. | Claimed edit is "constants only"; the table already classifies them per-player (asserted in `FriendshipProgressTest`). |

## Close-out

- `farm/FarmDate.kt` (new): iOS `FarmDate` with `absoluteDay`, `FarmDate(absoluteDay)`, `adding`, `daysUntil`, `startOfSeason`, `Comparable`, range checks, `weekday` (ASV-160 `FarmWeekday`), `FarmDate.of(FarmContext)`.
- `villagers/FriendshipRules.kt`: 1:1 port of `FriendshipRules` and `FriendshipStatus`.
- `villagers/FriendshipProgress.kt`: port of `FriendshipProgress` over `FarmStore` (hearts clamped on write and read, spouse under `current`, dating `on`, talked-to flag, gift stamps, `logGift`, `status`, `meterFull`, `decayWarning`).
- `farm/ProgressScope.kt`: `TrackerDomains.FRIENDSHIP_HEARTS`, `SPOUSE`, `FRIENDSHIP_TALKED`, `FRIENDSHIP_GIFTS`, `FRIENDSHIP_DATING`.
- `farm/DailyDomainRegistrations.kt`: `TrackerDomains.FRIENDSHIP_TALKED` added to `DOMAINS`.
- Tests: `FriendshipRulesTest` (17, all 16 iOS `FriendshipRulesTests` cases + stamps text), `FriendshipProgressTest` (17: exact rows, clamps, gifts, co-op `playerId`, all 7 iOS `FriendshipProgressTests` cases), `FarmDateTest` (6: both iOS `FarmDateTests` cases, absolute days, Sunday gift week, weekday, range checks), `DailyResetFriendshipTest` (2).

