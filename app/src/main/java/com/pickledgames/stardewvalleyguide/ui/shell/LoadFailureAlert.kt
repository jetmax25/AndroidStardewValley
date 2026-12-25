package com.pickledgames.stardewvalleyguide.ui.shell

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.ui.design.StardewNamedSize
import com.pickledgames.stardewvalleyguide.ui.design.StardewRadius
import com.pickledgames.stardewvalleyguide.ui.design.StardewTextRole
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import kotlinx.coroutines.flow.StateFlow

/** The alert's words, iOS's (`SceneDelegate.presentStorageFailure` at `034ccf35`), and its tag. */
object LoadFailureText {
    const val TAG: String = "load_failure_alert"

    val title: String get() = tr("Couldn't Load Your Saved Progress")

    val message: String
        // One literal: the source scan reads the key from it.
        get() = tr("Your saved checklists and farms couldn't be opened, but they have not been deleted. Updating to the latest version of the app usually fixes this. Until then, changes you make won't be saved.")

    val keep: String get() = tr("Keep My Data")
}

/**
 * ASV-700: the alert once [failed] is true, over the shell. A tap outside leaves it up, as on iOS; its button, or Back,
 * closes it for this screen (a rotation keeps it closed, the next start shows it again). Drawn as More's alert, on the opaque surface so it reads over the shell.
 */
@Composable
internal fun LoadFailureAlert(failed: StateFlow<Boolean>) {
    val hasFailed by failed.collectAsState()
    var closed by rememberSaveable { mutableStateOf(false) }
    if (!hasFailed || closed) return
    val colors = StardewTheme.colors
    Dialog(
        onDismissRequest = { closed = true },
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .testTag(LoadFailureText.TAG)
                .semantics { paneTitle = LoadFailureText.title }
                .width(270.dp)
                .clip(RoundedCornerShape(StardewRadius.card))
                .background(colors.surfaceOnArt),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                // Scrolls when large text leaves no room; the button stays in view.
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 20.dp),
            ) {
                Text(
                    LoadFailureText.title,
                    style = StardewTheme.textStyle(StardewTextRole.RowTitle).copy(fontWeight = FontWeight.Bold),
                    color = colors.textPrimary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.semantics { heading() },
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    LoadFailureText.message,
                    style = StardewTheme.textStyle(StardewTextRole.Body),
                    color = colors.textPrimary,
                    textAlign = TextAlign.Center,
                )
            }
            HorizontalDivider(thickness = (1f / LocalDensity.current.density).dp, color = colors.separator)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = StardewNamedSize.Button.minimumHeight)
                    .clickable(interactionSource = null, indication = null, role = Role.Button) { closed = true }
                    .padding(horizontal = 16.dp, vertical = 11.dp),
            ) {
                Text(
                    LoadFailureText.keep,
                    style = StardewTheme.textStyle(StardewTextRole.Body)
                        .copy(color = colors.tint, shadow = null, fontWeight = FontWeight.Bold),
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}
