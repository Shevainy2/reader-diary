package ru.chitatelsky.dnevnik.data.remote

import ru.chitatelsky.dnevnik.data.model.BookDraft
import ru.chitatelsky.dnevnik.data.model.BookFormat
import ru.chitatelsky.dnevnik.data.model.EnrichmentField
import ru.chitatelsky.dnevnik.data.model.FieldCandidate
import ru.chitatelsky.dnevnik.data.model.MergedMetadata
import ru.chitatelsky.dnevnik.data.model.PendingHistory
import ru.chitatelsky.dnevnik.data.model.RemoteBook
import ru.chitatelsky.dnevnik.data.model.SourceType
import ru.chitatelsky.dnevnik.data.model.normalized
import ru.chitatelsky.dnevnik.data.model.normalizedIsbn
import ru.chitatelsky.dnevnik.data.model.normalizedTitle

fun RemoteBook.toDraft(): BookDraft = BookDraft(
    title = title.trim(),
    annotation = annotation?.trim()?.takeIf { it.isNotBlank() },
    authors = authors.map { it.trim() }.filter { it.isNotBlank() },
    seriesName = series?.trim()?.takeIf { it.isNotBlank() },
    seriesNumber = seriesNumber,
    genres = genres.map { it.trim() }.filter { it.isNotBlank() }.distinct(),
    keywords = tags.map { it.trim() }.filter { it.isNotBlank() }.distinct().joinToString(", ").takeIf { it.isNotBlank() },
    publicationYear = publicationYear,
    publisher = publisher,
    isbn = isbn,
    language = language,
    format = BookFormat.OTHER,
    status = ru.chitatelsky.dnevnik.data.model.ReadingStatus.WANT,
    totalPages = totalPages,
    textCharacters = textCharacters,
    publicationStatus = publicationStatus,
    sourceUrl = url,
    coverRemoteUrl = coverUrl,
    sourceType = source,
    sourceTitle = source.displayName() + " • " + title.take(100),
)

fun SourceType.displayName(): String = when (this) {
    SourceType.MANUAL -> "Вручную"
    SourceType.FB2 -> "FB2"
    SourceType.AUTHOR_TODAY -> "Author.Today"
    SourceType.SEARCHFLOOR -> "Searchfloor"
    SourceType.LITMIR -> "Litmir"
    SourceType.LITNET -> "Litnet"
    SourceType.ROYALLIB -> "RoyalLib"
    SourceType.FLIBUSTA -> "Flibusta"
    SourceType.FANTASY_WORLDS -> "Fantasy Worlds"
    SourceType.URL -> "Ссылка"
    SourceType.BACKUP -> "Резервная копия"
}

object MetadataMerger {
    /**
     * Combines a short search-list card with the full public book page.
     * Non-empty page values win; list-only values (cover, relevance score) fill gaps.
     */
    fun mergeRemoteDetails(card: RemoteBook, detail: RemoteBook): RemoteBook = detail.copy(
        externalId = card.externalId.ifBlank { detail.externalId },
        url = detail.url.ifBlank { card.url },
        title = detail.title.ifBlank { card.title },
        authors = detail.authors.ifEmpty { card.authors },
        coverUrl = detail.coverUrl ?: card.coverUrl,
        annotation = detail.annotation?.takeIf { it.isNotBlank() } ?: card.annotation,
        genres = detail.genres.ifEmpty { card.genres },
        tags = detail.tags.ifEmpty { card.tags },
        series = detail.series?.takeIf { it.isNotBlank() } ?: card.series,
        seriesNumber = detail.seriesNumber ?: card.seriesNumber,
        publicationStatus = detail.publicationStatus?.takeIf { it.isNotBlank() } ?: card.publicationStatus,
        publicationYear = detail.publicationYear ?: card.publicationYear,
        publisher = detail.publisher?.takeIf { it.isNotBlank() } ?: card.publisher,
        isbn = detail.isbn?.takeIf { it.isNotBlank() } ?: card.isbn,
        language = detail.language?.takeIf { it.isNotBlank() } ?: card.language,
        totalPages = detail.totalPages ?: card.totalPages,
        textCharacters = detail.textCharacters ?: card.textCharacters,
        score = card.score,
        detailLoaded = true,
    )

    /**
     * Never overwrites personal fields. Fills only blanks with the highest-priority source.
     * Every disagreement between sources is returned for an explicit user choice.
     */
    fun merge(
        base: BookDraft,
        baseSource: SourceType,
        remotes: List<RemoteBook>,
        priorities: List<SourceType>,
    ): MergedMetadata {
        val cleanRemotes = remotes.filter { it.title.isNotBlank() || it.annotation != null || it.coverUrl != null }
        val conflictMap = linkedMapOf<EnrichmentField, List<FieldCandidate>>()
        val histories = mutableListOf<PendingHistory>()
        var draft = base
        val used = mutableSetOf<SourceType>()

        fun rank(source: SourceType): Int = when (source) {
            SourceType.MANUAL -> -100
            else -> priorities.indexOf(source).let { if (it < 0) 100 else it }
        }

        for (field in EnrichmentField.entries) {
            val baseValue = valueOf(base, field)?.takeIf { it.isNotBlank() }
            val candidates = mutableListOf<FieldCandidate>()
            if (baseValue != null) candidates += FieldCandidate(baseValue, baseSource, base.sourceUrl)
            cleanRemotes.forEach { remote ->
                val value = remoteValue(remote, field)?.takeIf { it.isNotBlank() } ?: return@forEach
                candidates += FieldCandidate(value, remote.source, remote.url)
            }
            val groups = candidates.groupBy { normalizedValue(field, it.value) }
            if (groups.size > 1) {
                conflictMap[field] = candidates.distinctBy { it.source to it.value }
            }
            if (baseValue != null) continue
            val best = candidates.sortedBy { rank(it.source) }.firstOrNull() ?: continue
            draft = applyFieldValue(draft, field, best.value)
            histories += PendingHistory(
                field = field.key,
                source = best.source,
                sourceUrl = best.sourceUrl,
                originalValue = null,
                currentValue = best.value,
            )
            used += best.source
        }
        val merged = draft.copy(sourceType = base.sourceType, sourceUrl = base.sourceUrl)
        return MergedMetadata(
            draft = merged,
            sourcesUsed = used.toList(),
            conflicts = conflictMap,
            history = histories,
        )
    }

