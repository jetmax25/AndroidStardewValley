package com.pickledgames.stardewvalleyguide.more

import android.app.Activity
import com.pickledgames.stardewvalleyguide.feedback.FeedbackDiagnostics
import com.pickledgames.stardewvalleyguide.feedback.FeedbackKind
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.l10n.trc
import com.pickledgames.stardewvalleyguide.ui.design.FontStyle
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowAccessory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf

/*
 * The More screen's sections, rows and actions, with no drawing (ASV-516). iOS source (`034ccf35`):
 * `Packages/MoreFeature/Sources/MoreFeature/MoreFeature.swift:4-104` and `MoreViewController.swift` (its table data
 * source and `didSelectRowAt`, less the drawing); `Packages/AppShell/Sources/AppShell/AppShellContentPacks.swift:42-45`
 * (`packAttributions`). ASV-518 draws it; ASV-519 adds the Privacy section (`MoreViewController.swift:16-32`); S8
 * supplies the Pro settings hook and UMP's [PrivacyOptionsPresenting].
 */

/**
 * The saved sound choice, stored by the host as "muted". The More screen shows the opposite: "Sound effects" is on
 * when [isMuted] reads false. A flow, not iOS's closure, so the switch follows a change made elsewhere (iOS re-reads
 * it in `viewWillAppear`, `MoreViewController.swift:170-175`). iOS: `SoundEffectsSetting`.
 */
class SoundEffectsSetting(
    val isMuted: Flow<Boolean>,
    val setMuted: (Boolean) -> Unit,
)

/**
 * The saved font choice. [select] is the host's: it saves the choice and applies it, so the choice takes effect at
 * once and the model holds no storage key. iOS: `FontStyleSetting`.
 */
class FontStyleSetting(
    val current: Flow<FontStyle>,
    val select: (FontStyle) -> Unit,
)

/** The saved "Feature tracking" choice (ASV-712). [setOn] is the host's: off also erases the session's log. */
class UsageTrackingSetting(
    val isOn: Flow<Boolean>,
    val setOn: (Boolean) -> Unit,
)

/** One attribution line About lists, such as a content pack's ([title] its name, [text] whom its facts come from). */
data class AboutAttribution(val title: String, val text: String)

/**
 * About's attribution rows: one per installed pack, [AboutAttribution.title] its name and [AboutAttribution.text] its
 * attribution. Fixture packs appear only when [guideData] was built with them (iOS gate D2). iOS:
 * `AppShellCoordinator.packAttributions` (`AppShellContentPacks.swift:42-45`).
 */
suspend fun packAttributions(guideData: GuideData): List<AboutAttribution> =
    guideData.installedPacks().map { AboutAttribution(title = it.name, text = it.attribution) }

/**
 * The host's ad-consent privacy options (UMP in the app, S8). The model never touches the consent SDK; the host
 * supplies a conforming value. iOS: `PrivacyOptionsPresenting` (`MoreViewController.swift:16-24`).
 */
interface PrivacyOptionsPresenting {
    /** True when the consent SDK reports the privacy-options entry point must be shown (EEA/UK). */
    val isRequired: Boolean

    /**
     * Presents the privacy-options form over [activity] (UMP's `showPrivacyOptionsForm(activity, listener)`, as iOS's
     * takes the presenting view controller). [completion] receives any error, null on success.
     */
    fun present(activity: Activity, completion: (Throwable?) -> Unit)
}

/** The More screen's sections, in iOS's order (`MoreViewController.Section`, less `debug`). */
enum class MoreSection { CONTACT, PRIVACY, PRO, SOUND, TEXT, ABOUT }

/** What selecting a row does (iOS `didSelectRowAt`, `MoreViewController.swift:309-333`). */
sealed interface MoreAction {
    /** Opens the feedback form for [kind]. */
    data class SendFeedback(val kind: FeedbackKind) : MoreAction

    /** Opens the host's Pro settings screen. */
    data object ProSettings : MoreAction

    /** Hands [style] to the host's font setting. */
    data class SelectFont(val style: FontStyle) : MoreAction

