package com.ivy.domain.usecase.template

import com.ivy.base.TestDispatchersProvider
import com.ivy.base.model.TransactionType
import com.ivy.data.DataObserver
import com.ivy.data.db.dao.fake.FakeCategoryDao
import com.ivy.data.db.entity.TransactionTemplateEntity
import com.ivy.data.model.Account
import com.ivy.data.model.AccountId
import com.ivy.data.model.Category
import com.ivy.data.model.CategoryId
import com.ivy.data.model.primitive.AssetCode
import com.ivy.data.model.primitive.ColorInt
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.data.repository.AccountRepository
import com.ivy.data.repository.CategoryRepository
import com.ivy.data.repository.RepositoryMemoFactory
import com.ivy.data.repository.mapper.CategoryMapper
import io.mockk.coEvery
import io.mockk.mockk
import java.util.UUID

internal val goPay = account("GoPay", "IDR")
internal val bank = account("Bank", "IDR")
internal val wise = account("Wise", "USD")

internal val food = Category(
    id = CategoryId(UUID.randomUUID()),
    name = NotBlankTrimmedString.unsafe("Makan"),
    color = ColorInt(1),
    icon = null,
    orderNum = 0.0,
)

internal val coffee = TransactionTemplateEntity(
    title = "Kopi",
    type = TransactionType.EXPENSE,
    amount = 18_000.0,
    accountId = goPay.id.value,
    categoryId = food.id.value,
    description = "Tanpa gula",
    id = UUID.randomUUID(),
)

private fun account(name: String, currency: String): Account = Account(
    id = AccountId(UUID.randomUUID()),
    name = NotBlankTrimmedString.unsafe(name),
    asset = AssetCode.unsafe(currency),
    color = ColorInt(1),
    icon = null,
    includeInBalance = true,
    orderNum = 0.0,
)

internal fun accountRepository(): AccountRepository {
    val accounts = listOf(goPay, bank, wise)
    return mockk {
        coEvery { findAll() } returns accounts
        coEvery { findById(any()) } answers { accounts.find { it.id.value == firstArg<UUID>() } }
    }
}

internal fun categoryRepository(): CategoryRepository {
    val dao = FakeCategoryDao()
    return CategoryRepository(
        mapper = CategoryMapper(),
        writeCategoryDao = dao,
        categoryDao = dao,
        dispatchersProvider = TestDispatchersProvider,
        memoFactory = RepositoryMemoFactory(DataObserver(), TestDispatchersProvider),
    )
}
