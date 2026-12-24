package com.pickledgames.stardewvalleyguide.ui.shell

/** What kind of detail a route is. Only these three ever leave the content column. */
enum class ShellDetailKind { VILLAGER, ITEM, BUNDLE }

/** The column the screen opening a detail stands in. */
enum class ShellDetailOrigin { CONTENT, DETAIL }

/** Where a screen goes. */
enum class ShellDetailRoute {
    /** Pushed on the opener's own stack. */
    PUSH,

    /** Shown in the detail column, replacing what it showed. */
    SHOW_IN_DETAIL_COLUMN,
}

/**
 * The one rule for the detail column (ASV-671). iOS: `ShellDetailKind`, `ShellDetailRouter`,
 * `Packages/AppShell/Sources/AppShell/DetailColumn.swift:11-55` at `034ccf35`.
 */
object DetailRouter {
    /** The narrowest the content or the detail column gets (iOS `minimumColumnWidth`, `SplitShell.swift`). */
    const val MINIMUM_COLUMN_WIDTH_DP = 320

    /** The detail column's width when there is room (iOS `preferredDetailColumnWidth`). */
    const val PREFERRED_DETAIL_WIDTH_DP = 360

    /**
     * The kind of [route] (a filled route, `tab/<key>/…`): an item page, a villager's page (not its schedule or
     * events) or a bundle page, a search result's `bundle-record` included (iOS opens a searched bundle beside the
     * hub, `AppShellCoordinator.swift:2150-2152`). Null for every other route.
     */
    fun kind(route: String): ShellDetailKind? {
        if (tabOf(route) == null) return null
        val segments = route.split('/')
        if (segments.size != 4) return null
        return when (segments[2]) {
            "item" -> ShellDetailKind.ITEM
            "villager" -> ShellDetailKind.VILLAGER
            "bundle", "bundle-record" -> ShellDetailKind.BUNDLE
            else -> null
        }
    }

    /** The tab whose graph holds [route], or null for a route that is not a tab's. */
    fun tabOf(route: String): ShellTab? = ShellTab.entries.firstOrNull { route.startsWith("${it.route}/") }

    /** Whether a window [windowWidthDp] wide, split, has room for a content column and a detail column. */
    fun columnAvailable(windowWidthDp: Int): Boolean =
        windowWidthDp - ShellLayoutChooser.sidebarWidthDp(windowWidthDp) >= 2 * MINIMUM_COLUMN_WIDTH_DP

    /**
     * [ShellDetailRoute.SHOW_IN_DETAIL_COLUMN] only for one of the kinds, on the split shell, opened from the content
     * column, where there is room for the column. Everything else pushes on the opener's stack.
     */
    fun route(
        kind: ShellDetailKind?,
        layout: ShellLayout,
        origin: ShellDetailOrigin,
        columnAvailable: Boolean,
    ): ShellDetailRoute =
        if (kind != null && layout == ShellLayout.SPLIT && origin == ShellDetailOrigin.CONTENT && columnAvailable) {
            ShellDetailRoute.SHOW_IN_DETAIL_COLUMN
        } else {
            ShellDetailRoute.PUSH
        }
}
