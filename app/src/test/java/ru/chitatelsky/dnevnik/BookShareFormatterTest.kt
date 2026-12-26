package ru.chitatelsky.dnevnik

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.chitatelsky.dnevnik.data.db.BookEntity
import ru.chitatelsky.dnevnik.data.db.SeriesEntity
import ru.chitatelsky.dnevnik.data.model.BookFormat
import ru.chitatelsky.dnevnik.data.model.BookWithDetails
import ru.chitatelsky.dnevnik.data.model.ReadingStatus
import ru.chitatelsky.dnevnik.data.share.BookShareFormatter

class BookShareFormatterTest {
    private fun readingBook() = BookWithDetails(
        book = BookEntity(
            id = 7, title = "Тихий берег", subtitle = "Роман", annotation = "Полная аннотация книги.",
            seriesId = 3, seriesNumber = 2f, publicationYear = 2024, publisher = "Северное издательство",
            isbn = "9785000000000", language = "ru", originalLanguage = "en", translators = "Анна Переводчик",
            keywords = "море, семья", format = BookFormat.FB2, status = ReadingStatus.READING,
            currentPage = 142, totalPages = 343, rating = 4, textCharacters = 123456L,
            publicationStatus = "весь текст", sourceUrl = "https://example.org/book/7",
        ),
        authors = listOf("Иван Автор", "Мария Соавтор"),
        genres = listOf("Фэнтези", "Приключения"),
        series = SeriesEntity(id = 3, name = "Тихие истории", normalizedName = "тихие истории"),
    )

    @Test fun fullRussianShareContainsAllBookFieldsAndPersonalStatus() {
        val text = BookShareFormatter.format(readingBook(), "Отличная книга, советую.", "ru")
        for (expected in listOf(
            "Тихий берег\nРоман", "Автор: Иван Автор, Мария Соавтор", "Серия: Тихие истории • том 2",
            "Жанры: Фэнтези, Приключения", "Издательство: Северное издательство", "Год публикации: 2024",
            "ISBN: 9785000000000", "Язык произведения: ru", "Язык оригинала: en",
            "Переводчики: Анна Переводчик", "Статус публикации: весь текст", "Ключевые слова: море, семья",
            "Формат: FB2", "Страниц всего: 343", "Объём текста: 123456 знаков",
            "Аннотация:\nПолная аннотация книги.", "Мой отзыв:\nОтличная книга, советую.",
            "Статус чтения: Читаю", "Прогресс: 142 из 343 страниц (41%)", "Моя оценка: 4 из 5",
            "Источник: https://example.org/book/7",
        )) assertTrue("Missing: $expected\n$text", text.contains(expected))
    }

    @Test fun minimalBookDoesNotGetInventedFieldsOrEmptyLabels() {
        val text = BookShareFormatter.format(
            BookWithDetails(book = BookEntity(id = 1, title = "Минимальная книга")), null, "ru",
        )
        assertTrue(text.startsWith("Минимальная книга"))
        assertTrue(text.contains("Статус чтения: Хочу прочитать"))
        for (absent in listOf("Автор:", "Аннотация:", "Издательство:", "ISBN:", "Мой отзыв:", "Прогресс:", "Моя оценка:", "Источник:")) {
            assertFalse("Unexpected label $absent in:\n$text", text.contains(absent))
        }
    }

    @Test fun labelsStatusAndProgressFollowSelectedLanguage() {
        val details = readingBook()
        val english = BookShareFormatter.format(details, "A great read.", "en")
        assertTrue(english.contains("Genres: Фэнтези, Приключения"))
        assertTrue(english.contains("Reading status: Reading"))
        assertTrue(english.contains("Progress: 142 out of 343 pages (41%)"))
        assertTrue(english.contains("My rating: 4 out of 5"))
        assertTrue(english.contains("My review:\nA great read."))
        assertTrue(english.contains("Synopsis:\nПолная аннотация книги."))
        val ukrainian = BookShareFormatter.format(details, "Чудова книжка.", "uk")
        assertTrue(ukrainian.contains("Серія: Тихие истории • том 2"))
        assertTrue(ukrainian.contains("Статус читання: Читаю"))
        assertTrue(ukrainian.contains("Прогрес: 142 із 343 сторінок (41%)"))
        assertTrue(ukrainian.contains("Мій відгук:\nЧудова книжка."))
        assertTrue(ukrainian.contains("Анотація:\nПолная аннотация книги."))
    }

    @Test fun audiobookFormatIsSharedInAllLanguages() {
        val source = readingBook()
        val audio = source.copy(book = source.book.copy(format = BookFormat.AUDIO))
        assertTrue(BookShareFormatter.format(audio, null, "ru").contains("Формат: Аудиокнига"))
        assertTrue(BookShareFormatter.format(audio, null, "en").contains("Format: Audiobook"))
        assertTrue(BookShareFormatter.format(audio, null, "uk").contains("Формат: Аудіокнига"))
    }
}
