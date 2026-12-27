@file:Suppress("ExplicitItLambdaParameter", "DEPRECATION", "MagicNumber", "ArgumentListWrapping")

package com.ivy.ui.testing.kit

import com.ivy.base.model.LoanRecordType
import com.ivy.base.model.TransactionType
import com.ivy.base.time.TimeProvider
import com.ivy.data.db.entity.SavingsGoalEntity
import com.ivy.data.db.entity.TransactionTemplateEntity
import com.ivy.data.model.Account
import com.ivy.data.model.AccountId
import com.ivy.data.model.Category
import com.ivy.data.model.CategoryId
import com.ivy.data.model.ExchangeRate
import com.ivy.data.model.Expense
import com.ivy.data.model.Income
import com.ivy.data.model.IntervalType
import com.ivy.data.model.LoanType
import com.ivy.data.model.PositiveValue
import com.ivy.data.model.Tag
import com.ivy.data.model.TagId
import com.ivy.data.model.Transaction
import com.ivy.data.model.TransactionId
import com.ivy.data.model.TransactionMetadata
import com.ivy.data.model.Transfer
import com.ivy.data.model.primitive.AssetCode
import com.ivy.data.model.primitive.ColorInt
import com.ivy.data.model.primitive.IconAsset
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.data.model.primitive.PositiveDouble
import com.ivy.legacy.datamodel.Budget
import com.ivy.legacy.datamodel.Loan
import com.ivy.legacy.datamodel.LoanRecord
import com.ivy.legacy.datamodel.PlannedPaymentRule
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.util.UUID
import com.ivy.base.legacy.Transaction as LegacyTransaction
import com.ivy.legacy.datamodel.Account as LegacyAccount

/** [KitFixture] in the models of 2.0. The ids stay the same in every run. */
object KitFixtureDomain {
    private val Rupiah = AssetCode.unsafe(KitFixture.Currency)
    private const val Gray = 0xFF77777E.toInt()

    fun accountId(id: String): UUID = uuid("account:$id")
    fun categoryId(id: String): UUID = uuid("category:$id")
    fun billId(bill: FxBill): UUID = uuid("bill:${bill.name}")
    fun loanId(loan: FxLoan): UUID = uuid("loan:${loan.id}")

    /** Version 4 on purpose: `looksLikeFeeId` takes every id that is made from a name for a fee. */
    fun transactionId(tx: FxTx): UUID = UUID(0x4000L, tx.id + 1L)

    fun accounts(): List<Account> = KitFixture.Accounts.mapIndexed { index, it ->
        Account(
            id = AccountId(accountId(it.id)), name = text(it.name), asset = Rupiah, color = ColorInt(it.color.toInt()),
            icon = IconAsset.unsafe(it.icon), includeInBalance = true, orderNum = index.toDouble(),
        )
    }

    fun legacyAccounts(): List<LegacyAccount> = KitFixture.Accounts.mapIndexed { index, it ->
        LegacyAccount(
            id = accountId(it.id), name = it.name, currency = KitFixture.Currency, color = it.color.toInt(),
            icon = it.icon, includeInBalance = true, orderNum = index.toDouble(),
        )
    }

    fun categories(): List<Category> = KitFixture.Categories.mapIndexed { index, it ->
        Category(
            id = CategoryId(categoryId(it.id)), name = text(it.name), color = ColorInt(Gray),
            icon = IconAsset.unsafe(it.icon), orderNum = index.toDouble(),
        )
    }

    fun tags(): List<Tag> = KitFixture.Tags.mapIndexed { index, name ->
        Tag(
            id = TagId(uuid("tag:$name")), name = text(name), description = null, color = ColorInt(Gray), icon = null,
            orderNum = index.toDouble(), creationTimestamp = Instant.EPOCH,
        )
    }

    fun transactions(from: List<FxTx> = KitFixture.December): List<Transaction> = from.map(::transaction)

    fun legacyTransactions(from: List<FxTx> = KitFixture.December): List<LegacyTransaction> = from.map {
        val bill = billOf(it)
        LegacyTransaction(
            id = transactionId(it), accountId = accountId(it.account), toAccountId = it.to?.let(::accountId),
            type = when {
                it.isTransfer -> TransactionType.TRANSFER
                it.amount < 0 -> TransactionType.EXPENSE
                else -> TransactionType.INCOME
            },
            amount = Math.abs(it.amount).toBigDecimal(), title = it.title,
            categoryId = it.category.takeUnless { _ -> it.isTransfer }?.let(::categoryId),
            dateTime = instant(it.date, it.time), recurringRuleId = bill?.let(::billId),
            paidFor = bill?.let { paid -> instant(paid.due) },
        )
    }

    /** Telat and Berikutnya. Not paid yet, so no `dateTime`. */
    fun unpaid(late: Boolean): List<LegacyTransaction> = KitFixture.unpaid(late).map {
        LegacyTransaction(
            id = uuid("due:${it.name}"), accountId = accountId(it.account), type = typeOf(it),
            amount = it.amount.toBigDecimal(), title = it.name, categoryId = categoryId(it.category),
            dueDate = instant(it.due), recurringRuleId = billId(it),
        )
    }

