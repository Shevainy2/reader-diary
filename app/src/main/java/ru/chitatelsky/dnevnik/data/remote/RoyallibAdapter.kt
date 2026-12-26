package ru.chitatelsky.dnevnik.data.remote

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import okhttp3.ResponseBody
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import retrofit2.Response
import retrofit2.http.Field
import retrofit2.http.FormUrlEncoded
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Url
import ru.chitatelsky.dnevnik.data.model.RemoteBook
import ru.chitatelsky.dnevnik.data.model.SourceType
import javax.inject.Inject
import javax.inject.Singleton

interface RoyallibApi {
    @FormUrlEncoded
    @POST("search/")
    suspend fun search(
        @Field("to") to: String,
        @Field("q") query: String,
    ): Response<ResponseBody>

    @GET
    suspend fun book(@Url url: String): Response<ResponseBody>
}

@Singleton
class RoyallibAdapter @Inject constructor(
    private val api: RoyallibApi,
) : BookSourceAdapter {
    override val source: SourceType = SourceType.ROYALLIB

    override suspend fun search(query: String): SourceSearchResult = sourceHtmlCall {
        val clean = query.trim()
        if (clean.length < 3) return@sourceHtmlCall emptyList()
        // The site stores the query in its PHP session and redirects to /search/title.
        // The shared in-memory CookieJar in AppModule keeps PHPSESSID across that redirect.
        val html = api.search("result", clean).requireSourceText()
        val doc = parseSourceHtml(html, BASE_URL)
        doc.select("ul#pp-list-books > li").mapNotNull { row -> parseSearchRow(row) }.distinctBy { it.externalId }
    }

    override suspend fun fetch(url: String): SourceSearchResult = sourceHtmlCall {
        val clean = url.trim().ifBlank { throw SourceException(SourceFailure.UNSUPPORTED_URL) }
        val html = api.book(clean).requireSourceText()
        val doc = parseSourceHtml(html, clean)
        listOfNotNull(parseDetail(doc, clean))
    }

    override suspend fun enrich(card: RemoteBook): SourceSearchResult = fetch(card.url)

    private fun parseSearchRow(row: Element): RemoteBook? {
        val titleLink = row.selectFirst("span.pp-btitle a[href]") ?: return null
        val title = titleLink.sourceText().takeIf { it.isNotBlank() } ?: return null
        val url = absoluteSourceUrl(BASE_URL, titleLink.attr("href")) ?: return null
        val id = titleLink.attr("data-rl-id").takeIf { it.isNotBlank() }
            ?: url.substringAfterLast('/').substringBefore('.') // stable fallback for non-numeric ids
        val authors = row.select("span.pp-bauthor a").map { cleanAuthorName(it.sourceText()) }
            .filter { it.isNotBlank() }.distinct()
            .ifEmpty { listOfNotNull(row.selectFirst("span.pp-bauthor")?.attr("title")?.trim()?.takeIf { it.isNotBlank() }) }
        return RemoteBook(
            source = source,
            externalId = id,
            url = url,
            title = title,
            authors = authors,
        )
    }

    private fun parseDetail(doc: Document, requestedUrl: String): RemoteBook? {
        val book = findBookJsonLd(doc)
        val facts = readFacts(doc)
        val title = book?.string("name")?.takeIf { it.isNotBlank() }
            ?: facts["Название"]?.takeIf { it.isNotBlank() }
            ?: doc.selectFirst("h1.bv-title")?.sourceText()?.substringAfterLast("—", "")?.trim()?.takeIf { it.isNotBlank() }
            ?: return null
        val authors = book?.persons("author").orEmpty().ifEmpty {
            facts["Автор"]?.let { listOf(it) }.orEmpty().flatMap { it.split(',').map(::cleanAuthorName) }.filter { it.isNotBlank() }
        }
        val genreText = book?.strings("genre").orEmpty().ifEmpty {
            facts["Жанр"]?.split(',').orEmpty().map { it.trim() }.filter { it.isNotBlank() }
        }
        val year = book?.string("datePublished")?.let(::sourceYear)
            ?: facts.entries.firstOrNull { it.key.startsWith("Год") }?.value?.let(::sourceYear)
        val pages = facts.entries.firstOrNull { it.key.contains("Страниц", ignoreCase = true) }?.value
            ?.filter(Char::isDigit)?.toIntOrNull()?.takeIf { it > 0 }
        val series = facts["Серия"]?.takeIf { it.isNotBlank() } ?: facts["Цикл"]?.takeIf { it.isNotBlank() }
        val seriesNumber = facts.entries.firstOrNull { it.key.contains("Номер", ignoreCase = true) }?.value
            ?.let { Regex("(\\d+(?:[.,]\\d+)?)").find(it)?.groupValues?.getOrNull(1)?.replace(',', '.')?.toFloatOrNull() }
        val cover = book?.string("image")?.let { absoluteSourceUrl(BASE_URL, it) }
            ?: doc.selectFirst("img.bv-cover")?.let { absoluteSourceUrl(BASE_URL, it.attr("src")) }
            ?: doc.selectFirst("meta[property=og:image]")?.attr("content")?.let { absoluteSourceUrl(BASE_URL, it) }
        val annotation = doc.selectFirst(".bv-annotation, [itemprop=description]")?.sourceText()?.takeIf { it.isNotBlank() }
        val canonicalUrl = book?.string("url")?.takeIf { it.startsWith("http") } ?: requestedUrl
        val id = doc.selectFirst("[data-bid]")?.attr("data-bid")?.takeIf { it.isNotBlank() }
            ?: doc.selectFirst("a[data-rl-click=book][data-rl-id]")?.attr("data-rl-id")?.takeIf { it.isNotBlank() }
            ?: requestedUrl.substringAfterLast('/').substringBefore('.')

        return RemoteBook(
            source = source,
            externalId = id,
            url = canonicalUrl,
            title = title,
            authors = authors,
            coverUrl = cover,
            annotation = annotation,
            genres = genreText.distinct(),
            series = series,
            seriesNumber = if (series != null) seriesNumber else null,
            publicationYear = year,
            publisher = facts["Издательство"]?.takeIf { it.isNotBlank() },
            isbn = facts["ISBN"]?.replace(Regex("[\\s-]"), "")?.takeIf { it.isNotBlank() },
            language = facts["Язык"]?.takeIf { it.isNotBlank() },
            totalPages = pages,
            detailLoaded = true,
        )
    }

    private fun readFacts(doc: Document): Map<String, String> {
        val result = linkedMapOf<String, String>()
        for (row in doc.select(".bv-facts tr")) {
            val label = row.selectFirst(".bv-lbl")?.sourceText()?.removeSuffix(":")?.trim().orEmpty()
            if (label.isBlank()) continue
            val cells = row.select("td")
            val value = if (cells.size > 1) cells[1].sourceText() else row.sourceText().removePrefix(label).trim(':', ' ')
            if (value.isNotBlank()) result[label] = value
        }
        return result
    }

    private fun findBookJsonLd(doc: Document): JsonObject? {
        for (script in doc.select("script[type=application/ld+json]")) {
            val root = runCatching { JsonParser.parseString(script.data()).asJsonObject }.getOrNull() ?: continue
            val graph = root.get("@graph")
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
        val type = get("@type") ?: return false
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
        val items = if (value.isJsonArray) value.asJsonArray.map { it } else listOf(value)
        return items.mapNotNull { item ->
            when {
                item.isJsonNull -> null
                item.isJsonPrimitive -> item.asString.trim().takeIf { it.isNotBlank() }
                item.isJsonObject -> item.asJsonObject.string("name")
                else -> null
            }
        }.map(::cleanAuthorName).filter { it.isNotBlank() }.distinct()
    }

    companion object {
        const val BASE_URL = "https://royallib.com/"
        const val SITE_URL = "https://royallib.com"
    }
}
