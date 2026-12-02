# ASV-352: Show the bar's Report button on the fish, museum, dish and bundle pages

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-351 (the button), ASV-335 (`fish_detail_*` goldens), ASV-339 (Community Center files) |

**Backlog:** `docs/sprints/BACKLOG.md` 10.1.2, widened to the S4 pages by the plan review of #154 (deleted from the backlog by the sprint-5 plan).
**Parity row:** `docs/parity/MATRIX.md` → Fishing, Museum, Cooking, Community Center (ticked; parity gap)
**iOS reference (at `034ccf35`):** `Packages/AppShell/Sources/AppShell/AppShellCoordinator.swift:2822-2825, 2855` (the button on every pushed `ReportableScreen`); contexts: `FishDetailViewController.swift:350-351` ("Fish: <name>"), `MuseumDetailViewController.swift:166-167` ("Museum: <name>"), `CookingDetailViewController.swift:198-199` ("Dish: <name>"), `Packages/CommunityCenterFeature/Sources/CommunityCenterFeature/ItemInfoDetailViewController.swift:296-297` ("Community Center: <bundle name>").

## Scope

- ASV-351's Report button on `ui/checklists/fishing/FishDetailScreen.kt`, `ui/checklists/museum/MuseumDetailScreen.kt`, `ui/checklists/cooking/CookingDetailScreen.kt`, `ui/checklists/communitycenter/BundleScreen.kt`, each with its iOS context.

## Out of scope

- The button itself (ASV-351). S5 pages: none of the S5 iOS packages is a `ReportableScreen`.

## Acceptance criteria

- [ ] `ReportButtonS4Test`: each page's Report sends its context ("Fish: Pufferfish", "Museum: Amphibian Fossil", "Dish: Fried Egg", "Community Center: Spring Crops Bundle") to a fake composer.
- [ ] Re-recorded goldens listed (`fish_detail_*`, museum detail, dish detail, bundle).
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| | |

## Close-out

(Implementer fills.) Files: the four screens, a test, goldens. About 150 lines.
