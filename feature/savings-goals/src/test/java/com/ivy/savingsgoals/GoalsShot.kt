package com.ivy.savingsgoals

import com.google.testing.junit.testparameterinjector.TestParameter
import com.google.testing.junit.testparameterinjector.TestParameterInjector
import com.ivy.data.db.entity.SavingsGoalEntity
import com.ivy.ui.kit.frame.KitTab
import com.ivy.ui.testing.kit.KitFixtureStates
import com.ivy.ui.testing.kit.KitFrame
import com.ivy.ui.testing.kit.KitOpen
import com.ivy.ui.testing.kit.KitShot
import com.ivy.ui.testing.kit.floatingOn
import kotlinx.collections.immutable.ImmutableList
import org.junit.Test
import org.junit.runner.RunWith
import java.time.YearMonth

@RunWith(TestParameterInjector::class)
class GoalsShot : KitShot() {

    private fun list(
        picture: String,
        frame: KitFrame,
        data: GoalsData?,
        open: KitOpen = KitOpen(),
        height: Int = frame.height,
    ): Unit = shot(
        picture = picture,
        frame = frame,
        floating = floatingOn(KitTab.More),
        open = open,
        height = height,
    ) {
        SavingsGoalsPage(data = data, onBack = {}, onOpen = {}, onNew = {})
    }

    private fun one(
        picture: String,
        frame: KitFrame,
        goals: ImmutableList<SavingsGoalEntity> = GoalsFixture.Usual,
        index: Int = 0,
        opened: GoalSheet = GoalSheet.None,
        start: MoneyStart = MoneyStart(isTaking = false, amount = 0.0),
        open: KitOpen = KitOpen(),
        fontScale: Float = frame.fontScale,
    ): Unit = shot(picture = picture, frame = frame, open = open, fontScale = fontScale) {
        GoalDetailsPage(
            data = GoalsFixture.data(goals),
            goal = goals[index],
            actions = GoalActions(
                back = {},
                change = {},
                delete = {},
                taken = { _, _ -> },
                transfer = { _, _, _ -> },
            ),
            opened = opened,
            start = start,
        )
    }

    private val mixed = GoalsFixture.goals(KitFixtureStates.MixedGoals)

    @Test
    fun goals(@TestParameter("L", "D", "K") frame: KitFrame): Unit =
        list("goals", frame, GoalsFixture.data())

    @Test
    fun single(): Unit = list(
        "goals-satu",
        KitFrame.L,
        GoalsFixture.data(GoalsFixture.goals(KitFixtureStates.OneGoal))
    )

    @Test
    fun two(): Unit = list(
        "goals-dua",
        KitFrame.L,
        GoalsFixture.data(GoalsFixture.goals(KitFixtureStates.TwoGoals))
    )

    @Test
    fun mixedGoals(@TestParameter("L", "D") frame: KitFrame): Unit =
        list("goals-campur", frame, GoalsFixture.data(mixed), height = 1000)

    @Test
    fun short(): Unit = list(
        "goals-kurang",
        KitFrame.L,
        GoalsFixture.data(GoalsFixture.goals(KitFixtureStates.ShortGoals))
    )

    @Test
    fun hidden(@TestParameter("L", "D") frame: KitFrame): Unit =
        list("goals-hide", frame, GoalsFixture.data(), KitOpen(hidesAmounts = true))

    @Test
    fun empty(@TestParameter("L", "D") frame: KitFrame): Unit =
        list("goals-kosong", frame, GoalsFixture.data(GoalsFixture.goals(emptyList())))

    @Test
    fun loading(): Unit = list("goals-muat", KitFrame.L, data = null)

    @Test
    fun detail(@TestParameter("L", "D", "K") frame: KitFrame): Unit = one("satu-goal", frame)

    @Test
    fun largeFont(): Unit = one("satu-goal-huruf160", KitFrame.L, fontScale = 1.6f)

    @Test
    fun full(@TestParameter("L", "D", "K") frame: KitFrame): Unit =
        one("satu-goal-penuh", frame, mixed)

    @Test
    fun over(): Unit = one(
        "satu-goal-lebih",
        KitFrame.L,
        GoalsFixture.goals(KitFixtureStates.MoreThanEnough)
    )

    @Test
    fun late(): Unit = one("satu-goal-lewat", KitFrame.L, mixed, index = 1)

    @Test
    fun noDeadline(): Unit = one("satu-goal-tanpa-deadline", KitFrame.L, mixed, index = 2)

    @Test
    fun bigNumbers(): Unit = one("satu-goal-besar", KitFrame.K, mixed, index = 3)

    @Test
    fun hiddenDetail(): Unit =
        one("satu-goal-hide", KitFrame.L, open = KitOpen(hidesAmounts = true))

    @Test
    fun shortBalance(): Unit = one(
        "satu-goal-saldo-kurang",
        KitFrame.L,
        GoalsFixture.goals(KitFixtureStates.ShortGoals.take(1))
    )

    @Test
    fun saving(@TestParameter("L", "D", "K") frame: KitFrame): Unit =
        one("satu-goal-nabung", frame, opened = GoalSheet.Money)

    @Test
    fun savingTooMuch(): Unit = one(
        "satu-goal-nabung-lebih",
        KitFrame.L,
        opened = GoalSheet.Money,
        start = MoneyStart(isTaking = false, amount = 900_000.0),
    )

    @Test
    fun nothingFree(): Unit = one(
        "satu-goal-nabung-habis",
        KitFrame.L,
        GoalsFixture.goals(KitFixtureStates.NothingFree),
        opened = GoalSheet.Money,
    )

    @Test
    fun taking(): Unit = one(
        "satu-goal-ambil",
        KitFrame.L,
        index = 2,
        opened = GoalSheet.Money,
        start = MoneyStart(isTaking = true, amount = 0.0),
    )

    @Test
    fun takingTooMuch(): Unit = one(
        "satu-goal-ambil-lebih",
        KitFrame.L,
        index = 2,
        opened = GoalSheet.Money,
        start = MoneyStart(isTaking = true, amount = 300_000.0),
    )

    @Test
    fun months(@TestParameter("L", "D") frame: KitFrame): Unit =
        one("satu-goal-bulan", frame, opened = GoalSheet.Deadline)

    @Test
    fun rename(): Unit = one("satu-goal-nama", KitFrame.L, opened = GoalSheet.Name)

    @Test
    fun delete(): Unit = one("satu-goal-hapus", KitFrame.L, opened = GoalSheet.Delete)

    @Test
    fun newGoal(@TestParameter("L", "D", "K") frame: KitFrame): Unit =
        shot(picture = "goal-baru", frame = frame) {
            NewGoalPage(
                data = GoalsFixture.data(),
                picked = GoalsFixture.Accounts[1].id.toString(),
                onPick = {},
                onNewAccount = {},
                onBack = {},
                onSave = {},
                initialName = "Sepeda",
                initialTarget = 3_500_000.0,
                initialDeadline = YearMonth.of(2027, 7),
            )
        }

    @Test
    fun emptyForm(): Unit = shot(picture = "goal-baru-kosong", frame = KitFrame.L) {
        NewGoalPage(
            data = GoalsFixture.data(),
            picked = null,
            onPick = {},
            onNewAccount = {},
            onBack = {},
            onSave = {},
        )
    }
}
