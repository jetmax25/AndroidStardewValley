package com.pickledgames.stardewvalleyguide.widgets

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Shader
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.pickledgames.stardewvalleyguide.l10n.L10nReset
import com.pickledgames.stardewvalleyguide.l10n.L10nTestAssets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import kotlin.math.abs

/**
 * ASV-701: the widget picker's pictures. Each is the widget's own composable over made-up sample content, never the
 * player's snapshot. `recordRoborazziDebug` writes the golden and, from the same pixels, the shipped lossless WebP (with `cwebp`);
 * `verifyRoborazziDebug` fails when the widget no longer looks like the golden, and every run when the shipped file
 * is not the golden's picture.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h891dp-xhdpi")
class WidgetPreviewTest {

    @get:Rule
    val l10n = L10nReset()

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test fun english() = capture("en", "")

    @Test fun spanish() = capture("es", "-es")

    @Test fun portuguese() = capture("pt-BR", "-pt-rBR")

    @Test fun german() = capture("de", "-de")

    @Test fun french() = capture("fr", "-fr")

    @Test fun chinese() = capture("zh-Hans", "-b+zh+Hans")

    @Test fun japanese() = capture("ja", "-ja")

    /** [language]'s three pictures, light and dark, into the resource folders suffixed [folder]. */
    private fun capture(language: String, folder: String) {
        L10nTestAssets.use(language)
        for (night in listOf(false, true)) {
            RuntimeEnvironment.setQualifiers(if (night) "+night" else "+notnight")
            for ((name, kind, size) in PREVIEWS) {
                val view = widgetHost(context, kind, SAMPLE, size)
                val square = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
                view.draw(Canvas(square))
                val picture = rounded(square)
                val golden = "src/test/screenshots/widget_preview_${name}_${language}_${if (night) "dark" else "light"}.png"
                val shipped = File("src/main/res/drawable$folder${if (night) "-night" else ""}-xhdpi/widget_preview_$name.webp")
                picture.captureRoboImage(golden)
                if (System.getProperty("roborazzi.test.record").toBoolean()) write(golden, shipped)
                assertTrue("$shipped is not $golden's picture: run recordRoborazziDebug", same(golden, shipped))
            }
        }
    }

    /** `cwebp` (Homebrew's `webp`), needed only to record: Robolectric's own encoder writes six times the bytes. */
    private fun write(golden: String, shipped: File) {
        shipped.parentFile!!.mkdirs()
        val command = listOf("cwebp", "-quiet", "-lossless", "-z", "9", "-exact", golden, "-o", shipped.path)
        assertEquals("cwebp failed", 0, ProcessBuilder(command).inheritIO().start().waitFor())
    }

    /**
     * The same picture: equal alpha, and each colour within [SLACK] as it shows. The PNG and WebP decoders round a
     * half-transparent corner pixel differently.
     */
    private fun same(golden: String, shipped: File): Boolean {
        val expected = BitmapFactory.decodeFile(golden) ?: return false
        val actual = BitmapFactory.decodeFile(shipped.path) ?: return false
        if (expected.width != actual.width || expected.height != actual.height) return false
        return pixels(expected).zip(pixels(actual)).all { (p, q) ->
            Color.alpha(p) == Color.alpha(q) && listOf(16, 8, 0).all { shift ->
                abs((p shr shift and 0xFF) - (q shr shift and 0xFF)) * Color.alpha(p) <= SLACK * 255
            }
        }
    }

    private fun pixels(bitmap: Bitmap): List<Int> {
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        return pixels.asList()
    }

    /** [square] with the corners a launcher rounds a widget's background to. */
    private fun rounded(square: Bitmap): Bitmap {
        val rounded = Bitmap.createBitmap(square.width, square.height, Bitmap.Config.ARGB_8888)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = BitmapShader(square, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        }
        val radius = CORNER_DP * context.resources.displayMetrics.density
        Canvas(rounded).drawRoundRect(0f, 0f, square.width.toFloat(), square.height.toFloat(), radius, radius, paint)
        return rounded
    }

    private companion object {
        const val CORNER_DP = 16
        const val SLACK = 2

        /** Sample content: a day and names of the game, no one's farm. */
        val SAMPLE = widgetSnapshot(
            birthdays = listOf(WidgetSnapshot.Birthday("Kent", "Fiddlehead Risotto")),
            villagers = listOf(
                WidgetSnapshot.VillagerLocation("Abigail", "Pierre's General Store", "abigail", "seed-shop"),
                WidgetSnapshot.VillagerLocation("Leah", "Leah's Cottage", "leah", "leah-cottage"),
                WidgetSnapshot.VillagerLocation("Sam", "Town", "sam", "town"),
                WidgetSnapshot.VillagerLocation("Linus", "Mountain", "linus", "mountain"),
            ),
        )

        val PREVIEWS = listOf(
            Triple("birthdays", WidgetKind.BIRTHDAYS, DpSize(180.dp, 180.dp)),
            Triple("locator", WidgetKind.LOCATOR, DpSize(320.dp, 180.dp)),
            Triple("perfection", WidgetKind.PERFECTION, DpSize(180.dp, 180.dp)),
        )
    }
}
