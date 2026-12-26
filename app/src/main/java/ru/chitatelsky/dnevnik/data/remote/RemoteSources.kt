package ru.chitatelsky.dnevnik.data.remote

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import okhttp3.ResponseBody
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query
import ru.chitatelsky.dnevnik.data.model.RemoteBook
import ru.chitatelsky.dnevnik.data.model.SourceType
import ru.chitatelsky.dnevnik.data.model.normalized
import ru.chitatelsky.dnevnik.data.model.normalizedIsbn
import ru.chitatelsky.dnevnik.data.model.normalizedTitle
import ru.chitatelsky.dnevnik.data.prefs.SettingsRepository
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.URI
import java.net.UnknownHostException
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

enum class SourceFailure { OFFLINE, TIMEOUT, RESTRICTED, NOT_FOUND, HTTP_ERROR, PARSE_ERROR, UNSUPPORTED_URL, DISABLED, NO_QUERY }

class SourceException(val failure: SourceFailure, val httpCode: Int? = null, cause: Throwable? = null) : Exception(failure.name, cause)

sealed interface SourceSearchResult {
    data class Success(val books: List<RemoteBook>) : SourceSearchResult
    data class Failure(val reason: SourceFailure, val httpCode: Int? = null) : SourceSearchResult
}

interface BookSourceAdapter {
    val source: SourceType
    suspend fun search(query: String): SourceSearchResult
    suspend fun fetch(url: String): SourceSearchResult

    /**
     * Loads the public book page for a search-card result and returns the same book
     * with all details available on that page. Adapters may override this with a
     * cheaper public endpoint when the search card already contains the page metadata.
     */
    suspend fun enrich(card: RemoteBook): SourceSearchResult
}

interface AuthorTodayApi {
    @GET("search")
    suspend fun search(@Query("q") query: String): Response<ResponseBody>

    @GET("work/{id}")
    suspend fun work(@Path("id") id: String): Response<ResponseBody>
}

interface SearchfloorApi {
    @GET("search")
    suspend fun search(@Query("q") query: String): Response<ResponseBody>

    @GET("b/{id}")
    suspend fun book(@Path("id") id: String): Response<ResponseBody>

    @GET("api/annotation/{id}")
    suspend fun annotation(@Path("id") id: String): Response<ResponseBody>
}

/**
 * Author.Today adapter. It reads only public pages, without login, paywall bypass,
 * or undocumented write requests. Network failures are represented as data, not crashes.
 */
