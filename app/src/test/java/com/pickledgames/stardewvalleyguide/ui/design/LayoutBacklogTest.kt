package com.pickledgames.stardewvalleyguide.ui.design

import androidx.compose.material3.Text
import android.app.Application
import android.graphics.Typeface
import android.text.StaticLayout
import android.text.TextPaint
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.l10n.L10n
import com.pickledgames.stardewvalleyguide.l10n.L10nReset
import com.pickledgames.stardewvalleyguide.l10n.L10nTestAssets
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.today.TodayStrings
import com.pickledgames.stardewvalleyguide.ui.calendar.PrizeShopHaveRow
import com.pickledgames.stardewvalleyguide.skills.ProfessionCard
import com.pickledgames.stardewvalleyguide.ui.skills.ProfessionCardMetric
import com.pickledgames.stardewvalleyguide.ui.skills.ProfessionPair
import com.pickledgames.stardewvalleyguide.ui.villagers.BirthdaysMetric
import com.pickledgames.stardewvalleyguide.ui.villagers.SeasonPlank
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** ASV-673: the layout rows of the Sprint 9 backlog that a component alone can show. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w360dp-h1000dp-xhdpi")
class LayoutBacklogTest {

    @get:Rule
    val compose = createComposeRule()

    @get:Rule
    val reset = L10nReset()

    private fun show(language: String = "en", fontScale: Float = 1f, rtl: Boolean = false, content: @Composable () -> Unit) {
        compose.setContent {
            val density = LocalDensity.current.density
            CompositionLocalProvider(
                LocalDensity provides Density(density, fontScale),
                LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr,
            ) {
                StardewTheme(darkTheme = false, language = language, content = content)
            }
        }
        compose.waitForIdle()
    }

