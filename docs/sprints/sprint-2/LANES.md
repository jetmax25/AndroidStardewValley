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
| ASV-143 | Global search on every hub + routing | ui | 128, 131, 140, 141, 142 (after 136 in lane S: file order only) |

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
     ├─► 141 ─┼─► 143 ◄── 128, 131   (lane S: after 136 for the shell file)
     └─► 142 ─┘
```

Critical path inside S2: 127 → 128 → 131 → 136 → 143 (the shell lane), with 136 also waiting on the Today chain 124 → 126 → 134 → 135 (gated by S3 ASV-161).

## Lanes (no two tickets in different lanes edit the same file)

| Lane | Order | Files it owns |
|---|---|---|
| G guidedata/farm | 120 ∥ 121 → 122 ∥ 123 | `guidedata/ItemGraph.kt`, `guidedata/GuideData.kt` (120 only), `guidedata/CalendarRows.kt`, `calendar/*`, `farm/{DailyReset,DayAdvance,DailyDomainRegistrations}.kt`, `farm/FarmStore.kt`, `StardewApp.kt`, `database/TrackerProgressDao.kt` (121 only), `farm/CommunityCenterSlots.kt` |
| U ui/design | 127 → 128 | `ui/design/{StardewButton,StardewRow,StardewControls,StardewMessage,StardewBackground}.kt`, `ComponentCatalog.kt`, `ComponentScreenshotTest.kt`, `docs/design-system/ANDROID.md` — serial because all touch the catalog, its screenshot test and ANDROID.md |
| T today | 124 → 125 ∥ 126 → 134 → 135 | `today/*`, `ui/today/*` (125 and 126 are different files: may run together) |
| I item detail | 129 ∥ 130 → (131 in lane S) → 132 → 133 | `itemdetail/*`, `feedback/*`, `ui/itemdetail/*` (132 and 133 both edit `ItemDetailScreen.kt`: serial) |
| Q search | 137 → 138 → 139 → 140 ∥ 141 ∥ 142 | `search/*` except `search/providers/SearchProviders.kt`, `guidedata/SynonymRows.kt`, `ui/search/{SearchResults,GlobalSearchField}.kt` |
| S shell (single writer) | 131 → 136 → 143 (143 may go before 136 if 136 is still waiting on S3; order is only for the shell file) | `ui/shell/StardewShell.kt`, `ui/shell/ShellEnvironment.kt`, `src/debug/.../ShellActivity.kt`, `dagger/{AppComponent,AppModule}.kt` (131 only), `ShellActivityTest`, `ShellScreenshotTest`, `shell_*` goldens, `search/providers/SearchProviders.kt`, `ui/search/SearchRouting.kt` |

Start set: 120, 121, 127 (then 129, 130, 137 as slots free). Lanes G, U, Q have no S3 dependency and can run first; lane T waits on S3 ASV-161 (and 125 on 162/163).

## Hotspots

- `app/build.gradle`, `gradle/libs.versions.toml`, `AndroidManifest.xml`, `StardewDatabase.kt`: **no S2 feature ticket edits them.** (130 avoids a manifest `<queries>` entry; 121 adds a DAO method, no schema change.)
- `ui/shell/StardewShell.kt`: planned for three S2 tickets (**131 first**, then 136 and 143 one at a time); as merged, five S2 tickets edited it, one at a time: 131, 133 (`8187a82`), 132 (`6bf6fd5`), 136, 143 (S3-167 between 131 and 133). Across sprints see "Files both sprints edit". `ui/shell/ShellHubs.kt`: not edited by S2.
- `dagger/AppComponent.kt` / `AppModule.kt`: 131 only (singleton `GuideData`).
- `farm/ProgressScope.kt`: **S2 adds no domain constants.** S2 reads existing `TrackerDomains` (`ccStandard`, `ccRemixed`, `museum`, `fish`) and the S3 friendship constants; `ccRemix` is a private constant in `CommunityCenterSlots.kt`.
- Goldens: `shell_today_*` re-recorded only by 136, `shell_{explore,farm,checklists,villagers}_*` only by 143; feature goldens use the prefixes `today_`, `item_`, `search_`, `component_`.

## Shared with S3

Agreed with the S3 orchestrator (2026-11-29). Cross-sprint dependencies are real `Depends on` entries in both plans.

| Piece | Owner | How the other sprint uses it |
|---|---|---|
| Daily-reset registry `DailyDomains`, `FarmStore.advanceDay`, and the app-start registration list `farm/DailyDomainRegistrations.kt` (called from `StardewApp.onCreate`) | **S2 ASV-121** | **S3 ASV-161 depends on ASV-121** and adds `TrackerDomains.FRIENDSHIP_TALKED` to `DailyDomainRegistrations.DOMAINS` (one line). No `TODO`, no second set. |
| Universal item detail + `tab/<key>/item/{id}` route on every tab (built by `ShellRoutes.item(tab, id)`) | **S2 ASV-131** | S3 ASV-171 (Gifts list) depends on it; ASV-169/170 open it with `ShellNavigator.openItem(tab, id)`. ASV-131's deps (127, 128, 129, 130) have no S3 dependency, so it can land early. |
| Villager route **`tab/<key>/villager/{name}`** in every tab's graph (`{name}` = the `Villagers.json` row `name`, URL-encoded), built by **`ShellRoutes.villager(tab, name)`** | **S3 ASV-167** registers it, only in `villagerDestinations` (`ui/villagers/VillagersNavGraph.kt`), called from every tab's graph; ASV-169 renders the villager detail there. ASV-131's Coming soon placeholder for it was removed: in Navigation 2.10.2 the last registration of a route wins (DECISIONS A11) | Every S2 villager link (item detail Loved by, Today rows, search results) navigates with `ShellNavigator.openVillager(tab, name)` (and `openItem` for items), so whichever of S2-136/143 and S3-167 merged later, nothing needed repointing. |
| Named Coming soon route `tab/<key>/soon/named/{feature}` | S2 ASV-131 | For destinations no sprint has built yet; never used for villagers. |
| Singleton `GuideData` binding (`dagger/AppModule.kt`) | S2 ASV-131 | If S3 ASV-167 needs it first, S3 adds it and ASV-131 reuses it: one binding. |
| `FarmDate`, weekday, `FriendshipRules`, `FriendshipProgress` | **S3 ASV-161** | S2 122, 124, 125, 126 depend on it; S2 does not port them. `FarmContext.advancedOneDay()` is S2's (121, in `farm/DailyReset.kt`); neither sprint edits `FarmContext.kt` for this. |
| Heart events seen | S3 ASV-162 | ASV-125 feeds the schedule resolver's `eventSeen`. |
| `ScheduleResolver`, `ScheduleTime` | S3 ASV-163 | ASV-125's "Where is everyone". |
| `StardewTileGrid` (villager tiles, column rule) | S3 ASV-166 | ASV-132's "Loved by". |
| `ListDisplayOptions` (ASV-165), `StardewFilterSheet` (ASV-177) | S3 | Not needed by S2. |

### Files both sprints edit, in a fixed order

Each pair below never runs at once. Before dispatch the orchestrator claims the ticket's files in the shared claims list (`docs/parity/PROCESS.md` "Parallelism"); a ticket whose file is claimed by the other sprint waits.

| File | Order |
|---|---|
| `docs/design-system/ANDROID.md` | S2-127 → S2-128 → S3-165 → S3-166 → S3-177 |
| `app/src/debug/.../ui/design/catalog/ComponentCatalog.kt`, `app/src/testDebug/.../catalog/ComponentScreenshotTest.kt` | S2-127 → S2-128 → S3-166 → S3-177 |
| `ui/design/StardewRow.kt` | S2-127 → S3-166 |
| `ui/design/StardewHub.kt` (only if S2-143 needs a hub slot) | S2-143 claims it at dispatch; S3 does not plan to edit it |
| `ui/shell/StardewShell.kt`, shell tests and `shell_*` goldens | S2-131 first (S3-167 moves the Villagers graph out of `StardewShell.kt` and must keep the `tab/<key>/item/{id}` route ASV-131 adds; the `tab/<key>/villager/{name}` routes are S3's `villagerDestinations`, DECISIONS A11). After it, S3-167, S2-136 and S2-143 run **one at a time in claim order**: the first to claim the file runs, the others wait for its merge and rebase on it. |
| `farm/FarmStore.kt` | S2-121 → any S3 ticket that edits it (S3-161 plans none) |
| `farm/ProgressScope.kt` | S3 only (161, 162); S2 does not edit it |
| `farm/FarmContext.kt` | neither sprint (S2-121 puts `advancedOneDay` in `farm/DailyReset.kt`) |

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
