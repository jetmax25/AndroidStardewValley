package com.pickledgames.stardewvalleyguide.ui.shell

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import com.pickledgames.stardewvalleyguide.settings.AppSettings
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme

/**
 * The shell's [StardewTheme] in the saved font choice (ASV-515). The first frame draws [AppSettings.currentFontStyle], so
 * a saved System choice never flashes the pixel face (iOS `AppLaunchCoordinator.applySavedTheme` at launch); then it
 * follows [AppSettings.fontStyle], so a choice made on More reaches every bar and row at once, without recreating the
 * activity (iOS `FontStyleSetting.select` → `StardewTheme.setFontStyle`).
 */
@Composable
fun ShellTheme(settings: AppSettings, content: @Composable () -> Unit) {
    val initial = remember(settings) { settings.currentFontStyle() }
    val fontStyle by remember(settings) { settings.fontStyle }.collectAsState(initial = initial)
    StardewTheme(fontStyle = fontStyle, content = content)
}