@Singleton
class AuthorTodayAdapter @Inject constructor(
    private val api: AuthorTodayApi,
) : BookSourceAdapter {
    override val source: SourceType = SourceType.AUTHOR_TODAY

    override suspend fun search(query: String): SourceSearchResult = safeCall {
        if (query.isBlank()) return@safeCall emptyList()
        val html = api.search(query).requireText()
        val doc = parseChecked(html, BASE_URL)
        doc.select("div.workcard").mapNotNull { card -> parseCard(card, doc) }.distinctBy { it.externalId }
    }

    override suspend fun fetch(url: String): SourceSearchResult = safeCall {
        val id = workId(url) ?: throw SourceException(SourceFailure.UNSUPPORTED_URL)
        val html = api.work(id).requireText()
        val doc = parseChecked(html, BASE_URL)
        listOfNotNull(parseWork(doc, id, html))
    }

    override suspend fun enrich(card: RemoteBook): SourceSearchResult = fetch(card.url)

    private fun parseCard(card: Element, doc: Document): RemoteBook? {
        val link = card.selectFirst("a.work-cover-content[href]") ?: return null
        val id = workId(link.absUrl("href").ifBlank { link.attr("href") }) ?: return null
        val title = card.selectFirst(".workcard-title")?.text()?.trim().orEmpty()
        if (title.isBlank()) return null
        val authorText = card.selectFirst(".workcard-authors")?.text()?.trim().orEmpty()
        val authors = authorText.split(Regex("\\s*,\\s*")).map { it.trim() }.filter { it.isNotBlank() }
        val image = card.selectFirst("img.cover-image")
        val cover = (image?.attr("data-src").orEmpty().ifBlank { image?.attr("src").orEmpty() })
            .takeIf { it.startsWith("https://") || it.startsWith("http://") }
        return RemoteBook(
            source = source,
            externalId = id,
            url = "$SITE_URL/work/$id",
            title = title,
            authors = if (authors.isEmpty() && authorText.isNotBlank()) listOf(authorText) else authors,
            coverUrl = cover,
        )
    }

    private fun parseWork(doc: Document, id: String, raw: String): RemoteBook? {
        val header = doc.selectFirst(".work-details-header")
        val title = (header?.selectFirst("h1.card-title") ?: doc.selectFirst("h1"))?.text()?.trim().orEmpty()
        if (title.isBlank()) return null
        val authors = (header ?: doc).select(".card-author [itemprop=author]").mapNotNull { el ->
            el.selectFirst("meta[itemprop=name]")?.attr("content")?.trim()?.takeIf { it.isNotBlank() }
                ?: el.selectFirst("a")?.text()?.trim()?.takeIf { it.isNotBlank() }
                ?: el.text().trim().takeIf { it.isNotBlank() }
        }.distinct()
        val image = header?.selectFirst("img.cover-image") ?: doc.selectFirst("img.cover-image")
        val cover = (image?.attr("data-src").orEmpty().ifBlank { image?.attr("src").orEmpty() })
            .takeIf { it.startsWith("https://") || it.startsWith("http://") }
        val descriptionEl = doc.selectFirst(".card-description .rich-content:not(.author-notes)")
            ?: doc.selectFirst(".card-description .rich-content")
        val annotation = descriptionEl?.text()?.trim()?.takeIf { it.isNotBlank() }
        val genres = (header ?: doc).select("a[href*='/work/genre/']").map { it.text().trim() }
            .filter { it.isNotBlank() && !it.equals("Все жанры", true) }.distinct()
        val tags = doc.select("ul.work-tags a").map { it.text().trim() }.filter { it.isNotBlank() }.distinct()
        val stats = header?.selectFirst(".work-stats")
        val statsText = stats?.text().orEmpty()
        val seriesRegex = Regex("Цикл:\\s*(.+?)\\s*#\\s*([0-9]+(?:[.,][0-9]+)?)")
        val seriesMatch = seriesRegex.find(statsText)
        val series = seriesMatch?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotBlank() }
        val seriesNumber = seriesMatch?.groupValues?.getOrNull(2)?.replace(',', '.')?.toFloatOrNull()
        val publicationStatus = stats?.selectFirst(".label")?.text()?.trim()?.takeIf { it.isNotBlank() }
        val firstPublished = doc.select(".work-details-accordion tr").firstOrNull { row ->
            row.select("td").firstOrNull()?.text()?.trim()?.startsWith("Впервые опубликовано") == true
        }?.selectFirst("[data-time]")?.attr("data-time")
        val year = firstPublished?.take(4)?.toIntOrNull()?.takeIf { it in 1000..9999 }
        val textCharacters = Regex("([0-9][0-9\\s\\u00A0]{3,})\\s*зн\\.").find(statsText)?.groupValues?.getOrNull(1)
            ?.filter(Char::isDigit)?.toLongOrNull()
        return RemoteBook(
            source = source,
            externalId = id,
            url = "$SITE_URL/work/$id",
            title = title,
            authors = authors,
            coverUrl = cover,
            annotation = annotation,
            genres = genres,
            tags = tags,
            series = series,
            seriesNumber = seriesNumber,
            publicationStatus = publicationStatus,
            publicationYear = year,
            textCharacters = textCharacters,
            detailLoaded = true,
        )
    }

    private fun workId(urlOrId: String): String? {
        if (urlOrId.all(Char::isDigit) && urlOrId.isNotBlank()) return urlOrId
        return Regex("author\\.today/+work/(\\d+)", RegexOption.IGNORE_CASE).find(urlOrId)?.groupValues?.getOrNull(1)
    }

    private fun parseChecked(html: String, baseUrl: String): Document {
        val doc = Jsoup.parse(html, baseUrl)
        val title = doc.title().lowercase(Locale.ROOT)
        if (title.contains("just a moment") || title.contains("access denied") || title.contains("доступ ограничен")) {
            throw SourceException(SourceFailure.RESTRICTED)
        }
        return doc
    }

    private suspend fun safeCall(block: suspend () -> List<RemoteBook>): SourceSearchResult = try {
        SourceSearchResult.Success(block())
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (e: SourceException) {
        SourceSearchResult.Failure(e.failure, e.httpCode)
    } catch (e: Exception) {
        SourceSearchResult.Failure(classify(e))
    }

    private fun Response<ResponseBody>.requireText(): String {
        if (!isSuccessful) throw SourceException(httpStatus())
        return body()?.use { it.string() } ?: throw SourceException(SourceFailure.PARSE_ERROR)
    }

    private fun Response<*>?.httpStatus(): SourceFailure = when (this?.code()) {
        401, 403, 429 -> SourceFailure.RESTRICTED
        404 -> SourceFailure.NOT_FOUND
        else -> SourceFailure.HTTP_ERROR
    }

    private fun classify(e: Exception): SourceFailure = when (e) {
        is UnknownHostException, is ConnectException -> SourceFailure.OFFLINE
        is SocketTimeoutException -> SourceFailure.TIMEOUT
        is IOException -> SourceFailure.OFFLINE
        else -> SourceFailure.PARSE_ERROR
    }

    companion object {
        const val BASE_URL = "https://author.today/"
        const val SITE_URL = "https://author.today"
    }
}

