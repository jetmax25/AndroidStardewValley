package com.pickledgames.stardewvalleyguide.testing

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Context
import android.os.Bundle
import android.view.View
import android.view.accessibility.AccessibilityManager
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.test.core.app.ApplicationProvider
import org.robolectric.Shadows.shadowOf

/** Turns accessibility on, so Compose works out a traversal order. Call before `setContent`. */
fun enableTalkBack() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val manager = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as AccessibilityManager
    shadowOf(manager).setEnabled(true)
    shadowOf(manager).setTouchExplorationEnabled(true)
    shadowOf(manager).setEnabledAccessibilityServiceList(listOf(AccessibilityServiceInfo()))
}

/**
 * The labels in the order TalkBack reads them, from the "traversal before" chain Compose hands the framework. The
 * semantics tree's own order is not that order. [host] is the composition's view (`LocalView`).
 */
fun ComposeContentTestRule.talkBackOrder(host: View): List<String> {
    mainClock.advanceTimeBy(1_000)
    waitForIdle()
    val nodes = onAllNodes(SemanticsMatcher("any") { true }).fetchSemanticsNodes()
    val labels = nodes.associate { node ->
        val description = node.config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString()
        val text = node.config.getOrNull(SemanticsProperties.Text)?.joinToString { it.text }
        node.id to (description ?: text)
    }
    val before = HashMap<Int, Int>()
    runOnUiThread {
        val provider = host.accessibilityNodeProvider
        val key = "android.view.accessibility.extra.EXTRA_DATA_TEST_TRAVERSALBEFORE_VAL"
        nodes.forEach { node ->
            val info = provider.createAccessibilityNodeInfo(node.id) ?: return@forEach
            provider.addExtraDataToAccessibilityNodeInfo(node.id, info, key, Bundle())
            val next = info.extras.getInt(key, -1)
            if (next != -1) before[node.id] = next
        }
    }
    val followers = before.values.toSet()
    val seen = HashSet<Int>()
    val order = mutableListOf<String>()
    before.keys.filter { it !in followers }.forEach { head ->
        var id: Int? = head
        while (id != null && seen.add(id)) {
            labels[id]?.let { order.add(it) }
            id = before[id]
        }
    }
    return order
}
