package ru.chitatelsky.dnevnik

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import ru.chitatelsky.dnevnik.data.db.BookEntity
import ru.chitatelsky.dnevnik.data.db.ReadingSessionEntity
import ru.chitatelsky.dnevnik.data.model.BookFormat
import ru.chitatelsky.dnevnik.data.model.LibraryBook
import ru.chitatelsky.dnevnik.data.model.ReadingKind
import ru.chitatelsky.dnevnik.data.model.ReadingStatus
import ru.chitatelsky.dnevnik.domain.StatsCalculator
import java.time.LocalDateTime
import java.time.ZoneOffset

class StatsCalculatorTest {
    private val utc = ZoneOffset.UTC
    private fun ts(year: Int, month: Int, day: Int = 10) = LocalDateTime.of(year, month, day, 12, 0).toInstant(utc).toEpochMilli()

    private fun book(id: Long, title: String, authors: String, genres: String, status: ReadingStatus = ReadingStatus.READ, pages: Int? = 100, rating: Int? = 4, finished: Long? = null) =
        LibraryBook(
            BookEntity(id = id, title = title, status = status, totalPages = pages, currentPage = if (status == ReadingStatus.READ) pages else 0, rating = rating, finishedAt = finished, format = BookFormat.PAPER),
            authorsText = authors, genresText = genres,
        )

    @Test fun countsEachFinishedBookOncePerYearByDefault() {
        val books = listOf(
            book(1, "A", "Иванов", "Фэнтези, Приключения", pages = 300, rating = 5, finished = ts(2025, 2)),
            book(2, "B", "Петров", "Фэнтези", pages = 200, rating = 3, finished = ts(2025, 5)),
            book(3, "C", "Иванов", "Поэзия", pages = 120, rating = null, finished = ts(2024, 5)),
            book(4, "D", "Сидоров", "Фэнтези", status = ReadingStatus.READING, pages = 400, rating = null),
        )
        val sessions = listOf(
            ReadingSessionEntity(id = 1, bookId = 1, startedAt = ts(2025, 1), finishedAt = ts(2025, 2), pagesRead = 300),
            ReadingSessionEntity(id = 2, bookId = 1, startedAt = ts(2025, 3), finishedAt = ts(2025, 6), kind = ReadingKind.REREAD, pagesRead = 300),
            ReadingSessionEntity(id = 3, bookId = 2, startedAt = ts(2025, 4), finishedAt = ts(2025, 5), pagesRead = 200),
            ReadingSessionEntity(id = 4, bookId = 3, startedAt = ts(2024, 4), finishedAt = ts(2024, 5), pagesRead = 120),
        )
        val stats = StatsCalculator.calculate(books, sessions, 2025, false, completedSeries = 2, zone = utc)
        assertEquals(4, stats.totalBooks)
        assertEquals(3, stats.readBooksTotal)
        assertEquals(2, stats.booksReadInYear) // book 1 only once, rereread ignored
        assertEquals(500, stats.pagesReadInYear)
        assertEquals(4f, stats.averageRating ?: 0f, 0.001f) // (5+3)/2
        // Default mode counts a book once in its most recent completion month (book 1 -> June).
        assertEquals(listOf(0, 0, 0, 0, 1, 1, 0, 0, 0, 0, 0, 0), stats.booksByMonth)
        assertEquals(mapOf(2024 to 1, 2025 to 2), stats.booksByYear)
        assertEquals("Фэнтези", stats.genres.first().name)
        assertEquals(2, stats.genres.first().count)
        assertEquals("Иванов", stats.favoriteAuthors.first().name)
        assertEquals(2, stats.completedSeries)
    }

    @Test fun rereadModeCountsEveryCompletedSession() {
        val books = listOf(book(1, "A", "Иванов", "Фэнтези", pages = 300, rating = 5, finished = ts(2025, 6)))
        val sessions = listOf(
            ReadingSessionEntity(id = 1, bookId = 1, startedAt = ts(2025, 1), finishedAt = ts(2025, 2), pagesRead = 300),
            ReadingSessionEntity(id = 2, bookId = 1, startedAt = ts(2025, 3), finishedAt = ts(2025, 6), kind = ReadingKind.REREAD, pagesRead = 280),
            ReadingSessionEntity(id = 3, bookId = 1, startedAt = ts(2025, 7), finishedAt = null, kind = ReadingKind.REREAD, pagesRead = 20),
        )
        val stats = StatsCalculator.calculate(books, sessions, 2025, true, zone = utc)
        assertEquals(2, stats.booksReadInYear)
        assertEquals(580, stats.pagesReadInYear)
        assertEquals(1, stats.booksByMonth[1])
        assertEquals(1, stats.booksByMonth[5])
        assertEquals(2, stats.booksByYear[2025])
    }

    @Test fun emptyYearIsSafe() {
        val stats = StatsCalculator.calculate(emptyList(), emptyList(), 2025, false, zone = utc)
        assertEquals(0, stats.booksReadInYear)
        assertEquals(0, stats.pagesReadInYear)
        assertNull(stats.averageRating)
        assertEquals(List(12) { 0 }, stats.booksByMonth)
        assertEquals(emptyList<Any>(), stats.genres)
        assertEquals(emptyList<Any>(), stats.favoriteAuthors)
    }

    @Test fun includesFinishedBooksWithoutSessionsAsLegacyEvents() {
        val books = listOf(book(1, "A", "Иванов", "Фэнтези", pages = 310, rating = 5, finished = ts(2025, 8)))
        val stats = StatsCalculator.calculate(books, emptyList(), 2025, false, zone = utc)
        assertEquals(1, stats.booksReadInYear)
        assertEquals(310, stats.pagesReadInYear)
        assertEquals(1, stats.booksByMonth[7])
    }
}