    private fun SemanticsNodeInteraction.layout(): TextLayoutResult {
        val results = mutableListOf<TextLayoutResult>()
        performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(results) }
        return results.single()
    }

    private fun lines(text: String): List<String> {
        val result = compose.onNodeWithText(text, useUnmergedTree = true).layout()
        return (0 until result.lineCount).map { text.substring(result.getLineStart(it), result.getLineEnd(it)).trim() }
    }

    // Point B: whole words

    @Test
    fun aGermanButtonTooNarrowForItsWordShrinksItInsteadOfBreakingIt() {
        show(fontScale = 1.3f) { StardewButton("Abbrechen", {}, Modifier.width(150.dp)) }
        assertEquals(listOf("Abbrechen"), lines("Abbrechen"))
    }

    @Test
    fun aPlankTooNarrowForItsWordShrinksIt() {
        show(fontScale = 1.3f) {
            Box(Modifier.width(250.dp)) { StardewPlank(StardewPlankForm.Plain("Perfektions-Kategorien")) }
        }
        // The plank speaks its title and hides its text: read the drawn text in the unmerged tree.
        assertTrue(lines("Perfektions-Kategorien").all { it == "Perfektions-" || it == "Kategorien" || it == "Perfektions-Kategorien" })
    }

    @Test
    fun aRowTitleTooNarrowForItsWordShrinksIt() {
        show(fontScale = 1.3f) {
            StardewRow("Gemeinschaftszentrum", Modifier.width(230.dp), accessory = StardewRowAccessory.Opens)
        }
        assertEquals(listOf("Gemeinschaftszentrum"), lines("Gemeinschaftszentrum"))
    }

    @Test
    fun aKatakanaWordIsNotBroken() {
        show(language = "ja", fontScale = 1.3f) { StardewButton("キャンセル", {}, Modifier.width(150.dp)) }
        assertEquals(listOf("キャンセル"), lines("キャンセル"))
    }

    /** The height of [text]'s first line as drawn, which shows the size it was drawn at. */
    private fun lineHeight(node: SemanticsNodeInteraction) = node.layout().let { it.getLineBottom(0) - it.getLineTop(0) }

    /** [text] as whole words in [width], over the same text at full size; both line heights. */
    private fun drawnAndFull(text: String, width: Int, language: String = "en"): Pair<Float, Float> {
        show(language = language) {
            val style = StardewTheme.textStyle(StardewTextRole.RowTitle)
            Column(Modifier.width(width.dp)) {
                StardewWholeWordsText(text, style, Modifier.testTag("whole"))
                Text(text, Modifier.testTag("full"), style = style)
            }
        }
        return lineHeight(compose.onNodeWithTag("whole")) to lineHeight(compose.onNodeWithTag("full"))
    }

    @Test
    fun aLineMayEndAfterTheKatakanaMiddleDot_andTheTextStaysFullSize() {
        val text = "建物・アップグレード"
        val (drawn, full) = drawnAndFull(text, 180, language = "ja")
        assertEquals(full, drawn, 0.5f)
        val result = compose.onNodeWithTag("whole").layout()
        assertEquals("建物・", text.substring(0, result.getLineEnd(0)))
    }

    @Test
    fun textThatNoSizeKeepsWholeIsDrawnAtFullSize() {
        val (drawn, full) = drawnAndFull("a".repeat(80), 120)
        assertEquals(full, drawn, 0.5f)
    }

    @Test
    fun japaneseBreaksBetweenPhrases() {
        show(language = "ja") {
            Box(Modifier.width(180.dp)) { StardewWholeWordsText("開発者に問い合わせる", StardewTheme.textStyle(StardewTextRole.RowTitle)) }
        }
        assertEquals(listOf("開発者に", "問い合わせる"), lines("開発者に問い合わせる"))
    }

    // Row 11.7.1 and 13.5.6: the detail header

    @Test
    fun aLongNameInTheDetailHeaderIsNeverBrokenInsideAWord() {
        show(fontScale = 1.3f) {
            StardewDetailHeader("Sebastianovich", StardewDetailArt.Portrait("Abigail"), line = "Winter 10", lineIcon = "Winter")
        }
        assertEquals(listOf("Sebastianovich"), lines("Sebastianovich"))
    }

    @Test
    fun withTheNameAbove_theNameHasTheWholeWidth_overTheArt() {
        show {
            Column {
                StardewDetailHeader("Powdermelon", StardewDetailArt.Portrait("Abigail"), line = "Summer", lineIcon = "Summer", nameAbove = true)
            }
        }
        val name = compose.onNodeWithText("Powdermelon").getUnclippedBoundsInRoot()
        val line = compose.onNodeWithText("Summer").getUnclippedBoundsInRoot()
        assertTrue("the name $name is over the line $line", name.bottom <= line.top)
        assertEquals("the name $name is centred across the header", 180f, ((name.left + name.right) / 2).value, 2f)
    }

    // Row 16.1.5 and 10.5.2: pills

    @Test
    fun aShortPillIsAtLeast44DpWide() {
        show { StardewPill(StardewPillChoice("A", isOn = false), {}, Modifier.testTag("pill")) }
        val width = compose.onNodeWithTag("pill").getUnclippedBoundsInRoot().run { right - left }
        assertTrue("$width", width >= 44.dp)
    }

    @Test
    fun aPillIsNotLeftAloneOnTheLastLine() {
        assertEquals(listOf(listOf(0, 1), listOf(2, 3)), pillLines(listOf(10, 10, 10, 10), gap = 0, maxWidth = 30))
        assertEquals(listOf(listOf(0, 1, 2), listOf(3, 4, 5)), pillLines(List(6) { 10 }, gap = 0, maxWidth = 30))
        // Only two above: one comes down from each line, from the nearest with three.
        assertEquals(listOf(listOf(0, 1), listOf(2, 3), listOf(4, 5)), pillLines(listOf(10, 10, 10, 15, 15, 20), 0, 35))
        // Two above and none to spare: moving one down would leave one alone above.
        assertEquals(listOf(listOf(0, 1), listOf(2)), pillLines(listOf(10, 10, 10), gap = 0, maxWidth = 20))
    }

    // Row 10.5.2: the birthdays plank

    @Test
    fun atTheLargestTextTheBirthdayArrowsTakeALineEach_previousLeading_nextTrailing() {
        show(fontScale = 2f) { Box(Modifier.width(220.dp)) { SeasonPlank(Season.SUMMER, {}) } }
        val previous = compose.onNodeWithTag(BirthdaysMetric.PREVIOUS_TAG).getUnclippedBoundsInRoot()
        val next = compose.onNodeWithTag(BirthdaysMetric.NEXT_TAG).getUnclippedBoundsInRoot()
        assertTrue("$next under $previous", next.top >= previous.bottom)
        assertTrue("$previous leading, $next trailing", previous.left < next.left)
    }

    // Row 11.3.2: profession cards

    private fun card(id: String, effect: String) =
        ProfessionCard(id, id, 5, effect, figure = null, relation = null, isChosen = false)

    private fun heightOf(id: String) =
        compose.onNodeWithTag(ProfessionCardMetric.tag(id)).getUnclippedBoundsInRoot().run { bottom - top }

    @Test
    fun professionCardsAreEachAsTallAsTheirOwnWords() {
        show {
            ProfessionPair(listOf(card("short", "Short."), card("long", "A long effect. ".repeat(8))), {})
        }
        assertTrue("${heightOf("short")} < ${heightOf("long")}", heightOf("short") < heightOf("long"))
    }

    // Row 15.35: the prize shop's "I have" row

    private fun haveRow(fontScale: Float = 1f, rtl: Boolean = false, currency: String) {
        show(fontScale = fontScale, rtl = rtl) {
            PrizeShopHaveRow(
                words = { androidx.compose.material3.Text("I have", Modifier.testTag("words")) },
                field = { Box(Modifier.testTag("field").size(44.dp)) },
                currency = { androidx.compose.material3.Text(currency, Modifier.testTag("currency")) },
                modifier = Modifier.width(320.dp).testTag("row"),
            )
        }
    }

    private fun bounds(tag: String) = compose.onNodeWithTag(tag).getUnclippedBoundsInRoot()

    @Test
    fun aLongCurrencyTakesAtMostHalfOfWhatTheWordsLeave_atFontScale2() {
        haveRow(fontScale = 2f, currency = "Very long currency name ".repeat(4))
        val words = bounds("words")
        val currency = bounds("currency")
        val rest = bounds("row").run { right - left } - (words.right - words.left) - StardewSpace.xs * 2
        val width = currency.right - currency.left
        assertTrue("$width of $rest", width <= rest / 2 + 1.dp)
        val field = bounds("field").run { right - left }
        assertTrue("the field $field keeps as much", field >= width - 1.dp)
    }

    @Test
    fun rightToLeft_theRowReadsWordsFieldCurrencyFromTheRight() {
        haveRow(rtl = true, currency = "Calico Eggs")
        assertTrue(bounds("words").left >= bounds("field").right)
        assertTrue(bounds("field").left >= bounds("currency").right)
    }

    // Point C: the Locator widget's note

    /** The note is at most two lines at normal size on the widget's smallest width, in every language. */
    @Test
    fun theLocatorNoteFitsItsTwoLinesInEveryLanguage() {
        val density = RuntimeEnvironment.getApplication().resources.displayMetrics.density
        val width = ((250 - 2 * 12) * density).toInt()
        val paint = TextPaint().apply {
            textSize = 11f * density
            typeface = Typeface.DEFAULT
        }
        val tooLong = (L10n.LANGUAGES + "en").mapNotNull { language ->
            if (language == "en") L10n.use("en", null) else L10nTestAssets.use(language)
            paint.textLocale = java.util.Locale.forLanguageTag(language)
            val note = tr(
                "%@ · at %@ (set in Today) · Sunny-day schedule",
                tr("%@ %@, Year %@", TodayStrings.season(Season.SUMMER), 28, 10),
                TodayStrings.timeText(1230),
            )
            val lines = StaticLayout.Builder.obtain(note, 0, note.length, paint, width).build().lineCount
            "$language $lines: $note".takeIf { lines > 2 }
        }
        assertEquals(emptyList<String>(), tooLong)
    }
}