    /** Leaves the app for [url]. */
    data class OpenUrl(val url: String) : MoreAction

    /** Presents the privacy-options form; it needs the screen's `Activity`, so the screen calls [MoreModel.presentPrivacyOptions]. */
    data object PrivacyOptions : MoreAction

    /** Opens nothing: the version, an attribution, and the Sound and Feature tracking rows, whose switches act. */
    data object None : MoreAction
}

/**
 * One row. [subtitle] is the second line; [accessory] names the action as iOS's `StardewRowContent.Accessory`;
 * [isMarked] is the font in use; [testTag] is iOS's accessibility identifier.
 */
data class MoreRow(
    val title: String,
    val subtitle: String? = null,
    val accessory: StardewRowAccessory,
    val isMarked: Boolean = false,
    val testTag: String,
    val action: MoreAction,
)

/**
 * What the screen shows: its sections, each with its rows, the saved mute ([isMuted] null with no Sound setting), and
 * whether the privacy form failed to open ([privacyError]: the "Privacy Options Unavailable" alert is up).
 */
data class MoreState(
    val sections: List<Pair<MoreSection, List<MoreRow>>>,
    val isMuted: Boolean?,
    val privacyError: Boolean = false,
    /** Null with no [UsageTrackingSetting]. */
    val isTrackingUsage: Boolean? = null,
)

/**
 * The More screen's logic. Each null hook hides its section, as iOS (`MoreViewController.swift:177-188`): no
 * [proSettings], no Pro; no [soundEffects], no Sound; no [fontStyle], no Text. Contact and About are always listed.
 * Privacy follows Contact with the "Feature tracking" switch ([usageTracking]) and, only when [privacyOptions] says the
 * entry point is required, the ad privacy options, read **once**, when the model is built (iOS snapshots it in `viewDidLoad`, `MoreViewController.swift:124-127, 181`), so the list stays the same if the
 * consent status changes while the screen is up; no [privacyOptions] (iOS `NoPrivacyOptions`), no Privacy.
 * [attributions] are About's rows after the licence (the host reads them once, when it builds the screen).
 */
