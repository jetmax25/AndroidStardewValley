package com.pickledgames.stardewvalleyguide.backup

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/** The reminder and widget receivers ship in every build since the cut-over (ASV-620, ASV-683). */
class NewAppSurfacesGateTest {

    private val added = setOf(
        ".reminders.ReminderAlarmReceiver",
        ".reminders.ReminderRescheduleReceiver",
        ".widgets.LocaleChangedReceiver",
        ".widgets.BirthdaysWidgetReceiver",
        ".widgets.LocatorWidgetReceiver",
        ".widgets.PerfectionWidgetReceiver",
        "androidx.glance.appwidget.MyPackageReplacedReceiver",
    )

    private fun elements(path: String, tag: String): List<Element> {
        val nodes = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(File(path)).getElementsByTagName(tag)
        return (0 until nodes.length).map { nodes.item(it) as Element }
    }

    private fun switch(sourceSet: String): String =
        elements("src/$sourceSet/res/values/bools.xml", "bool")
            .single { it.getAttribute("name") == "new_app_surfaces_enabled" }.textContent.trim()

    @Test
    fun theSwitchIsOnInEveryBuild() {
        assertEquals("true", switch("main"))
        assertFalse("no build type overrides it", File("src/debug/res/values/bools.xml").exists())
        assertFalse(File("src/release/res/values/bools.xml").exists())
    }

    @Test
    fun everyReceiverIsBehindTheSwitch() {
        val receivers = elements("src/main/AndroidManifest.xml", "receiver")
        assertEquals(added, receivers.map { it.getAttribute("android:name") }.toSet())
        receivers.forEach {
            assertEquals(
                it.getAttribute("android:name"),
                "@bool/new_app_surfaces_enabled",
                it.getAttribute("android:enabled"),
            )
        }
    }

    @Test
    fun noManifestAsksForExactAlarms() {
        listOf("src/main/AndroidManifest.xml", "src/debug/AndroidManifest.xml").forEach { path ->
            val permissions = elements(path, "uses-permission").map { it.getAttribute("android:name") }
            listOf("android.permission.SCHEDULE_EXACT_ALARM", "android.permission.USE_EXACT_ALARM").forEach {
                assertFalse("$path asks for $it", it in permissions)
            }
        }
    }
}
