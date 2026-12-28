package com.ivy.attributions

import androidx.annotation.StringRes

sealed interface AttributionItem {
    /** [license] null = the one of the group. */
    data class Attribution(val name: String, val license: String?, val link: String) : AttributionItem

    /** [license] is written once for the whole group. */
    data class Divider(@StringRes val sectionName: Int, val license: String?) : AttributionItem
}
