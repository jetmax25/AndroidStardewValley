# Sprint 8 triage of the S8 backlog rows

Checked on `plan/sprints-8-9` (= `origin/master` `d7b15b33`), 38 rows. "Holds" = still true on this tree (by reading the code; no tests were run). BACKLOG.md is not edited here: the planning PR removes the rows it takes.

Verdicts: **fix** (ticket), **ads writer** (ASV-600 to 609), **dies S9**, **no ticket**.

| Row | Subject | Holds? | Verdict | Ticket or reason |
|---|---|---|---|---|
| 5.9 | Ads behind UMP and Pro | not checked | ads writer | ASV-605 |
| 5.10 | Age-gate leftovers | not checked | ads writer | ASV-608 |
| 8.3.6 | Check-off hook | not checked | ads writer | ASV-603 |
| 10.5.1 | Gift fires quiet period | not checked | ads writer | ASV-603 |
| 15.4 | `getSelectedFarm()` off the main thread | yes | dies S9 | Its only callers are the old Community Center, Fishing and Museum fragments; `getFarms()`'s other caller is Edit Farms |
| 15.8 | No item-missing fallback | yes | no ticket | Latent: every shipped link carries a known id |
| 15.9 | Java vs Swift character classes | yes | no ticket | Inputs are game names and ASCII ids, so no player effect. Warning for any later fix: `(?U)` is unsupported by Android's regex engine |
| 15.10 | More bar before attributions, route untested | yes (screen-level case exists, route is not) | fix | ASV-634 |
| 15.11 | "Show on map" resolved each visit | yes | no ticket | No visible effect: the 9:00 AM place does not depend on the player |
| 15.12 | Two list writes unpinned under co-op | yes | fix | ASV-633 |
| 15.13 | `readOnly` defaults to the host | yes | fix | ASV-633 |
| 15.17 | UMP presenter notes | not checked | ads writer | ASV-605 |
| 15.18 | One-frame wrong "Current" mark | yes | no ticket | One frame; no write follows |
| 15.20 | Achievements "Database is closed" flake | yes (on PROCESS's list) | fix | ASV-631 |
| 15.21 | Stardrop inputs mapped twice | yes | no ticket | Both call the one rule function; refactor only |
| 15.22 | `setSpouse` lock unpinned | yes | no ticket | `setSpouse` has no production caller |
| 15.23 | Content pack and shell pins and KDocs | yes (spot-checked) | no ticket | Test seams, KDoc wording and debug-only code |
| 15.24 | To-do link doc and test gaps | yes | fix | ASV-634 |
| 15.25 | `paths` map allocated per item | yes | no ticket | An empty map per item; the read is already capped |
| 15.26 | Steppers step from the drawn value; primary farm long press | yes | no ticket | A lost tap needs two taps inside one store round trip; a tap selects the farm, and ASV-543 pinned "a long press is not a tap" |
| 15.29 | Notes count read twice; hand-built roster JSON | yes | no ticket | One-frame count; bytes are correct today |
| 15.30 | Lock check ignores a test's own databases | yes | no ticket | Only the precision of a test failure message |
| 16.1.1 | Skull Cavern luck written row by row | yes | fix | ASV-630 |
| 16.2.1 | Two copies of the list layout | yes | no ticket | Refactor of a shared design file the features use; the field rebuild happens only during a momentary load |
| 16.2.5 | Perfection loads all island tables | yes | no ticket | `GuideData` caches each parse; only row mapping repeats |
| 16.3.1 | Island page test gaps | yes (not re-run) | no ticket | Breadth pins on screens that write through already-tested models |
| 16.3.2 | Island Trader test gaps | yes (not re-run) | no ticket | The screen writes nothing |
| 16.3.3 | No co-op walnut tick with Perfection open | yes | no ticket | Covered in two halves: the live update and the farmhand reading the host's walnuts (`PerfectionCalculatorTest`) |
| 16.3.4 | No model-level two-thread stepper case | yes | fix | ASV-630 |
| 16.3.6 | Floor browser dispose and route pins | yes (not re-run) | no ticket | Test breadth; no known defect |
| 16.3.7 | Weak luck label and picker pins | yes | fix | ASV-630 |
| 16.4.1 | Added-player read flake | yes | fix | ASV-631 |
| 16.4.2 | Focused-map route flake | yes, cause unknown | fix (harden) | ASV-631 |
| 16.4.3 | 1 s first-farm wait flake | yes | fix | ASV-632 |
| 16.4.4 | A new lock map can be missed | yes (all 18 are listed today) | fix | ASV-634 |
| 17.1 | Banner never shows | not checked | ads writer | ASV-608 group: stays open, the banner stays hidden until the cut-over (ASV-608 decision) |
| 17.2 | Interstitial after Pro | not checked | ads writer | ASV-608 |
| 17.3 | Pro never cleared | not checked | ads writer | ASV-601 |

No row was found already fixed. Rows still tagged S2 or S4 are outside this triage.
