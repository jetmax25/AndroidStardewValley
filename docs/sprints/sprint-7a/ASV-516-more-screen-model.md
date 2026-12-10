# ASV-516: Port the More screen's sections, rows and actions as a model

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | — |

**Parity row:** `docs/parity/MATRIX.md` → More (feedback, privacy, sound, about/credits); pack attributions in More → About (`docs/sprints/sprint-6a/README.md:122`, Deferred row)
**iOS reference (at `034ccf35`):**
- `Packages/MoreFeature/Sources/MoreFeature/MoreFeature.swift:4-28` (`SoundEffectsSetting`, `FontStyleSetting`), `:30-40` (`AboutAttribution`: `title`, `text`), `:42-86` (`MoreFeatureDependencies`: each nil hides its section; `attributions` read when the screen loads), `:88-104` (`MoreFeatureFactory.make`).
- `Packages/MoreFeature/Sources/MoreFeature/MoreViewController.swift:34-42` (`WikiAttribution`: the wiki URL `https://stardewvalleywiki.com`, the licence URL `https://creativecommons.org/licenses/by-nc-sa/3.0/`, the credit footer), `:71-87` (the two Contact rows: "Send Feedback" → `.general`, "Report Missing/Incorrect Info" → `.dataIssue`, ids `more_send_feedback`, `more_report_info`), `:105-122` (`AboutRow` version / wiki / license; `Section` order contact, privacy, pro, sound, text, about, debug), `:177-188` (the section list built in `viewDidLoad`: Pro only with `proSettings`, Sound only with `soundEffects`, Text only with `fontStyle`, About always), `:209-217` (rows per section: About is 3 + the attributions), `:219-250` (the headers "Contact the Developer", "Pro", "Sound", "Text", "About"; the footers: Pro "Reminders about your farm's next day.", Sound "Plays a sound when you check off or un-check an item.", Text "Text size follows your device's setting.", About the wiki credit, Contact "Emails go to … Your app version, iOS version, and device model are included to help us fix problems faster."), `:309-333` (what a tap does: a Contact row starts the mail flow; Pro opens Pro settings; a font row selects it; wiki and licence open their URL; the version and an attribution open nothing), `:335-344` (Pro row title "Pro settings"), `:346-355` (the Sound switch is on when not muted; a flip writes the inverse), `:363-373` (font rows "Pixel font" / "System font", the current one marked, ids `more_font_pixel`, `more_font_system`), `:375-399` (About rows: "Version" over the app version, "Game data: Stardew Valley Wiki" over `stardewvalleywiki.com` leaving the app, "Licence: CC BY-NC-SA 3.0" leaving the app, then each attribution as a static row, ids `more_about_version`, `more_about_wiki`, `more_about_license`, `more_about_pack_<i>`).
- `Packages/AppShell/Sources/AppShell/AppShellContentPacks.swift:42-45` (`packAttributions`: one row per installed pack, `title` its name, `text` its attribution).
- Tests ported (`Packages/MoreFeature/Tests/MoreFeatureTests/MoreViewControllerTests.swift`): `:108` `testAboutShowsVersionWikiAttributionAndLicence`, `:128` `testAboutListsTheInjectedAttributionsAfterTheLicence`, `:172` `testTappingWikiAndLicenceOpensTheirLinks`, `:226` `testASavedMuteShowsTheSwitchOff`, `:230` `testFlippingTheSwitchWritesTheInvertedValue`, `:269` `testNoSoundSectionWithoutASetting`, `:311` `testTheTextSectionOffersBothFontsAndMarksTheSavedOne`, `:322` `testTappingAFontHandsItToTheHostAndMovesTheMark`, `:430` `testNoSettingHidesTheTextSection`; `Packages/AppShell/Tests/AppShellTests/ContentPackWiringTests.swift:141` `testWithFixturesHiddenThePackIsNotOfferedListedOrMerged` (its About half), `:151` `testWithFixturesShownThePackIsOfferedAndAboutListsItsAttribution` (its About half).

## Scope

