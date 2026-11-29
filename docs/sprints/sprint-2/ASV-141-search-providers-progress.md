# ASV-141: Add quests, secret notes, skills, shops, achievements and heart events to search

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | data | ASV-139 |

**Parity row:** `docs/parity/MATRIX.md` → Global search
**iOS reference (at `034ccf35`):** `Packages/QuestsFeature/Sources/QuestsFeature/QuestsSearchProvider.swift` (48 lines; quests and special orders, one id space); `Packages/SecretNotesFeature/Sources/SecretNotesFeature/SecretNotesSearchProvider.swift` (32; title and hint, never the solution); `Packages/SkillsFeature/Sources/SkillsFeature/SkillsSearchProvider.swift` (57; `skill:<id>` and `skill:profession.<id>`); `Packages/ShopsFeature/Sources/ShopsFeature/ShopsSearchProvider.swift` (32); `Packages/AchievementsFeature/Sources/AchievementsFeature/AchievementsSearchProvider.swift` (31); `Packages/EventsFeature/Sources/EventsFeature/HeartEventsSearchProvider.swift` (43; title "<Villager>: <n> hearts"); registration `AppShellCoordinator.swift:2103-2116`.

## Scope

- `search/providers/{Quests,SecretNotes,Skills,Shops,Achievements,HeartEvents}SearchProvider.kt` exactly as iOS, each with its id parser; minimal row types for `Quests`, `SpecialOrders`, `SecretNotes`, `Skills`, `Professions`, `Shops`, `Achievements` in `search/providers/ProgressSearchRows.kt`. Heart events read the typed `Villagers` events.

Files: `app/src/main/java/com/pickledgames/stardewvalleyguide/search/providers/{QuestsSearchProvider,SecretNotesSearchProvider,SkillsSearchProvider,ShopsSearchProvider,AchievementsSearchProvider,HeartEventsSearchProvider,ProgressSearchRows}.kt`, test `app/src/test/.../search/providers/ProgressSearchProvidersTest.kt`.

## Out of scope

- The screens these kinds open (S3 Heart events, S4 Quests/Secret notes, S5 Skills/Achievements, S7 Shops).

## Acceptance criteria

- [ ] `ProgressSearchProvidersTest`: counts equal the tables (quests + special orders; skills + professions; heart events = every event in `Villagers.json`); no secret-note entity contains the note's solution text (every row checked); one subtitle per provider equals the iOS helper's output (expected string with the iOS file:line).
- [ ] Validate command green; CI green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out

(Implementer fills.)
