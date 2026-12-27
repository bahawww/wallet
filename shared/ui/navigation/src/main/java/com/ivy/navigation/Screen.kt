package com.ivy.navigation

/**
 * Marks a screen in the app's navigation graph.
 * Extend it when creating a new screen.
 */
sealed interface Screen {
    /**
     * Marks whether a given screen is a legacy one.
     * If it's a legacy screen, it automatically adds a Surface to make it work.
     * Do NOT mark new Material3 screens as legacy.
     */
    val isLegacy: Boolean
        get() = false

    /** Comes from the bottom and not from the side, because it is a short task and not a next page. */
    val rises: Boolean
        get() = false

    /** Where it goes on a display wide enough for two panes. */
    val pane: PaneRole
        get() = PaneRole.Detail
}

enum class PaneRole { List, Detail, Dialog, Full }
