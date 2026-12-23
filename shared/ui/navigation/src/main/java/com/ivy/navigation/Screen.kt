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

    /** The key of the row, card or button that grows into this screen. Null when there is none. */
    val containerKey: String?
        get() = null
}
