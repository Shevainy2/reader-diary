package ru.chitatelsky.dnevnik

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.chitatelsky.dnevnik.ui.viewmodels.ShareTextParser
import ru.chitatelsky.dnevnik.ui.viewmodels.SharedTextDecision

class ShareTextParserTest {
    @Test fun supportedAuthorTodayUrlInSharedTextBecomesDirectSearch() {
        val decision = ShareTextParser.resolve(
            text = "Посмотрите, какая книга: https://author.today/work/652417?utm_source=share). Автор советует!",
            subject = "Хроники",
        ) as SharedTextDecision.Search
        assertEquals("https://author.today/work/652417?utm_source=share", decision.query)
        assertTrue(ShareTextParser.isSupportedUrl(decision.query))
    }

    @Test fun supportedSearchfloorUrlIsAcceptedWithTrailingQuotes() {
        val decision = ShareTextParser.resolve("«https://searchfloor.org/b/24436»", null) as SharedTextDecision.Search
        assertEquals("https://searchfloor.org/b/24436", decision.query)
        assertTrue(ShareTextParser.isSupportedUrl("https://www.searchfloor.org/b/12"))
    }

    @Test fun newCatalogUrlsAreAcceptedAsSupportedBookLinks() {
        for (url in listOf(
            "https://litmir.club/bd/?b=236484",
            "https://litnet.com/ru/book/xroniki-ilkory-kniga-pervaya-chertogi-mertvyh-b9950",
            "https://royallib.com/book/fruassar_gan/hroniki.html",
            "https://flibusta.site/b/785085",
            "https://fantasy-worlds.org/lib/id19385/",
        )) {
            assertTrue(url, ShareTextParser.isSupportedUrl(url))
            val decision = ShareTextParser.resolve("Смотрите: $url", "Книга") as SharedTextDecision.Search
            assertEquals(url, decision.query)
        }
    }

    @Test fun plainTitleAuthorAndSubjectAreCombinedIntoSearchQuery() {
        val decision = ShareTextParser.resolve(
            text = "Автор:  Мария   Соколова\nЖанр: современная проза",
            subject = "Сад поздних астр",
        ) as SharedTextDecision.Search
        assertEquals("Сад поздних астр Автор: Мария Соколова Жанр: современная проза", decision.query)
    }

    @Test fun unsupportedStoreUrlFallsBackToRemainingTitleOrSubject() {
        val withRemainder = ShareTextParser.resolve(
            "Купить книгу «Тихий берег»: https://example.com/books/123", null,
        ) as SharedTextDecision.Search
        assertEquals("Купить книгу «Тихий берег»:", withRemainder.query)
        assertFalse(ShareTextParser.isSupportedUrl("https://example.com/books/123"))

        val withSubjectOnly = ShareTextParser.resolve(
            "https://example.com/books/123", "Тихий берег — Иван Соколов",
        ) as SharedTextDecision.Search
        assertEquals("Тихий берег — Иван Соколов", withSubjectOnly.query)
    }

    @Test fun unsupportedUrlWithoutAnyTitleReportsClearMessage() {
        val decision = ShareTextParser.resolve("https://example.com/books/123", null) as SharedTextDecision.Unsupported
        assertTrue(decision.message.contains("не поддерживается"))
        assertTrue(decision.message.contains("FB2"))
    }

    @Test fun blankShareHasNoDecision() {
        assertNull(ShareTextParser.resolve(null, null))
        assertNull(ShareTextParser.resolve("  \n\t ", ""))
    }

    @Test fun extractsMultipleUrlsAndTrimsCommonPunctuation() {
        val urls = ShareTextParser.extractUrls("(https://author.today/work/1), https://author.today/work/2.")
        assertEquals(listOf("https://author.today/work/1", "https://author.today/work/2"), urls)
    }
}
