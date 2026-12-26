package ru.chitatelsky.dnevnik.data.repository

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import ru.chitatelsky.dnevnik.data.cover.CoverStorage
import ru.chitatelsky.dnevnik.data.db.AppDatabase
import ru.chitatelsky.dnevnik.data.db.AuthorEntity
import ru.chitatelsky.dnevnik.data.db.BookAuthorEntity
import ru.chitatelsky.dnevnik.data.db.BookEntity
import ru.chitatelsky.dnevnik.data.db.BookGenreEntity
import ru.chitatelsky.dnevnik.data.db.BookSourceEntity
import ru.chitatelsky.dnevnik.data.db.GenreEntity
import ru.chitatelsky.dnevnik.data.db.MetadataHistoryEntity
import ru.chitatelsky.dnevnik.data.db.NoteEntity
import ru.chitatelsky.dnevnik.data.db.QuoteEntity
import ru.chitatelsky.dnevnik.data.db.ReadingGoalEntity
import ru.chitatelsky.dnevnik.data.db.ReadingProgressEntity
import ru.chitatelsky.dnevnik.data.db.ReadingSessionEntity
import ru.chitatelsky.dnevnik.data.db.ReviewEntity
import ru.chitatelsky.dnevnik.data.db.SeriesEntity
import ru.chitatelsky.dnevnik.data.model.BookDraft
import ru.chitatelsky.dnevnik.data.model.BookFormat
import ru.chitatelsky.dnevnik.data.model.BookWithDetails
import ru.chitatelsky.dnevnik.data.model.EnrichmentField
import ru.chitatelsky.dnevnik.data.model.LibraryBook
import ru.chitatelsky.dnevnik.data.model.LibraryFilter
import ru.chitatelsky.dnevnik.data.model.PendingHistory
import ru.chitatelsky.dnevnik.data.model.ReadingKind
import ru.chitatelsky.dnevnik.data.model.ReadingStatus
import ru.chitatelsky.dnevnik.data.model.SortMode
import ru.chitatelsky.dnevnik.data.model.SourceType
import ru.chitatelsky.dnevnik.data.model.normalized
import ru.chitatelsky.dnevnik.data.model.normalizedIsbn
import ru.chitatelsky.dnevnik.data.model.normalizedTitle
import ru.chitatelsky.dnevnik.data.prefs.SettingsRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max

