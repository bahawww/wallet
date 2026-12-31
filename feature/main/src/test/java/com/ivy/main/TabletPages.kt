@file:Suppress("MagicNumber", "TooManyFunctions", "LongMethod")

package com.ivy.main

import com.ivy.base.model.TransactionType
import com.ivy.budgets.BudgetDetailsState
import com.ivy.budgets.BudgetScreenState
import com.ivy.budgets.model.BudgetGroup
import com.ivy.budgets.model.DisplayBudget
import com.ivy.budgets.periodBudget
import com.ivy.data.model.AccountId
import com.ivy.data.model.Category
import com.ivy.data.model.CategoryId
import com.ivy.data.model.Expense
import com.ivy.data.model.Income
import com.ivy.data.model.PositiveValue
import com.ivy.data.model.Transaction
import com.ivy.data.model.TransactionId
import com.ivy.data.model.TransactionMetadata
import com.ivy.data.model.primitive.AssetCode
import com.ivy.data.model.primitive.ColorInt
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.data.model.primitive.PositiveDouble
import com.ivy.domain.money.DayRange
import com.ivy.domain.money.InsightFilter
import com.ivy.domain.money.MoneyContext
import com.ivy.domain.money.PeriodRules
import com.ivy.domain.money.happened
import com.ivy.domain.money.matching
import com.ivy.home.HomeState
import com.ivy.legacy.data.model.FromToTimeRange
import com.ivy.legacy.data.model.Month
import com.ivy.legacy.data.model.TimePeriod
import com.ivy.legacy.datamodel.Budget
import com.ivy.legacy.incrementDate
import com.ivy.legacy.ui.kit.kitInterval
import com.ivy.legacy.ui.kit.toDays
import com.ivy.legacy.ui.kit.toUi
import com.ivy.navigation.TransactionsScreen
import com.ivy.piechart.CategoriesData
import com.ivy.piechart.CategoriesPageState
import com.ivy.piechart.CategoryAmount
import com.ivy.piechart.CategoryTotals
import com.ivy.piechart.lines
import com.ivy.piechart.shownWith
import com.ivy.piechart.toChart
import com.ivy.planned.edit.EditPlannedScreenState
import com.ivy.planned.edit.PlannedContent
import com.ivy.planned.edit.PlannedRefs
import com.ivy.planned.edit.toState
import com.ivy.planned.list.BillsData
import com.ivy.planned.list.PlannedPaymentsScreenState
import com.ivy.planned.list.month
import com.ivy.reports.ReportData
import com.ivy.reports.ReportFilter
import com.ivy.reports.ReportNames
import com.ivy.reports.ReportScreenState
import com.ivy.reports.ReportShape
import com.ivy.reports.hasSeveralMonths
import com.ivy.reports.report
import com.ivy.reports.toDraft
import com.ivy.reports.toTransactionFilter
import com.ivy.reports.with
import com.ivy.settings.AutoBackupValue
import com.ivy.settings.BackupValue
import com.ivy.settings.MoreState
import com.ivy.settings.NextBill
import com.ivy.settings.SettingsState
import com.ivy.settings.notifications.NotificationAccess
import com.ivy.settings.notifications.NotificationsState
import com.ivy.transactions.PageData
import com.ivy.transactions.TransactionsState
import com.ivy.transactions.page
import com.ivy.trends.DayContent
import com.ivy.trends.DayState
import com.ivy.trends.TrendsCalculator
import com.ivy.trends.TrendsContent
import com.ivy.trends.TrendsRange
import com.ivy.trends.TrendsSheet
import com.ivy.trends.TrendsState
import com.ivy.ui.kit.filter.FilterChoices
import com.ivy.ui.kit.filter.tidied
import com.ivy.ui.kit.model.AccountUi
import com.ivy.ui.kit.model.CategoryUi
import com.ivy.ui.kit.model.DayUi
import com.ivy.ui.kit.model.KitInterval
import com.ivy.ui.kit.model.KitPeriod
import com.ivy.ui.kit.model.KitUnit
import com.ivy.ui.testing.kit.FxBill
import com.ivy.ui.testing.kit.FxCycle
import com.ivy.ui.testing.kit.FxEnvelope
import com.ivy.ui.testing.kit.FxTx
import com.ivy.ui.testing.kit.KitFixture
import com.ivy.ui.testing.kit.KitFixtureDomain
import com.ivy.ui.testing.kit.KitFixtureStates
import com.ivy.base.legacy.Theme
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.util.UUID

