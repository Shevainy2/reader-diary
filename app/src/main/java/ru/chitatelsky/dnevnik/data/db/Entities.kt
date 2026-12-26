package ru.chitatelsky.dnevnik.data.db

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Junction
import androidx.room.PrimaryKey
import androidx.room.Relation
import ru.chitatelsky.dnevnik.data.model.BookFormat
import ru.chitatelsky.dnevnik.data.model.ReadingKind
import ru.chitatelsky.dnevnik.data.model.ReadingStatus
import ru.chitatelsky.dnevnik.data.model.SourceType

@Entity(
    tableName = "books",
    indices = [
        Index("title"), Index("status"), Index("isbn"), Index("seriesId"),
        Index("addedAt"), Index("updatedAt"), Index("finishedAt"),
        Index("publicationYear"), Index("rating"),
    ],
    foreignKeys = [
        ForeignKey(
            entity = SeriesEntity::class,
            parentColumns = ["id"],
            childColumns = ["seriesId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
)
data class BookEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val subtitle: String? = null,
    val annotation: String? = null,
    val coverFile: String? = null,
    val coverRemoteUrl: String? = null,
    val seriesId: Long? = null,
    val seriesNumber: Float? = null,
    val publicationYear: Int? = null,
    val publisher: String? = null,
    val isbn: String? = null,
    val language: String? = null,
    val originalLanguage: String? = null,
    val translators: String? = null,
    val keywords: String? = null,
    val format: BookFormat = BookFormat.PAPER,
    val status: ReadingStatus = ReadingStatus.WANT,
    val currentPage: Int? = null,
    val totalPages: Int? = null,
    val rating: Int? = null,
    val textCharacters: Long? = null,
    val publicationStatus: String? = null,
    val sourceUrl: String? = null,
    val addedAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val startedAt: Long? = null,
    val finishedAt: Long? = null,
    val favorite: Boolean = false,
    val manualFields: String? = null,
)

@Entity(
    tableName = "authors",
    indices = [Index(value = ["normalizedName"], unique = true)],
)
data class AuthorEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val normalizedName: String,
)

@Entity(
    tableName = "series",
    indices = [Index(value = ["normalizedName"], unique = true)],
)
data class SeriesEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val normalizedName: String,
    val totalVolumes: Int? = null,
    val isCompleted: Boolean = false,
)

@Entity(
    tableName = "genres",
    indices = [Index(value = ["normalizedName"], unique = true)],
)
data class GenreEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val normalizedName: String,
)

