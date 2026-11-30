# ASV-141: Add quests, secret notes, skills, shops, achievements and heart events to search

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | data | ASV-139 |

**Parity row:** `docs/parity/MATRIX.md` → Global search
**iOS reference (at `034ccf35`):** `Packages/QuestsFeature/Sources/QuestsFeature/QuestsSearchProvider.swift` (48 lines; quests and special orders, one id space); `Packages/SecretNotesFeature/Sources/SecretNotesFeature/SecretNotesSearchProvider.swift` (32; title and hint, never the solution); `Packages/SkillsFeature/Sources/SkillsFeature/SkillsSearchProvider.swift` (57; `skill:<id>` and `skill:profession.<id>`); `Packages/ShopsFeature/Sources/ShopsFeature/ShopsSearchProvider.swift` (32); `Packages/AchievementsFeature/Sources/AchievementsFeature/AchievementsSearchProvider.swift` (31); `Packages/EventsFeature/Sources/EventsFeature/HeartEventsSearchProvider.swift` (43; title "<Villager>: <n> hearts"); registration `AppShellCoordinator.swift:2103-2116`.

## Scope

- `search/providers/{Quests,SecretNotes,Skills,Shops,Achievements,HeartEvents}SearchProvider.kt` exactly as iOS, each with its id parser; minimal row types for `Quests`, `SpecialOrders`, `SecretNotes`, `Skills`, `Professions`, `Shops`, `Achievements` in `search/providers/ProgressSearchRows.kt`. Heart events read the typed `Villagers` events.

Files: `app/src/main/java/com/pickledgames/stardewvalleyguide/search/providers/{QuestsSearchProvider,SecretNotesSearchProvider,SkillsSearchProvider,ShopsSearchProvider,AchievementsSearchProvider,HeartEventsSearchProvider,ProgressSearchRows}.kt`, test `app/src/test/.../search/providers/ProgressSearchProvidersTest.kt`.

## Out of scope

- The screens these kinds open (S3 Heart events, S4 Quests/Secret notes, S5 Skills/Achievements, S7 Shops).

## Acceptance criteria

- [x] `ProgressSearchProvidersTest`: counts equal the tables (quests + special orders; skills + professions; heart events = every event in `Villagers.json`); no secret-note entity contains the note's solution text (every row checked); one subtitle per provider equals the iOS helper's output (expected string with the iOS file:line).
- [x] Validate command green; CI green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Subtitles, titles and keywords are English literals in the providers (no string resources yet). | Same as ASV-139's `CoreSearchEntities`: the index is English (iOS SVG-539 gate N7); the iOS catalog's English values are used ("1 heart" / "N hearts" plural included). Localising the shown subtitle is S9 work (D9). |
| Each loader keeps iOS `PipelineGuideDataLoader` order (quests by `inGameOrder`; orders town then Qi; notes by number; shops by id; skills, professions, achievements by `inGameOrder`) and drops rows whose modelled enum iOS's `dto` rejects (quest kind, order board, profession level 5/10, achievement platform). Validity checks on unmodelled fields (seasons, stock, metric) are not ported. | Exact entity order and set; the shipped tables have no row any check drops (counts equal the tables). |
| Heart events read the typed `VillagerRow.events` (the same `HeartEvent` rows `villagers/HeartEventsModel` reads), not `HeartEventsModel.eventVillagers`. | That function sorts villagers A–Z and events by hearts then id, which is the list's order; iOS search uses `GDVillager` order (file order, events by hearts, ties in file order). Reusing the typed rows avoids duplicating data without changing order. |
| `SecretNoteSearchRow` does not read `solution` at all. | The solution can then never reach an entity; the test reads it from the untyped table to check every row. |
| Providers take `GuideData` and expose a pure `entities(...)` in the companion, like `CoreSearchEntities`. | One construction pattern for ASV-143 to gather. |

## Close-out

- Six providers and `ProgressSearchRows.kt` added under `search/providers/`; nothing else touched.
- Entity output diffed against an independent Python port of the six iOS providers run on the iOS repo's own JSON at `034ccf35`: 372 entities each side (82 quest, 27 secretNote, 35 skill, 17 shop, 39 achievement, 172 heartEvent), identical including order.
- `ProgressSearchProvidersTest`: 10 tests, 0 failures. Validate command exit 0 (`BUILD SUCCESSFUL`, `guidedata check ok: 79 files match MANIFEST.json`, `v4 id map and seed databases up to date`).
- Not registered with the search screen: ASV-143 gathers the providers.