    fun missingFields(draft: BookDraft): List<EnrichmentField> = EnrichmentField.entries.filter { field ->
        val value = valueOf(draft, field)
        value.isNullOrBlank()
    }

    fun valueOf(draft: BookDraft, field: EnrichmentField): String? = when (field) {
        EnrichmentField.TITLE -> draft.title
        EnrichmentField.AUTHORS -> draft.authors.joinToString(", ")
        EnrichmentField.ANNOTATION -> draft.annotation
        EnrichmentField.SERIES -> draft.seriesName
        EnrichmentField.SERIES_NUMBER -> draft.seriesNumber?.formatNumber()
        EnrichmentField.GENRES -> draft.genres.joinToString(", ")
        EnrichmentField.YEAR -> draft.publicationYear?.toString()
        EnrichmentField.PUBLISHER -> draft.publisher
        EnrichmentField.ISBN -> draft.isbn
        EnrichmentField.COVER -> draft.coverFile?.takeIf { it.isNotBlank() } ?: draft.coverRemoteUrl
        EnrichmentField.TAGS -> draft.keywords
        EnrichmentField.PUBLICATION_STATUS -> draft.publicationStatus
    }

    fun remoteValue(remote: RemoteBook, field: EnrichmentField): String? = when (field) {
        EnrichmentField.TITLE -> remote.title
        EnrichmentField.AUTHORS -> remote.authors.joinToString(", ")
        EnrichmentField.ANNOTATION -> remote.annotation
        EnrichmentField.SERIES -> remote.series
        EnrichmentField.SERIES_NUMBER -> remote.seriesNumber?.formatNumber()
        EnrichmentField.GENRES -> remote.genres.joinToString(", ")
        EnrichmentField.YEAR -> remote.publicationYear?.toString()
        EnrichmentField.PUBLISHER -> remote.publisher
        EnrichmentField.ISBN -> remote.isbn
        EnrichmentField.COVER -> remote.coverUrl
        EnrichmentField.TAGS -> remote.tags.joinToString(", ")
        EnrichmentField.PUBLICATION_STATUS -> remote.publicationStatus
    }

    fun applyFieldValue(draft: BookDraft, field: EnrichmentField, raw: String?): BookDraft {
        val value = raw?.trim()?.takeIf { it.isNotBlank() }
        return when (field) {
            EnrichmentField.TITLE -> draft.copy(title = value.orEmpty())
            EnrichmentField.AUTHORS -> draft.copy(authors = splitList(value))
            EnrichmentField.ANNOTATION -> draft.copy(annotation = value)
            EnrichmentField.SERIES -> draft.copy(seriesName = value)
            EnrichmentField.SERIES_NUMBER -> draft.copy(seriesNumber = value?.replace(',', '.')?.toFloatOrNull())
            EnrichmentField.GENRES -> draft.copy(genres = splitList(value))
            EnrichmentField.YEAR -> draft.copy(publicationYear = value?.filter(Char::isDigit)?.take(4)?.toIntOrNull())
            EnrichmentField.PUBLISHER -> draft.copy(publisher = value)
            EnrichmentField.ISBN -> draft.copy(isbn = value)
            EnrichmentField.COVER -> if (value != null && (value.startsWith("http://") || value.startsWith("https://"))) {
                draft.copy(coverRemoteUrl = value, coverFile = null)
            } else draft
            EnrichmentField.TAGS -> draft.copy(keywords = value)
            EnrichmentField.PUBLICATION_STATUS -> draft.copy(publicationStatus = value)
        }
    }

    private fun splitList(value: String?): List<String> =
        value.orEmpty().split(Regex("\\s*[,;]\\s*")).map { it.trim() }.filter { it.isNotBlank() }.distinct()

    private fun normalizedValue(field: EnrichmentField, value: String): String = when (field) {
        EnrichmentField.TITLE -> value.normalizedTitle()
        EnrichmentField.AUTHORS, EnrichmentField.GENRES, EnrichmentField.TAGS -> splitList(value).map { it.normalized() }.sorted().joinToString("|")
        EnrichmentField.ISBN -> value.normalizedIsbn()
        EnrichmentField.COVER -> value.substringBefore('?')
        EnrichmentField.YEAR -> value.filter(Char::isDigit).take(4)
        EnrichmentField.SERIES_NUMBER -> value.replace(',', '.').toFloatOrNull()?.formatNumber() ?: value.normalized()
        else -> value.normalized()
    }

    private fun Float.formatNumber(): String =
        if (this == toLong().toFloat()) toLong().toString() else toString().trimEnd('0').trimEnd('.')
}