@Entity(
    tableName = "book_authors",
    primaryKeys = ["bookId", "authorId"],
    indices = [Index("authorId")],
    foreignKeys = [
        ForeignKey(BookEntity::class, ["id"], ["bookId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(AuthorEntity::class, ["id"], ["authorId"], onDelete = ForeignKey.CASCADE),
    ],
)
data class BookAuthorEntity(val bookId: Long, val authorId: Long)

@Entity(
    tableName = "book_genres",
    primaryKeys = ["bookId", "genreId"],
    indices = [Index("genreId")],
    foreignKeys = [
        ForeignKey(BookEntity::class, ["id"], ["bookId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(GenreEntity::class, ["id"], ["genreId"], onDelete = ForeignKey.CASCADE),
    ],
)
data class BookGenreEntity(val bookId: Long, val genreId: Long)

@Entity(
    tableName = "reading_sessions",
    indices = [Index("bookId"), Index("startedAt"), Index("finishedAt")],
    foreignKeys = [ForeignKey(BookEntity::class, ["id"], ["bookId"], onDelete = ForeignKey.CASCADE)],
)
data class ReadingSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val bookId: Long,
    val startedAt: Long,
    val finishedAt: Long? = null,
    val kind: ReadingKind = ReadingKind.FIRST,
    val startPage: Int? = null,
    val endPage: Int? = null,
    val pagesRead: Int = 0,
    val note: String? = null,
)

@Entity(
    tableName = "reading_progress",
    indices = [Index("bookId"), Index("recordedAt")],
    foreignKeys = [
        ForeignKey(BookEntity::class, ["id"], ["bookId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(ReadingSessionEntity::class, ["id"], ["sessionId"], onDelete = ForeignKey.SET_NULL),
    ],
)
data class ReadingProgressEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val bookId: Long,
    val sessionId: Long? = null,
    val page: Int,
    val totalPages: Int? = null,
    val recordedAt: Long = System.currentTimeMillis(),
    val note: String? = null,
)

@Entity(
    tableName = "notes",
    indices = [Index("bookId")],
    foreignKeys = [ForeignKey(BookEntity::class, ["id"], ["bookId"], onDelete = ForeignKey.CASCADE)],
)
data class NoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val bookId: Long,
    val text: String,
    val page: Int? = null,
    val chapter: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "quotes",
    indices = [Index("bookId")],
    foreignKeys = [ForeignKey(BookEntity::class, ["id"], ["bookId"], onDelete = ForeignKey.CASCADE)],
)
data class QuoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val bookId: Long,
    val text: String,
    val page: Int? = null,
    val chapter: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "reviews",
    indices = [Index("bookId")],
    foreignKeys = [ForeignKey(BookEntity::class, ["id"], ["bookId"], onDelete = ForeignKey.CASCADE)],
)
data class ReviewEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val bookId: Long,
    val text: String,
    val rating: Int? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "reading_goals")
data class ReadingGoalEntity(
    @PrimaryKey val year: Int,
    val targetBooks: Int? = null,
    val targetPages: Int? = null,
    val personalGoal: String? = null,
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "book_sources",
    indices = [Index("bookId")],
    foreignKeys = [ForeignKey(BookEntity::class, ["id"], ["bookId"], onDelete = ForeignKey.CASCADE)],
)
data class BookSourceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val bookId: Long,
    val sourceType: SourceType,
    val url: String? = null,
    val externalId: String? = null,
    val title: String? = null,
    val isPrimary: Boolean = false,
    val fetchedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "metadata_history",
    indices = [Index("bookId"), Index(value = ["bookId", "fieldName"])],
    foreignKeys = [ForeignKey(BookEntity::class, ["id"], ["bookId"], onDelete = ForeignKey.CASCADE)],
)
data class MetadataHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val bookId: Long,
    val fieldName: String,
    val sourceType: SourceType,
    val sourceUrl: String? = null,
    val originalValue: String? = null,
    val currentValue: String? = null,
    val fetchedAt: Long = System.currentTimeMillis(),
)

data class BookRelations(
    @Embedded val book: BookEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "id",
        associateBy = Junction(
            value = BookAuthorEntity::class,
            parentColumn = "bookId",
            entityColumn = "authorId",
        ),
    )
    val authors: List<AuthorEntity>,
    @Relation(
        parentColumn = "id",
        entityColumn = "id",
        associateBy = Junction(
            value = BookGenreEntity::class,
            parentColumn = "bookId",
            entityColumn = "genreId",
        ),
    )
    val genres: List<GenreEntity>,
    @Relation(parentColumn = "seriesId", entityColumn = "id")
    val series: List<SeriesEntity>,
)

data class LibraryRow(
    @Embedded val book: BookEntity,
    val authorsText: String? = null,
    val genresText: String? = null,
    val seriesName: String? = null,
)

data class SeriesSummary(
    @Embedded val series: SeriesEntity,
    val ownedCount: Int,
    val readCount: Int,
)

data class NamedCount(val name: String, val count: Int)

data class AuthorSummary(val name: String, val bookCount: Int, val readCount: Int, val averageRating: Float?)

data class SeriesBookRow(
    @Embedded val book: BookEntity,
    @ColumnInfo(name = "authorsText") val authorsText: String? = null,
)

data class AuthorBookRow(
    @Embedded val book: BookEntity,
    @ColumnInfo(name = "authorsText") val authorsText: String? = null,
)

data class DuplicateCandidate(
    val id: Long,
    val title: String,
    val isbn: String?,
)
