package com.pickledgames.stardewvalleyguide.widgets

import android.app.Application
import android.content.Context
import android.content.res.Configuration
import android.content.res.XmlResourceParser
import android.util.TypedValue
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.R
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.xmlpull.v1.XmlPullParser
import java.util.Locale

/** ASV-701: what the launcher's widget picker reads for each widget. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h891dp-xhdpi")
class WidgetPickerTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    private val widgets = listOf(
        R.xml.widget_birthdays to R.drawable.widget_preview_birthdays,
        R.xml.widget_locator to R.drawable.widget_preview_locator,
        R.xml.widget_perfection to R.drawable.widget_preview_perfection,
    )

    @Test
    fun eachWidgetNamesItsOwnPicture() {
        assertEquals(widgets.map { it.second }, widgets.map { previewImage(context.resources.getXml(it.first)) })
    }

    /** The file a launcher loads: one of its own for each language the app has, light and dark. */
    @Test
    fun thePicturesFollowTheLanguageAndTheTheme() {
        val folders = mapOf(
            "en" to "", "es" to "-es", "pt-BR" to "-pt-rBR", "de" to "-de", "fr" to "-fr",
            "zh-Hans-CN" to "-b+zh+Hans", "ja" to "-ja",
        )
        for ((_, drawable) in widgets) {
            for ((tag, folder) in folders) {
                for (night in listOf("", "-night")) {
                    val file = file(drawable, tag, night.isNotEmpty())
                    // The packaged path has the folder aapt2 gave it, with the platform version the night needs.
                    val qualifiers = file.substringBeforeLast('/').substringAfter("drawable").replace(Regex("-v\\d+$"), "")
                    assertEquals("$tag$night $file", "$folder$night-xhdpi", qualifiers)
                }
            }
        }
    }

    private fun file(drawable: Int, language: String, night: Boolean): String {
        val configuration = Configuration(context.resources.configuration).apply {
            setLocale(Locale.forLanguageTag(language))
            uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or
                if (night) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO
        }
        val value = TypedValue()
        context.createConfigurationContext(configuration).resources.getValue(drawable, value, true)
        return value.string.toString()
    }

    private fun previewImage(parser: XmlResourceParser): Int {
        while (parser.next() != XmlPullParser.END_DOCUMENT) {
            if (parser.eventType == XmlPullParser.START_TAG) {
                return parser.getAttributeResourceValue("http://schemas.android.com/apk/res/android", "previewImage", 0)
            }
        }
        return 0
    }
}
