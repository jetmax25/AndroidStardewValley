package com.pickledgames.stardewvalleyguide.ui.design

import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.modifiers.TextAutoSizeLayoutScope
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import java.text.BreakIterator

/**
 * [text] wrapped between words only (ASV-673): where a word alone is wider than its line ("Sebastian" beside a portrait,
 * "Gemeinschaftszentrum" in a bar), the whole text is drawn smaller until every line ends where a line may break, down to
 * [MINIMUM_WORD_SCALE] of the style's size. Text that already fits is drawn as `Text` draws it, and so is text that no
 * size keeps whole (a long web address): smaller and still broken would help nobody.
 */
@Composable
internal fun StardewWholeWordsText(text: String, style: TextStyle, modifier: Modifier = Modifier) {
    // As `Text` draws it: a style with no colour of its own takes the content colour.
    val colored = if (style.color.isSpecified) style else style.copy(color = LocalContentColor.current)
    BasicText(text = text, modifier = modifier, style = colored, autoSize = WholeWords(style.fontSize))
}

/** The smallest share of its own size a text is drawn at to keep its words whole. */
internal const val MINIMUM_WORD_SCALE: Float = 0.5f

/** Whether every line of [result] ends where a line may break, never inside a word. */
internal fun breaksBetweenWords(result: TextLayoutResult): Boolean {
    if (result.lineCount < 2) return true
    val text = result.layoutInput.text.text
    val boundaries = BreakIterator.getLineInstance().apply { setText(text) }
    return (1 until result.lineCount).all {
        val start = result.getLineStart(it)
        boundaries.isBoundary(start) && !(text.isKatakana(start - 1) && text.isKatakana(start))
    }
}

/**
 * A run of katakana is one word ("キャンセル"), though Japanese may otherwise break between any two characters. The
 * middle dot "・" sits in the katakana block but separates words ("建物・アップグレード"), so a line may end after it.
 */
private fun String.isKatakana(index: Int): Boolean =
    index in indices && this[index] != '・' && Character.UnicodeBlock.of(this[index]) == Character.UnicodeBlock.KATAKANA

private data class WholeWords(private val size: TextUnit) : TextAutoSize {
    override fun TextAutoSizeLayoutScope.getFontSize(constraints: Constraints, text: AnnotatedString): TextUnit {
        val largest = size.value
        var candidate = largest
        while (candidate >= largest * MINIMUM_WORD_SCALE) {
            if (breaksBetweenWords(performLayout(constraints, text, candidate.sp))) return candidate.sp
            candidate -= 1f
        }
        return size
    }
}
