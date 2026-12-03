# ASV-352: Show the bar's Report button on the fish, museum, dish and bundle pages

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | ASV-351 (the button), ASV-335 (`fish_detail_*` goldens), ASV-339 (Community Center files), ASV-348 (`CookingDetailScreen.kt`, `BundleScreen.kt`) |

**Backlog:** `docs/sprints/BACKLOG.md` 10.1.2, widened to the S4 pages by the plan review of #154 (deleted from the backlog by the sprint-5 plan).
**Parity row:** `docs/parity/MATRIX.md` → Fishing, Museum, Cooking, Community Center (ticked; parity gap)
**iOS reference (at `034ccf35`):** `Packages/AppShell/Sources/AppShell/AppShellCoordinator.swift:2822-2825, 2855` (the button on every pushed `ReportableScreen`); contexts: `FishDetailViewController.swift:350-351` ("Fish: <name>"), `MuseumDetailViewController.swift:166-167` ("Museum: <name>"), `CookingDetailViewController.swift:198-199` ("Dish: <name>"), `Packages/CommunityCenterFeature/Sources/CommunityCenterFeature/ItemInfoDetailViewController.swift:296-297` ("Community Center: <bundle name>").

## Scope

- ASV-351's Report button on `ui/checklists/fishing/FishDetailScreen.kt`, `ui/checklists/museum/MuseumDetailScreen.kt`, `ui/checklists/cooking/CookingDetailScreen.kt`, `ui/checklists/communitycenter/BundleScreen.kt`, each with its iOS context.
- Context form, as iOS's tests assert (`ReportAndReviewTests.swift:164-186`: "Community Center: Spring Crops", "Museum: Quartz", "Fish: Albacore"): the bundle context is "Community Center: " + the bundle's name **without** its trailing " Bundle" (Android's title is `Bundles.json`'s "Spring Crops Bundle"; iOS's `bundle.name` reads "Spring Crops"); the others use the row's name as shown.

## Out of scope

- The button itself (ASV-351). S5 pages: none of the S5 iOS packages is a `ReportableScreen`.

## Acceptance criteria

- [x] `ReportButtonS4Test`: each page's Report sends its context ("Fish: Albacore", "Museum: Quartz", "Dish: Fried Egg", "Community Center: Spring Crops"; **amended** to "Community Center: Spring Crops Bundle", see Decisions) to a fake composer.
- [x] Re-recorded goldens listed (`fish_detail_*`, museum detail, dish detail, bundle).
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| The bundle context is "Community Center: " + the bundle's name **as its bar shows it** ("Community Center: Spring Crops Bundle", "Community Center: 2,500 Bundle"), not the name less " Bundle" as Scope says; the first criterion's expected string is amended to match. | iOS sends `"Community Center: \(bundle.name)"` with no stripping (`ItemInfoDetailViewController.swift:297`), and a shipping farm's `bundle.name` is `Bundles.json`'s row name ("Spring Crops Bundle", seeded by `ContentFarmSeeder.swift:143`; Realm-migrated farms carry the same names from `CommunityCenter.plist`). iOS's test reads "Spring Crops" only because it stubs a bundle of that name (`ReportAndReviewTests.swift:24`). The planning note's "2,500g" is the vault bundle's one item, not the bundle. Jury of 3 independent subagents: 3–0 for this reading (88–90 %). |
| `villagerReport` generalised into one shared `stardewReport(feedback, context)` (`ui/design/StardewReportButton.kt`); `villagerReport` now delegates to it. | One action for every reportable page instead of a copy per feature; the villager pages' behaviour is unchanged. |
| `ChecklistsDependencies` gains `feedback: FeedbackComposer? = null`, filled from the shell environment in `rememberChecklistsDependencies`. | As ASV-351 did for `VillagersDependencies`; the default keeps the 44 existing constructions and every list golden unchanged; no composer, no button. |
| The museum page, which has no bar title yet, gets a bar strip holding `StardewReportButton` alone at its trailing edge, fixed above the scrolling page; its goldens move down by the strip. | iOS's museum detail has a navigation bar with Report (`MuseumDetailViewController.swift:65`, title = item name); the header fills the page's width, so an overlay would cover it. Adding the bar title itself is out of scope (Follow-up). The button appears once the entry resolves. |
| `StardewBarTitle` keeps the title's height when it carries the button (was the taller of title and button). | A one-line title with no farm line (fish, dish) is shorter than the 44 dp hit box, so the whole page moved down; iOS's bar does not grow for its button. Now only the Report word's box changes on those goldens; the villager and component goldens (titles with a farm line) are unchanged. |

Out-of-ticket edits: `ui/design/StardewReportButton.kt` (shared action), `ui/design/StardewHub.kt` (bar height), `ui/villagers/VillagerDetailScreen.kt` (`villagerReport` delegates), `ui/checklists/ChecklistsNavGraph.kt` (`feedback`), the four screenshot tests' deps (a composer), `docs/design-system/ANDROID.md` (Bar title row, golden list).

## Close-out

- The fish, dish and bundle pages pass `onReport` to their `StardewBarTitle`; the museum page places `StardewReportButton` in a bar strip. Each reads its context on tap: `FishDetailMetric.reportContext`, `MuseumDetailStrings.reportContext`, `CookingDetailMetric.reportContext`, `BundleScreenMetric.reportContext`.
- `ReportButtonS4Test` (`app/src/test/.../ui/checklists/`): in the shell, each page pushed by its route has one Report, a button announced "Report incorrect info", whose tap sends its context as a data issue; the subject is iOS's "Stardew Guide: Incorrect info — <context>" and the body starts "Screen and item: <context>"; a second test pins the money bundle ("Community Center: 2,500 Bundle").
- Goldens re-recorded: `fish_detail_{light,dark}`, `fish_detail_legendary_light`, `cooking_detail_{light,dark}`, `cooking_detail_sashimi_light`, `cc_bundle_{light,dark}`, `cc_bundle_remixed_pick_note_light` (only the word's box differs from master); `museum_detail_{light,dark}`, `museum_detail_lost_book_light` (the new bar strip moves the page down).
- Follow-up: the museum page has no bar title (iOS `title = item.name`).
