package com.ivy.navigation

/**
 * What a wide window shows of [stack], from the bottom to the current screen (07, rules 1 to 5).
 * [twoPane] is false for a rail with one pane: then [left] is the page that is shown.
 */
data class Panes(
    val left: Screen?,
    val right: Screen?,
    val full: Screen?,
    val dialogs: List<Screen>,
    val needsRoot: Boolean,
    val rightIsDefault: Boolean,
    val rightHasBack: Boolean,
    val empty: Boolean,
)

/** The panes of [stack]. [default] is the choice of a tab root, which is not in the stack. */
fun panesOf(stack: List<Screen>, twoPane: Boolean, default: Screen? = null): Panes {
    val dialogs = stack.takeLastWhile { it.pane == PaneRole.Dialog }
    val pages = stack.dropLast(dialogs.size)
    val top = pages.lastOrNull()
    return when {
        top == null -> Panes(null, null, null, dialogs, false, false, false, true)
        top.pane == PaneRole.Full -> fullPane(top, dialogs)
        !twoPane -> Panes(top, null, null, dialogs, false, false, false, false)
        top == MainScreen -> rootPanes(default, dialogs)
        else -> besideList(pages, top, dialogs)
    }
}

private fun fullPane(top: Screen, dialogs: List<Screen>): Panes =
    Panes(null, null, top, dialogs, false, false, false, false)

private fun rootPanes(default: Screen?, dialogs: List<Screen>): Panes =
    Panes(MainScreen, default, null, dialogs, false, default != null, false, default == null)

private fun besideList(pages: List<Screen>, top: Screen, dialogs: List<Screen>): Panes {
    val below = if (top.pane == PaneRole.List) pages.dropLast(1) else pages
    val listAt = below.indexOfLast { it.pane == PaneRole.List }
    if (listAt < 0) {
        val importFromIntro = pages.first().pane == PaneRole.Full
        return if (importFromIntro) {
            fullPane(top, dialogs)
        } else {
            Panes(null, top, null, dialogs, true, false, false, false)
        }
    }
    val under = pages.subList(listAt + 1, pages.lastIndex)
    return Panes(
        left = pages[listAt],
        right = top,
        full = null,
        dialogs = dialogs,
        needsRoot = false,
        rightIsDefault = false,
        rightHasBack = under.any { it.pane == PaneRole.Detail },
        empty = false,
    )
}
