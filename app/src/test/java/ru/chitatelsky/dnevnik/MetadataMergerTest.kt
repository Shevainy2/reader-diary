package ru.chitatelsky.dnevnik

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.chitatelsky.dnevnik.data.model.BookDraft
import ru.chitatelsky.dnevnik.data.model.EnrichmentField
import ru.chitatelsky.dnevnik.data.model.RemoteBook
import ru.chitatelsky.dnevnik.data.model.SourceType
import ru.chitatelsky.dnevnik.data.remote.MetadataMerger

class MetadataMergerTest {
    private val base = BookDraft(
        title = "Хроники Тихого леса",
        authors = listOf("Алексей Верещагин"),
        seriesName = "Хроники Тихого леса",
        seriesNumber = 2f,
        sourceType = SourceType.FB2,
    )

    private fun remote(source: SourceType, title: String = "Хроники Тихого леса", annotation: String = "Описание", genres: List<String> = listOf("Фэнтези"), tags: List<String> = listOf("лес"), cover: String? = "https://example.org/c.jpg") =
        RemoteBook(
            source = source, externalId = "42", url = "https://example.org/work/42", title = title,
            authors = listOf("Алексей Верещагин"), annotation = annotation, genres = genres, tags = tags,
            series = "Другая серия", seriesNumber = 7f, publicationYear = 2025, publisher = "Издатель",
            isbn = "9785000000000", coverUrl = cover,
        )

    @Test fun fillsOnlyMissingFieldsAndNeverOverwritesFb2() {
        val merged = MetadataMerger.merge(
            base, SourceType.FB2,
            listOf(remote(SourceType.AUTHOR_TODAY), remote(SourceType.SEARCHFLOOR, annotation = "Другое описание")),
            listOf(SourceType.FB2, SourceType.AUTHOR_TODAY, SourceType.SEARCHFLOOR),
        )
        assertEquals("Хроники Тихого леса", merged.draft.title)
        assertEquals(listOf("Алексей Верещагин"), merged.draft.authors)
        assertEquals("Хроники Тихого леса", merged.draft.seriesName)
        assertEquals(2f, merged.draft.seriesNumber)
        assertEquals("Описание", merged.draft.annotation) // Author.Today is above Searchfloor
        assertEquals("https://example.org/c.jpg", merged.draft.coverRemoteUrl)
        assertEquals("лес", merged.draft.keywords)
        assertTrue(merged.conflicts.containsKey(EnrichmentField.ANNOTATION))
        assertTrue(merged.conflicts.containsKey(EnrichmentField.SERIES))
        assertEquals(2, merged.conflicts[EnrichmentField.ANNOTATION]!!.size)
        val history = merged.history.associateBy { it.field }
        assertEquals(SourceType.AUTHOR_TODAY, history[EnrichmentField.ANNOTATION.key]!!.source)
        assertNull(history[EnrichmentField.TITLE.key])
        assertFalse(history.keys.any { it == "series" || it == "authors" || it == "title" })
    }

    @Test fun respectsUserDefinedSourcePriority() {
        val merged = MetadataMerger.merge(
            base, SourceType.FB2,
            listOf(remote(SourceType.AUTHOR_TODAY, annotation = "Описание AT"), remote(SourceType.SEARCHFLOOR, annotation = "Описание SF")),
            listOf(SourceType.FB2, SourceType.SEARCHFLOOR, SourceType.AUTHOR_TODAY),
        )
        assertEquals("Описание SF", merged.draft.annotation)
        assertEquals(SourceType.SEARCHFLOOR, merged.history.first { it.field == "annotation" }.source)
    }

