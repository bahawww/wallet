package com.ivy.data.file

import android.content.Context
import android.net.Uri
import arrow.core.Either
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.FileInputStream
import java.io.FileNotFoundException
import java.io.FileOutputStream
import java.io.IOException
import java.nio.charset.Charset
import javax.inject.Inject

class FileSystem @Inject constructor(
    @ApplicationContext
    private val appContext: Context
) {
    fun writeToFile(uri: Uri, content: String): Either<Failure, Unit> = try {
        val contentResolver = appContext.contentResolver

        // "wt" truncates; plain "w" may leave the tail of a longer old file behind
        requireNotNull(contentResolver.openFileDescriptor(uri, "wt")).use {
            FileOutputStream(it.fileDescriptor).use { fOut ->
                val writer = fOut.writer(charset = Charsets.UTF_16)
                writer.write(content)
                writer.close()
            }
        }
        Either.Right(Unit)
    } catch (e: FileNotFoundException) {
        Either.Left(Failure.FileNotFound(e))
    } catch (e: Exception) {
        Either.Left(Failure.IO(e))
    }

    fun read(
        uri: Uri,
        charset: Charset = Charsets.UTF_8
    ): Either<Failure, String> {
        return try {
            val contentResolver = appContext.contentResolver
            var fileContent: String? = null

            contentResolver.openFileDescriptor(uri, "r")?.use {
                FileInputStream(it.fileDescriptor).use { fileInputStream ->
                    fileContent = readFileContent(
                        fileInputStream = fileInputStream,
                        charset = charset
                    )
                }
            }

            Either.Right(fileContent!!)
        } catch (e: FileNotFoundException) {
            Either.Left(Failure.FileNotFound(e))
        } catch (e: Exception) {
            Either.Left(Failure.IO(e))
        }
    }

    @Throws(IOException::class)
    private fun readFileContent(
        fileInputStream: FileInputStream,
        charset: Charset
    ): String {
        val bytes = fileInputStream.readBytes()
        val content = decodeText(bytes, charset)
        return buildString {
            content.reader().buffered().forEachLine { appendLine(it) }
        }
    }

    sealed interface Failure {
        val e: Throwable

        data class FileNotFound(override val e: Throwable) : Failure
        data class IO(override val e: Throwable) : Failure
    }
}

/** A byte order mark wins over [fallback]; UTF-16 without one and without NUL bytes is really UTF-8. */
internal fun decodeText(bytes: ByteArray, fallback: Charset): String {
    fun startsWith(vararg bom: Int) = bytes.size >= bom.size &&
        bom.indices.all { bytes[it] == bom[it].toByte() }

    val charset = when {
        startsWith(0xEF, 0xBB, 0xBF) -> Charsets.UTF_8
        startsWith(0xFE, 0xFF) || startsWith(0xFF, 0xFE) -> Charsets.UTF_16
        fallback == Charsets.UTF_16 && 0.toByte() !in bytes -> Charsets.UTF_8
        else -> fallback
    }
    return String(bytes, charset).removePrefix("\uFEFF")
}
