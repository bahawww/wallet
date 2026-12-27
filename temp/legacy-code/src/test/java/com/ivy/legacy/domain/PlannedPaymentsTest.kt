package com.ivy.legacy.domain

import com.ivy.base.TestDispatchersProvider
import com.ivy.base.model.TransactionType
import com.ivy.data.DataObserver
import com.ivy.base.time.TimeProvider
import com.ivy.data.db.dao.fake.FakeAccountDao
import com.ivy.data.db.dao.fake.FakePlannedPaymentDao
import com.ivy.data.db.dao.fake.FakeSettingsDao
import com.ivy.data.db.dao.fake.FakeTransactionDao
import com.ivy.data.db.entity.AccountEntity
import com.ivy.data.db.entity.TransactionEntity
import com.ivy.data.model.IntervalType
import com.ivy.data.model.Tag
import com.ivy.data.model.TagId
import com.ivy.data.model.TransactionId
import com.ivy.data.model.feeId
import com.ivy.data.model.primitive.AssociationId
import com.ivy.data.model.primitive.ColorInt
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.data.repository.AccountRepository
import com.ivy.data.repository.CurrencyRepository
import com.ivy.data.repository.TagRepository
import com.ivy.data.repository.TransactionRepository
import com.ivy.data.repository.fake.fakeRepositoryMemoFactory
import com.ivy.data.repository.mapper.AccountMapper
import com.ivy.data.repository.mapper.TransactionMapper
import com.ivy.legacy.datamodel.PlannedPaymentRule
import com.ivy.legacy.datamodel.temp.toLegacyDomain
import com.ivy.wallet.android.notification.NotificationService
import com.ivy.wallet.domain.action.account.AccTrnsAct
import com.ivy.wallet.domain.deprecated.logic.PlannedPaymentsGenerator
import com.ivy.wallet.domain.deprecated.logic.PlannedPaymentsLogic
import com.ivy.wallet.domain.pure.data.ClosedTimeRange
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.UUID
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test

class PlannedPaymentsTest {
    private val jakarta = ZoneId.of("Asia/Jakarta")
    private val account = AccountEntity(name = "Bank", currency = "USD", color = 0)
    private val savings = AccountEntity(name = "Savings", currency = "USD", color = 0)

    private val timeProvider = mockk<TimeProvider> {
        every { getZoneId() } returns jakarta
        every { utcNow() } returns NOW
        every { localDateNow() } returns LocalDate.parse("2026-12-23")
    }
    private val accountDao = FakeAccountDao()
    private val transactionDao = FakeTransactionDao()
    private val settingsDao = FakeSettingsDao()
    private val ruleDao = FakePlannedPaymentDao()
    private val notifications = mockk<NotificationService>(relaxed = true)

    private val mapper = TransactionMapper(
        AccountRepository(
            mapper = AccountMapper(CurrencyRepository(settingsDao, settingsDao, TestDispatchersProvider)),
            accountDao = accountDao,
            writeAccountDao = accountDao,
            dispatchersProvider = TestDispatchersProvider,
            memoFactory = fakeRepositoryMemoFactory(),
        )
    )
    private val repository = TransactionRepository(
        mapper = mapper,
        transactionDao = transactionDao,
        writeTransactionDao = transactionDao,
        dispatchersProvider = TestDispatchersProvider,
        tagRepository = mockk(relaxed = true),
    )
    private val dataObserver = DataObserver()
    private val tags = mockk<TagRepository>(relaxed = true)
    private val generator = PlannedPaymentsGenerator(
        mapper,
        repository,
        timeProvider,
        notifications,
        transactionDao,
        dataObserver,
    )
    private val logic = PlannedPaymentsLogic(
        plannedPaymentRuleDao = ruleDao,
        transactionDao = transactionDao,
        settingsDao = settingsDao,
        exchangeRatesLogic = mockk(),
        accountDao = accountDao,
        transactionMapper = mapper,
        plannedPaymentRuleWriter = ruleDao,
        transactionRepository = repository,
        timeProvider = timeProvider,
        notificationService = notifications,
        plannedPaymentsGenerator = generator,
        tagRepository = tags,
        dataObserver = dataObserver,
    )

    @Before
    fun setup() = runBlocking {
        accountDao.saveMany(listOf(account, savings))
    }

    private fun local(date: String, time: String = "00:30"): Instant =
        LocalDateTime.parse("${date}T$time").atZone(jakarta).toInstant()

    private fun rule(start: Instant, type: IntervalType = IntervalType.MONTH) = PlannedPaymentRule(
        startDate = start,
        intervalN = 1,
        intervalType = type,
        oneTime = false,
        type = TransactionType.EXPENSE,
        accountId = account.id,
        amount = 10.0,
    )

