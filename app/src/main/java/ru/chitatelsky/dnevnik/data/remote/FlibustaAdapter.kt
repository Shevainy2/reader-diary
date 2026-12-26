package ru.chitatelsky.dnevnik.data.remote

import okhttp3.ResponseBody
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query
import ru.chitatelsky.dnevnik.data.model.RemoteBook
import ru.chitatelsky.dnevnik.data.model.SourceType
import javax.inject.Inject
import javax.inject.Singleton

interface FlibustaApi {
    @GET("booksearch")
    suspend fun search(@Query("ask") query: String, @Query("page") page: Int): Response<ResponseBody>

    @GET("b/{id}")
    suspend fun book(@Path("id") id: String): Response<ResponseBody>
}

@Singleton
class FlibustaAdapter @Inject constructor(
    private val api: FlibustaApi,
) : BookSourceAdapter {
    override val source: SourceType = SourceType.FLIBUSTA

    override suspend fun search(query: String): SourceSearchResult = sourceHtmlCall {
        if (query.isBlank()) return@sourceHtmlCall emptyList()
        val html = api.search(query.trim(), 1).requireSourceText()
        val doc = parseSourceHtml(html, BASE_URL)
        val main = doc.selectFirst("#main") ?: doc
        val heading = main.select("h3").firstOrNull { it.sourceText().startsWith("Найденные книги", ignoreCase = true) }
            ?: return@sourceHtmlCall emptyList()
        var sibling = heading.nextElementSibling()
        while (sibling != null && sibling.tagName() != "ul") sibling = sibling.nextElementSibling()
        val list = sibling ?: return@sourceHtmlCall emptyList()
        list.children().mapNotNull { item -> parseSearchRow(item) }.distinctBy { it.externalId }
    }

    override suspend fun fetch(url: String): SourceSearchResult = sourceHtmlCall {
        val id = bookId(url) ?: throw SourceException(SourceFailure.UNSUPPORTED_URL)
        val html = api.book(id).requireSourceText()
        val doc = parseSourceHtml(html, BASE_URL)
        listOfNotNull(parseDetail(doc, id))
    }

    override suspend fun enrich(card: RemoteBook): SourceSearchResult = fetch(card.url)

    private fun parseSearchRow(item: Element): RemoteBook? {
        val link = item.selectFirst("a[href^=/b/]") ?: return null
        val id = bookId(link.attr("href")) ?: return null
        val title = link.sourceText().takeIf { it.isNotBlank() } ?: return null
        val authors = item.select("a[href^=/a/]").map { cleanAuthorName(it.sourceText()) }
            .filter { it.isNotBlank() }.distinct()
        return RemoteBook(
            source = source,
            externalId = id,
            url = "$SITE_URL/b/$id",
            title = title,
            authors = authors,
        )
    }

    private fun parseDetail(doc: Document, id: String): RemoteBook? {
        val main = doc.selectFirst("#main") ?: doc
        val rawTitle = main.selectFirst("h1.title")?.sourceText() ?: return null
        val title = rawTitle.replace(Regex("\\s*\\((?:fb2|epub|mobi|pdf|doc|rtf|txt|html|djvu)\\)\\s*$", RegexOption.IGNORE_CASE), "").trim()
        if (title.isBlank()) return null

        val authors = main.select("a[href]").filter { link ->
            Regex("/a/\\d+/?$").containsMatchIn(link.attr("href"))
        }.map { cleanAuthorName(it.sourceText()) }.filter { it.isNotBlank() }.distinct()
        val genres = main.select("p.genre a, a.genre[href^=/g/]")
            .map { it.sourceText() }.filter { it.isNotBlank() }.distinct()
        val seriesLink = main.selectFirst("a[href^=/s/]")
        val series = seriesLink?.sourceText()?.takeIf { it.isNotBlank() }
        val seriesNumber = seriesLink?.nextSibling()?.toString()?.let { text ->
            Regex("-\\s*(\\d+(?:[.,]\\d+)?)").find(text)?.groupValues?.getOrNull(1)?.replace(',', '.')?.toFloatOrNull()
        }
        val cover = main.selectFirst("img[src^=/i/], img[alt*=Cover]")?.let { image ->
            absoluteSourceUrl(BASE_URL, image.attr("src"))
        }
        val pageText = main.selectFirst("span[style*=size]")?.sourceText()
            ?: Regex("\\d+[KК][,.]?\\d*\\s*\\d+\\s*с\\.").find(main.sourceText())?.value
        val pages = pageText?.let { text ->
            Regex("(\\d+)\\s*с\\.").find(text)?.groupValues?.getOrNull(1)?.toIntOrNull()
        }?.takeIf { it > 0 }
        val year = Regex("издание\\s+(\\d{4})\\s*г\\.").find(main.sourceText())?.groupValues?.getOrNull(1)?.toIntOrNull()

        val annotation = run {
            val header = main.select("h2").firstOrNull { it.sourceText().equals("Аннотация", ignoreCase = true) }
                ?: return@run null
            val parts = mutableListOf<String>()
            var sibling = header.nextElementSibling()
            while (sibling != null && sibling.tagName() !in setOf("hr", "form", "h2")) {
                if (sibling.tagName() == "p" || sibling.tagName() == "div") {
                    val text = sibling.sourceText()
                    if (text.isNotBlank()) parts += text
                }
                sibling = sibling.nextElementSibling()
            }
            parts.joinToString("\n\n").takeIf { it.isNotBlank() }
        }

        return RemoteBook(
            source = source,
            externalId = id,
            url = "$SITE_URL/b/$id",
            title = title,
            authors = authors,
            coverUrl = cover,
            annotation = annotation,
            genres = genres,
            series = series,
            seriesNumber = if (series != null) seriesNumber else null,
            publicationYear = year,
            totalPages = pages,
            detailLoaded = true,
        )
    }

    private fun bookId(value: String): String? =
        Regex("/b/(\\d+)").find(value)?.groupValues?.getOrNull(1)
            ?: value.trim().takeIf { it.all(Char::isDigit) && it.isNotBlank() }

    companion object {
        const val BASE_URL = "https://flibusta.site/"
        const val SITE_URL = "https://flibusta.site"
    }
}
