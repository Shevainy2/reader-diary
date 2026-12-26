@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)

package ru.chitatelsky.dnevnik.ui.viewmodels

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import ru.chitatelsky.dnevnik.data.backup.BackupException
import ru.chitatelsky.dnevnik.data.backup.BackupFailure
import ru.chitatelsky.dnevnik.data.backup.BackupManager
import ru.chitatelsky.dnevnik.data.backup.CloudBackupStore
import ru.chitatelsky.dnevnik.data.backup.RestoreMode
import ru.chitatelsky.dnevnik.data.backup.RestoreReport
import ru.chitatelsky.dnevnik.data.cover.CoverStorage
import ru.chitatelsky.dnevnik.data.db.BookSourceEntity
import ru.chitatelsky.dnevnik.data.db.AuthorBookRow
import ru.chitatelsky.dnevnik.data.db.AuthorEntity
import ru.chitatelsky.dnevnik.data.db.NoteEntity
import ru.chitatelsky.dnevnik.data.db.QuoteEntity
import ru.chitatelsky.dnevnik.data.db.ReadingGoalEntity
import ru.chitatelsky.dnevnik.data.db.ReadingSessionEntity
import ru.chitatelsky.dnevnik.data.db.ReviewEntity
import ru.chitatelsky.dnevnik.data.db.SeriesBookRow
import ru.chitatelsky.dnevnik.data.db.SeriesEntity
import ru.chitatelsky.dnevnik.data.db.SeriesSummary
import ru.chitatelsky.dnevnik.data.importer.ImportCoordinator
import ru.chitatelsky.dnevnik.data.importer.toDraft
import ru.chitatelsky.dnevnik.data.model.BookDraft
import ru.chitatelsky.dnevnik.data.model.LibraryBook
import ru.chitatelsky.dnevnik.data.model.RemoteBook
import ru.chitatelsky.dnevnik.data.model.SourceType
import ru.chitatelsky.dnevnik.data.prefs.AppSettings
import ru.chitatelsky.dnevnik.data.prefs.SettingsRepository
import ru.chitatelsky.dnevnik.data.remote.MetadataSearchService
import ru.chitatelsky.dnevnik.data.remote.SearchOutcome
import ru.chitatelsky.dnevnik.data.remote.SourceError
import ru.chitatelsky.dnevnik.data.remote.SourceFailure
import ru.chitatelsky.dnevnik.data.repository.BookRepository
import ru.chitatelsky.dnevnik.domain.ReadingStatistics
import ru.chitatelsky.dnevnik.domain.StatsCalculator
import java.time.LocalDate
import javax.inject.Inject
import kotlin.math.roundToInt

@HiltViewModel
class AnnotationsViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: BookRepository,
) : ViewModel() {
    val bookId: Long = savedStateHandle.get<String>("id")?.toLongOrNull() ?: 0L
    val notes: StateFlow<List<NoteEntity>> = repository.observeNotes(bookId).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val quotes: StateFlow<List<QuoteEntity>> = repository.observeQuotes(bookId).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val reviews: StateFlow<List<ReviewEntity>> = repository.observeReviews(bookId).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 2)
    val messages = _messages.asSharedFlow()

    fun saveNote(id: Long, text: String, page: Int?, chapter: String?) = viewModelScope.launch {
        if (text.isBlank()) { _messages.tryEmit("Введите текст заметки"); return@launch }
        runCatching { repository.saveNote(bookId, id, text, page, chapter) }
            .onSuccess { _messages.tryEmit(if (id == 0L) "Заметка добавлена" else "Заметка сохранена") }
            .onFailure { _messages.tryEmit("Не удалось сохранить заметку") }
    }

    fun deleteNote(note: NoteEntity) = viewModelScope.launch {
        runCatching { repository.deleteNote(note) }.onSuccess { _messages.tryEmit("Заметка удалена") }
    }

    fun saveQuote(id: Long, text: String, page: Int?, chapter: String?) = viewModelScope.launch {
        if (text.isBlank()) { _messages.tryEmit("Введите цитату"); return@launch }
        runCatching { repository.saveQuote(bookId, id, text, page, chapter) }
            .onSuccess { _messages.tryEmit(if (id == 0L) "Цитата сохранена" else "Цитата обновлена") }
            .onFailure { _messages.tryEmit("Не удалось сохранить цитату") }
    }

    fun deleteQuote(quote: QuoteEntity) = viewModelScope.launch {
        runCatching { repository.deleteQuote(quote) }.onSuccess { _messages.tryEmit("Цитата удалена") }
    }

    fun saveReview(text: String, rating: Int?) = viewModelScope.launch {
        runCatching { repository.saveReview(bookId, text, rating) }
            .onSuccess { _messages.tryEmit(if (text.isBlank()) "Отзыв удалён" else "Отзыв сохранён") }
            .onFailure { _messages.tryEmit("Не удалось сохранить отзыв") }
    }
}

