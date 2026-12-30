package com.pickledgames.stardewvalleyguide.more

import android.app.Activity
import com.pickledgames.stardewvalleyguide.feedback.FeedbackDiagnostics
import com.pickledgames.stardewvalleyguide.feedback.FeedbackKind
import com.pickledgames.stardewvalleyguide.guidedata.FileGuideDataSource
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.ui.design.FontStyle
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowAccessory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * ASV-516: the More screen's sections, rows and actions. Ports iOS `MoreViewControllerTests.swift` (`034ccf35`) by
 * name, the More half of `ProSettingsViewTests.testMoreListsAProSectionWhoseRowPushesTheScreenOnlyWhenTheHostSuppliesIt`
 * and the About halves of `ContentPackWiringTests`' fixture-visibility pair. ASV-519 adds the Privacy section's cases
 * (`testPrivacySectionHiddenWhenNotRequired`, `testPrivacySectionShownWhenRequired`,
 * `testContactRowsUnchangedWhenPrivacyShown`) and `isRequiredIsReadOnceWhenBuilt`.
 */
class MoreModelTest {

    private val opened = mutableListOf<String>()
    private val sent = mutableListOf<FeedbackKind>()

    /** A saved mute: what the host stores, and every write. */
    private class SoundStore(muted: Boolean) {
        val muted = MutableStateFlow(muted)
        val writes = mutableListOf<Boolean>()
        val setting = SoundEffectsSetting(isMuted = this.muted, setMuted = { this.muted.value = it; writes += it })
    }

    /** A saved font: what the host stores, and every write. */
    private class FontStore(style: FontStyle) {
        val style = MutableStateFlow(style)
        val writes = mutableListOf<FontStyle>()
        val setting = FontStyleSetting(current = this.style, select = { this.style.value = it; writes += it })
    }

    /** iOS's `FakePrivacyOptions` (`MoreViewControllerTests.swift:436-453`): its `isRequired` and every presentation. */
    private class FakePrivacyOptions(override var isRequired: Boolean) : PrivacyOptionsPresenting {
        var error: Throwable? = null
        val presenters = mutableListOf<Activity>()

        override fun present(activity: Activity, completion: (Throwable?) -> Unit) {
            presenters += activity
            completion(error)
        }
    }

    private fun makeMore(
        soundEffects: SoundEffectsSetting? = null,
        fontStyle: FontStyleSetting? = null,
        proSettings: (() -> Unit)? = null,
        attributions: List<AboutAttribution> = emptyList(),
        privacyOptions: PrivacyOptionsPresenting? = null,
        usageTracking: UsageTrackingSetting? = null,
    ) = MoreModel(
        soundEffects = soundEffects,
        fontStyle = fontStyle,
        proSettings = proSettings,
        attributions = attributions,
        diagnostics = { FeedbackDiagnostics(appVersion = "9.9.9 (42)", osVersion = "15", deviceModel = "Google Pixel 9") },
        openUrl = { opened += it },
        sendFeedback = { sent += it },
        privacyOptions = privacyOptions,
        usageTracking = usageTracking,
    )

    private fun MoreModel.now(): MoreState = runBlocking { state.first() }

    private fun MoreState.rows(section: MoreSection): List<MoreRow> = sections.single { it.first == section }.second

    private fun MoreModel.headers(): List<String> = now().sections.map { header(it.first) }

    @Test
    fun aboutShowsVersionPrivacyPolicyWikiAttributionAndLicence() {
        val more = makeMore()
        val state = more.now()
        assertEquals(listOf(MoreSection.CONTACT, MoreSection.ABOUT), state.sections.map { it.first })
        val about = state.rows(MoreSection.ABOUT)
        assertEquals(listOf("more_about_version", "more_about_privacy_policy", "more_about_wiki", "more_about_license"), about.map { it.testTag })
        val version = about[0]
        assertEquals("Version", version.title)
        assertEquals("the version is the row's second line", "9.9.9 (42)", version.subtitle)
        assertEquals("the version opens nothing", StardewRowAccessory.None, version.accessory)
        assertEquals(listOf("Version", "Privacy Policy", "Game data: Stardew Valley Wiki", "Licence: CC BY-NC-SA 3.0"), about.map { it.title })
        assertEquals(listOf("9.9.9 (42)", null, "stardewvalleywiki.com", null), about.map { it.subtitle })
        assertEquals(
            "the policy, the wiki and the licence leave the app",
            listOf(StardewRowAccessory.None) + List(3) { StardewRowAccessory.LeavesApp },
            about.map { it.accessory },
        )
        val footer = more.footer(MoreSection.ABOUT)
        assertTrue(footer.contains("Stardew Valley Wiki"))
        assertTrue(footer.contains("stardewvalleywiki.com"))
        assertTrue(footer.contains("Attribution-NonCommercial-ShareAlike 3.0"))
    }

