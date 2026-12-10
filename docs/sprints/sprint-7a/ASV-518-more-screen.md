# ASV-518: Build the More screen: contact, sound, text and About with the pack attributions

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-500 (`ui/more/MoreRoutes.kt` placeholder, `ExploreDependencies`), ASV-515 (`settings/AppSettings.kt`, `ui/shell/ShellTheme.kt`), ASV-516 (`more/MoreModel.kt`) |

**Parity row:** `docs/parity/MATRIX.md` → More (feedback, privacy, sound, about/credits); pack attributions in More → About (`docs/sprints/sprint-6a/README.md:122`, Deferred row)
**iOS reference (at `034ccf35`):**
- `Packages/AppShell/Sources/AppShell/AppShellCoordinator.swift:204` (Explore hub row "More", icon `Lost Book`, pushes `makeMoreScreen`), `:1200-1215` (`makeMoreScreen`: themed, titled "More", pushed with no Done button, the host's privacy options, sound and font settings, the Pro settings hook and `packAttributions`), `:1217-1226` (`presentReportIssue` / `reportPresenter`: the one mail flow).
- `Packages/MoreFeature/Sources/MoreFeature/MoreViewController.swift:44-68` (the restyle: each section title a plank, each row a glass row; Sound is the toggle row; wiki and licence leave the app, fonts act in place, the version is static), `:170-175` (the Sound row re-reads the saved value each time the screen shows), `:252-269` (the Contact footer with hyphenation off, so the address is never broken with a hyphen it does not have), `:271-307` (cells and their identifiers), `:346-361` (the Sound toggle row: "Sound effects", the switch the row's one stop, ids `more_sound_effects` on the switch and `more_sound_effects_row` on the row), `:401-408` (the mark on the font in use, read as "selected").
- Tests ported: `Packages/MoreFeature/Tests/MoreFeatureTests/MoreViewControllerTests.swift:156` `testTheContactFooterNeverHyphenatesTheAddress`, `:220` `testSoundSwitchIsLabelledAndOnWhenNotMuted`, `:249` `testTheSoundRowIsTheToggleRowAndAFlipChangesWhatIsMutedReads`, `:342` `testEveryRowKeepsItsVisibleTextOnGlassUnderAPlank`, `:386` `testPickingAFontRedrawsTheRowsOnScreenAtOnce`, `:412` `testTheSoundSwitchIsItsRowsOneStop`; `Packages/AppShell/Tests/AppShellTests/ChecklistHeaderTests.swift:167` `testOtherScreensKeepTheirTitles` (its "More" half), `:445` `testTheHeaderAndMoresRowChangeTheSameSetting`, `:484` `testTheControlHasItsWordAndATapTargetAndOneStop`, `:496` `testATapWritesTheSettingAndShowsIt`, `:511` `testAChangeMadeElsewhereShowsWhenTheListComesBack`; `Packages/AppShell/Tests/AppShellTests/ContentPackWiringTests.swift:151` `testWithFixturesShownThePackIsOfferedAndAboutListsItsAttribution` (its screen half: `more_about_pack_0` drawn).

## Scope

- `…/ui/more/MoreScreen.kt` (new): `MoreScreen(model: MoreModel, feedback: FeedbackComposer)` over ASV-516's `MoreState`:
  - Bar: `StardewBarTitle("More")`, no farm line, no Report button (iOS `makeMoreScreen` titles it "More" only; More is not a `ReportableScreen`), on the Stardew backdrop.
  - One `LazyColumn`: per section a `StardewPlank` header with the section's title, its rows as `StardewRow` glass rows (title, the second line as `subtitle`, the model's accessory: `LeavesApp` draws `StardewExternalMark` with the "Opens outside the app" hint, `InPlace` and `None` draw no mark, `None` is not a button), then its footer as `StardewHeaderFooter`.
  - The Sound row is one `StardewRow` with a `StardewSwitch` control (`ui/design/StardewControls.kt:54`), "Sound effects", on when not muted; the switch is the row's one TalkBack stop, tagged `more_sound_effects`, the row `more_sound_effects_row`; a flip calls `model.setSoundEffects(isOn)`.
  - A font row's mark is a check mark at the row's end (iOS `selectedMark`), its semantics `selected`; a tap selects the font and every row redraws in the new face at once (the theme follows `AppSettings`, ASV-515).
  - The Contact footer is drawn with `Hyphens.None` and `LineBreak.Simple`, so `pickledgamesinc@gmail.com` never gains a hyphen (iOS `:252-269`).
  - `FeedbackAlertHost(feedback)` hosted, so "Send Feedback" and "Report Missing/Incorrect Info" on a device with no mail app show "Email Not Available".
  - Tags: each row's iOS identifier (from the model); the list `more_root` (iOS `view.accessibilityIdentifier`).
- `…/ui/more/MoreRoutes.kt` (ASV-500's file, edit): `more(tab)` on **every** tab draws `MoreScreen` instead of the placeholder, with a model built once per entry from: `AppSettings.create(context)` (sound: `SoundEffectsSetting(settings.isMuted, settings::setMuted)`; font: `FontStyleSetting(settings.fontStyle, settings::setFontStyle)`), `packAttributions(deps.guideData)` read once on entry (iOS reads `attributions()` when the screen is made), `FeedbackDiagnostics::current`, `openUrl` = `Intent.ACTION_VIEW` on the URL through the context, `sendFeedback` = `deps.feedback.present(kind)`, `proSettings = null` (S8), privacy none (ASV-519).
- `test/…/ui/more/MoreScreenTest.kt`, `test/…/ui/more/MoreScreenshotTest.kt` (new).

## Out of scope

- The Privacy section (ASV-519, which edits `MoreScreen.kt` and `MoreRoutes.kt` after this). The Pro section's screen (S8: `proSettings = null` until then, so the section is absent). The dialog's look (ASV-517).
- Leading row icons (see Decisions).

**Files:** new `…/ui/more/MoreScreen.kt`; edit `…/ui/more/MoreRoutes.kt` (ASV-500); tests new `test/…/ui/more/MoreScreenTest.kt`, `test/…/ui/more/MoreScreenshotTest.kt`; goldens `more_root_light.png`, `more_root_dark.png`, `more_root_system_font_light.png`. About 500 lines (main about 230, tests about 270).

## Acceptance criteria

- [ ] `MoreScreenTest.theMoreHubRowOpensMore` (the "More" half of iOS `testOtherScreensKeepTheirTitles`): from the Explore hub, the "More" row lands on `ShellNavigator.currentRoute()` = `tab/Explore/more`, the bar reads "More" and draws no farm line; on the Today tab `MoreRoutes.more(ShellTab.Today)` draws the same screen.
- [ ] `MoreScreenTest.everyRowKeepsItsVisibleTextUnderAPlank` (iOS `testEveryRowKeepsItsVisibleTextOnGlassUnderAPlank`): at font scale 1.0 and at the largest (`2.0`), the planks read "Contact the Developer", "Sound", "Text", "About" and the row titles, scrolled to in turn, are "Send Feedback", "Report Missing/Incorrect Info", "Sound effects", "Pixel font", "System font", "Version", "Game data: Stardew Valley Wiki", "Licence: CC BY-NC-SA 3.0", each displayed and not clipped.
- [ ] `MoreScreenTest.theContactFooterNeverHyphenatesTheAddress` (iOS `testTheContactFooterNeverHyphenatesTheAddress`): the footer node's text contains `pickledgamesinc@gmail.com`, its `TextLayoutResult` style has `Hyphens.None`, and at the largest font scale no laid-out line ends in a `-` the address does not have.
- [ ] `MoreScreenTest.theSoundSwitchIsLabelledAndOnWhenNotMuted` (iOS `testSoundSwitchIsLabelledAndOnWhenNotMuted`) and `theSoundSwitchIsItsRowsOneStop` (iOS `testTheSoundSwitchIsItsRowsOneStop`, `testTheControlHasItsWordAndATapTargetAndOneStop`): `more_sound_effects` is on, a toggleable named "Sound effects", at least 44 dp tall; the row carries no second TalkBack stop.
- [ ] `MoreScreenTest.aFlipChangesWhatIsMutedReads` (iOS `testTheSoundRowIsTheToggleRowAndAFlipChangesWhatIsMutedReads`, `testTheHeaderAndMoresRowChangeTheSameSetting`, `testATapWritesTheSettingAndShowsIt`): over a real `AppSettings` (Robolectric preferences), a tap stores `muted = true` and the switch shows off; a second tap stores `false` and shows on.
- [ ] `MoreScreenTest.aChangeMadeElsewhereShows` (iOS `testAChangeMadeElsewhereShowsWhenTheListComesBack`): with More shown, `setMuted(true)` through a second `AppSettings` turns the switch off without leaving the screen.
- [ ] `MoreScreenTest.pickingAFontRedrawsTheRowsAtOnce` (iOS `testPickingAFontRedrawsTheRowsOnScreenAtOnce`): inside `ShellTheme` (ASV-515), tapping "System font" stores `fontStyle = "system"`, the "Send Feedback" title's text style changes to the system face (no hard shadow), and the check mark moves to "System font" (`selected` semantics).
- [ ] `MoreScreenTest.aboutListsAnInstalledPack` (the screen half of iOS `testWithFixturesShownThePackIsOfferedAndAboutListsItsAttribution`): with a `GuideData` including fixture packs, `more_about_pack_0` shows "Test Fixture Pack"; without, no `more_about_pack_0`.
- [ ] `MoreScreenTest.theContactRowsOpenTheMailFlow`: with a fake `FeedbackEnvironment` that has no mail app, "Send Feedback" shows "Email Not Available"; "OK" closes it; with a mail app, "Report Missing/Incorrect Info" starts one `ACTION_SENDTO` whose subject is "Stardew Guide: Missing/Incorrect Info".
- [ ] `MoreScreenTest.wikiAndLicenceLeaveTheApp`: tapping "Game data: Stardew Valley Wiki" starts `ACTION_VIEW` on `https://stardewvalleywiki.com` (Robolectric `shadowOf(application).nextStartedActivity`).
- [ ] Goldens `more_root_light.png`, `more_root_dark.png` (Pixel font, sound on, no pack) and `more_root_system_font_light.png` (System font marked and drawn) committed, exact on Linux (LANES rule 4: no sprite is scaled; the external mark is a vector).
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Ports about 370 iOS lines: `AppShellCoordinator.swift:204, 1200-1226`, `MoreViewController.swift:44-68, 170-175, 251-307, 346-361, 401-408`, `MoreViewControllerTests.swift:156-170, 220-224, 249-267, 342-428`, `ChecklistHeaderTests.swift:167-184, 428-520` (the More cases), `ContentPackWiringTests.swift:151-158`. | Budget (about 500). |
| Not ported: `ChecklistHeaderTests.swift:473` `testEveryChecklistHoldsTheSameSetting` and `:526` `testUsingTheHeaderReportsNothingToTheAdHook`. | They assert that no checklist list header has a Sound control and that a header reports nothing to the ad hook; no Android list header ever had a Sound control (S4/S5), and the ad hook is S8. Neither is a More file. |
| Rows draw no leading icon. | iOS's are SF Symbols (`envelope`, `speaker.wave.2`, `book`, …), Apple's glyphs with no Android asset in the D6 export (`app/src/main/assets/sprites/SPRITES.json` holds the catalog sprites only); iOS already drops them at the accessibility sizes (`MoreViewController.swift:357-361`). Titles, order, accessories and footers match. |
| The model is built once per back-stack entry (`remember` in the destination) and reads its settings as flows. | A13: no load keyed on anything that changes on a day change; the switch and marks follow `AppSettings` live. No farm is read, so no farm-id key is needed. |
| `openUrl` starts `ACTION_VIEW` directly, with no in-app browser. | iOS `UIApplication.shared.open($0)` leaves the app (`MoreFeature.swift:68`), which the `LeavesApp` accessory announces. |
| Sound effects is shown although no sound plays until S8. | iOS's host always supplies the setting (`AppLaunchCoordinator.swift:247-250`); the saved `muted` is what S8's check-off sound reads, and More is the only door to it (iOS OBS 17, `MoreViewController.swift:64-68`). The new shell is debug-only until S9 (D11). |

## Close-out

(Implementer fills: commands run with their result lines, tests added, screenshots, anything left.)
