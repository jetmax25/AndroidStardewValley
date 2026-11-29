# Sprint 3: Villagers hub

Replaces the five "Coming soon" rows of the new shell's **Villagers** hub (`ui/shell/ShellHubs.kt`, `ShellHubs.villagers`) with the iOS features at `034ccf35`: Villagers (grid, detail, marriage, children), Gifts (with "Gave as gift today"), Birthdays, Heart Events (choices, Mark Seen) and Friendship (hearts, gifts this week and today, talked-to, decay warning), plus each villager's Schedule (season, weekday, weather, all 34 villagers), reached from the villager detail as on iOS.

Status lives in each ticket file; this README is updated only by the orchestrator at sprint close. Binding: `docs/parity/DECISIONS.md`, `docs/parity/PROCESS.md`. Lanes and file ownership: `LANES.md`.

Paths below shorten `app/src/main/java/com/pickledgames/stardewvalleyguide/` to `…/` and `app/src/test/java/com/pickledgames/stardewvalleyguide/` to `test/…/`.

| Ticket | Title | Layer | Depends on |
|--------|-------|-------|------------|
| ASV-160 | Read the marriage and children tables, and check the villager tables against iOS | data | — |
| ASV-161 | Store friendship like iOS: hearts, spouse, dating, talked-to and gifts | logic | ASV-160 |
| ASV-162 | Store heart events seen and port the iOS event gating | logic | ASV-161 |
| ASV-163 | Port the iOS schedule resolver and schedule screen model | logic | ASV-160 |
| ASV-164 | Port the Villagers, Gifts and Birthdays list models | logic | ASV-160 |
| ASV-165 | Add saved list choices, filter pills and the Sort & filter sheet | ui | — |
| ASV-166 | Add the tile grid with a long-press menu, the heart meter and the hearts stepper | ui | — |
| ASV-167 | Add the Villagers tab's navigation graph | ui | — |
| ASV-168 | Build the Villagers grid | ui | ASV-164, ASV-165, ASV-166, ASV-167 |
| ASV-169 | Build the villager detail with inline gifts and "Gave as gift today" | ui | ASV-161, ASV-168 |
| ASV-170 | Add the friendship and marriage cards and the Children screen to the villager detail | ui | ASV-169 |
| ASV-171 | Build the Gifts list | ui | ASV-164, ASV-165, ASV-166, ASV-167, S2 item detail |
| ASV-172 | Build Birthdays: the season calendar and its list | ui | ASV-164, ASV-165, ASV-168 |
| ASV-173 | Build Heart Events: the list and the event page | ui | ASV-162, ASV-165, ASV-169 |
| ASV-174 | Build the villager Schedule screen | ui | ASV-162, ASV-163, ASV-165, ASV-169 |
| ASV-175 | Build the Friendship tracker and its villager editor | ui | ASV-161, ASV-165, ASV-166, ASV-167 |

"S2 item detail" is the Sprint 2 universal item detail ticket (ASV-12x, run by the Sprint 2 orchestrator). ASV-171 starts only after it merges on `master`; ASV-169 and ASV-170 wire item taps to it only if it is merged when they start, else they leave a `TODO(S2 item detail)` hook (see each ticket).

## Persisted names (identical to iOS; never change)

| Domain (`tracker_progress.domain`) | Entity id | Slot | Scope | iOS source |
|---|---|---|---|---|
| `friendshipHearts` | Villagers id (`Abigail`) | int 0…14 (nil = not set) | per-player | `TrackerProgress.swift` |
| `spouse` | `current` | text = Villagers id | per-player | `TrackerProgress.swift`, `Friendship.swift` |
| `friendshipTalked` | Villagers id | completed (daily) | per-player | `Friendship.swift` |
| `friendshipGifts` | Villagers id | text = comma-separated absolute-day stamps | per-player | `Friendship.swift` |
| `friendshipDating` | Villagers id | text `on` | per-player | `Friendship.swift` |
| `villagerEventIds` | heart event id (`133`) | completed | per-player | iOS keeps the host's in `SDFarm.villagerEventIds` and every other player's in tracker rows of this exact domain (`ProgressScope.swift` `FarmProgressColumn`) |

Saved list ids (display choices, ASV-165): `villagers` (extra `romance`), `gifts`, `gifts.villager`, `events` (extra `relevantNow`), `birthdays`, `friendship` (extras `relevantNow`, `needsAttention`). Each ticket cites the iOS constant.

## Lanes

See `LANES.md`. At most **2** implementers at once (Sprint 2 runs up to 3).

Start: ASV-160 and ASV-165 in parallel.

## Exit demo (run by the orchestrator, PROCESS "Sprint exit")

On the emulator (`Medium_Phone_API_35`, under the lock), a debug build of the sprint-end `master`, evidence in `docs/sprints/sprint-3/demo/`:

1. Open "Try the new app" → **Villagers** tab: the hub's five rows open real screens, none says "Coming soon" (screenshot of each).
2. Villagers grid → **Abigail**: detail shows birthday Fall 13, loves first; long-press a loved gift → **Gave as gift today** (screenshot).
3. Abigail's friendship card: set hearts to 8, tap **Set as spouse**; Hearts now reads "of 14" (screenshot).
4. **Schedule** from Abigail's detail: change the season pill to Summer and weather to Rain; the cards change (two screenshots).
5. **Heart Events**: Abigail's 14-heart event now listed; tick her 2-heart event (screenshot).
6. **Friendship**: Abigail's row shows "Gifted today", gifts this week 1/2 is not shown for a spouse, tick talked-to (screenshot).
7. **Birthdays**: calendar opens on the farm's season; tap a face → that villager's detail (screenshot).
8. Kill and relaunch the app: copy the database out (`adb exec-out run-as … cat databases/<db>`), and `sqlite3` lists the rows from steps 2–6 with the domains and ids in the table above (query and output committed).
9. Old app screens unchanged: the old Friendships tab opens and shows villagers (screenshot; D11).