/** The pages of the missing `tablet-*` pictures, from the same story as the phone shots. */
internal object TabletPages {
    private val December = YearMonth.of(2026, 12)
    private val Period = KitPeriod.Month(December)
    private val Rupiah = AssetCode.unsafe(KitFixture.Currency)
    private val Unspecified = Category(
        id = CategoryId(UUID(1L, 1L)),
        name = NotBlankTrimmedString.unsafe("-"),
        color = ColorInt(0),
        icon = null,
        orderNum = 0.0,
    )

    val mealId: UUID = KitFixtureDomain.transactionId(KitFixture.December.first())
    val makanId: UUID = KitFixtureDomain.categoryId("makan")
    val bcaId: UUID = KitFixtureDomain.accountId("bca")
    val foodBudgetId: UUID = UUID.nameUUIDFromBytes("Makan".toByteArray())
    val rentRuleId: UUID = KitFixtureDomain.billId(KitFixture.Bills.first { it.name == "Iuran RT" })

    fun money(): MoneyContext = MoneyContext(
        today = KitFixture.Today,
        base = Rupiah,
        decimals = 0,
        knownCategories = KitFixtureDomain.categories().map { it.id.value }.toSet(),
        dayOf = { it.atZone(KitFixture.Zone).toLocalDate() },
        toBase = { it.amount.value.toBigDecimal() },
    )

    fun emptyHome(): HomeState {
        val cash = KitFixture.account("tunai")
        val card = AccountUi(
            id = KitFixtureDomain.accountId(cash.id),
            name = cash.name,
            currency = KitFixture.Currency,
            color = cash.color.toInt(),
            icon = cash.icon,
            balance = null,
        )
        return HomeState(
            period = Period,
            startDay = 1,
            isLoading = false,
            hideBalance = false,
            hideTotalBalance = false,
            hideAccountBalances = false,
            isNewApp = true,
            cards = persistentListOf(card),
            others = null,
            total = 0.0,
            hasNoBalance = true,
            spent = 0.0,
            income = 0.0,
            budgetLeft = null,
            usual = null,
            dueInPeriod = 0.0,
            overdue = persistentListOf(),
            isOverdueExpanded = false,
            upcoming = persistentListOf(),
            nextBill = null,
            history = persistentListOf(),
            hasTransactions = false,
            accountToFill = card,
            canPickSetup = true,
            customerJourneyCard = null,
            accounts = persistentListOf(card),
            openBill = null,
            firstYear = 2025,
            monthlySpending = persistentMapOf(),
        )
    }

    fun insight(): CategoriesPageState {
        val rules = PeriodRules(1)
        val days = rules.range(December)
        val earlier = rules.comparison(December, KitFixture.Today)
            ?.takeIf { amounts(it).isNotEmpty() }
        val shown = DayRange(days.from, minOf(days.to, KitFixture.Today))
        val chart = totals(TransactionType.EXPENSE, shown)
        return CategoriesPageState(
            type = TransactionType.EXPENSE,
            period = TimePeriod(month = Month(12, java.time.Month.DECEMBER.name), year = 2026),
            startDay = 1,
            accountName = null,
            data = CategoriesData(
                chart = chart.toChart(),
                lines = chart.lines(earlier?.let { totals(TransactionType.EXPENSE, it) }),
                income = totals(TransactionType.INCOME, shown)
                    .lines(earlier?.let { totals(TransactionType.INCOME, it) }),
                filter = InsightFilter(),
                accountIds = persistentListOf(),
                hasTransactions = true,
            ),
            isFailed = false,
            selectedKey = null,
            hasPeriod = true,
            dentIcons = KitFixture.Categories.filterNot { it.income }.map { it.icon }.toImmutableList(),
            coinsDropped = true,
            firstYear = 2025,
            monthlySpending = persistentMapOf(),
        )
    }

    fun makan(): TransactionsState = page(TransactionsScreen(categoryId = makanId))

    fun bca(): TransactionsState = page(TransactionsScreen(accountId = bcaId))

