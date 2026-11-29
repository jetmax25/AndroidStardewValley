package com.pickledgames.stardewvalleyguide.ui.design

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Density

private val LocalStardewColors = staticCompositionLocalOf { StardewColors.light }
private val LocalStardewTypography = staticCompositionLocalOf { StardewTypography(FontStyle.Pixel, "en") }
private val LocalStardewDarkTheme = staticCompositionLocalOf { false }

/**
 * The Stardew look for every Compose screen: the colour roles for the appearance, the fonts for
 * the font-style choice, and a Material 3 base mapped from both so a Material widget that has to be
 * used does not draw Material's own colours. Read tokens through the [StardewTheme] object.
 *
 * [language] is the UI language, for the pixel face's CJK fallback; it defaults to the
 * configuration's first locale.
 *
 * iOS source: `Packages/CoreUI/Sources/CoreUI/Foundation/StardewTheme.swift` (`StardewTheme.install`)
 * and `StardewTheme+SwiftUI.swift` (`StardewPalette`, `StardewFont`).
 */
@Composable
fun StardewTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    fontStyle: FontStyle = FontStyle.Pixel,
    language: String = LocalConfiguration.current.locales[0].toLanguageTag(),
    content: @Composable () -> Unit,
) {
    val colors = if (darkTheme) StardewColors.dark else StardewColors.light
    val typography = remember(fontStyle, language) { StardewTypography(fontStyle, language) }
    val materialColors = remember(colors, darkTheme) { materialColorScheme(colors, darkTheme) }
    val materialTypography = remember(typography) { materialTypography(typography) }
    CompositionLocalProvider(
        LocalStardewColors provides colors,
        LocalStardewTypography provides typography,
        LocalStardewDarkTheme provides darkTheme,
    ) {
        MaterialTheme(colorScheme = materialColors, typography = materialTypography, content = content)
    }
}

/** The tokens of the [StardewTheme] in scope. */
object StardewTheme {
    /** The colour roles for the current appearance. */
    val colors: StardewColors
        @Composable @ReadOnlyComposable get() = LocalStardewColors.current

    /** The fonts for the current font style and language. */
    val typography: StardewTypography
        @Composable @ReadOnlyComposable get() = LocalStardewTypography.current

    /** Whether the theme draws the dark appearance (the backdrop's blur follows it). */
    val isDark: Boolean
        @Composable @ReadOnlyComposable get() = LocalStardewDarkTheme.current

    /** [role] in [StardewColors.textPrimary] with its hard shadow, at the current font scale. */
    @Composable
    fun textStyle(role: StardewTextRole, maximumSize: Float? = null): TextStyle {
        val colors = colors
        return typography.textStyle(
            role = role,
            density = LocalDensity.current,
            color = colors.textPrimary,
            shadowColor = colors.textShadow,
            maximumSize = maximumSize,
        )
    }

    /** [style] in [StardewColors.textPrimary], at the current font scale. */
    @Composable
    fun textStyle(style: StardewTextStyle, maximumSize: Float? = null): TextStyle =
        typography.textStyle(
            style = style,
            fontScale = LocalDensity.current.fontScale,
            color = colors.textPrimary,
            maximumSize = maximumSize,
        )
}

/** Material's roles filled from the Stardew roles, so no Material default colour shows. */
private fun materialColorScheme(colors: StardewColors, darkTheme: Boolean): ColorScheme {
    val base = if (darkTheme) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = colors.fillButton,
        onPrimary = colors.textOnFill,
        primaryContainer = colors.surfaceCard,
        onPrimaryContainer = colors.textPrimary,
        secondary = colors.wood,
        onSecondary = colors.textOnFill,
        tertiary = colors.fillPromo,
        onTertiary = colors.textOnFill,
        background = colors.surfaceScreen,
        onBackground = colors.textPrimary,
        surface = colors.surfaceScreen,
        onSurface = colors.textPrimary,
        surfaceVariant = colors.surfaceRow,
        onSurfaceVariant = colors.textSecondary,
        surfaceContainer = colors.surfaceCard,
        error = colors.messageError,
        onError = colors.textPrimary,
        outline = colors.separator,
        outlineVariant = colors.separator,
    )
}

/** Material's type scale in the current faces, at the default font scale (sp scale on their own). */
private fun materialTypography(typography: StardewTypography): Typography {
    val unscaled = Density(density = 1f, fontScale = 1f)
    fun role(role: StardewTextRole) = typography.textStyle(role, unscaled).copy(shadow = null)
    fun style(style: StardewTextStyle) = typography.textStyle(style, fontScale = 1f)
    return Typography(
        displayLarge = role(StardewTextRole.ScreenTitle),
        displayMedium = role(StardewTextRole.SectionHeader),
        displaySmall = style(StardewTextStyle.Title1),
        headlineLarge = role(StardewTextRole.SectionHeader),
        headlineMedium = style(StardewTextStyle.Title1),
        headlineSmall = role(StardewTextRole.RowTitle),
        titleLarge = role(StardewTextRole.RowTitle),
        titleMedium = role(StardewTextRole.RowTitleCompact),
        titleSmall = role(StardewTextRole.Tile),
        bodyLarge = role(StardewTextRole.Body),
        bodyMedium = style(StardewTextStyle.Callout),
        bodySmall = style(StardewTextStyle.Footnote),
        labelLarge = style(StardewTextStyle.Subheadline),
        labelMedium = style(StardewTextStyle.Caption1),
        labelSmall = style(StardewTextStyle.Caption2),
    )
}
