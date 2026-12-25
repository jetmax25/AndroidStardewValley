package com.pickledgames.stardewvalleyguide.assistant

import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.l10n.L10nReset
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.runBlocking
import okio.buffer
import okio.source
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** ASV-705: the shown text of a passage has no wiki table, address or markup. */
class PassageTextTest {

    @get:Rule
    val l10n = L10nReset()

    private val bundle = KnowledgeBundle(KnowledgeTestFiles.source())
    private val engine = RetrievalEngine(bundle, GuideDataTestFiles.guideData())
    private val chunks = KnowledgeTestFiles.source().open(KnowledgeBundle.CHUNKS).source().buffer().use {
        Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
            .adapter(KnowledgeChunksFile::class.java).fromJson(it)!!.chunks
    }

    @Test
    fun aTableRowReadsAsOneLine() {
        val body = "| Image | Name | Price |\n| --- | --- | --- |\n" +
            "| imageURL: https://x.com/a.png | Pufferfish | 200g |\n| imageURL: https://x.com/b.png Tuna |  | 100g |"
        assertEquals("Pufferfish — Price: 200g\nTuna — Price: 100g", PassageText.clean(body))
    }

    @Test
    fun bulletsAndHeadingsStartALineAndProseRunsOn() {
        val body = "Found by:\n*Using the [[Hoe|hoe]].\n**\n- -\n- data-sort-value=\"1\"|\n==Use==\nOne\ntwo."
        assertEquals("Found by:\n• Using the hoe.\nUse\nOne two.", PassageText.clean(body))
    }

    @Test
    fun aBulletKeepsItsNumbersMinusSign() {
        assertEquals("• -20/day\n• -5 energy\n• 3 eggs", PassageText.clean("- -20/day\n*-5 energy\n*- 3 eggs"))
    }

    @Test
    fun aLongPassageIsCutAtAWordWithAnEllipsis() {
        assertEquals("alpha beta…", PassageText.shown("alpha beta gamma delta", 14))
        assertEquals("alpha beta…", PassageText.shown("alpha beta gamma", 11))
        assertEquals("alpha beta gamma", PassageText.shown("alpha beta gamma", 16))
    }

    @Test
    fun aPassageWithNothingReadableIsLeftOut() {
        assertEquals("", PassageText.clean("| Image |\n| --- |\n| imageURL: https://x.com/a.png |"))
    }

    @Test
    fun noPassageOfTheBundleShowsMarkupOrAnAddress() {
        assertTrue("${chunks.size}", chunks.size > 500)
        val bad = Regex("imageURL|File:|link=|https?://|\\.com/|\\||---|\\[\\[|]]|\\{\\{|}}|<ref|data-sort|colspan|&nbsp;|(?m)^[*!]")
        for (chunk in chunks) {
            val shown = PassageText.shown(chunk.body, 420)
            val heading = PassageText.clean(chunk.displayHeading)
            assertEquals("${chunk.id}: $heading", null, bad.find(heading)?.value)
            assertEquals("${chunk.id}: $shown", null, bad.find(shown)?.value)
            assertTrue(chunk.id, SwiftText.length(shown) <= 420)
        }
    }

    @Test
    fun abigailsAnswerShowsNoRawTable() {
        val answer = runBlocking { engine.respond("What does Abigail love?") }.answer
        assertTrue(answer, "|" !in answer && "imageURL" !in answer && "http" !in answer && "\n*" !in answer)
        assertTrue(answer, "\n• Using the Hoe on an Artifact Spot." in answer)
    }
}
