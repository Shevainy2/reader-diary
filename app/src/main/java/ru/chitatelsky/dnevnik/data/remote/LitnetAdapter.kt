package ru.chitatelsky.dnevnik.data.remote

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import okhttp3.ResponseBody
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query
import ru.chitatelsky.dnevnik.data.model.RemoteBook
import ru.chitatelsky.dnevnik.data.model.SourceType
import java.net.URI
import javax.inject.Inject
import javax.inject.Singleton

interface LitnetApi {
    @GET("search")
    suspend fun search(@Query("q") query: String): Response<ResponseBody>

    @GET("ru/book/{slug}")
    suspend fun book(@Path("slug") slug: String): Response<ResponseBody>
}

@Singleton
class LitnetAdapter @Inject constructor(
    private val api: LitnetApi,
) : BookSourceAdapter {
    override val source: SourceType = SourceType.LITNET

    override suspend fun search(query: String): SourceSearchResult = sourceHtmlCall {
        if (query.isBlank()) return@sourceHtmlCall emptyList()
        val html = api.search(query).requireSourceText()
        val doc = parseSourceHtml(html, BASE_URL)
        doc.select("div.js-book-item").mapNotNull { card -> parseCard(card) }.distinctBy { it.externalId }
    }

    override suspend fun fetch(url: String): SourceSearchResult = sourceHtmlCall {
        val slug = slugFromUrl(url) ?: throw SourceException(SourceFailure.UNSUPPORTED_URL)
        val html = api.book(slug).requireSourceText()
        val doc = parseSourceHtml(html, BASE_URL)
        listOfNotNull(parseDetail(doc, slug))
    }

    override suspend fun enrich(card: RemoteBook): SourceSearchResult = fetch(card.url)

    private fun parseCard(card: Element): RemoteBook? {
        val titleLink = card.selectFirst("h3.bookCard-title a") ?: return null
        val title = titleLink.sourceText().takeIf { it.isNotBlank() } ?: return null
        val href = titleLink.attr("href").takeIf { it.isNotBlank() } ?: return null
        val url = absoluteSourceUrl(BASE_URL, href) ?: return null
        val id = card.attr("data-bookitemid").takeIf { it.isNotBlank() }
            ?: Regex("-b(\\d+)(?:$|[?#])").find(href)?.groupValues?.getOrNull(1)
            ?: return null
        val authors = card.select("a.bookCard-author").map { cleanAuthorName(it.sourceText()) }
            .filter { it.isNotBlank() }.distinct()
        val cover = card.selectFirst("a.bookCard-img img")?.let { image ->
            absoluteSourceUrl(BASE_URL, image.attr("data-src").ifBlank { image.attr("src") })
        }
        val tags = card.select("ul.bookCard-tags li a").map { it.sourceText() }.filter { it.isNotBlank() }.distinct()
        val pages = card.select(".bookCard-footer span").map { it.sourceText() }
            .firstNotNullOfOrNull { text ->
                Regex("(\\d+)\\s*стр\\.").find(text)?.groupValues?.getOrNull(1)?.toIntOrNull()
            }?.takeIf { it > 0 }

        return RemoteBook(
            source = source,
            externalId = id,
            url = url,
            title = title,
            authors = authors,
            coverUrl = cover,
            tags = tags,
            totalPages = pages,
        )
    }

    private fun parseDetail(doc: Document, slug: String): RemoteBook? {
        val book = findBookJsonLd(doc)
        val title = book?.string("name")?.takeIf { it.isNotBlank() }
            ?: doc.selectFirst("h1.book-title")?.sourceText()?.takeIf { it.isNotBlank() }
            ?: doc.selectFirst("meta[property=og:title]")?.attr("content")?.trim()?.takeIf { it.isNotBlank() }
            ?: return null
        val authors = book?.persons("author").orEmpty().ifEmpty {
            doc.select("a.author").map { it.sourceText() }.filter { it.isNotBlank() }.distinct()
        }
        val annotation = book?.string("description")?.takeIf { it.isNotBlank() }
            ?: doc.selectFirst(".book_annotation")?.sourceText()?.takeIf { it.isNotBlank() }
            ?: doc.selectFirst(".bp-annotation")?.sourceText()?.takeIf { it.isNotBlank() }
        val genres = book?.strings("genre").orEmpty()
        val datePublished = book?.string("datePublished")
        val year = datePublished?.let(::sourceYear)
        val cover = book?.string("image")?.let { absoluteSourceUrl(BASE_URL, it) }
            ?: doc.selectFirst("meta[property=og:image]")?.attr("content")?.let { absoluteSourceUrl(BASE_URL, it) }
        val head = doc.selectFirst("div.book-head-content")
        val tagBlock = head?.select("div.bp-bookTag")?.firstOrNull { it.text().contains("В тексте есть", ignoreCase = true) }
        val tags = tagBlock?.select(".bp-bookTag-name")?.flatMap { element ->
            element.sourceText().split(',').map { it.trim() }
        }?.filter { it.isNotBlank() }?.distinct().orEmpty()
        val bookInfo = doc.selectFirst(".bp-bookInfo")
        val status = bookInfo?.select("p")?.map { it.sourceText() }?.firstOrNull { it.isNotBlank() }
            ?.takeIf { !it.contains(":") }
        val pages = bookInfo?.sourceText()?.let { text ->
            Regex("(\\d[\\d\\s\\u00A0]*)\\s*стр\\.").find(text)?.groupValues?.getOrNull(1)
                ?.filter(Char::isDigit)?.toIntOrNull()
        }?.takeIf { it > 0 }
        val cycleBlock = doc.selectFirst(".bp-book-series-slider")
        val series = cycleBlock?.selectFirst(".widget-title")?.sourceText()?.takeIf { it.isNotBlank() }
        val seriesNumber = cycleBlock?.selectFirst(".currentCycleBook .numberCycleBook")?.sourceText()
            ?.let { Regex("(\\d+(?:[.,]\\d+)?)").find(it)?.groupValues?.getOrNull(1)?.replace(',', '.')?.toFloatOrNull() }
        val canonicalUrl = (book?.string("url")?.takeIf { it.startsWith("http") }
            ?: absoluteSourceUrl(BASE_URL, "/ru/book/$slug")) ?: "$SITE_URL/ru/book/$slug"
        val id = Regex("-b(\\d+)(?:$|[?#])").find(slug)?.groupValues?.getOrNull(1)
            ?: Regex("-b(\\d+)(?:$|[?#/])").find(canonicalUrl)?.groupValues?.getOrNull(1)
            ?: slug

        return RemoteBook(
            source = source,
            externalId = id,
            url = canonicalUrl,
            title = title,
            authors = authors,
            coverUrl = cover,
            annotation = annotation,
            genres = genres.distinct(),
            tags = tags,
            series = series,
            seriesNumber = if (series != null) seriesNumber else null,
            publicationStatus = status,
            publicationYear = year,
            totalPages = pages,
            detailLoaded = true,
        )
    }

    private fun findBookJsonLd(doc: Document): JsonObject? {
        for (script in doc.select("script[type=application/ld+json]")) {
            val root = runCatching { JsonParser.parseString(script.data()).asJsonObject }.getOrNull() ?: continue
            val graph = root.get("graph") ?: root.get("@graph")
            val candidates = when {
                graph is JsonArray -> graph.filter { it.isJsonObject }.map { it.asJsonObject }
                graph is JsonObject -> listOf(graph)
                else -> listOf(root)
            }
            candidates.firstOrNull { it.isBookType() }?.let { return it }
        }
        return null
    }

    private fun JsonObject.isBookType(): Boolean {
        val type = get("@type") ?: get("type") ?: return false
        return when {
            type.isJsonPrimitive -> type.asString.equals("Book", ignoreCase = true)
            type.isJsonArray -> type.asJsonArray.any { it.isJsonPrimitive && it.asString.equals("Book", ignoreCase = true) }
            else -> false
        }
    }

    private fun JsonObject.string(name: String): String? {
        val value = get(name) ?: return null
        if (value.isJsonNull) return null
        return when {
            value.isJsonPrimitive -> value.asString.takeIf { it.isNotBlank() }
            value.isJsonObject -> value.asJsonObject.string("name") ?: value.asJsonObject.string("url")
            else -> null
        }
    }

    private fun JsonObject.strings(name: String): List<String> {
        val value = get(name) ?: return emptyList()
        return when {
            value.isJsonArray -> value.asJsonArray.mapNotNull { element ->
                element.takeIf { it.isJsonPrimitive }?.asString?.trim()?.takeIf { it.isNotBlank() }
            }
            value.isJsonPrimitive -> listOf(value.asString.trim()).filter { it.isNotBlank() }
            else -> emptyList()
        }
    }

    private fun JsonObject.persons(name: String): List<String> {
        val value = get(name) ?: return emptyList()
        val items = when {
            value.isJsonArray -> value.asJsonArray.map { it }
            else -> listOf(value)
        }
        return items.mapNotNull { item ->
            when {
                item.isJsonNull -> null
                item.isJsonPrimitive -> item.asString.trim().takeIf { it.isNotBlank() }
                item.isJsonObject -> item.asJsonObject.string("name")
                else -> null
            }
        }.map(::cleanAuthorName).filter { it.isNotBlank() }.distinct()
    }

    private fun slugFromUrl(url: String): String? = runCatching {
        val segments = URI(url.trim()).path.orEmpty().split('/').filter { it.isNotBlank() }
        val bookIndex = segments.indexOf("book")
        if (bookIndex >= 0) segments.getOrNull(bookIndex + 1) else segments.lastOrNull()
    }.getOrNull()?.takeIf { it.isNotBlank() }

    companion object {
        const val BASE_URL = "https://litnet.com/"
        const val SITE_URL = "https://litnet.com"
    }
}
