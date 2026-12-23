package com.pickledgames.stardewvalleyguide.widgets

import android.net.Uri
import java.util.Locale

/**
 * The app's `stardewguide://` links (iOS `WidgetDeepLink` in `WidgetTimelineLogic.swift` and
 * `AppShellRoute.swift:24-37` at `034ccf35`): one list for the widgets and the router, so a widget never links
 * somewhere the app does not route.
 */
object WidgetDeepLink {
    const val SCHEME = "stardewguide"

    /** The hosts the app routes. */
    enum class Host {
        PAYWALL, TODAY, PERFECTION;

        val value: String get() = name.lowercase(Locale.ROOT)
    }

    fun url(host: Host): String = "$SCHEME://${host.value}"

    /**
     * Where [uri] lands, case-insensitively. Another `stardewguide` host opens Today, so a stale link never dead-ends;
     * any other scheme (a file, a web link) is not a route: null.
     */
    fun parse(uri: Uri): Host? {
        if (!uri.scheme.equals(SCHEME, ignoreCase = true)) return null
        val host = uri.host
        return Host.entries.firstOrNull { it.value.equals(host, ignoreCase = true) } ?: Host.TODAY
    }
}
