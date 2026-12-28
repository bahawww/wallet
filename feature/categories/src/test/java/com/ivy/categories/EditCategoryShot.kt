package com.ivy.categories

import com.google.testing.junit.testparameterinjector.TestParameter
import com.google.testing.junit.testparameterinjector.TestParameterInjector
import com.ivy.base.model.TransactionType
import com.ivy.ui.testing.kit.KitFixtureDomain
import com.ivy.ui.testing.kit.KitFrame
import com.ivy.ui.testing.kit.KitOpen
import com.ivy.ui.testing.kit.KitShot
import kotlinx.collections.immutable.toImmutableList
import org.junit.Test
import org.junit.runner.RunWith

/** The pictures `kategori-baru-*` of docs/wallet-3/gambar, and `kategori-edit`, `kategori-hapus`. */
@RunWith(TestParameterInjector::class)
class EditCategoryShot : KitShot() {

    private val categories = KitFixtureDomain.categories()

    private val others = categories.map {
        val type = if (it.name.value == "Gaji") TransactionType.INCOME else TransactionType.EXPENSE
        OtherCategory(it.id, it.name.value, type)
    }

    private val new = EditCategoryState(
        isLoading = false,
        stored = null,
        storedType = TransactionType.EXPENSE,
        others = others.toImmutableList(),
        transactions = 0,
        done = null,
        failed = null,
    )

    private val food = categories.first { it.name.value == "Makan" }
    private val edit = new.copy(
        stored = food,
        others = others.filter { it.id != food.id }.toImmutableList(),
        transactions = 468,
    )

    private fun page(
        picture: String,
        frame: KitFrame,
        state: EditCategoryState = new,
        name: String = "",
        asksDelete: Boolean = false,
        open: KitOpen = KitOpen(),
    ): Unit = shot(picture, frame, open = open) {
        EditCategoryPage(
            state = state,
            isNew = state.stored == null,
            startName = name,
            onEvent = {},
            onBack = {},
            asksDelete = asksDelete,
        )
    }

    @Test
    fun new(@TestParameter("L", "K") frame: KitFrame): Unit =
        page("kategori-baru", frame, name = "Kesehatan")

    @Test
    fun newWithoutName(): Unit = page("kategori-baru", KitFrame.D)

    @Test
    fun scrolled(): Unit = page("kategori-baru-gulir", KitFrame.L, open = KitOpen(scroll = 700))

    @Test
    fun edit(@TestParameter("L", "D", "K") frame: KitFrame): Unit = page("kategori-edit", frame, edit)

    @Test
    fun delete(): Unit = page("kategori-hapus", KitFrame.L, edit, asksDelete = true)
}
