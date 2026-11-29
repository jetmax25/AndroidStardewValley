package com.pickledgames.stardewvalleyguide.ui.design.catalog

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import com.pickledgames.stardewvalleyguide.ui.design.FontStyle
import com.pickledgames.stardewvalleyguide.ui.design.StardewElevation
import com.pickledgames.stardewvalleyguide.ui.design.StardewMotion
import com.pickledgames.stardewvalleyguide.ui.design.StardewRadius
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewTextRole
import com.pickledgames.stardewvalleyguide.ui.design.StardewTextStyle
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import java.util.Locale

/**
 * The catalog page: controls, then one section per token family (ASV-003), then one per component
 * (ASV-009, `ComponentCatalog.kt`).
 */
@Composable
internal fun DesignSystemCatalog(
    dark: Boolean,
    fontStyle: FontStyle,
    onToggleDark: () -> Unit,
    onToggleFontStyle: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(StardewTheme.colors.surfaceScreen)
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(StardewSpace.l),
        verticalArrangement = Arrangement.spacedBy(StardewSpace.xl),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(StardewSpace.s)) {
            CatalogToggle(if (dark) "Appearance: dark" else "Appearance: light", onToggleDark)
            CatalogToggle("Font: ${fontStyle.key}", onToggleFontStyle)
        }
        ColourRolesSection()
        TypeRampSection()
        SpacingSection()
        RadiusSection()
        ElevationSection()
        MotionSection()
        componentSections.forEach { (_, section) -> section() }
    }
}

/** A titled block of the catalog. */
@Composable
internal fun CatalogSection(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(StardewSpace.s)) {
        Text(title, style = StardewTheme.textStyle(StardewTextRole.RowTitle))
        content()
    }
}

@Composable
private fun CatalogToggle(label: String, onClick: () -> Unit) {
    Text(
        text = label,
        style = StardewTheme.textStyle(StardewTextStyle.Subheadline),
        modifier = Modifier
            .background(StardewTheme.colors.fillButton, StardewRadius.capsuleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = StardewSpace.m, vertical = StardewSpace.s),
    )
}

/** Every colour role, painted over a half-white, half-black ground so its alpha shows. */
@Composable
internal fun ColourRolesSection() {
    CatalogSection("Colour roles") {
        val roles = StardewTheme.colors.roles
        val half = (roles.size + 1) / 2
        Row(horizontalArrangement = Arrangement.spacedBy(StardewSpace.m)) {
            listOf(roles.take(half), roles.drop(half)).forEach { column ->
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(StardewSpace.s),
                ) {
                    column.forEach { (name, color) -> ColourSwatch(name, color) }
                }
            }
        }
    }
}

@Composable
private fun ColourSwatch(name: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(width = 40.dp, height = 32.dp)
                .border(1.dp, StardewTheme.colors.separator),
        ) {
            Row(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1f).fillMaxHeight().background(Color.White))
                Box(Modifier.weight(1f).fillMaxHeight().background(Color.Black))
            }
            Box(Modifier.fillMaxSize().background(color))
        }
        Spacer(Modifier.width(StardewSpace.s))
        Column {
            Text(name, style = StardewTheme.textStyle(StardewTextStyle.Footnote))
            Text(describe(color), style = StardewTheme.textStyle(StardewTextStyle.Caption2))
        }
    }
}

/** `#RRGGBB`, with the alpha when it is not 1. */
internal fun describe(color: Color): String {
    val rgb = String.format(Locale.ROOT, "#%06X", color.toArgb() and 0xFFFFFF)
    return if (color.alpha < 1f) String.format(Locale.ROOT, "%s @ %.2f", rgb, color.alpha) else rgb
}

/** Every type role in its face and size, then the text styles. */
@Composable
internal fun TypeRampSection() {
    CatalogSection("Type roles") {
        StardewTextRole.entries.forEach { role ->
            Column {
                Text(
                    "${role.name} · ${role.defaultSize.toInt()}",
                    style = StardewTheme.textStyle(StardewTextStyle.Caption1),
                )
                Text(
                    text = if (role.usesDisplayFace) "DEMETRIUS" else "Parsnip Seeds",
                    style = StardewTheme.textStyle(role),
                )
            }
        }
        StardewTextStyle.entries.forEach { style ->
            Text(
                "${style.name} · ${style.defaultSize.toInt()} · The quick brown fox",
                style = StardewTheme.textStyle(style),
            )
        }
    }
}

@Composable
internal fun SpacingSection() {
    CatalogSection("Spacing") {
        StardewSpace.steps.forEach { (name, value) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "$name ${value.value.toInt()}",
                    style = StardewTheme.textStyle(StardewTextStyle.Footnote),
                    modifier = Modifier.width(96.dp),
                )
                Box(Modifier.size(width = value, height = 16.dp).background(StardewTheme.colors.progressFill))
            }
        }
    }
}

@Composable
internal fun RadiusSection() {
    CatalogSection("Corner radius") {
        Row(horizontalArrangement = Arrangement.spacedBy(StardewSpace.m)) {
            (StardewRadius.steps + ("capsule" to null)).forEach { (name, radius) ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    val shape = radius?.let { RoundedCornerShape(it) } ?: StardewRadius.capsuleShape
                    Box(Modifier.size(56.dp, 40.dp).background(StardewTheme.colors.surfaceCard, shape))
                    Text(name, style = StardewTheme.textStyle(StardewTextStyle.Caption1))
                }
            }
        }
    }
}

@Composable
internal fun ElevationSection() {
    CatalogSection("Elevation") {
        Text(
            "textHard ≤ 20",
            style = StardewTheme.textStyle(StardewTextRole.RowTitleCompact),
        )
        Text(
            "textHard > 20",
            style = StardewTheme.textStyle(StardewTextRole.RowTitle),
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(StardewSpace.xl),
            modifier = Modifier.padding(StardewSpace.s),
        ) {
            listOf(
                "floating" to StardewElevation.floating,
                "promo" to StardewElevation.promo,
            ).forEach { (name, soft) ->
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .shadow(
                            elevation = soft.radius,
                            shape = RoundedCornerShape(StardewRadius.card),
                            ambientColor = StardewTheme.colors.shadowSoft.copy(alpha = soft.opacity),
                            spotColor = StardewTheme.colors.shadowSoft.copy(alpha = soft.opacity),
                        )
                        .background(StardewTheme.colors.assistant, RoundedCornerShape(StardewRadius.card))
                        .size(width = 112.dp, height = 48.dp),
                ) {
                    Text(name, style = StardewTheme.textStyle(StardewTextStyle.Footnote))
                }
            }
        }
    }
}

@Composable
internal fun MotionSection() {
    CatalogSection("Motion") {
        StardewMotion.tokens.forEach { (name, motion) ->
            Text(
                "$name · ${motion.baseDurationMillis} ms · ${motion.curve.name}" +
                    if (motion.repeats) " · repeats" else "",
                style = StardewTheme.textStyle(StardewTextStyle.Footnote),
            )
        }
    }
}
