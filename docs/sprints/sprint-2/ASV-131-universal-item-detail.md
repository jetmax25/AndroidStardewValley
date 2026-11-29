# ASV-131: Universal item detail: the screen, "Report incorrect info", and the `item/{id}` route on every tab

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-127, ASV-128, ASV-129, ASV-130 |

**This is the "S2 universal item detail" ticket S3 waits on** (ASV-171 Gifts list; ASV-169/170 item taps). It lands the route and the screen; ASV-132 and ASV-133 fill sections into the same screen without shell edits.

**Parity row:** `docs/parity/MATRIX.md` → Universal item detail + Report incorrect info
**iOS reference (at `034ccf35`):** `Packages/ItemDetailFeature/Sources/ItemDetailFeature/ItemDetailView.swift:25-97` (body, missing item, header, "How to get it now" with the "Show all seasons" switch), `:174-178` (report button), `:210-273` (`SellPrices`: each price beside the `Gold` icon on a card); `ItemDetailFeature.swift:84-122` (re-read on every appearance); `AppShellCoordinator.swift:2301-2346` (`openItem` single entry), `:2426-2465` (`makeItemScreen`: report → `presentReportIssue`).

## Scope

- `ui/itemdetail/ItemDetailScreen.kt`: on the backdrop (ASV-128), scrolling: `StardewDetailHeader(name, Sprite(spriteKey), line = category)`; the sell-price card (`Gold` art at 18 dp scaled, quality left, price right; stacked at the largest font scales); plank "How to get it now" with the empty/out-of-season message (centred row), source rows (subtitle = conditions, `Opens` accessory and tap only when linked), "Show all seasons" switch in a card only when `canShowAllSeasons`; then slots `lovedBy`, `neededFor`, `status` (empty until ASV-132/133) and the button column with "Report incorrect info" (ASV-127 button → ASV-130 `DATA_ISSUE` with `reportContext`). A missing item: header with blank art and the centred row "This item isn't in the guide.".
- `ui/itemdetail/SellPrices.kt`, `ui/itemdetail/ItemSources.kt`.
- Shell (**S2 shell edit 1 of 3**): `ui/shell/StardewShell.kt` gets an `item/{id}` destination inside every tab's graph (a result pushes on the tab it was opened from, back returns), an `openItem(id)` callback passed to screens, a shared "Coming soon <feature>" route by feature name (`tab/<key>/soon/named/{feature}`) for destinations not built yet, a **villager route `villager/{name}` and a schedule route `villager/{name}/schedule` in every tab's graph** (schedule shown as Coming soon "Schedule" until S3 fills it) (`{name}` = the `Villagers.json` row `name`, URL-encoded with `Uri.encode`), shown as Coming soon "Villagers" until S3 ASV-167/169 render the villager detail there. iOS pushes the villager detail on the current tab (`makeItemScreen` → `pushVillagerDetail(name:on: nav)`), hence every tab. S2 links to villagers (item detail Loved by, Today rows, search results) always navigate to this route, so S3 never repoints them; `ui/shell/ShellEnvironment.kt` (new): a `CompositionLocal` holding `GuideData`, `FarmStore` and the feedback composer; `dagger/AppComponent.kt` + `AppModule.kt`: a singleton `GuideData` (`AssetGuideDataSource`) and `guideData()` provision; `src/debug/.../ShellActivity.kt` provides the environment.
- Strings: `itemdetail/ItemDetailStrings.kt` (ASV-129) extended; no `res/values` edits.

Files: `app/src/main/java/com/pickledgames/stardewvalleyguide/ui/itemdetail/{ItemDetailScreen,SellPrices,ItemSources}.kt`, `itemdetail/ItemDetailStrings.kt`, `ui/shell/{StardewShell,ShellEnvironment}.kt`, `dagger/{AppComponent,AppModule}.kt`, `app/src/debug/java/.../ui/shell/ShellActivity.kt`, tests `app/src/test/.../ui/itemdetail/ItemDetailScreenTest.kt`, `ItemDetailScreenshotTest.kt`, `app/src/testDebug/.../ui/shell/ShellActivityTest.kt` (extended). Does not edit `ShellHubs.kt`. The singleton `GuideData` binding is this ticket's; if S3 ASV-167 needs it before this merges, S3 adds it and this ticket reuses it (one binding: whichever merges second adds none).

## Out of scope

- Loved by and Needed for (ASV-132); Your status, the domain-detail row (ASV-133); Show on map (S7); Add to to-do (S6); tablet split detail (S9).

## Acceptance criteria

- [ ] Goldens: `item_parsnip_{light,dark}` (summer farm: out-of-season message), `item_parsnip_all_seasons_light`, `item_fried_egg_light` (table price, no source), `item_missing_light`.
- [ ] `ItemDetailScreenTest`: the switch shows only when it reveals more and toggling lists all sources; a linked source opens `item/(O)472` on the same tab and back returns; "Report incorrect info" calls the composer with "Item: Parsnip"; a farm season change re-reads the sources.
- [ ] `ShellActivityTest`: `openItem("(O)24")` from the Explore and Villagers tabs pushes onto that tab; re-tapping the tab pops to its hub; the named Coming soon route shows its feature; `villager/{name}` with a name containing a space and a dot round-trips (URL-encoded) on every tab and shows Coming soon "Villagers".
- [ ] Release build: still no `ShellActivity` (manifest and dex check as ASV-007).
- [ ] Validate command green; CI green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out

(Implementer fills.)