    private suspend fun dueDates(): List<LocalDate> = transactionDao.findAll()
        .mapNotNull { it.dueDate }.sorted().map { it.atZone(jakarta).toLocalDate() }

    private fun dates(vararg values: String) = values.map(LocalDate::parse)

    @Test
    fun `monthly payment on the 31st is due on the last local day of every month`() = runTest {
        generator.generate(rule(start = local("2027-01-31")))

        dueDates().take(5) shouldBe
            dates("2027-01-31", "2027-02-28", "2027-03-31", "2027-04-30", "2027-05-31")
    }

    @Test
    fun `moving the start date past the paid payments doesn't skip new ones`() = runTest {
        val old = rule(start = local("2026-01-10"))
        listOf("2026-01-10", "2026-02-10", "2026-03-10").forEach { transactionDao.save(paid(old, local(it))) }

        generator.generate(old.copy(startDate = local("2026-12-25")))

        dueDates().take(2) shouldBe dates("2026-12-25", "2027-01-25")
    }

    @Test
    fun `editing a rule doesn't generate its paid payments again`() = runTest {
        val rule = rule(start = local("2026-01-10"))
        listOf("2026-01-10", "2026-02-10").forEach { transactionDao.save(paid(rule, local(it))) }

        generator.generate(rule.copy(startDate = local("2026-01-11")))

        dueDates().first() shouldBe LocalDate.parse("2026-03-11")
    }

    @Test
    fun `editing a rule keeps the older payments that were not paid`() = runTest {
        val rule = rule(start = local("2026-01-10"))
        listOf("2026-01-10", "2026-04-10").forEach { transactionDao.save(paid(rule, local(it))) }

        generator.generate(rule)

        dueDates().take(3) shouldBe dates("2026-02-10", "2026-03-10", "2026-05-10")
    }

    @Test
    fun `editing a rule that started years ago keeps its open payments`() = runTest {
        val rule = rule(start = local("2022-01-10"))
        val open = LocalDate.parse("2026-05-10")
        generateSequence(LocalDate.parse("2022-01-10")) { it.plusMonths(1) }
            .takeWhile { it <= LocalDate.parse("2026-12-10") }
            .filter { it != open }
            .forEach { transactionDao.save(paid(rule, local(it.toString()))) }

        generator.generate(rule)

        dueDates().take(2) shouldBe listOf(open, LocalDate.parse("2027-01-10"))
    }

    @Test
    fun `editing a rule doesn't bring back a skipped payment`() = runTest {
        val rule = rule(start = local("2026-12-10"))
        generator.generate(rule)
        skip("2027-01-10")

        // The second edit must remember the skip as well
        repeat(2) { generator.generate(rule.copy(amount = 20.0, startDate = local("2026-12-10", "09:00"))) }

        dueDates().take(3) shouldBe dates("2026-12-10", "2027-02-10", "2027-03-10")
        transactionDao.findAll().all { it.amount == 20.0 } shouldBe true
    }

    @Test
    fun `a skipped payment doesn't hide the payments of a changed schedule`() = runTest {
        val rule = rule(start = local("2026-12-10"))
        generator.generate(rule)
        skip("2026-12-10")

        generator.generate(rule.copy(startDate = local("2026-12-25"), intervalType = IntervalType.WEEK))

        dueDates().take(2) shouldBe dates("2026-12-25", "2027-01-01")
    }

    @Test
    fun `topping up doesn't bring back the skipped last payment`() = runTest {
        val rule = rule(start = NOW, type = IntervalType.DAY)
        generator.generate(rule)
        val last = dueDates().last()
        skip(last.toString())

        generator.topUp(rule)

        dueDates().takeLast(2) shouldBe listOf(last.minusDays(1), last.plusDays(1))
    }

    @Test
    fun `a daily payment continues after its first payments are used up`() = runTest {
        val rule = rule(start = NOW, type = IntervalType.DAY)
        generator.generate(rule)
        val generated = transactionDao.findAll().sortedBy { it.dueDate }
        generated.dropLast(1).forEach { transactionDao.deleteById(it.id) }

        repeat(2) { generator.topUp(rule) }

        val dates = dueDates()
        dates.size shouldBe 72
        dates.zipWithNext().all { (a, b) -> a.plusDays(1) == b } shouldBe true
    }

    @Test
    fun `paying one payment remembers the date it was paid for`() = runTest {
        val planned = planned().also { transactionDao.save(it) }

        logic.payOrGet(repository.findById(TransactionId(planned.id))!!) {}

        transactionDao.findById(planned.id)!!.paidForDateTime shouldBe planned.dueDate
    }