data class BookEditorState(
    val loading: Boolean = false,
    val saving: Boolean = false,
    val draft: BookDraft = BookDraft(),
    val savedId: Long? = null,
    val message: String? = null,
    val isExisting: Boolean = false,
)

@HiltViewModel
class BookEditViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: BookRepository,
    private val coverStorage: CoverStorage,
) : ViewModel() {
    val bookId: Long = savedStateHandle.get<String>("id")?.toLongOrNull() ?: 0L
    private val _state = MutableStateFlow(BookEditorState(loading = bookId > 0, isExisting = bookId > 0))
    val state: StateFlow<BookEditorState> = _state.asStateFlow()

    init {
        if (bookId > 0) {
            viewModelScope.launch {
                val details = repository.getBookOnce(bookId)
                _state.update { it.copy(loading = false, draft = details?.toDraft() ?: BookDraft()) }
            }
        }
    }

    fun update(transform: (BookDraft) -> BookDraft) {
        _state.update { it.copy(draft = transform(it.draft), message = null) }
    }

    fun updateTitle(value: String) = update { it.copy(title = value.take(300)) }

    fun save() = viewModelScope.launch {
        val draft = _state.value.draft
        if (draft.title.isBlank()) { _state.update { it.copy(message = "Введите название книги") }; return@launch }
        val total = draft.totalPages
        val current = draft.currentPage
        if (total != null && total <= 0) { _state.update { it.copy(message = "Количество страниц должно быть больше нуля") }; return@launch }
        if (current != null && total != null && current > total) { _state.update { it.copy(message = "Текущая страница не может быть больше общего числа страниц") }; return@launch }
        if (draft.startedAt != null && draft.finishedAt != null && draft.finishedAt!! < draft.startedAt!!) {
            _state.update { it.copy(message = "Дата окончания не может быть раньше даты начала") }
            return@launch
        }
        _state.update { it.copy(saving = true, message = null) }
        runCatching { repository.saveDraft(draft, manualEdit = true) }
            .onSuccess { id -> _state.update { it.copy(saving = false, savedId = id) } }
            .onFailure { e -> _state.update { it.copy(saving = false, message = e.message ?: "Не удалось сохранить книгу") } }
    }

    fun pickCover(uri: Uri) = viewModelScope.launch {
        val fileName = coverStorage.saveFromUri(uri)
        if (fileName != null) update { it.copy(coverFile = fileName, coverRemoteUrl = null) }
        else _state.update { it.copy(message = "Не удалось прочитать изображение. Поддерживаются JPG, PNG, GIF и WebP до 8 МБ") }
    }

    fun removeCover() = update { it.copy(coverFile = null, coverRemoteUrl = null) }
    fun consumeMessage() = _state.update { it.copy(message = null) }
}

data class OnlineSearchState(
    val query: String = "",
    val results: List<RemoteBook> = emptyList(),
    val loading: Boolean = false,
    val searched: Boolean = false,
    val errors: List<SourceError> = emptyList(),
    val selectingId: String? = null,
    val message: String? = null,
    val detailLoadingKeys: Set<String> = emptySet(),
    val detailProgressDone: Int = 0,
    val detailProgressTotal: Int = 0,
)