    fun trends(): TrendsState = TrendsState(
        period = Period,
        startDay = 1,
        sheet = TrendsSheet.PerDay,
        range = TrendsRange.SixMonths,
        content = TrendsContent.Shown(
            trends = TrendsCalculator(
                transactions = KitFixtureDomain.transactions(KitFixture.All),
                money = money(),
                accounts = KitFixtureDomain.accounts(),
                unfilled = emptySet(),
                filter = InsightFilter(),
                startDay = 1,
            ).trends(Period),
            currency = KitFixture.Currency,
        ),
        isDrawn = true,
        firstYear = 2025,
        monthlySpending = persistentMapOf(),
    )

    fun day(date: LocalDate = KitFixture.dec(12)): DayState {
        val money = money()
        val found = KitFixtureDomain.transactions(KitFixture.All)
            .filter { money.dayOf(it.time) == date && it.happened(KitFixture.Today, money.dayOf) }
            .sortedByDescending { it.time }
        val accounts = KitFixtureDomain.accounts().associateBy { it.id }
        val categories = KitFixtureDomain.categories().associateBy { it.id }
        val rows = found.map { it.toUi(accounts, categories, KitFixture.Zone) }
        val expense = found.filterIsInstance<Expense>().fold(BigDecimal.ZERO) { sum, tx ->
            sum + (money.toBase(tx.value) ?: BigDecimal.ZERO)
        }
        return DayState(
            from = date,
            to = date,
            content = DayContent.Shown(
                expense = expense.toDouble(),
                days = rows.toDays { tx ->
                    when (tx.type) {
                        TransactionType.EXPENSE -> -tx.amount
                        TransactionType.INCOME -> tx.amount
                        TransactionType.TRANSFER -> null
                    }
                }.toImmutableList(),
                currency = KitFixture.Currency,
            ),
        )
    }

    fun report(): ReportScreenState {
        val transactions = reportHistory() + planned()
        val data = reportData(transactions)
        val categories = (KitFixtureDomain.categories() + Unspecified).toImmutableList()
        val unspecified = Unspecified.id.value
        val filter = ReportFilter.emptyFilter(Rupiah.code).copy(
            trnTypes = TransactionType.entries,
            accounts = data.accounts,
            categories = categories,
        )
        val range = PeriodRules(1).range(December)
        val criteria = filter.toDraft(data.accounts, categories)
            .toTransactionFilter(range, unspecified)
            .tidied(data.choices)
        val matching = data.transactions.matching(
            filter = criteria,
            knownCategories = money().knownCategories,
            dayOf = money().dayOf,
            toBase = money().toBase,
            decimals = money().decimals,
        )
        val shape = ReportShape(
            accounts = criteria.accounts,
            countsTransfers = filter.countsTransfers,
            severalMonths = hasSeveralMonths(Period, criteria.range),
            zone = KitFixture.Zone,
        )
        val state = ReportScreenState(
            baseCurrency = Rupiah.code,
            categories = categories,
            accounts = data.accounts,
            choices = data.choices,
            filter = filter,
            period = Period,
            unspecified = unspecified,
            hasTransactions = transactions.isNotEmpty(),
        ).with(data.report(matching, shape))
        return state.copy(upcomingExpanded = state.lines.isEmpty(), overdueExpanded = state.lines.isEmpty())
    }

    fun firstReportId(): UUID =
        report().lines.filterIsInstance<com.ivy.reports.ReportLine.Entry>().first().row.id

    fun bills(): PlannedPaymentsScreenState {
        val data = billsData()
        return PlannedPaymentsScreenState(
            isLoading = false,
            today = KitFixture.Today,
            month = December,
            months = listOf(December.minusMonths(1), December, December.plusMonths(1))
                .filter { it >= December }
                .map { data.month(it) }
                .toImmutableList(),
            day = null,
            isByAmount = false,
            isDoneOpen = false,
            goesToTop = false,
            asksNotification = false,
        )
    }

    fun rent(): EditPlannedScreenState {
        val categories = KitFixtureDomain.categories()
        val data = billsData()
        return PlannedContent(
            refs = PlannedRefs(
                bills = data,
                accounts = KitFixtureDomain.accounts(),
                expenses = categories.filterNot { it.id.value == KitFixtureDomain.categoryId("gaji") },
                incomes = categories.filter { it.id.value == KitFixtureDomain.categoryId("gaji") },
                tags = KitFixtureDomain.tags(),
                tagged = emptyMap(),
                uses = emptyMap(),
            ),
            rule = KitFixtureDomain.rules().first { it.title == "Iuran RT" },
            tags = emptySet(),
            isNew = false,
            madeTags = emptySet(),
            draft = null,
            isChanged = false,
            today = KitFixture.Today,
            zone = KitFixture.Zone,
        ).toState()
    }