    @Test
    fun `paying many payments settles all of them`() = runTest {
        val planned = planned().also { transactionDao.save(it) }

        logic.payOrGet(listOf(repository.findById(TransactionId(planned.id))!!)) {}

        with(transactionDao.findById(planned.id)!!) {
            (dateTime != null) shouldBe true
            dueDate shouldBe null
        }
    }

    @Test
    fun `skipping many payments deletes them`() = runTest {
        val planned = planned().also { transactionDao.save(it) }

        logic.payOrGet(listOf(repository.findById(TransactionId(planned.id))!!), skipTransaction = true) {}

        transactionDao.findAll() shouldBe emptyList()
    }

    @Test
    fun `paying many legacy payments settles all of them`() = runTest {
        val planned = planned().also { transactionDao.save(it) }

        logic.payOrGetLegacy(listOf(planned.toLegacyDomain())) {}

        with(transactionDao.findById(planned.id)!!) {
            dateTime shouldBe NOW
            dueDate shouldBe null
            paidForDateTime shouldBe planned.dueDate
        }
    }

    @Test
    fun `paying or skipping a bill dismisses its notification`() = runTest {
        val bills = List(5) { planned() }.onEach { transactionDao.save(it) }
        suspend fun domain(n: Int) = repository.findById(TransactionId(bills[n].id))!!

        logic.payOrGet(domain(0)) {}
        logic.payOrGet(listOf(domain(1)), skipTransaction = true) {}
        logic.payOrGetLegacy(bills[2].toLegacyDomain()) {}
        logic.payOrGetLegacy(listOf(bills[3].toLegacyDomain())) {}
        logic.skip(TransactionId(bills[4].id))

        bills.forEach { verify { notifications.dismissNotification(it.id.hashCode()) } }
    }

    @Test
    fun `deleting an account dismisses the notifications of its bills`() = runTest {
        val bill = planned().also { transactionDao.save(it) }
        val transferIn = planned().copy(
            accountId = savings.id,
            type = TransactionType.TRANSFER,
            toAccountId = account.id,
        ).also { transactionDao.save(it) }

        logic.dismissRemindersOfAccount(account.id)

        verify { notifications.dismissNotification(bill.id.hashCode()) }
        verify { notifications.dismissNotification(transferIn.id.hashCode()) }
    }

    @Test
    fun `deleting a rule deletes the fee of an open payment`() = runTest {
        val rule = rule(start = NOW)
        val open = planned().copy(recurringRuleId = rule.id)
        val fee = paid(rule, NOW).copy(
            id = TransactionId(open.id).feeId().value,
            dateTime = NOW,
            recurringRuleId = null,
        )
        transactionDao.saveMany(listOf(open, fee))

        generator.deleteUnpaid(rule.id)

        transactionDao.findAll() shouldBe emptyList()
    }

    @Test
    fun `editing or deleting a rule dismisses the notifications of its open payments`() = runTest {
        val rule = rule(start = NOW)
        val edited = planned().copy(recurringRuleId = rule.id).also { transactionDao.save(it) }

        generator.generate(rule)
        val deleted = transactionDao.findAll().first()
        generator.deleteUnpaid(rule.id)

        transactionDao.findAll() shouldBe emptyList()
        verify { notifications.dismissNotification(edited.id.hashCode()) }
        verify { notifications.dismissNotification(deleted.id.hashCode()) }
    }

    @Test
    fun `account history mixes incoming transfers by time`() = runTest {
        val expense = paid(rule(NOW), NOW).copy(dateTime = NOW, recurringRuleId = null)
        val transferIn = TransactionEntity(
            accountId = savings.id,
            type = TransactionType.TRANSFER,
            amount = 5.0,
            toAccountId = account.id,
            dateTime = NOW.plusSeconds(60),
        )
        transactionDao.saveMany(listOf(expense, transferIn))

        val history = AccTrnsAct(repository)(
            AccTrnsAct.Input(account.id, ClosedTimeRange.to(NOW.plusSeconds(120)))
        )

        history.map { it.id.value } shouldBe listOf(transferIn.id, expense.id)
    }

    @Test
    fun `a new schedule doesn't count the payments for the days before it`() = runTest {
        val rule = rule(start = local("2027-01-10"))
        transactionDao.save(paid(rule, local("2026-12-28")))

        generator.generate(rule)
        dueDates().first() shouldBe LocalDate.parse("2027-02-10")

        generator.generate(rule, fresh = true)
        dueDates().first() shouldBe LocalDate.parse("2027-01-10")
    }

