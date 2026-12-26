package ru.chitatelsky.dnevnik.data.remote

import kotlinx.coroutines.CancellationException
import okhttp3.ResponseBody
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import retrofit2.Response
import ru.chitatelsky.dnevnik.data.model.RemoteBook
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.URI
import java.net.UnknownHostException
import java.util.Locale

internal suspend fun sourceHtmlCall(block: suspend () -> List<RemoteBook>): SourceSearchResult = try {
    SourceSearchResult.Success(block())
} catch (e: CancellationException) {
    throw e
} catch (e: SourceException) {
    SourceSearchResult.Failure(e.failure, e.httpCode)
} catch (e: Exception) {
    SourceSearchResult.Failure(classifySourceFailure(e))
}

internal fun classifySourceFailure(error: Exception): SourceFailure = when (error) {
    is UnknownHostException, is ConnectException -> SourceFailure.OFFLINE
    is SocketTimeoutException -> SourceFailure.TIMEOUT
    is IOException -> SourceFailure.OFFLINE
    else -> SourceFailure.PARSE_ERROR
}

internal fun Response<ResponseBody>.requireSourceText(): String {
    if (!isSuccessful) throw SourceException(sourceHttpFailure(code()))
    return body()?.use { it.string() } ?: throw SourceException(SourceFailure.PARSE_ERROR)
}

internal fun sourceHttpFailure(code: Int): SourceFailure = when (code) {
    401, 403, 429 -> SourceFailure.RESTRICTED
    404 -> SourceFailure.NOT_FOUND
    else -> SourceFailure.HTTP_ERROR
}

internal fun parseSourceHtml(html: String, baseUrl: String): Document {
    val doc = Jsoup.parse(html, baseUrl)
    val title = doc.title().lowercase(Locale.ROOT)
    if (title.contains("just a moment") || title.contains("access denied") || title.contains("доступ ограничен") ||
        title.contains("ddos-guard") || title.contains("checking your browser")
    ) {
        throw SourceException(SourceFailure.RESTRICTED)
    }
    return doc
}

internal fun absoluteSourceUrl(baseUrl: String, raw: String?): String? {
    val value = raw?.trim().orEmpty()
    if (value.isBlank()) return null
    return runCatching { URI(baseUrl).resolve(value.replace(" ", "%20")).toString() }.getOrNull()
        ?.takeIf { it.startsWith("https://") || it.startsWith("http://") }
}

internal fun Element.sourceText(): String = text().replace('\u00A0', ' ').replace(Regex("\\s+"), " ").trim()

internal fun sourceYear(text: String?): Int? =
    Regex("(?:^|\\D)(1[5-9]\\d{2}|20\\d{2})(?:\\D|$)").find(text.orEmpty())?.groupValues?.getOrNull(1)?.toIntOrNull()

internal fun cleanAuthorName(value: String): String =
    value.replace('\u00A0', ' ').replace(Regex("\\s+"), " ").trim().trimEnd(',')

internal fun Element.authorList(selector: String): List<String> =
    select(selector).map { cleanAuthorName(it.text()) }.filter { it.isNotBlank() }.distinct()