- `…/more/MoreModel.kt` (new), the screen's logic with no Compose (iOS `MoreViewController` minus drawing):
  - `SoundEffectsSetting(isMuted: Flow<Boolean>, setMuted: (Boolean) -> Unit)` and `FontStyleSetting(current: Flow<FontStyle>, select: (FontStyle) -> Unit)` (iOS `MoreFeature.swift:4-28`; flows rather than closures so the rows follow a change made elsewhere, iOS `viewWillAppear` re-read, `MoreViewController.swift:170-175`).
  - `AboutAttribution(title, text)`; `suspend fun packAttributions(guideData: GuideData): List<AboutAttribution>` over `GuideData.installedPacks()` (`guidedata/GuideData.kt:154-155`, fixture packs only when the `GuideData` includes them, as iOS gate D2).
  - `MoreSection` (`CONTACT`, `PRO`, `SOUND`, `TEXT`, `ABOUT`, in iOS order), `MoreRow` (title, optional second line, accessory `StardewRowAccessory` `Opens` / `LeavesApp` / `InPlace` / `None` as iOS's, `isMarked` for the font in use, and the iOS accessibility identifier as its test tag), `MoreState(sections: List<Pair<MoreSection, List<MoreRow>>>, isMuted: Boolean?)`.
  - `class MoreModel(soundEffects: SoundEffectsSetting?, fontStyle: FontStyleSetting?, proSettings: (() -> Unit)?, attributions: List<AboutAttribution>, diagnostics: () -> FeedbackDiagnostics, openUrl: (String) -> Unit, sendFeedback: (FeedbackKind) -> Unit)`: `state: Flow<MoreState>`; `header(section)` and `footer(section)` with iOS's exact words; `select(row)` doing what iOS's `didSelectRowAt` does; `setSoundEffects(isOn)` writing `setMuted(!isOn)`.
  - Constants `WIKI_URL`, `LICENCE_URL`, the credit text, `SUPPORT_FOOTER` (built on `FeedbackMessage.SUPPORT_ADDRESS`, `feedback/FeedbackMessage.kt:91`).
- English only, in a `MoreStrings` object, as `FeedbackKind` keeps its words (`feedback/FeedbackMessage.kt:10-12`; S9 moves them, D9).

## Out of scope

- Drawing (ASV-518). The Privacy section (ASV-519, which adds `PRIVACY` to `MoreSection` and the model). The "Pro settings" screen (S8; this model takes `proSettings: (() -> Unit)?`, and the host passes null until S8, so the Pro section is absent, as iOS's nil hides it, `MoreViewController.swift:182`).
- The DEBUG "Force test crash" section (see Decisions).

**Files:** new `…/more/MoreModel.kt`; tests new `test/…/more/MoreModelTest.kt`. About 450 lines (main about 230, tests about 220).

## Acceptance criteria

- [ ] `MoreModelTest.aboutShowsVersionWikiAttributionAndLicence` (iOS `testAboutShowsVersionWikiAttributionAndLicence`): with no settings and no attributions the sections are `CONTACT`, `ABOUT`; About's rows are tagged `more_about_version`, `more_about_wiki`, `more_about_license`; the version row reads "Version" over `9.9.9 (42)` (injected diagnostics) with accessory `None`; About's footer contains "Stardew Valley Wiki", "stardewvalleywiki.com" and "Attribution-NonCommercial-ShareAlike 3.0".
- [ ] `MoreModelTest.aboutListsTheInjectedAttributionsAfterTheLicence` (iOS `testAboutListsTheInjectedAttributionsAfterTheLicence`): two attributions add rows `more_about_pack_0`, `more_about_pack_1` after the licence, titled "Test Fixture Pack" over "Fixture data, not game content.", accessory `None`; selecting one opens nothing; with none, About has 3 rows.
- [ ] `MoreModelTest.tappingWikiAndLicenceOpensTheirLinks` (iOS `testTappingWikiAndLicenceOpensTheirLinks`): selecting the wiki, the licence and the version opens exactly `https://stardewvalleywiki.com` then `https://creativecommons.org/licenses/by-nc-sa/3.0/`.
- [ ] `MoreModelTest.theContactRowsSendTheirKind`: the Contact rows are "Send Feedback" (`more_send_feedback`) and "Report Missing/Incorrect Info" (`more_report_info`), in that order; selecting them calls `sendFeedback` with `GENERAL` then `DATA_ISSUE`; the Contact footer is "Emails go to pickledgamesinc@gmail.com. Your app version, Android version, and device model are included to help us fix problems faster."
- [ ] `MoreModelTest.aSavedMuteShowsTheSwitchOff` (iOS `testASavedMuteShowsTheSwitchOff`) and `soundIsOnWhenNotMuted`: muted reads `isMuted = true` in the state (the switch off); not muted reads the switch on; the Sound header is "Sound" and its footer "Plays a sound when you check off or un-check an item.".
- [ ] `MoreModelTest.flippingTheSwitchWritesTheInvertedValue` (iOS `testFlippingTheSwitchWritesTheInvertedValue`): `setSoundEffects(false)` writes `[true]`, then `setSoundEffects(true)` writes `[true, false]`.
- [ ] `MoreModelTest.noSoundSectionWithoutASetting` (iOS `testNoSoundSectionWithoutASetting`): headers are "Contact the Developer", "About".
- [ ] `MoreModelTest.theTextSectionOffersBothFontsAndMarksTheSavedOne` (iOS `testTheTextSectionOffersBothFontsAndMarksTheSavedOne`): Text rows "Pixel font", "System font" (`more_font_pixel`, `more_font_system`), marked `[true, false]` for a saved Pixel, accessory `InPlace`; footer "Text size follows your device's setting.".
- [ ] `MoreModelTest.tappingAFontHandsItToTheHostAndMovesTheMark` (iOS `testTappingAFontHandsItToTheHostAndMovesTheMark`): selecting "System font" calls `select(System)` once, and the next state marks `[false, true]`.
- [ ] `MoreModelTest.noSettingHidesTheTextSection` (iOS `testNoSettingHidesTheTextSection`).
- [ ] `MoreModelTest.theProSectionIsListedOnlyWithProSettings`: null leaves no `PRO`; a hook lists "Pro" after Contact with the row "Pro settings" (`more_pro_settings`, accessory `Opens`) and footer "Reminders about your farm's next day."; selecting it calls the hook once (the section-order half of iOS `ProSettingsViewTests.testMoreListsAProSectionWhoseRowPushesTheScreenOnlyWhenTheHostSuppliesIt`; the screen it pushes is S8).
- [ ] `MoreModelTest.theSectionOrderIsIOSs`: with every setting and the Pro hook, the headers are "Contact the Developer", "Pro", "Sound", "Text", "About".
- [ ] `MoreModelTest.packAttributionsFollowTheFixtureSwitch` (the About halves of iOS `ContentPackWiringTests.testWithFixturesHiddenThePackIsNotOfferedListedOrMerged` and `testWithFixturesShownThePackIsOfferedAndAboutListsItsAttribution`): over the bundled packs, a `GuideData` without fixture packs gives no attribution; one with them gives "Test Fixture Pack" first with a non-empty text.
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Ports about 540 iOS lines: `MoreFeature.swift:4-104` (less `:60-61`, `:73`, `:106-121`: Pro settings and the report factory), `MoreViewController.swift:34-42, 71-250, 309-344, 363-399`, `AppShellContentPacks.swift:42-45`, `MoreViewControllerTests.swift:108-154, 172-180, 182-240, 269-341, 430-435`, `ContentPackWiringTests.swift:141-158`. **Re-budgeted: about 540, because** the section list, its rows and the tests that pin them are one unit; the drawing (ASV-518) and Privacy (ASV-519) are already split off. | Budget rule (PROCESS practice since sprint 6). |
| Not ported: `MoreViewControllerTests.swift:57` `testDebugSectionListedLastWhenEnabled`, and no "Force test crash" row. | The row verifies Firebase Crashlytics (`MoreViewController.swift:8-9, 412-418`, SVG-013); Android ships no Crashlytics (`app/build.gradle:237` has `firebase-core` only), so the row would verify nothing. |
| Not ported: `MoreViewControllerTests.swift:19` `testCloseButtonIsOptional`. | iOS's host passes `showsCloseButton: false` (`AppShellCoordinator.swift:1206`): More is pushed, never a sheet, so the Done button never shows; Android has no sheet form. |
| From `ProSettingsViewTests.swift`: `:86` is split (its More-section half is `theProSectionIsListedOnlyWithProSettings`; its push of the Pro settings screen is S8); `:105`, `:119`, `:129`, `:147`, `:161`, `:174`, `:196`, `:209`, `:228` are not ported here: S8 (MATRIX "Paywall + Pro benefits"). The model keeps iOS's nil-hides hook so S8 only passes it. | The Pro settings screen (`ProSettingsView.swift`, SVG-416) needs the entitlement and reminders, both S8. |
| The Contact footer says "Android version" where iOS says "iOS version". | The email's body already says "Android Version" (`feedback/FeedbackMessage.kt:68`, S2); the footer must name what is sent (D5 platform equivalent). |
| Settings are flows, not closures. | iOS re-reads them on each appearance so a change made elsewhere shows (`MoreViewController.swift:170-175`); a flow gives that in Compose without an appearance hook. |

## Close-out

(Implementer fills: commands run with their result lines, tests added, screenshots, anything left.)
