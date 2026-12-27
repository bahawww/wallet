@file:Suppress("DataClassDefaultValues", "DataClassTypedIDs")

package com.ivy.navigation

import java.util.UUID

/**
 * What a form gives back to the screen that opened it from a sheet: `nav.back(Picked.Account(id))`, read once with
 * `nav.takeResult()`.
 */
sealed interface Picked {
    data class Account(val id: UUID) : Picked
    data class Category(val id: UUID) : Picked
}