    @Test
    fun aboutListsTheInjectedAttributionsAfterTheLicence() {
        val attributions = listOf(
            AboutAttribution(title = "Test Fixture Pack", text = "Fixture data, not game content."),
            AboutAttribution(title = "Second Pack", text = "By someone else."),
        )
        val more = makeMore(attributions = attributions)
        val about = more.now().rows(MoreSection.ABOUT)
        assertEquals("About", more.header(more.now().sections.last().first))
        assertEquals(
            listOf(
                "more_about_version", "more_about_privacy_policy", "more_about_wiki", "more_about_license",
                "more_about_pack_0", "more_about_pack_1",
            ),
            about.map { it.testTag },
        )
        assertEquals("Test Fixture Pack", about[4].title)
        assertEquals("Fixture data, not game content.", about[4].subtitle)
        assertEquals("Second Pack", about[5].title)
        assertEquals("By someone else.", about[5].subtitle)
        assertEquals("an attribution opens nothing", StardewRowAccessory.None, about[4].accessory)
        more.select(about[4])
        assertTrue(opened.isEmpty())
        assertTrue(sent.isEmpty())

        assertEquals(4, makeMore().now().rows(MoreSection.ABOUT).size)
    }

    @Test
    fun tappingWikiAndLicenceOpensTheirLinks() {
        val more = makeMore()
        val about = more.now().rows(MoreSection.ABOUT)
        more.select(about[2])
        more.select(about[3])
        more.select(about[0]) // version: no link
        assertEquals(listOf("https://stardewvalleywiki.com", "https://creativecommons.org/licenses/by-nc-sa/3.0/"), opened)
    }

    /** Google Play wants the policy for every player: it is listed whether or not the Privacy section is. */
    @Test
    fun thePrivacyPolicyIsAlwaysListedAndOpensThePublishedPage() {
        for (required in listOf(null, false, true)) {
            opened.clear()
            val more = makeMore(privacyOptions = required?.let { FakePrivacyOptions(it) })
            val row = more.now().rows(MoreSection.ABOUT).single { it.testTag == "more_about_privacy_policy" }
            assertEquals("Privacy Policy", row.title)
            more.select(row)
            assertEquals("required = $required", listOf("https://pickledgames.github.io/Privacy.html"), opened)
        }
    }

    @Test
    fun theContactRowsSendTheirKind() {
        val more = makeMore()
        val contact = more.now().rows(MoreSection.CONTACT)
        assertEquals(listOf("Send Feedback", "Report Missing/Incorrect Info"), contact.map { it.title })
        assertEquals(listOf("more_send_feedback", "more_report_info"), contact.map { it.testTag })
        assertEquals(listOf(StardewRowAccessory.Opens, StardewRowAccessory.Opens), contact.map { it.accessory })
        contact.forEach(more::select)
        assertEquals(listOf(FeedbackKind.PROBLEM, FeedbackKind.INCORRECT_INFO), sent)
        assertTrue(opened.isEmpty())
        assertEquals("Contact the Developer", more.header(MoreSection.CONTACT))
        assertEquals(
            "Feedback is sent from the app, with your farm data. The form lists everything it sends.",
            more.footer(MoreSection.CONTACT),
        )
    }

    @Test
    fun aSavedMuteShowsTheSwitchOff() {
        val state = makeMore(soundEffects = SoundStore(muted = true).setting).now()
        assertEquals("muted: the switch is off", true, state.isMuted)
        assertEquals(listOf("Sound effects"), state.rows(MoreSection.SOUND).map { it.title })
    }

    @Test
    fun soundIsOnWhenNotMuted() {
        val more = makeMore(soundEffects = SoundStore(muted = false).setting)
        val state = more.now()
        assertEquals("not muted: the switch is on", false, state.isMuted)
        val row = state.rows(MoreSection.SOUND).single()
        assertEquals("Sound effects", row.title)
        assertEquals("more_sound_effects_row", row.testTag)
        assertEquals("the switch acts in place", StardewRowAccessory.InPlace, row.accessory)
        assertEquals("the switch's own tag", "more_sound_effects", MoreTags.SOUND_EFFECTS)
        assertEquals("Sound", more.header(MoreSection.SOUND))
        assertEquals("Plays a sound when you check off or un-check an item.", more.footer(MoreSection.SOUND))
    }