    fun budgets(): BudgetScreenState {
        val envelopes = KitFixtureStates.Budgets
        val budgets = envelopes.mapIndexed { index, envelope -> budget(envelope, index) }
        val (weekly, monthly) = budgets.partition { it.budget.period == com.ivy.data.model.IntervalType.WEEK }
        return BudgetScreenState(
            isLoading = false,
            currency = KitFixture.Currency,
            toRupiah = 1.0,
            groups = listOfNotNull(
                group(com.ivy.data.model.IntervalType.MONTH, monthly),
                group(com.ivy.data.model.IntervalType.WEEK, weekly),
            ).toImmutableList(),
            categories = categoryUi(),
            seeds = envelopes.associate { budgetId(it) to it.seed }.toImmutableMap(),
            week = KitFixture.dec(21) to KitFixture.dec(27),
        )
    }

    fun foodBudget(): BudgetDetailsState {
        val envelope = KitFixtureStates.Budgets.first { it.name == "Makan" }
        return BudgetDetailsState(
            isLoading = false,
            isGone = false,
            budget = budget(envelope, 0),
            currency = KitFixture.Currency,
            toRupiah = 1.0,
            seed = envelope.seed,
            perDay = envelope.perDay.toDouble(),
            categories = categoryUi(),
            days = budgetDays(envelope),
        )
    }

    fun more(): MoreState = MoreState(
        today = KitFixture.Today,
        isLoading = false,
        next = NextBill("YouTube", 59_000.0, "IDR", KitFixture.dec(26)),
    )

    fun settings(): SettingsState = SettingsState(
        theme = Theme.AUTO,
        name = "Bahar",
        currencyCode = "IDR",
        startDay = 1,
        notifyingKinds = persistentSetOf(),
        lockApp = false,
        hideBalance = false,
        hideTotalBalance = false,
        hideAccountBalances = false,
        backup = BackupValue.Never,
        autoBackup = AutoBackupValue.Off,
        deletion = null,
        isDeleting = false,
        export = null,
    )

    fun notifications(): NotificationsState = NotificationsState(persistentSetOf(), minute = 1200)

    fun notificationAccess(): NotificationAccess =
        NotificationAccess(isAllowed = true, mutedKinds = persistentSetOf())

    private fun page(screen: TransactionsScreen): TransactionsState {
        val data = pageData()
        val page = requireNotNull(data.page(screen, Period, startDay = 1))
        return TransactionsState(
            screen = screen,
            period = Period,
            startDay = 1,
            isLoading = false,
            account = page.account,
            category = page.category,
            late = page.late,
            next = page.next,
            isNextFoldable = page.isNextFoldable,
            isNextOpen = false,
            history = page.history,
            accounts = data.accounts.map { it.toUi() }.toImmutableList(),
            openBill = null,
            firstYear = 2025,
            monthlySpending = persistentMapOf(),
        )
    }

    private fun pageData(): PageData = PageData(
        accounts = KitFixtureDomain.accounts(),
        categories = KitFixtureDomain.categories(),
        categoryTypes = KitFixture.Categories.associate {
            CategoryId(KitFixtureDomain.categoryId(it.id)) to
                if (it.income) TransactionType.INCOME else TransactionType.EXPENSE
        },
        transactions = history() + unpaid(),
        money = money(),
        zone = KitFixture.Zone,
        intervals = KitFixture.Bills.associate { bill ->
            KitFixtureDomain.billId(bill) to when (bill.cycle) {
                FxCycle.Once -> null
                FxCycle.Month -> KitInterval(1, KitUnit.Month)
                FxCycle.Year -> KitInterval(1, KitUnit.Year)
            }
        },
        unfilled = emptySet(),
        countsTransfers = true,
    )

    private fun history(): List<Transaction> = KitFixtureDomain.transactions(
        KitFixture.All.mapIndexed { index, tx ->
            tx.copy(time = LocalTime.of(23, 0).minusSeconds(index.toLong()))
        },
    )

