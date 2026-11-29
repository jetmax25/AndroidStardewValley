package com.pickledgames.stardewvalleyguide.ui.design

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Density

private val LocalStardewColors = staticCompositionLocalOf { StardewColors.light }
private val LocalStardewTypography = staticCompositionLocalOf { StardewTypography(FontStyle.Pixel, "en") }
private val LocalStardewDarkTheme = staticCompositionLocalOf { false }

/**
 * The Stardew look for every Compose screen: the colour roles for the appearance, the fonts for
 * the font-style choice, and a Material 3 base in which every colour role is a Stardew role and every
 * type slot a Stardew face ([stardewMaterialColorScheme]), so a stock Material widget draws no
 * Material baseline colour. Read tokens through the [StardewTheme] object.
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
    val materialColors = remember(colors) { stardewMaterialColorScheme(colors) }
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
            density = LocalDensity.current,
            color = colors.textPrimary,
            maximumSize = maximumSize,
        )
}

/**
 * Every Material 3 colour role, each set from a Stardew role, so a stock Material widget draws no
 * Material baseline colour (D3: not Material-default). One table for both appearances, as the
 * Stardew palette is one. Built with the full constructor, not `copy` over a baseline, so a role
 * Material adds later fails to compile here instead of slipping through with its default. The
 * table is in `docs/design-system/ANDROID.md` ("Material 3 base"); `StardewMaterialSchemeTest`
 * checks that no role keeps a baseline value.
 */
internal fun stardewMaterialColorScheme(colors: StardewColors): ColorScheme = ColorScheme(
    primary = colors.fillButton,
    onPrimary = colors.textOnFill,
    primaryContainer = colors.surfaceCard,
    onPrimaryContainer = colors.textPrimary,
    inversePrimary = colors.tabSelectedTitle,
    secondary = colors.wood,
    onSecondary = colors.textOnFill,
    secondaryContainer = colors.progressTrack,
    onSecondaryContainer = colors.textPrimary,
    tertiary = colors.fillPromo,
    onTertiary = colors.textOnFill,
    tertiaryContainer = colors.assistant,
    onTertiaryContainer = colors.textOnFill,
    background = colors.surfaceScreen,
    onBackground = colors.textPrimary,
    surface = colors.surfaceScreen,
    onSurface = colors.textPrimary,
    surfaceVariant = colors.surfaceRow,
    onSurfaceVariant = colors.textSecondary,
    // Transparent: tonal elevation adds no tint. Stardew surfaces are flat.
    surfaceTint = Color.Transparent,
    inverseSurface = colors.tabTitle,
    inverseOnSurface = colors.surfaceScreen,
    error = colors.messageError,
    onError = colors.textPrimary,
    errorContainer = colors.messageError,
    onErrorContainer = colors.textPrimary,
    outline = colors.separator,
    outlineVariant = colors.separator,
    scrim = colors.surfaceRow,
    surfaceBright = colors.surfaceOnArt,
    surfaceDim = colors.surfaceScreen,
    // Card, a bottom sheet (chrome.sheet) and most containers: surfaceCard. The search bar
    // (surfaceContainerHigh) takes fillButton, as iOS search fields do.
    surfaceContainer = colors.surfaceCard,
    surfaceContainerHigh = colors.fillButton,
    surfaceContainerHighest = colors.surfaceCard,
    surfaceContainerLow = colors.surfaceCard,
    surfaceContainerLowest = colors.surfaceRow,
    primaryFixed = colors.fillButton,
    primaryFixedDim = colors.fillButton,
    onPrimaryFixed = colors.textOnFill,
    onPrimaryFixedVariant = colors.textOnFill,
    secondaryFixed = colors.wood,
    secondaryFixedDim = colors.wood,
    onSecondaryFixed = colors.textOnFill,
    onSecondaryFixedVariant = colors.textOnFill,
    tertiaryFixed = colors.fillPromo,
    tertiaryFixedDim = colors.fillPromo,
    onTertiaryFixed = colors.textOnFill,
    onTertiaryFixedVariant = colors.textOnFill,
)

/** Material's type scale in the current faces, at the default font scale (sp scale on their own). */
private fun materialTypography(typography: StardewTypography): Typography {
    val unscaled = Density(density = 1f, fontScale = 1f)
    fun role(role: StardewTextRole) = typography.textStyle(role, unscaled).copy(shadow = null)
    fun style(style: StardewTextStyle) = typography.textStyle(style, unscaled)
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