class MoreModel(
    private val soundEffects: SoundEffectsSetting?,
    private val fontStyle: FontStyleSetting?,
    private val proSettings: (() -> Unit)?,
    private val attributions: List<AboutAttribution>,
    private val diagnostics: () -> FeedbackDiagnostics,
    private val openUrl: (String) -> Unit,
    private val sendFeedback: (FeedbackKind) -> Unit,
    private val privacyOptions: PrivacyOptionsPresenting? = null,
    private val usageTracking: UsageTrackingSetting? = null,
) {
    /** iOS's `viewDidLoad` snapshot: read here, once. */
    private val showsPrivacyOptions: Boolean = privacyOptions?.isRequired == true

    private val privacyError = MutableStateFlow(false)

    /** The sections and rows, again whenever the saved mute or font changes or the privacy alert opens or closes. */
    val state: Flow<MoreState> = combine(
        soundEffects?.isMuted?.distinctUntilChanged() ?: flowOf(null),
        fontStyle?.current?.distinctUntilChanged() ?: flowOf(null),
        privacyError,
        usageTracking?.isOn?.distinctUntilChanged() ?: flowOf(null),
    ) { muted, font, error, tracking -> MoreState(sections(font), muted, error, tracking) }

    private fun sections(font: FontStyle?): List<Pair<MoreSection, List<MoreRow>>> = buildList {
        add(MoreSection.CONTACT to contactRows())
        val privacy = listOfNotNull(privacyRow().takeIf { showsPrivacyOptions }, trackingRow().takeIf { usageTracking != null })
        if (privacy.isNotEmpty()) add(MoreSection.PRIVACY to privacy)
        if (proSettings != null) add(MoreSection.PRO to listOf(proRow()))
        if (soundEffects != null) add(MoreSection.SOUND to listOf(soundRow()))
        if (fontStyle != null) add(MoreSection.TEXT to FontStyle.entries.map { fontRow(it, isMarked = it == font) })
        add(MoreSection.ABOUT to aboutRows())
    }

    private fun contactRows(): List<MoreRow> = listOf(
        MoreRow(
            title = MoreStrings.SEND_FEEDBACK,
            accessory = StardewRowAccessory.Opens,
            testTag = MoreTags.SEND_FEEDBACK,
            action = MoreAction.SendFeedback(FeedbackKind.PROBLEM),
        ),
        MoreRow(
            title = MoreStrings.REPORT_INFO,
            accessory = StardewRowAccessory.Opens,
            testTag = MoreTags.REPORT_INFO,
            action = MoreAction.SendFeedback(FeedbackKind.INCORRECT_INFO),
        ),
    )

    private fun privacyRow() = MoreRow(
        title = MoreStrings.PRIVACY_OPTIONS,
        accessory = StardewRowAccessory.Opens,
        testTag = MoreTags.PRIVACY_OPTIONS,
        action = MoreAction.PrivacyOptions,
    )

    /** Drawn as the Sound row: the switch is [MoreTags.FEATURE_TRACKING], the row [MoreTags.FEATURE_TRACKING_ROW]. */
    private fun trackingRow() = MoreRow(
        title = MoreStrings.FEATURE_TRACKING,
        accessory = StardewRowAccessory.InPlace,
        testTag = MoreTags.FEATURE_TRACKING_ROW,
        action = MoreAction.None,
    )

    private fun proRow() = MoreRow(
        title = MoreStrings.PRO_SETTINGS,
        accessory = StardewRowAccessory.Opens,
        testTag = MoreTags.PRO_SETTINGS,
        action = MoreAction.ProSettings,
    )

    /** iOS draws a toggle row; the switch is [MoreTags.SOUND_EFFECTS], the row [MoreTags.SOUND_EFFECTS_ROW]. */
    private fun soundRow() = MoreRow(
        title = MoreStrings.SOUND_EFFECTS,
        accessory = StardewRowAccessory.InPlace,
        testTag = MoreTags.SOUND_EFFECTS_ROW,
        action = MoreAction.None,
    )

    private fun fontRow(style: FontStyle, isMarked: Boolean) = MoreRow(
        title = MoreStrings.fontTitle(style),
        accessory = StardewRowAccessory.InPlace,
        isMarked = isMarked,
        testTag = MoreTags.font(style),
        action = MoreAction.SelectFont(style),
    )

    private fun aboutRows(): List<MoreRow> = listOf(
        MoreRow(
            title = MoreStrings.VERSION,
            subtitle = diagnostics().appVersion,
            accessory = StardewRowAccessory.None,
            testTag = MoreTags.ABOUT_VERSION,
            action = MoreAction.None,
        ),
        // Android only: Google Play requires the policy inside the app, for every player, so it is not in the Privacy
        // section, which is listed only where consent is required. iOS has no such row.
        MoreRow(
            title = MoreStrings.PRIVACY_POLICY,
            accessory = StardewRowAccessory.LeavesApp,
            testTag = MoreTags.ABOUT_PRIVACY_POLICY,
            action = MoreAction.OpenUrl(PRIVACY_POLICY_URL),
        ),
        MoreRow(
            title = MoreStrings.WIKI_ROW,
            subtitle = MoreStrings.WIKI_HOST,
            accessory = StardewRowAccessory.LeavesApp,
            testTag = MoreTags.ABOUT_WIKI,
            action = MoreAction.OpenUrl(WIKI_URL),
        ),
        MoreRow(
            title = MoreStrings.LICENCE_ROW,
            accessory = StardewRowAccessory.LeavesApp,
            testTag = MoreTags.ABOUT_LICENSE,
            action = MoreAction.OpenUrl(LICENCE_URL),
        ),
    ) + attributions.mapIndexed { index, attribution ->
        MoreRow(
            title = attribution.title,
            subtitle = attribution.text,
            accessory = StardewRowAccessory.None,
            testTag = MoreTags.aboutPack(index),
            action = MoreAction.None,
        )
    }

    /** The section's title (iOS `titleForHeaderInSection`). */
    fun header(section: MoreSection): String = when (section) {
        MoreSection.CONTACT -> MoreStrings.HEADER_CONTACT
        MoreSection.PRIVACY -> MoreStrings.HEADER_PRIVACY
        MoreSection.PRO -> MoreStrings.HEADER_PRO
        MoreSection.SOUND -> MoreStrings.HEADER_SOUND
        MoreSection.TEXT -> MoreStrings.HEADER_TEXT
        MoreSection.ABOUT -> MoreStrings.HEADER_ABOUT
    }

    /** The text under the section (iOS `titleForFooterInSection`). */
    fun footer(section: MoreSection): String = when (section) {
        MoreSection.CONTACT -> MoreStrings.FOOTER_CONTACT
        MoreSection.PRIVACY -> listOfNotNull(
            MoreStrings.FOOTER_PRIVACY.takeIf { showsPrivacyOptions },
            MoreStrings.FOOTER_TRACKING.takeIf { usageTracking != null },
        ).joinToString("\n\n")
        MoreSection.PRO -> MoreStrings.FOOTER_PRO
        MoreSection.SOUND -> MoreStrings.FOOTER_SOUND
        MoreSection.TEXT -> MoreStrings.FOOTER_TEXT
        MoreSection.ABOUT -> WIKI_CREDIT
    }

    /**
     * What a tap on [row] does (iOS `didSelectRowAt`): the version, an attribution and the Sound row open nothing; the
     * Privacy row needs the screen's `Activity`, so the screen calls [presentPrivacyOptions] for it instead.
     */
    fun select(row: MoreRow) {
        when (val action = row.action) {
            is MoreAction.SendFeedback -> sendFeedback(action.kind)
            MoreAction.ProSettings -> proSettings?.invoke()
            is MoreAction.SelectFont -> fontStyle?.select?.invoke(action.style)
            is MoreAction.OpenUrl -> openUrl(action.url)
            MoreAction.PrivacyOptions, MoreAction.None -> Unit
        }
    }

    /** The Sound switch flipped to [isOn]: writes the inverse, muted when off (iOS `configureSound`'s `onChange`). */
    fun setSoundEffects(isOn: Boolean) {
        soundEffects?.setMuted?.invoke(!isOn)
    }

    /** The "Feature tracking" switch flipped to [isOn]. */
    fun setTrackingUsage(isOn: Boolean) {
        usageTracking?.setOn?.invoke(isOn)
    }

    /**
     * The Privacy row's tap: presents the form over [activity]. An error raises [MoreState.privacyError] (the
     * "Privacy Options Unavailable" alert); success raises nothing (iOS `presentPrivacyOptions`,
     * `MoreViewController.swift:422-434`).
     */
    fun presentPrivacyOptions(activity: Activity) {
        privacyOptions?.present(activity) { error -> if (error != null) privacyError.value = true }
    }

    /** The alert's "OK": closes it. */
    fun dismissPrivacyError() {
        privacyError.value = false
    }

    companion object {
        /** The wiki the game facts come from. iOS: `WikiAttribution.wikiURL`. */
        const val WIKI_URL: String = "https://stardewvalleywiki.com"

        /** The wiki's licence. iOS: `WikiAttribution.licenseURL`. */
        const val LICENCE_URL: String = "https://creativecommons.org/licenses/by-nc-sa/3.0/"

        /**
         * The published privacy policy: the page behind the address on the app's Google Play listing
         * (`Privacy.md`), in its web form, as a browser may download the `.md` file instead of showing it.
         */
        const val PRIVACY_POLICY_URL: String = "https://pickledgames.github.io/Privacy.html"

        /** About's footer (P1-3 data sourcing rule). iOS: `WikiAttribution.credit`. */
        val WIKI_CREDIT: String get() =
            tr("Game facts in this app come from the Stardew Valley Wiki (stardewvalleywiki.com), used under the Creative Commons Attribution-NonCommercial-ShareAlike 3.0 licence.")
    }
}