    private fun unpaid(): List<Transaction> =
        (KitFixture.unpaid(late = true) + KitFixture.unpaid(late = false)).map { due(it) }

    private fun due(bill: FxBill, date: LocalDate = bill.due): Transaction {
        val value = PositiveValue(PositiveDouble.unsafe(bill.amount.toDouble()), Rupiah)
        val metadata = TransactionMetadata(
            recurringRuleId = KitFixtureDomain.billId(bill),
            paidForDateTime = null,
            loanRecordId = null,
        )
        val title = NotBlankTrimmedString.unsafe(bill.name)
        val time = date.atTime(LocalTime.NOON).atZone(KitFixture.Zone).toInstant()
        val id = TransactionId(UUID.nameUUIDFromBytes("due:${bill.name}".toByteArray()))
        val account = AccountId(KitFixtureDomain.accountId(bill.account))
        val category = CategoryId(KitFixtureDomain.categoryId(bill.category))
        return if (bill.income) {
            Income(id, title, null, category, time, false, metadata, emptyList(), value, account)
        } else {
            Expense(id, title, null, category, time, false, metadata, emptyList(), value, account)
        }
    }

    private fun amounts(days: DayRange): List<FxTx> =
        KitFixture.All.filter { it.date in days }

    private fun totals(type: TransactionType, days: DayRange): CategoryTotals {
        val isIncome = type == TransactionType.INCOME
        val own = amounts(days).filter { !it.isTransfer && (it.amount > 0) == isIncome }
        val categories = KitFixture.Categories.map { it.id }.zip(KitFixtureDomain.categories()).toMap()
        val amounts = own.groupBy { it.category }.map { (id, list) ->
            CategoryAmount(
                category = categories.getValue(id),
                amount = list.sumOf { kotlin.math.abs(it.amount) }.toDouble(),
            )
        }
        val sorted = amounts.sortedByDescending { it.amount }.toImmutableList()
        return CategoryTotals(total = sorted.sumOf { it.amount }, categories = sorted)
            .shownWith(emptySet(), categories.values.withIndex().associate { it.value.id.value to it.index })
    }

    private fun reportHistory(): List<Transaction> =
        KitFixtureDomain.transactions(KitFixture.December).mapIndexed { index, transaction ->
            val time = KitFixture.December[index].date.atTime(LocalTime.NOON).minusSeconds(index.toLong())
                .atZone(KitFixture.Zone).toInstant()
            when (transaction) {
                is Expense -> transaction.copy(time = time)
                is Income -> transaction.copy(time = time)
                is com.ivy.data.model.Transfer -> transaction.copy(time = time)
            }
        }

    private fun planned(): List<Transaction> =
        (KitFixture.unpaid(late = true) + KitFixture.unpaid(late = false)).map { bill ->
            val id = TransactionId(UUID.nameUUIDFromBytes("due:${bill.name}".toByteArray()))
            val time = bill.due.atTime(LocalTime.NOON).atZone(KitFixture.Zone).toInstant()
            val value = PositiveValue(PositiveDouble.unsafe(bill.amount.toDouble()), Rupiah)
            val metadata = TransactionMetadata(
                recurringRuleId = KitFixtureDomain.billId(bill),
                paidForDateTime = null,
                loanRecordId = null,
            )
            val account = AccountId(KitFixtureDomain.accountId(bill.account))
            val category = CategoryId(KitFixtureDomain.categoryId(bill.category))
            val title = NotBlankTrimmedString.unsafe(bill.name)
            if (bill.income) {
                Income(id, title, null, category, time, false, metadata, emptyList(), value, account)
            } else {
                Expense(id, title, null, category, time, false, metadata, emptyList(), value, account)
            }
        }

