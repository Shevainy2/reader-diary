package ru.chitatelsky.dnevnik

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.chitatelsky.dnevnik.data.model.BookFormat
import ru.chitatelsky.dnevnik.data.model.LibraryFilter
import ru.chitatelsky.dnevnik.data.model.ReadingStatus
import ru.chitatelsky.dnevnik.data.model.SortMode
import ru.chitatelsky.dnevnik.data.repository.LibraryQueryBuilder
import java.time.ZoneOffset

class LibraryQueryBuilderTest {
    @Test fun searchIsParameterizedAndCoversEveryRequestedField() {
        val malicious = "%' OR 1=1; DROP TABLE books; --"
        val query = LibraryQueryBuilder.build(LibraryFilter(query = malicious), SortMode.TITLE, 50, 100, ZoneOffset.UTC)
        assertTrue(query.sql.contains("LOWER(COALESCE(b.title, '')) LIKE ? ESCAPE '\\'"))
        assertTrue(query.sql.contains("aq.name"))
        assertTrue(query.sql.contains("gq.name"))
        assertTrue(query.sql.contains("b.isbn"))
        assertTrue(query.sql.contains("b.keywords"))
        assertTrue(query.sql.contains("s.name"))
        assertFalse("User input must never be embedded in SQL text", query.sql.contains("DROP TABLE"))
        assertFalse(query.sql.contains("OR 1=1"))
        // 7 fields plus author and genre subqueries for one token, followed by limit/offset.
        assertTrue(query.sql.contains("LIMIT ? OFFSET ?"))
        assertTrue(query.argCount >= 4)
    }

    @Test fun appliesFiltersSortDirectionsAndPaging() {
        val filter = LibraryFilter(
            query = "лес",
            favoriteOnly = true,
            statuses = setOf(ReadingStatus.READING, ReadingStatus.READ),
            authors = setOf("Иванов"),
            genres = setOf("Фэнтези"),
            series = setOf("Северный цикл"),
            publicationYear = 2024,
            readingYear = 2025,
            rating = 4,
            formats = setOf(BookFormat.FB2, BookFormat.PAPER),
        )
        val query = LibraryQueryBuilder.build(filter, SortMode.RATING, 36, 72, ZoneOffset.UTC)
        assertTrue(query.sql.contains("b.status IN (?,?)"))
        assertTrue(query.sql.contains("b.favorite = 1"))
        assertTrue(query.sql.contains("aa.name IN (?)"))
        assertTrue(query.sql.contains("ga.name IN (?)"))
        assertTrue(query.sql.contains("s.name IN (?)"))
        assertTrue(query.sql.contains("b.publicationYear = ?"))
        assertTrue(query.sql.contains("b.finishedAt IS NOT NULL AND b.finishedAt >= ? AND b.finishedAt < ?"))
        assertTrue(query.sql.contains("b.rating IS NOT NULL AND b.rating >= ?"))
        assertTrue(query.sql.contains("b.format IN (?,?)"))
        assertTrue(query.sql.contains("ORDER BY (b.rating IS NULL) ASC, b.rating DESC, LOWER(b.title) ASC"))
        assertTrue(query.sql.contains("LIMIT ? OFFSET ?"))
        assertTrue(query.argCount >= 16)
    }

    @Test fun sortsByEveryModeWithStableOrdering() {
        val sorts = mapOf(
            SortMode.TITLE to "LOWER(b.title) ASC",
            SortMode.AUTHOR to "LOWER(COALESCE(authorsText, '')) ASC",
            SortMode.ADDED to "b.addedAt DESC",
            SortMode.FINISHED to "(b.finishedAt IS NULL) ASC, b.finishedAt DESC",
            SortMode.RATING to "(b.rating IS NULL) ASC, b.rating DESC",
            SortMode.SERIES_ORDER to "(b.seriesId IS NULL) ASC, LOWER(COALESCE(s.name, '')) ASC, (b.seriesNumber IS NULL) ASC, b.seriesNumber ASC",
        )
        sorts.forEach { (mode, expected) ->
            val sql = LibraryQueryBuilder.build(LibraryFilter(), mode, 20, zone = ZoneOffset.UTC).sql
            assertTrue("$mode: $sql", sql.contains(expected))
            assertTrue(sql.contains("LIMIT ? OFFSET ?"))
        }
    }
}