    @Test
    fun `a new schedule forgets the skips from its start date on`() = runTest {
        val rule = rule(start = local("2026-12-10"))
        generator.generate(rule)
        skip("2026-12-10")
        skip("2027-02-10")

        generator.generate(rule.copy(startDate = local("2027-02-10")), fresh = true)

        dueDates().take(2) shouldBe dates("2027-02-10", "2027-03-10")
        transactionDao.findByIsSyncedAndIsDeleted(synced = false, deleted = true)
            .map { it.paidForDateTime } shouldBe listOf(local("2026-12-10"))
    }

    @Test
    fun `a stopped rule keeps what was paid and nothing else`() = runTest {
        val rule = rule(start = local("2026-11-10")).also { ruleDao.save(it.toEntity()) }
        val paid = paid(rule, local("2026-11-10")).also { transactionDao.save(it) }
        generator.generate(rule)

        logic.stop(rule.id)

        transactionDao.findAll().map { it.id } shouldBe listOf(paid.id)
        ruleDao.findById(rule.id) shouldBe null
        ruleDao.findStopped().map { it.id } shouldBe listOf(rule.id)
    }

    @Test
    fun `stopping a one-time rule deletes it`() = runTest {
        val rule = rule(start = NOW).copy(oneTime = true).also { ruleDao.save(it.toEntity()) }
        generator.generate(rule)

        logic.stop(rule.id)

        ruleDao.findAnyById(rule.id) shouldBe null
        transactionDao.findAll() shouldBe emptyList()
    }

    @Test
    fun `a resumed rule goes on from today without the payments of the pause`() = runTest {
        val rule = rule(start = local("2026-09-10", "09:00")).copy(isDeleted = true)
        ruleDao.save(rule.toEntity())

        logic.resume(rule.id)

        ruleDao.findById(rule.id)!!.startDate shouldBe local("2027-01-10", "09:00")
        dueDates().first() shouldBe LocalDate.parse("2027-01-10")
    }

    @Test
    fun `resuming a rule of the 31st in a shorter month keeps the 31st`() = runTest {
        every { timeProvider.utcNow() } returns local("2027-02-05")
        every { timeProvider.localDateNow() } returns LocalDate.parse("2027-02-05")
        val rule = rule(start = local("2026-10-31")).copy(isDeleted = true)
        ruleDao.save(rule.toEntity())

        logic.resume(rule.id)

        ruleDao.findById(rule.id)!!.startDate shouldBe local("2027-01-31")
        dueDates().take(3) shouldBe dates("2027-02-28", "2027-03-31", "2027-04-30")
    }

    @Test
    fun `resuming a rule that runs changes nothing`() = runTest {
        val rule = rule(start = local("2026-09-10")).also { ruleDao.save(it.toEntity()) }

        logic.resume(rule.id)

        ruleDao.findById(rule.id)!!.startDate shouldBe local("2026-09-10")
        transactionDao.findAll() shouldBe emptyList()
    }

    @Test
    fun `a deleted rule keeps what was paid and loses its tags`() = runTest {
        val rule = rule(start = local("2026-11-10")).also { ruleDao.save(it.toEntity()) }
        val paid = paid(rule, local("2026-11-10")).also { transactionDao.save(it) }
        generator.generate(rule)
        val tag = Tag(
            id = TagId(UUID.randomUUID()),
            name = NotBlankTrimmedString.unsafe("Home"),
            description = null,
            color = ColorInt(0),
            icon = null,
            orderNum = 0.0,
            creationTimestamp = NOW,
        )
        coEvery { tags.findByAssociatedId(AssociationId(rule.id)) } returns listOf(tag)

        logic.delete(rule.id)

        transactionDao.findAll().map { it.id } shouldBe listOf(paid.id)
        ruleDao.findAnyById(rule.id) shouldBe null
        coVerify { tags.removeTagAssociation(AssociationId(rule.id), tag.id) }
    }

    private suspend fun skip(date: String) {
        val planned = transactionDao.findAll()
            .single { it.dueDate?.atZone(jakarta)?.toLocalDate() == LocalDate.parse(date) }
        logic.payOrGet(repository.findById(TransactionId(planned.id))!!, skipTransaction = true) {}
    }

    private fun planned() = TransactionEntity(
        accountId = account.id,
        type = TransactionType.EXPENSE,
        amount = 10.0,
        dueDate = local("2026-12-01"),
        recurringRuleId = UUID.randomUUID(),
    )

    private fun paid(rule: PlannedPaymentRule, paidFor: Instant) = TransactionEntity(
        accountId = account.id,
        type = TransactionType.EXPENSE,
        amount = 10.0,
        dateTime = paidFor,
        paidForDateTime = paidFor,
        recurringRuleId = rule.id,
    )

    private companion object {
        val NOW: Instant = Instant.parse("2026-12-23T05:00:00Z")
    }
}
