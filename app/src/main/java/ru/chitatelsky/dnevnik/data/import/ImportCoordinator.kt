package ru.chitatelsky.dnevnik.data.importer

import android.net.Uri
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ru.chitatelsky.dnevnik.data.cover.CoverStorage
import ru.chitatelsky.dnevnik.data.model.BookDraft
import ru.chitatelsky.dnevnik.data.model.BookWithDetails
import ru.chitatelsky.dnevnik.data.model.EnrichmentField
import ru.chitatelsky.dnevnik.data.model.FieldCandidate
import ru.chitatelsky.dnevnik.data.model.ImportedBook
import ru.chitatelsky.dnevnik.data.model.PendingHistory
import ru.chitatelsky.dnevnik.data.model.RemoteBook
import ru.chitatelsky.dnevnik.data.model.SourceType
import ru.chitatelsky.dnevnik.data.prefs.SettingsRepository
import ru.chitatelsky.dnevnik.data.remote.MetadataMerger
import ru.chitatelsky.dnevnik.data.remote.MetadataSearchService
import ru.chitatelsky.dnevnik.data.remote.toDraft
import ru.chitatelsky.dnevnik.data.repository.BookRepository
import javax.inject.Inject
import javax.inject.Singleton

data class ImportPreviewData(
    val draft: BookDraft,
    val sourceName: String,
    val notes: List<String> = emptyList(),
    val warnings: List<String> = emptyList(),
    val baseSource: SourceType = SourceType.FB2,
    val existingBookId: Long? = null,
    val editing: Boolean = false,
    val remoteCandidates: List<RemoteBook> = emptyList(),
    val conflicts: Map<EnrichmentField, List<FieldCandidate>> = emptyMap(),
    val history: List<PendingHistory> = emptyList(),
    val missingFields: List<EnrichmentField> = emptyList(),
    val duplicateIds: List<Long> = emptyList(),
    val enrichBusy: Boolean = false,
    val enrichMessage: String? = null,
    val saveBusy: Boolean = false,
    val savedBookId: Long? = null,
)

data class BatchItem(
    val index: Int,
    val fileName: String,
    val imported: ImportedBook? = null,
    val failure: ImportFailure? = null,
    val isDuplicate: Boolean = false,
    val include: Boolean = false,
    val saved: Boolean = false,
)

data class BatchState(
    val isImporting: Boolean = false,
    val isSaving: Boolean = false,
    val total: Int = 0,
    val processed: Int = 0,
    val items: List<BatchItem> = emptyList(),
    val savedBooks: Int = 0,
    val error: String? = null,
)

fun BookWithDetails.toDraft(): BookDraft = BookDraft(
    id = book.id,
    title = book.title,
    subtitle = book.subtitle,
    annotation = book.annotation,
    authors = authors,
    seriesName = series?.name,
    seriesNumber = book.seriesNumber,
    genres = genres,
    keywords = book.keywords,
    publicationYear = book.publicationYear,
    publisher = book.publisher,
    isbn = book.isbn,
    language = book.language,
    originalLanguage = book.originalLanguage,
    translators = book.translators,
    format = book.format,
    status = book.status,
    currentPage = book.currentPage,
    totalPages = book.totalPages,
    rating = book.rating,
    textCharacters = book.textCharacters,
    publicationStatus = book.publicationStatus,
    sourceUrl = book.sourceUrl,
    coverFile = book.coverFile,
    coverRemoteUrl = book.coverRemoteUrl,
    startedAt = book.startedAt,
    finishedAt = book.finishedAt,
    favorite = book.favorite,
    sourceType = SourceType.MANUAL,
    sourceTitle = "Редактирование",
    addedAt = book.addedAt,
)

