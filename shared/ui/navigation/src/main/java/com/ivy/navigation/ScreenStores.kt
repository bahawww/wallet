package com.ivy.navigation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelStore

/**
 * The viewModels of the screens that are not legacy, one store for each opening of a screen. It lives
 * as long as the activity, so a screen finds its own again after others covered it or the phone turned.
 */
internal class ScreenStores : ViewModel() {
    private val stores = HashMap<Int, ViewModelStore>()
    private val opened = HashSet<Int>()

    /** Screens that are on the display, also one that is on its way out. */
    private val shown = HashSet<Int>()

    fun of(id: Int): ViewModelStore = stores.getOrPut(id, ::ViewModelStore)

    fun show(id: Int) {
        opened += id
        shown += id
    }

    fun hide(id: Int) {
        shown -= id
    }

    /**
     * Ends the screens that are not [open] any more and not on the display.
     * Returns their ids, for what else was kept of them.
     */
    fun sweep(open: Set<Int>): List<Int> {
        val gone = opened.filter { it !in open && it !in shown }
        gone.forEach(::end)
        return gone
    }

    private fun end(id: Int) {
        opened -= id
        stores.remove(id)?.clear()
    }

    override fun onCleared() {
        opened.toList().forEach(::end)
        stores.values.forEach(ViewModelStore::clear)
        stores.clear()
    }
}
