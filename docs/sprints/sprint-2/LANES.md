# Sprint 2 feature tickets: lanes

Today, universal item detail + "Report incorrect info", global search (MATRIX S2 rows). Tickets ASV-120…143. At most 3 implementers at once (PROCESS "Parallelism"); a ticket starts only when every `Depends on` is merged.

## Tickets

| Ticket | Title | Layer | Depends on |
|---|---|---|---|
| ASV-120 | Item graph + public `typedTable` | data | — |
| ASV-121 | Daily-reset registry + "Next day" write | logic | — |
| ASV-122 | Calendar engine + its tables | logic | 120, 121, S3 161 |
| ASV-123 | Community Center open slots | logic | 120 |
| ASV-124 | Today day model (snapshot, aggregator) | logic | S3 161 |
| ASV-125 | Today data source over farm and tables | logic | 120, 122, 123, 124, S3 161, 162, 163 |
| ASV-126 | Today view model | logic | 120, 121, 123, 124, S3 161 |
| ASV-127 | Button, centred row, switch, slider, message | ui | — |
| ASV-128 | Backdrop | ui | 127 |
| ASV-129 | Item detail view model | logic | 120 |
| ASV-130 | Report incorrect info (feedback email) | logic | — |
| **ASV-131** | **Universal item detail: screen, report, `item/{id}` route** | ui | 127, 128, 129, 130 |
| ASV-132 | Item detail: Loved by, Needed for | ui | 131, S3 166 |
| ASV-133 | Item detail: Your status, domain row | ui | 131, 123 |
| ASV-134 | Today screen: header, birthdays, in season | ui | 126, 127, 128 |
| ASV-135 | Today sections + time slider | ui | 134 |
| ASV-136 | Today tab in the shell | ui | 121, 125, 131, 135 |
| ASV-137 | Search text folding + edit distance | logic | — |
| ASV-138 | Search index + ranking | logic | 137 |
| ASV-139 | Core search entities + search state | data | 120, 138 |
| ASV-140 | Search providers: world (6) | data | 139 |
| ASV-141 | Search providers: progress (6) | data | 139 |
| ASV-142 | Search results screen | ui | 127, 139 |
| ASV-143 | Global search on every hub + routing | ui | 128, 131, 136, 140, 141, 142 |

## Dependency graph

```
120 ──┬─ 122 ◄── 121, S3-161
      ├─ 123 ──┬─────────────────────────────┐
      ├─ 129 ──┐                             │
      └─ 139 ◄─┼── 138 ◄── 137               │
               │                             │
127 ─ 128 ─────┼─► 131 ◄── 130               │
               │    ├─► 132 ◄── S3-166       │
               │    └─► 133 ◄────────────────┤
S3-161 ─► 124 ─┴─► 125 ◄── 122, 123, S3-162, S3-163
          124 ───► 126 ◄── 120, 121, 123 ──► 134 ─► 135 ─► 136 ◄── 125, 131, 121
139 ─┬─► 140 ─┐
     ├─► 141 ─┼─► 143 ◄── 128, 131, 136
     └─► 142 ─┘
```

Critical path inside S2: 127 → 128 → 131 → 136 → 143 (the shell lane), with 136 also waiting on the Today chain 124 → 126 → 134 → 135 (gated by S3 ASV-161).

## Lanes (no two tickets in different lanes edit the same file)

| Lane | Order | Files it owns |
|---|---|---|
| G guidedata/farm | 120 ∥ 121 → 122 ∥ 123 | `guidedata/ItemGraph.kt`, `guidedata/GuideData.kt` (120 only), `guidedata/CalendarRows.kt`, `calendar/*`, `farm/DailyReset.kt`, `farm/DayAdvance.kt`, `database/TrackerProgressDao.kt` (121 only), `farm/CommunityCenterSlots.kt` |
| U ui/design | 127 → 128 | `ui/design/{StardewButton,StardewRow,StardewControls,StardewMessage,StardewBackground}.kt`, `ComponentCatalog.kt`, `ComponentScreenshotTest.kt`, `docs/design-system/ANDROID.md` — serial because all touch the catalog, its screenshot test and ANDROID.md |
| T today | 124 → 125 ∥ 126 → 134 → 135 | `today/*`, `ui/today/*` (125 and 126 are different files: may run together) |
| I item detail | 129 ∥ 130 → (131 in lane S) → 132 → 133 | `itemdetail/*`, `feedback/*`, `ui/itemdetail/*` (132 and 133 both edit `ItemDetailScreen.kt`: serial) |
| Q search | 137 → 138 → 139 → 140 ∥ 141 ∥ 142 | `search/*` except `search/providers/SearchProviders.kt`, `guidedata/SynonymRows.kt`, `ui/search/{SearchResults,GlobalSearchField}.kt` |
| S shell (single writer) | 131 → 136 → 143 | `ui/shell/StardewShell.kt`, `ui/shell/ShellEnvironment.kt`, `src/debug/.../ShellActivity.kt`, `dagger/{AppComponent,AppModule}.kt` (131 only), `ShellActivityTest`, `ShellScreenshotTest`, `shell_*` goldens, `search/providers/SearchProviders.kt`, `ui/search/SearchRouting.kt` |

Start set: 120, 121, 127 (then 129, 130, 137 as slots free). Lanes G, U, Q have no S3 dependency and can run first; lane T waits on S3 ASV-161 (and 125 on 162/163).

