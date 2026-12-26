package ru.chitatelsky.dnevnik.data.repository

import androidx.sqlite.db.SimpleSQLiteQuery
import androidx.sqlite.db.SupportSQLiteQuery
import ru.chitatelsky.dnevnik.data.model.LibraryFilter
import ru.chitatelsky.dnevnik.data.model.SortMode
import java.time.LocalDate
import java.time.ZoneId

/**
 * Builds parameterized SQL only: no search or filter value is ever concatenated into SQL text.
 */
object LibraryQueryBuilder {
    fun build(
        filter: LibraryFilter,
        sort: SortMode,
        limit: Int,
        offset: Int = 0,
        zone: ZoneId = ZoneId.systemDefault(),
    ): SupportSQLiteQuery {
        val where = ArrayList<String>()
        val args = ArrayList<Any>()

        filter.query.trim().split(Regex("\\s+")).filter { it.isNotBlank() }.forEach { token ->
            val like = "%${escapeLike(token.lowercase())}%"
            where += """
                (LOWER(COALESCE(b.title, '')) LIKE ? ESCAPE '\'
                 OR LOWER(COALESCE(b.subtitle, '')) LIKE ? ESCAPE '\'
                 OR LOWER(COALESCE(b.keywords, '')) LIKE ? ESCAPE '\'
                 OR LOWER(COALESCE(b.isbn, '')) LIKE ? ESCAPE '\'
                 OR LOWER(COALESCE(b.publisher, '')) LIKE ? ESCAPE '\'
                 OR LOWER(COALESCE(s.name, '')) LIKE ? ESCAPE '\'
                 OR EXISTS (
                    SELECT 1 FROM book_authors baq JOIN authors aq ON aq.id = baq.authorId
                    WHERE baq.bookId = b.id AND LOWER(aq.name) LIKE ? ESCAPE '\'
                 )
                 OR EXISTS (
                    SELECT 1 FROM book_genres bgq JOIN genres gq ON gq.id = bgq.genreId
                    WHERE bgq.bookId = b.id AND LOWER(gq.name) LIKE ? ESCAPE '\'
                 ))
            """.trimIndent()
            repeat(8) { args += like }
        }

        if (filter.statuses.isNotEmpty()) {
            where += "b.status IN (${filter.statuses.joinToString(",") { "?" }})"
            args.addAll(filter.statuses.map { it.name })
        }
        if (filter.favoriteOnly) where += "b.favorite = 1"
        if (filter.authors.isNotEmpty()) {
            where += """EXISTS (SELECT 1 FROM book_authors baa JOIN authors aa ON aa.id = baa.authorId
                WHERE baa.bookId = b.id AND aa.name IN (${filter.authors.joinToString(",") { "?" }}))"""
            args.addAll(filter.authors)
        }
        if (filter.genres.isNotEmpty()) {
            where += """EXISTS (SELECT 1 FROM book_genres bga JOIN genres ga ON ga.id = bga.genreId
                WHERE bga.bookId = b.id AND ga.name IN (${filter.genres.joinToString(",") { "?" }}))"""
            args.addAll(filter.genres)
        }
        if (filter.series.isNotEmpty()) {
            where += "s.name IN (${filter.series.joinToString(",") { "?" }})"
            args.addAll(filter.series)
        }
        filter.publicationYear?.let {
            where += "b.publicationYear = ?"
            args += it
        }
        filter.readingYear?.let { year ->
            val start = LocalDate.of(year, 1, 1).atStartOfDay(zone).toInstant().toEpochMilli()
            val end = LocalDate.of(year + 1, 1, 1).atStartOfDay(zone).toInstant().toEpochMilli()
            where += "b.finishedAt IS NOT NULL AND b.finishedAt >= ? AND b.finishedAt < ?"
            args += start
            args += end
        }
        filter.rating?.let {
            where += "b.rating IS NOT NULL AND b.rating >= ?"
            args += it.coerceIn(1, 5)
        }
        if (filter.formats.isNotEmpty()) {
            where += "b.format IN (${filter.formats.joinToString(",") { "?" }})"
            args.addAll(filter.formats.map { it.name })
        }

        val orderBy = when (sort) {
            SortMode.TITLE -> "LOWER(b.title) ASC, b.id ASC"
            SortMode.AUTHOR -> "LOWER(COALESCE(authorsText, '')) ASC, LOWER(b.title) ASC"
            SortMode.ADDED -> "b.addedAt DESC, b.id DESC"
            SortMode.FINISHED -> "(b.finishedAt IS NULL) ASC, b.finishedAt DESC, b.id DESC"
            SortMode.RATING -> "(b.rating IS NULL) ASC, b.rating DESC, LOWER(b.title) ASC"
            SortMode.SERIES_ORDER -> "(b.seriesId IS NULL) ASC, LOWER(COALESCE(s.name, '')) ASC, (b.seriesNumber IS NULL) ASC, b.seriesNumber ASC, LOWER(b.title) ASC"
        }

        val whereClause = if (where.isEmpty()) "" else "WHERE " + where.joinToString("\nAND ")
        val sql = """
            SELECT b.*,
              (SELECT GROUP_CONCAT(na.name, ', ') FROM book_authors nba JOIN authors na ON na.id = nba.authorId WHERE nba.bookId = b.id) AS authorsText,
              (SELECT GROUP_CONCAT(ng.name, ', ') FROM book_genres nbg JOIN genres ng ON ng.id = nbg.genreId WHERE nbg.bookId = b.id) AS genresText,
              s.name AS seriesName
            FROM books b
            LEFT JOIN series s ON s.id = b.seriesId
            $whereClause
            ORDER BY $orderBy
            LIMIT ? OFFSET ?
        """.trimIndent()
        args += limit.coerceIn(1, 1000)
        args += offset.coerceAtLeast(0)
        return SimpleSQLiteQuery(sql, args.toTypedArray())
    }

    private fun escapeLike(value: String): String =
        value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")
}