    @Test fun choosingConflictCandidateUpdatesDraftAndParsesLists() {
        var draft = base
        draft = MetadataMerger.applyFieldValue(draft, EnrichmentField.AUTHORS, "Иван Соколов, Пётр Орлов")
        assertEquals(listOf("Иван Соколов", "Пётр Орлов"), draft.authors)
        draft = MetadataMerger.applyFieldValue(draft, EnrichmentField.GENRES, "Фэнтези; Приключения")
        assertEquals(listOf("Фэнтези", "Приключения"), draft.genres)
        draft = MetadataMerger.applyFieldValue(draft, EnrichmentField.SERIES_NUMBER, "3,5")
        assertEquals(3.5f, draft.seriesNumber)
        draft = MetadataMerger.applyFieldValue(draft, EnrichmentField.YEAR, "2024")
        assertEquals(2024, draft.publicationYear)
    }

    @Test fun reportsMissingWithoutInventingValues() {
        val missing = MetadataMerger.missingFields(base)
        assertTrue(EnrichmentField.ANNOTATION in missing)
        assertTrue(EnrichmentField.COVER in missing)
        assertTrue(EnrichmentField.ISBN in missing)
        assertFalse(EnrichmentField.TITLE in missing)
        assertFalse(EnrichmentField.AUTHORS in missing)
        assertFalse(EnrichmentField.SERIES in missing)
    }

    @Test fun mergesShortSearchCardWithFullBookPage() {
        val card = RemoteBook(
            source = SourceType.AUTHOR_TODAY, externalId = "42", url = "https://author.today/work/42",
            title = "Хроники", authors = listOf("Роман Гайдук"), coverUrl = "https://example.org/card.jpg",
            genres = listOf("Карточный жанр"), score = 0.9f,
        )
        val page = RemoteBook(
            source = SourceType.AUTHOR_TODAY, externalId = "42", url = "https://author.today/work/42",
            title = "Хроники", authors = listOf("Роман Гайдук"), annotation = "Полное описание со страницы книги",
            genres = listOf("Постапокалипсис", "Мистика"), tags = listOf("выживание", "монстры"),
            series = "Г.О.Р.Н.И.Л.О.", seriesNumber = 2f, publicationStatus = "весь текст",
            publicationYear = 2026, textCharacters = 97415L, coverUrl = "https://example.org/page-cover.jpg",
            detailLoaded = true,
        )
        val merged = ru.chitatelsky.dnevnik.data.remote.MetadataMerger.mergeRemoteDetails(card, page)
        assertTrue(merged.detailLoaded)
        assertEquals("Полное описание со страницы книги", merged.annotation)
        assertEquals(listOf("Постапокалипсис", "Мистика"), merged.genres)
        assertEquals(listOf("выживание", "монстры"), merged.tags)
        assertEquals("Г.О.Р.Н.И.Л.О.", merged.series)
        assertEquals(2f, merged.seriesNumber)
        assertEquals(2026, merged.publicationYear)
        assertEquals(97415L, merged.textCharacters)
        assertEquals(0.9f, merged.score, 0.0001f)
        assertEquals("https://example.org/page-cover.jpg", merged.coverUrl)
    }

    @Test fun searchCardValuesRemainFallbackWhenPageOmitsField() {
        val card = RemoteBook(
            source = SourceType.SEARCHFLOOR, externalId = "7", url = "https://searchfloor.org/b/7",
            title = "Книга", authors = listOf("Автор"), coverUrl = "https://searchfloor.org/cover/7",
            genres = listOf("Фэнтези"), series = "Серия", seriesNumber = 1f, publicationStatus = "весь текст",
            textCharacters = 423567L, score = 0.8f,
        )
        val annotationOnly = card.copy(annotation = "Аннотация из API", detailLoaded = true)
        val merged = ru.chitatelsky.dnevnik.data.remote.MetadataMerger.mergeRemoteDetails(card, annotationOnly)
        assertEquals("Аннотация из API", merged.annotation)
        assertEquals(listOf("Фэнтези"), merged.genres)
        assertEquals("Серия", merged.series)
        assertEquals(1f, merged.seriesNumber)
        assertEquals("весь текст", merged.publicationStatus)
        assertEquals(423567L, merged.textCharacters)
        assertEquals(0.8f, merged.score, 0.0001f)
        assertEquals("https://searchfloor.org/cover/7", merged.coverUrl)
        assertTrue(merged.detailLoaded)
    }
}
