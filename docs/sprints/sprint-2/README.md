# Sprint 2: Shell content and farm data bugs

Today, universal item detail (with "Report incorrect info"), global search, and the old app's farm data bugs (backlog section 1). Status lives in each ticket file; this README is updated by the orchestrator at sprint close. Lanes, the dependency graph and the work shared with sprint 3 are in [LANES.md](LANES.md).

**Closed 2026-11-30: all 33 tickets merged** (ASV-101 to 109, ASV-120 to 143). ASV-105 to 109 were added after planning: the wiki-sprite replacement per Mike's 2026-11-29 ruling (105), a stale-position bug on the Edit Farms list (106), and follow-ups from the ASV-104, ASV-128 and CI reviews (107 to 109). Exit demo: [demo/README.md](demo/README.md).

| Ticket | Title | Layer | Depends on | Status | PR |
|--------|-------|-------|------------|--------|----|
| ASV-101 | Stop old-screen checklist ticks from re-saving the farm's name and type | logic | — | done | #48 |
| ASV-102 | Keep the right farm id when adding, editing and deleting farms on the Edit Farms screen | logic | — | done | #50 |
| ASV-103 | List the default farm once on a fresh install | logic | — | done | #51 |
| ASV-104 | Show new-UI farm and progress changes in the old screens without a restart | logic | ASV-101, ASV-102, ASV-103 | done | #60 |
| ASV-105 | Replace the 93 wiki-sourced sprites before any release | data | — | done | #55 |
| ASV-106 | Act on the right farm after a delete on the Edit Farms list | logic | — | done | #52 |
| ASV-107 | Harden the old-screen live refresh | logic | ASV-104 | done | #68 |
| ASV-108 | Keep the backdrop visible while it re-blurs | ui | ASV-128 | done | #73 |
| ASV-109 | Stop CI failing on Robolectric downloads | infra | — | done | #77 |
| ASV-120 | Build the item graph and let later tickets type tables in their own files | data | — | done | #56 |
| ASV-121 | Add the daily-reset registry and the "Next day" write | logic | — | done | #53 |
| ASV-122 | Port the season calendar engine and type its tables | logic | ASV-120, ASV-121, ASV-161 (S3) | done | #71 |
| ASV-123 | Read the farm's open Community Center bundle slots | logic | ASV-120 | done | #62 |
| ASV-124 | Port Today's day model: snapshot, sections and aggregator | logic | ASV-161 (S3) | done | #69 |
| ASV-125 | Feed Today from the farm and the tables | logic | ASV-120, ASV-122, ASV-123, ASV-124, ASV-161 (S3), ASV-162 (S3), ASV-163 (S3) | done | #83 |
| ASV-126 | Build Today's view model | logic | ASV-120, ASV-121, ASV-123, ASV-124, ASV-161 (S3) | done | #75 |
| ASV-127 | Port the plain button, centred row, switch, slider and screen message | ui | — | done | #54 |
| ASV-128 | Port the Stardew backdrop | ui | ASV-127 | done | #64 |
| ASV-129 | Build the item detail view model | logic | ASV-120 | done | #61 |
| ASV-130 | Port "Report incorrect info" (the feedback email) | logic | — | done | #57 |
| ASV-131 | Universal item detail: the screen, "Report incorrect info", and the `item/{id}` route on every tab | ui | ASV-127, ASV-128, ASV-129, ASV-130 | done | #74 |
| ASV-132 | Item detail: "Loved by" tiles and "Needed for" | ui | ASV-131, ASV-166 (S3) | done | #87 |
| ASV-133 | Item detail: "Your status" and the domain-details row | ui | ASV-131, ASV-123 | done | #81 |
| ASV-134 | Today screen: date, Next day, Birthdays and In season now | ui | ASV-126, ASV-127, ASV-128 | done | #82 |
| ASV-135 | Today screen: the day's sections and the "Where is everyone" slider | ui | ASV-134 | done | #88 |
| ASV-136 | Put Today in the shell's Today tab | ui | ASV-121, ASV-125, ASV-131, ASV-135 | done | #91 |
| ASV-137 | Port search's text folding and edit distance | logic | — | done | #58 |
| ASV-138 | Port the search index and ranking | logic | ASV-137 | done | #63 |
| ASV-139 | Index items, villagers, bundles, recipes and museum entries, and add the search state | data, logic | ASV-120, ASV-138 | done | #67 |
| ASV-140 | Add monsters, festivals, machines, animals, crafting and buildings to search | data | ASV-139 | done | #84 |
| ASV-141 | Add quests, secret notes, skills, shops, achievements and heart events to search | data | ASV-139 | done | #86 |
| ASV-142 | Build the search results screen | ui | ASV-127, ASV-139 | done | #85 |
| ASV-143 | Put global search on every hub and open each result | ui | ASV-128, ASV-131, ASV-140, ASV-141, ASV-142 (after ASV-136 in the shell lane, file order only) | done | #93 |

`S3-16x` dependencies are sprint-3 tickets (PR #47, run by the sprint-3 orchestrator). A ticket that depends on one starts when that ticket merges.

## Exit demo (run by the orchestrator)

On the emulator, debug build, evidence in `docs/sprints/sprint-2/demo/`:

1. Seed: push a database with one farm "Demo" at Summer 13, Year 1 (standard route, Community Center, nothing ticked, selected) with `adb shell run-as`, as sprint 1's demo pushed its seed.
2. Open "Try the new app". Today shows "Summer 13, Year 1 · Saturday" under the bar "Today / Demo Farm", and "Alex" under "Birthdays today" with his loved gifts (screenshot).
3. Tap "Next day": the date reads "Summer 14, Year 1 · Sunday" and Alex is gone; the farm's stored date is Summer 14 (database query).
4. On Today, tap a loved gift of Alex's: its item detail opens with "Report incorrect info"; tap it: a mail app opens (or the "Email Not Available" dialog) with subject "Stardew Guide: Incorrect info — Item: <name>" (screenshot).
5. From the Explore hub search "pufferfsh": Pufferfish is first; open it: sell prices Regular 200g … Iridium 400g, "Needed for" Specialty Fish Bundle. From Villagers search "abig" (Abigail, villager route); from Checklists search "cc" (31 bundles).
6. ASV-104: in the new app's item detail for Parsnip, tick "Spring Crops Bundle"; switch to the old app's Community Center screen **without restarting**: Parsnip is ticked there (screenshot). Untick in the old screen; the new item detail shows it unticked on return.
7. ASV-101 to 103: on Edit Farms add, rename and delete farms, tick items on each, restart, and check every tick is on the right farm and the list shows one default farm on a fresh install.
