package com.ivy.legacy.csv

import com.ivy.data.db.entity.TransactionEntity
import com.ivy.legacy.domain.deprecated.logic.csv.model.ImportType
import java.util.UUID

/** Three rows for each app, in the columns that CSVMapper reads. */
internal object CsvSamples {
    private const val Columns = 14
    val Header: String = List(Columns) { "c$it" }.joinToString(",")

    fun csv(type: ImportType): String =
        (listOf(Header) + rows(type).map { row -> List(Columns) { row[it].orEmpty() }.joinToString(",") })
            .joinToString("\n", postfix = "\n")

    fun line(
        entity: TransactionEntity,
        account: (UUID) -> String,
        category: (UUID) -> String,
    ): String = with(entity) {
        listOf(
            type, amount, toAmount, account(accountId), toAccountId?.let(account), categoryId?.let(category),
            title, description, dateTime, dueDate,
        ).joinToString("|")
    }

    private fun rows(type: ImportType): List<Map<Int, String>> = when (type) {
        ImportType.IVY -> emptyList()
        ImportType.MONEY_MANAGER -> table(
            listOf(0, 1, 2, 4, 6, 7, 8, 9),
            "12/24/2026 10:00:00;BCA;Makan;Warung;Expense;enak;28000;IDR",
            "12/23/2026 09:00:00;BCA;Gaji;Kantor;Income;;9000000;IDR",
            "12/22/2026 08:00:00;Tunai;;Parkir;;;2000;IDR",
        )

        ImportType.WALLET_BY_BUDGET_BAKERS -> table(
            listOf(0, 1, 2, 3, 5, 8, 9),
            "BCA;Makan;IDR;-28000;Expense;Warung;2026-12-24 10:00:00",
            "BCA;Gaji;IDR;9000000;Income;Kantor;2026-12-23 09:00:00",
            "Cash;Makan;USD;-2;Expense;Kopi;2026-12-22 08:00:00",
        )

        ImportType.SPENDEE -> table(
            listOf(0, 1, 2, 3, 4, 5, 6),
            "2026-12-24 10:00:00;BCA;Expense;Makan;-28000;IDR;Warung",
            "2026-12-23 09:00:00;BCA;Income;Gaji;9000000;IDR;Kantor",
            "2026-12-22 08:00:00;Revolut;Expense;Makan;-2000;IDR;Kopi",
        )

        ImportType.MONEFY -> table(
            listOf(0, 1, 2, 3, 4, 7),
            "24/12/2026;BCA;Makan;-28000;IDR;Warung",
            "23/12/2026;BCA;Gaji;9000000;IDR;Kantor",
            "22/12/2026;Tunai;Makan;-2000;IDR;Kopi",
        )

        ImportType.ONE_MONEY -> table(
            listOf(0, 1, 2, 3, 4, 5, 9),
            "12/24/2026;Expense;BCA;Makan;28000;IDR;Warung",
            "12/23/2026;Income;BCA;Gaji;9000000;IDR;Kantor",
            "12/22/2026;Transfer;BCA;Tunai;100000;IDR;Ambil",
        )

        ImportType.KTW_MONEY_MANAGER -> table(
            listOf(0, 1, 2, 3, 4, 5, 6),
            "12/24/2026;Expense;Makan;28000;IDR;Warung;BCA",
            "12/23/2026;Income;Gaji;9000000;IDR;Kantor;BCA",
            "12/22/2026;;Makan;2000;IDR;Kopi;Tunai",
        )

        ImportType.FORTUNE_CITY -> table(
            listOf(0, 1, 2, 3, 4, 5),
            "BCA;Makan;28000;IDR;12/24/2026 10:00;Warung",
            "BCA;Income;9000000;IDR;12/23/2026 09:00;Kantor",
            "Tunai;Jajan;2000;IDR;12/22/2026 08:00;Kopi",
        )

        ImportType.BLUE_COINS -> table(
            listOf(0, 1, 3, 4, 5, 8, 9, 10),
            "Expense;12/24/2026 10:00:00;Warung;28000;IDR;Makan;BCA;enak",
            "Income;12/23/2026 09:00:00;Kantor;9000000;IDR;Gaji;BCA;",
            "Expense;12/22/2026 08:00:00;Kopi;2000;IDR;Makan;Tunai;",
        )

        ImportType.FINANCISTO -> table(
            listOf(0, 1, 2, 3, 4, 7, 9, 10, 12),
            "2026-12-24;10:00:00;BCA;-28000;IDR;Makan;Warung;;enak",
            "2026-12-23;09:00:00;BCA;-500000;IDR;;Ambil;Transfer;",
            "2026-12-23;09:00:00;Tunai;500000;IDR;;Ambil;Transfer;",
        )
    }

    private fun table(columns: List<Int>, vararg rows: String): List<Map<Int, String>> =
        rows.map { row -> columns.zip(row.split(";")).toMap() }
}