## Hotspots

- `app/build.gradle`, `gradle/libs.versions.toml`, `AndroidManifest.xml`, `StardewDatabase.kt`: **no S2 feature ticket edits them.** (130 avoids a manifest `<queries>` entry; 121 adds a DAO method, no schema change.)
- `ui/shell/StardewShell.kt`: edited by exactly three S2 tickets, in order **131 → 136 → 143**. `ui/shell/ShellHubs.kt`: not edited by S2.
- `dagger/AppComponent.kt` / `AppModule.kt`: 131 only (singleton `GuideData`).
- `farm/ProgressScope.kt`: **S2 adds no domain constants.** S2 reads existing `TrackerDomains` (`ccStandard`, `ccRemixed`, `museum`, `fish`) and the S3 friendship constants; `ccRemix` is a private constant in `CommunityCenterSlots.kt`.
- Goldens: `shell_today_*` re-recorded only by 136, `shell_hub_*` only by 143; feature goldens use the prefixes `today_`, `item_`, `search_`, `component_`.

## Shared with S3

| Piece | Owner | How the other sprint uses it |
|---|---|---|
| Daily-reset registry `DailyDomains` + `FarmStore.advanceDay` (`farm/DailyReset.kt`, `farm/DayAdvance.kt`) | **S2 ASV-121** | S3 ASV-161 calls `DailyDomains.register("friendshipTalked")` at app start instead of adding its own set. If ASV-161 merges first, it adds the registration once ASV-121 lands (one line). |
| Universal item detail + `item/{id}` route on every tab | **S2 ASV-131** | S3 ASV-171 (Gifts list) starts after it; ASV-169/170 call `openItem(id)` from the shell environment. ASV-131's deps (127, 128, 129, 130) have no S3 dependency, so it can land early. |
| Named Coming soon route `tab/<key>/soon/named/{feature}` | S2 ASV-131 | S3 ASV-167 replaces the "Villagers" destinations S2 points at (Today villager rows, item detail Loved by, search villager results). |
| `FarmDate`, weekday, `FriendshipRules`, `FriendshipProgress` | **S3 ASV-161** | S2 122, 124, 125, 126 depend on it; S2 does not port them. `FarmContext.advancedOneDay()` is S2's (121, in its own file). |
| Heart events seen | S3 ASV-162 | ASV-125 feeds the schedule resolver's `eventSeen`. |
| `ScheduleResolver`, `ScheduleTime` | S3 ASV-163 | ASV-125's "Where is everyone". |
| `StardewTileGrid` (villager tiles, column rule) | S3 ASV-166 | ASV-132's "Loved by". |
| `ListDisplayOptions`, `StardewFilterSheet` | S3 ASV-165 | Not needed by S2. |
| Shell edits | both | S2: 131, 136, 143 (in that order). S3: ASV-167. Never two open at once; whichever opens second rebases on the first. |

---

## Farm data bug lane (ASV-101 to ASV-104)

Tickets ASV-101 to ASV-104 (backlog items 1.1 to 1.5). Citations in the tickets are `master` at `33b07fd`.

## Files per ticket

| Ticket | Main files | New test file | Depends on |
|---|---|---|---|
| ASV-101 ticks write only progress (1.1) | `repositories/FarmRepository.kt` | `repositories/FarmRepositoryTickTest.kt` | — |
| ASV-102 Edit Farms ids and selection (1.2, 1.3) | `repositories/FarmRepository.kt`, `fragments/EditFarmsFragment.kt` | `repositories/FarmRepositoryEditFarmsTest.kt` | — |
| ASV-103 one farm on first launch (1.4) | `repositories/FarmRepository.kt` | `repositories/FarmRepositoryFirstLoadTest.kt` | — |
| ASV-104 old screens see new-UI writes (1.5) | `repositories/FarmRepository.kt`, `farm/LegacyChecklistAdapter.kt`, `dagger/RepositoryModule.kt`, new `database/TableChanges.kt` | `repositories/FarmRepositoryRefreshTest.kt` | ASV-101, ASV-102, ASV-103 |

Paths are under `app/src/main/java/com/pickledgames/stardewvalleyguide/` (tests under `app/src/test/java/…`).

## Lanes

**None of the four can run in parallel with another:** every one edits `FarmRepository.kt`. They form one serial lane:

| Lane | Order | Why this order |
|---|---|---|
| Farm data | ASV-101 → ASV-102 → ASV-103 → ASV-104 | 101 is the smallest and is needed before S6 farm settings; 102 and 103 have no logical dependency on each other or on 101 (order is only for the shared file); 104 depends on all three (its refresh relies on correct ids, a single first load and no stale tick write). |

ASV-101, 102 and 103 each seed their test farms through `FarmDao` so their tests do not depend on each other's fixes; any order among them works if the orchestrator prefers another.

## Files other sprint-2 lanes must not touch while this lane runs

`repositories/FarmRepository.kt`, `fragments/EditFarmsFragment.kt`, `farm/LegacyChecklistAdapter.kt`, `dagger/RepositoryModule.kt` (a single-writer hotspot for any ticket that adds a repository). The lane touches no `app/build.gradle`, `libs.versions.toml`, `AndroidManifest.xml` or Room database class, so it can run beside any sprint-2 ticket that avoids the four files above (for example the art-cache, design-system and CI backlog items).
