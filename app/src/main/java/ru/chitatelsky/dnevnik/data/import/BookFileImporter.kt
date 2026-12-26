package ru.chitatelsky.dnevnik.data.importer

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ru.chitatelsky.dnevnik.data.model.BookFormat
import ru.chitatelsky.dnevnik.data.model.ImportedBook
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Reads user-picked documents through Storage Access Framework. No storage permission is needed.
 * Format support is pluggable behind [ImportedBook] producers; FB2 and FB2.ZIP are handled here.
 */
@Singleton
class BookFileImporter @Inject constructor(
    @ApplicationContext private val context: Context,
    private val fb2Parser: Fb2Parser,
) {
    suspend fun import(uri: Uri): ImportedBook = withContext(Dispatchers.IO) {
        val name = displayName(uri)
        val lower = name.lowercase(Locale.ROOT)
        if (lower.endsWith(".epub")) throw ImportException(ImportFailure.UNSUPPORTED_FORMAT)
        val bytes = readBytes(uri)
        val isZip = lower.endsWith(".zip") || looksLikeZip(bytes)
        when {
            lower.endsWith(".fb2") || lower.endsWith(".fb2.zip") -> fb2Parser.parse(bytes, name)
            lower.endsWith(".zip") && isZip -> fb2Parser.parse(bytes, name)
            isZip -> fb2Parser.parse(bytes, name)
            lower.endsWith(".fb2") -> fb2Parser.parse(bytes, name)
            else -> {
                // Some document providers return opaque names without an extension. Try XML if it looks like FB2.
                val prefix = String(bytes, 0, minOf(bytes.size, 512), Charsets.ISO_8859_1)
                if (prefix.contains("<FictionBook", ignoreCase = true) || prefix.contains("?xml")) {
                    fb2Parser.parse(bytes, name)
                } else throw ImportException(ImportFailure.UNSUPPORTED_FORMAT)
            }
        }
    }

    private fun displayName(uri: Uri): String {
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val value = c.getString(0)
                    if (!value.isNullOrBlank()) return value
                }
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() } ?: "book.fb2"
    }

    private fun readBytes(uri: Uri): ByteArray {
        return try {
            val input = context.contentResolver.openInputStream(uri)
                ?: throw ImportException(ImportFailure.READ_ERROR)
            input.use { it.readLimited(Fb2Parser.MAX_INPUT_BYTES) }
        } catch (e: ImportException) {
            throw e
        } catch (e: SecurityException) {
            throw ImportException(ImportFailure.READ_ERROR, e)
        } catch (e: Exception) {
            throw ImportException(ImportFailure.READ_ERROR, e)
        }
    }

    private fun InputStream.readLimited(maxBytes: Int): ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(32 * 1024)
        var total = 0L
        while (true) {
            val read = read(buffer)
            if (read == -1) break
            total += read
            if (total > maxBytes) throw ImportException(ImportFailure.FILE_TOO_LARGE)
            out.write(buffer, 0, read)
        }
        return out.toByteArray()
    }

    private fun looksLikeZip(bytes: ByteArray): Boolean =
        bytes.size > 4 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte()
}
