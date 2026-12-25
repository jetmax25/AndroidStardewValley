# ASV-668: Translate the Sprint 8 surfaces: paywall, ads, planners, reminders and widgets

| Status | Layer | Depends on |
|--------|-------|------------|
| done | ui | ASV-660; every Sprint 8 ticket merged |

**Parity row:** `docs/parity/MATRIX.md` → 6 languages
**iOS reference (at `034ccf35`):** catalogs `PurchasesFeature`, `GoalPlannerFeature`, `FarmPlannerFeature`, `WidgetSupport`, `StardewValleyGuide/StardewGuideWidgets`, `AppShell` (reminder text); `docs/sprints/sprint-11/SVG-559-reminder-language.md`

## Scope

- First step: `git diff --name-only d7b15b33..origin/master -- app/src/main` and list in the PR every source file Sprint 8 added that no package of ASV-661 to 667 covers (expected from ASV-610 to 625 and the purchases/ads tickets: `goals/`, `ui/goals/`, `planner/`, `ui/planner/`, `reminders/`, `ui/reminders/`, `widgets/`, `backup/`, `day/`, purchases/paywall, ads and consent, review prompt). Migrate them all under ASV-660 "Rules every migration ticket follows"; group name `pro`.
- Notifications and widgets: ASV-622 (`plan.json`) and ASV-624 (widget snapshot) are told to store facts, not rendered text, and to render at display time. Confirm that. If either stores text, change it to facts and update those tickets' tests (authorised here). Channel names are set with `tr` each time the channel is created.
- Widgets: Glance composables use `tr`. On a language change run the widget refresher, then `updateAll`: from a receiver for `ACTION_LOCALE_CHANGED` in `app/src/main/AndroidManifest.xml` (`android:enabled="@bool/new_app_surfaces_enabled"`, as every ASV-620 receiver) and from `StardewApp.onConfigurationChanged` (per-app language).
- Files Sprint 8 added inside `ui/design` belong to ASV-660; inside `ui/shell`, `ui/farm`, `ui/more`, `today` to ASV-661, 664, 665; not here. `ads/` is here.
- Strings the system reads from resources (widget picker labels and descriptions, any manifest label): add `res/values-{es,pt-rBR,de,fr,b+zh+Hans,ja}/strings_l10n.xml`, `needs_review`.
- Store prices and product titles come from Play and are not translated here.

**Files:** `app/src/main/AndroidManifest.xml`, `app/src/main/java/com/pickledgames/stardewvalleyguide/StardewApp.kt`, the Sprint 8 source files found by the first step (none of them in a package owned by ASV-661 to 667), `app/src/main/res/values*/strings_l10n.xml`, new `app/src/main/assets/i18n/android/pro.json`, `app/src/test/resources/i18n/{migrated,allow}/pro.txt`, `app/src/test/java/com/pickledgames/stardewvalleyguide/l10n/{ProL10nTest,ResourceTranslationTest}.kt`.

From Sprint 8 (pointers, no change of scope): the iOS-keys note in [ASV-624](../sprint-8/ASV-624-widget-snapshot-writer-and-refresh.md) (the snapshot still stores the rendered `dateLabel`, `timeLabel` and "Not out yet" for iOS key parity; translate `WidgetText.render`, not the stored strings), and "Year" in `WidgetText.dateLabel`, outside `WidgetStrings` ([ASV-625](../sprint-8/ASV-625-glance-widgets-and-widget-taps.md) close-out).

## Out of scope

- Play listing text; AdMob's own ad and consent form text (from the consoles).

## Acceptance criteria