/**
 * The More screen's words. Each one is read through the
 * catalog (ASV-665).
 */
object MoreStrings {
    /** The screen's bar title. */
    val TITLE: String get() = tr("More")
    val HEADER_CONTACT: String get() = tr("Contact the Developer")
    val HEADER_PRIVACY: String get() = tr("Privacy")
    val HEADER_PRO: String get() = tr("Pro")
    val HEADER_SOUND: String get() = tr("Sound")
    val HEADER_TEXT: String get() = tr("Text")
    val HEADER_ABOUT: String get() = trc("MoreFeature", "About")
    val FOOTER_CONTACT: String get() =
        tr("Feedback is sent from the app, with your farm data. The form lists everything it sends.")
    val FOOTER_TRACKING: String get() =
        tr("Feature tracking notes which features you use, never what you type. It leaves your device only with feedback you send.")
    val FOOTER_PRIVACY: String get() = tr("Review or change how your data is used for ads.")
    val FOOTER_PRO: String get() = tr("Reminders about your farm's next day.")
    val FOOTER_SOUND: String get() = tr("Plays a sound when you check off or un-check an item.")
    val FOOTER_TEXT: String get() = tr("Text size follows your device's setting.")
    val SEND_FEEDBACK: String get() = tr("Send Feedback")
    val REPORT_INFO: String get() = tr("Report Missing/Incorrect Info")
    val PRO_SETTINGS: String get() = tr("Pro settings")
    val FEATURE_TRACKING: String get() = tr("Feature tracking")
    val PRIVACY_OPTIONS: String get() = tr("Privacy Options")

