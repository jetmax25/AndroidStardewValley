package com.pickledgames.stardewvalleyguide.ui.design

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * The colour-role table: one colour per job, and the one place a colour value is written.
 * Values are the iOS role table, unchanged (iOS GUIDELINES "Colour roles").
 *
 * iOS source: `Packages/CoreUI/Sources/CoreUI/Foundation/StardewColorRoles.swift` (at `034ccf35`).
 *
 * **One palette, both appearances** (iOS 3a's Q1): every role has the same value in light and
 * dark. Only the blur under the art follows the appearance ([StardewArtTokens.Backdrop]). The
 * theme still holds a [light] and a [dark] table, so a role that ever differs has a place.
 */
@Immutable
data class StardewColors(
    // Text

    /** All text on glass, fills and art. iOS: `StardewColorRoles.textPrimary`. */
    val textPrimary: Color,
    /** A second line, which differs by size, not colour. iOS: `StardewColorRoles.textSecondary`. */
    val textSecondary: Color,
    /** Done is shown by the Check art and its word. iOS: `StardewColorRoles.textSuccess`. */
    val textSuccess: Color,
    /** Text on a button, the Ask bubble or a sent message. iOS: `StardewColorRoles.textOnFill`. */
    val textOnFill: Color,
    /** Bar buttons and every interactive glyph. iOS: `StardewColorRoles.tint`. */
    val tint: Color,

    // Surfaces

    /** Every row, including the toggle row: black glass over the art. iOS: `StardewColorRoles.surfaceRow`. */
    val surfaceRow: Color,
    /** Cards, tile fills, detail-header plates. iOS: `StardewColorRoles.surfaceCard`. */
    val surfaceCard: Color,
    /** Section headers and footers over the art: night indigo, opaque. iOS: `StardewColorRoles.surfaceOnArt`. */
    val surfaceOnArt: Color,
    /** Under the art before it draws, and the chat draft field. iOS: `StardewColorRoles.surfaceScreen`. */
    val surfaceScreen: Color,

    // Fills

    /** Stardew buttons, search fields. iOS: `StardewColorRoles.fillButton`. */
    val fillButton: Color,
    /** The one promotional button. iOS: `StardewColorRoles.fillPromo`. */
    val fillPromo: Color,
    /** The Ask bubble's fill. iOS: `StardewColorRoles.assistant`. */
    val assistant: Color,
    /** A sent message. iOS: `StardewColorRoles.messageUser`. */
    val messageUser: Color,
    /** An assistant error. iOS: `StardewColorRoles.messageError`. */
    val messageError: Color,
    /** The tab strip, and behind an assistant reply. iOS: `StardewColorRoles.wood`. */
    val wood: Color,

    // Progress and controls

    /** Progress bars only. iOS: `StardewColorRoles.progressFill`. */
    val progressFill: Color,
    /** Progress bars only. iOS: `StardewColorRoles.progressTrack`. */
    val progressTrack: Color,
    /** A switch's on track: leaf green, never [progressFill]. iOS: `StardewColorRoles.controlOn`. */
    val controlOn: Color,
    /** A switch's off track, painted only where a track can be coloured. iOS: `StardewColorRoles.controlOff`. */
    val controlOff: Color,

    // Lines and the strip

    /** Lines between rows. iOS: `StardewColorRoles.separator`. */
    val separator: Color,
    /** Strip titles. iOS: `StardewColorRoles.tabTitle`. */
    val tabTitle: Color,
    /** The selected strip title. iOS: `StardewColorRoles.tabSelectedTitle`. */
    val tabSelectedTitle: Color,

    // Shadows

    /** The hard text shadow's colour ([StardewElevation.TextHard]). iOS: `StardewColorRoles.textShadow`. */
    val textShadow: Color,
    /** Soft shadows' colour; the elevation token sets the opacity. iOS: `StardewColorRoles.shadowSoft`. */
    val shadowSoft: Color,

    // Layout plan

    /** A watered tile on the layout grid, always with a drop mark. iOS: `StardewColorRoles.planWatered`. */
    val planWatered: Color,
    /** A protected tile's dashed outline and corner tick. iOS: `StardewColorRoles.planProtected`. */
    val planProtected: Color,
) {
    /** Every role with its iOS name, in the iOS table's order. For the catalog and tests. */
    val roles: List<Pair<String, Color>>
        get() = listOf(
            "textPrimary" to textPrimary,
            "textSecondary" to textSecondary,
            "textSuccess" to textSuccess,
            "textOnFill" to textOnFill,
            "tint" to tint,
            "surfaceRow" to surfaceRow,
            "surfaceCard" to surfaceCard,
            "surfaceOnArt" to surfaceOnArt,
            "surfaceScreen" to surfaceScreen,
            "fillButton" to fillButton,
            "fillPromo" to fillPromo,
            "assistant" to assistant,
            "messageUser" to messageUser,
            "messageError" to messageError,
            "wood" to wood,
            "progressFill" to progressFill,
            "progressTrack" to progressTrack,
            "controlOn" to controlOn,
            "controlOff" to controlOff,
            "separator" to separator,
            "tabTitle" to tabTitle,
            "tabSelectedTitle" to tabSelectedTitle,
            "textShadow" to textShadow,
            "shadowSoft" to shadowSoft,
            "planWatered" to planWatered,
            "planProtected" to planProtected,
        )

    companion object {
        private fun rgb(red: Float, green: Float, blue: Float, alpha: Float = 1f) =
            Color(red = red, green = green, blue = blue, alpha = alpha)

        /** The iOS role table. iOS source: `StardewColorRoles.swift`. */
        private val roleTable = StardewColors(
            textPrimary = Color.White,
            textSecondary = Color.White,
            textSuccess = Color.White,
            textOnFill = Color.White,
            tint = Color.White,
            surfaceRow = Color.Black.copy(alpha = 0.55f),
            surfaceCard = Color.Black.copy(alpha = 0.55f),
            surfaceOnArt = rgb(0.16f, 0.19f, 0.38f),
            surfaceScreen = rgb(0.12f, 0.10f, 0.09f),
            fillButton = Color.Black.copy(alpha = 0.70f),
            fillPromo = rgb(0.80f, 0.20f, 0.31f),
            assistant = rgb(0.13f, 0.47f, 0.22f),
            messageUser = rgb(0.10f, 0.36f, 0.62f),
            messageError = rgb(0.35f, 0.10f, 0.10f),
            wood = rgb(0.35f, 0.22f, 0.12f),
            progressFill = rgb(0.70f, 0.88f, 1.00f),
            progressTrack = Color.White.copy(alpha = 0.30f),
            controlOn = rgb(0.55f, 0.92f, 0.45f),
            controlOff = rgb(0.47f, 0.47f, 0.50f, 0.36f),
            separator = Color.White.copy(alpha = 0.15f),
            tabTitle = rgb(0.95f, 0.92f, 0.86f),
            tabSelectedTitle = rgb(0.99f, 0.85f, 0.55f),
            textShadow = Color.Black,
            shadowSoft = Color.Black,
            planWatered = rgb(0.20f, 0.50f, 0.95f),
            planProtected = rgb(1.00f, 0.95f, 0.60f),
        )

        /** The light-appearance table: the iOS role table. iOS source: `StardewColorRoles.swift`. */
        val light: StardewColors = roleTable

        /** The dark-appearance table: the same role table (one palette, both appearances). iOS source: `StardewColorRoles.swift`. */
        val dark: StardewColors = roleTable
    }
}