/**
 * Searchfloor adapter. Search cards contain public bibliographic metadata;
 * the description endpoint returns plain text. Covers are loaded from the public cover URL.
 */
@Singleton
class SearchfloorAdapter @Inject constructor(
    private val api: SearchfloorApi,
) : BookSourceAdapter {
    override val source: SourceType = SourceType.SEARCHFLOOR

    override suspend fun search(query: String): SourceSearchResult = safeCall {
        if (query.isBlank()) return@safeCall emptyList()
        val html = api.search(query).requireText()
        val doc = parseChecked(html)
        doc.select("div.list-group.list-group-flush > div.mb-3[id^=book]").mapNotNull { block ->
            parseCard(block)
        }.distinctBy { it.externalId }
    }

    override suspend fun fetch(url: String): SourceSearchResult = safeCall {
        val id = bookId(url) ?: throw SourceException(SourceFailure.UNSUPPORTED_URL)
        val html = api.book(id).requireText()
        val doc = parseChecked(html)
        val block = doc.selectFirst("div[id=book$id]") ?: doc.selectFirst("div[id^=book]")
        val base = if (block != null) parseCard(block, expectedId = id) else null
        val annotation = runCatching { api.annotation(id).requireText().trim() }.getOrNull()?.takeIf { it.isNotBlank() }
        val book = (base ?: RemoteBook(source, id, "$SITE_URL/b/$id", title = "", coverUrl = "$SITE_URL/cover/$id"))
            .copy(
                annotation = annotation,
                coverUrl = "$SITE_URL/cover/$id",
                url = "$SITE_URL/b/$id",
                detailLoaded = true,
            )
        listOf(book)
    }

    /**
     * A search card already contains all public fields from /b/{id}; only the plain-text
     * annotation comes from a separate public endpoint. Avoids a slow second HTML request
     * for every result while still loading the complete public description.
     */
    override suspend fun enrich(card: RemoteBook): SourceSearchResult {
        if (card.detailLoaded) return SourceSearchResult.Success(listOf(card))
        return try {
            val annotation = api.annotation(card.externalId).requireText().trim()
            SourceSearchResult.Success(
                listOf(
                    card.copy(
                        annotation = annotation.takeIf { it.isNotBlank() } ?: card.annotation,
                        detailLoaded = true,
                    )
                )
            )
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            // A changed annotation endpoint must not hide the rest of the public page.
            fetch(card.url)
        }
    }

    private fun parseCard(block: Element, expectedId: String? = null): RemoteBook? {
        val id = expectedId ?: block.id().removePrefix("book").takeIf { it.all(Char::isDigit) && it.isNotBlank() }
            ?: block.selectFirst("a[href^=/b/]")?.attr("href")?.substringAfterLast('/')?.takeIf { it.all(Char::isDigit) }
            ?: return null
        val link = block.selectFirst("a[href=/b/$id]") ?: block.selectFirst("p a[href^=/b/]")
        val fallbackTitle = if (expectedId != null) {
            block.ownerDocument()?.title()?.substringBefore(" / ")?.trim().orEmpty()
        } else ""
        val title = link?.text()?.trim()?.takeIf { it.isNotBlank() }
            ?: block.selectFirst("h3")?.text()?.trim()?.takeIf { it.isNotBlank() }
            ?: fallbackTitle.takeIf { it.isNotBlank() }
            ?: return null
        val authors = block.select("a[href^='/a/']").map { it.text().trim() }.filter { it.isNotBlank() }.distinct()
        val seriesEl = block.selectFirst("a[data-bs-title='Серия']")
        val series = seriesEl?.text()?.trim()?.takeIf { it.isNotBlank() }
        val seriesNumber = block.selectFirst("span[data-bs-title='Номер в серии']")?.text()?.replace(',', '.')?.trim()?.toFloatOrNull()
        val genres = block.select("p.text-secondary a, p.mb-0.text-secondary a").map { it.text().trim() }.filter { it.isNotBlank() }.distinct()
        val publicationStatus = block.selectFirst("span[data-bs-title='Статус книги']")?.text()?.trim()?.takeIf { it.isNotBlank() }
        val textCharacters = block.selectFirst("span[data-bs-title='Размер книги']")?.text()
            ?.filter(Char::isDigit)?.toLongOrNull()
        return RemoteBook(
            source = source,
            externalId = id,
            url = "$SITE_URL/b/$id",
            title = title,
            authors = authors,
            coverUrl = "$SITE_URL/cover/$id",
            genres = genres,
            series = series,
            seriesNumber = seriesNumber,
            publicationStatus = publicationStatus,
            textCharacters = textCharacters,
        )
    }

    private fun bookId(urlOrId: String): String? {
        if (urlOrId.all(Char::isDigit) && urlOrId.isNotBlank()) return urlOrId
        return Regex("searchfloor\\.org/+(?:b|book-reader)/(\\d+)", RegexOption.IGNORE_CASE).find(urlOrId)?.groupValues?.getOrNull(1)
    }

    private fun parseChecked(html: String): Document {
        val doc = Jsoup.parse(html, BASE_URL)
        val title = doc.title().lowercase(Locale.ROOT)
        if (title.contains("just a moment") || title.contains("access denied") || title.contains("доступ ограничен")) {
            throw SourceException(SourceFailure.RESTRICTED)
        }
        return doc
    }

    private suspend fun safeCall(block: suspend () -> List<RemoteBook>): SourceSearchResult = try {
        SourceSearchResult.Success(block())
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (e: SourceException) {
        SourceSearchResult.Failure(e.failure, e.httpCode)
    } catch (e: Exception) {
        SourceSearchResult.Failure(classify(e))
    }

    private fun Response<ResponseBody>.requireText(): String {
        if (!isSuccessful) throw SourceException(httpStatus())
        return body()?.use { it.string() } ?: throw SourceException(SourceFailure.PARSE_ERROR)
    }

    private fun Response<*>?.httpStatus(): SourceFailure = when (this?.code()) {
        401, 403, 429 -> SourceFailure.RESTRICTED
        404 -> SourceFailure.NOT_FOUND
        else -> SourceFailure.HTTP_ERROR
    }

    private fun classify(e: Exception): SourceFailure = when (e) {
        is UnknownHostException, is ConnectException -> SourceFailure.OFFLINE
        is SocketTimeoutException -> SourceFailure.TIMEOUT
        is IOException -> SourceFailure.OFFLINE
        else -> SourceFailure.PARSE_ERROR
    }

    companion object {
        const val BASE_URL = "https://searchfloor.org/"
        const val SITE_URL = "https://searchfloor.org"
    }
}

data class SourceError(val source: SourceType, val reason: SourceFailure, val httpCode: Int? = null)
data class SearchOutcome(val results: List<RemoteBook>, val errors: List<SourceError> = emptyList())

@Singleton
class MetadataSearchService @Inject constructor(
    private val authorToday: AuthorTodayAdapter,
    private val searchfloor: SearchfloorAdapter,
    private val litmir: LitmirAdapter,
    private val litnet: LitnetAdapter,
    private val royallib: RoyallibAdapter,
    private val flibusta: FlibustaAdapter,
    private val fantasyWorlds: FantasyWorldsAdapter,
    private val settingsRepository: SettingsRepository,
) {
    suspend fun search(query: String, only: Set<SourceType>? = null): SearchOutcome = coroutineScope {
        val clean = query.trim().take(300)
        if (clean.isBlank()) return@coroutineScope SearchOutcome(emptyList())
        val settings = settingsRepository.settings.first()
        val enabled = (only ?: settings.enabledSources).intersect(settings.enabledSources)
        if (enabled.isEmpty()) {
            return@coroutineScope SearchOutcome(emptyList(), listOf(SourceError(SourceType.AUTHOR_TODAY, SourceFailure.DISABLED)))
        }
        val adapters = listOf<BookSourceAdapter>(authorToday, searchfloor, litmir, litnet, royallib, flibusta, fantasyWorlds)
            .filter { it.source in enabled }
        val outcomes = adapters.map { adapter -> async { adapter.source to adapter.search(clean) } }.awaitAll()
        val errors = mutableListOf<SourceError>()
        val results = mutableListOf<RemoteBook>()
        outcomes.forEach { (source, outcome) ->
            when (outcome) {
                is SourceSearchResult.Success -> results += outcome.books.map { it.copy(score = relevance(clean, it)) }
                is SourceSearchResult.Failure -> errors += SourceError(source, outcome.reason, outcome.httpCode)
            }
        }
        val priority = settings.sourcePriority
        val sorted = results.filter { it.score > 0f || clean.length <= 2 }.distinctBy { it.externalId to it.source }
            .sortedWith(compareByDescending<RemoteBook> { it.score }.thenBy { priority.indexOf(it.source).let { i -> if (i < 0) 99 else i } })
        SearchOutcome(sorted, errors)
    }

    suspend fun fetch(url: String): SearchOutcome = coroutineScope {
        val clean = url.trim()
        if (!clean.startsWith("http://") && !clean.startsWith("https://")) {
            return@coroutineScope SearchOutcome(emptyList(), listOf(SourceError(SourceType.URL, SourceFailure.UNSUPPORTED_URL)))
        }
        val host = runCatching { URI(clean).host?.lowercase(Locale.ROOT) }.getOrNull()
        val adapter: BookSourceAdapter = when (host) {
            "author.today", "www.author.today" -> authorToday
            "searchfloor.org", "www.searchfloor.org" -> searchfloor
            "litmir.club", "www.litmir.club" -> litmir
            "litnet.com", "www.litnet.com" -> litnet
            "royallib.com", "www.royallib.com" -> royallib
            "flibusta.site", "www.flibusta.site" -> flibusta
            "fantasy-worlds.org", "www.fantasy-worlds.org" -> fantasyWorlds
            else -> return@coroutineScope SearchOutcome(emptyList(), listOf(SourceError(SourceType.URL, SourceFailure.UNSUPPORTED_URL)))
        }
        when (val outcome = adapter.fetch(clean)) {
            is SourceSearchResult.Success -> SearchOutcome(outcome.books.filter { it.title.isNotBlank() }.map { it.copy(score = 1f) })
            is SourceSearchResult.Failure -> SearchOutcome(emptyList(), listOf(SourceError(adapter.source, outcome.reason, outcome.httpCode)))
        }
    }

    private fun adapterFor(source: SourceType): BookSourceAdapter? = when (source) {
        SourceType.AUTHOR_TODAY -> authorToday
        SourceType.SEARCHFLOOR -> searchfloor
        SourceType.LITMIR -> litmir
        SourceType.LITNET -> litnet
        SourceType.ROYALLIB -> royallib
        SourceType.FLIBUSTA -> flibusta
        SourceType.FANTASY_WORLDS -> fantasyWorlds
        else -> null
    }

    /**
     * Loads the public book page for a list result. If the page cannot be loaded,
     * the original search card is returned unchanged and the caller shows an error.
     */
    suspend fun enrichDetails(card: RemoteBook): RemoteBook {
        if (card.detailLoaded) return card
        val adapter = adapterFor(card.source) ?: return card
        return when (val outcome = adapter.enrich(card)) {
            is SourceSearchResult.Success -> outcome.books.firstOrNull()
                ?.takeIf { it.title.isNotBlank() }
                ?.let { MetadataMerger.mergeRemoteDetails(card, it) }
                ?: card
            is SourceSearchResult.Failure -> card
        }
    }

    private fun relevance(query: String, book: RemoteBook): Float {
        val q = query.trim().lowercase(Locale.ROOT)
        val isbnQuery = q.normalizedIsbn()
        if (isbnQuery.length in 10..13 && book.isbn?.normalizedIsbn() == isbnQuery) return 1.2f
        val title = book.title.normalizedTitle()
        val qNorm = query.normalizedTitle()
        val author = book.authors.joinToString(" ").normalized()
        val series = book.series.orEmpty().normalized()
        val all = "$title $author $series"
        val tokens = qNorm.split(Regex("\\s+")).filter { it.length > 1 }
        return when {
            title == qNorm -> 1.0f
            qNorm.isNotBlank() && title.contains(qNorm) -> 0.9f
            tokens.isNotEmpty() && tokens.all { title.contains(it) } -> 0.78f
            qNorm.isNotBlank() && qNorm.length > 5 && title.length > 5 && qNorm.contains(title) -> 0.68f
            tokens.isNotEmpty() && tokens.all { all.contains(it) } -> 0.55f
            qNorm.isNotBlank() && author.contains(qNorm) -> 0.35f
            else -> 0f
        }
    }
}
