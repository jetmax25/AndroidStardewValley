package com.pickledgames.stardewvalleyguide.ui.design

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pickledgames.stardewvalleyguide.R

/**
 * The two faces the app can show. [Pixel] is the default, so a person who never opens the setting
 * sees what they always saw; [System] is the readable choice. [key] is a saved value: never change it.
 *
 * iOS source: `Packages/CoreUI/Sources/CoreUI/Foundation/StardewTheme.swift` (`FontStyle`).
 */
enum class FontStyle(val key: String) {
    Pixel("pixel"),
    System("system"),
}

/**
 * The iOS text styles `primaryFont(textStyle:)` draws, with their size at the default text size
 * (iOS "Large" content size, in points, here sp). In the pixel face every style is Pixellari at that
 * size; [systemWeight] applies to the system font only (Pixellari has one weight).
 *
 * iOS source: `Packages/CoreUI/Sources/CoreUI/Foundation/StardewTheme.swift` (`primaryFont(textStyle:)`,
 * which reads `UIFont.TextStyle`'s default sizes).
 */
enum class StardewTextStyle(val defaultSize: Float, val systemWeight: FontWeight = FontWeight.Normal) {
    LargeTitle(34f),
    Title1(28f),
    Title2(22f),
    Title3(20f),
    Headline(17f, FontWeight.SemiBold),
    Body(17f),
    Callout(16f),
    Subheadline(15f),
    Footnote(13f),
    Caption1(12f),
    Caption2(11f),
}

/**
 * The type roles (iOS GUIDELINES "Type roles"), with their size at the default text size. Sizes
 * scale with the user's font scale, as sp do. A maximum belongs to the place, not the role: a bar
 * passes [StardewTypography.BAR_TITLE_MAXIMUM].
 *
 * The display face (Upheaval, capitals only) is for a name standing alone over its own art
 * (iOS GUIDELINES rule 10): villager names and the crop detail title.
 *
 * iOS source: `Packages/CoreUI/Sources/CoreUI/Foundation/StardewTheme.swift` (`StardewTextRole`).
 */
enum class StardewTextRole(
    val defaultSize: Float,
    /** The iOS style it scales with. Android scales every sp by one font scale, so this is the iOS reference. */
    val textStyle: StardewTextStyle,
    val usesDisplayFace: Boolean = false,
) {
    ScreenTitle(48f, StardewTextStyle.LargeTitle),
    SectionHeader(34f, StardewTextStyle.LargeTitle),
    RowTitle(24f, StardewTextStyle.Title2),
    RowTitleCompact(20f, StardewTextStyle.Title3),
    Tile(18f, StardewTextStyle.Body),
    Body(17f, StardewTextStyle.Body),

    /** The display face: the villager stats row. */
    VillagerName(24f, StardewTextStyle.Title2, usesDisplayFace = true),

    /** The display face: the crop detail title. */
    DisplayTitle(48f, StardewTextStyle.LargeTitle, usesDisplayFace = true),

    /** The display face on a villager tile (rule 06): 20, smaller than [VillagerName], so "DEMETRIUS" fits. */
    VillagerTileName(20f, StardewTextStyle.Title3, usesDisplayFace = true),
}

/** The bundled faces. iOS: the host's `primaryFontName` ("Pixellari") and `displayFontName` ("UpheavalTT-BRK-"). */
object StardewFonts {
    /** Pixellari, the primary pixel face (`res/font/pixellari.ttf`). */
    val pixellari: FontFamily = FontFamily(Font(R.font.pixellari))

    /** Upheaval TT (BRK), the display face, capitals only (`res/font/upheaval.ttf`). */
    val upheaval: FontFamily = FontFamily(Font(R.font.upheaval))
}

/**
 * The fonts for one font-style choice and UI language: which face each role draws, at what size,
 * with which hard shadow.
 *
 * iOS source: `Packages/CoreUI/Sources/CoreUI/Foundation/StardewTheme.swift` (`font(for:)`,
 * `primaryFont(textStyle:)`, `hardShadowOffset(for:pointSize:)`, `pixelFaceDraws(language:)`).
 */
@Immutable
data class StardewTypography(val fontStyle: FontStyle, val language: String) {

    /** The pixel face is chosen and can draw this language. iOS: `StardewTheme.drawsPixelFace`. */
    val drawsPixelFace: Boolean
        get() = fontStyle == FontStyle.Pixel && pixelFaceDraws(language)

