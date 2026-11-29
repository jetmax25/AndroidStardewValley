package com.pickledgames.stardewvalleyguide.ui.design.catalog

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.pickledgames.stardewvalleyguide.ui.design.FontStyle
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme

/**
 * Debug-only catalog of the design system (ASV-003): every token (ASV-003) and every
 * component (ASV-009). Declared in `src/debug/AndroidManifest.xml`, so a release build does not contain it.
 */
class DesignSystemCatalogActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val systemDark = isSystemInDarkTheme()
            var dark by rememberSaveable { mutableStateOf(systemDark) }
            var fontStyle by rememberSaveable { mutableStateOf(FontStyle.Pixel) }
            StardewTheme(darkTheme = dark, fontStyle = fontStyle) {
                DesignSystemCatalog(
                    dark = dark,
                    fontStyle = fontStyle,
                    onToggleDark = { dark = !dark },
                    onToggleFontStyle = {
                        fontStyle = if (fontStyle == FontStyle.Pixel) FontStyle.System else FontStyle.Pixel
                    },
                )
            }
        }
    }
}