    @Test
    fun flippingTheSwitchWritesTheInvertedValue() {
        val store = SoundStore(muted = false)
        val more = makeMore(soundEffects = store.setting)

        more.setSoundEffects(false)
        assertEquals(listOf(true), store.writes)
        assertEquals(true, more.now().isMuted)

        more.setSoundEffects(true)
        assertEquals(listOf(true, false), store.writes)
        assertEquals(false, more.now().isMuted)
    }

    @Test
    fun noSoundSectionWithoutASetting() {
        val more = makeMore()
        assertEquals(listOf("Contact the Developer", "About"), more.headers())
        assertNull(more.now().isMuted)
    }

    @Test
    fun theTextSectionOffersBothFontsAndMarksTheSavedOne() {
        val more = makeMore(fontStyle = FontStore(FontStyle.Pixel).setting)
        val text = more.now().rows(MoreSection.TEXT)
        assertEquals(listOf("Pixel font", "System font"), text.map { it.title })
        assertEquals(listOf("more_font_pixel", "more_font_system"), text.map { it.testTag })
        assertEquals(listOf(true, false), text.map { it.isMarked })
        assertEquals(listOf(StardewRowAccessory.InPlace, StardewRowAccessory.InPlace), text.map { it.accessory })
        assertEquals("Text", more.header(MoreSection.TEXT))
        assertEquals("Text size follows your device's setting.", more.footer(MoreSection.TEXT))
    }

    @Test
    fun tappingAFontHandsItToTheHostAndMovesTheMark() {
        val store = FontStore(FontStyle.Pixel)
        val more = makeMore(fontStyle = store.setting)
        val system = more.now().rows(MoreSection.TEXT).single { it.title == "System font" }

        more.select(system)

        assertEquals(listOf(FontStyle.System), store.writes)
        assertEquals(listOf(false, true), more.now().rows(MoreSection.TEXT).map { it.isMarked })
    }

    @Test
    fun noSettingHidesTheTextSection() {
        val more = makeMore()
        assertFalse(more.now().sections.any { it.first == MoreSection.TEXT })
        assertFalse(more.headers().contains("Text"))
    }

    @Test
    fun theProSectionIsListedOnlyWithProSettings() {
        assertFalse(makeMore().now().sections.any { it.first == MoreSection.PRO })

        var opens = 0
        val more = makeMore(proSettings = { opens += 1 })
        val sections = more.now().sections.map { it.first }
        assertEquals(listOf(MoreSection.CONTACT, MoreSection.PRO, MoreSection.ABOUT), sections)
        assertEquals("Pro", more.header(MoreSection.PRO))
        val row = more.now().rows(MoreSection.PRO).single()
        assertEquals("Pro settings", row.title)
        assertEquals("more_pro_settings", row.testTag)
        assertEquals(StardewRowAccessory.Opens, row.accessory)
        assertEquals("Reminders about your farm's next day.", more.footer(MoreSection.PRO))
        more.select(row)
        assertEquals(1, opens)
        assertTrue(opened.isEmpty())
        assertTrue(sent.isEmpty())
    }

    @Test
    fun theSectionOrderIsIOSs() {
        val more = makeMore(
            soundEffects = SoundStore(muted = false).setting,
            fontStyle = FontStore(FontStyle.Pixel).setting,
            proSettings = {},
        )
        assertEquals(listOf("Contact the Developer", "Pro", "Sound", "Text", "About"), more.headers())
    }

    @Test
    fun packAttributionsFollowTheFixtureSwitch() = runBlocking {
        val root = GuideDataTestFiles.assetsDir
        val hidden = packAttributions(GuideData(FileGuideDataSource(root)))
        assertTrue("fixtures hidden: no attribution", hidden.isEmpty())
        assertFalse(makeMore(attributions = hidden).now().rows(MoreSection.ABOUT).any { it.testTag == "more_about_pack_0" })

        val shown = packAttributions(GuideData(FileGuideDataSource(root), includeFixturePacks = true))
        val first = shown.first()
        assertEquals("Test Fixture Pack", first.title)
        assertTrue(first.text.isNotEmpty())
        assertTrue(makeMore(attributions = shown).now().rows(MoreSection.ABOUT).any { it.testTag == "more_about_pack_0" })
    }

