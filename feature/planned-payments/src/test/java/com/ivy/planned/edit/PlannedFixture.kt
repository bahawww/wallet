@file:Suppress("MagicNumber", "LongParameterList", "DataClassDefaultValues")

package com.ivy.planned.edit

import com.ivy.data.model.Account
import com.ivy.data.model.AccountId
import com.ivy.data.model.Category
import com.ivy.data.model.Expense
import com.ivy.data.model.IntervalType
import com.ivy.data.model.PositiveValue
import com.ivy.data.model.Transaction
import com.ivy.data.model.TransactionId
import com.ivy.data.model.TransactionMetadata
import com.ivy.data.model.primitive.AssetCode
import com.ivy.data.model.primitive.ColorInt
import com.ivy.data.model.primitive.IconAsset
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.data.model.primitive.PositiveDouble
import com.ivy.legacy.datamodel.PlannedPaymentRule
import com.ivy.planned.list.BillsData
import com.ivy.planned.list.BillsFixture
import com.ivy.ui.testing.kit.KitFixture
import com.ivy.ui.testing.kit.KitFixtureDomain
import java.time.LocalDate
import java.util.UUID

/** One subscription of the pictures, and what one load read for it. */
internal object PlannedFixture {
    private val Rupiah = AssetCode.unsafe(KitFixture.Currency)
    private const val DollarRate = 16_700.0

    val dollars = Account(
        id = AccountId(KitFixtureDomain.accountId("jenius")),
        name = NotBlankTrimmedString.unsafe("Jenius USD"),
        asset = AssetCode.unsafe("USD"),
        color = ColorInt(0xFF6350E0.toInt()),
        icon = IconAsset.unsafe("bank"),
        includeInBalance = true,
        orderNum = 4.0,
    )

    val icloud = BillsFixture.rule("iCloud", "hiburan", "bca", 2.99, KitFixture.dec(29))
        .copy(accountId = dollars.id.value)

    fun rule(name: String): PlannedPaymentRule = KitFixtureDomain.rules().first { it.title == name }

    fun tag(name: String): UUID = KitFixtureDomain.tags().first { it.name.value == name }.id.value

    /** What was paid of YouTube in the three months before. */
    fun history(): List<Transaction> = listOf(
        LocalDate.of(2026, 11, 26),
        LocalDate.of(2026, 10, 26),
        LocalDate.of(2026, 9, 26),
    ).map { date ->
        val instant = BillsFixture.instant(date)
        Expense(
            id = TransactionId(UUID.nameUUIDFromBytes("paid:$date".toByteArray())),
            title = NotBlankTrimmedString.unsafe("YouTube"),
            description = null,
            category = null,
            time = instant,
            settled = true,
            metadata = TransactionMetadata(rule("YouTube").id, paidForDateTime = instant, loanRecordId = null),
            tags = emptyList(),
            value = PositiveValue(PositiveDouble.unsafe(59_000.0), Rupiah),
            account = AccountId(KitFixtureDomain.accountId("gopay")),
        )
    }

    fun refs(
        accounts: List<Account> = KitFixtureDomain.accounts(),
        transactions: List<Transaction> = BillsFixture.transactions() + history(),
        rules: List<PlannedPaymentRule> = KitFixtureDomain.rules(),
    ): PlannedRefs {
        val categories: List<Category> = KitFixtureDomain.categories()
        val data = BillsFixture.data(rules, transactions, rates = mapOf("USD" to DollarRate))
        val bills = BillsData(
            rules = data.rules,
            transactions = data.transactions,
            skipped = data.skipped,
            accounts = accounts.associateBy { it.id },
            categories = data.categories,
            money = data.money,
            zone = data.zone,
            occurrences = data.occurrences,
        )
        return PlannedRefs(
            bills = bills,
            accounts = accounts,
            expenses = categories.filterNot { it.id.value == KitFixtureDomain.categoryId("gaji") },
            incomes = categories.filter { it.id.value == KitFixtureDomain.categoryId("gaji") },
            tags = KitFixtureDomain.tags(),
            tagged = emptyMap(),
            uses = emptyMap(),
        )
    }

    fun state(
        rule: PlannedPaymentRule,
        refs: PlannedRefs? = refs(),
        tags: Set<UUID> = emptySet(),
        isNew: Boolean = false,
    ): EditPlannedScreenState = PlannedContent(
        refs = refs,
        rule = rule,
        tags = tags,
        isNew = isNew,
        madeTags = emptySet(),
        draft = null,
        isChanged = false,
        today = KitFixture.Today,
        zone = KitFixture.Zone,
    ).toState()

    /** The form of a new subscription. */
    fun form(
        name: String,
        amount: Double,
        category: String? = "hiburan",
        account: UUID = KitFixtureDomain.accountId("bca"),
        refs: PlannedRefs = refs(),
    ): EditPlannedScreenState = state(
        rule = PlannedPaymentRule(
            id = UUID.nameUUIDFromBytes("new".toByteArray()),
            startDate = BillsFixture.instant(KitFixture.dec(28)),
            intervalN = 1,
            intervalType = IntervalType.MONTH,
            oneTime = false,
            type = com.ivy.base.model.TransactionType.EXPENSE,
            accountId = account,
            amount = amount,
            categoryId = category?.let(KitFixtureDomain::categoryId),
            title = name,
        ),
        refs = refs,
        isNew = true,
    )
}
