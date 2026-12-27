package com.ivy.legacy.domain

import com.ivy.base.legacy.SharedPrefs
import com.ivy.base.model.TransactionType
import com.ivy.data.db.DatabaseTransaction
import com.ivy.data.db.dao.write.WritePlannedPaymentRuleDao
import com.ivy.data.db.dao.write.WriteSavingsGoalDao
import com.ivy.data.db.dao.write.WriteTransactionTemplateDao
import com.ivy.data.model.AccountId
import com.ivy.data.model.TransactionId
import com.ivy.data.model.feeId
import com.ivy.data.model.openingId
import com.ivy.legacy.domain.action.account.DeleteAccountUseCase
import io.kotest.matchers.shouldBe
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Test

class DeleteAccountUseCaseTest {
    private val fixture = LedgerFixture()
    private val ruleWriter = mockk<WritePlannedPaymentRuleDao>(relaxed = true)
    private val goalWriter = mockk<WriteSavingsGoalDao>(relaxed = true)
    private val templateWriter = mockk<WriteTransactionTemplateDao>(relaxed = true)

    private val deleteAccount = DeleteAccountUseCase(
        databaseTransaction = DatabaseTransaction { it() },
        accountRepository = fixture.accountRepository,
        accountWriter = fixture.accountDao,
        transactionRepository = fixture.transactionRepository,
        transactionDao = fixture.transactionDao,
        transactionMapper = fixture.transactionMapper,
        ruleWriter = ruleWriter,
        goalWriter = goalWriter,
        templateWriter = templateWriter,
        openingBalance = fixture.openingBalance,
        plannedPaymentsLogic = mockk(relaxed = true),
        sharedPrefs = fixture.sharedPrefs,
        dataObserver = fixture.dataObserver,
        timeProvider = fixture.timeProvider,
        timeConverter = fixture.timeConverter,
        context = fixture.context,
    )

    private suspend fun balanceOfSavings(): Double = fixture.transactionDao.findAll().sumOf {
        when {
            it.dateTime == null || it.dateTime!! > fixture.local("2026-12-23T23:59") -> 0.0
            it.type == TransactionType.TRANSFER -> when (fixture.savings.id) {
                it.toAccountId -> it.toAmount ?: it.amount
                it.accountId -> -it.amount
                else -> 0.0
            }

            it.accountId != fixture.savings.id -> 0.0
            it.type == TransactionType.INCOME -> it.amount
            else -> -it.amount
        }
    }

    @Test
    fun `the balance of the other account does not change`() = runTest {
        fixture.prepare()
        val withFee = fixture.entry(20.0, TransactionType.TRANSFER, fixture.savings, fixture.bank)
        fixture.transactionDao.saveMany(
            listOf(
                fixture.opening(500.0, fixture.savings),
                fixture.opening(100.0),
                fixture.entry(50.0, TransactionType.TRANSFER, fixture.bank, fixture.savings),
                withFee,
                // The fee of the transfer is an expense of the other account
                fixture.entry(2.0, account = fixture.savings, id = TransactionId(withFee.id).feeId().value),
                fixture.entry(
                    8.0,
                    TransactionType.TRANSFER,
                    fixture.bank,
                    fixture.savings,
                    time = "2026-12-30T10:00",
                ),
            )
        )
        val before = balanceOfSavings()

        deleteAccount(AccountId(fixture.bank.id))

        balanceOfSavings() shouldBe before
        fixture.transactionDao.findAll().map { it.id } shouldBe
            listOf(openingId(AccountId(fixture.savings.id)).value)
        fixture.accountRepository.findAll().map { it.id.value } shouldBe listOf(fixture.savings.id)
        coVerify {
            ruleWriter.deletedByAccountId(fixture.bank.id)
            goalWriter.deleteByAccountId(fixture.bank.id)
            templateWriter.deleteAllByAccountId(fixture.bank.id)
        }
    }

    @Test
    fun `the settings of the deleted account are forgotten`() = runTest {
        fixture.prepare()
        val type = SharedPrefs.ACCOUNT_TYPE_PREFIX + fixture.bank.id
        fixture.sharedPrefs.putString(type, "BANK")
        fixture.sharedPrefs.putString(
            SharedPrefs.ACCOUNTS_WITHOUT_BALANCE,
            "${fixture.bank.id},${fixture.savings.id}",
        )

        deleteAccount(AccountId(fixture.bank.id))

        fixture.sharedPrefs.getString(type, null) shouldBe null
        fixture.sharedPrefs.getString(SharedPrefs.ACCOUNTS_WITHOUT_BALANCE, null) shouldBe
            fixture.savings.id.toString()
    }
}