    /** iOS `testPrivacySectionHiddenWhenNotRequired`; no presenter (iOS `NoPrivacyOptions`) gives the same. */
    @Test
    fun privacySectionHiddenWhenNotRequired() {
        val notRequired = makeMore(privacyOptions = FakePrivacyOptions(isRequired = false))
        assertEquals(listOf("Contact the Developer", "About"), notRequired.headers())
        assertEquals(listOf("Contact the Developer", "About"), makeMore(privacyOptions = null).headers())
    }

    /** ASV-712: with the tracking setting Privacy is always there, the ads row first when it is required. */
    @Test
    fun featureTrackingIsInPrivacy() {
        val on = MutableStateFlow(true)
        val setting = UsageTrackingSetting(on) { on.value = it }
        val more = makeMore(usageTracking = setting, privacyOptions = FakePrivacyOptions(isRequired = false))
        assertEquals(listOf("Contact the Developer", "Privacy", "About"), more.headers())
        val row = more.now().rows(MoreSection.PRIVACY).single()
        assertEquals("Feature tracking", row.title)
        assertEquals("more_feature_tracking_row", row.testTag)
        assertEquals(StardewRowAccessory.InPlace, row.accessory)
        val footer = "Feature tracking notes which features you use, never what you type. It leaves your device only with " +
            "feedback you send."
        assertEquals(footer, more.footer(MoreSection.PRIVACY))
        assertEquals(true, more.now().isTrackingUsage)
        more.setTrackingUsage(false)
        assertEquals(false, more.now().isTrackingUsage)

        val both = makeMore(usageTracking = setting, privacyOptions = FakePrivacyOptions(isRequired = true))
        assertEquals(listOf("Privacy Options", "Feature tracking"), both.now().rows(MoreSection.PRIVACY).map { it.title })
        assertEquals("Review or change how your data is used for ads.\n\n$footer", both.footer(MoreSection.PRIVACY))
    }

    /** iOS `testPrivacySectionShownWhenRequired`: Privacy second, one row, its accessory, title and footer. */
    @Test
    fun privacySectionShownWhenRequired() {
        val more = makeMore(privacyOptions = FakePrivacyOptions(isRequired = true))
        val state = more.now()
        assertEquals(listOf("Contact the Developer", "Privacy", "About"), more.headers())
        assertEquals(MoreSection.PRIVACY, state.sections[1].first)
        val row = state.rows(MoreSection.PRIVACY).single()
        assertEquals("more_privacy_options", row.testTag)
        assertEquals("Privacy Options", row.title)
        assertEquals(StardewRowAccessory.Opens, row.accessory)
        assertEquals("Review or change how your data is used for ads.", more.footer(MoreSection.PRIVACY))
        assertEquals(
            listOf("Contact the Developer", "Privacy", "Pro", "Sound", "Text", "About"),
            makeMore(
                soundEffects = SoundStore(muted = false).setting,
                fontStyle = FontStore(FontStyle.Pixel).setting,
                proSettings = {},
                privacyOptions = FakePrivacyOptions(isRequired = true),
            ).headers(),
        )
    }

    /** iOS `testContactRowsUnchangedWhenPrivacyShown`. */
    @Test
    fun contactRowsUnchangedWhenPrivacyShown() {
        val more = makeMore(privacyOptions = FakePrivacyOptions(isRequired = true))
        assertEquals(listOf("more_send_feedback", "more_report_info"), more.now().rows(MoreSection.CONTACT).map { it.testTag })
    }

    /** iOS snapshots `isRequired` in `viewDidLoad`: a status that turns false after the model is built keeps the section. */
    @Test
    fun isRequiredIsReadOnceWhenBuilt() {
        val fake = FakePrivacyOptions(isRequired = true)
        val more = makeMore(privacyOptions = fake)
        fake.isRequired = false
        assertEquals(listOf("Contact the Developer", "Privacy", "About"), more.headers())
        val other = FakePrivacyOptions(isRequired = false)
        val hidden = makeMore(privacyOptions = other)
        other.isRequired = true
        assertEquals(listOf("Contact the Developer", "About"), hidden.headers())
    }

    /** The Privacy row's `select` does nothing: its form needs the screen's `Activity` ([MoreModel.presentPrivacyOptions]). */
    @Test
    fun selectingThePrivacyRowWithoutAnActivityOpensNothing() {
        val fake = FakePrivacyOptions(isRequired = true)
        val more = makeMore(privacyOptions = fake)
        more.select(more.now().rows(MoreSection.PRIVACY).single())
        assertTrue(fake.presenters.isEmpty())
        assertTrue(opened.isEmpty())
        assertTrue(sent.isEmpty())
    }
}
