package ru.chitatelsky.dnevnik.data.remote

import okhttp3.ResponseBody
import org.jsoup.nodes.Element
import org.jsoup.nodes.TextNode
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query
import ru.chitatelsky.dnevnik.data.model.RemoteBook
import ru.chitatelsky.dnevnik.data.model.SourceType
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

interface FantasyWorldsApi {
    @GET("search/")
    suspend fun search(@Query("q") query: String): Response<ResponseBody>

    @GET("lib/id{id}/")
    suspend fun book(@Path("id") id: String): Response<ResponseBody>
}

/**
 * Fantasy Worlds (fantasy-worlds.org) public library catalogue.
 *
 * Search cards already contain the bibliography and annotation, but tags live only on
 * the selected book page, so enrich() loads that page once the user picks a result.
 * The site has no genre taxonomy on book pages: its "Теги" are stored as keywords.
 */
@Singleton
class FantasyWorldsAdapter @Inject constructor(
    private val api: FantasyWorldsApi,
) : BookSourceAdapter {
    override val source: SourceType = SourceType.FANTASY_WORLDS

    override suspend fun search(query: String): SourceSearchResult = sourceHtmlCall {
        if (query.isBlank()) return@sourceHtmlCall emptyList()
        val html = api.search(query).requireSourceText()
        val doc = parseSourceHtml(html, BASE_URL)
        doc.select("div[itemtype*=schema.org/Book]")
            .mapNotNull { block -> parseBook(block, detailLoaded = false) }
            .distinctBy { it.externalId }
    }

    override suspend fun fetch(url: String): SourceSearchResult = sourceHtmlCall {
        val id = bookId(url) ?: throw SourceException(SourceFailure.UNSUPPORTED_URL)
        val html = api.book(id).requireSourceText()
        val doc = parseSourceHtml(html, BASE_URL)
        val block = doc.selectFirst("div[itemtype*=schema.org/Book]") ?: return@sourceHtmlCall emptyList()
        listOfNotNull(parseBook(block, detailLoaded = true))
    }

    override suspend fun enrich(card: RemoteBook): SourceSearchResult = fetch(card.url)

    private fun parseBook(block: Element, detailLoaded: Boolean): RemoteBook? {
        val titleLink = block.selectFirst("div.news_title a[href*=/lib/id]")
            ?: block.selectFirst("a[href*=/lib/id]")
            ?: return null
        val id = bookId(titleLink.attr("href"))?.takeIf { it.isNotBlank() } ?: return null
        val title = block.selectFirst("span[itemprop=name]")?.sourceText()?.takeIf { it.isNotBlank() }
            ?: return null
        val authors = block.select("a[itemprop=author]")
            .map { cleanAuthorName(it.sourceText()) }
            .filter { it.isNotBlank() }
            .distinct()
        val cover = block.selectFirst("img[itemprop=image]")?.let { img ->
            absoluteSourceUrl(BASE_URL, img.attr("data-src").ifBlank { img.attr("src") })
        }
        val annotation = block.selectFirst("span[itemprop=description]")?.sourceText()?.takeIf { it.isNotBlank() }
        val seriesLinks = block.select("a[href*=/series/id]")
        val series = seriesLinks.lastOrNull()?.sourceText()?.takeIf { it.isNotBlank() }
        val seriesNumber = labelValue(block, "Номер книги в серии")
            ?.replace(',', '.')
            ?.trim()
            ?.toFloatOrNull()
        val year = labelValue(block, "Год")?.let(::sourceYear)
        val isbn = block.selectFirst("span[itemprop=isbn]")?.sourceText()?.takeIf { it.isNotBlank() }
            ?: labelValue(block, "ISBN")?.takeIf { it.isNotBlank() }
        val tags = block.select("a[href*=/lib/tag]")
            .map { it.sourceText() }
            .filter { it.isNotBlank() }
            .distinct()
        val language = block.selectFirst("meta[itemprop=inLanguage]")?.attr("content")?.let(::languageLabel)
        return RemoteBook(
            source = source,
            externalId = id,
            url = "$SITE_URL/lib/id$id/",
            title = title,
            authors = authors,
            coverUrl = cover,
            annotation = annotation,
            tags = tags,
            series = series,
            seriesNumber = seriesNumber,
            publicationYear = year,
            isbn = isbn,
            language = language,
            detailLoaded = detailLoaded,
        )
    }

    /** Reads a value after a bold label such as «<b>Год:</b> 2013» or «<b>Номер книги в серии:</b> 13». */
    private fun labelValue(container: Element, label: String): String? {
        val bold = container.select("b").firstOrNull {
            it.sourceText().removeSuffix(":").trim().equals(label, ignoreCase = true)
        } ?: return null
        val value = StringBuilder()
        var sibling = bold.nextSibling()
        while (sibling != null) {
            when (sibling) {
                is TextNode -> value.append(sibling.text())
                is Element -> {
                    if (sibling.tagName() == "b") break
                    if (sibling.tagName() != "br") value.append(' ').append(sibling.sourceText())
                }
            }
            sibling = sibling.nextSibling()
        }
        return value.toString().replace('\u00A0', ' ').trim().trim(':').trim().takeIf { it.isNotBlank() }
    }

    private fun languageLabel(code: String?): String? {
        val raw = code?.trim()?.takeIf { it.isNotBlank() } ?: return null
        return when (raw.substringBefore('-').lowercase(Locale.ROOT)) {
            "ru" -> "русский"
            "en" -> "английский"
            "uk" -> "украинский"
            "be" -> "белорусский"
            "de" -> "немецкий"
            "fr" -> "французский"
            "es" -> "испанский"
            "pl" -> "польский"
            else -> raw
        }
    }

    private fun bookId(value: String): String? {
        val raw = value.trim()
        if (raw.all(Char::isDigit) && raw.isNotBlank()) return raw
        return Regex("/lib/id(\\d+)(?:/|$|\\?|#)", RegexOption.IGNORE_CASE)
            .find(raw)?.groupValues?.getOrNull(1)
    }

    companion object {
        const val BASE_URL = "https://fantasy-worlds.org/"
        const val SITE_URL = "https://fantasy-worlds.org"
    }
}
