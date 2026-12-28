package com.ivy.savingsgoals

import com.ivy.data.db.entity.SavingsGoalEntity
import com.ivy.ui.kit.model.AccountUi
import com.ivy.ui.testing.kit.FxJar
import com.ivy.ui.testing.kit.KitFixture
import com.ivy.ui.testing.kit.KitFixtureDomain
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toImmutableList
import java.math.BigDecimal
import java.util.UUID

/** The goals of the pictures. */
internal object GoalsFixture {
    val Accounts: ImmutableList<AccountUi> = KitFixture.Accounts.map { account ->
        AccountUi(
            id = KitFixtureDomain.accountId(account.id),
            name = account.name,
            currency = "IDR",
            color = account.color.toInt(),
            icon = account.icon,
            balance = account.balance.toDouble(),
            converted = account.balance.toDouble(),
        )
    }.toImmutableList()

    val Usual: ImmutableList<SavingsGoalEntity> = KitFixture.Goals.mapIndexed { index, fx ->
        goal(index + 1, fx.name, fx.account, fx.target, fx.saved).copy(
            deadlineEpochDay = fx.deadline.toEpochDay()
        )
    }.toImmutableList()

    fun goals(jars: List<FxJar>): ImmutableList<SavingsGoalEntity> =
        jars.mapIndexed { index, jar ->
            goal(index + 1, jar.name, jar.account, jar.target, jar.saved).copy(
                deadlineEpochDay = jar.deadline?.toEpochDay()
            )
        }.toImmutableList()

    private fun goal(
        slot: Int,
        name: String,
        account: String,
        target: Long,
        saved: Long,
    ): SavingsGoalEntity = SavingsGoalEntity(
        name = name,
        amount = target.toDouble(),
        accountId = KitFixtureDomain.accountId(account),
        id = UUID(0L, slot.toLong()),
        saved = saved.toDouble(),
        orderNum = slot,
    )

    fun data(
        goals: ImmutableList<SavingsGoalEntity> = Usual,
        accounts: ImmutableList<AccountUi> = Accounts,
    ): GoalsData = GoalsData(
        goals = goals,
        accounts = accounts,
        base = "IDR",
        rates = persistentMapOf("IDR" to BigDecimal.ONE),
    )
}
