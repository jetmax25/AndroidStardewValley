package com.pickledgames.stardewvalleyguide.ui.more

import android.app.Activity
import android.app.Application
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.isOff
import androidx.compose.ui.test.isOn
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.ads.AdSdk
import com.pickledgames.stardewvalleyguide.ads.AdSdkProvider
import com.pickledgames.stardewvalleyguide.ads.FakeAdSdk
import com.pickledgames.stardewvalleyguide.StardewApp
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.feedback.FeedbackDiagnostics
import com.pickledgames.stardewvalleyguide.feedback.FeedbackEnvironment
import com.pickledgames.stardewvalleyguide.feedback.FeedbackMessage
import com.pickledgames.stardewvalleyguide.guidedata.FileGuideDataSource
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.more.MoreModel
import com.pickledgames.stardewvalleyguide.more.MoreStrings
import com.pickledgames.stardewvalleyguide.more.MoreTags
import com.pickledgames.stardewvalleyguide.more.PrivacyOptionsPresenting
import com.pickledgames.stardewvalleyguide.settings.AppSettings
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.FontStyle
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.StardewWoodTabStripMetric
import com.pickledgames.stardewvalleyguide.ui.explore.ExploreDependencies
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellNavigator
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTheme
import com.pickledgames.stardewvalleyguide.ui.shell.StardewShell
import com.pickledgames.stardewvalleyguide.ui.shell.buildTestShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.hubTestTag
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import com.pickledgames.stardewvalleyguide.ui.design.tapOutsideTheDialog
import androidx.compose.ui.test.junit4.StateRestorationTester

