package com.ivy.domain.usecase.goal

import com.ivy.base.model.TransactionType
import com.ivy.data.db.entity.SavingsGoalEntity
import com.ivy.data.model.Account
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.domain.usecase.UtcTime
import com.ivy.domain.usecase.WalletWorld
import com.ivy.domain.usecase.account
import com.ivy.domain.usecase.now
import com.ivy.domain.usecase.timeProvider
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.math.BigDecimal
import java.util.UUID

class GoalsUseCaseTest {
    private val world = WalletWorld()
    private val poor = account("A", "IDR")
    private val rich = account("B", "IDR")
    private val owing = account("C", "IDR")
    private val useCase = GoalsUseCase(
        goalDao = world.goalDao,
        goalWriter = world.goalDao,
        transactionRepository = world.transactions,
        timeProvider = timeProvider(),
        timeConverter = UtcTime,
    )

    @Test
    fun `a goal of 2_0 starts with the balance of its account, once`() = runTest {
        world.add(poor, rich, owing)
        world.openingBalance.setBalance(poor, BigDecimal(2_000_000), title)
        world.entry(rich, 8_000_000.0, TransactionType.INCOME)
        world.entry(owing, 5_000.0)
        // Not paid and in the future: not there yet
        world.transactionDao.save(
            world.entry(poor, 1.0).copy(dateTime = null, dueDate = now)
        )
        world.entry(poor, 3.0, time = now.plusSeconds(86_400))
        world.goalDao.saveMany(
            listOf(
                goal("Motor", 6_000_000.0, poor),
                goal("laptop", 5_000_000.0, rich),
                goal("Rumah", 9_000_000.0, owing),
                goal("Zoo", 100.0, poor).copy(saved = 7.0, orderNum = 4),
            )
        )

        useCase.fillOldGoals()

        val filled = world.goalDao.findAll().associate { it.name to (it.saved to it.orderNum) }
        filled shouldBe mapOf(
            "laptop" to (5_000_000.0 to 5),
            "Motor" to (2_000_000.0 to 6),
            "Rumah" to (0.0 to 7),
            "Zoo" to (7.0 to 4),
        )

        world.entry(poor, 1_000.0)
        useCase.fillOldGoals()
        world.goalDao.findAll().associate { it.name to (it.saved to it.orderNum) } shouldBe filled
    }

    private val title = NotBlankTrimmedString.unsafe("Saldo awal")

    private fun goal(name: String, amount: Double, account: Account) =
        SavingsGoalEntity(name, amount, accountId = account.id.value, id = UUID.randomUUID())
}
