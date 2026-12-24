package com.pickledgames.stardewvalleyguide.widgets

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.LocalContext
import androidx.glance.action.clickable
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.background
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider

/** The widgets' own words, made when a widget is drawn. English only until the languages ticket (ASV-668, D9). */
object WidgetStrings {
    const val APP = "SV Guide"
    const val NEEDS_APP = "Open SV Guide to set up this widget."
    const val PRO = "Pro"
    const val UNLOCK_PRO = "Unlock Pro to see this widget."
    const val BIRTHDAYS = "Birthdays"
    const val NO_BIRTHDAYS = "No birthdays today."
    const val LOCATOR = "Where is everyone"
    const val NO_VILLAGERS = "No villagers to show yet."
    const val PERFECTION = "Perfection"
    const val NOT_TRACKED = "Not tracked yet"

    fun loves(gift: String): String = "Loves $gift"

    /** Widgets cannot run the game clock: the time is the one last set on Today's slider, and labelled so. */
    fun locatorNote(date: String, time: String): String = "$date · at $time (set in Today) · Sunny-day schedule"

    fun percent(percent: Int): String = "$percent%"
}

/**
 * The tap on a widget: its `stardewguide` link, limited to this app's package. No activity is named, so whichever
 * activity declares the filter answers.
 */
internal fun widgetTapIntent(context: Context, content: WidgetEntryContent, kind: WidgetKind): Intent =
    Intent(Intent.ACTION_VIEW, Uri.parse(content.url(kind)))
        .setPackage(context.packageName)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)

/** One widget: [content] drawn over the widget background, the whole of it one click target (iOS `SnapshotEntryView`). */
@Composable
internal fun WidgetBody(content: WidgetEntryContent, kind: WidgetKind) {
    Column(
        GlanceModifier
            .fillMaxSize()
            .appWidgetBackground()
            .background(GlanceTheme.colors.widgetBackground)
            .padding(12.dp)
            .clickable(actionStartActivity(widgetTapIntent(LocalContext.current, content, kind))),
    ) {
        when (content) {
            WidgetEntryContent.NeedsApp -> Message(WidgetStrings.APP, WidgetStrings.NEEDS_APP)
            WidgetEntryContent.ProPlaceholder -> Message(WidgetStrings.PRO, WidgetStrings.UNLOCK_PRO)
            is WidgetEntryContent.Birthdays -> Birthdays(content)
            is WidgetEntryContent.Locator -> Locator(content)
            is WidgetEntryContent.Perfection -> Perfection(content)
        }
    }
}

@Composable
private fun Message(title: String, message: String) {
    Title(title)
    Text(message, style = secondary())
}

@Composable
private fun Birthdays(content: WidgetEntryContent.Birthdays) {
    Title(WidgetStrings.BIRTHDAYS)
    Text(content.dateLabel, style = secondary())
    if (content.birthdays.isEmpty()) Text(WidgetStrings.NO_BIRTHDAYS, style = body())
    content.birthdays.forEach { birthday ->
        // One child each: a Glance column holds at most ten.
        Column {
            Text(birthday.name, style = name())
            birthday.lovedGift?.let { Text(WidgetStrings.loves(it), style = secondary()) }
        }
    }
}

@Composable
private fun Locator(content: WidgetEntryContent.Locator) {
    Title(WidgetStrings.LOCATOR)
    Text(WidgetStrings.locatorNote(content.dateLabel, content.locator.timeLabel), style = secondary())
    if (content.locator.villagers.isEmpty()) Text(WidgetStrings.NO_VILLAGERS, style = body())
    content.locator.villagers.forEach { villager ->
        Row(GlanceModifier.fillMaxWidth()) {
            Text(villager.name, style = name(), maxLines = 1)
            Spacer(GlanceModifier.width(8.dp))
            Text(
                villager.location,
                modifier = GlanceModifier.defaultWeight(),
                style = secondary(TextAlign.End),
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun Perfection(content: WidgetEntryContent.Perfection) {
    Title(WidgetStrings.PERFECTION)
    val percent = content.percent
    if (percent == null) {
        Text(WidgetStrings.NOT_TRACKED, style = body())
    } else {
        Text(WidgetStrings.percent(percent), style = TextStyle(color = onSurface(), fontSize = 32.sp, fontWeight = FontWeight.Bold))
        LinearProgressIndicator(progress = percent / 100f, modifier = GlanceModifier.fillMaxWidth())
    }
}

@Composable
private fun Title(text: String) {
    Text(text, style = TextStyle(color = onSurface(), fontSize = 16.sp, fontWeight = FontWeight.Bold), maxLines = 1)
}

@Composable
private fun onSurface(): ColorProvider = GlanceTheme.colors.onSurface

@Composable
private fun body(): TextStyle = TextStyle(color = onSurface(), fontSize = 12.sp)

@Composable
private fun name(): TextStyle = TextStyle(color = onSurface(), fontSize = 14.sp, fontWeight = FontWeight.Medium)

@Composable
private fun secondary(align: TextAlign? = null): TextStyle =
    TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 11.sp, textAlign = align)
