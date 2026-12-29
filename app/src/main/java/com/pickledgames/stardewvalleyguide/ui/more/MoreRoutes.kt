package com.pickledgames.stardewvalleyguide.ui.more

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.pickledgames.stardewvalleyguide.ads.UmpPrivacyOptions
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.feedback.FeedbackDiagnostics
import com.pickledgames.stardewvalleyguide.feedback.FeedbackHost
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.more.AboutAttribution
import com.pickledgames.stardewvalleyguide.more.FontStyleSetting
import com.pickledgames.stardewvalleyguide.more.MoreModel
import com.pickledgames.stardewvalleyguide.more.PrivacyOptionsPresenting
import com.pickledgames.stardewvalleyguide.more.SoundEffectsSetting
import com.pickledgames.stardewvalleyguide.more.UsageTrackingSetting
import com.pickledgames.stardewvalleyguide.more.packAttributions
import com.pickledgames.stardewvalleyguide.settings.AppSettings
import com.pickledgames.stardewvalleyguide.ui.explore.ExploreDependenciesProvider
import com.pickledgames.stardewvalleyguide.ui.reminders.ProSettingsRoute
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab

/*
 * More's route (ASV-500; iOS the Explore hub's "More" row, `makeMoreScreen`, `AppShellCoordinator.swift:1200-1215`).
 * Registered on every tab's graph by `exploreDestinations`; ASV-518 draws the More screen there. ASV-519 adds the
 * privacy options hook, which [UmpPrivacyOptions] fills (ASV-605; iOS `AppLaunchCoordinator.swift:238`, `UMPPrivacyOptions()`).
 */

/** More's route, built with the tab it is pushed on. */
object MoreRoutes {
    /** The More screen, on [tab]. */
    fun more(tab: ShellTab): String = "${tab.route}/more"

    /** The Pro settings screen, on [tab] (ASV-623). */
    fun proSettings(tab: ShellTab): String = "${tab.route}/proSettings"
}

/**
 * `more` on [tab]: the More screen, as iOS's `makeMoreScreen` builds it, pushed with no Done button: the device's sound
 * and font settings ([AppSettings], the file the shell's theme follows, so a font picked here redraws the shell at
 * once), the installed packs' attributions, the shell's feedback form (a host with none opens nothing), the wiki and licence opened outside the
 * app, the Pro settings row (which pushes `proSettings` on the same tab, registered here too), the "Feature
 * tracking" switch (ASV-712), and [privacyOptions]' presenter, UMP's, whose row is listed only where UMP requires it (iOS `MoreFeature.swift:46-47, 94`).
 *
 * The bar draws at once; the list waits for the attributions. A tab switch disposes this composition (the shell's
 * `saveState`/`restoreState`), so the attributions and the model are read and built again on every return; the
 * presenter's `isRequired` is read only on the entry's first composition and saved with the entry, so it is read once
 * per screen, as iOS's `viewDidLoad` snapshot (`MoreViewController.swift:124-127, 181`).
 */
fun NavGraphBuilder.moreDestinations(
    tab: ShellTab,
    deps: ExploreDependenciesProvider,
    privacyOptions: (Context) -> PrivacyOptionsPresenting? = UmpPrivacyOptions::create,
) {
    composable(MoreRoutes.more(tab)) {
        val dependencies = deps(tab)
        val context = LocalContext.current
        val feedback = dependencies.feedback
        val attributions by produceState<List<AboutAttribution>?>(null, dependencies.guideData) {
            value = packAttributions(dependencies.guideData)
        }
        val presenter = remember(context) { privacyOptions(context) }
        val privacyRequired = rememberSaveable { presenter?.isRequired == true }
        val privacy = remember(presenter, privacyRequired) { presenter?.let { SnapshotPrivacyOptions(it, privacyRequired) } }
        val openProSettings by rememberUpdatedState { dependencies.push(MoreRoutes.proSettings(tab)) }
        val model = rememberMoreModel(context, dependencies.guideData, attributions, feedback, privacy) { openProSettings() }
        MoreScreen(model)
    }
    composable(MoreRoutes.proSettings(tab)) {
        val dependencies = deps(tab)
        ProSettingsRoute(dependencies.farmStore, onShowPaywall = dependencies.openPro)
    }
}

/** [presenter] with its `isRequired` fixed at the entry's first read. */
private class SnapshotPrivacyOptions(
    presenter: PrivacyOptionsPresenting,
    override val isRequired: Boolean,
) : PrivacyOptionsPresenting by presenter

/**
 * The screen's model, null until [attributions] are read, then built once per composition of the entry (again after a
 * tab switch's return): it reads its settings as flows, so the switch and the font mark follow [AppSettings] live
 * without a rebuild, and it reads no farm.
 */
@Composable
private fun rememberMoreModel(
    context: Context,
    guideData: GuideData,
    attributions: List<AboutAttribution>?,
    feedback: FeedbackComposer?,
    privacyOptions: PrivacyOptionsPresenting?,
    openProSettings: () -> Unit,
): MoreModel? = remember(context, guideData, attributions, feedback, privacyOptions) {
    if (attributions == null) return@remember null
    val usageLog = (context.applicationContext as? FeedbackHost)?.usageLog
    val settings = AppSettings.create(context)
    MoreModel(
        soundEffects = SoundEffectsSetting(settings.isMuted, settings::setMuted),
        fontStyle = FontStyleSetting(settings.fontStyle, settings::setFontStyle),
        proSettings = openProSettings,
        attributions = attributions,
        diagnostics = FeedbackDiagnostics::current,
        openUrl = { url -> openOutside(context, url) },
        sendFeedback = { kind -> feedback?.present(kind) },
        privacyOptions = privacyOptions,
        usageTracking = UsageTrackingSetting(settings.isTrackingUsage) { on ->
            settings.setTrackingUsage(on)
            if (!on) usageLog?.clear()
        },
    )
}

/**
 * Leaves the app for [url] (iOS `UIApplication.shared.open`): `ACTION_VIEW` through [context]. With no app for it (no
 * browser) nothing happens, as iOS's `open` fails silently.
 */
private fun openOutside(context: Context, url: String) {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
    if (context !is Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        // No browser: nothing to open.
    }
}