    /** Picks the glyph forms of [language] (BACKLOG 3.8: Japanese on a Chinese device draws Japanese forms). */
    private val localeList: LocaleList get() = LocaleList(language)

    /**
     * Japanese wraps between phrases, not between any two characters, so a word such as プランナー is not cut in two
     * (ASV-673; Android 13 and later, older versions wrap as before). Other languages keep the default.
     */
    private val lineBreak: LineBreak
        get() = if (language.substringBefore('-') == "ja") {
            LineBreak.Simple.copy(wordBreak = LineBreak.WordBreak.Phrase)
        } else {
            LineBreak.Unspecified
        }

    /** The face [role] draws: Upheaval or Pixellari in the pixel style, else the system font. */
    fun family(role: StardewTextRole): FontFamily = when {
        !drawsPixelFace -> FontFamily.Default
        role.usesDisplayFace -> StardewFonts.upheaval
        else -> StardewFonts.pixellari
    }

    /**
     * [role]'s text style in [color]: its face, its size (capped at [maximumSize], a drawn size, for
     * a place of fixed height) and the hard shadow ([StardewElevation.TextHard]), which only the
     * pixel face draws and whose offset follows the size drawn. iOS: `StardewTheme.font(for:)` with
     * `hardShadowOffset(for:pointSize:)`.
     */
    fun textStyle(
        role: StardewTextRole,
        density: Density,
        color: Color = Color.Unspecified,
        shadowColor: Color = Color.Black,
        maximumSize: Float? = null,
    ): TextStyle {
        val (fontSize, drawn) = sizes(role.defaultSize, density, maximumSize)
        val shadow = if (drawsPixelFace) {
            val offset = StardewElevation.TextHard.offset(drawn)
            with(density) {
                Shadow(
                    color = shadowColor,
                    offset = Offset(offset.x.toPx(), offset.y.toPx()),
                    blurRadius = StardewElevation.TextHard.BLUR,
                )
            }
        } else {
            null
        }
        return TextStyle(
            color = color,
            fontFamily = family(role),
            fontWeight = FontWeight.Normal,
            fontSize = fontSize,
            shadow = shadow,
            localeList = localeList,
            lineBreak = lineBreak,
        )
    }

    /**
     * [style]'s text style: Pixellari at the style's size in the pixel style, else the system font
     * at the style's weight. No shadow. iOS: `StardewTheme.primaryFont(textStyle:weight:maximumPointSize:)`.
     */
    fun textStyle(
        style: StardewTextStyle,
        density: Density,
        color: Color = Color.Unspecified,
        maximumSize: Float? = null,
    ): TextStyle {
        val (fontSize, _) = sizes(style.defaultSize, density, maximumSize)
        return TextStyle(
            color = color,
            fontFamily = if (drawsPixelFace) StardewFonts.pixellari else FontFamily.Default,
            fontWeight = if (drawsPixelFace) FontWeight.Normal else style.systemWeight,
            fontSize = fontSize,
            localeList = localeList,
            lineBreak = lineBreak,
        )
    }

    companion object {
        /** A bar's title is capped at this drawn size. iOS: `StardewTheme.BarFontLimit.title`. */
        const val BAR_TITLE_MAXIMUM: Float = 28f

        /** A bar button's title is capped at this drawn size. iOS: `StardewTheme.BarFontLimit.button`. */
        const val BAR_BUTTON_MAXIMUM: Float = 22f

        /**
         * Whether the pixel face has glyphs for [language] (a BCP 47 tag or locale string). It has
         * Latin glyphs only, so Chinese, Japanese and Korean draw in the system font.
         * iOS: `StardewTheme.pixelFaceDraws(language:)`.
         */
        fun pixelFaceDraws(language: String): Boolean {
            val base = language.lowercase().split('-', '_').firstOrNull().orEmpty()
            return base !in setOf("zh", "ja", "ko")
        }

        /**
         * The font size to set for [defaultSize] sp, and the size it is drawn at in dp. The drawn
         * size goes through [density]'s own sp conversion, which on Android 14+ is non-linear
         * above a font scale of about 1.03, so "sp × font scale" would be wrong there. A
         * [maximumSize] (a drawn size, in dp) is turned back into sp the same way.
         */
        private fun sizes(defaultSize: Float, density: Density, maximumSize: Float?): Pair<TextUnit, Float> =
            with(density) {
                val drawn = defaultSize.sp.toDp().value
                if (maximumSize != null && drawn > maximumSize) {
                    maximumSize.dp.toSp() to maximumSize
                } else {
                    defaultSize.sp to drawn
                }
            }
    }
}
