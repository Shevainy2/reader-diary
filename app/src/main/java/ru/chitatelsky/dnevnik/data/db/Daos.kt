package ru.chitatelsky.dnevnik.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RawQuery
import androidx.room.Transaction
import androidx.room.Update
import androidx.sqlite.db.SupportSQLiteQuery
import kotlinx.coroutines.flow.Flow
import ru.chitatelsky.dnevnik.data.model.BookFormat
import ru.chitatelsky.dnevnik.data.model.ReadingStatus

@Dao
interface BookDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(book: BookEntity): Long

    @Update
    suspend fun update(book: BookEntity): Int

    @Query("SELECT * FROM books WHERE id = :id")
    suspend fun getById(id: Long): BookEntity?

    @Transaction
    @Query("SELECT * FROM books WHERE id = :id")
    fun observeRelations(id: Long): Flow<BookRelations?>

    @Transaction
    @Query("SELECT * FROM books WHERE id = :id")
    suspend fun getRelations(id: Long): BookRelations?

    @Query("SELECT * FROM books")
    fun observeAll(): Flow<List<BookEntity>>

    @Query("SELECT * FROM books")
    suspend fun getAll(): List<BookEntity>

    @Query("SELECT * FROM books WHERE status = :status ORDER BY updatedAt DESC")
    fun observeByStatus(status: ReadingStatus): Flow<List<BookEntity>>

    @Query("SELECT * FROM books ORDER BY addedAt DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<BookEntity>>

    @RawQuery(observedEntities = [BookEntity::class, AuthorEntity::class, BookAuthorEntity::class, GenreEntity::class, BookGenreEntity::class, SeriesEntity::class])
    fun observeLibrary(query: SupportSQLiteQuery): Flow<List<LibraryRow>>

    @Query(
        """
        SELECT b.*,
          (SELECT GROUP_CONCAT(a.name, ', ') FROM book_authors ba JOIN authors a ON a.id = ba.authorId WHERE ba.bookId = b.id) AS authorsText,
          (SELECT GROUP_CONCAT(g.name, ', ') FROM book_genres bg JOIN genres g ON g.id = bg.genreId WHERE bg.bookId = b.id) AS genresText,
          (SELECT s.name FROM series s WHERE s.id = b.seriesId) AS seriesName
        FROM books b
        """
    )
    fun observeAllFull(): Flow<List<LibraryRow>>

    @Query("SELECT COUNT(*) FROM books")
    suspend fun count(): Int

    @Query("SELECT * FROM books WHERE status = :status")
    suspend fun getByStatus(status: ReadingStatus): List<BookEntity>

    @Query("SELECT * FROM books WHERE lower(title) = lower(:title) OR (COALESCE(:isbn, '') != '' AND isbn = :isbn) ORDER BY id LIMIT 5")
    suspend fun findDuplicates(title: String, isbn: String?): List<BookEntity>

    @Query("SELECT * FROM books WHERE isbn = :isbn AND COALESCE(:isbn, '') != '' LIMIT 1")
    suspend fun findByIsbn(isbn: String): BookEntity?

    @Query("DELETE FROM books WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM books")
    suspend fun deleteAll()

    @Query("SELECT coverFile FROM books WHERE coverFile IS NOT NULL")
    suspend fun allCoverFiles(): List<String>
}

@Dao
interface AuthorDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(author: AuthorEntity): Long

    @Query("SELECT * FROM authors WHERE normalizedName = :normalizedName LIMIT 1")
    suspend fun getByNormalizedName(normalizedName: String): AuthorEntity?

    @Query("SELECT * FROM authors ORDER BY name")
    fun observeAll(): Flow<List<AuthorEntity>>

    @Query("SELECT * FROM authors WHERE id = :id")
    fun observeById(id: Long): Flow<AuthorEntity?>

    @Query("SELECT b.*, (SELECT GROUP_CONCAT(a.name, ', ') FROM book_authors ba JOIN authors a ON a.id = ba.authorId WHERE ba.bookId = b.id) AS authorsText FROM books b JOIN book_authors linked ON linked.bookId = b.id WHERE linked.authorId = :authorId ORDER BY b.title COLLATE NOCASE, b.id")
    fun observeBooksByAuthor(authorId: Long): Flow<List<AuthorBookRow>>

    @Query("DELETE FROM authors")
    suspend fun deleteAll()
}

@Dao
interface GenreDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(genre: GenreEntity): Long

    @Query("SELECT * FROM genres WHERE normalizedName = :normalizedName LIMIT 1")
    suspend fun getByNormalizedName(normalizedName: String): GenreEntity?

    @Query("SELECT * FROM genres ORDER BY name")
    fun observeAll(): Flow<List<GenreEntity>>

    @Query("DELETE FROM genres")
    suspend fun deleteAll()
}

