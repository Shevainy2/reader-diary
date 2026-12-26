package ru.chitatelsky.dnevnik.data.remote

import okhttp3.ResponseBody
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Query
import ru.chitatelsky.dnevnik.data.model.RemoteBook
import ru.chitatelsky.dnevnik.data.model.SourceType
import javax.inject.Inject
import javax.inject.Singleton

interface LitmirApi {
    @GET("SphinxSearch")
    suspend fun search(@Query("name") query: String): Response<ResponseBody>

    @GET("bd/")
    suspend fun book(@Query("b") id: String): Response<ResponseBody>
}

@Singleton
class LitmirAdapter @Inject constructor(
    private val api: LitmirApi,
) : BookSourceAdapter {
    override val source: SourceType = SourceType.LITMIR

    override suspend fun search(query: String): SourceSearchResult = sourceHtmlCall {
        if (query.isBlank()) return@sourceHtmlCall emptyList()
        val html = api.search(query).requireSourceText()
        val doc = parseSourceHtml(html, BASE_URL)
        // SearchTab2 is the "Книги" tab; SearchTab1 mixes books, series and authors.
        val tab = doc.getElementById("SearchTab2") ?: return@sourceHtmlCall emptyList()
        tab.select("div.island").filter { container ->
            container.selectFirst("div.book_name a[href*=/bd/?b=]") != null
        }.mapNotNull { container -> parseSearchRow(container) }.distinctBy { it.externalId }
    }

    override suspend fun fetch(url: String): SourceSearchResult = sourceHtmlCall {
        val id = bookId(url) ?: throw SourceException(SourceFailure.UNSUPPORTED_URL)
        val html = api.book(id).requireSourceText()
        val doc = parseSourceHtml(html, BASE_URL)
        listOfNotNull(parseDetail(doc, id))
    }

    override suspend fun enrich(card: RemoteBook): SourceSearchResult = fetch(card.url)

    private fun parseSearchRow(row: Element): RemoteBook? {
        val link = row.selectFirst("div.book_name a[href*=/bd/?b=]") ?: return null
        val id = bookId(link.attr("href")) ?: return null
        val title = row.selectFirst("div.book_name [itemprop=name]")?.sourceText()?.takeIf { it.isNotBlank() }
            ?: link.sourceText().takeIf { it.isNotBlank() } ?: return null

        val authors = row.select("span[itemprop=author]").mapNotNull { author ->
            author.selectFirst("meta[itemprop=name]")?.attr("content")?.trim()?.takeIf { it.isNotBlank() }
                ?: author.selectFirst("a")?.sourceText()?.takeIf { it.isNotBlank() }
                ?: author.sourceText().takeIf { it.isNotBlank() }
        }.map(::cleanAuthorName).filter { it.isNotBlank() }.distinct()

        val genres = genreTexts(row)
        val cover = row.select("img").firstOrNull { image ->
            image.hasClass("lt32") || image.attr("data-src").contains("/data/Book/")
        }?.let { image ->
            val raw = image.attr("data-src").ifBlank { image.attr("src") }
            absoluteSourceUrl(BASE_URL, raw)
        }
        val series = labelValue(row, "Серия:")
        val year = labelValue(row, "Год:")?.let(::sourceYear)
        val pages = labelValue(row, "Страниц:")?.filter(Char::isDigit)?.toIntOrNull()?.takeIf { it > 0 }
        val status = publicationStatus(row.selectFirst(".desc_container")?.sourceText().orEmpty())

        return RemoteBook(
            source = source,
            externalId = id,
            url = "$SITE_URL/bd/?b=$id",
            title = title,
            authors = authors,
            coverUrl = cover,
            genres = genres,
            series = series,
            publicationStatus = status,
            publicationYear = year,
            language = labelValue(row, "Язык книги:"),
            totalPages = pages,
        )
    }

    private fun parseDetail(doc: Document, id: String): RemoteBook? {
        val main = doc.selectFirst("div.right_content div.bd_block") ?: doc
        val title = main.selectFirst("div.lt35[itemprop=name]")?.sourceText()?.takeIf { it.isNotBlank() }
            ?: doc.selectFirst("meta[property=og:title]")?.attr("content")?.trim()?.takeIf { it.isNotBlank() }
            ?: return null
        val description = main.select("div[itemprop=description]")
            .firstOrNull { it.hasAttr("jq") }
            ?: main.selectFirst("div[itemprop=description]")
        val descBlock = main.selectFirst("div.bd_desc") ?: main
        val authors = descBlock.select("[itemprop=author]").mapNotNull { author ->
            author.selectFirst("meta[itemprop=name]")?.attr("content")?.trim()?.takeIf { it.isNotBlank() }
                ?: author.selectFirst("a")?.sourceText()?.takeIf { it.isNotBlank() }
                ?: author.sourceText().takeIf { it.isNotBlank() }
        }.map(::cleanAuthorName).filter { it.isNotBlank() }.distinct()
        val genres = genreTexts(descBlock)
        val year = (labelValue(descBlock, "Год печати:") ?: labelValue(descBlock, "Год:"))?.let(::sourceYear)
        val language = labelValue(descBlock, "Язык книги:")
        val series = labelValue(descBlock, "Серия:")
        val pages = labelValue(descBlock, "Страниц:")?.filter(Char::isDigit)?.toIntOrNull()?.takeIf { it > 0 }
        val coverRaw = main.selectFirst("img[itemprop=image]")?.let { it.attr("data-src").ifBlank { it.attr("src") } }
            ?: doc.selectFirst("meta[property=og:image]")?.attr("content")
        val keywords = main.select("[jq=BookKeyword] a").map { it.sourceText() }.filter { it.isNotBlank() }.distinct()
        val status = publicationStatus(descBlock.sourceText())

        return RemoteBook(
            source = source,
            externalId = id,
            url = "$SITE_URL/bd/?b=$id",
            title = title,
            authors = authors,
            coverUrl = absoluteSourceUrl(BASE_URL, coverRaw),
            annotation = description?.sourceText()?.takeIf { it.isNotBlank() },
            genres = genres,
            tags = keywords,
            series = series,
            publicationStatus = status,
            publicationYear = year,
            language = language,
            totalPages = pages,
            detailLoaded = true,
        )
    }

    private fun genreTexts(container: Element): List<String> {
        val genres = container.select("span[itemprop=genre] a").map { it.sourceText() }.filter { it.isNotBlank() }
        if (genres.isNotEmpty()) return genres.distinct()
        return container.select("span[itemprop=genre]").map { it.sourceText() }.filter { it.isNotBlank() }.distinct()
    }

    private fun labelValue(container: Element, label: String): String? {
        val normalizedLabel = label.trim().removeSuffix(":")
        val labelElement = container.select("span.desc1").firstOrNull {
            it.sourceText().removeSuffix(":").trim() == normalizedLabel
        } ?: return null
        val sibling = labelElement.nextElementSibling()
        if (sibling != null && sibling.hasClass("desc2")) return sibling.sourceText().takeIf { it.isNotBlank() }
        val parentText = labelElement.parent()?.sourceText().orEmpty()
        return parentText.substringAfter("$normalizedLabel:", "").trim().takeIf { it.isNotBlank() }
    }

    private fun publicationStatus(text: String): String? = listOf(
        "Книга не закончена", "Книга не дописана", "Книга дописывается", "Книга закончена",
    ).firstOrNull { text.contains(it) }

    private fun bookId(value: String): String? =
        Regex("[?&]b=(\\d+)").find(value)?.groupValues?.getOrNull(1)
            ?: Regex("/bd/(\\d+)").find(value)?.groupValues?.getOrNull(1)
            ?: value.takeIf { it.all(Char::isDigit) && it.isNotBlank() }

    companion object {
        const val BASE_URL = "https://litmir.club/"
        const val SITE_URL = "https://litmir.club"
    }
}
