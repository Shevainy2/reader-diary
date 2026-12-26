package ru.chitatelsky.dnevnik

import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response
import ru.chitatelsky.dnevnik.data.remote.FantasyWorldsAdapter
import ru.chitatelsky.dnevnik.data.remote.FantasyWorldsApi
import ru.chitatelsky.dnevnik.data.remote.SourceSearchResult

class FantasyWorldsAdapterTest {
    private val searchHtml = """
        <html><head><title>Результаты поиска</title></head><body>
        <div itemscope="itemscope" itemtype="http://schema.org/Book">
          <meta itemprop="bookFormat" content="EBook/fb2"/>
          <meta itemprop="inLanguage" content="ru" />
          <table><tr><td><div class="news_title"><a href='/lib/id27917/'>Джозеф Дилейни — Месть Ведьмака</h1></div></td></tr></table>
          <table class="news_body"><tr><td><table><tr><td>
            <a href="/img/full/279/27917.jpg"><img src="/img/preview/279/27917.jpg" itemprop="image" alt="Месть Ведьмака" /></a>
          </td></tr></table></td><td><span><p>
            <b>Автор:</b> <a itemprop="author" href="/author/id2460/">Джозеф Дилейни</a>
            <br/><b>Название:</b> <span itemprop="name">Месть Ведьмака</span>
            <br/><b>Оригинальное название:</b> The Spook's Revenge
            <br/><b>Серия:</b> <a href='/series/id4794/'>Вселенная Ученика Ведьмака</a>: <a href='/series/id4011/'>Ученик ведьмака</a>
            <br/><b>Номер книги в серии:</b> 13
            <br/><b>Год:</b> 2013
            <br/><b>ISBN:</b> <span itemprop="isbn">978-5-699-97387-3</span>
          </p><p><b>Аннотация на книгу «Месть Ведьмака»:</b><br/>
            <span itemprop="description">Приближается Хэллоуин. Том Уорд не собирается сдаваться.</span>
          </p></span></td></tr></table>
        </div>
        </body></html>
    """.trimIndent()

    private val detailHtml = searchHtml.replace(
        "<br/><b>ISBN:</b>",
        "<br/><b>Теги:</b> <a href='/lib/tag59/'>становление героя</a> <a href='/lib/tag72/'>магические способности</a><br/><b>ISBN:</b>",
    )

    @Test fun searchCardParsesFantasyWorldsMetadataAndIsMarkedForEnrichment() = runTest {
        val api = FakeFantasyWorldsApi(searchHtml, detailHtml)
        val adapter = FantasyWorldsAdapter(api)
        val found = adapter.search("ведьмак") as SourceSearchResult.Success
        val card = found.books.single()

        assertEquals("27917", card.externalId)
        assertEquals("https://fantasy-worlds.org/lib/id27917/", card.url)
        assertEquals("Месть Ведьмака", card.title)
        assertEquals(listOf("Джозеф Дилейни"), card.authors)
        assertEquals("https://fantasy-worlds.org/img/preview/279/27917.jpg", card.coverUrl)
        assertEquals("Приближается Хэллоуин. Том Уорд не собирается сдаваться.", card.annotation)
        assertEquals("Ученик ведьмака", card.series)
        assertEquals(13f, card.seriesNumber)
        assertEquals(2013, card.publicationYear)
        assertEquals("978-5-699-97387-3", card.isbn)
        assertEquals("русский", card.language)
        assertTrue("Tags are only on the book page", card.tags.isEmpty())
        assertFalse(card.detailLoaded)
    }

    @Test fun enrichFetchesTheBookPageAndAddsTags() = runTest {
        val api = FakeFantasyWorldsApi(searchHtml, detailHtml)
        val adapter = FantasyWorldsAdapter(api)
        val card = (adapter.search("ведьмак") as SourceSearchResult.Success).books.single()

        val page = (adapter.enrich(card) as SourceSearchResult.Success).books.single()
        assertEquals(listOf("27917"), api.requestedBooks)
        assertTrue(page.detailLoaded)
        assertEquals(listOf("становление героя", "магические способности"), page.tags)
        assertEquals("Месть Ведьмака", page.title)
        assertEquals(card.annotation, page.annotation)
        assertEquals(card.coverUrl, page.coverUrl)
        assertEquals(card.series, page.series)

        val direct = adapter.fetch("https://fantasy-worlds.org/lib/id27917/") as SourceSearchResult.Success
        assertTrue(direct.books.single().detailLoaded)
        assertEquals(2, api.requestedBooks.size)
    }

    private class FakeFantasyWorldsApi(
        private val searchHtml: String,
        private val detailHtml: String,
    ) : FantasyWorldsApi {
        val requestedBooks = mutableListOf<String>()

        override suspend fun search(query: String): Response<ResponseBody> = Response.success(html(searchHtml))

        override suspend fun book(id: String): Response<ResponseBody> {
            requestedBooks += id
            return Response.success(html(detailHtml))
        }

        private fun html(value: String): ResponseBody = value.toResponseBody("text/html; charset=utf-8".toMediaType())
    }
}
