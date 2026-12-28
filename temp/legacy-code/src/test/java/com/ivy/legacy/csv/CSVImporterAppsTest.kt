package com.ivy.legacy.csv

import com.ivy.legacy.domain.deprecated.logic.csv.model.ImportType
import com.ivy.wallet.domain.deprecated.logic.csv.CSVMapper
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import org.junit.Test

/** What each app gave with the importer of version 2.0, recorded before it was changed. */
class CSVImporterAppsTest {
    @Test
    fun `Money Manager gives the same transactions as before`() = check(
        ImportType.MONEY_MANAGER,
        "EXPENSE|28000.0|null|BCA|null|Makan|Warung|enak|2026-12-24T10:00:00Z|null",
        "INCOME|9000000.0|null|BCA|null|Gaji|Kantor|null|2026-12-23T09:00:00Z|null",
        "EXPENSE|2000.0|null|Tunai|null|null|Parkir|null|2026-12-22T08:00:00Z|null",
    )

    @Test
    fun `Wallet by BudgetBakers gives the same transactions as before`() = check(
        ImportType.WALLET_BY_BUDGET_BAKERS,
        "EXPENSE|28000.0|null|BCA|null|Makan|Warung|null|2026-12-24T10:00:00Z|null",
        "INCOME|9000000.0|null|BCA|null|Gaji|Kantor|null|2026-12-23T09:00:00Z|null",
        "EXPENSE|2.0|null|Cash|null|Makan|Kopi|null|2026-12-22T08:00:00Z|null",
    )

    @Test
    fun `Spendee gives the same transactions as before`() = check(
        ImportType.SPENDEE,
        "EXPENSE|28000.0|null|BCA|null|Makan|Warung|null|2026-12-24T10:00:00Z|null",
        "INCOME|9000000.0|null|BCA|null|Gaji|Kantor|null|2026-12-23T09:00:00Z|null",
        "EXPENSE|2000.0|null|Revolut|null|Makan|Kopi|null|2026-12-22T08:00:00Z|null",
    )

    @Test
    fun `Monefy gives the same transactions as before`() = check(
        ImportType.MONEFY,
        "EXPENSE|28000.0|null|BCA|null|Makan|Warung|null|2026-12-24T12:00:00Z|null",
        "INCOME|9000000.0|null|BCA|null|Gaji|Kantor|null|2026-12-23T12:00:00Z|null",
        "EXPENSE|2000.0|null|Tunai|null|Makan|Kopi|null|2026-12-22T12:00:00Z|null",
    )

    @Test
    fun `1Money gives the same transactions as before`() = check(
        ImportType.ONE_MONEY,
        "EXPENSE|28000.0|null|BCA|null|Makan|Warung|null|2026-12-24T12:00:00Z|null",
        "INCOME|9000000.0|null|BCA|null|Gaji|Kantor|null|2026-12-23T12:00:00Z|null",
    )

    @Test
    fun `Bluecoins gives the same transactions as before`() = check(
        ImportType.BLUE_COINS,
        "EXPENSE|28000.0|null|BCA|null|Makan|Warung|enak|2026-12-24T10:00:00Z|null",
        "INCOME|9000000.0|null|BCA|null|Gaji|Kantor|null|2026-12-23T09:00:00Z|null",
        "EXPENSE|2000.0|null|Tunai|null|Makan|Kopi|null|2026-12-22T08:00:00Z|null",
    )

    @Test
    fun `KTW Money Manager gives the same transactions as before`() = check(
        ImportType.KTW_MONEY_MANAGER,
        "EXPENSE|28000.0|null|BCA|null|Makan|Warung|null|2026-12-24T12:00:00Z|null",
        "INCOME|9000000.0|null|BCA|null|Gaji|Kantor|null|2026-12-23T12:00:00Z|null",
        "EXPENSE|2000.0|null|Tunai|null|Makan|Kopi|null|2026-12-22T12:00:00Z|null",
    )

    @Test
    fun `Fortune City gives the same transactions as before`() = check(
        ImportType.FORTUNE_CITY,
        "EXPENSE|28000.0|null|BCA|null|Makan|Warung|null|2026-12-24T10:00:00Z|null",
        "INCOME|9000000.0|null|BCA|null|Income|Kantor|null|2026-12-23T09:00:00Z|null",
        "EXPENSE|2000.0|null|Tunai|null|Jajan|Kopi|null|2026-12-22T08:00:00Z|null",
    )

    @Test
    fun `Financisto gives the same transactions as before`() = check(
        ImportType.FINANCISTO,
        "EXPENSE|28000.0|null|BCA|null|Makan|Warung|enak|2026-12-24T10:00:00Z|null",
        "TRANSFER|500000.0|500000.0|BCA|Tunai|null|Ambil|null|2026-12-23T09:00:00Z|null",
    )

    @OptIn(ExperimentalStdlibApi::class)
    private fun check(type: ImportType, vararg expected: String) = runTest {
        val fakes = ImportFakes()
        fakes.importer.import(CsvSamples.csv(type), CSVMapper().mapping(type, CsvSamples.Header), onProgress = {})

        fakes.transactions.map { CsvSamples.line(it, fakes::accountName, fakes::categoryName) } shouldBe
            expected.toList()
    }
}
