package ru.chitatelsky.dnevnik

import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response
import ru.chitatelsky.dnevnik.data.model.RemoteBook
import ru.chitatelsky.dnevnik.data.model.SourceType
import ru.chitatelsky.dnevnik.data.remote.AuthorTodayAdapter
import ru.chitatelsky.dnevnik.data.remote.AuthorTodayApi
import ru.chitatelsky.dnevnik.data.remote.SearchfloorAdapter
import ru.chitatelsky.dnevnik.data.remote.SearchfloorApi
import ru.chitatelsky.dnevnik.data.remote.SourceSearchResult

class RemoteSourcesTest {
    private val searchHtml = """
        <html><head><title>Поиск</title></head><body>
        <div class="workcard"><div class="work-cover"><a href="/work/652417" class="work-cover-content">
        <img data-src="https://cm.author.today/cover.jpg" class="cover-image"></a></div>
        <div class="workcard-title">Хроники</div><div class="workcard-authors">Роман Гайдук</div></div>
        </body></html>
    """.trimIndent()

    private val workHtml = """
        <html><head><title>Хроники / Роман Гайдук</title></head><body>
        <div class="work-details-header">
          <div class="work-cover"><img class="cover-image" src="https://cm.author.today/cover.jpg"></div>
          <div class="work-header-content"><h1 class="card-title">Хроники</h1>
          <div class="card-author"><span itemprop="author"><meta itemprop="name" content="Роман Гайдук"></span></div>
          <div class="work-stats"><label class="label label-success">весь текст</label>
            97 415 зн. <a href="/work/genre/postapocalyptic">Постапокалипсис</a>
            <a href="/work/genre/mystic">Мистика</a>
            <div>Цикл: <a href="/work/series/1">Г.О.Р.Н.И.Л.О.</a><span> #2</span></div>
          </div></div>
        </div>
        <div class="card-description"><div class="rich-content"><p>Полное описание со страницы книги.</p></div>
        <div class="rich-content author-notes"><p>Не должно попасть в аннотацию.</p></div></div>
        <ul class="work-tags"><li><a href="/work/tag/a">выживание</a></li><li><a href="/work/tag/b">монстры</a></li></ul>
        <div class="work-details-accordion"><table><tr><td>Впервые опубликовано</td><td><span data-time="2026-09-15T13:02:23Z"></span></td></tr></table></div>
        </body></html>
    """.trimIndent()

    @Test fun authorTodaySearchCardHasCanonicalUrlAndEnrichLoadsBookPage() = runTest {
        val api = FakeAuthorTodayApi(searchHtml, workHtml)
        val adapter = AuthorTodayAdapter(api)
        val found = adapter.search("Хроники") as SourceSearchResult.Success
        val card = found.books.single()
        assertEquals("https://author.today/work/652417", card.url)
        assertFalse("Search list must not pretend it contains full page data", card.detailLoaded)
        assertNull(card.annotation)
        assertTrue(card.genres.isEmpty())

        val enriched = adapter.enrich(card) as SourceSearchResult.Success
        val page = enriched.books.single()
        assertEquals(listOf("652417"), api.requestedWorks)
        assertTrue(page.detailLoaded)
        assertEquals("Полное описание со страницы книги.", page.annotation)
        assertEquals(listOf("Постапокалипсис", "Мистика"), page.genres)
        assertEquals(listOf("выживание", "монстры"), page.tags)
        assertEquals("Г.О.Р.Н.И.Л.О.", page.series)
        assertEquals(2f, page.seriesNumber)
        assertEquals("весь текст", page.publicationStatus)
        assertEquals(2026, page.publicationYear)
        assertEquals(97415L, page.textCharacters)
        assertEquals("https://author.today/work/652417", page.url)
    }

    @Test fun searchfloorEnrichFetchesAnnotationForListCard() = runTest {
        val api = FakeSearchfloorApi(annotation = "Аннотация из публичного API.")
        val adapter = SearchfloorAdapter(api)
        val card = RemoteBook(
            source = SourceType.SEARCHFLOOR, externalId = "24436", url = "https://searchfloor.org/b/24436",
            title = "Сплетение сфер", authors = listOf("Энни Вилова"), coverUrl = "https://searchfloor.org/cover/24436",
            genres = listOf("Фэнтези"), series = "Серия", seriesNumber = 1f, publicationStatus = "весь текст",
            textCharacters = 423567L, score = 0.8f,
        )
        val result = adapter.enrich(card) as SourceSearchResult.Success
        val enriched = result.books.single()
        assertEquals(listOf("24436"), api.annotationIds)
        assertTrue(enriched.detailLoaded)
        assertEquals("Аннотация из публичного API.", enriched.annotation)
        assertEquals(card.genres, enriched.genres)
        assertEquals(card.series, enriched.series)
        assertEquals(card.textCharacters, enriched.textCharacters)
    }

    private class FakeAuthorTodayApi(private val searchHtml: String, private val workHtml: String) : AuthorTodayApi {
        val requestedWorks = mutableListOf<String>()
        override suspend fun search(query: String): Response<ResponseBody> = Response.success(html(searchHtml))
        override suspend fun work(id: String): Response<ResponseBody> {
            requestedWorks += id
            return Response.success(html(workHtml))
        }
        private fun html(value: String): ResponseBody = value.toResponseBody("text/html; charset=utf-8".toMediaType())
    }

    private class FakeSearchfloorApi(private val annotation: String) : SearchfloorApi {
        val annotationIds = mutableListOf<String>()
        override suspend fun search(query: String): Response<ResponseBody> = Response.success("".toResponseBody())
        override suspend fun book(id: String): Response<ResponseBody> = Response.success("".toResponseBody())
        override suspend fun annotation(id: String): Response<ResponseBody> {
            annotationIds += id
            return Response.success(annotation.toResponseBody("text/plain; charset=utf-8".toMediaType()))
        }
    }
}