@HiltViewModel
class OnlineSearchViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val searchService: MetadataSearchService,
    private val coordinator: ImportCoordinator,
    private val repository: BookRepository,
) : ViewModel() {
    val bookId: Long = savedStateHandle.get<String>("bookId")?.toLongOrNull() ?: 0L
    private val _state = MutableStateFlow(OnlineSearchState(query = savedStateHandle.get<String>("query").orEmpty()))
    val state: StateFlow<OnlineSearchState> = _state.asStateFlow()
    private val _previewReady = MutableStateFlow(false)
    val previewReady: StateFlow<Boolean> = _previewReady
    private var searchJob: Job? = null

    init {
        if (_state.value.query.isNotBlank()) {
            search()
        } else if (bookId > 0) {
            // "Обновить из интернета" in a library book opens this screen without a query.
            // Fill it from the book itself and start searching immediately.
            _state.update { it.copy(loading = true) }
            viewModelScope.launch {
                val details = runCatching { repository.getBookOnce(bookId) }.getOrNull()
                if (details == null) {
                    _state.update {
                        it.copy(loading = false, message = "Не удалось найти текущую книгу в библиотеке. Вернитесь назад и попробуйте снова.")
                    }
                    return@launch
                }
                val title = details.book.title.trim().take(300)
                _state.update { it.copy(query = title, loading = false, message = null) }
                if (title.isNotBlank()) {
                    search()
                } else {
                    _state.update { it.copy(message = "У книги не указано название — введите запрос вручную") }
                }
            }
        }
    }

    fun setQuery(value: String) { _state.update { it.copy(query = value.take(500), message = null) } }

    fun clearQuery() {
        searchJob?.cancel()
        searchJob = null
        _state.value = OnlineSearchState()
    }

    fun chooseExample(query: String) {
        _state.update { it.copy(query = query) }
        search()
    }

    fun search() {
        val raw = _state.value.query.trim()
        if (raw.isBlank()) { _state.update { it.copy(message = "Введите название, автора, ISBN или ссылку") }; return }
        searchJob?.cancel()
        _state.update {
            it.copy(
                loading = true, message = null, errors = emptyList(), searched = false, results = emptyList(),
                detailLoadingKeys = emptySet(), detailProgressDone = 0, detailProgressTotal = 0,
            )
        }
        searchJob = viewModelScope.launch {
            val outcome: SearchOutcome = try {
                if (raw.startsWith("http://", true) || raw.startsWith("https://", true)) searchService.fetch(raw)
                else searchService.search(raw)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                SearchOutcome(emptyList(), listOf(SourceError(SourceType.URL, SourceFailure.PARSE_ERROR)))
            }
            _state.update { it.copy(loading = false, searched = true, results = outcome.results, errors = outcome.errors) }
            // Search pages often contain only a preview card. Load the public book pages in
            // parallel (bounded concurrency) and progressively replace cards with full data.
            enrichSearchResults(outcome.results)
        }
    }

    private suspend fun enrichSearchResults(results: List<RemoteBook>) {
        val perSourceLimit = mapOf(
            SourceType.AUTHOR_TODAY to 6, SourceType.SEARCHFLOOR to 10,
            SourceType.LITMIR to 5, SourceType.LITNET to 4, SourceType.ROYALLIB to 4, SourceType.FLIBUSTA to 3,
            SourceType.FANTASY_WORLDS to 5,
        )
        val counts = mutableMapOf<SourceType, Int>()
        val plan = results.filter { card ->
            if (card.detailLoaded) return@filter false
            val used = counts[card.source] ?: 0
            val limit = perSourceLimit[card.source] ?: 0
            if (used >= limit) return@filter false
            counts[card.source] = used + 1
            true
        }
        if (plan.isEmpty()) return
        _state.update {
            it.copy(
                detailLoadingKeys = plan.map { card -> card.sourceKey }.toSet(),
                detailProgressDone = 0,
                detailProgressTotal = plan.size,
            )
        }
        try {
            val gate = Semaphore(4)
            coroutineScope {
                plan.map { card ->
                    async {
                        gate.withPermit {
                            val enriched = searchService.enrichDetails(card)
                            _state.update { current ->
                                if (current.results.none { it.sourceKey == card.sourceKey }) current
                                else current.copy(
                                    results = current.results.map { if (it.sourceKey == card.sourceKey) enriched else it },
                                    detailLoadingKeys = current.detailLoadingKeys - card.sourceKey,
                                    detailProgressDone = current.detailProgressDone + 1,
                                )
                            }
                        }
                    }
                }.awaitAll()
            }
        } finally {
            _state.update { it.copy(detailLoadingKeys = emptySet()) }
        }
    }

    fun select(remote: RemoteBook) {
        if (_state.value.selectingId != null) return
        val key = remote.sourceKey
        _state.update { it.copy(selectingId = key, message = null) }
        viewModelScope.launch {
            // Even if background preloading has not reached this card yet, open its public
            // page now. The preview is shown only after the page has been read successfully.
            val detailed = if (remote.detailLoaded) remote else searchService.enrichDetails(remote)
            if (!detailed.detailLoaded) {
                val name = when (remote.source) {
                    SourceType.AUTHOR_TODAY -> "Author.Today"
                    SourceType.SEARCHFLOOR -> "Searchfloor"
                    SourceType.LITMIR -> "Litmir"
                    SourceType.LITNET -> "Litnet"
                    SourceType.ROYALLIB -> "RoyalLib"
                    SourceType.FLIBUSTA -> "Flibusta"
                    SourceType.FANTASY_WORLDS -> "Fantasy Worlds"
                    else -> remote.source.name
                }
                _state.update {
                    it.copy(
                        selectingId = null,
                        message = "Не удалось загрузить полную страницу книги на $name. Проверьте соединение с интернетом и повторите попытку.",
                    )
                }
                return@launch
            }
            _state.update { current ->
                current.copy(
                    results = current.results.map { if (it.sourceKey == key) detailed else it },
                    detailLoadingKeys = current.detailLoadingKeys - key,
                )
            }
            runCatching {
                if (bookId > 0) coordinator.prepareEnrichment(bookId, detailed) else coordinator.prepareOnline(detailed)
            }.onSuccess { _previewReady.value = true; _state.update { it.copy(selectingId = null) } }
                .onFailure { _state.update { it.copy(selectingId = null, message = "Не удалось открыть карточку: ${it.message ?: "неизвестная ошибка"}") } }
        }
    }

    fun consumePreviewReady() { _previewReady.value = false }
}

