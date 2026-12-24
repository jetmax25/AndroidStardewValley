package com.pickledgames.stardewvalleyguide.ui.design

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.pickledgames.stardewvalleyguide.l10n.tr

/** One player in the switcher's menu (iOS `StardewPlayerSwitcherChip.Player`): the roster id and the name drawn. */
@Immutable
data class StardewSwitcherPlayer(val id: String, val name: String)

/**
 * What a bar carries for co-op (ASV-407, iOS `CoopChrome` and the bar items `installCoopChrome` makes): drawn by
 * [StardewBarTitle]'s `coop` slot, at the bar's trailing edge. The shell builds it (`rememberCoopChrome`), only on a
 * farm with more than one player; a single-player farm's bar gets null and draws as before.
 */
@Immutable
sealed interface CoopChrome {
    /**
     * The player switcher ([StardewPlayerSwitcherChip]): [players] host first, [currentId] the viewed one's id;
     * [onSelect] gets a chosen player's id, only when it is not [currentId].
     */
    data class Switcher(
        val players: List<StardewSwitcherPlayer>,
        val currentId: String,
        val onSelect: (String) -> Unit,
    ) : CoopChrome

    /** "Shared" ([StardewSharedBadge]): every player on the farm shares this screen's progress. */
    data object SharedBadge : CoopChrome
}

/** [chrome]'s bar item: the switcher chip or the Shared badge. */
@Composable
fun CoopChromeItem(chrome: CoopChrome, modifier: Modifier = Modifier) {
    when (chrome) {
        is CoopChrome.Switcher -> StardewPlayerSwitcherChip(chrome.players, chrome.currentId, chrome.onSelect, modifier)
        CoopChrome.SharedBadge -> StardewSharedBadge(modifier)
    }
}

/**
 * The co-op player switcher (ASV-407): a bar item on Today and on every per-player tracker (the shell decides where,
 * `CoopScreen.chrome`). A chip of the viewed player's initials ([StardewInitialsAvatar], round) and a menu indicator
 * (up and down chevrons) in `tint`; a tap opens a drop-down titled "Viewing" ([StardewPlayerSwitcherMetric.MENU_TITLE])
 * listing [players] in order, each with its avatar and name in `body`, the viewed one ([currentId]) checked.
 *
 * - Avatar only in the bar, no name (iOS: the bar title wraps, so the chip stays narrow): 24 dp, growing with the text
 *   size up to the bar's cap, 28 ([StardewTypography.BAR_TITLE_MAXIMUM]). 44 dp to hit, no ripple (D3).
 * - Choosing the viewed player, or an id not in [players], does nothing; any other calls [onSelect] once with its id.
 *   The chip writes nothing itself: the shell's `onSelect` views the player (`CoopPlayers.setViewedPlayer`), never a
 *   check-off.
 * - TalkBack: one button, "Player" with iOS's hint after it ([StardewPlayerSwitcherMetric.LABEL],
 *   [StardewPlayerSwitcherMetric.HINT]), the viewed player's name as its state; in the menu, the title is a heading
 *   and each row a stop named by the player, the viewed one `selected`.
 * - Test tags: the chip [StardewPlayerSwitcherMetric.TEST_TAG] (iOS `coop.playerSwitcher`), each row
 *   [StardewPlayerSwitcherMetric.rowTag] (iOS `coop.playerSwitcher.<id>`).
 *
 * iOS source: `Packages/CoreUI/Sources/CoreUI/Components/StardewPlayerSwitcherChip.swift`. iOS draws the system menu;
 * Android has no system menu that is not Material, so it is drawn here, as [StardewMenuButton]'s is.
 */
@Composable
fun StardewPlayerSwitcherChip(
    players: List<StardewSwitcherPlayer>,
    currentId: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val current = players.firstOrNull { it.id == currentId }
    val name = current?.name.orEmpty()
    val side = StardewPlayerSwitcherMetric.avatarSide(LocalDensity.current.fontScale)
    Box(modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(StardewSpace.xxs),
            modifier = Modifier
                .testTag(StardewPlayerSwitcherMetric.TEST_TAG)
                .defaultMinSize(minWidth = StardewNamedSize.Button.minimumHeight, minHeight = StardewNamedSize.Button.minimumHeight)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    role = Role.Button,
                    onClick = { expanded = true },
                )
                // The clickable above gives the node its role and click; this names it in full.
                .clearAndSetSemantics {
                    role = Role.Button
                    contentDescription = "${StardewPlayerSwitcherMetric.LABEL}. ${StardewPlayerSwitcherMetric.HINT}"
                    if (name.isNotEmpty()) stateDescription = name
                }
                .padding(StardewSpace.xxs),
        ) {
            StardewInitialsAvatar(name, side)
            MenuIndicator()
        }
        if (expanded) {
            SwitcherDropDown(
                players = players,
                currentId = currentId,
                onDismiss = { expanded = false },
                onChoose = { id ->
                    expanded = false
                    StardewPlayerSwitcherMetric.choose(players, currentId, id, onSelect)
                },
            )
        }
    }
}