    /** The first payment was [FxBill.before] cycles before December. */
    fun rules(): List<PlannedPaymentRule> = KitFixture.Bills.map {
        val start = when (it.cycle) {
            FxCycle.Once -> it.due
            FxCycle.Month -> it.due.minusMonths(it.before.toLong())
            FxCycle.Year -> it.due.minusYears(it.before.toLong())
        }
        PlannedPaymentRule(
            id = billId(it), startDate = instant(start), oneTime = it.cycle == FxCycle.Once,
            intervalN = if (it.cycle == FxCycle.Once) null else 1,
            intervalType = when (it.cycle) {
                FxCycle.Once -> null
                FxCycle.Month -> IntervalType.MONTH
                FxCycle.Year -> IntervalType.YEAR
            },
            type = typeOf(it), accountId = accountId(it.account), amount = it.amount.toDouble(),
            categoryId = categoryId(it.category), title = it.name,
        )
    }

    fun budgets(): List<Budget> = KitFixture.Budgets.mapIndexed { index, it ->
        Budget(
            id = uuid("budget:${it.category}"), name = it.name, amount = it.limit.toDouble(),
            categoryIdsSerialized = Budget.serialize(listOf(categoryId(it.category))), accountIdsSerialized = null,
            orderId = index.toDouble(), period = IntervalType.MONTH, rolloverSince = null, rolloverBase = 0.0,
        )
    }

    fun loans(): List<Loan> = KitFixture.Loans.mapIndexed { index, it ->
        Loan(
            id = loanId(it), name = it.name, amount = it.amount.toDouble(),
            type = if (it.lent) LoanType.LEND else LoanType.BORROW, color = Gray, orderNum = index.toDouble(),
            accountId = accountId(it.account), note = it.note, dateTime = it.start.atTime(TenOClock),
        )
    }

    fun loanRecords(loan: FxLoan): List<LoanRecord> = loan.payments.mapIndexed { index, it ->
        LoanRecord(
            id = uuid("loan:${loan.id}:$index"), loanId = loanId(loan), amount = it.amount.toDouble(),
            dateTime = instant(it.date, TenOClock), accountId = accountId(loan.account),
            loanRecordType = LoanRecordType.DECREASE,
        )
    }

    /** 2.0 has one goal per account: do not save Dana darurat and Liburan in the same table of 2.0. */
    fun goals(): List<SavingsGoalEntity> = KitFixture.Goals.map {
        SavingsGoalEntity(
            name = it.name, amount = it.target.toDouble(), deadlineEpochDay = it.deadline.toEpochDay(),
            accountId = accountId(it.account),
        )
    }

    fun templates(): List<TransactionTemplateEntity> = KitFixture.Templates.mapIndexed { index, it ->
        TransactionTemplateEntity(
            id = uuid("template:${it.name}"), title = it.name, amount = it.amount.toDouble(),
            type = if (it.to != null) TransactionType.TRANSFER else TransactionType.EXPENSE,
            accountId = accountId(it.account), toAccountId = it.to?.let(::accountId),
            toAmount = it.amount.toDouble().takeIf { _ -> it.to != null },
            categoryId = it.category?.let(::categoryId), orderNum = index.toDouble(),
        )
    }

    /** In 2.0 a rate is how much of the currency one rupiah buys. */
    fun rates(): List<ExchangeRate> = KitFixture.Rates.map {
        ExchangeRate(
            baseCurrency = Rupiah, currency = AssetCode.unsafe(it.code), rate = PositiveDouble.unsafe(1 / it.rupiah),
            manualOverride = false,
        )
    }

    private fun transaction(tx: FxTx): Transaction {
        val id = TransactionId(transactionId(tx))
        val value = PositiveValue(PositiveDouble.unsafe(Math.abs(tx.amount).toDouble()), Rupiah)
        val account = AccountId(accountId(tx.account))
        val category = CategoryId(categoryId(tx.category))
        val time = instant(tx.date, tx.time)
        val bill = billOf(tx)
        val metadata = TransactionMetadata(
            recurringRuleId = bill?.let(::billId), paidForDateTime = bill?.let { instant(it.due) }, loanRecordId = null,
        )
        val to = tx.to
        return when {
            to != null -> Transfer(
                id = id, title = text(tx.title), description = null, category = null, time = time, settled = true,
                metadata = metadata, tags = emptyList(), fromAccount = account, fromValue = value,
                toAccount = AccountId(accountId(to)), toValue = value,
            )

            tx.amount < 0 -> Expense(
                id = id, title = text(tx.title), description = null, category = category, time = time, settled = true,
                metadata = metadata, tags = emptyList(), value = value, account = account,
            )

            else -> Income(
                id = id, title = text(tx.title), description = null, category = category, time = time, settled = true,
                metadata = metadata, tags = emptyList(), value = value, account = account,
            )
        }
    }

    private fun billOf(tx: FxTx): FxBill? =
        KitFixture.Bills.firstOrNull { it.paidBy == tx.title && it.due == tx.date }

    private fun typeOf(bill: FxBill): TransactionType =
        if (bill.income) TransactionType.INCOME else TransactionType.EXPENSE

    private fun text(value: String): NotBlankTrimmedString = NotBlankTrimmedString.unsafe(value)
    private fun uuid(name: String): UUID = UUID.nameUUIDFromBytes(name.toByteArray())
    private fun instant(date: LocalDate, time: LocalTime = LocalTime.NOON): Instant =
        date.atTime(time).atZone(KitFixture.Zone).toInstant()

    private val TenOClock = LocalTime.of(10, 0)
}

/** It is always Kamis, 24 Des 2026, 17.20 in Jakarta. */
object KitClock : TimeProvider {
    override fun getZoneId(): ZoneId = KitFixture.Zone
    override fun utcNow(): Instant = KitFixture.Now.atZone(KitFixture.Zone).toInstant()
    override fun localNow(): LocalDateTime = KitFixture.Now
    override fun localDateNow(): LocalDate = KitFixture.Today
    override fun localTimeNow(): LocalTime = KitFixture.Now.toLocalTime()
}
