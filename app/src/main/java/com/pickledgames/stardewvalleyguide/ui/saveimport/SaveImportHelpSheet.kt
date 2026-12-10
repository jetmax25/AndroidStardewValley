package com.pickledgames.stardewvalleyguide.ui.saveimport

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.pickledgames.stardewvalleyguide.saveimport.SaveImportHelp
import com.pickledgames.stardewvalleyguide.saveimport.SaveImportModel
import com.pickledgames.stardewvalleyguide.ui.design.StardewButton
import com.pickledgames.stardewvalleyguide.ui.design.StardewCard
import com.pickledgames.stardewvalleyguide.ui.design.StardewFilterSheetMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewTextRole
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground

/*
 * "Where are my saves?" (ASV-486): iOS `SaveImportHelpView` (`SaveImportViews.swift` 256-316 at `034ccf35`), shown
 * as a sheet from the intro's help button (33-34). The words are ASV-479's `SaveImportHelp`, iOS's verbatim (the
 * iPhone words included: an Android wording is a later copy edit, the alpha fence).
 */

/** The help as a full-height sheet over the screen; [onDone] closes it (its own Done button, or a swipe down). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SaveImportHelpSheet(onDone: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDone,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = StardewFilterSheetMetric.shape,
        containerColor = StardewFilterSheetMetric.containerColor(),
        dragHandle = null,
    ) {
        Box(Modifier.fillMaxWidth().stardewBackground()) {
            SaveImportHelpContent(onDone, Modifier.verticalScroll(rememberScrollState()))
        }
    }
}

/**
 * The sheet's content, as one value a test can host (iOS `SaveImportHelpView.content`): the title as a heading, the
 * intro card, one card per platform (its name as the row title, its folder as the body; one TalkBack stop each), the
 * consoles card, then Done.
 */
@Composable
fun SaveImportHelpContent(onDone: () -> Unit, modifier: Modifier = Modifier) {
    val colors = StardewTheme.colors
    Column(
        verticalArrangement = Arrangement.spacedBy(StardewSpace.m),
        modifier = modifier
            .fillMaxWidth()
            .background(colors.surfaceOnArt)
            .padding(horizontal = SaveImportMetric.inset, vertical = StardewSpace.l)
            .testTag(SaveImportTags.HELP),
    ) {
        Text(
            SaveImportHelp.TITLE,
            style = StardewTheme.textStyle(StardewTextRole.RowTitle).copy(color = colors.textPrimary),
            modifier = Modifier.semantics { heading() },
        )
        SaveImportCard(SaveImportHelp.INTRO)
        SaveImportHelp.locations.forEach { location ->
            SaveImportCard(location.platform, location.path)
        }
        SaveImportCard(SaveImportHelp.CONSOLES, modifier = Modifier.testTag(SaveImportTags.HELP_CONSOLES))
        StardewButton(
            SaveImportModel.DONE_TITLE,
            onClick = onDone,
            modifier = Modifier.fillMaxWidth().testTag(SaveImportTags.HELP_DONE),
        )
    }
}
