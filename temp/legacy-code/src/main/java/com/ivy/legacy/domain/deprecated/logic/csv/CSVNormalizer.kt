package com.ivy.wallet.domain.deprecated.logic.csv

import com.ivy.legacy.domain.deprecated.logic.csv.model.ImportType
import com.opencsv.CSVParserBuilder
import com.opencsv.CSVReaderBuilder
import com.opencsv.ICSVParser
import java.io.StringReader
import javax.inject.Inject

class CSVNormalizer @Inject constructor() {

    fun normalize(rawCSV: String, importType: ImportType): String {
        return when (importType) {
            ImportType.WALLET_BY_BUDGET_BAKERS -> walletByBudgetBakers(rawCSV)
            else -> rawCSV
        }
    }

    /** Turns a semicolon CSV into a comma one, keeping the commas inside values. */
    private fun walletByBudgetBakers(rawCSV: String): String {
        if (';' !in rawCSV.substringBefore('\n')) return rawCSV

        val reader = CSVReaderBuilder(StringReader(rawCSV))
            .withCSVParser(
                CSVParserBuilder()
                    .withSeparator(';')
                    .withEscapeChar(ICSVParser.NULL_CHARACTER)
                    .build()
            )
            .build()
        return reader.readAll().joinToString(separator = "\n") { row ->
            row.joinToString(separator = ",") { "\"${it.replace("\"", "\"\"")}\"" }
        }
    }
}
