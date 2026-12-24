# ASV-668: Translate the Sprint 8 surfaces: paywall, ads, planners, reminders and widgets

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-660; every Sprint 8 ticket merged |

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

- [ ] `i18n/migrated/pro.txt` lists every file of the first step and `L10nSourceTest` passes.
- [ ] `ProL10nTest`: sweep of paywall, planners and reminder settings in pseudo and `de`, with fake billing; widgets' composables rendered in `de` with no miss.
- [ ] `ProL10nTest`: a reminder scheduled in English and posted after the locale is `de` posts German text.
- [ ] `ProL10nTest`: after a locale change the refresher runs before `updateAll`, from both entry points.
- [ ] `ResourceTranslationTest`: every string resource named by a manifest or app-widget XML exists in all six `values-*` folders.
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Notification text is rendered at delivery | iOS SVG-559 wants pending reminders in the new language; on Android it costs nothing. |

## Close-out

(Implementer fills: commands run with their result lines, tests added, screenshots, anything left.)
