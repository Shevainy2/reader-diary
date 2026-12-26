package ru.chitatelsky.dnevnik.data.model

import ru.chitatelsky.dnevnik.data.db.BookEntity
import ru.chitatelsky.dnevnik.data.db.SeriesEntity
import ru.chitatelsky.dnevnik.data.db.AuthorEntity
import java.util.Locale

enum class ReadingStatus { WANT, READING, READ, POSTPONED, UNFINISHED }

enum class BookFormat { PAPER, FB2, FB2_ZIP, EPUB, PDF, AUDIO, OTHER }

enum class SourceType { MANUAL, FB2, AUTHOR_TODAY, SEARCHFLOOR, LITMIR, LITNET, ROYALLIB, FLIBUSTA, FANTASY_WORLDS, URL, BACKUP }

enum class ReadingKind { FIRST, REREAD }

enum class ThemeMode { SYSTEM, LIGHT, DARK }

enum class AppLanguage(val tag: String) {
    SYSTEM(""), RU("ru"), UK("uk"), EN("en")
}

enum class LibraryViewMode { GRID, LIST }

enum class SortMode { TITLE, AUTHOR, ADDED, FINISHED, RATING, SERIES_ORDER }

data class BookDraft(
    val id: Long = 0,
    val title: String = "",
    val subtitle: String? = null,
    val annotation: String? = null,
    val authors: List<String> = emptyList(),
    val seriesName: String? = null,
    val seriesNumber: Float? = null,
    val genres: List<String> = emptyList(),
    val keywords: String? = null,
    val publicationYear: Int? = null,
    val publisher: String? = null,
    val isbn: String? = null,
    val language: String? = null,
    val originalLanguage: String? = null,
    val translators: String? = null,
    val format: BookFormat = BookFormat.PAPER,
    val status: ReadingStatus = ReadingStatus.WANT,
    val currentPage: Int? = null,
    val totalPages: Int? = null,
    val rating: Int? = null,
    val textCharacters: Long? = null,
    val publicationStatus: String? = null,
    val sourceUrl: String? = null,
    val coverFile: String? = null,
    val coverRemoteUrl: String? = null,
    val startedAt: Long? = null,
    val finishedAt: Long? = null,
    val favorite: Boolean = false,
    val sourceType: SourceType = SourceType.MANUAL,
    val sourceTitle: String? = null,
    val addedAt: Long? = null,
)

data class LibraryFilter(
    val query: String = "",
    val favoriteOnly: Boolean = false,
    val statuses: Set<ReadingStatus> = emptySet(),
    val authors: Set<String> = emptySet(),
    val genres: Set<String> = emptySet(),
    val series: Set<String> = emptySet(),
    val publicationYear: Int? = null,
    val readingYear: Int? = null,
    val rating: Int? = null,
    val formats: Set<BookFormat> = emptySet(),
) {
    val activeFilterCount: Int
        get() = (if (favoriteOnly) 1 else 0) + statuses.size + authors.size + genres.size + series.size +
            listOfNotNull(publicationYear, readingYear, rating).size + formats.size

    val hasAnyFilter: Boolean get() = activeFilterCount > 0
}

data class LibraryBook(
    val book: BookEntity,
    val authorsText: String = "",
    val genresText: String = "",
    val seriesName: String? = null,
) {
    val author: String get() = authorsText.ifBlank { "—" }
    val authors: List<String> get() = authorsText.split(", ").filter { it.isNotBlank() }
    val genres: List<String> get() = genresText.split(", ").filter { it.isNotBlank() }
    val progress: Float?
        get() {
            val total = book.totalPages ?: return null
            if (total <= 0) return null
            return ((book.currentPage ?: 0).toFloat() / total).coerceIn(0f, 1f)
        }
}

data class BookWithDetails(
    val book: BookEntity,
    val authors: List<String> = emptyList(),
    val genres: List<String> = emptyList(),
    val series: SeriesEntity? = null,
    val authorRefs: List<AuthorEntity> = emptyList(),
) {
    val progress: Float?
        get() {
            val total = book.totalPages ?: return null
            if (total <= 0) return null
            return ((book.currentPage ?: 0).toFloat() / total).coerceIn(0f, 1f)
        }
}

data class RemoteBook(
    val source: SourceType,
    val externalId: String,
    val url: String,
    val title: String,
    val authors: List<String> = emptyList(),
    val coverUrl: String? = null,
    val annotation: String? = null,
    val genres: List<String> = emptyList(),
    val tags: List<String> = emptyList(),
    val series: String? = null,
    val seriesNumber: Float? = null,
    val publicationStatus: String? = null,
    val publicationYear: Int? = null,
    val publisher: String? = null,
    val isbn: String? = null,
    val language: String? = null,
    val totalPages: Int? = null,
    val textCharacters: Long? = null,
    val score: Float = 0f,
    val detailLoaded: Boolean = false,
) {
    val authorText: String get() = authors.joinToString(", ").ifBlank { "—" }
    val sourceKey: String get() = "${source.name}:$externalId"
}

data class ImportedBook(
    val draft: BookDraft,
    val sourceName: String,
    val notes: List<String> = emptyList(),
    val coverBytes: ByteArray? = null,
    val warnings: List<String> = emptyList(),
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ImportedBook) return false
        return draft == other.draft && sourceName == other.sourceName && notes == other.notes &&
            coverBytes.contentEquals(other.coverBytes) && warnings == other.warnings
    }

    override fun hashCode(): Int {
        var result = draft.hashCode()
        result = 31 * result + sourceName.hashCode()
        result = 31 * result + notes.hashCode()
        result = 31 * result + (coverBytes?.contentHashCode() ?: 0)
        result = 31 * result + warnings.hashCode()
        return result
    }
}

enum class EnrichmentField(val key: String, val labelRu: String) {
    TITLE("title", "Название"),
    AUTHORS("authors", "Авторы"),
    ANNOTATION("annotation", "Аннотация"),
    SERIES("series", "Серия"),
    SERIES_NUMBER("seriesNumber", "Номер тома"),
    GENRES("genres", "Жанры"),
    YEAR("publicationYear", "Год публикации"),
    PUBLISHER("publisher", "Издательство"),
    ISBN("isbn", "ISBN"),
    COVER("cover", "Обложка"),
    TAGS("keywords", "Ключевые слова"),
    PUBLICATION_STATUS("publicationStatus", "Статус публикации"),
}

data class FieldCandidate(
    val value: String,
    val source: SourceType,
    val sourceUrl: String? = null,
)

data class MergedMetadata(
    val draft: BookDraft,
    val sourcesUsed: List<SourceType>,
    val conflicts: Map<EnrichmentField, List<FieldCandidate>>,
    val history: List<PendingHistory>,
)

data class PendingHistory(
    val field: String,
    val source: SourceType,
    val sourceUrl: String?,
    val originalValue: String?,
    val currentValue: String?,
)

fun String.normalized(): String =
    trim().lowercase(Locale.ROOT).replace('ё', 'е').replace(Regex("\\s+"), " ")

fun String.normalizedTitle(): String =
    normalized().replace(Regex("[«»\"'„“”‘’]"), "").replace(Regex("[.,:;!?—–-]"), " ").replace(Regex("\\s+"), " ").trim()

fun String.normalizedIsbn(): String = filter { it.isDigit() || it == 'X' || it == 'x' }.uppercase(Locale.ROOT)