/** The chip's menu indicator: up and down chevrons in `tint` (iOS `UIButton.Configuration.indicator = .popup`). */
@Composable
private fun MenuIndicator() {
    val color = StardewTheme.colors.tint
    Canvas(Modifier.size(StardewPlayerSwitcherMetric.indicatorWidth, StardewPlayerSwitcherMetric.indicatorHeight)) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = w * 0.2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val up = Path().apply {
            moveTo(w * 0.15f, h * 0.38f)
            lineTo(w * 0.5f, h * 0.12f)
            lineTo(w * 0.85f, h * 0.38f)
        }
        val down = Path().apply {
            moveTo(w * 0.15f, h * 0.62f)
            lineTo(w * 0.5f, h * 0.88f)
            lineTo(w * 0.85f, h * 0.62f)
        }
        drawPath(up, color, style = stroke)
        drawPath(down, color, style = stroke)
    }
}

@Composable
private fun SwitcherDropDown(
    players: List<StardewSwitcherPlayer>,
    currentId: String,
    onDismiss: () -> Unit,
    onChoose: (String) -> Unit,
) {
    val colors = StardewTheme.colors
    Popup(
        popupPositionProvider = SwitcherMenuPosition,
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true),
    ) {
        Column(
            modifier = Modifier
                .width(IntrinsicSize.Max)
                .background(colors.surfaceOnArt, RoundedCornerShape(StardewRadius.card))
                .padding(vertical = StardewSpace.xs),
        ) {
            Text(
                StardewPlayerSwitcherMetric.MENU_TITLE,
                style = StardewTheme.textStyle(StardewTextStyle.Footnote).copy(color = colors.textSecondary),
                modifier = Modifier
                    .semantics { heading() }
                    .padding(horizontal = StardewSpace.l, vertical = StardewSpace.xs),
            )
            players.forEach { player ->
                val chosen = player.id == currentId
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .testTag(StardewPlayerSwitcherMetric.rowTag(player.id))
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = StardewNamedSize.Button.minimumHeight)
                        .selectable(
                            selected = chosen,
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            role = Role.Button,
                            onClick = { onChoose(player.id) },
                        )
                        .padding(horizontal = StardewSpace.l, vertical = StardewSpace.s),
                ) {
                    Box(Modifier.size(StardewPlayerSwitcherMetric.checkSide), contentAlignment = Alignment.Center) {
                        if (chosen) CheckMark()
                    }
                    Spacer(Modifier.width(StardewSpace.s))
                    StardewInitialsAvatar(player.name, StardewPlayerSwitcherMetric.BASE_SIDE)
                    Spacer(Modifier.width(StardewSpace.s))
                    Text(player.name, style = StardewTheme.textStyle(StardewTextRole.Body))
                }
            }
        }
    }
}

/** The viewed row's mark: a tick in the body text's colour, drawn so it never depends on a font glyph. */
@Composable
private fun CheckMark() {
    val color = StardewTheme.textStyle(StardewTextRole.Body).color
    Canvas(Modifier.size(StardewPlayerSwitcherMetric.checkSide)) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(w * 0.15f, h * 0.55f)
            lineTo(w * 0.40f, h * 0.80f)
            lineTo(w * 0.85f, h * 0.25f)
        }
        drawPath(path, color, style = Stroke(width = w * 0.14f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/** Under the chip at its trailing edge, kept in the window; above it when it does not fit below. */
private object SwitcherMenuPosition : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        // A bar item sits at the trailing edge: the menu lines up with it there and opens towards the middle.
        val start = if (layoutDirection == LayoutDirection.Ltr) anchorBounds.right - popupContentSize.width else anchorBounds.left
        val x = start.coerceIn(0, maxOf(windowSize.width - popupContentSize.width, 0))
        val below = anchorBounds.bottom
        val y = if (below + popupContentSize.height <= windowSize.height) below else maxOf(anchorBounds.top - popupContentSize.height, 0)
        return IntOffset(x, y)
    }
}

/** [StardewPlayerSwitcherChip]'s words, tags and sizes. */
object StardewPlayerSwitcherMetric {
    /** The chip's TalkBack label. iOS: `StardewPlayerSwitcherChip.title`. */
    val LABEL: String get() = tr("Player")

    /** The menu's title. iOS: `StardewPlayerSwitcherChip.menuTitle`. */
    val MENU_TITLE: String get() = tr("Viewing")

    /** iOS: `StardewPlayerSwitcherChip.hint`. */
    val HINT: String get() = tr("Chooses whose progress this screen shows")

    /** iOS: `StardewPlayerSwitcherChip.accessibilityIdentifier`. */
    const val TEST_TAG: String = "coop.playerSwitcher"

    /** A menu row's tag. iOS: each `UIAction`'s `coop.playerSwitcher.<id>`. */
    fun rowTag(id: String): String = "$TEST_TAG.$id"

    /** The avatar's side at the default text size. iOS: `baseSide`. */
    val BASE_SIDE: Dp = 24.dp

    /**
     * The chip's avatar side at [fontScale]: [BASE_SIDE] grown with the text size, capped at the bar's cap
     * ([StardewTypography.BAR_TITLE_MAXIMUM]), as iOS's `avatarSide`.
     */
    fun avatarSide(fontScale: Float): Dp = minOf(BASE_SIDE.value * fontScale, StardewTypography.BAR_TITLE_MAXIMUM).dp

    /** What a menu row's choice does: calls [onSelect] with [id] only when it is a player in [players] other than [currentId]. */
    fun choose(players: List<StardewSwitcherPlayer>, currentId: String, id: String, onSelect: (String) -> Unit) {
        if (id == currentId || players.none { it.id == id }) return
        onSelect(id)
    }

    internal val indicatorWidth: Dp = 8.dp
    internal val indicatorHeight: Dp = 12.dp
    internal val checkSide: Dp = 16.dp
}
