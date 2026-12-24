package com.pickledgames.stardewvalleyguide.l10n

import android.app.Application
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.Density
import com.pickledgames.stardewvalleyguide.ui.design.FontStyle
import com.pickledgames.stardewvalleyguide.ui.design.StardewTextRole
import com.pickledgames.stardewvalleyguide.ui.design.StardewTextStyle
import com.pickledgames.stardewvalleyguide.ui.design.StardewTypography
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.nio.ByteBuffer

/** The pixel face can draw every translation that it is asked to draw (ASV-660). */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class L10nFontTest {

    /** Punctuation the system fallback draws beside Pixellari. */
    private val fallback: Set<Int> = setOf(
        0x2013, 0x2014, 0x2018, 0x2019, 0x201C, 0x201D, 0x201E, 0x2022, 0x2026, 0x202F, 0x2192, 0x2212,
    )

    private val glyphs: Set<Int> by lazy { cmap(File("src/main/res/font/pixellari.ttf").readBytes()) }

    private fun missing(text: String): List<String> = text.codePoints().toArray()
        .filter { it != '\n'.code && it !in glyphs && it !in fallback }
        .map { "U+%04X".format(it) }

    /** Every drawn string under [node], but the `state` field of an overlay entry. */
    private fun texts(node: Any?): List<String> = when (node) {
        is String -> listOf(node)
        is Map<*, *> -> node.filterKeys { it != "state" }.values.flatMap(::texts)
        else -> emptyList()
    }

    @Test
    fun pixellariHasEveryCharacterOfTheLatinTranslations() {
        assertTrue("cmap read", 'A'.code in glyphs && 'ß'.code in glyphs)
        val problems = sortedSetOf<String>()
        val ios = Catalogs.ios()
        val overlays = Catalogs.overlays()
        var checked = 0
        for (language in listOf("es", "pt-BR", "de", "fr")) {
            val values = texts(ios.getValue(language)) +
                overlays.values.flatMap { file -> file.values.flatMap { texts(Catalogs.map(it)[language]) } }
            checked += values.size
            for (value in values) for (letter in missing(value)) problems += "$language $letter in \"$value\""
        }
        assertTrue(checked > 4000)
        assertEquals(emptySet<String>(), problems)
    }

    @Test
    fun aNewMissingLetterIsReported() {
        assertEquals(listOf("U+8A2D"), missing("A設"))
        assertEquals(emptyList<String>(), missing("Ä „x“ → y…"))
    }

    @Test
    fun japaneseAndChineseUseTheSystemFace_withTheirOwnGlyphForms() {
        val density = Density(1f, 1f)
        for (language in listOf("ja", "ja-JP", "zh-Hans", "zh-CN", "de")) {
            val typography = StardewTypography(FontStyle.Pixel, language)
            val styles = StardewTextRole.entries.map { typography.textStyle(it, density) } +
                StardewTextStyle.entries.map { typography.textStyle(it, density) }
            for (style in styles) assertEquals(language, LocaleList(language), style.localeList)
            val systemFace = language != "de"
            assertEquals(language, systemFace, styles.all { it.fontFamily == FontFamily.Default })
        }
    }

    /** The code points a TrueType `cmap` maps to a glyph (subtable formats 4 and 12). */
    private fun cmap(bytes: ByteArray): Set<Int> {
        val data = ByteBuffer.wrap(bytes)
        fun u16(at: Int) = data.getShort(at).toInt() and 0xFFFF
        fun u32(at: Int) = data.getInt(at)
        val table = (0 until u16(4)).map { 12 + it * 16 }
            .first { String(bytes, it, 4, Charsets.US_ASCII) == "cmap" }
        val cmap = u32(table + 8)
        val out = HashSet<Int>()
        for (record in 0 until u16(cmap + 2)) {
            val platform = u16(cmap + 4 + record * 8)
            val encoding = u16(cmap + 6 + record * 8)
            // Unicode subtables only: a Macintosh one maps another character set.
            if (platform != 0 && !(platform == 3 && (encoding == 1 || encoding == 10))) continue
            val at = cmap + u32(cmap + 8 + record * 8)
            when (u16(at)) {
                4 -> {
                    val segments = u16(at + 6) / 2
                    val ends = at + 14
                    val starts = ends + segments * 2 + 2
                    val deltas = starts + segments * 2
                    val offsets = deltas + segments * 2
                    for (s in 0 until segments) {
                        for (code in u16(starts + s * 2)..u16(ends + s * 2)) {
                            val offset = u16(offsets + s * 2)
                            val glyph = if (offset == 0) {
                                (code + u16(deltas + s * 2)) and 0xFFFF
                            } else {
                                val raw = u16(offsets + s * 2 + offset + (code - u16(starts + s * 2)) * 2)
                                if (raw == 0) 0 else (raw + u16(deltas + s * 2)) and 0xFFFF
                            }
                            if (glyph != 0 && code != 0xFFFF) out += code
                        }
                    }
                }
                12 -> for (group in 0 until u32(at + 12)) {
                    val base = at + 16 + group * 12
                    for (code in u32(base)..u32(base + 4)) out += code
                }
            }
        }
        return out
    }
}