    /** The alert when the privacy form fails to open (`MoreViewController.swift:426-431`). */
    val PRIVACY_UNAVAILABLE_TITLE: String get() = tr("Privacy Options Unavailable")
    val PRIVACY_UNAVAILABLE_MESSAGE: String get() = tr("We couldn't open your privacy options. Please check your connection and try again.")
    val OK: String get() = tr("OK")
    val SOUND_EFFECTS: String get() = tr("Sound effects")
    val PIXEL_FONT: String get() = tr("Pixel font")
    val SYSTEM_FONT: String get() = tr("System font")
    val VERSION: String get() = tr("Version")
    val PRIVACY_POLICY: String get() = tr("Privacy Policy")
    val WIKI_ROW: String get() = tr("Game data: Stardew Valley Wiki")
    const val WIKI_HOST: String = "stardewvalleywiki.com"
    val LICENCE_ROW: String get() = tr("Licence: CC BY-NC-SA 3.0")

    /** What the More screen calls [style]. iOS: `FontStyle.title`. */
    fun fontTitle(style: FontStyle): String = when (style) {
        FontStyle.Pixel -> PIXEL_FONT
        FontStyle.System -> SYSTEM_FONT
    }
}

/** iOS's accessibility identifiers, used as test tags. */
object MoreTags {
    const val ROOT: String = "more_root"
    const val SEND_FEEDBACK: String = "more_send_feedback"
    const val REPORT_INFO: String = "more_report_info"
    const val PRO_SETTINGS: String = "more_pro_settings"
    const val PRIVACY_OPTIONS: String = "more_privacy_options"

    /** The "Feature tracking" switch, the row's one stop. */
    const val FEATURE_TRACKING: String = "more_feature_tracking"
    const val FEATURE_TRACKING_ROW: String = "more_feature_tracking_row"

    /** The Sound switch, the row's one stop. */
    const val SOUND_EFFECTS: String = "more_sound_effects"
    const val SOUND_EFFECTS_ROW: String = "more_sound_effects_row"
    const val ABOUT_VERSION: String = "more_about_version"
    const val ABOUT_PRIVACY_POLICY: String = "more_about_privacy_policy"
    const val ABOUT_WIKI: String = "more_about_wiki"
    const val ABOUT_LICENSE: String = "more_about_license"

    /** `more_font_<pixel|system>`: iOS's `FontStyle` raw value, which [FontStyle.key] is. */
    fun font(style: FontStyle): String = "more_font_${style.key}"

    /** `more_about_pack_<index>`. */
    fun aboutPack(index: Int): String = "more_about_pack_$index"
}