@Singleton
class ImportCoordinator @Inject constructor(
    private val importer: BookFileImporter,
    private val repository: BookRepository,
    private val searchService: MetadataSearchService,
    private val settingsRepository: SettingsRepository,
    private val coverStorage: CoverStorage,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var batchJob: Job? = null
    private val _preview = MutableStateFlow<ImportPreviewData?>(null)
    val preview: StateFlow<ImportPreviewData?> = _preview.asStateFlow()
    private val _batch = MutableStateFlow(BatchState())
    val batch: StateFlow<BatchState> = _batch.asStateFlow()

    suspend fun prepareFromUri(uri: Uri): Boolean {
        return try {
            val imported = importer.import(uri)
            prepareFromImported(imported)
            true
        } catch (e: ImportException) {
            _preview.value = ImportPreviewData(
                draft = BookDraft(title = ""),
                sourceName = uri.lastPathSegment.orEmpty(),
                warnings = listOf("IMPORT_ERROR:${e.failure.name}"),
            )
            false
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            _preview.value = ImportPreviewData(
                draft = BookDraft(title = ""),
                sourceName = uri.lastPathSegment.orEmpty(),
                warnings = listOf("IMPORT_ERROR:INVALID_XML"),
            )
            false
        }
    }

    suspend fun prepareFromImported(imported: ImportedBook) {
        val savedCover = imported.coverBytes?.let { coverStorage.saveFromBytes(it) }
        val draft = imported.draft.copy(coverFile = savedCover)
        val dups = repository.findDuplicates(draft.title, draft.isbn)
        _preview.value = ImportPreviewData(
            draft = draft,
            sourceName = imported.sourceName,
            notes = imported.notes,
            warnings = imported.warnings,
            baseSource = draft.sourceType,
            missingFields = MetadataMerger.missingFields(draft),
            duplicateIds = dups.map { it.id },
        )
    }

    fun prepareOnline(remote: RemoteBook) {
        val draft = remote.toDraft()
        _preview.value = ImportPreviewData(
            draft = draft,
            sourceName = remote.source.name + " • " + remote.title.take(70),
            notes = emptyList(),
            baseSource = remote.source,
            remoteCandidates = listOf(remote),
            missingFields = MetadataMerger.missingFields(draft),
        )
    }

    suspend fun prepareEnrichment(bookId: Long, remote: RemoteBook) {
        val details = repository.getBookOnce(bookId) ?: return
        val base = details.toDraft()
        val settings = settingsRepository.settings.first()
        val merged = MetadataMerger.merge(base, base.sourceType, listOf(remote), settings.sourcePriority + listOf(SourceType.MANUAL))
        _preview.value = ImportPreviewData(
            draft = merged.draft,
            sourceName = remote.source.name + " • " + remote.title.take(70),
            notes = listOf("Дополнение существующей карточки. Ручные правки защищены."),
            baseSource = base.sourceType,
            existingBookId = bookId,
            remoteCandidates = listOf(remote),
            conflicts = merged.conflicts,
            history = merged.history,
            missingFields = MetadataMerger.missingFields(merged.draft),
        )
    }

    fun updateDraft(draft: BookDraft) {
        _preview.update { it?.copy(draft = draft, missingFields = MetadataMerger.missingFields(draft)) }
    }

    fun setEditing(editing: Boolean) = _preview.update { it?.copy(editing = editing) }

    fun chooseCandidate(field: EnrichmentField, candidate: FieldCandidate) {
        _preview.update { current ->
            if (current == null) return@update null
            val updated = MetadataMerger.applyFieldValue(current.draft, field, candidate.value)
            val histories = current.history.filterNot { it.field == field.key } +
                if (candidate.source != current.baseSource) {
                    listOf(PendingHistory(field.key, candidate.source, candidate.sourceUrl, null, candidate.value))
                } else emptyList()
            current.copy(
                draft = updated,
                conflicts = current.conflicts - field,
                history = histories,
                missingFields = MetadataMerger.missingFields(updated),
            )
        }
    }

    suspend fun enrichMissing() {
        val current = _preview.value ?: return
        if (current.enrichBusy) return
        val title = current.draft.title
        if (title.isBlank()) return
        _preview.update { it?.copy(enrichBusy = true, enrichMessage = null) }
        val query = (title + " " + current.draft.authors.firstOrNull().orEmpty()).trim()
        val outcome = searchService.search(query)
        val settings = settingsRepository.settings.first()
        if (outcome.results.isEmpty()) {
            val errorText = when {
                outcome.errors.any { it.reason == ru.chitatelsky.dnevnik.data.remote.SourceFailure.OFFLINE } -> "Нет подключения к интернету. Данные FB2 сохранены без изменений — можно продолжить офлайн."
                outcome.errors.any { it.reason == ru.chitatelsky.dnevnik.data.remote.SourceFailure.DISABLED } -> "Все сетевые источники отключены в настройках."
                outcome.errors.isNotEmpty() -> "Источники временно недоступны. Можно повторить позже или заполнить поля вручную."
                else -> "Подходящих публичных карточек не найдено. Проверьте название или добавьте сведения вручную."
            }
            _preview.update { it?.copy(enrichBusy = false, enrichMessage = errorText) }
            return
        }
        val candidates = outcome.results.take(6)
        val latest = _preview.value ?: return
        val merged = MetadataMerger.merge(latest.draft, latest.baseSource, candidates, settings.sourcePriority + SourceType.MANUAL)
        val newConflicts = linkedMapOf<EnrichmentField, List<FieldCandidate>>().apply {
            putAll(latest.conflicts)
            merged.conflicts.forEach { (field, candidates) -> putIfAbsent(field, candidates) }
        }
        val message = if (merged.history.isNotEmpty()) {
            "Дополнено полей: ${merged.history.size}. Источники: ${merged.sourcesUsed.joinToString { it.name }}."
        } else "Найдено карточек: ${candidates.size}. Новых недостающих полей не обнаружено."
        _preview.update {
            it?.copy(
                draft = merged.draft,
                remoteCandidates = (it.remoteCandidates + candidates).distinctBy { r -> r.source to r.externalId }.take(8),
                conflicts = newConflicts,
                history = (it.history + merged.history).distinctBy { h -> h.field to h.currentValue },
                missingFields = MetadataMerger.missingFields(merged.draft),
                enrichBusy = false,
                enrichMessage = message,
            )
        }
    }

    suspend fun savePreview(confirmDuplicate: Boolean = false): SavePreviewOutcome {
        val current = _preview.value ?: return SavePreviewOutcome.Error("Нет данных для сохранения")
        if (current.draft.title.isBlank()) return SavePreviewOutcome.Error("Введите название книги")
        if (current.duplicateIds.isNotEmpty() && !confirmDuplicate && current.existingBookId == null) {
            return SavePreviewOutcome.DuplicateWarning(current.duplicateIds)
        }
        _preview.update { it?.copy(saveBusy = true) }
        return try {
            val id = repository.saveDraft(
                input = current.draft,
                manualEdit = current.editing,
                histories = current.history,
                // Saving an already reviewed enrichment preview is an explicit confirmation:
                // previously locked fields (especially the cover) must match what the user sees.
                ignoreManualLocks = current.existingBookId != null,
            )
            _preview.update { it?.copy(saveBusy = false, savedBookId = id) }
            SavePreviewOutcome.Saved(id)
        } catch (e: Exception) {
            _preview.update { it?.copy(saveBusy = false) }
            SavePreviewOutcome.Error(e.message ?: "Не удалось сохранить книгу")
        }
    }

    fun clearPreview() {
        val preview = _preview.value
        if (preview != null && preview.existingBookId == null && preview.draft.coverFile != null && preview.history.isEmpty() && preview.remoteCandidates.isEmpty()) {
            scope.launch { repository.cleanupOrphanCovers() }
        }
        _preview.value = null
    }

    fun startBatch(uris: List<Uri>) {
        if (_batch.value.isImporting || _batch.value.isSaving) return
        _batch.value = BatchState(isImporting = true, total = uris.size)
        batchJob = scope.launch {
            try {
                uris.forEachIndexed { index, uri ->
                    var name = uri.lastPathSegment?.substringAfterLast('/') ?: "Файл ${index + 1}"
                    try {
                        val imported = importer.import(uri)
                        name = imported.draft.sourceTitle ?: name
                        val duplicates = repository.findDuplicates(imported.draft.title, imported.draft.isbn)
                        val item = BatchItem(index, name, imported, isDuplicate = duplicates.isNotEmpty(), include = duplicates.isEmpty())
                        _batch.update { state -> state.copy(items = state.items + item, processed = index + 1) }
                    } catch (e: ImportException) {
                        val item = BatchItem(index, name, failure = e.failure)
                        _batch.update { state -> state.copy(items = state.items + item, processed = index + 1) }
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        val item = BatchItem(index, name, failure = ImportFailure.READ_ERROR)
                        _batch.update { state -> state.copy(items = state.items + item, processed = index + 1) }
                    }
                }
            } finally {
                _batch.update { it.copy(isImporting = false) }
            }
        }
    }

    fun cancelBatch() {
        batchJob?.cancel()
        batchJob = null
        if (_batch.value.isImporting) {
            _batch.update { it.copy(isImporting = false, error = "Импорт отменён") }
        }
    }

    fun toggleBatchItem(index: Int) {
        if (_batch.value.isSaving) return
        _batch.update { state ->
            state.copy(items = state.items.map { if (it.index == index && it.imported != null && !it.saved) it.copy(include = !it.include) else it })
        }
    }

    fun setAllBatch(include: Boolean) {
        if (_batch.value.isSaving) return
        _batch.update { state ->
            state.copy(items = state.items.map { if (it.imported != null && !it.saved) it.copy(include = include) else it })
        }
    }

    fun saveBatch() {
        val state = _batch.value
        if (state.isImporting || state.isSaving) return
        val toSave = state.items.filter { it.include && !it.saved && it.imported != null }
        if (toSave.isEmpty()) return
        _batch.update { it.copy(isSaving = true) }
        scope.launch {
            try {
                var saved = 0
                val savedIndices = mutableSetOf<Int>()
                toSave.forEach { item ->
                    runCatching { repository.saveDraft(item.imported!!.draft, manualEdit = false) }
                        .onSuccess { saved++; savedIndices += item.index }
                }
                _batch.update { s ->
                    s.copy(
                        isSaving = false,
                        savedBooks = s.savedBooks + saved,
                        items = s.items.map { if (it.index in savedIndices) it.copy(saved = true, include = false) else it },
                    )
                }
            } catch (e: Exception) {
                _batch.update { it.copy(isSaving = false, error = e.message) }
            }
        }
    }

    fun resetBatch() {
        _batch.value = BatchState()
        scope.launch { repository.cleanupOrphanCovers() }
    }
}

sealed interface SavePreviewOutcome {
    data class Saved(val bookId: Long) : SavePreviewOutcome
    data class DuplicateWarning(val ids: List<Long>) : SavePreviewOutcome
    data class Error(val message: String) : SavePreviewOutcome
}