private data class StatsBundle(
    val books: List<LibraryBook>,
    val sessions: List<ReadingSessionEntity>,
    val goals: List<ReadingGoalEntity>,
    val series: List<SeriesSummary>,
    val settings: AppSettings,
)

data class StatsUiState(
    val loading: Boolean = true,
    val selectedYear: Int = LocalDate.now().year,
    val stats: ReadingStatistics? = null,
    val goal: ReadingGoalEntity? = null,
    val includeRereads: Boolean = false,
)

@HiltViewModel
class StatsViewModel @Inject constructor(
    private val repository: BookRepository,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {
    private val selectedYear = MutableStateFlow(LocalDate.now().year)
    private val bundle = combine(
        repository.observeAllFull(), repository.observeAllSessions(), repository.observeGoals(),
        repository.observeSeries(), settingsRepository.settings,
    ) { books, sessions, goals, series, settings -> StatsBundle(books, sessions, goals, series, settings) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StatsBundle(emptyList(), emptyList(), emptyList(), emptyList(), AppSettings()))

    val state: StateFlow<StatsUiState> = combine(bundle, selectedYear) { b, year ->
        val completedSeries = b.series.count { it.series.isCompleted && it.ownedCount > 0 && it.readCount >= it.ownedCount }
        val stats = StatsCalculator.calculate(b.books, b.sessions, year, b.settings.includeRereadsInStats, completedSeries)
        StatsUiState(
            loading = false,
            selectedYear = year,
            stats = stats,
            goal = b.goals.firstOrNull { it.year == year },
            includeRereads = b.settings.includeRereadsInStats,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StatsUiState())

    fun selectYear(year: Int) { selectedYear.value = year }
    fun setIncludeRereads(enabled: Boolean) = viewModelScope.launch { settingsRepository.setIncludeRereads(enabled) }
    fun saveGoal(year: Int, books: Int?, pages: Int?, text: String?) = viewModelScope.launch {
        runCatching { repository.saveGoal(year, books, pages, text) }
    }
}

data class GoalsUiState(
    val selectedYear: Int = LocalDate.now().year,
    val goal: ReadingGoalEntity? = null,
    val years: List<Int> = emptyList(),
    val stats: ReadingStatistics? = null,
)

@HiltViewModel
class GoalsViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: BookRepository,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {
    private val selectedYear = MutableStateFlow(savedStateHandle.get<String>("year")?.toIntOrNull() ?: LocalDate.now().year)
    private val goalFlow = selectedYear.flatMapLatest { year -> repository.observeGoal(year).map { year to it } }
    val state: StateFlow<GoalsUiState> = combine(
        goalFlow, repository.observeGoals(), repository.observeAllFull(), repository.observeAllSessions(), settingsRepository.settings,
    ) { (year, goal), goals, books, sessions, settings ->
        val completedSeries = 0
        GoalsUiState(
            selectedYear = year,
            goal = goal,
            years = (goals.map { it.year } + LocalDate.now().year + (goal?.year ?: year)).distinct().sortedDescending(),
            stats = StatsCalculator.calculate(books, sessions, year, settings.includeRereadsInStats, completedSeries),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), GoalsUiState())

    fun selectYear(year: Int) { selectedYear.value = year }
    fun saveGoal(year: Int, books: Int?, pages: Int?, text: String?) = viewModelScope.launch {
        runCatching { repository.saveGoal(year, books, pages, text) }
    }
}

data class ProfileUiState(
    val totalBooks: Int = 0,
    val read: Int = 0,
    val reading: Int = 0,
    val want: Int = 0,
    val notes: Int = 0,
    val quotes: Int = 0,
    val reviews: Int = 0,
    val series: Int = 0,
    val goals: Int = 0,
)

@HiltViewModel
class ProfileViewModel @Inject constructor(
    repository: BookRepository,
) : ViewModel() {
    val state: StateFlow<ProfileUiState> = combine(
        repository.observeAllFull(), repository.observeAllNotes(), repository.observeAllQuotes(),
        repository.observeAllReviews(), repository.observeSeries(),
    ) { books, notes, quotes, reviews, series ->
        ProfileUiState(
            totalBooks = books.size,
            read = books.count { it.book.status == ru.chitatelsky.dnevnik.data.model.ReadingStatus.READ },
            reading = books.count { it.book.status == ru.chitatelsky.dnevnik.data.model.ReadingStatus.READING },
            want = books.count { it.book.status == ru.chitatelsky.dnevnik.data.model.ReadingStatus.WANT },
            notes = notes.size, quotes = quotes.size, reviews = reviews.size,
            series = series.size, goals = 0,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ProfileUiState())
}

data class BackupUiState(
    val busy: Boolean = false,
    val message: String? = null,
    val report: RestoreReport? = null,
    val error: Boolean = false,
)

@HiltViewModel
class BackupViewModel @Inject constructor(
    private val backupManager: BackupManager,
    private val cloudBackupStore: CloudBackupStore,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(BackupUiState())
    val state: StateFlow<BackupUiState> = _state.asStateFlow()
    val cloudFolderUri: StateFlow<String?> = settingsRepository.settings
        .map { it.cloudFolderUri }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun exportJson(uri: Uri) = runOperation("Библиотека экспортирована в JSON") { backupManager.exportJson(uri); null }
    fun exportCsv(uri: Uri) = runOperation("Список книг экспортирован в CSV") { backupManager.exportCsv(uri); null }
    fun exportZip(uri: Uri) = runOperation("Полная резервная копия сохранена в ZIP") { backupManager.exportZip(uri); null }
    fun importJson(uri: Uri, mode: RestoreMode) = runOperation(null) { backupManager.importJson(uri, mode) }
    fun importZip(uri: Uri, mode: RestoreMode) = runOperation(null) { backupManager.importZip(uri, mode) }

    fun selectCloudFolder(uri: Uri) = viewModelScope.launch {
        if (!cloudBackupStore.persistPermission(uri)) {
            _state.value = BackupUiState(
                message = "Не удалось получить постоянный доступ к выбранной облачной папке. Выберите папку ещё раз.",
                error = true,
            )
            return@launch
        }
        settingsRepository.setCloudFolderUri(uri.toString())
        _state.value = BackupUiState(message = "Облачная папка подключена. Теперь можно сохранить или восстановить копию.")
    }

    fun saveCloud() = withCloudFolder("Резервная копия сохранена в облачную папку") { uri ->
        cloudBackupStore.save(uri)
        null
    }

    fun restoreCloud(mode: RestoreMode) = withCloudFolder(null) { uri ->
        cloudBackupStore.restore(uri, mode)
    }

    private fun withCloudFolder(successText: String?, block: suspend (Uri) -> RestoreReport?) {
        val uri = cloudFolderUri.value?.let { runCatching { Uri.parse(it) }.getOrNull() }
        if (uri == null) {
            _state.value = BackupUiState(message = "Сначала выберите облачную папку.", error = true)
            return
        }
        runOperation(successText) { block(uri) }
    }

    private fun runOperation(successText: String?, block: suspend () -> RestoreReport?) {
        if (_state.value.busy) return
        _state.value = BackupUiState(busy = true)
        viewModelScope.launch {
            runCatching { block() }
                .onSuccess { report ->
                    val text = if (report != null) {
                        if (report.skippedDuplicates > 0) "Добавлено книг: ${report.addedBooks}, пропущено дубликатов: ${report.skippedDuplicates}. Заметок: ${report.notes}, цитат: ${report.quotes}."
                        else "Библиотека восстановлена: книг — ${report.addedBooks}, заметок — ${report.notes}, цитат — ${report.quotes}, обложек — ${report.covers}."
                    } else successText ?: "Готово"
                    _state.value = BackupUiState(message = text, report = report)
                }
                .onFailure { e ->
                    _state.value = BackupUiState(message = mapBackupError(e), error = true)
                }
        }
    }

    fun consumeMessage() { _state.update { it.copy(message = null, error = false) } }

    private fun mapBackupError(error: Throwable): String {
        val failure = (error as? BackupException)?.failure
        return when (failure) {
            BackupFailure.INVALID_JSON -> "Файл не является корректным JSON резервной копии."
            BackupFailure.UNSUPPORTED_FORMAT -> "Это не резервная копия «Читательского дневника»."
            BackupFailure.UNSUPPORTED_VERSION -> "Резервная копия создана более новой версией приложения. Обновите приложение и повторите восстановление."
            BackupFailure.INVALID_DATA -> "Данные внутри копии повреждены или неполны. Восстановление отменено, текущая библиотека не изменена."
            BackupFailure.ARCHIVE_CORRUPTED -> "Архив повреждён или не содержит backup.json."
            BackupFailure.ARCHIVE_UNSAFE -> "Архив содержит недопустимые пути или слишком много файлов."
            BackupFailure.TOO_LARGE -> "Файл слишком большой для безопасного восстановления."
            BackupFailure.IO_ERROR -> "Не удалось прочитать или записать файл. Проверьте свободное место и доступ к документу."
            null -> error.message ?: "Не удалось выполнить операцию с резервной копией."
        }
    }
}

@HiltViewModel
class SeriesListViewModel @Inject constructor(repository: BookRepository) : ViewModel() {
    data class Item(val summary: SeriesSummary, val authors: List<String>)
    val series: StateFlow<List<Item>> = combine(repository.observeSeries(), repository.observeAllFull()) { summaries, books ->
        summaries.map { summary ->
            Item(summary, books.filter { it.seriesName == summary.series.name }.flatMap { it.authors }.filter { it.isNotBlank() }.distinct())
        }
    }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
}

data class SeriesDetailState(
    val series: SeriesEntity? = null,
    val books: List<SeriesBookRow> = emptyList(),
)

@HiltViewModel
class SeriesDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: BookRepository,
) : ViewModel() {
    val seriesId: Long = savedStateHandle.get<String>("id")?.toLongOrNull() ?: 0L
    val state: StateFlow<SeriesDetailState> = combine(repository.observeSeries(seriesId), repository.observeSeriesBooks(seriesId)) { s, b ->
        SeriesDetailState(s, b)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SeriesDetailState())

    fun updateMeta(totalVolumes: Int?, isCompleted: Boolean) = viewModelScope.launch {
        runCatching { repository.updateSeriesMeta(seriesId, totalVolumes, isCompleted) }
    }
}

data class AuthorDetailState(
    val author: AuthorEntity? = null,
    val books: List<AuthorBookRow> = emptyList(),
)

@HiltViewModel
class AuthorDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: BookRepository,
) : ViewModel() {
    val authorId: Long = savedStateHandle.get<String>("id")?.toLongOrNull() ?: 0L
    val state: StateFlow<AuthorDetailState> = combine(
        repository.observeAuthor(authorId),
        repository.observeAuthorBooks(authorId),
    ) { author, books -> AuthorDetailState(author, books) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AuthorDetailState())
}
