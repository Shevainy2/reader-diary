package ru.chitatelsky.dnevnik.domain

import ru.chitatelsky.dnevnik.data.db.ReadingSessionEntity
import ru.chitatelsky.dnevnik.data.model.LibraryBook
import ru.chitatelsky.dnevnik.data.model.ReadingStatus
import java.time.Instant
import java.time.ZoneId
import kotlin.math.roundToInt

data class GenreStat(val name: String, val count: Int, val percent: Int)
data class AuthorStat(val name: String, val count: Int, val averageRating: Float?)

data class ReadingStatistics(
    val year: Int,
    val totalBooks: Int,
    val readBooksTotal: Int,
    val booksReadInYear: Int,
    val pagesReadInYear: Int,
    val averageRating: Float?,
    val booksByMonth: List<Int>,
    val booksByYear: Map<Int, Int>,
    val genres: List<GenreStat>,
    val favoriteAuthors: List<AuthorStat>,
    val ratingDistribution: Map<Int, Int>,
    val completedSeries: Int,
    val availableYears: List<Int>,
    val includeRereads: Boolean,
)

/**
 * Pure statistics engine. It is deterministic for a timezone and avoids counting the
 * same book twice in the default mode. Rereads are counted only after an explicit opt-in.
 */
object StatsCalculator {
    fun calculate(
        books: List<LibraryBook>,
        sessions: List<ReadingSessionEntity>,
        selectedYear: Int,
        includeRereads: Boolean,
        completedSeries: Int = 0,
        zone: ZoneId = ZoneId.systemDefault(),
    ): ReadingStatistics {
        val byId = books.associateBy { it.book.id }
        val finishedSessions = sessions.filter { it.finishedAt != null }

        fun yearOf(timestamp: Long): Int = Instant.ofEpochMilli(timestamp).atZone(zone).year
        fun monthOf(timestamp: Long): Int = Instant.ofEpochMilli(timestamp).atZone(zone).monthValue - 1

        val sessionsInYear = finishedSessions.filter { yearOf(it.finishedAt!!) == selectedYear }
        // Legacy/direct records may not have a session, so synthesise one event from finishedAt.
        val legacyFinished = books.mapNotNull { b ->
            val finished = b.book.finishedAt ?: return@mapNotNull null
            if (b.book.status == ReadingStatus.READ && yearOf(finished) == selectedYear &&
                sessionsInYear.none { it.bookId == b.book.id }
            ) ReadingSessionEntity(
                id = -b.book.id,
                bookId = b.book.id,
                startedAt = b.book.startedAt ?: finished,
                finishedAt = finished,
                endPage = b.book.currentPage ?: b.book.totalPages,
                pagesRead = b.book.totalPages ?: b.book.currentPage ?: 0,
            ) else null
        }
        val eventsInYear = sessionsInYear + legacyFinished

        // Default mode: one event per book in the year (the most recent completion).
        val distinctEvents = eventsInYear.groupBy { it.bookId }.mapValues { (_, list) -> list.maxByOrNull { it.finishedAt!! }!! }
        val countedEvents: List<ReadingSessionEntity> = if (includeRereads) eventsInYear else distinctEvents.values.toList()
        val readInYear = countedEvents.count { byId[it.bookId]?.book?.status == ReadingStatus.READ || includeRereads || it.finishedAt != null }

        val readIdsInYear = distinctEvents.keys
        val readBooksInYear = readIdsInYear.mapNotNull { byId[it] }

        val pages = if (includeRereads) {
            countedEvents.sumOf { event ->
                event.pagesRead.takeIf { it > 0 }
                    ?: (byId[event.bookId]?.book?.totalPages ?: event.endPage ?: 0)
            }
        } else {
            readBooksInYear.sumOf { it.book.totalPages ?: it.book.currentPage ?: 0 }
        }

        val ratings = readBooksInYear.mapNotNull { it.book.rating?.takeIf { r -> r in 1..5 } }
        val avg = ratings.takeIf { it.isNotEmpty() }?.average()?.toFloat()

        val months = MutableList(12) { 0 }
        countedEvents.forEach { event ->
            val month = monthOf(event.finishedAt!!)
            if (month in 0..11) months[month] = months[month] + 1
        }

        // Books by year uses the same counting mode across all completion events.
        val byYear: Map<Int, Int> = finishedSessions
            .groupBy { yearOf(it.finishedAt!!) }
            .mapValues { (_, items) ->
                if (includeRereads) items.size else items.map { it.bookId }.distinct().size
            }
            .toSortedMap()

        val allGenres = readBooksInYear.flatMap { it.genres }.filter { it.isNotBlank() }
            .groupingBy { it }.eachCount().toList().sortedWith(compareByDescending<Pair<String, Int>> { it.second }.thenBy { it.first })
        val totalGenreMentions = allGenres.sumOf { it.second }.coerceAtLeast(1)
        val topGenres = allGenres.take(4).map { (name, count) ->
            GenreStat(name, count, (count * 100f / totalGenreMentions).roundToInt())
        }.toMutableList()
        if (allGenres.size > 4) {
            val otherCount = allGenres.drop(4).sumOf { it.second }
            topGenres += GenreStat("Другие", otherCount, (otherCount * 100f / totalGenreMentions).roundToInt())
        }

        val favoriteAuthors = readBooksInYear.flatMap { lb ->
            val names = lb.authors.filter { it.isNotBlank() }
            if (names.isEmpty()) emptyList() else names.map { it to lb }
        }.groupBy({ it.first }, { it.second }).map { (name, items) ->
            val rated = items.mapNotNull { it.book.rating }
            AuthorStat(name, items.size, rated.takeIf { it.isNotEmpty() }?.average()?.toFloat())
        }.sortedWith(compareByDescending<AuthorStat> { it.count }.thenByDescending { it.averageRating ?: 0f }.thenBy { it.name }).take(5)

        val ratingDistribution: Map<Int, Int> = readBooksInYear.mapNotNull { it.book.rating?.takeIf { r -> r in 1..5 } }
            .groupingBy { it }.eachCount().toList().sortedBy { it.first }.toMap()

        val availableYears = buildSet {
            add(selectedYear)
            add(java.time.LocalDate.now().year)
            finishedSessions.forEach { add(yearOf(it.finishedAt!!)) }
            books.forEach { it.book.finishedAt?.let { ts -> add(yearOf(ts)) } }
        }.sortedDescending()

        return ReadingStatistics(
            year = selectedYear,
            totalBooks = books.size,
            readBooksTotal = books.count { it.book.status == ReadingStatus.READ },
            booksReadInYear = readInYear,
            pagesReadInYear = pages,
            averageRating = avg,
            booksByMonth = months,
            booksByYear = byYear,
            genres = topGenres,
            favoriteAuthors = favoriteAuthors,
            ratingDistribution = ratingDistribution,
            completedSeries = completedSeries,
            availableYears = availableYears,
            includeRereads = includeRereads,
        )
    }
}
