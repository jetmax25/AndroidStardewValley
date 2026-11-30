# iOS parity: decisions

Agreed with Mike on 2026-11-29 (grilling session; every recommended option accepted).
These bind every ticket in the parity effort. A ticket that needs to break one escalates.

## Target

| # | Decision |
|---|---|
| D1 | Parity target is iOS `StardewValleyGuide` `master` at **`034ccf35`** (8.8.0, sprints 1–11), frozen. A catch-up pass against later iOS `master` is the last sprint. |
| D2 | Done = Android `master` builds, all tests pass, `docs/parity/MATRIX.md` fully ticked. Mike does the Play Console release; agents never upload, sign with a real key, or touch Play Console. |

## Product

| # | Decision |
|---|---|
| D3 | Look: port the iOS design system (`docs/design-system/GUIDELINES.md`, `INVENTORY.md`, `Packages/CoreUI/Sources/CoreUI/Foundation` in the iOS repo) to **Jetpack Compose**: wooden tab strip, Pixellari pixel font, iOS colour/type/spacing/radius roles, Hub/List/Detail/Offer patterns. Not Material-default. |
| D4 | New screens are written in Compose. Old View/fragment screens are replaced, not extended. |
| D5 | Platform equivalents: Glance home-screen widgets (same 3 widgets, same free/Pro split); save import via the system file picker (`.xml` save + `SaveGameInfo`); local notifications for reminders (Pro); tablet/foldable two-pane layout; offline assistant from the same corpus. **Siri/App Intents: skipped.** iCloud sync: replaced by Android Auto Backup (free); no cloud sync. |
| D6 | Sprites: export the iOS `Assets/*.xcassets` sprite sets and use them on Android (same licensing stance as iOS). Wiki-sourced sprites added in `46573aa` are replaced by the iOS export. |
| D7 | Pro: same benefits as iOS — no ads, reminders, widgets (Pro ones), Goal Planner, Layout/Crop Planner (backup replaces iCloud sync). Existing Play SKUs `pro` / `pro_update` stay and are grandfathered as Pro. Price is not changed by agents. |
| D8 | Ads follow the iOS rules (`AdManager.swift`): banner; interstitials none in the first 3 launches, ≤3 per session, ≥180 s apart, none within 120 s of a check-off; UMP consent before ads. Review prompt follows `ReviewPromptPolicy.swift`. |
| D9 | Languages: en + es, pt-BR, de, fr, zh-Hans, ja, reusing the iOS String Catalog translations, marked `needs_review` like iOS. Game content names stay English. |
| D10 | Saved farms and checklist progress from the current app (Room v4) carry over to the new model. No user loses progress. |

## Release shape

| # | Decision |
|---|---|
| D11 | `master` stays releasable throughout. The new Compose shell lives behind a debug-only switch until the final sprint's ticket makes it the default and removes the old screens. |
| D12 | Order: S1 foundation → S2 shell + Today + shared detail/search → S3 Villagers → S4–S5 Checklists → S6 Farm → S7 Explore → S8 Pro/widgets/reminders → S9 languages, tablet, assistant, cut-over, iOS catch-up. |

## Taken by agents (no Developer answer needed)

| # | Decision | Why |
|---|---|---|
| A1 | Game data: copy the iOS `Packages/GuideData/Resources/*.json` tables verbatim into `app/src/main/assets/guidedata/` via a sync script pinned to the D1 commit with a checksum manifest. Never hand-edit. | Single source of truth; iOS pipeline already validated. |
| A2 | Remove dead code (unreachable `AgeVerificationActivity`, ad slots for non-existent screens, Fabric key, stray `app/gradlew`). | Noise for every later ticket. |
| A3 | Release build stops using the debug signing config; it signs only when a local, git-ignored `keystore.properties` exists. | Releasing with the debug key is a bug. |
| A4 | UI verification is JVM-side: Robolectric + Compose UI tests + Roborazzi screenshots committed per screen. The emulator (`Medium_Phone_API_35`) is used only for sprint exit demos, one at a time. | Parallel lanes can't share one emulator. |
| A5 | Build JDK pinned via Gradle toolchain (21). | `3f7841c` claims JDK 25 but none is installed; builds must be reproducible. |
| A6 | Wiki sprites (Mike, 2026-11-29: replaced now; no wiki-sourced sprite ships. This answers the open question the sprint-1 exception left to Mike.) The 93 sprites added from the wiki in `46573aa` are deleted (ASV-105); each old-screen name that used one shows the exported iOS sprite with the closest meaning, or the `default_image` placeholder (`tools/wiki_sprites_46573aa.tsv`). The checkers fail if any file with one of their sha256s returns to `res/`. | D6 to the letter. Release 6.1.2 never had these sprites, so a placeholder on the old screens is not a regression against the shipped app (D11). Replaces the sprint-1 exception that kept them until the S9 cut-over. |
| A7 | The Upheaval font (ASV-003) ships on the same terms as on iOS, following D6: the iOS repo at `034ccf35` has no licence file for it. Android records only its provenance (`docs/design-system/fonts/UPHEAVAL-LICENSE.md`). | Same licensing stance as iOS (D6); the font file is byte-identical to the one iOS ships. |
| A8 | One-off exception to A4: the emulator (`Medium_Phone_API_35`) was used for ASV-005 review evidence (old-screen sprite sizes, `docs/sprints/sprint-1/demo/ASV-005/`), under the PROCESS emulator lock. | Robolectric was not yet in the project when the ASV-005 evidence was taken; the lock kept it to one emulator user at a time. Not a precedent: A4 still holds. |
| A9 | The 93 wiki sprites are replaced (ASV-105, PR #55), as Mike ruled on 2026-11-29; A6 holds the ruling and the rule. Recorded here so the sprint-2 decisions are in one list. One-off exception to A4, like A8: the emulator (`Medium_Phone_API_35`) was used for ASV-105 review evidence (old-screen sprites, `docs/sprints/sprint-2/demo/ASV-105/`), under the PROCESS emulator lock. | No second source of truth: A6 is the decision, A9 only notes that it shipped in sprint 2. The emulator exception is not a precedent: A4 still holds. |
| A10 | Today's bundle section lists every open bundle item, with no cap, as iOS does (decided in the ASV-135 review, PR #88, without a question to Mike). | D1/D2: parity with iOS `034ccf35` is the target, and iOS does not cap the list. A cap would be a product change, not a parity fix. |
| A11 | In Navigation Compose 2.10.2 the **last** registration of a route in a graph wins. Villager routes (`tab/<key>/villager/{name}` and its `/schedule`, `/events` children) are therefore registered only by S3's `villagerDestinations` (`ui/villagers/VillagersNavGraph.kt`, ASV-167), called from every tab's graph; `StardewShell.kt` keeps no villager placeholder. Screens build the route with `ShellRoutes.villager(tab, name)` and navigate through `ShellNavigator.openVillager` / `openItem`. | A second registration (the ASV-131 Coming soon placeholder) would silently shadow or be shadowed by the real screen depending on call order; one owner removes the order dependency. |