    private fun reportData(transactions: List<Transaction>): ReportData {
        val categories = KitFixtureDomain.categories()
        val accounts = KitFixtureDomain.accounts()
        val tags = KitFixtureDomain.tags()
        return ReportData(
            money = money(),
            transactions = transactions,
            accounts = KitFixtureDomain.legacyAccounts().toImmutableList(),
            domainAccounts = accounts,
            choices = FilterChoices(
                categories = categories.mapIndexed { index, category ->
                    val income = KitFixture.Categories[index].income
                    category.toUi(if (income) TransactionType.INCOME else TransactionType.EXPENSE)
                },
                accounts = accounts.map { it.toUi() },
                tags = tags.map { it.toUi(0) },
            ),
            names = ReportNames(
                categories = categories.associate { it.id.value to it.name.value },
                tags = tags.associate { it.id.value to it.name.value },
            ),
            categoriesById = categories.associateBy { it.id },
            intervals = KitFixtureDomain.rules().associate {
                it.id to kitInterval(it.intervalN, it.intervalType, it.oneTime)
            },
        )
    }

    private fun billsData(): BillsData {
        val categories = KitFixtureDomain.categories()
        val transactions = KitFixtureDomain.transactions()
            .filter { it.metadata.recurringRuleId != null } +
            KitFixture.Bills.filter { it.paidBy == null }.map { due(it) }
        return BillsData(
            rules = KitFixtureDomain.rules(),
            transactions = transactions,
            skipped = emptyMap(),
            accounts = KitFixtureDomain.accounts().associateBy { it.id },
            categories = categories.associateBy { it.id },
            money = money(),
            zone = KitFixture.Zone,
            occurrences = ::occurrences,
        )
    }

    private fun occurrences(rule: com.ivy.legacy.datamodel.PlannedPaymentRule): ((Int) -> Instant)? {
        val start = rule.startDate
        val every = rule.intervalN?.toLong()
        val type = rule.intervalType
        if (start == null || every == null || type == null) return null
        return { n -> type.incrementDate(start, n * every, KitFixture.Zone) }
    }

    private fun categoryUi(): ImmutableList<CategoryUi> = KitFixture.Categories.map {
        CategoryUi(
            id = KitFixtureDomain.categoryId(it.id),
            name = it.name,
            icon = it.icon,
            type = if (it.income) TransactionType.INCOME else TransactionType.EXPENSE,
        )
    }.toImmutableList()

    private fun budgetId(envelope: FxEnvelope): UUID = UUID.nameUUIDFromBytes(envelope.name.toByteArray())

    private fun budget(envelope: FxEnvelope, order: Int): DisplayBudget = DisplayBudget(
        budget = Budget(
            name = envelope.name,
            amount = envelope.limit.toDouble(),
            categoryIdsSerialized = Budget.serialize(envelope.categories.map(KitFixtureDomain::categoryId)),
            accountIdsSerialized = null,
            orderId = order.toDouble(),
            period = if (envelope.isWeekly) {
                com.ivy.data.model.IntervalType.WEEK
            } else {
                com.ivy.data.model.IntervalType.MONTH
            },
            rolloverSince = if (envelope.carried > 0) 1L else null,
            rolloverBase = 0.0,
            id = budgetId(envelope),
        ),
        spentAmount = envelope.spent.toDouble(),
        limit = (envelope.limit + envelope.carried).toDouble(),
        carried = envelope.carried.toDouble(),
        dates = null,
    )

    private fun group(
        period: com.ivy.data.model.IntervalType,
        budgets: List<DisplayBudget>,
    ): BudgetGroup? {
        if (budgets.isEmpty()) return null
        val (forCategories, forAll) = budgets.partition { it.budget.parseCategoryIds().isNotEmpty() }
        return BudgetGroup(
            period = period,
            range = FromToTimeRange(from = null, to = null),
            budgets = budgets.toImmutableList(),
            total = periodBudget(budgets),
            categoryBudgetsTotal = forCategories.sumOf { it.limit },
            appBudgetMax = forAll.maxOfOrNull { it.limit } ?: 0.0,
        )
    }

    private fun budgetDays(envelope: FxEnvelope): ImmutableList<DayUi> = run {
        val accounts = KitFixtureDomain.accounts().associateBy { it.id }
        val byId = KitFixtureDomain.categories().associateBy { it.id }
        val counted = envelope.categories.map(KitFixtureDomain::categoryId).toSet()
        KitFixtureDomain.transactions()
            .filterIsInstance<Expense>()
            .filter { expense -> counted.isEmpty() || expense.category?.value in counted }
            .sortedByDescending { it.time }
            .map { it.toUi(accounts, byId, KitFixture.Zone) }
            .toDays { -it.amount }
            .toImmutableList()
    }
}