@Dao
interface SeriesDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(series: SeriesEntity): Long

    @Update
    suspend fun update(series: SeriesEntity): Int

    @Query("SELECT * FROM series WHERE normalizedName = :normalizedName LIMIT 1")
    suspend fun getByNormalizedName(normalizedName: String): SeriesEntity?

    @Query("SELECT * FROM series WHERE id = :id")
    suspend fun getById(id: Long): SeriesEntity?

    @Query("SELECT s.*, COUNT(b.id) AS ownedCount, COALESCE(SUM(CASE WHEN b.status = 'READ' THEN 1 ELSE 0 END), 0) AS readCount FROM series s LEFT JOIN books b ON b.seriesId = s.id GROUP BY s.id ORDER BY s.name")
    fun observeSummaries(): Flow<List<SeriesSummary>>

    @Query("SELECT * FROM series WHERE id = :id")
    fun observeById(id: Long): Flow<SeriesEntity?>

    @Query("SELECT b.*, (SELECT GROUP_CONCAT(a.name, ', ') FROM book_authors ba JOIN authors a ON a.id = ba.authorId WHERE ba.bookId = b.id) AS authorsText FROM books b WHERE b.seriesId = :seriesId ORDER BY (b.seriesNumber IS NULL), b.seriesNumber, b.title")
    fun observeBooksInSeries(seriesId: Long): Flow<List<SeriesBookRow>>

    @Query("UPDATE series SET totalVolumes = :total, isCompleted = :completed WHERE id = :id")
    suspend fun updateMeta(id: Long, total: Int?, completed: Boolean)

    @Query("DELETE FROM series")
    suspend fun deleteAll()
}

@Dao
interface BookAuthorDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(items: List<BookAuthorEntity>)

    @Query("DELETE FROM book_authors WHERE bookId = :bookId")
    suspend fun deleteForBook(bookId: Long)

    @Query("SELECT COUNT(*) FROM book_authors WHERE authorId = :authorId")
    suspend fun countForAuthor(authorId: Long): Int

    @Query("DELETE FROM authors WHERE id = :id AND NOT EXISTS (SELECT 1 FROM book_authors WHERE authorId = authors.id)")
    suspend fun deleteOrphan(id: Long)

    @Query("SELECT * FROM book_authors")
    suspend fun all(): List<BookAuthorEntity>
}

@Dao
interface BookGenreDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(items: List<BookGenreEntity>)

    @Query("DELETE FROM book_genres WHERE bookId = :bookId")
    suspend fun deleteForBook(bookId: Long)

    @Query("DELETE FROM genres WHERE id = :id AND NOT EXISTS (SELECT 1 FROM book_genres WHERE genreId = genres.id)")
    suspend fun deleteOrphan(id: Long)

    @Query("SELECT * FROM book_genres")
    suspend fun all(): List<BookGenreEntity>
}

@Dao
interface ReadingDao {
    @Insert
    suspend fun insertSession(session: ReadingSessionEntity): Long

    @Update
    suspend fun updateSession(session: ReadingSessionEntity): Int

    @Query("SELECT * FROM reading_sessions WHERE bookId = :bookId AND finishedAt IS NULL ORDER BY startedAt DESC LIMIT 1")
    suspend fun activeSession(bookId: Long): ReadingSessionEntity?

    @Query("SELECT * FROM reading_sessions WHERE bookId = :bookId ORDER BY startedAt DESC")
    fun observeSessions(bookId: Long): Flow<List<ReadingSessionEntity>>

    @Query("SELECT * FROM reading_sessions ORDER BY startedAt DESC")
    fun observeAllSessions(): Flow<List<ReadingSessionEntity>>

    @Query("SELECT * FROM reading_sessions WHERE bookId = :bookId ORDER BY startedAt DESC")
    suspend fun sessionsForBook(bookId: Long): List<ReadingSessionEntity>

    @Insert
    suspend fun insertProgress(progress: ReadingProgressEntity): Long

    @Query("SELECT * FROM reading_progress WHERE bookId = :bookId ORDER BY recordedAt DESC")
    fun observeProgress(bookId: Long): Flow<List<ReadingProgressEntity>>

    @Query("SELECT * FROM reading_progress WHERE bookId = :bookId ORDER BY recordedAt ASC")
    suspend fun progressForBook(bookId: Long): List<ReadingProgressEntity>

    @Query("SELECT * FROM reading_progress ORDER BY id")
    suspend fun allProgress(): List<ReadingProgressEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProgress(list: List<ReadingProgressEntity>)

    @Insert
    suspend fun insertSessions(list: List<ReadingSessionEntity>)

    @Query("DELETE FROM reading_sessions WHERE bookId = :bookId")
    suspend fun deleteSessionsForBook(bookId: Long)

    @Query("DELETE FROM reading_progress WHERE bookId = :bookId")
    suspend fun deleteProgressForBook(bookId: Long)
}

@Dao
interface NotesDao {
    @Insert
    suspend fun insert(note: NoteEntity): Long

