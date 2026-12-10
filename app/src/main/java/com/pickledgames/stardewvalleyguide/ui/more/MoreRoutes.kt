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
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.feedback.FeedbackDiagnostics
import com.pickledgames.stardewvalleyguide.feedback.rememberFeedbackComposer
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.more.AboutAttribution
import com.pickledgames.stardewvalleyguide.more.FontStyleSetting
import com.pickledgames.stardewvalleyguide.more.MoreModel
import com.pickledgames.stardewvalleyguide.more.SoundEffectsSetting
import com.pickledgames.stardewvalleyguide.more.packAttributions
import com.pickledgames.stardewvalleyguide.settings.AppSettings
import com.pickledgames.stardewvalleyguide.ui.explore.ExploreDependenciesProvider
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab

/*
 * More's route (ASV-500; iOS the Explore hub's "More" row, `makeMoreScreen`, `AppShellCoordinator.swift:1200-1215`).
 * Registered on every tab's graph by `exploreDestinations`; ASV-518 draws the More screen there. ASV-519 adds the
 * privacy options.
 */

/** More's route, built with the tab it is pushed on. */
object MoreRoutes {
    /** The More screen, on [tab]. */
    fun more(tab: ShellTab): String = "${tab.route}/more"
}

/**
 * `more` on [tab]: the More screen, as iOS's `makeMoreScreen` builds it, pushed with no Done button: the device's sound
 * and font settings ([AppSettings], the file the shell's theme follows, so a font picked here redraws the shell at
 * once), the installed packs' attributions read once on entry, the shell's feedback composer (this screen's own over
 * its context when the host has none, so the Contact rows still mail or show "Email Not Available"), the wiki and
 * licence opened outside the app, no Pro settings until S8 and no privacy options until ASV-519.
 */
fun NavGraphBuilder.moreDestinations(tab: ShellTab, deps: ExploreDependenciesProvider) {
    composable(MoreRoutes.more(tab)) {
        val dependencies = deps(tab)
        val context = LocalContext.current
        val ownComposer = rememberFeedbackComposer()
        val feedback = dependencies.feedback ?: ownComposer
        val attributions by produceState<List<AboutAttribution>?>(null, dependencies.guideData) {
            value = packAttributions(dependencies.guideData)
        }
        attributions?.let { shown ->
            MoreScreen(rememberMoreModel(context, dependencies.guideData, shown, feedback), feedback)
        }
    }
}

/**
 * The screen's model, built once per entry (ticket Decisions): it reads its settings as flows, so the switch and the
 * font mark follow [AppSettings] live without a rebuild, and it reads no farm.
 */
@Composable
private fun rememberMoreModel(
    context: Context,
    guideData: GuideData,
    attributions: List<AboutAttribution>,
    feedback: FeedbackComposer,
): MoreModel = remember(context, guideData, attributions, feedback) {
    val settings = AppSettings.create(context)
    MoreModel(
        soundEffects = SoundEffectsSetting(settings.isMuted, settings::setMuted),
        fontStyle = FontStyleSetting(settings.fontStyle, settings::setFontStyle),
        // S8 supplies the Pro settings screen; until then the Pro section is absent.
        proSettings = null,
        attributions = attributions,
        diagnostics = FeedbackDiagnostics::current,
        openUrl = { url -> openOutside(context, url) },
        sendFeedback = { kind -> feedback.present(kind) },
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