- [x] `i18n/migrated/pro.txt` lists every file of the first step and `L10nSourceTest` passes.
- [x] `ProL10nTest`: sweep of paywall, planners and reminder settings in pseudo and `de`, with fake billing; widgets' composables rendered in `de` with no miss.
- [x] `ProL10nTest`: a reminder scheduled in English and posted after the locale is `de` posts German text.
- [x] `ProL10nTest`: after a locale change the refresher runs before `updateAll`, from both entry points.
- [x] `ResourceTranslationTest`: every string resource named by a manifest or app-widget XML exists in all six `values-*` folders.
- [x] Validate command green (`.claude/sprint-config.json`): CI `build` passed on the final head `f4c6a51e` of #421 (run 51591972695).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Notification text is rendered at delivery | iOS SVG-559 wants pending reminders in the new language; on Android it costs nothing. |
| The widget snapshot stores English (date label, "Not out yet"); `WidgetText.render` translates | ASV-624's note: stored strings keep iOS's keys. iOS does not translate the date label (`AppShellWidgets.swift:143-144`); Android translates its template with `%@ %@, Year %@`, the season English as on Today. |
| Season names in the goal planner stay English | iOS: `GoalModels.swift:186`, `GoalPlannerViewModel.swift:47`. Allowed in `allow/pro-goals.txt`, which only that sweep reads: the season plan translates them. |
| A running widget session is keyed on a language flow | The words are not Compose state, and an unchanged snapshot wakes nothing. |
| The planner models make their rows again when the configuration changes | A model outlives the recreated screen; the goal planner already reloads on resume. |
| `NewAppSurfacesGateTest`'s receiver list gains `LocaleChangedReceiver` | Scope adds the receiver; the test lists every receiver. |
| `ResourceTranslationTest` reads the main manifest only | The debug manifest's labels are not shipped. |

## Close-out

**Tests added:** `l10n/ProL10nTest` (13), `l10n/ResourceTranslationTest` (1).

**Proven to fail** (behaviour removed, then restored):

| Removed | Test that failed |
|---|---|
| `tr` on the benefit lines | `paywallAndItsAlerts` |
| `tr` on the denied note | `reminderSettings` |
| `tr` on the re-plant note | `seasonPlanWithItsEditorMenusAndDialog` |
| `tr` on the layout hint | `farmLayoutWithItsMenuToolsAndDialog` |
| `tr` on "Plan it" | `goalPlanner` |
| `tr` on the layout subtitle | `cropPlannerAndLockedPlanners` |
| `tr` on "No birthdays today." | `widgetsDrawGermanWithNoMiss` |
| `tr` on the channel name | `aReminderScheduledInEnglishIsPostedInTheLanguageAtDelivery` |
| the receiver's redraw | `theLocaleBroadcastRefreshesThenRedraws` |
| `onConfigurationChanged`'s redraw | `aConfigurationChangeOfTheLanguageRefreshesThenRedraws` |
| refresh before `updateAll` (order swapped) | both of the two above |
| the language key in `LiveWidget` | `aRunningWidgetIsRedrawnInTheNewLanguage` |
| `FarmLayoutModel.retranslate`, then `SeasonPlanModel.retranslate` | `plannerRowsFollowALanguageChange` |
| English date label stored; English place stored (each alone) | `theSnapshotWrittenInGermanStoresEnglishAndDrawsGerman` |
| `app_name` in `values-ja` | `ResourceTranslationTest` |
| `tr` on the four season names in `PlanText` | `seasonPlanWithItsEditorMenusAndDialog`, `L10nSourceTest` |

**Run locally:** the test classes of the touched packages, `assembleDebug lintDebug` and the five Python checks. The full Validate command was not run locally; CI runs it.

**Left:** longer-German layouts were not checked on a device (ASV-673).

**Follow-up, `aRunningWidgetIsRedrawnInTheNewLanguage` timed out on CI (run 51804976532, first attempt):** a test fault. The test ran the widget's session on several threads. Glance 1.2.0 draws a frame only when its watcher of `Recomposer.currentState`, a `StateFlow`, sees the recomposer leave idle and come back; a recomposition that finishes before the watcher runs is never drawn. A placed widget's session runs on the main thread (`SessionWorker`), where the watcher runs first, so the test's session now has one thread too (the Glance behaviour is read from bytecode, no device). The CI failure was reproduced with a last-in-first-out dispatcher and a 400 ms gap before the language change (the gap lets Glance's frame clock send the frame at once).