@Singleton
class BookRepository @Inject constructor(
    private val db: AppDatabase,
    private val coverStorage: CoverStorage,
    private val settingsRepository: SettingsRepository,
) {
    private val bookDao = db.bookDao()
    private val authorDao = db.authorDao()
    private val genreDao = db.genreDao()
    private val seriesDao = db.seriesDao()
    private val bookAuthorDao = db.bookAuthorDao()
    private val bookGenreDao = db.bookGenreDao()
    private val readingDao = db.readingDao()
    private val notesDao = db.notesDao()
    private val quotesDao = db.quotesDao()
    private val reviewsDao = db.reviewsDao()
    private val goalsDao = db.goalsDao()
    private val sourcesDao = db.sourcesDao()
    private val historyDao = db.historyDao()

    fun observeAllFull(): Flow<List<LibraryBook>> =
        bookDao.observeAllFull().map { rows ->
            rows.map { LibraryBook(it.book, it.authorsText.orEmpty(), it.genresText.orEmpty(), it.seriesName) }
        }

    fun observeBook(id: Long): Flow<BookWithDetails?> =
        bookDao.observeRelations(id).map { relations ->
            relations?.let {
                BookWithDetails(
                    book = it.book,
                    authors = it.authors.map(AuthorEntity::name),
                    genres = it.genres.map(GenreEntity::name),
                    series = it.series.firstOrNull(),
                    authorRefs = it.authors,
                )
            }
        }

    fun observeLibrary(filter: LibraryFilter, sort: SortMode, limit: Int): Flow<List<LibraryBook>> =
        bookDao.observeLibrary(LibraryQueryBuilder.build(filter, sort, limit)).map { rows ->
            rows.map { LibraryBook(it.book, it.authorsText.orEmpty(), it.genresText.orEmpty(), it.seriesName) }
        }

    fun observeNotes(bookId: Long): Flow<List<NoteEntity>> = notesDao.observeForBook(bookId)
    fun observeQuotes(bookId: Long): Flow<List<QuoteEntity>> = quotesDao.observeForBook(bookId)
    fun observeReviews(bookId: Long): Flow<List<ReviewEntity>> = reviewsDao.observeForBook(bookId)
    fun observeSessions(bookId: Long): Flow<List<ReadingSessionEntity>> = readingDao.observeSessions(bookId)
    fun observeProgress(bookId: Long): Flow<List<ReadingProgressEntity>> = readingDao.observeProgress(bookId)
    fun observeSources(bookId: Long): Flow<List<BookSourceEntity>> = sourcesDao.observeForBook(bookId)
    fun observeHistory(bookId: Long): Flow<List<MetadataHistoryEntity>> = historyDao.observeForBook(bookId)
    fun observeAllSessions(): Flow<List<ReadingSessionEntity>> = readingDao.observeAllSessions()
    fun observeAllNotes(): Flow<List<NoteEntity>> = notesDao.observeAll()
    fun observeAllQuotes(): Flow<List<QuoteEntity>> = quotesDao.observeAll()
    fun observeAllReviews(): Flow<List<ReviewEntity>> = reviewsDao.observeAll()
    fun observeSeries(): Flow<List<ru.chitatelsky.dnevnik.data.db.SeriesSummary>> = seriesDao.observeSummaries()
    fun observeSeries(id: Long): Flow<SeriesEntity?> = seriesDao.observeById(id)
    fun observeSeriesBooks(id: Long): Flow<List<ru.chitatelsky.dnevnik.data.db.SeriesBookRow>> = seriesDao.observeBooksInSeries(id)
    fun observeAuthor(id: Long): Flow<AuthorEntity?> = authorDao.observeById(id)
    fun observeAuthorBooks(id: Long): Flow<List<ru.chitatelsky.dnevnik.data.db.AuthorBookRow>> = authorDao.observeBooksByAuthor(id)
    fun observeGoals(): Flow<List<ReadingGoalEntity>> = goalsDao.observeAll()
    fun observeGoal(year: Int): Flow<ReadingGoalEntity?> = goalsDao.observe(year)

    /**
     * Single transactional entry point for manual creation, editing and import save.
     * Automatic updates keep fields already locked by a manual edit.
     */
    suspend fun saveDraft(
        input: BookDraft,
        coverBytes: ByteArray? = null,
        manualEdit: Boolean = false,
        histories: List<PendingHistory> = emptyList(),
        ignoreManualLocks: Boolean = false,
    ): Long {
        val oldRelations = if (input.id != 0L) bookDao.getRelations(input.id) else null
        val old = oldRelations?.book
        var draft = sanitizeDraft(input)
        if (old != null && !manualEdit && !ignoreManualLocks) draft = applyManualLocks(draft, oldRelations)

        val coverLocked = manualEdit.not() && !ignoreManualLocks &&
            old?.manualFields?.split(',')?.contains(EnrichmentField.COVER.key) == true
        var coverFile = if (coverLocked) old?.coverFile else draft.coverFile
        if (!coverLocked) {
            if (coverBytes != null) {
                coverFile = coverStorage.saveFromBytes(coverBytes)
            } else if (draft.coverFile.isNullOrBlank() && !draft.coverRemoteUrl.isNullOrBlank()) {
                coverFile = draft.coverRemoteUrl?.let { coverStorage.saveFromUrl(it) }
            }
        }

        val lockedKeys = old?.manualFields?.split(',')?.filter { it.isNotBlank() }?.toMutableSet() ?: mutableSetOf()
        if (manualEdit) {
            if (oldRelations == null) {
                if (draft.title.isNotBlank()) lockedKeys += EnrichmentField.TITLE.key
                if (draft.authors.isNotEmpty()) lockedKeys += EnrichmentField.AUTHORS.key
                if (!draft.annotation.isNullOrBlank()) lockedKeys += EnrichmentField.ANNOTATION.key
                if (!draft.seriesName.isNullOrBlank()) lockedKeys += EnrichmentField.SERIES.key
                if (draft.seriesNumber != null) lockedKeys += EnrichmentField.SERIES_NUMBER.key
                if (draft.genres.isNotEmpty()) lockedKeys += EnrichmentField.GENRES.key
                if (draft.publicationYear != null) lockedKeys += EnrichmentField.YEAR.key
                if (!draft.publisher.isNullOrBlank()) lockedKeys += EnrichmentField.PUBLISHER.key
                if (!draft.isbn.isNullOrBlank()) lockedKeys += EnrichmentField.ISBN.key
                if (!draft.keywords.isNullOrBlank()) lockedKeys += EnrichmentField.TAGS.key
                if (!coverFile.isNullOrBlank()) lockedKeys += EnrichmentField.COVER.key
            } else {
                addChangedLockedKeys(draft, oldRelations, lockedKeys)
                if (oldRelations.book.coverFile != coverFile) lockedKeys += EnrichmentField.COVER.key
            }
        }

        val oldCover = old?.coverFile
        val bookId = db.withTransaction {
            val now = System.currentTimeMillis()
            val existing = if (draft.id != 0L) bookDao.getById(draft.id) else null
            val seriesId = draft.seriesName?.takeIf { it.isNotBlank() }?.let { getOrCreateSeries(it) }
            val newStatus = draft.status
            val wasRead = existing?.status == ReadingStatus.READ
            val dates = resolveReadingDates(
                existingStatus = existing?.status,
                newStatus = newStatus,
                existingStartedAt = existing?.startedAt,
                existingFinishedAt = existing?.finishedAt,
                draftStartedAt = draft.startedAt,
                draftFinishedAt = draft.finishedAt,
                manualEdit = manualEdit,
                now = now,
            )
            val startedAt = dates.startedAt
            val finishedAt = dates.finishedAt
            var currentPage = draft.currentPage?.coerceAtLeast(0)
            val totalPages = draft.totalPages?.takeIf { it > 0 }
            if (totalPages != null && currentPage != null) currentPage = currentPage.coerceAtMost(totalPages)
            if (newStatus == ReadingStatus.READING && wasRead) {
                // Explicitly switching a finished book back to reading starts a new reading pass.
                currentPage = 0
            }
            if (newStatus == ReadingStatus.READ) {
                if (totalPages != null) currentPage = totalPages
            }
            val entity = BookEntity(
                id = existing?.id ?: 0L,
                title = draft.title,
                subtitle = draft.subtitle,
                annotation = draft.annotation,
                coverFile = coverFile,
                coverRemoteUrl = draft.coverRemoteUrl,
                seriesId = seriesId,
                seriesNumber = draft.seriesNumber,
                publicationYear = draft.publicationYear,
                publisher = draft.publisher,
                isbn = draft.isbn,
                language = draft.language,
                originalLanguage = draft.originalLanguage,
                translators = draft.translators,
                keywords = draft.keywords,
                format = draft.format,
                status = newStatus,
                currentPage = currentPage,
                totalPages = totalPages,
                rating = draft.rating?.takeIf { it in 1..5 },
                textCharacters = draft.textCharacters?.takeIf { it > 0 },
                publicationStatus = draft.publicationStatus,
                sourceUrl = draft.sourceUrl,
                addedAt = existing?.addedAt ?: draft.addedAt ?: now,
                updatedAt = now,
                startedAt = startedAt,
                finishedAt = finishedAt,
                favorite = draft.favorite,
                manualFields = lockedKeys.takeIf { it.isNotEmpty() }?.joinToString(","),
            )
            val id = if (existing == null) bookDao.insert(entity) else {
                bookDao.update(entity)
                existing.id
            }
            syncAuthors(id, draft.authors)
            syncGenres(id, draft.genres)
            reconcileReadingState(id, existing, entity, now)
            if (manualEdit) syncManualReadingDates(id, entity)

            val currentSources = sourcesDao.forBook(id)
            val source = draft.sourceType
            if (existing == null || source != SourceType.MANUAL) {
                if (currentSources.none { it.sourceType == source && it.url == draft.sourceUrl }) {
                    sourcesDao.insert(
                        BookSourceEntity(
                            bookId = id,
                            sourceType = source,
                            url = draft.sourceUrl,
                            title = draft.sourceTitle,
                            isPrimary = currentSources.isEmpty(),
                            fetchedAt = now,
                        )
                    )
                }
            }
            histories.groupBy { it.source }.forEach { (historySource, items) ->
                val url = items.firstNotNullOfOrNull { it.sourceUrl }
                if (currentSources.none { it.sourceType == historySource && it.url == url } &&
                    histories.any { it.source == historySource }
                ) {
                    if (sourcesDao.forBook(id).none { it.sourceType == historySource && it.url == url }) {
                        sourcesDao.insert(
                            BookSourceEntity(
                                bookId = id,
                                sourceType = historySource,
                                url = url,
                                title = historySource.name,
                                isPrimary = false,
                                fetchedAt = now,
                            )
                        )
                    }
                }
            }
            if (histories.isNotEmpty()) {
                historyDao.insertAll(histories.map {
                    MetadataHistoryEntity(
                        bookId = id,
                        fieldName = it.field,
                        sourceType = it.source,
                        sourceUrl = it.sourceUrl,
                        originalValue = it.originalValue,
                        currentValue = it.currentValue,
                        fetchedAt = now,
                    )
                })
            }
            id
        }
        if (!oldCover.isNullOrBlank() && oldCover != coverFile) {
            val stillUsed = bookDao.allCoverFiles().contains(oldCover)
            if (!stillUsed) coverStorage.delete(oldCover)
        }
        return bookId
    }

    private suspend fun reconcileReadingState(
        bookId: Long,
        old: BookEntity?,
        new: BookEntity,
        now: Long,
    ) {
        val active = readingDao.activeSession(bookId)
        when (new.status) {
            ReadingStatus.READING -> {
                if (active == null) {
                    val hasHistory = readingDao.sessionsForBook(bookId).isNotEmpty()
                    val page = new.currentPage ?: 0
                    readingDao.insertSession(
                        ReadingSessionEntity(
                            bookId = bookId,
                            startedAt = new.startedAt ?: now,
                            finishedAt = null,
                            kind = if (hasHistory) ReadingKind.REREAD else ReadingKind.FIRST,
                            startPage = if (hasHistory) 0 else 0,
                            endPage = page,
                            pagesRead = page,
                        )
                    )
                }
            }
            ReadingStatus.READ -> {
                if (active != null) {
                    finishSession(active, new.currentPage ?: 0, now)
                } else if (old?.status != ReadingStatus.READ) {
                    val hadFinished = readingDao.sessionsForBook(bookId).any { it.finishedAt != null }
                    val page = new.currentPage ?: new.totalPages ?: 0
                    readingDao.insertSession(
                        ReadingSessionEntity(
                            bookId = bookId,
                            startedAt = new.startedAt ?: now,
                            finishedAt = new.finishedAt ?: now,
                            kind = if (hadFinished) ReadingKind.REREAD else ReadingKind.FIRST,
                            startPage = 0,
                            endPage = page,
                            pagesRead = page,
                        )
                    )
                }
            }
            else -> if (active != null) finishSession(active, new.currentPage ?: 0, now)
        }
    }

    /** Keeps the latest reading session in sync with dates edited in the book form. */
    private suspend fun syncManualReadingDates(bookId: Long, book: BookEntity) {
        when (book.status) {
            ReadingStatus.READ -> {
                val latest = readingDao.sessionsForBook(bookId)
                    .filter { it.finishedAt != null }
                    .maxByOrNull { it.finishedAt!! } ?: return
                val startedAt = book.startedAt ?: latest.startedAt
                val finishedAt = book.finishedAt ?: latest.finishedAt
                if (startedAt != latest.startedAt || finishedAt != latest.finishedAt) {
                    readingDao.updateSession(latest.copy(startedAt = startedAt, finishedAt = finishedAt))
                }
            }
            ReadingStatus.READING -> {
                val active = readingDao.activeSession(bookId) ?: return
                val startedAt = book.startedAt ?: active.startedAt
                if (startedAt != active.startedAt) readingDao.updateSession(active.copy(startedAt = startedAt))
            }
            else -> Unit
        }
    }

    private suspend fun finishSession(session: ReadingSessionEntity, page: Int?, at: Long) {
        val start = session.startPage ?: 0
        val end = page ?: session.endPage ?: start
        readingDao.updateSession(
            session.copy(
                finishedAt = session.finishedAt ?: at,
                endPage = end,
                pagesRead = max(session.pagesRead, max(0, end - start)),
            )
        )
    }

    suspend fun setStatus(bookId: Long, newStatus: ReadingStatus) {
        db.withTransaction {
            val old = bookDao.getById(bookId) ?: return@withTransaction
            if (old.status == newStatus) return@withTransaction
            val now = System.currentTimeMillis()
            val active = readingDao.activeSession(bookId)
            val sessions = readingDao.sessionsForBook(bookId)
            var updated = old.copy(status = newStatus, updatedAt = now)
            when (newStatus) {
                ReadingStatus.READ -> {
                    val page = old.totalPages?.let { max(it, old.currentPage ?: 0).coerceAtMost(it) } ?: old.currentPage
                    if (active != null) {
                        val start = active.startPage ?: 0
                        val end = page ?: active.endPage ?: start
                        readingDao.updateSession(
                            active.copy(
                                finishedAt = now,
                                endPage = end,
                                pagesRead = max(active.pagesRead, max(0, end - start)),
                            )
                        )
                    } else if (old.status != ReadingStatus.READ) {
                        readingDao.insertSession(
                            ReadingSessionEntity(
                                bookId = bookId,
                                startedAt = old.startedAt ?: now,
                                finishedAt = now,
                                kind = if (sessions.any { it.finishedAt != null }) ReadingKind.REREAD else ReadingKind.FIRST,
                                startPage = 0,
                                endPage = page ?: 0,
                                pagesRead = page ?: 0,
                            )
                        )
                    }
                    updated = updated.copy(
                        currentPage = page,
                        startedAt = old.startedAt ?: now,
                        finishedAt = old.finishedAt ?: now,
                    )
                }
                ReadingStatus.READING -> {
                    if (old.status == ReadingStatus.READ) {
                        readingDao.insertSession(
                            ReadingSessionEntity(
                                bookId = bookId,
                                startedAt = now,
                                kind = ReadingKind.REREAD,
                                startPage = 0,
                                endPage = 0,
                                pagesRead = 0,
                            )
                        )
                        updated = updated.copy(currentPage = 0, startedAt = now, finishedAt = null)
                    } else {
                        if (active == null) {
                            val page = old.currentPage ?: 0
                            readingDao.insertSession(
                                ReadingSessionEntity(
                                    bookId = bookId,
                                    startedAt = old.startedAt ?: now,
                                    kind = if (sessions.any { it.finishedAt != null }) ReadingKind.REREAD else ReadingKind.FIRST,
                                    startPage = page,
                                    endPage = page,
                                    pagesRead = 0,
                                )
                            )
                        }
                        updated = updated.copy(startedAt = old.startedAt ?: now, finishedAt = null)
                    }
                }
                else -> {
                    if (active != null) finishSession(active, old.currentPage, now)
                }
            }
            bookDao.update(updated)
        }
    }

    /**
     * Saves a progress snapshot, records it in history and returns true when the last page is reached.
     * The book is not silently marked as finished: the UI asks for confirmation.
     */
    suspend fun updateProgress(bookId: Long, page: Int, totalPages: Int?): Boolean {
        val normalizedTotal = totalPages?.takeIf { it > 0 }
        require(page >= 0) { "Page cannot be negative" }
        if (normalizedTotal != null) require(page <= normalizedTotal) { "Page cannot exceed total pages" }
        return db.withTransaction {
            val old = bookDao.getById(bookId) ?: return@withTransaction false
            val now = System.currentTimeMillis()
            val wasRead = old.status == ReadingStatus.READ
            val effectivePage = if (wasRead) page.coerceAtLeast(0) else page
            var active = readingDao.activeSession(bookId)
            if (wasRead) {
                active = null
            }
            if (active == null) {
                val sessions = readingDao.sessionsForBook(bookId)
                val newId = readingDao.insertSession(
                    ReadingSessionEntity(
                        bookId = bookId,
                        startedAt = if (wasRead) now else old.startedAt ?: now,
                        kind = if (wasRead || sessions.any { it.finishedAt != null }) ReadingKind.REREAD else ReadingKind.FIRST,
                        startPage = if (wasRead) 0 else minOf(effectivePage, old.currentPage ?: effectivePage),
                        endPage = effectivePage,
                        pagesRead = 0,
                    )
                )
                active = readingDao.activeSession(bookId) ?: ReadingSessionEntity(id = newId, bookId = bookId, startedAt = now)
            }
            val start = active.startPage ?: 0
            readingDao.updateSession(
                active.copy(
                    endPage = effectivePage,
                    pagesRead = max(active.pagesRead, max(0, effectivePage - start)),
                )
            )
            readingDao.insertProgress(
                ReadingProgressEntity(
                    bookId = bookId,
                    sessionId = active.id,
                    page = effectivePage,
                    totalPages = normalizedTotal,
                    recordedAt = now,
                )
            )
            val next = old.copy(
                status = ReadingStatus.READING,
                currentPage = effectivePage,
                totalPages = normalizedTotal,
                startedAt = if (wasRead) now else old.startedAt ?: now,
                finishedAt = null,
                updatedAt = now,
            )
            bookDao.update(next)
            normalizedTotal != null && effectivePage >= normalizedTotal
        }
    }

    suspend fun startReread(bookId: Long) {
        setStatus(bookId, ReadingStatus.READING)
    }

    suspend fun finishBook(bookId: Long, rating: Int? = null, reviewText: String? = null) {
        val cleanRating = rating?.takeIf { it in 1..5 }
        db.withTransaction {
            val now = System.currentTimeMillis()
            setStatus(bookId, ReadingStatus.READ)
            if (cleanRating != null) {
                val current = bookDao.getById(bookId) ?: return@withTransaction
                bookDao.update(current.copy(rating = cleanRating, updatedAt = now))
            }
            if (!reviewText.isNullOrBlank()) {
                val current = bookDao.getById(bookId) ?: return@withTransaction
                val text = reviewText.trim().take(MAX_TEXT)
                val latest = reviewsDao.latest(bookId)
                if (latest == null) {
                    reviewsDao.insert(ReviewEntity(bookId = bookId, text = text, rating = cleanRating ?: current.rating, createdAt = now, updatedAt = now))
                } else {
                    reviewsDao.update(latest.copy(text = text, rating = cleanRating ?: current.rating, updatedAt = now))
                }
            }
        }
    }

    suspend fun updateRating(bookId: Long, rating: Int?) {
        require(rating == null || rating in 1..5)
        val current = bookDao.getById(bookId) ?: return
        bookDao.update(current.copy(rating = rating, updatedAt = System.currentTimeMillis()))
    }

    suspend fun saveReview(bookId: Long, text: String, rating: Int?) {
        require(rating == null || rating in 1..5)
        val clean = text.trim().take(MAX_TEXT)
        db.withTransaction {
            val now = System.currentTimeMillis()
            val latest = reviewsDao.latest(bookId)
            if (latest == null) {
                if (clean.isNotBlank()) {
                    reviewsDao.insert(ReviewEntity(bookId = bookId, text = clean, rating = rating, createdAt = now, updatedAt = now))
                }
            } else if (clean.isBlank()) {
                reviewsDao.deleteById(latest.id)
            } else {
                reviewsDao.update(latest.copy(text = clean, rating = rating, updatedAt = now))
            }
            val book = bookDao.getById(bookId)
            if (book != null && rating != null) bookDao.update(book.copy(rating = rating, updatedAt = now))
        }
    }

    suspend fun saveNote(bookId: Long, id: Long, text: String, page: Int?, chapter: String?): Long {
        require(text.isNotBlank())
        val clean = text.trim().take(MAX_TEXT)
        val now = System.currentTimeMillis()
        return if (id == 0L) {
            notesDao.insert(NoteEntity(bookId = bookId, text = clean, page = page, chapter = chapter?.trim()?.takeIf { it.isNotBlank() }, createdAt = now, updatedAt = now))
        } else {
            val old = notesDao.forBook(bookId).firstOrNull { it.id == id } ?: return 0L
            notesDao.update(old.copy(text = clean, page = page, chapter = chapter?.trim()?.takeIf { it.isNotBlank() }, updatedAt = now))
            id
        }
    }

    suspend fun deleteNote(note: NoteEntity) = notesDao.delete(note)

    suspend fun saveQuote(bookId: Long, id: Long, text: String, page: Int?, chapter: String?): Long {
        require(text.isNotBlank())
        val clean = text.trim().take(MAX_TEXT)
        val now = System.currentTimeMillis()
        return if (id == 0L) {
            quotesDao.insert(QuoteEntity(bookId = bookId, text = clean, page = page, chapter = chapter?.trim()?.takeIf { it.isNotBlank() }, createdAt = now, updatedAt = now))
        } else {
            val old = quotesDao.forBook(bookId).firstOrNull { it.id == id } ?: return 0L
            quotesDao.update(old.copy(text = clean, page = page, chapter = chapter?.trim()?.takeIf { it.isNotBlank() }, updatedAt = now))
            id
        }
    }

    suspend fun deleteQuote(quote: QuoteEntity) = quotesDao.delete(quote)

    suspend fun saveGoal(year: Int, targetBooks: Int?, targetPages: Int?, personalGoal: String?) {
        require(year in 1900..2200)
        require(targetBooks == null || targetBooks > 0)
        require(targetPages == null || targetPages > 0)
        goalsDao.upsert(
            ReadingGoalEntity(
                year = year,
                targetBooks = targetBooks?.coerceAtMost(1_000_000),
                targetPages = targetPages?.coerceAtMost(1_000_000_000),
                personalGoal = personalGoal?.trim()?.take(600)?.takeIf { it.isNotBlank() },
                updatedAt = System.currentTimeMillis(),
            )
        )
    }

    suspend fun updateSeriesMeta(seriesId: Long, totalVolumes: Int?, isCompleted: Boolean) {
        require(totalVolumes == null || totalVolumes > 0)
        seriesDao.updateMeta(seriesId, totalVolumes?.coerceAtMost(100000), isCompleted)
    }

    suspend fun deleteBook(bookId: Long) {
        val cover = bookDao.getById(bookId)?.coverFile
        db.withTransaction { bookDao.deleteById(bookId) }
        if (!cover.isNullOrBlank() && !bookDao.allCoverFiles().contains(cover)) coverStorage.delete(cover)
    }

    suspend fun clearLibrary() {
        db.withTransaction {
            bookDao.deleteAll()
            authorDao.deleteAll()
            genreDao.deleteAll()
            seriesDao.deleteAll()
            goalsDao.deleteAll()
        }
        coverStorage.deleteAllCovers()
    }

    suspend fun findDuplicates(title: String, isbn: String?, excludeId: Long = 0): List<BookEntity> {
        val target = title.normalizedTitle()
        val targetIsbn = isbn?.normalizedIsbn()?.takeIf { it.length >= 10 }
        return bookDao.observeAll().first().filter { it.id != excludeId }.filter { candidate ->
            val sameTitle = target.isNotBlank() && candidate.title.normalizedTitle() == target
            val sameIsbn = targetIsbn != null && candidate.isbn?.normalizedIsbn() == targetIsbn
            sameTitle || sameIsbn
        }
    }

    suspend fun ensureSeeded() {
        if (settingsRepository.settings.first().firstRunDone) return
        val seeded = SeedLibrary.seed(db, coverStorage, this)
        if (seeded) settingsRepository.setFirstRunDone(true)
    }

    suspend fun cleanupOrphanCovers(): Int {
        val used = bookDao.allCoverFiles().filterNotNull().toSet()
        return coverStorage.cleanupOrphans(used)
    }

    suspend fun getBookOnce(bookId: Long): BookWithDetails? = bookDao.getRelations(bookId)?.let {
        BookWithDetails(it.book, it.authors.map(AuthorEntity::name), it.genres.map(GenreEntity::name), it.series.firstOrNull(), it.authors)
    }

    suspend fun hasActiveReadingForToday(): Boolean = readingDao.observeAllSessions().first().any { it.finishedAt == null }

    private suspend fun syncAuthors(bookId: Long, authors: List<String>) {
        bookAuthorDao.deleteForBook(bookId)
        val ids = authors.map { getOrCreateAuthor(it) }.distinct()
        if (ids.isNotEmpty()) bookAuthorDao.insertAll(ids.map { BookAuthorEntity(bookId, it) })
    }

    private suspend fun syncGenres(bookId: Long, genres: List<String>) {
        bookGenreDao.deleteForBook(bookId)
        val ids = genres.map { getOrCreateGenre(it) }.distinct()
        if (ids.isNotEmpty()) bookGenreDao.insertAll(ids.map { BookGenreEntity(bookId, it) })
    }

    private suspend fun getOrCreateAuthor(name: String): Long {
        val normalized = name.normalized()
        authorDao.getByNormalizedName(normalized)?.let { return it.id }
        val inserted = authorDao.insert(AuthorEntity(name = name.trim(), normalizedName = normalized))
        return if (inserted > 0) inserted else authorDao.getByNormalizedName(normalized)?.id ?: 0
    }

    private suspend fun getOrCreateGenre(name: String): Long {
        val normalized = name.normalized()
        genreDao.getByNormalizedName(normalized)?.let { return it.id }
        val inserted = genreDao.insert(GenreEntity(name = name.trim(), normalizedName = normalized))
        return if (inserted > 0) inserted else genreDao.getByNormalizedName(normalized)?.id ?: 0
    }

    private suspend fun getOrCreateSeries(name: String): Long {
        val normalized = name.normalized()
        seriesDao.getByNormalizedName(normalized)?.let { return it.id }
        val inserted = seriesDao.insert(SeriesEntity(name = name.trim(), normalizedName = normalized))
        return if (inserted > 0) inserted else seriesDao.getByNormalizedName(normalized)?.id ?: 0
    }

    private fun sanitizeDraft(draft: BookDraft): BookDraft = draft.copy(
        title = draft.title.trim().replace(Regex("\\s+"), " ").take(300),
        subtitle = draft.subtitle?.trim()?.take(300)?.takeIf { it.isNotBlank() },
        annotation = draft.annotation?.trim()?.take(MAX_TEXT)?.takeIf { it.isNotBlank() },
        authors = draft.authors.map { it.trim().replace(Regex("\\s+"), " ") }.filter { it.isNotBlank() }.distinctBy { it.normalized() }.take(20),
        genres = draft.genres.map { it.trim() }.filter { it.isNotBlank() }.distinctBy { it.normalized() }.take(30),
        seriesName = draft.seriesName?.trim()?.take(200)?.takeIf { it.isNotBlank() },
        seriesNumber = draft.seriesNumber?.takeIf { it >= 0f },
        keywords = draft.keywords?.trim()?.take(2000)?.takeIf { it.isNotBlank() },
        publisher = draft.publisher?.trim()?.take(200)?.takeIf { it.isNotBlank() },
        isbn = draft.isbn?.trim()?.replace(Regex("\\s+"), "")?.take(32)?.takeIf { it.isNotBlank() },
        language = draft.language?.trim()?.take(32)?.takeIf { it.isNotBlank() },
        originalLanguage = draft.originalLanguage?.trim()?.take(32)?.takeIf { it.isNotBlank() },
        translators = draft.translators?.trim()?.take(500)?.takeIf { it.isNotBlank() },
        publicationStatus = draft.publicationStatus?.trim()?.take(80)?.takeIf { it.isNotBlank() },
        sourceUrl = draft.sourceUrl?.trim()?.take(2048)?.takeIf { it.isNotBlank() },
        coverFile = draft.coverFile?.let { java.io.File(it).name }?.takeIf { it.isNotBlank() },
        coverRemoteUrl = draft.coverRemoteUrl?.trim()?.take(2048)?.takeIf { it.startsWith("https://") || it.startsWith("http://") },
        publicationYear = draft.publicationYear?.takeIf { it in 1..9999 },
        rating = draft.rating?.takeIf { it in 1..5 },
    )

    private fun applyManualLocks(draft: BookDraft, old: ru.chitatelsky.dnevnik.data.db.BookRelations): BookDraft {
        val locked = old.book.manualFields?.split(',')?.toSet().orEmpty()
        if (locked.isEmpty()) return draft
        return draft.copy(
            title = if (EnrichmentField.TITLE.key in locked) old.book.title else draft.title,
            authors = if (EnrichmentField.AUTHORS.key in locked) old.authors.map { it.name } else draft.authors,
            annotation = if (EnrichmentField.ANNOTATION.key in locked) old.book.annotation else draft.annotation,
            seriesName = if (EnrichmentField.SERIES.key in locked) old.series.firstOrNull()?.name else draft.seriesName,
            seriesNumber = if (EnrichmentField.SERIES_NUMBER.key in locked) old.book.seriesNumber else draft.seriesNumber,
            genres = if (EnrichmentField.GENRES.key in locked) old.genres.map { it.name } else draft.genres,
            publicationYear = if (EnrichmentField.YEAR.key in locked) old.book.publicationYear else draft.publicationYear,
            publisher = if (EnrichmentField.PUBLISHER.key in locked) old.book.publisher else draft.publisher,
            isbn = if (EnrichmentField.ISBN.key in locked) old.book.isbn else draft.isbn,
            keywords = if (EnrichmentField.TAGS.key in locked) old.book.keywords else draft.keywords,
            publicationStatus = if (EnrichmentField.PUBLICATION_STATUS.key in locked) old.book.publicationStatus else draft.publicationStatus,
            coverFile = if (EnrichmentField.COVER.key in locked) old.book.coverFile else draft.coverFile,
            coverRemoteUrl = if (EnrichmentField.COVER.key in locked) old.book.coverRemoteUrl else draft.coverRemoteUrl,
        )
    }

    private fun addChangedLockedKeys(draft: BookDraft, old: ru.chitatelsky.dnevnik.data.db.BookRelations, keys: MutableSet<String>) {
        if (draft.title != old.book.title) keys += EnrichmentField.TITLE.key
        if (draft.authors.map { it.normalized() } != old.authors.map { it.name.normalized() }) keys += EnrichmentField.AUTHORS.key
        if (draft.annotation.orEmpty().trim() != old.book.annotation.orEmpty().trim()) keys += EnrichmentField.ANNOTATION.key
        if (draft.seriesName.orEmpty().trim() != old.series.firstOrNull()?.name.orEmpty().trim()) keys += EnrichmentField.SERIES.key
        if (draft.seriesNumber != old.book.seriesNumber) keys += EnrichmentField.SERIES_NUMBER.key
        if (draft.genres.map { it.normalized() }.toSet() != old.genres.map { it.name.normalized() }.toSet()) keys += EnrichmentField.GENRES.key
        if (draft.publicationYear != old.book.publicationYear) keys += EnrichmentField.YEAR.key
        if (draft.publisher.orEmpty().trim() != old.book.publisher.orEmpty().trim()) keys += EnrichmentField.PUBLISHER.key
        if (draft.isbn.orEmpty().normalizedIsbn() != old.book.isbn.orEmpty().normalizedIsbn()) keys += EnrichmentField.ISBN.key
        if (draft.keywords.orEmpty().trim() != old.book.keywords.orEmpty().trim()) keys += EnrichmentField.TAGS.key
        if (draft.publicationStatus.orEmpty().trim() != old.book.publicationStatus.orEmpty().trim()) keys += EnrichmentField.PUBLICATION_STATUS.key
    }

    companion object {
        const val MAX_TEXT = 50_000
    }
}
