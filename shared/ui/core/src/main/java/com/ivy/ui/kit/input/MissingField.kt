package com.ivy.ui.kit.input

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalView
import com.ivy.ui.kit.KitHaptic
import com.ivy.ui.kit.kitHaptic

/**
 * What Simpan misses. [field] is a name of the form ("amount", "name", "account"). The field shows it with its own
 * parameter: BigNumber(label = "Isi jumlah dulu", isStrong = true), NameRow(isMissing), DetailRow(value, isStrong), sheets (isMissing).
 */
@Stable
class MissingField internal constructor(field: String?, private val shake: () -> Unit) {
    var field: String? by mutableStateOf(field)
        private set

    /** With the haptic. The page scrolls to the field and moves the keypad (table in 04). */
    fun ask(field: String) {
        this.field = field
        shake()
    }

    /** As soon as the field changes. */
    fun clear() {
        field = null
    }
}

/** [field] for a snapshot. */
@Composable
fun rememberMissingField(field: String? = null): MissingField {
    val view = LocalView.current
    return remember { MissingField(field) { view.kitHaptic(KitHaptic.Reject) } }
}
