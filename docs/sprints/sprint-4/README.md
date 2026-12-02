# Sprint 4: Checklists hub, part 1

Community Center (standard, remixed, Joja, shopping list), Museum, Fishing, Cooking (part A, ASV-200–220) and Crafting, Quests & special orders, Secret notes, Books / Raccoon / Fish Ponds (part B, ASV-240–261). Status lives in each ticket; lanes and shared files in [LANES.md](LANES.md). Persisted tracker domains are the exact iOS names (or the ASV-008 ids for `ccStandard`/`museum`/`fish`).

| Ticket | Title | Layer | Depends on | Status | PR |
|--------|-------|-------|------------|--------|----|
| ASV-200 | Add the Checklists tab's navigation graph and route its hub rows, item domains and search results | ui | — (S2 ASV-131, ASV-143 and S3 ASV-167 are merged) | done | #100 |
| ASV-201 | Build the Community Center rooms, bundles and slot choices over the farm's progress | logic | — (S2 ASV-123 merged) | done | #99 |
| ASV-202 | Port the Community Center list model: season, Missing \| All, sort and search | logic | ASV-201 | done | #107 |
| ASV-203 | Port the Joja route checklist model | logic | — | done | #127 |
| ASV-204 | Port "What can I fill this season": the bundle shopping list model | logic | ASV-201 | done | #129 |
| ASV-205 | Port the Museum list model over the farm's donations | logic | — | done | #106 |
| ASV-206 | Port the Fishing filters and list model: season, location, weather, time of day | logic | — | done | #110 |
| ASV-207 | Store dishes cooked as iOS does, port the Cooking list model, and add "Cooked" to item status | logic | ASV-208 | done | #108 |
| ASV-208 | Add custom sorts and the High / Low order section to the Sort & filter menu | ui | — (S3 ASV-165, ASV-177 merged) | done | #98 |
| ASV-209 | Add the Stardew menu button: a button whose drop-down marks the chosen option | ui | ASV-208 (shared `ANDROID.md`; file order only) | done | #109 |
| ASV-210 | Add the Stardew stats block: quality rows of price, health and energy | ui | ASV-209 (shared catalog files and `ANDROID.md`; file order only) | done | #116 |
| ASV-211 | Build the Community Center screen: bundles, season pills and the remixed slot picker | ui | ASV-200, ASV-201, ASV-202, ASV-209 | done | #132 |
| ASV-212 | Build the bundle screen: one bundle's items with seasons, Traveling Cart and Details | ui | ASV-211 (shared `CommunityCenterRoutes.kt`; also needs ASV-201, ASV-202) | done | #139 |
| ASV-213 | Show the Joja checklist on the Community Center screen for a Joja-route farm | ui | ASV-203, ASV-212 (file order in the CC screens lane; needs ASV-211) | done | #143 |
| ASV-214 | Build "What can I fill this season" | ui | ASV-204, ASV-213 (file order: shared `CommunityCenterRoutes.kt`, `CommunityCenterStrings.kt`; needs ASV-211) | done | #146 |
| ASV-215 | Build the Museum list | ui | ASV-200, ASV-205 | done | #113 |
| ASV-216 | Build the museum detail and open it from item detail and search | ui | ASV-215 (shared `MuseumRoutes.kt`; also needs ASV-205) | done | #122 |
| ASV-217 | Build the Fishing list with its season pills and Location, Weather and Time of day filters | ui | ASV-200, ASV-206 | done | #121 |
| ASV-218 | Build the fish detail and open it from item detail | ui | ASV-206, ASV-210, ASV-217 (shared `FishingRoutes.kt`) | done | #128 |
| ASV-219 | Build the Cooking list | ui | ASV-200, ASV-207 | done | #114 |
| ASV-220 | Build the dish detail with its ingredient tiles and open it from item detail | ui | ASV-207, ASV-210, ASV-219 (shared `CookingRoutes.kt`) | done | #126 |
| ASV-240 | Bind the part-B rows, detail routes, search kinds and Books details in the Checklists nav graph | ui | ASV-200 | done | #105 |
| ASV-241 | Port the tracker list's rules (rows, sections, empty state, menu) | logic | — | done | #101 |
| ASV-242 | Add the tracker list screen (progress plank, pinned header, sections, check-off rows) | ui | ASV-241, ASV-210 (shared `ANDROID.md` and catalog files only) | done | #125 |
| ASV-243 | Add the fact card and the stepper card components | ui | ASV-242 (shared catalog files only) | done | #130 |
| ASV-244 | Store crafted, learned and materials, and port the recipe list model | logic | — | done | #103 |
| ASV-245 | Port the "Ingredients I have" picker and recipe detail models | logic | ASV-244 | done | #111 |
| ASV-246 | Build the Crafting recipe list | ui | ASV-240, ASV-243, ASV-244 | done | #133 |
| ASV-247 | Build the "Ingredients I have" picker and the recipe page | ui | ASV-243, ASV-245, ASV-246 (`CraftingRoutes.kt`) | done | #144 |
| ASV-248 | Read the quest and special-order tables, store their progress, and port the countdown | data | — | done | #102 |
| ASV-249 | Port the quests catalog: relevance, boards, start rules, active orders | logic | ASV-248 | done | #112 |
| ASV-250 | Port the quests list, board list and quest page models | logic | ASV-241, ASV-249 | done | #118 |
| ASV-251 | Show the special orders under way on Today | logic | ASV-248 | done | #123 |
| ASV-252 | Build the Quests list and the two special-order boards | ui | ASV-240, ASV-242, ASV-243, ASV-250 | done | #135 |
| ASV-253 | Build the quest and special-order page | ui | ASV-252 (`QuestsRoutes.kt`, `ActiveOrdersSection.kt`) | done | #140 |
| ASV-254 | Store found and solved notes, count Lost Books from the Museum, and port the notes models | logic | ASV-241 | done | #119 |
| ASV-255 | Build the Secret Notes checklist and the note page | ui | ASV-240, ASV-242, ASV-243, ASV-254 | done | #141 |
| ASV-256 | Read the books, raccoon request and fish pond tables, and store their progress | data | — | done | #104 |
| ASV-257 | Port the books and raccoon request models | logic | ASV-241, ASV-248 (`quest` domain constant), ASV-256 | done | #124 |
| ASV-258 | Port the fish pond models: capacities, open quest, my ponds | logic | ASV-241, ASV-256 | done | #120 |
| ASV-259 | Build the Books checklist and the book page | ui | ASV-240, ASV-242, ASV-243, ASV-257 | done | #142 |
| ASV-260 | Build the Raccoon Requests checklist and the request page | ui | ASV-257, ASV-259 (`ExtrasRoutes.kt`) | done | #148 |
| ASV-261 | Build Fish Ponds: the root, the two lists and the pond page | ui | ASV-240, ASV-242, ASV-243, ASV-258, ASV-259 (`ExtrasItemGroup.kt`) | done | #151 |
| ASV-262 | Keep the unit-test JVM's JIT away from the Compose method that crashes JDK 21.0.2 on Apple silicon | infra | — | done | #117 |
| ASV-263 | Close the unit tests' in-memory database only after its collectors stop | infra | — | done | #137 |
| ASV-264 | Make Community Center quality rows resolve to their base item | logic+ui | ASV-204, ASV-211 | done | #136 |
| ASV-265 | Give the row a control slot inside its glass, and move the bundle screen's Details button into it | ui | ASV-212 | done | #147 |
| ASV-266 | Move the remaining unit tests onto the RoomTestDb rule | infra | ASV-263 | done | #149 |

## Exit demo (run by the orchestrator)

On the emulator (debug build, "Try the new app" → Checklists): every Checklists hub row opens its screen (no "Coming soon" left for CC, Museum, Fishing, Cooking, Crafting, Quests, Secret notes, Books, Raccoon), and so does the Farm hub's Fish Ponds row; tick an item in each, restart, and confirm it persisted; a Community Center check made in the new UI shows in the old app's Community Center screen without a restart (ASV-104), and vice versa; global search opens each checklist kind's screen.

## Closed

Every ticket above is merged: 48 tickets, 48 PRs (#98 to #151; the PR column maps each, from `gh pr list --state merged --limit 200 --json number,title`). ASV-262 to 266 were added during the sprint (the test JVM's JIT crash, the test database teardown, Community Center quality rows, the row's control slot, the remaining tests on `RoomTestDb`). Exit demo evidence and result: [demo/README.md](demo/README.md). Follow-ups: `docs/sprints/BACKLOG.md` section 9.
