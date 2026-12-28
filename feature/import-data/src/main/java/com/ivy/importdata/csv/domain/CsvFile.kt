package com.ivy.importdata.csv.domain

import com.ivy.importdata.csvimport.isWalletBackup
import com.ivy.wallet.domain.deprecated.logic.csv.CSVNormalizer
import com.ivy.legacy.domain.deprecated.logic.csv.model.ImportType
import com.opencsv.CSVParserBuilder
import com.opencsv.CSVReaderBuilder
import com.opencsv.ICSVParser
import com.opencsv.exceptions.CsvException
import java.io.IOException
import java.io.StringReader

/** What a picked file holds. */
sealed interface CsvFile {
    data object Backup : CsvFile
    data object NotCsv : CsvFile

    /** Only its header. */
    data object Empty : CsvFile

    /** [rows] with the header first, the values trimmed. */
    data class Table(val rows: List<List<String>>) : CsvFile
}

private const val MinColumns = 3

/** UTF-8, else UTF-16. Null for bytes which are no text. */
private fun decode(bytes: ByteArray): String? {
    val start = bytes.take(2).map { it.toInt() and BYTE }
    val hasMark = start == listOf(BYTE, MARK) || start == listOf(MARK, BYTE)
    val utf8 = String(bytes, Charsets.UTF_8).removePrefix("\uFEFF")
    val text = if (hasMark || '\u0000' in utf8) String(bytes, Charsets.UTF_16) else utf8
    return text.takeIf { '\u0000' !in it && (hasMark || text == utf8 || '\uFFFD' !in it) }
}

private const val BYTE = 0xFF
private const val MARK = 0xFE

private fun parse(text: String, separator: Char): List<List<String>> {
    val parser = CSVParserBuilder()
        .withSeparator(separator)
        // RFC 4180: a backslash is an ordinary character
        .withEscapeChar(ICSVParser.NULL_CHARACTER)
        .build()
    return try {
        CSVReaderBuilder(StringReader(text)).withCSVParser(parser).build().readAll()
            .map { row -> row.map { it.trim() } }
    } catch (e: IOException) {
        emptyList()
    } catch (e: CsvException) {
        emptyList()
    }
}

/** Commas first, then semicolons. */
private fun table(text: String): List<List<String>>? = sequenceOf(',', ';')
    .map { parse(text, it) }
    .firstOrNull { rows -> rows.firstOrNull().orEmpty().size >= MinColumns }
    ?.dropLastWhile { row -> row.all { it.isEmpty() } }

fun readCsvFile(bytes: ByteArray, app: ImportType?): CsvFile {
    val isZip = String(bytes.copyOf(minOf(bytes.size, ZipStart))).startsWith("PK\u0003\u0004")
    val text = if (isZip) null else decode(bytes)
    val rows = text?.takeUnless(::isWalletBackup)?.let {
        table(if (app != null) CSVNormalizer().normalize(it, app) else it)
    }
    return when {
        isZip || text != null && isWalletBackup(text) -> CsvFile.Backup
        rows == null -> CsvFile.NotCsv
        rows.size <= 1 -> CsvFile.Empty
        else -> CsvFile.Table(rows)
    }
}

private const val ZipStart = 4