    @Update
    suspend fun update(note: NoteEntity): Int

    @Delete
    suspend fun delete(note: NoteEntity)

    @Query("SELECT * FROM notes WHERE bookId = :bookId ORDER BY createdAt DESC")
    fun observeForBook(bookId: Long): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes WHERE bookId = :bookId ORDER BY createdAt DESC")
    suspend fun forBook(bookId: Long): List<NoteEntity>

    @Query("SELECT * FROM notes ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes")
    suspend fun all(): List<NoteEntity>

    @Query("DELETE FROM notes WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(list: List<NoteEntity>)
}

@Dao
interface QuotesDao {
    @Insert
    suspend fun insert(quote: QuoteEntity): Long

    @Update
    suspend fun update(quote: QuoteEntity): Int

    @Delete
    suspend fun delete(quote: QuoteEntity)

    @Query("SELECT * FROM quotes WHERE bookId = :bookId ORDER BY createdAt DESC")
    fun observeForBook(bookId: Long): Flow<List<QuoteEntity>>

    @Query("SELECT * FROM quotes ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<QuoteEntity>>

    @Query("SELECT * FROM quotes")
    suspend fun all(): List<QuoteEntity>

    @Query("SELECT * FROM quotes WHERE bookId = :bookId ORDER BY createdAt DESC")
    suspend fun forBook(bookId: Long): List<QuoteEntity>

    @Query("DELETE FROM quotes WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(list: List<QuoteEntity>)
}

@Dao
interface ReviewsDao {
    @Insert
    suspend fun insert(review: ReviewEntity): Long

    @Update
    suspend fun update(review: ReviewEntity): Int

    @Query("SELECT * FROM reviews WHERE bookId = :bookId ORDER BY updatedAt DESC")
    fun observeForBook(bookId: Long): Flow<List<ReviewEntity>>

    @Query("SELECT * FROM reviews ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<ReviewEntity>>

    @Query("SELECT * FROM reviews WHERE bookId = :bookId ORDER BY updatedAt DESC LIMIT 1")
    suspend fun latest(bookId: Long): ReviewEntity?

    @Query("SELECT * FROM reviews")
    suspend fun all(): List<ReviewEntity>

    @Query("DELETE FROM reviews WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(list: List<ReviewEntity>)
}

@Dao
interface GoalsDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(goal: ReadingGoalEntity)

    @Query("SELECT * FROM reading_goals WHERE year = :year")
    fun observe(year: Int): Flow<ReadingGoalEntity?>

    @Query("SELECT * FROM reading_goals WHERE year = :year")
    suspend fun get(year: Int): ReadingGoalEntity?

    @Query("SELECT * FROM reading_goals ORDER BY year")
    fun observeAll(): Flow<List<ReadingGoalEntity>>

    @Query("SELECT * FROM reading_goals ORDER BY year")
    suspend fun all(): List<ReadingGoalEntity>

    @Query("DELETE FROM reading_goals")
    suspend fun deleteAll()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(list: List<ReadingGoalEntity>)
}

@Dao
interface SourcesDao {
    @Insert
    suspend fun insert(source: BookSourceEntity): Long

    @Query("SELECT * FROM book_sources WHERE bookId = :bookId ORDER BY isPrimary DESC, fetchedAt DESC")
    fun observeForBook(bookId: Long): Flow<List<BookSourceEntity>>

    @Query("SELECT * FROM book_sources WHERE bookId = :bookId ORDER BY isPrimary DESC, fetchedAt DESC")
    suspend fun forBook(bookId: Long): List<BookSourceEntity>

    @Query("SELECT * FROM book_sources")
    suspend fun all(): List<BookSourceEntity>

    @Query("DELETE FROM book_sources WHERE bookId = :bookId")
    suspend fun deleteForBook(bookId: Long)

    @Query("DELETE FROM book_sources WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(list: List<BookSourceEntity>)

    @Query("UPDATE book_sources SET isPrimary = 0 WHERE bookId = :bookId")
    suspend fun clearPrimary(bookId: Long)
}

@Dao
interface HistoryDao {
    @Insert
    suspend fun insertAll(items: List<MetadataHistoryEntity>)

    @Query("SELECT * FROM metadata_history WHERE bookId = :bookId ORDER BY fetchedAt DESC")
    fun observeForBook(bookId: Long): Flow<List<MetadataHistoryEntity>>

    @Query("SELECT * FROM metadata_history WHERE bookId = :bookId ORDER BY fetchedAt DESC")
    suspend fun forBook(bookId: Long): List<MetadataHistoryEntity>

    @Query("SELECT * FROM metadata_history")
    suspend fun all(): List<MetadataHistoryEntity>

    @Query("DELETE FROM metadata_history WHERE bookId = :bookId")
    suspend fun deleteForBook(bookId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(list: List<MetadataHistoryEntity>)
}