/**
 * ASV-518: the More screen through its route ([moreDestinations]), over the app's real settings file ([AppSettings] on
 * [StardewApp.PREFS]), as the shell shows it. iOS cases ported by name (`034ccf35`):
 *
 * - `MoreViewControllerTests.swift`: `testTheContactFooterNeverHyphenatesTheAddress`,
 *   `testSoundSwitchIsLabelledAndOnWhenNotMuted`, `testTheSoundRowIsTheToggleRowAndAFlipChangesWhatIsMutedReads`,
 *   `testEveryRowKeepsItsVisibleTextOnGlassUnderAPlank`, `testPickingAFontRedrawsTheRowsOnScreenAtOnce`,
 *   `testTheSoundSwitchIsItsRowsOneStop`;
 * - `ChecklistHeaderTests.swift`: `testOtherScreensKeepTheirTitles` (its "More" half),
 *   `testTheHeaderAndMoresRowChangeTheSameSetting`, `testTheControlHasItsWordAndATapTargetAndOneStop`,
 *   `testATapWritesTheSettingAndShowsIt`, `testAChangeMadeElsewhereShowsWhenTheListComesBack`;
 * - `ContentPackWiringTests.swift`: `testWithFixturesShownThePackIsOfferedAndAboutListsItsAttribution` (screen half);
 * - ASV-519, `MoreViewControllerTests.swift`: `testSelectingPrivacyRowPresentsForm`, `testFormErrorShowsAlert`,
 *   `testFormSuccessShowsNoAlert`, with a fake presenter passed to the route's privacy hook.
 *
 * Native graphics: the title and footer checks read real text layout (lines, line ends, clipping).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w402dp-h874dp")
class MoreScreenTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val guideData = GuideDataTestFiles.guideData()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()
    private val store = FarmStore(
        room.db.getFarmDao(),
        room.db.getTrackerProgressDao(),
        context.getSharedPreferences("more-screen-test", Context.MODE_PRIVATE),
        room.io,
    )

    /** The app's settings file, the one the route's [AppSettings] reads and writes. */
    private val prefs = context.getSharedPreferences(StardewApp.PREFS, Context.MODE_PRIVATE)

    /** The font scale the screen is drawn at (iOS's content size category). */
    private var fontScale by mutableFloatStateOf(1f)

    private lateinit var nav: NavHostController

    @Before
    fun clearSettings() {
        prefs.edit().remove(AppSettings.MUTED).remove(AppSettings.FONT_STYLE).commit()
    }

    @After
    fun stopCheckingActivities() {
        shadowOf(context as Application).checkActivities(false)
    }

    /**
     * iOS's `FakePrivacyOptions` (`MoreViewControllerTests.swift:436-453`): completes at once with [error], records each
     * presenting activity, and counts the reads of [isRequired].
     */
    private class FakePrivacyOptions(var required: Boolean, var error: Throwable? = null) : PrivacyOptionsPresenting {
        val presenters = mutableListOf<Activity>()
        var reads = 0

        override val isRequired: Boolean
            get() = required.also { reads++ }

        override fun present(activity: Activity, completion: (Throwable?) -> Unit) {
            presenters += activity
            completion(error)
        }
    }

    /** Records each mail intent; with no mail app it throws as Android does, so the alert route is taken. */
    private class FakeMail(var hasMailApp: Boolean) : FeedbackEnvironment {
        val started = mutableListOf<Intent>()

        override fun startActivity(intent: Intent) {
            if (!hasMailApp) throw ActivityNotFoundException()
            started += intent
        }

        override fun copyToClipboard(text: String) = Unit
    }

    private fun composer(environment: FeedbackEnvironment) =
        FeedbackComposer(environment) { FeedbackDiagnostics("6.1.2 (63)", "15", "Google Pixel") }

    private fun deps(feedback: FeedbackComposer?, data: GuideData) = ExploreDependencies(
        guideData = data,
        farmStore = store,
        feedback = feedback,
        push = {},
        openItem = {},
        openVillager = {},
        listDisplayOptions = ListDisplayOptionsStore.create(context),
        sprite = { 0 },
    )

    /**
     * The More route on Today's graph, as the shell registers it, with [feedback] as the shell's composer (null: a host
     * with none), in [StardewTheme] or, with [shellTheme], in the shell's own [ShellTheme] over the app's settings.
     */
    private fun showMore(
        feedback: FeedbackComposer? = composer(FakeMail(hasMailApp = true)),
        data: GuideData = guideData,
        shellTheme: Boolean = false,
        privacyOptions: PrivacyOptionsPresenting? = null,
        tester: StateRestorationTester? = null,
    ) {
        val dependencies = deps(feedback, data)
        val content: @Composable () -> Unit = {
            val theme: @Composable (@Composable () -> Unit) -> Unit = if (shellTheme) {
                { content -> ShellTheme(AppSettings.create(context), content) }
            } else {
                { content -> StardewTheme(darkTheme = false, language = "en", content = content) }
            }
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                theme {
                    nav = rememberNavController()
                    NavHost(nav, startDestination = MoreRoutes.more(ShellTab.Today)) {
                        moreDestinations(ShellTab.Today, { dependencies }, privacyOptions = { privacyOptions })
                    }
                }
            }
        }
        if (tester != null) tester.setContent(content) else compose.setContent { content() }
        compose.waitUntil(TIMEOUT) { compose.onAllNodes(hasTestTag(MoreTags.ROOT)).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun scrollTo(matcher: SemanticsMatcher): SemanticsNodeInteraction {
        compose.onNodeWithTag(MoreTags.ROOT).performScrollToNode(matcher)
        return compose.onNode(matcher)
    }

    private fun row(tag: String): SemanticsNodeInteraction = scrollTo(hasTestTag(tag))

    private fun soundSwitch(): SemanticsNodeInteraction = row(MoreTags.SOUND_EFFECTS)

    /** The text node of [text] inside the row tagged [tag]: the row clears its children's semantics, the unmerged tree keeps them. */
    private fun titleNode(tag: String, text: String): SemanticsNode =
        compose.onNode(hasText(text) and hasAnyAncestor(hasTestTag(tag)), useUnmergedTree = true).fetchSemanticsNode()

    private fun layout(node: SemanticsNode): TextLayoutResult {
        val results = mutableListOf<TextLayoutResult>()
        checkNotNull(node.config[SemanticsActions.GetTextLayoutResult].action).invoke(results)
        return results.single()
    }

    /** iOS `testOtherScreensKeepTheirTitles`, its "More" half: the hub row lands on `more`, titled "More", no farm line. */
    @Test
    fun theMoreHubRowOpensMore() {
        val environment = buildTestShellEnvironment(
            guideData, store, composer(FakeMail(hasMailApp = true)), MutableStateFlow("Sunny Farm"), null,
            MutableStateFlow(ProgressScope.HOST),
        )
        compose.setContent {
            nav = rememberNavController()
            StardewTheme(darkTheme = false, language = "en") {
                CompositionLocalProvider(LocalShellEnvironment provides environment) {
                    StardewShell(farmName = "Sunny Farm", navController = nav)
                }
            }
        }
        compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(ShellTab.Explore.key)).performClick()
        compose.onNode(
            hasContentDescription("More") and hasAnyAncestor(hasTestTag(hubTestTag(ShellTab.Explore))),
        ).performScrollTo().performClick()
        compose.waitUntil(TIMEOUT) { compose.onAllNodes(hasTestTag(MoreTags.ROOT)).fetchSemanticsNodes().isNotEmpty() }
        assertEquals("tab/Explore/more", compose.runOnIdle { ShellNavigator(nav).currentRoute() })
        compose.onNode(isHeading() and hasContentDescription("More")).assertIsDisplayed()
        assertTrue(
            "no farm line on More's bar",
            compose.onAllNodes(hasContentDescription("Sunny Farm", substring = true)).fetchSemanticsNodes().isEmpty(),
        )

        compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(ShellTab.Today.key)).performClick()
        compose.runOnUiThread { ShellNavigator(nav).push(MoreRoutes.more(ShellTab.Today)) }
        compose.waitUntil(TIMEOUT) {
            compose.runOnIdle { ShellNavigator(nav).currentRoute() } == "tab/Today/more" &&
                compose.onAllNodes(hasTestTag(MoreTags.ROOT)).fetchSemanticsNodes().isNotEmpty()
        }
        assertEquals("tab/Today/more", compose.runOnIdle { ShellNavigator(nav).currentRoute() })
        compose.onNodeWithTag(MoreTags.ROOT).assertIsDisplayed()
        compose.onNode(isHeading() and hasContentDescription("More")).assertIsDisplayed()
    }

    /** iOS `testEveryRowKeepsItsVisibleTextOnGlassUnderAPlank`, at the default size and the largest. */
    @Test
    fun everyRowKeepsItsVisibleTextUnderAPlank() {
        showMore()
        for (scale in listOf(1f, 2f)) {
            fontScale = scale
            compose.waitForIdle()
            for (plank in listOf("Contact the Developer", "Sound", "Text", "About")) {
                scrollTo(isHeading() and hasContentDescription(plank) and hasAnyAncestor(hasTestTag(MoreTags.ROOT)))
                    .assertIsDisplayed()
            }
            val rows = listOf(
                MoreTags.SEND_FEEDBACK to "Send Feedback",
                MoreTags.REPORT_INFO to "Report Missing/Incorrect Info",
                MoreTags.SOUND_EFFECTS_ROW to "Sound effects",
                MoreTags.font(FontStyle.Pixel) to "Pixel font",
                MoreTags.font(FontStyle.System) to "System font",
                MoreTags.ABOUT_VERSION to "Version",
                MoreTags.ABOUT_PRIVACY_POLICY to "Privacy Policy",
                MoreTags.ABOUT_WIKI to "Game data: Stardew Valley Wiki",
                MoreTags.ABOUT_LICENSE to "Licence: CC BY-NC-SA 3.0",
            )
            for ((tag, title) in rows) {
                row(tag).assertIsDisplayed()
                val glass = compose.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot
                val text = titleNode(tag, title)
                val shown = text.boundsInRoot
                assertTrue("$title at $scale has width", shown.width > 0f)
                assertEquals("$title at $scale is not clipped", text.size.height.toFloat(), shown.height, 0.5f)
                assertEquals("$title at $scale is not clipped", text.size.width.toFloat(), shown.width, 0.5f)
                // Every line laid out is drawn: none cut by a line limit or a height (the width flag compares the
                // wrapped width with the paragraph's and is set for any line shorter than the row, so it is not read).
                val laidOut = layout(text)
                assertFalse("$title at $scale loses a line", laidOut.multiParagraph.didExceedMaxLines)
                assertFalse("$title at $scale is cut", laidOut.didOverflowHeight)
                if (tag == MoreTags.ABOUT_VERSION) {
                    // The version opens nothing (`.none`): no tap, no button.
                    val version = compose.onNodeWithTag(tag).fetchSemanticsNode().config
                    assertNull(version.getOrNull(SemanticsActions.OnClick))
                    assertNull(version.getOrNull(SemanticsProperties.Role))
                }
                assertTrue("$title at $scale sits on its row", glass.inflate(0.5f).contains(shown.topLeft) && glass.inflate(0.5f).contains(shown.bottomRight))
            }
        }
    }

    /** iOS `testTheContactFooterNeverHyphenatesTheAddress`. */
    @Test
    fun theContactFooterNeverHyphenatesTheAddress() {
        fontScale = 2f
        showMore()
        val footer = scrollTo(hasTestTag(MoreScreenMetric.CONTACT_FOOTER_TAG)).fetchSemanticsNode()
        val result = layout(footer)
        val text = result.layoutInput.text.text
        assertTrue(text.contains(FeedbackMessage.SUPPORT_ADDRESS))
        assertEquals(MoreModel.SUPPORT_FOOTER, text)
        assertEquals(Hyphens.None, result.layoutInput.style.hyphens)
        assertEquals(LineBreak.Simple, result.layoutInput.style.lineBreak)
        assertTrue("the address wraps at the largest size", result.lineCount > 1)
        // No check of the laid-out lines' last characters: an automatic hyphen is drawn, never part of the text, so
        // such a check could not fail. The hyphenation and line-break style asserts above are the guard.
    }

    /** iOS `testSoundSwitchIsLabelledAndOnWhenNotMuted`. */
    @Test
    fun theSoundSwitchIsLabelledAndOnWhenNotMuted() {
        showMore()
        soundSwitch().assertIsOn().assert(isToggleable()).assert(hasText(MoreStrings.SOUND_EFFECTS))
    }

    /** iOS `testTheSoundSwitchIsItsRowsOneStop` and `testTheControlHasItsWordAndATapTargetAndOneStop`. */
    @Test
    fun theSoundSwitchIsItsRowsOneStop() {
        showMore()
        val switch = soundSwitch().assertHeightIsAtLeast(44.dp).fetchSemanticsNode()
        assertEquals(androidx.compose.ui.semantics.Role.Switch, switch.config.getOrNull(SemanticsProperties.Role))
        assertEquals(listOf(MoreStrings.SOUND_EFFECTS), switch.config.getOrNull(SemanticsProperties.Text)?.map { it.text })
        // The row adds no stop of its own: no words, no action, and nothing under it but the switch.
        val rowNode = compose.onNodeWithTag(MoreTags.SOUND_EFFECTS_ROW).fetchSemanticsNode()
        assertNull(rowNode.config.getOrNull(SemanticsProperties.Text))
        assertNull(rowNode.config.getOrNull(SemanticsProperties.ContentDescription))
        assertNull(rowNode.config.getOrNull(SemanticsActions.OnClick))
        val under = compose.onAllNodes(hasAnyAncestor(hasTestTag(MoreTags.SOUND_EFFECTS_ROW))).fetchSemanticsNodes()
        assertEquals("one stop", listOf(MoreTags.SOUND_EFFECTS), under.map { it.config.getOrNull(SemanticsProperties.TestTag) })
    }

    /**
     * iOS `testTheSoundRowIsTheToggleRowAndAFlipChangesWhatIsMutedReads`, `testTheHeaderAndMoresRowChangeTheSameSetting`
     * and `testATapWritesTheSettingAndShowsIt`: a tap writes the saved `muted` the check-off sound reads.
     */
    @Test
    fun aFlipChangesWhatIsMutedReads() {
        showMore()
        assertFalse(prefs.contains(AppSettings.MUTED))
        soundSwitch().performClick()
        compose.waitUntil(TIMEOUT) {
            prefs.getBoolean(AppSettings.MUTED, false) && compose.onAllNodes(hasTestTag(MoreTags.SOUND_EFFECTS) and isOff()).fetchSemanticsNodes().isNotEmpty()
        }
        assertTrue("off is muted", prefs.getBoolean(AppSettings.MUTED, false))
        soundSwitch().assertIsOff()

        soundSwitch().performClick()
        compose.waitUntil(TIMEOUT) {
            !prefs.getBoolean(AppSettings.MUTED, true) && compose.onAllNodes(hasTestTag(MoreTags.SOUND_EFFECTS) and isOn()).fetchSemanticsNodes().isNotEmpty()
        }
        assertFalse("on is not", prefs.getBoolean(AppSettings.MUTED, true))
        soundSwitch().assertIsOn()
    }

    /** iOS `testAChangeMadeElsewhereShowsWhenTheListComesBack`: a write through another [AppSettings] shows at once. */
    @Test
    fun aChangeMadeElsewhereShows() {
        showMore()
        soundSwitch().assertIsOn()
        compose.runOnUiThread { AppSettings.create(context).setMuted(true) }
        compose.waitUntil(TIMEOUT) {
            compose.onAllNodes(hasTestTag(MoreTags.SOUND_EFFECTS) and isOff()).fetchSemanticsNodes().isNotEmpty()
        }
        soundSwitch().assertIsOff()
        assertEquals(MoreRoutes.more(ShellTab.Today), compose.runOnIdle { nav.currentDestination?.route })
    }

    /** iOS `testPickingAFontRedrawsTheRowsOnScreenAtOnce`, inside the shell's own theme. */
    @Test
    fun pickingAFontRedrawsTheRowsAtOnce() {
        showMore(shellTheme = true)
        row(MoreTags.SEND_FEEDBACK)
        val before = layout(titleNode(MoreTags.SEND_FEEDBACK, MoreStrings.SEND_FEEDBACK)).layoutInput.style
        assertNotNull("the pixel face draws its hard shadow", before.shadow)
        assertTrue(isMarked(MoreTags.font(FontStyle.Pixel)))
        assertFalse(isMarked(MoreTags.font(FontStyle.System)))

        row(MoreTags.font(FontStyle.System)).performClick()
        compose.waitUntil(TIMEOUT) { prefs.getString(AppSettings.FONT_STYLE, null) == "system" && isMarked(MoreTags.font(FontStyle.System)) }
        assertEquals("system", prefs.getString(AppSettings.FONT_STYLE, null))

        row(MoreTags.SEND_FEEDBACK)
        val after = layout(titleNode(MoreTags.SEND_FEEDBACK, MoreStrings.SEND_FEEDBACK)).layoutInput.style
        assertNull("no hard shadow under the system font", after.shadow)
        assertNotEquals("a new face", before.fontFamily, after.fontFamily)
        row(MoreTags.font(FontStyle.System)).assertIsSelected()
        assertFalse(isMarked(MoreTags.font(FontStyle.Pixel)))
    }

    private fun isMarked(tag: String): Boolean =
        compose.onNodeWithTag(MoreTags.ROOT).performScrollToNode(hasTestTag(tag)).let {
            compose.onNodeWithTag(tag).fetchSemanticsNode().config.getOrNull(SemanticsProperties.Selected) == true
        }

    /** iOS `testWithFixturesShownThePackIsOfferedAndAboutListsItsAttribution`, the screen half. */
    @Test
    fun aboutListsAnInstalledPack() {
        showMore(data = GuideData(FileGuideDataSource(GuideDataTestFiles.assetsDir), includeFixturePacks = true))
        row(MoreTags.aboutPack(0)).assertIsDisplayed().assert(hasContentDescription("Test Fixture Pack", substring = true))
    }

    @Test
    fun aboutListsNoPackWithoutFixtures() {
        showMore()
        row(MoreTags.ABOUT_LICENSE).assertIsDisplayed()
        compose.onNodeWithTag(MoreTags.aboutPack(0)).assertDoesNotExist()
    }

    /** The Contact rows' one mail flow (iOS `presentReportIssue`): the alert with no mail app, one mail with one. */
    @Test
    fun theContactRowsOpenTheMailFlow() {
        val mail = FakeMail(hasMailApp = false)
        showMore(feedback = composer(mail))
        row(MoreTags.SEND_FEEDBACK).performClick()
        compose.onNodeWithText(FeedbackComposer.EMAIL_NOT_AVAILABLE).assertIsDisplayed()
        compose.onNodeWithText(FeedbackComposer.OK).performClick()
        compose.onNodeWithText(FeedbackComposer.EMAIL_NOT_AVAILABLE).assertDoesNotExist()

        mail.hasMailApp = true
        row(MoreTags.REPORT_INFO).performClick()
        compose.waitForIdle()
        val sent = mail.started.single()
        assertEquals(Intent.ACTION_SENDTO, sent.action)
        assertEquals("Stardew Guide: Missing/Incorrect Info", sent.getStringExtra(Intent.EXTRA_SUBJECT))
        compose.onNodeWithText(FeedbackComposer.EMAIL_NOT_AVAILABLE).assertDoesNotExist()
    }

    /** A host with no composer (`ExploreDependencies.feedback` null): the screen's own one still shows the alert. */
    @Test
    fun withNoShellComposerTheContactRowsStillShowTheAlert() {
        shadowOf(context as Application).checkActivities(true)
        showMore(feedback = null)
        row(MoreTags.SEND_FEEDBACK).performClick()
        compose.onNodeWithText(FeedbackComposer.EMAIL_NOT_AVAILABLE).assertIsDisplayed()
        compose.onNodeWithText(FeedbackComposer.OK).performClick()
        compose.onNodeWithText(FeedbackComposer.EMAIL_NOT_AVAILABLE).assertDoesNotExist()
    }

    @Test
    fun wikiAndLicenceLeaveTheApp() {
        showMore()
        val started = shadowOf(context as Application)
        while (started.nextStartedActivity != null) continue
        row(MoreTags.ABOUT_WIKI).performClick()
        val wiki = started.nextStartedActivity
        assertEquals(Intent.ACTION_VIEW, wiki.action)
        assertEquals("https://stardewvalleywiki.com", wiki.dataString)
        row(MoreTags.ABOUT_LICENSE).performClick()
        val licence = started.nextStartedActivity
        assertEquals(Intent.ACTION_VIEW, licence.action)
        assertEquals("https://creativecommons.org/licenses/by-nc-sa/3.0/", licence.dataString)
        assertNull("one start each", started.nextStartedActivity)
    }

    /** Listed with no Privacy section (consent not required), and opened outside the app. */
    @Test
    fun thePrivacyPolicyLeavesTheApp() {
        showMore()
        val started = shadowOf(context as Application)
        while (started.nextStartedActivity != null) continue
        compose.onNodeWithTag(MoreTags.PRIVACY_OPTIONS).assertDoesNotExist()
        row(MoreTags.ABOUT_PRIVACY_POLICY).performClick()
        val policy = started.nextStartedActivity
        assertEquals(Intent.ACTION_VIEW, policy.action)
        assertEquals("https://pickledgames.github.io/Privacy.html", policy.dataString)
        assertNull("one start", started.nextStartedActivity)
    }

    /** With no browser (Robolectric checks for an activity that takes the intent), the taps start nothing and do not crash. */
    @Test
    fun wikiAndLicenceLeaveTheAppWithNoBrowserStartNothing() {
        val started = shadowOf(context as Application)
        started.checkActivities(true)
        showMore()
        while (started.nextStartedActivity != null) continue
        row(MoreTags.ABOUT_PRIVACY_POLICY).performClick()
        row(MoreTags.ABOUT_WIKI).performClick()
        row(MoreTags.ABOUT_LICENSE).performClick()
        compose.waitForIdle()
        assertNull("nothing started", started.nextStartedActivity)
        compose.onNodeWithTag(MoreTags.ABOUT_LICENSE).assertIsDisplayed()
    }

    /** The shell with Explore's More open through the hub row, as `theMoreHubRowOpensMore`. */
    private fun showMoreInShell() {
        val environment = buildTestShellEnvironment(
            guideData, store, composer(FakeMail(hasMailApp = true)), MutableStateFlow("Sunny Farm"), null,
            MutableStateFlow(ProgressScope.HOST),
        )
        compose.setContent {
            nav = rememberNavController()
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                StardewTheme(darkTheme = false, language = "en") {
                    CompositionLocalProvider(LocalShellEnvironment provides environment) {
                        StardewShell(farmName = "Sunny Farm", navController = nav)
                    }
                }
            }
        }
        compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(ShellTab.Explore.key)).performClick()
        compose.onNode(
            hasContentDescription("More") and hasAnyAncestor(hasTestTag(hubTestTag(ShellTab.Explore))),
        ).performScrollTo().performClick()
        compose.waitUntil(TIMEOUT) { compose.onAllNodes(hasTestTag(MoreTags.ROOT)).fetchSemanticsNodes().isNotEmpty() }
    }

    /**
     * A tab switch disposes More's composition; its return lands where the list was (About), not at the top. At font
     * scale 2.0, so the list is taller than the screen and About is reached only by scrolling.
     */
    @Test
    fun aTabSwitchAndReturnKeepsTheScrollPosition() {
        fontScale = 2f
        showMoreInShell()
        compose.onNodeWithTag(MoreTags.SEND_FEEDBACK).assertIsDisplayed()
        compose.onNodeWithTag(MoreTags.ABOUT_LICENSE).assertDoesNotExist()
        row(MoreTags.ABOUT_LICENSE).assertIsDisplayed()
        compose.onNodeWithTag(MoreTags.SEND_FEEDBACK).assertDoesNotExist()
        compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(ShellTab.Today.key)).performClick()
        compose.waitUntil(TIMEOUT) { compose.onAllNodes(hasTestTag(MoreTags.ROOT)).fetchSemanticsNodes().isEmpty() }
        compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(ShellTab.Explore.key)).performClick()
        compose.waitUntil(TIMEOUT) { compose.onAllNodes(hasTestTag(MoreTags.ABOUT_LICENSE)).fetchSemanticsNodes().isNotEmpty() }
        assertEquals("tab/Explore/more", compose.runOnIdle { ShellNavigator(nav).currentRoute() })
        compose.onNodeWithTag(MoreTags.ABOUT_LICENSE).assertIsDisplayed()
        compose.onNodeWithTag(MoreTags.SEND_FEEDBACK).assertDoesNotExist()
    }

    /** While the host builds the model (the packs are read first) the bar and backdrop draw; only the list waits. */
    @Test
    fun theBarDrawsBeforeTheModel() {
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                MoreScreen(model = null, feedback = composer(FakeMail(hasMailApp = true)))
            }
        }
        compose.onNode(isHeading() and hasContentDescription("More")).assertIsDisplayed()
        compose.onNodeWithTag(MoreTags.ROOT).assertDoesNotExist()
    }

    /** iOS `testSelectingPrivacyRowPresentsForm`: one tap presents once, over the screen's activity. */
    @Test
    fun selectingPrivacyRowPresentsForm() {
        val fake = FakePrivacyOptions(required = true)
        showMore(privacyOptions = fake)
        row(MoreTags.PRIVACY_OPTIONS).assertIsDisplayed().performClick()
        compose.waitForIdle()
        assertEquals(1, fake.presenters.size)
        assertTrue("the screen's activity", fake.presenters.single() === compose.activity)
    }

    /** iOS `testFormErrorShowsAlert`: the alert's title and message; "OK" closes it. */
    @Test
    fun formErrorShowsAlert() {
        val fake = FakePrivacyOptions(required = true, error = IllegalStateException("UMP 1"))
        showMore(privacyOptions = fake)
        row(MoreTags.PRIVACY_OPTIONS).performClick()
        compose.onNodeWithText("Privacy Options Unavailable").assertIsDisplayed()
        compose.onNodeWithText("We couldn't open your privacy options. Please check your connection and try again.")
            .assertIsDisplayed()
        compose.onNodeWithText("OK").performClick()
        compose.onNodeWithTag(MoreScreenMetric.PRIVACY_ALERT_TAG).assertDoesNotExist()
        compose.onNodeWithText("Privacy Options Unavailable").assertDoesNotExist()
        assertEquals(1, fake.presenters.size)
    }

    /** ASV-687 (BACKLOG 15.7): a tap outside keeps the alert; only "OK" or Back closes it. */
    @Test
    fun aTapOutsideKeepsThePrivacyAlertOpen() {
        showMore(privacyOptions = FakePrivacyOptions(required = true, error = IllegalStateException("UMP 1")))
        row(MoreTags.PRIVACY_OPTIONS).performClick()
        compose.onNodeWithText("Privacy Options Unavailable").assertIsDisplayed()

        compose.runOnUiThread { tapOutsideTheDialog() }
        compose.waitForIdle()

        compose.onNodeWithText("Privacy Options Unavailable").assertIsDisplayed()
    }

    /** ASV-687: the screen saves the alert, as the model is built again after a rotation. */
    @Test
    fun thePrivacyAlertSurvivesARestore() {
        val restoration = StateRestorationTester(compose)
        val privacy = FakePrivacyOptions(required = true, error = IllegalStateException("UMP 1"))
        showMore(privacyOptions = privacy, tester = restoration)
        row(MoreTags.PRIVACY_OPTIONS).performClick()
        compose.onNodeWithText("Privacy Options Unavailable").assertIsDisplayed()

        restoration.emulateSavedInstanceStateRestore()
        compose.waitUntil(TIMEOUT) { compose.onAllNodes(hasTestTag(MoreTags.PRIVACY_OPTIONS)).fetchSemanticsNodes().isNotEmpty() }

        compose.onNodeWithText("Privacy Options Unavailable").assertIsDisplayed()
        compose.onNodeWithText("OK").performClick()
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithText("Privacy Options Unavailable").assertDoesNotExist()
    }

    /** iOS `testFormSuccessShowsNoAlert`. */
    @Test
    fun formSuccessShowsNoAlert() {
        val fake = FakePrivacyOptions(required = true)
        showMore(privacyOptions = fake)
        row(MoreTags.PRIVACY_OPTIONS).performClick()
        compose.waitForIdle()
        assertEquals(1, fake.presenters.size)
        compose.onNodeWithTag(MoreScreenMetric.PRIVACY_ALERT_TAG).assertDoesNotExist()
        compose.onNodeWithText("Privacy Options Unavailable").assertDoesNotExist()
    }

    /** A presenter that says the entry point is not required: the route lists no Privacy, reading `isRequired` once. */
    @Test
    fun aPresenterThatIsNotRequiredListsNoPrivacy() {
        val fake = FakePrivacyOptions(required = false)
        showMore(privacyOptions = fake)
        scrollTo(hasTestTag(MoreScreenMetric.CONTACT_FOOTER_TAG)).assertIsDisplayed()
        compose.onNodeWithTag(MoreTags.PRIVACY_OPTIONS).assertDoesNotExist()
        compose.onNode(isHeading() and hasContentDescription("Privacy")).assertDoesNotExist()
        row(MoreTags.ABOUT_LICENSE).assertIsDisplayed()
        compose.onNodeWithTag(MoreTags.PRIVACY_OPTIONS).assertDoesNotExist()
        assertEquals("read once", 1, fake.reads)
    }

    /** The shell's own More route lists Privacy when the app's UMP says it must, and a double tap shows one form. */
    @Test
    @Config(application = ConsentApp::class)
    fun theShellsRouteListsUmpsPrivacyOptions_andADoubleTapShowsOneForm() {
        val sdk = ApplicationProvider.getApplicationContext<ConsentApp>().sdk.apply { privacyOptionsRequired = true }
        showMoreInShell()
        assertEquals(MoreRoutes.more(ShellTab.Explore), compose.runOnIdle { ShellNavigator(nav).currentRoute() })

        row(MoreTags.PRIVACY_OPTIONS).assertIsDisplayed().performClick()
        row(MoreTags.PRIVACY_OPTIONS).performClick()
        compose.waitForIdle()

        assertEquals(1, sdk.privacyForms.size)
    }

    /** Where UMP does not require the entry point, the shell's route lists no Privacy. */
    @Test
    @Config(application = ConsentApp::class)
    fun theShellsRouteListsNoPrivacyWhenUmpDoesNotRequireIt() {
        showMoreInShell()
        // Privacy would follow Contact's footer, on screen here at the top.
        scrollTo(hasTestTag(MoreScreenMetric.CONTACT_FOOTER_TAG)).assertIsDisplayed()
        compose.onNodeWithTag(MoreTags.PRIVACY_OPTIONS).assertDoesNotExist()
        compose.onNode(isHeading() and hasContentDescription("Privacy")).assertDoesNotExist()
    }

    /** An application with consent, as `StardewApp` is, over a fake UMP. */
    class ConsentApp : Application(), AdSdkProvider {
        val sdk = FakeAdSdk()

        override fun adSdk(): AdSdk = sdk
    }

    /**
     * iOS reads `isRequired` once per screen (`viewDidLoad`). The shell's tab switch disposes More's composition and
     * rebuilds its model on return; the snapshot is saved with the entry, so the return reads it no more and keeps the
     * section although the status has since turned false.
     */
    @Test
    fun aTabSwitchAndReturnDoesNotReadIsRequiredAgain() {
        val fake = FakePrivacyOptions(required = true)
        val dependencies = deps(composer(FakeMail(hasMailApp = true)), guideData)
        val todayRoot = "${ShellTab.Today.route}/root"
        val exploreRoot = "${ShellTab.Explore.route}/root"
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                nav = rememberNavController()
                NavHost(nav, startDestination = ShellTab.Today.route) {
                    navigation(startDestination = todayRoot, route = ShellTab.Today.route) {
                        composable(todayRoot) {}
                        moreDestinations(ShellTab.Today, { dependencies }, privacyOptions = { fake })
                    }
                    navigation(startDestination = exploreRoot, route = ShellTab.Explore.route) {
                        composable(exploreRoot) {}
                    }
                }
            }
        }
        compose.runOnUiThread { nav.navigate(MoreRoutes.more(ShellTab.Today)) }
        compose.waitUntil(TIMEOUT) { compose.onAllNodes(hasTestTag(MoreTags.ROOT)).fetchSemanticsNodes().isNotEmpty() }
        row(MoreTags.PRIVACY_OPTIONS).assertIsDisplayed()
        assertEquals(1, fake.reads)
        fake.required = false

        // The shell's tab switch (`StardewShell`'s `onSelect`): away and back.
        for (tab in listOf(ShellTab.Explore, ShellTab.Today)) {
            compose.runOnUiThread {
                nav.navigate(tab.route) {
                    popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                    launchSingleTop = true
                    restoreState = true
                }
            }
            compose.waitForIdle()
        }
        compose.waitUntil(TIMEOUT) {
            compose.onAllNodes(hasTestTag(MoreTags.ROOT)).fetchSemanticsNodes().isNotEmpty() &&
                compose.onAllNodes(hasTestTag(MoreTags.PRIVACY_OPTIONS)).fetchSemanticsNodes().isNotEmpty()
        }
        assertEquals(MoreRoutes.more(ShellTab.Today), compose.runOnIdle { nav.currentDestination?.route })
        row(MoreTags.PRIVACY_OPTIONS).assertIsDisplayed()
        assertEquals("read once per screen", 1, fake.reads)
    }


    private companion object {
        const val TIMEOUT = 10_000L
    }
}
